// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.catetech.phosphor.u.data.Action
import org.catetech.phosphor.u.data.Actions
import org.catetech.phosphor.u.data.Downloader
import org.catetech.phosphor.u.data.Memory
import org.catetech.phosphor.u.data.Note
import org.catetech.phosphor.u.data.Notes
import org.catetech.phosphor.u.data.PixelCatalog
import org.catetech.phosphor.u.data.json
import org.catetech.phosphor.u.engine.GenOptions
import org.catetech.phosphor.u.pixel.Art
import org.catetech.phosphor.u.pixel.ArtImage
import org.catetech.phosphor.u.pixel.Sketch
import org.catetech.phosphor.u.pixel.SpriteMaker
import org.catetech.phosphor.u.pixel.SpriteNative
import java.io.File

/** Text picked in another app, and what's being made of it. */
data class Quick(val text: String, val readOnly: Boolean, val action: Action? = null, val answer: String = "",
                 val working: Boolean = false, val done: Boolean = false, val problem: String = "")

/** The assistant window (hold the power button, or however your phone calls its assistant). */
data class Assist(val asked: String = "", val answer: String = "", val working: Boolean = false, val byApp: Boolean = false,
                  val listening: Boolean = false, val hearing: Boolean = false, val problem: String = "")

data class ToolState(
    val assist: Assist? = null,
    val actions: List<Action> = Actions.builtIn,
    val quick: Quick? = null,
    val notes: List<Note> = emptyList(),
    val dump: String? = null,              // the Note.id being spoken now
    val dumpPhase: String = "",            // starting, listening, hearing, finishing
    val sorting: String? = null,           // the Note.id the model is sorting
    val sortStep: String = "",
    val arts: List<Art> = emptyList(),
    val pixelReady: Boolean = false,       // the sprite model is on the phone
    val pixelLoad: Float? = null,          // and how much of it is, while it downloads
    val making: Float? = null,             // sprites being made: 0..1
    val made: List<Art> = emptyList(),     // the last ones, to pick from
    val missed: List<String> = emptyList(),// words of the caption the sprite model doesn't know
    val drawing: Boolean = false,          // the chat model is planning a drawing
)

/** Everything beside chatting: one-tap actions on text, brain dumps, and Phosphor Pixel. It
 *  shares the chat's model through UViewModel.askOnce, so there's never a second one in memory. */
class Tools(private val vm: UViewModel, preview: ToolState?) {
    private val _t = MutableStateFlow(preview ?: ToolState())
    val state: StateFlow<ToolState> = _t
    private val app get() = vm.getApplication<Application>()
    private val scope get() = vm.viewModelScope

    fun refresh() = scope.launch {
        val st = withContext(vm.files) {
            ToolState(actions = vm.store.actions(), notes = vm.store.notes.all().sortedByDescending { it.created },
                      arts = vm.store.arts.all().sortedByDescending { it.updated }, pixelReady = PixelCatalog.ready(vm.store.pixelDir))
        }
        _t.update { it.copy(actions = st.actions, notes = st.notes, arts = st.arts, pixelReady = st.pixelReady) }
    }
    private fun save(what: () -> Unit) = vm.saving(what) { refresh() }

    // ------------------------------------------------------------ actions on text
    fun saveAction(a: Action) = save { vm.store.saveAction(a) }
    fun deleteAction(id: String) = save { vm.store.deleteAction(id) }

    private var quickJob: Job? = null
    fun pick(text: String, readOnly: Boolean) {
        quickDone()
        _t.update { it.copy(quick = Quick(text, readOnly)) }
    }

    /** The window closed: what it was making is dropped, and nothing of it is kept. */
    fun quickDone() {
        if (quickJob?.isActive == true) { quickJob?.cancel(); vm.stopOnce(QUICK) }
        _t.update { it.copy(quick = null) }
    }

    fun quickStop() = vm.stopOnce(QUICK)

