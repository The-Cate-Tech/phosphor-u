// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.catetech.phosphor.u.data.CatalogEntry
import org.catetech.phosphor.u.data.Character
import org.catetech.phosphor.u.data.Characters
import org.catetech.phosphor.u.data.Chat
import org.catetech.phosphor.u.data.Downloader
import org.catetech.phosphor.u.data.ModelFile
import org.catetech.phosphor.u.data.Msg
import org.catetech.phosphor.u.data.Persona
import org.catetech.phosphor.u.data.Settings
import org.catetech.phosphor.u.data.Store
import org.catetech.phosphor.u.engine.ChatEngine
import org.catetech.phosphor.u.engine.GenOptions
import org.catetech.phosphor.u.engine.LiteRtEngine
import org.catetech.phosphor.u.engine.LlamaEngine
import org.catetech.phosphor.u.voice.Ears
import org.catetech.phosphor.u.voice.Speaker
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** The answer being written now, and the chat it belongs to: you can open another chat
 *  while it's written, and it lands in its own. */
data class Live(val chatId: String = "", val thought: String = "", val answer: String = "",
                val status: String = "")

data class UState(
    val screen: String = "chats",          // chats, chat, models, personas, characters, settings
    val chats: List<Chat> = emptyList(),
    val chat: Chat? = null,
    val live: Live? = null,
    val personas: List<Persona> = emptyList(),
    val characters: List<Character> = emptyList(),
    val models: List<ModelFile> = emptyList(),
    val loaded: ModelFile? = null,
    val loading: String? = null,           // the model being loaded
    val described: String = "",
    val thinks: Boolean = false,
    val settings: Settings = Settings(),
    val downloads: Map<String, Float> = emptyMap(),  // file -> 0..1 (or -1 unknown)
    val importing: String? = null,
    val listening: Boolean = false,
    val transcribing: Boolean = false,
    val talking: Boolean = false,          // Talk: hands-free, back and forth by voice
    val talkPhase: String = "",            // starting, listening, hearing, thinking, speaking
    val heard: String = "",                // the last thing Talk heard you say
    val notice: String? = null,
    val error: String? = null,
    val lastCrash: String? = null,         // what went wrong the last time the app stopped
)