    fun run(a: Action) {
        val q = _t.value.quick ?: return
        if (q.working) return
        val mine = Quick(q.text, q.readOnly, a, working = true)
        _t.update { it.copy(quick = mine) }
        fun show(f: (Quick) -> Quick) = _t.update { s -> if (s.quick?.text == q.text && s.quick.action == a) s.copy(quick = f(s.quick)) else s }
        quickJob = scope.launch {
            vm.settled()  // opened from another app: the model may still be loading
            if (!Actions.fits(q.text, vm.state.value.context)) {
                show { it.copy(working = false, problem = "That's too long for the model to answer in full. Pick a shorter piece" +
                    if (vm.state.value.context < 16384) ", or raise the context in Phosphor U's settings." else ".") }
                return@launch
            }
            val so = StringBuilder()
            val r = vm.askOnce(QUICK, Actions.SYSTEM, Actions.ask(a, q.text),
                GenOptions(a.temperature, 0.95f, 40, vm.state.value.context / 2, "off")) { piece ->
                so.append(piece); val now = so.toString(); show { it.copy(answer = now) }
            }
            val text = Actions.clean(so.toString(), q.text)
            // a half answer can be copied, but never put in place of the text it was made from
            show { it.copy(answer = text, working = false, done = r.stop == "eos" && text.isNotEmpty(), problem = when {
                r.error.isNotEmpty() -> r.error
                r.stop == "stopped" -> "Stopped: this isn't all of it."
                r.stop != "eos" -> "It ran out of room: the end is missing."
                text.isEmpty() -> "The model gave no answer. Try again."
                else -> ""
            }) }
        }
    }

    /** Read text out loud, or stop reading (the action window's Listen). */
    fun listen(text: String) { if (vm.speaker.busy()) vm.speaker.hush() else vm.speaker.say(text.take(6000), 0) }

    // ------------------------------------------------------------ the assistant window
    private fun assist(f: (Assist) -> Assist) = _t.update { s -> s.assist?.let { s.copy(assist = f(it)) } ?: s }
    private var assistJob: Job? = null
    private var hearJob: Job? = null

    fun assistOpen() { assistClose(); _t.update { it.copy(assist = Assist()) } }

    fun assistClose() {
        vm.ears.endConversation()
        if (assistJob?.isActive == true) vm.stopOnce(ASSIST)
        if (_t.value.assist != null) vm.speaker.hush()
        _t.update { it.copy(assist = null) }
    }
    fun assistStop() { vm.stopOnce(ASSIST); vm.speaker.hush() }

    /** aloud: it was asked by voice, so it's answered by voice too. */
    fun assistAsk(text: String, aloud: Boolean = false) {
        val q = text.trim().ifEmpty { return }
        if (_t.value.assist?.working == true) return
        vm.speaker.hush()
        vm.instant(q)?.let { r ->
            val said = vm.perform(r.act) ?: r.text
            assist { Assist(asked = q, answer = said, byApp = true) }
            if (aloud) vm.speaker.say(said, 0)
            return
        }
        assist { Assist(asked = q, working = true) }
        assistJob = scope.launch {
            vm.settled()  // called by a gesture with the app closed: the model may still be loading
            val so = StringBuilder()
            // this window opens without the app's lock, so with the lock on it's told nothing about you
            val system = if (vm.state.value.settings.lock) Memory.frame(ASSIST_SYSTEM, emptyList()) else vm.framed(ASSIST_SYSTEM)
            val r = vm.askOnce(ASSIST, system, q, GenOptions(0.6f, 0.95f, 40, 400, "off")) { piece ->
                so.append(piece); val now = so.toString(); assist { it.copy(answer = now) }
                if (aloud) vm.speaker.feed(piece, 0)
            }
            if (aloud && r.stop != "stopped") vm.speaker.finish(0)
            assist { it.copy(answer = so.toString().trim(), working = false, problem = when {
                r.error.isNotEmpty() -> r.error
                r.stop == "length" -> "That's as long as an answer gets here. Open it in a chat to go on."
                else -> ""
            }) }
        }
    }

    /** Listens for one thing you say, then answers it. */
    fun assistHear() {
        val a = _t.value.assist ?: return
        if (a.listening || a.working || hearJob?.isActive == true || vm.state.value.talking || _t.value.dump != null) return
        if (!vm.holdSound { assistStopHearing() }) { assist { it.copy(problem = "Another app is using the sound.") }; return }
        vm.speaker.hush()
        vm.ears.beginConversation()
        assist { it.copy(listening = true, hearing = false, problem = "") }
        hearJob = scope.launch(Dispatchers.IO) {
            var heard: String? = null
            try {
                vm.ears.warm(vm.state.value.settings.pause)
                vm.ears.converse(pauseS = { vm.state.value.settings.pause }, paused = { false },
                    onSpeech = { now -> assist { it.copy(hearing = now) } },
                    onHeard = { said -> heard = said; vm.ears.endConversation() })
            } catch (t: Throwable) { assist { it.copy(problem = "The microphone didn't work: ${t.message ?: t}") } }
            finally {
                vm.releaseSound()
                assist { it.copy(listening = false, hearing = false) }
            }
            heard?.takeIf { it.isNotBlank() && _t.value.assist != null }?.let { said -> launch(Dispatchers.Main) { assistAsk(said, aloud = true) } }
        }
    }
    fun assistStopHearing() = vm.ears.endConversation()

    // ------------------------------------------------------------ brain dump
    private var dumpJob: Job? = null

    fun startDump(into: Note? = null) {
        val s = vm.state.value
        if (_t.value.dump != null || dumpJob?.isActive == true || s.talking || s.listening) return
        if (!vm.holdSound { endDump() }) { vm.fail("Another app is using the sound (a call?). Try again when it's done."); return }
        vm.speaker.hush()
        var note = into ?: Note(vm.store.newId(), title = "Brain dump")
        _t.update { it.copy(dump = note.id, dumpPhase = "starting", notes = listOf(note) + it.notes.filterNot { n -> n.id == note.id }) }
        vm.ears.beginDictation()
        dumpJob = scope.launch(Dispatchers.IO) {
            try {
                vm.ears.warm(0.7f)
                _t.update { it.copy(dumpPhase = "listening") }
                vm.ears.dictate({ now -> _t.update { if (it.dumpPhase == "finishing") it else it.copy(dumpPhase = if (now) "hearing" else "listening") } }) { piece ->
                    note = note.copy(said = (note.said + " " + piece).trim(), updated = System.currentTimeMillis())
                    val n = note
                    _t.update { s -> s.copy(notes = s.notes.map { if (it.id == n.id) n else it }) }
                    // kept as you speak: whatever happens to the phone, what you said so far is safe
                    vm.saving({ vm.store.notes.save(n) })
                }
            } catch (t: Throwable) { vm.fail("The brain dump stopped: ${t.message ?: t}. What you said so far is kept.") }
            finally {
                vm.releaseSound()
                _t.update { it.copy(dump = null, dumpPhase = "", notes = if (note.said.isBlank()) it.notes.filterNot { n -> n.id == note.id } else it.notes) }
                if (note.said.isBlank()) vm.tell("I didn't hear any words.")
            }
        }
    }

    fun endDump() {
        vm.ears.endDictation()
        _t.update { if (it.dump != null) it.copy(dumpPhase = "finishing") else it }
    }

    fun saveNote(n: Note) {
        val new = n.copy(updated = System.currentTimeMillis())
        _t.update { s -> s.copy(notes = s.notes.map { if (it.id == n.id) new else it }) }
        save { vm.store.notes.save(new) }
    }
    fun deleteNote(id: String) {
        if (_t.value.sorting == id) vm.stopOnce(SORT)
        save { vm.store.notes.delete(id) }
    }