class UViewModel(app: Application, preview: UState?) : AndroidViewModel(app) {
    /** The app's own: Android makes it with the Application alone. */
    constructor(app: Application) : this(app, null)
    // preview: the screens drawn with sample state, for the README's screenshots
    // (src/test/.../Screenshots.kt). The store is opened only when something reads or
    // writes it, which a preview never does, so nothing on the phone is touched.
    private val store by lazy { Store(app.filesDir) }
    private val _s = MutableStateFlow(preview ?: UState())
    val state: StateFlow<UState> = _s
    // every engine call runs on this one thread: llama.cpp and LiteRT-LM are not
    // thread-safe, and the phone has one model in memory at a time
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "phosphor-u-engine") }
    private val engineDispatcher = worker.asCoroutineDispatcher()
    private var engine: ChatEngine? = null
    private val ears by lazy { Ears(app) }
    val speaker by lazy { Speaker(app) }
    private val cancelDownloads = java.util.concurrent.ConcurrentHashMap<String, AtomicBoolean>()

    init { if (preview == null) start(app) }

    private fun start(app: Application) {
        _s.update { it.copy(lastCrash = CrashLog.take(app)) }
        refresh()
        val s = store.settings()
        _s.update { it.copy(settings = s) }
        speaker.speed = s.speed  // the reading speed you set, from the first answer on
        store.models().firstOrNull { it.id == s.model }?.let { load(it) }
    }

    private fun refresh() = _s.update {
        it.copy(chats = store.chats(), personas = store.personas(), characters = store.characters(),
                models = store.models())
    }

    fun go(screen: String) {
        if (screen != "chat" && _s.value.talking) endTalk()  // Talk belongs to the chat on screen
        _s.update { it.copy(screen = screen) }
    }
    fun dismissError() = _s.update { it.copy(error = null) }
    fun dismissCrash() = _s.update { it.copy(lastCrash = null) }
    fun dismissNotice() = _s.update { it.copy(notice = null) }
    private fun fail(msg: String) = _s.update { it.copy(error = msg) }

    // ------------------------------------------------------------ models
    fun load(m: ModelFile) {
        if (_s.value.loading != null || _s.value.live != null) return
        _s.update { it.copy(loading = m.name) }
        viewModelScope.launch {
            val err = withContext(engineDispatcher) {
                engine?.unload()
                engine = null
                val e: ChatEngine = if (m.kind == "gguf") LlamaEngine() else LiteRtEngine()
                val why = try { e.load(m, _s.value.settings, getApplication<Application>().cacheDir.absolutePath) }
                          catch (t: Throwable) { t.message ?: t.toString() }
                if (why == null) engine = e else runCatching { e.unload() }  // nothing half-loaded is kept
                why
            }
            if (err != null) {
                _s.update { it.copy(loading = null, loaded = null, described = "") }
                fail("${m.name} didn't load: $err")
                return@launch
            }
            val (desc, thinks) = withContext(engineDispatcher) { engine!!.describe() to engine!!.thinks() }
            saveSettings(_s.value.settings.copy(model = m.id))
            _s.update { it.copy(loading = null, loaded = m, described = desc, thinks = thinks) }
        }
    }

    fun unload() = viewModelScope.launch {
        if (_s.value.live != null) return@launch
        withContext(engineDispatcher) { engine?.unload(); engine = null }
        _s.update { it.copy(loaded = null, described = "", thinks = false) }
    }

    fun deleteModel(m: ModelFile) {
        val loadedNow = _s.value.loaded?.id == m.id
        if (loadedNow && _s.value.live != null) {
            fail("${m.name} is answering right now. Stop the answer first, then delete it.")
            return
        }
        viewModelScope.launch {
            if (loadedNow) {  // unloaded first, then deleted: one after the other
                if (_s.value.talking) endTalk()
                withContext(engineDispatcher) { engine?.unload(); engine = null }
                _s.update { it.copy(loaded = null, described = "", thinks = false) }
            }
            withContext(Dispatchers.IO) { File(m.path).delete() }
            refresh()
        }
    }

    /** A model file picked from the phone (Android's file picker): copied into the app,
     *  where llama.cpp can map it straight from storage. */
    fun import(uri: Uri) {
        val cr = getApplication<Application>().contentResolver
        val name = cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: "model.gguf"
        if (Store.kindOf(name) == null) {
            fail("$name isn't a model Phosphor U can run: it takes .gguf (llama.cpp) and .litertlm (LiteRT-LM).")
            return
        }
        _s.update { it.copy(importing = name) }
        viewModelScope.launch(Dispatchers.IO) {
            val dest = File(store.modelsDir, name.replace(Regex("[^A-Za-z0-9._-]"), "_"))
            val part = File(dest.parentFile, dest.name + ".part")
            try {
                cr.openInputStream(uri)!!.use { i -> part.outputStream().use { i.copyTo(it, 1 shl 20) } }
                if (!part.renameTo(dest)) throw java.io.IOException("couldn't finish writing it")
                _s.update { it.copy(notice = "$name is on the phone now. Tap it to load.") }
            } catch (t: Throwable) {
                part.delete()
                fail("Couldn't copy $name: ${t.message}")
            }
            _s.update { it.copy(importing = null) }
            refresh()
        }
    }

    fun download(e: CatalogEntry) {
        if (e.file in _s.value.downloads) return
        val flag = AtomicBoolean(false)
        cancelDownloads[e.file] = flag
        _s.update { it.copy(downloads = it.downloads + (e.file to 0f)) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                Downloader.fetch(e.url, File(store.modelsDir, e.file), { done, total ->
                    _s.update { it.copy(downloads = it.downloads + (e.file to if (total > 0) done.toFloat() / total else -1f)) }
                }, { flag.get() }, e.sha256)
                _s.update { it.copy(notice = "${e.name} is downloaded. Tap it to load.") }
            } catch (t: Throwable) {
                if (!flag.get()) fail("${e.name} didn't download: ${t.message}")
            }
            _s.update { it.copy(downloads = it.downloads - e.file) }
            cancelDownloads.remove(e.file)
            refresh()
            // nothing loaded yet (the first start): load it, so the next tap is a chat
            if (_s.value.loaded == null && _s.value.loading == null) {
                _s.value.models.firstOrNull { it.id == e.file }?.let {
                    withContext(Dispatchers.Main) { load(it) }
                }
            }
        }
    }

    fun cancelDownload(file: String) { cancelDownloads[file]?.set(true) }

    // ------------------------------------------------------------ chats
    fun newChat(persona: String = _s.value.chat?.persona ?: "assistant") {
        val c = Chat(id = store.newId(), persona = persona)
        if (_s.value.talking) endTalk()
        _s.update { it.copy(chat = c, screen = "chat") }
    }

    fun open(c: Chat) {
        if (_s.value.talking && _s.value.chat?.id != c.id) endTalk()
        // the chat as it's stored now: an answer may have landed in it since the list was read
        val fresh = if (_s.value.live?.chatId == c.id) c else (store.chat(c.id) ?: c)
        _s.update { it.copy(chat = fresh, screen = "chat") }
    }

    fun deleteChat(c: Chat) {
        if (_s.value.live?.chatId == c.id) {
            fail("That chat is being answered right now. Stop the answer first.")
            return
        }
        if (_s.value.talking && _s.value.chat?.id == c.id) endTalk()
        store.delete(c)
        if (_s.value.chat?.id == c.id) _s.update { it.copy(chat = null, screen = "chats") }
        refresh()
    }

    fun setPersona(id: String) = updateChat { it.copy(persona = id) }
    fun setThinking(level: String) = updateChat { it.copy(thinking = level) }

    private inline fun updateChat(crossinline f: (Chat) -> Chat) {
        val c = _s.value.chat ?: return
        val n = f(c)
        if (n.messages.isNotEmpty()) store.save(n)
        _s.update { it.copy(chat = n) }
    }

    fun persona(id: String): Persona = _s.value.personas.firstOrNull { it.id == id } ?: _s.value.personas.first()
    fun character(id: String): Character? = if (id.isBlank()) null else _s.value.characters.firstOrNull { it.id == id }

    // ------------------------------------------------------------ character mode
    /** A new chat with a character: their opening line is its first message. */
    fun startScene(c: Character) {
        if (_s.value.talking) endTalk()
        val greeting = Characters.fill(c.greeting, c.name).ifBlank { null }?.let { listOf(Msg("assistant", it)) }.orEmpty()
        val chat = Chat(id = store.newId(), title = c.name, character = c.id, thinking = "off", messages = greeting)
        if (greeting.isNotEmpty()) store.save(chat)
        _s.update { it.copy(chat = chat, screen = "chat") }
        refresh()
    }

    /** Switch this chat to another character, or back to a personality ("" ). */
    fun setCharacter(id: String) = updateChat { it.copy(character = id) }
    fun setMemory(text: String) = updateChat { it.copy(memory = text.trim()) }

    fun saveCharacter(c: Character) { store.saveCharacter(c); refresh() }
    fun deleteCharacter(id: String) { store.deleteCharacter(id); refresh() }

    /** A character card from another app (.json, or a .png with the card inside). */
    fun importCard(uri: Uri) {
        val cr = getApplication<Application>().contentResolver
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = runCatching {
                cr.openInputStream(uri)!!.use { i ->
                    // read at most MAX_CARD (readNBytes would need Android 13; this app runs on 12)
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(1 shl 16)
                    while (true) {
                        val n = i.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        if (out.size() > MAX_CARD) throw java.io.IOException("it's bigger than a character card can be")
                    }
                    out.toByteArray()
                }
            }.getOrElse { fail("Couldn't read that file: ${it.message}"); return@launch }
            val c = Characters.parseCard(bytes, "c" + store.newId())
            if (c == null) {
                fail("That isn't a character card Phosphor U can read. It takes the usual card files: " +
                     ".json, or a .png with the card inside (V1, V2 or V3).")
                return@launch
            }
            store.saveCharacter(c)
            refresh()
            _s.update { it.copy(notice = "${c.name} is in your characters.") }
        }
    }

    /** True when the answer was just sent from this phone by voice, so it's read back. */
    fun send(text: String, spoken: Boolean = false) {
        val q = text.trim()
        val c = _s.value.chat ?: return
        if (q.isEmpty() || _s.value.live != null) return
        val e = engine
        if (e == null || _s.value.loaded == null) {
            fail("No model is loaded. Pick one under Models.")
            return
        }
        speaker.hush()
        val p = persona(c.persona)
        val ch = character(c.character)
        val speakingNow = _s.value.settings.speak || spoken || _s.value.talking
        // character mode: the character's instructions and dials; otherwise the personality's
        val system = if (ch != null) Characters.prompt(ch, c.memory, speakingNow) else p.prompt
        val temperature = ch?.temperature ?: p.temperature
        val maxTokens = ch?.maxTokens ?: p.maxTokens
        val voice = ch?.voice ?: p.voice
        val level = c.thinking.ifBlank { if (ch != null) "off" else p.thinking }
        val asked = c.copy(messages = c.messages + Msg("user", q),
                           title = when {
                               ch != null && c.messages.none { it.role == "user" } -> "${ch.name}: ${titleFrom(q)}"
                               c.messages.isEmpty() -> titleFrom(q)
                               else -> c.title
                           },
                           updated = System.currentTimeMillis())
        store.save(asked)
        _s.update { it.copy(chat = asked, live = Live(chatId = asked.id, status = "reading…")) }
        val speak = speakingNow
        viewModelScope.launch {
            val thought = StringBuilder()
            val answer = StringBuilder()
            val result = withContext(engineDispatcher) {
                try {
                    e.generate(asked.id, system, asked.messages,
                        GenOptions(temperature, p.topP, 40, maxTokens, level)) { kind, piece ->
                        if (kind == "thought") thought.append(piece) else {
                            answer.append(piece)
                            if (speak) speaker.feed(piece, voice)
                        }
                        _s.update { s -> s.copy(live = Live(asked.id, thought.toString(), answer.toString())) }
                    }
                } catch (t: Throwable) {
                    org.catetech.phosphor.u.engine.GenResult("error", error = t.message ?: t.toString())
                }
            }
            if (speak) speaker.finish(voice)
            val stopped = result.stop == "stopped"
            val reply = Msg("assistant", answer.toString().trim(), thought.toString().trim(),
                            stats = result.summary(), stopped = stopped)
            val done = if (reply.content.isNotEmpty() || reply.thought.isNotEmpty())
                asked.copy(messages = asked.messages + reply, updated = System.currentTimeMillis()) else asked
            store.save(done)
            _s.update { it.copy(chat = if (it.chat?.id == done.id) done else it.chat, live = null) }
            if (stopped) speaker.hush()
            if (result.error.isNotEmpty()) fail(result.error)
            refresh()
        }
    }

    fun stop() {
        engine?.stop()
        speaker.hush()
    }

    // ------------------------------------------------------------ Talk
    /** Talk: hands-free. The phone listens; when you pause, what you said is sent; the
     *  answer is read out loud; then it listens again. The microphone is set aside while
     *  the model answers and while the phone speaks, so it never hears itself. */
    fun startTalk() {
        val s = _s.value
        // a Talk just ended may still be closing its microphone (a window, 32 ms): never two
        if (s.talking || s.listening || s.chat == null || talkJob?.isActive == true) return
        if (s.loaded == null || engine == null) {
            fail("No model is loaded. Pick one under Models, then Talk.")
            return
        }
        talkReady = false
        sending = false
        ears.beginConversation()
        _s.update { it.copy(talking = true, talkPhase = "starting", heard = "") }
        // IO: the microphone loop blocks its thread for as long as Talk lasts
        talkJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                ears.warm()
                speaker.warm()
                talkReady = true
                ears.converse(
                    paused = { sending || _s.value.live != null || speaker.busy() },
                    onSpeech = { now -> _s.update { it.copy(talkPhase = if (now) "hearing" else phase(it)) } },
                    onHeard = { said ->
                        sending = true  // the mic is set aside from this moment, not from when the model starts
                        _s.update { it.copy(heard = said, talkPhase = "thinking") }
                        viewModelScope.launch(Dispatchers.Main) {
                            try { if (_s.value.talking) send(said, spoken = true) } finally { sending = false }
                        }
                    })
            } catch (t: Throwable) {
                fail("Talk stopped: ${t.message ?: t}")
            } finally {
                talkReady = false
                sending = false
                _s.update { it.copy(talking = false, talkPhase = "", heard = "") }
            }
        }
        // what the screen shows follows the answer and the voice
        viewModelScope.launch {
            while (_s.value.talking) {
                _s.update { if (it.talking && it.talkPhase != "hearing") it.copy(talkPhase = phase(it)) else it }
                kotlinx.coroutines.delay(150)
            }
        }
    }

    private fun phase(s: UState) = when {
        !s.talking -> ""
        !talkReady -> "starting"
        sending || (s.live != null && s.live.answer.isEmpty()) -> "thinking"
        s.live != null || speaker.busy() -> "speaking"
        else -> "listening"
    }
    private var talkJob: kotlinx.coroutines.Job? = null
    @Volatile private var talkReady = false  // both voice models loaded
    @Volatile private var sending = false    // heard, and on its way to the model

    /** In Talk, a tap while it answers or speaks: stop it, and listen. */
    fun interrupt() {
        if (_s.value.live != null) engine?.stop()
        speaker.hush()
    }

    fun endTalk() {
        ears.endConversation()
        speaker.hush()
        if (_s.value.live != null) engine?.stop()
        _s.update { it.copy(talking = false, talkPhase = "", heard = "") }
    }

    // ------------------------------------------------------------ voice
    fun listen() {
        if (_s.value.listening || _s.value.talking || _s.value.live != null) return
        speaker.hush()
        _s.update { it.copy(listening = true) }
        viewModelScope.launch(Dispatchers.Default) {
            val held = System.currentTimeMillis()
            val heard = try { ears.record() } catch (t: Throwable) {
                fail("The microphone didn't work: ${t.message}")
                null
            }
            _s.update { it.copy(listening = false, transcribing = false) }
            when {
                heard == null -> {}
                heard.isNotBlank() -> withContext(Dispatchers.Main) { send(heard, spoken = false) }
                // held a while and nothing came of it: say so, rather than do nothing
                System.currentTimeMillis() - held > 800 ->
                    _s.update { it.copy(notice = "I didn't catch any words. Hold the mic, talk, then let go.") }
            }
        }
    }

    fun micRefused() = fail("Phosphor U needs the microphone to listen. You can allow it in " +
        "Android's settings for the app; everything you say stays on this phone.")

    fun stopListening() {
        _s.update { it.copy(transcribing = it.listening) }
        ears.stop()
    }

    // ------------------------------------------------------------ personalities, settings
    fun savePersona(p: Persona) {
        store.savePersona(p)
        refresh()
    }

    fun deletePersona(id: String) {
        store.deletePersona(id)
        refresh()
    }

    fun saveSettings(s: Settings) {
        store.save(s)
        speaker.speed = s.speed
        _s.update { it.copy(settings = s) }
    }

    /** The app went to the background: the microphone is never kept open behind your back. */
    fun backgrounded() { if (_s.value.talking) endTalk() }

    override fun onCleared() {
        ears.endConversation()
        engine?.stop()
        worker.execute { engine?.unload() }
        worker.shutdown()
        ears.release()
        speaker.release()
    }

    companion object {
        const val MAX_CARD = 32 shl 20  // a card PNG is an image; 32 MB is far past any real one

        fun titleFrom(text: String): String {
            val line = text.lineSequence().first().trim()
            return if (line.length <= 40) line else line.take(40).substringBeforeLast(' ') + "…"
        }
    }
}