    /** The model sorts what you said into to-dos, dates and notes. Your own words stay as they
     *  were beside it. */
    fun sort(n: Note) {
        if (_t.value.sorting != null) return
        val parts = Notes.parts(n.said, vm.state.value.context)
        if (parts.isEmpty()) return
        _t.update { it.copy(sorting = n.id, sortStep = "") }
        scope.launch {
            var all = Notes.Sorted()
            var trouble = ""
            for ((i, p) in parts.withIndex()) {
                _t.update { it.copy(sortStep = if (parts.size > 1) "part ${i + 1} of ${parts.size}" else "") }
                val out = StringBuilder()
                val r = vm.askOnce(SORT, Notes.SYSTEM, Notes.ask(p, i + 1, parts.size),
                    GenOptions(0.2f, 0.95f, 40, vm.state.value.context / 2, "off")) { out.append(it) }
                if (r.stop != "eos") { trouble = r.error.ifEmpty { if (r.stop == "stopped") "Stopped. Nothing was changed." else "The model ran out of room. Raise the context in Settings, then sort it again." }; break }
                all += Notes.check(Notes.parse(out.toString()), p)
            }
            _t.update { it.copy(sorting = null, sortStep = "") }
            when {
                trouble.isNotEmpty() -> vm.fail(trouble)  // half of it sorted would look like all of it
                all.empty -> vm.fail("The model found nothing to sort in that. Your own words are still there.")
                else -> _t.value.notes.firstOrNull { it.id == n.id }?.let { now ->
                    saveNote(now.copy(title = all.title.ifBlank { UViewModel.titleFrom(now.said) }.take(80), text = Notes.write(all)))
                }
            }
        }
    }
    fun stopSort() = vm.stopOnce(SORT)

    // ------------------------------------------------------------ Phosphor Pixel
    @Volatile private var pixelStop = false
    private var maker: SpriteMaker? = null
    private var handle = 0L
    private val one = Any()  // the sprite model is used by one caller at a time

    fun getPixel() {
        if (_t.value.pixelLoad != null) return
        pixelStop = false
        _t.update { it.copy(pixelLoad = 0f) }
        scope.launch(Dispatchers.IO) {
            try {
                val total = PixelCatalog.parts.sumOf { it.bytes }.toFloat()
                var before = 0L
                for (p in PixelCatalog.parts) {
                    val f = File(vm.store.pixelDir, p.name)
                    if (f.length() != p.bytes) Downloader.fetchPatiently(p.url, f, { got, _ -> _t.update { it.copy(pixelLoad = (before + got) / total) } }, { pixelStop }, p.sha256)
                    before += p.bytes
                }
                _t.update { it.copy(pixelReady = true) }
            } catch (t: Throwable) { if (!pixelStop) vm.fail("The sprite model didn't download: ${t.message}") }
            _t.update { it.copy(pixelLoad = null) }
        }
    }
    fun stopPixel() { pixelStop = true }

    fun removePixel() {
        if (_t.value.making != null) return
        scope.launch(Dispatchers.IO) {
            closePixel()
            vm.store.pixelDir.listFiles().orEmpty().forEach { it.delete() }
            _t.update { it.copy(pixelReady = false) }
        }
    }

    private fun maker(): SpriteMaker = maker ?: run {
        val dir = vm.store.pixelDir
        val h = SpriteNative.create()
        val why = SpriteNative.load(h, File(dir, PixelCatalog.MODEL).absolutePath, 4)
        if (why.isNotEmpty()) { SpriteNative.destroy(h); throw IllegalStateException(why) }
        handle = h
        SpriteMaker(json.decodeFromString<Map<String, Int>>(File(dir, PixelCatalog.WORDS).readText()),
                    File(dir, PixelCatalog.COLOURS).readBytes()) { z, t, ids -> SpriteNative.run(h, z, t, ids) }.also { maker = it }
    }

    /** The sprite model leaves the memory: when you leave the screen, the chat model needs it more. */
    fun closePixel() = synchronized(one) { maker = null; if (handle != 0L) { SpriteNative.destroy(handle); handle = 0L } }
    fun leavePixel() { pixelStopMaking = true; scope.launch(Dispatchers.IO) { closePixel() } }
    @Volatile private var pixelStopMaking = false
    fun stopMaking() { pixelStopMaking = true }

    fun sprites(caption: String) {
        if (caption.isBlank() || _t.value.making != null) return
        pixelStopMaking = false
        _t.update { it.copy(making = 0f, made = emptyList(), missed = emptyList()) }
        scope.launch(Dispatchers.Default) {
            try {
                val made = synchronized(one) {
                    val m = maker()
                    val missed = m.unknown(caption)
                    _t.update { it.copy(missed = missed) }
                    if (SpriteMaker.words(caption).all { it in missed })
                        throw IllegalArgumentException("The sprite model knows none of those words. It knows plain things in English: \"red potion\", \"black cat\", \"castle\".")
                    m.make(caption, 4, System.nanoTime()) { p -> _t.update { it.copy(making = p) }; !pixelStopMaking }
                }.orEmpty()
                _t.update { it.copy(made = made.map { px -> Art(vm.store.newId(), caption.trim(), px) }) }
            } catch (e: IllegalArgumentException) { vm.fail(e.message.orEmpty())
            } catch (t: Throwable) { vm.fail("The sprites couldn't be made: ${t.message ?: t}") }
            _t.update { it.copy(making = null) }
        }
    }

    /** A stick-figure drawing. The chat model lists what's in it and the app draws that; with
     *  no model loaded, the words themselves are read for things it can draw. */
    fun draw(caption: String) {
        if (caption.isBlank() || _t.value.drawing) return
        fun keep(scene: String) {
            val art = Art(vm.store.newId(), caption.trim(), scene = scene)
            _t.update { it.copy(drawing = false, made = listOf(art), missed = emptyList()) }
        }
        fun own() { // each thing in the caption's own words, written as the model would
            val s = Sketch.read(caption, fromModel = false)
            if (s.empty) { _t.update { it.copy(drawing = false) }; vm.fail("I couldn't find anything I can draw in that. Try people, animals, houses, trees, cars, the sun, or steps like: wake up -> coffee -> work.") }
            else keep(Sketch.write(s))
        }
        if (vm.state.value.loaded == null || "->" in caption) { own(); return }
        _t.update { it.copy(drawing = true, made = emptyList()) }
        scope.launch {
            val out = StringBuilder()
            val r = vm.askOnce(DRAW, Sketch.system(caption), caption.trim(), GenOptions(0.2f, 0.95f, 40, 300, "off")) { out.append(it) }
            val s = Sketch.plan(out.toString(), caption)
            when {
                r.error.isNotEmpty() -> { _t.update { it.copy(drawing = false) }; vm.fail(r.error) }
                r.stop == "stopped" -> _t.update { it.copy(drawing = false) }
                s.empty -> own()
                else -> keep(Sketch.write(s))
            }
        }
    }
    fun stopDrawing() = vm.stopOnce(DRAW)

    fun saveArt(a: Art) {
        val new = a.copy(updated = System.currentTimeMillis())
        _t.update { s -> s.copy(made = s.made.filterNot { it.id == a.id }) }
        save { vm.store.arts.save(new) }
        vm.tell("Kept in your pictures.")
    }
    fun deleteArt(id: String) = save { vm.store.arts.delete(id) }

    fun export(a: Art, uri: Uri, svg: Boolean) = vm.writeTo(uri, "Saved.") {
        it.write(if (svg) Sketch.svg(Sketch.draw(Sketch.read(a.scene))).toByteArray() else ArtImage.png(ArtImage.of(a, true))); null
    }

    /** The picture as a file other apps can be given (Android's Share). */
    fun shareable(a: Art): File {
        val dir = File(app.cacheDir, "shared").apply { deleteRecursively(); mkdirs() }
        return File(dir, ArtImage.fileName(a, ".png")).apply { writeBytes(ArtImage.png(ArtImage.of(a, true))) }
    }

    fun close() { vm.ears.endConversation(); vm.ears.endDictation(); pixelStopMaking = true; pixelStop = true; Thread { closePixel() }.start() }

    companion object {
        const val QUICK = "some text"; const val SORT = "a brain dump"; const val DRAW = "a drawing"; const val ASSIST = "a quick question"
        // (told it runs "on the phone itself", Gemma 4 E2B answered a how-to with "I can't check that for you": docs/TESTING.md)
        const val ASSIST_SYSTEM = "You are a helpful assistant answering one quick question. Answer in one to three plain spoken sentences, with no " +
            "lists or markdown, because the answer may be read out loud. When asked how to do something, explain how. You can't look anything up, " +
            "so if a question needs news or other live information, say in a few words that you can't know that."
    }
}
