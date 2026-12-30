// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.catetech.phosphor.u.data.Backup
import org.catetech.phosphor.u.data.CatalogEntry
import org.catetech.phosphor.u.data.Character
import org.catetech.phosphor.u.data.Characters
import org.catetech.phosphor.u.data.Chat
import org.catetech.phosphor.u.data.Docs
import org.catetech.phosphor.u.data.Downloader
import org.catetech.phosphor.u.data.Handoff
import org.catetech.phosphor.u.data.ModelFile
import org.catetech.phosphor.u.data.Msg
import org.catetech.phosphor.u.data.PdfText
import org.catetech.phosphor.u.data.Persona
import org.catetech.phosphor.u.data.Personas
import org.catetech.phosphor.u.data.Settings
import org.catetech.phosphor.u.data.Source
import org.catetech.phosphor.u.data.Store
import org.catetech.phosphor.u.engine.ChatEngine
import org.catetech.phosphor.u.engine.GenOptions
import org.catetech.phosphor.u.engine.GenResult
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
    val personas: List<Persona> = Personas.builtIn,       // never empty: every chat has one
    val characters: List<Character> = Characters.builtIn,
    val models: List<ModelFile> = emptyList(),
    val loaded: ModelFile? = null,
    val loading: String? = null,           // the model being loaded
    val described: String = "",
    val thinks: Boolean = false,
    val settings: Settings = Settings(),
    val context: Int = 4096,               // what the loaded model really holds
    val started: Boolean = false,          // the last model has been found, or there is none
    val working: String? = null,           // the model is busy with something that isn't a chat
    val reading: String? = null,           // a file being read, to ask about
    val downloads: Map<String, Float> = emptyMap(),  // file -> 0..1 (or -1 unknown)
    val partials: Map<String, Long> = emptyMap(),    // half-finished downloads: file -> bytes here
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

@OptIn(ExperimentalCoroutinesApi::class)
class UViewModel(app: Application, preview: UState?, toolsPreview: ToolState? = null,
                 // the tests put a stand-in here; the app always uses the two real ones
                 private val engineFor: (ModelFile) -> ChatEngine = { if (it.kind == "gguf") LlamaEngine() else LiteRtEngine() },
) : AndroidViewModel(app) {
    /** The app's own: Android makes it with the Application alone. */
    constructor(app: Application) : this(app, null)
    // preview: the screens drawn with sample state, for the README's screenshots
    // (src/test/.../Screenshots.kt). The store is opened only when something reads or
    // writes it, which a preview never does, so nothing on the phone is touched.
    internal val store by lazy { Store(app.filesDir) }
    private val _s = MutableStateFlow(preview ?: UState())
    val state: StateFlow<UState> = _s
    // every engine call runs on this one thread: llama.cpp and LiteRT-LM are not
    // thread-safe, and the phone has one model in memory at a time
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "phosphor-u-engine") }
    private val engineDispatcher = worker.asCoroutineDispatcher()
    private var engine: ChatEngine? = null
    internal val ears by lazy { Ears(app) }
    val speaker by lazy { Speaker(app) }
    val tools = Tools(this, toolsPreview)
    private val cancelDownloads = java.util.concurrent.ConcurrentHashMap<String, AtomicBoolean>()

    // Reading and writing files happens here, one thing at a time and in order, never on the
    // screen's thread. It outlives the screen, so the last thing you did is still saved.
    internal val files = Dispatchers.IO.limitedParallelism(1)
    private val filing = CoroutineScope(SupervisorJob() + files)

    /** What you're writing in each chat, kept when you look at another screen. */
    private val drafts = MutableStateFlow<Map<String, String>>(emptyMap())
    val draftsState: StateFlow<Map<String, String>> = drafts
    fun draft(chatId: String, text: String) = drafts.update { if (text.isEmpty()) it - chatId else it + (chatId to text) }

    private fun start(app: Application) {
        speaker.onTrouble = { fail("The voice couldn't start ($it). Answers still show as text.") }
        viewModelScope.launch {
            val s = withContext(files) { store.tidy(); store.dropLooseDocs(); store.settings() }
            _s.update { it.copy(settings = s, lastCrash = CrashLog.take(app)) }
            speaker.speed = s.speed  // the reading speed you set, from the first answer on
            refreshNow()
            tools.refresh()
            // the app ended while this model was loading: loading it by itself again could
            // end it every time it's opened
            val stuck = withContext(files) { store.wasLoading().also { store.clearLoading() } }
            val m = _s.value.models.firstOrNull { it.id == s.model }
            when {
                m == null -> {}
                stuck == null -> load(m)
                else -> fail("Phosphor U closed while it was loading ${m.name}, so it hasn't loaded it again by " +
                    "itself. The phone may have run out of memory: try a smaller model, or less context in " +
                    "Settings. To try it again, tap it under Models.")
            }
            _s.update { it.copy(started = true) }
        }
    }

    private fun refresh() { viewModelScope.launch { refreshNow() } }

    private suspend fun refreshNow() {
        class All(val chats: List<Chat>, val personas: List<Persona>, val characters: List<Character>,
                  val models: List<ModelFile>, val partials: Map<String, Long>)
        val a = withContext(files) {
            All(store.chats(), store.personas(), store.characters(), store.models(), store.partials())
        }
        _s.update { it.copy(chats = a.chats, personas = a.personas, characters = a.characters, models = a.models,
                            partials = a.partials) }
    }

    /** Save something, then show it. A full phone says so; it never ends the app. */
    private fun save(what: () -> Unit) = saving(what) { refreshNow() }

    internal fun saving(what: () -> Unit, then: suspend () -> Unit = {}) {
        filing.launch {
            try { what() } catch (e: java.io.IOException) {
                fail("Couldn't save that: ${e.message}. Is the phone's storage full?")
            }
            then()
        }
    }

    fun go(screen: String) {
        if (screen != "chat" && _s.value.talking) endTalk()  // Talk belongs to the chat on screen
        if (screen != "dump" && tools.state.value.dump != null) tools.endDump()
        if (_s.value.screen == "pixel" && screen != "pixel") tools.leavePixel()
        _s.update { it.copy(screen = screen) }
    }
    fun dismissError() = _s.update { it.copy(error = null) }
    fun dismissCrash() = _s.update { it.copy(lastCrash = null) }
    fun dismissNotice() = _s.update { it.copy(notice = null) }
    internal fun tell(msg: String) = _s.update { it.copy(notice = msg) }
    internal fun fail(msg: String) = _s.update { it.copy(error = msg) }

    // ------------------------------------------------------------ models
    fun load(m: ModelFile) {
        if (_s.value.loading != null) return
        if (_s.value.live != null || _s.value.working != null) {
            _s.update { it.copy(notice = "It's still answering. Stop the answer first, then change models.") }
            return
        }
        if (_s.value.talking) endTalk()
        _s.update { it.copy(loading = m.name) }
        viewModelScope.launch {
            val err = withContext(engineDispatcher) {
                engine?.unload()
                engine = null
                store.markLoading(m.id)
                val e = engineFor(m)
                val why = try { e.load(m, _s.value.settings, getApplication<Application>().cacheDir.absolutePath) }
                          catch (t: Throwable) { t.message ?: t.toString() }
                store.clearLoading()
                if (why == null) engine = e else runCatching { e.unload() }  // nothing half-loaded is kept
                why
            }
            if (err != null) {
                _s.update { it.copy(loading = null, loaded = null, described = "") }
                fail("${m.name} didn't load: $err")
                return@launch
            }
            val (desc, thinks) = withContext(engineDispatcher) { engine?.describe().orEmpty() to (engine?.thinks() == true) }
            saveSettings(_s.value.settings.copy(model = m.id))
            val holds = withContext(engineDispatcher) { engine?.context() } ?: _s.value.settings.context
            _s.update { it.copy(loading = null, loaded = m, described = desc, thinks = thinks, context = holds) }
        }
    }

    fun unload() = viewModelScope.launch {
        if (_s.value.live != null || _s.value.loading != null || _s.value.working != null) {
            _s.update { it.copy(notice = "Not while it's answering or loading.") }
            return@launch
        }
        if (_s.value.talking) endTalk()
        withContext(engineDispatcher) { engine?.unload(); engine = null }
        _s.update { it.copy(loaded = null, described = "", thinks = false) }
    }

    fun deleteModel(m: ModelFile) {
        val loadedNow = _s.value.loaded?.id == m.id
        if (loadedNow && (_s.value.live != null || _s.value.working != null)) {
            fail("${m.name} is answering right now. Stop the answer first, then delete it.")
            return
        }
        viewModelScope.launch {
            if (loadedNow) {  // unloaded first, then deleted: one after the other
                if (_s.value.talking) endTalk()
                withContext(engineDispatcher) { engine?.unload(); engine = null }
                _s.update { it.copy(loaded = null, described = "", thinks = false) }
            }
            withContext(files) { File(m.path).delete() }
            refreshNow()
        }
    }

    /** A model file picked from the phone (Android's file picker): copied into the app,
     *  where llama.cpp can map it straight from storage. */
    fun import(uri: Uri) {
        val cr = getApplication<Application>().contentResolver
        if (_s.value.importing != null) return
        _s.update { it.copy(importing = "it") }
        viewModelScope.launch(Dispatchers.IO) {
            var name = "model"
            var part: File? = null
            try {
                var size = -1L
                cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
                    if (it.moveToFirst()) {
                        name = it.getString(0) ?: name
                        if (!it.isNull(1)) size = it.getLong(1)
                    }
                }
                val kind = Store.kindOf(name) ?: throw java.io.IOException(
                    "Phosphor U runs .gguf (llama.cpp) and .litertlm (LiteRT-LM) models")
                _s.update { it.copy(importing = name) }
                val free = store.modelsDir.usableSpace
                if (size > free) throw java.io.IOException("it's %.1f GB, and the phone has %.1f GB free".format(size / 1e9, free / 1e9))
                val dest = File(store.modelsDir, name.replace(Regex("[^A-Za-z0-9._-]"), "_"))
                val p = File(dest.parentFile, dest.name + ".import").also { part = it }
                (cr.openInputStream(uri) ?: throw java.io.IOException("Android wouldn't open it"))
                    .use { i -> p.outputStream().use { i.copyTo(it, 1 shl 20) } }
                if (!Store.looksRight(p, kind)) throw java.io.IOException(
                    "it isn't a model inside, whatever its name says (a web page saved by mistake looks like this)")
                if (!p.renameTo(dest)) throw java.io.IOException("couldn't finish writing it")
                _s.update { it.copy(notice = "$name is on the phone now. Tap it to load.") }
            } catch (t: Throwable) {
                part?.delete()
                fail("Couldn't import $name: ${t.message}")
            }
            _s.update { it.copy(importing = null) }
            refreshNow()
        }
    }

    fun download(e: CatalogEntry) {
        if (e.file in _s.value.downloads) return
        val flag = AtomicBoolean(false)
        cancelDownloads[e.file] = flag
        _s.update { it.copy(downloads = it.downloads + (e.file to 0f)) }
        viewModelScope.launch(Dispatchers.IO) {
            var done = false
            try {
                Downloader.fetchPatiently(e.url, File(store.modelsDir, e.file), { got, total ->
                    _s.update { it.copy(downloads = it.downloads + (e.file to if (total > 0) got.toFloat() / total else -1f)) }
                }, { flag.get() }, e.sha256)
                done = true
                _s.update { it.copy(notice = "${e.name} is downloaded.") }
            } catch (t: Throwable) {
                if (!flag.get()) fail("${e.name} didn't download: ${t.message}")
            }
            cancelDownloads.remove(e.file)
            refreshNow()
            _s.update { it.copy(downloads = it.downloads - e.file) }
            // nothing loaded yet (the first start): load it, so the next tap is a chat
            if (done && _s.value.loaded == null && _s.value.loading == null) {
                _s.value.models.firstOrNull { it.id == e.file }?.let {
                    withContext(Dispatchers.Main) { load(it) }
                }
            }
        }
    }

    /** Throw away a half-finished download, and get its space back. */
    fun discardPartial(file: String) { if (file !in _s.value.downloads) save { store.discardPartial(file) } }

    fun cancelDownload(file: String) { cancelDownloads[file]?.set(true) }

    // ------------------------------------------------------------ chats
    fun newChat(persona: String = _s.value.chat?.persona ?: "assistant") {
        val c = Chat(id = store.newId(), persona = persona)
        if (_s.value.talking) endTalk()
        _s.update { it.copy(chat = c, screen = "chat") }
    }

    fun open(c: Chat) {
        if (_s.value.talking && _s.value.chat?.id != c.id) endTalk()
        viewModelScope.launch {
            // the chat as it's stored now: an answer may have landed in it since the list was read
            val fresh = withContext(files) { store.chat(c.id) } ?: c
            _s.update { it.copy(chat = fresh, screen = "chat") }
        }
    }

    fun deleteChat(c: Chat) {
        if (_s.value.live?.chatId == c.id) {
            fail("That chat is being answered right now. Stop the answer first.")
            return
        }
        if (_s.value.talking && _s.value.chat?.id == c.id) endTalk()
        if (_s.value.chat?.id == c.id) _s.update { it.copy(chat = null, screen = "chats") }
        draft(c.id, "")
        save { store.delete(c); if (c.doc.isNotEmpty()) store.docs.delete(c.doc) }
    }

    fun renameChat(c: Chat, title: String) {
        val name = title.trim().replace('\n', ' ').take(120).ifBlank { return }
        _s.update { if (it.chat?.id == c.id) it.copy(chat = it.chat.copy(title = name)) else it }
        save { store.chat(c.id)?.let { store.save(it.copy(title = name)) } }
    }

    /** Text sent here from another app (Android's Share): a new chat with it in the box,
     *  for you to read and add to. Nothing is asked until you send it. */
    fun receive(text: String) {
        val t = text.trim().take(MAX_SHARED).ifBlank { return }
        if (_s.value.talking) endTalk()
        val c = Chat(id = store.newId())
        draft(c.id, t)
        _s.update { it.copy(chat = c, screen = "chat") }
    }

    /** A file from another app: a new chat about it. */
    fun receiveFile(uri: Uri) {
        if (_s.value.talking) endTalk()
        _s.update { it.copy(chat = Chat(id = store.newId()), screen = "chat") }
        attach(uri)
    }

    /** A file to ask about, in the chat on screen: its text is read once and kept with the chat. */
    fun attach(uri: Uri) {
        val chat = _s.value.chat ?: return
        if (_s.value.reading != null) return
        val cr = getApplication<Application>().contentResolver
        _s.update { it.copy(reading = "the file") }
        viewModelScope.launch(Dispatchers.IO) {
            var name = "file"
            try {
                cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) name = it.getString(0) ?: name }
                name = name.replace(Regex("[\\p{Cntrl}\"]"), " ").take(120)
                _s.update { it.copy(reading = name) }
                val bytes = (cr.openInputStream(uri) ?: throw java.io.IOException("Android wouldn't open it")).use { readUpTo(it, Docs.MAX_FILE, "it's bigger than 50 MB") }
                val doc = Docs.read(store.newId(), name, bytes) { PdfText.pages(getApplication(), it) }
                withContext(files) { store.docs.save(doc) }
                withContext(Dispatchers.Main) {
                    val old = _s.value.chat?.takeIf { it.id == chat.id }
                    if (old == null) return@withContext  // you've gone to another chat: the start-up tidy drops it
                    updateChat { it.copy(doc = doc.id, docName = doc.name, title = if (it.title == "New chat") doc.name else it.title) }
                    if (old.doc.isNotEmpty()) save { store.docs.delete(old.doc) }
                    _s.update { it.copy(notice = if (doc.paged) "Read ${doc.pages.size} page${if (doc.pages.size == 1) "" else "s"}. Ask away." else "Read it. Ask away.") }
                }
            } catch (t: Throwable) { fail("Couldn't read $name: ${t.message ?: t}") }
            _s.update { it.copy(reading = null) }
        }
    }

    fun detach() {
        val old = _s.value.chat?.doc.orEmpty()
        if (old.isEmpty() || _s.value.live != null) return
        updateChat { it.copy(doc = "", docName = "") }
        save { store.docs.delete(old) }
    }

    private fun readUpTo(i: java.io.InputStream, most: Int, tooBig: String): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(1 shl 16)
        while (true) {
            val n = i.read(buf)
            if (n < 0) return out.toByteArray()
            out.write(buf, 0, n)
            if (out.size() > most) throw java.io.IOException(tooBig)
        }
    }

    /** A chat or a story as Markdown: a story in the form Phosphor on the computer loads. */
    fun asMarkdown(c: Chat): String {
        val ch = character(c.character)
        return if (ch != null) Handoff.story(ch, c.memory, c.messages)
               else Handoff.chat(c.title, persona(c.persona).name, c.messages)
    }

    internal fun writeTo(uri: Uri, done: String, write: (java.io.OutputStream) -> String?) {
        val cr = getApplication<Application>().contentResolver
        filing.launch {
            try {
                val extra = (cr.openOutputStream(uri, "wt") ?: throw java.io.IOException("Android wouldn't open it")).use(write)
                _s.update { it.copy(notice = extra ?: done) }
            } catch (t: Throwable) { fail("Couldn't write the file: ${t.message}") }
        }
    }

    fun saveMarkdown(c: Chat, uri: Uri) {
        val text = asMarkdown(c)
        writeTo(uri, "Saved.") { it.write(text.toByteArray()); null }
    }

    fun backUp(uri: Uri) = writeTo(uri, "Backed up.") { out -> "Backed up ${Backup.write(store, out)} chats." }

    fun restore(uri: Uri) {
        val cr = getApplication<Application>().contentResolver
        filing.launch {
            try {
                val r = (cr.openInputStream(uri) ?: throw java.io.IOException("Android wouldn't open it")).use { Backup.read(store, it) }
                _s.update { it.copy(notice = "Restored ${r.chats} chats, ${r.personas} personalities and ${r.characters} " +
                    "characters" + (if (r.others > 0) ", and ${r.others} brain dumps, pictures and actions" else "") + ". What was already here is still here.") }
                tools.refresh()
            } catch (t: Throwable) { fail("Couldn't restore that: ${t.message}") }
            refreshNow()
        }
    }

    fun setPersona(id: String) = updateChat { it.copy(persona = id) }
    fun setThinking(level: String) = updateChat { it.copy(thinking = level) }

    private fun updateChat(f: (Chat) -> Chat) {
        val c = _s.value.chat ?: return
        _s.update { it.copy(chat = f(c)) }
        if (c.messages.isNotEmpty()) save { store.chat(c.id)?.let { store.save(f(it)) } }
    }

    fun persona(id: String): Persona = _s.value.personas.firstOrNull { it.id == id } ?: _s.value.personas.first()
    fun character(id: String): Character? = if (id.isBlank()) null else _s.value.characters.firstOrNull { it.id == id }

    // ------------------------------------------------------------ character mode
    /** A new chat with a character: their opening line is its first message. */
    fun startScene(c: Character) {
        if (_s.value.talking) endTalk()
        val greeting = Characters.fill(c.greeting, c.name).ifBlank { null }?.let { listOf(Msg("assistant", it)) }.orEmpty()
        val chat = Chat(id = store.newId(), title = c.name, character = c.id, thinking = "off", messages = greeting)
        _s.update { it.copy(chat = chat, screen = "chat") }
        if (greeting.isNotEmpty()) save { store.save(chat) }
    }

    /** Switch this chat to another character, or back to a personality ("" ). */
    fun setCharacter(id: String) = updateChat { it.copy(character = id) }
    fun setMemory(text: String) = updateChat { it.copy(memory = text.trim()) }

    fun saveCharacter(c: Character) = save { store.saveCharacter(c) }
    fun deleteCharacter(id: String) = save { store.deleteCharacter(id) }

    /** A character card from another app (.json, or a .png with the card inside), or a card
     *  or a whole story from Phosphor on the computer (.md). */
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
            val id = "c" + store.newId()
            val story = Handoff.parse(bytes.decodeToString(), id)
            if (story != null) {
                save {
                    store.saveCharacter(story.character)
                    if (story.messages.isNotEmpty()) store.save(Chat(id = store.newId(), title = "${story.character.name}: a story",
                        character = id, thinking = "off", messages = story.messages, memory = story.memory))
                }
                _s.update { it.copy(notice = "${story.character.name} is in your characters" +
                    if (story.messages.isNotEmpty()) ", and the story is in your chats." else ".") }
                return@launch
            }
            val c = Characters.parseCard(bytes, id)
            if (c == null) {
                fail("That isn't a character card Phosphor U can read. It takes the usual card files: " +
                     ".json, or a .png with the card inside (V1, V2 or V3), and Phosphor's own .md.")
                return@launch
            }
            save { store.saveCharacter(c) }
            _s.update { it.copy(notice = "${c.name} is in your characters.") }
        }
    }

    /** Why a question can't be asked now, or null when it can. */
    private fun notReady(): String? = when {
        _s.value.loading != null -> "The model is still loading. Try again in a moment."
        _s.value.working != null -> "The model is busy with ${_s.value.working}. Try again when it's done, or stop that first."
        engine == null || _s.value.loaded == null -> "No model is loaded. Pick one under Models."
        else -> null
    }

    /** The model has loaded, or it's clear that there's none to load. */
    internal suspend fun settled() { _s.first { it.started && it.loading == null } }

    @Volatile private var onceStop = false
    private var onceCount = 0

    /** One question outside any chat (an action, a brain dump, a drawing): the same model, one
     *  thing at a time. what: said to someone who asks for something else meanwhile. */
    internal suspend fun askOnce(what: String, system: String, text: String, opts: GenOptions, onPiece: (String) -> Unit): GenResult {
        settled()
        if (_s.value.live != null) return GenResult("error", error = "The model is answering in a chat. Try again when it's done.")
        notReady()?.let { return GenResult("error", error = it) }
        onceStop = false
        _s.update { it.copy(working = what) }
        val n = ++onceCount
        try {
            return withContext(engineDispatcher + kotlinx.coroutines.NonCancellable) {
                val e = engine
                if (onceStop) GenResult("stopped") else if (e == null) GenResult("error", error = "No model is loaded.")
                else try {
                    val pending = StringBuilder(); var shown = 0L
                    val r = e.generate("once-$n", system, listOf(Msg("user", text)), opts) { kind, piece ->
                        if (onceStop) e.stop()
                        if (kind != "thought") {
                            pending.append(piece)
                            val now = System.nanoTime() / 1_000_000
                            if (now - shown >= 50) { shown = now; onPiece(pending.toString()); pending.clear() }
                        }
                    }
                    if (pending.isNotEmpty()) onPiece(pending.toString())
                    if (onceStop) r.copy(stop = "stopped", error = "") else r
                } catch (t: Throwable) { GenResult("error", error = t.message ?: t.toString()) }
            }
        } finally { _s.update { it.copy(working = null) } }
    }

    internal fun stopOnce(what: String) { if (_s.value.working == what) { onceStop = true; engine?.stop() } }

    /** true when it's on its way; false leaves what you wrote where it was. */
    fun send(text: String): Boolean {
        val q = text.trim()
        val c = _s.value.chat ?: return false
        if (q.isEmpty() || _s.value.live != null) return false
        notReady()?.let { fail(it); return false }
        val ch = character(c.character)
        answer(c.copy(messages = c.messages + Msg("user", q),
                      title = when {
                          c.messages.any { it.role == "user" } || c.title !in setOf("New chat", ch?.name) -> c.title
                          ch != null -> "${ch.name}: ${titleFrom(q)}"
                          else -> titleFrom(q)
                      }))
        return true
    }

    /** Ask the last question again. The answer that was there stays until a new one comes. */
    fun tryAgain() {
        val c = _s.value.chat ?: return
        if (_s.value.live != null) return
        val kept = c.messages.dropLastWhile { it.role == "assistant" }
        if (kept.none { it.role == "user" }) return
        notReady()?.let { fail(it); return }
        answer(c.copy(messages = kept), instead = c.messages.drop(kept.size))
    }

    /** The answer ran out of room: ask it to go on, in plain sight. */
    fun goOn() { send(GO_ON) }

    /** Take your last message back into the box to change it. The chat as it was stays
     *  saved until you send the new one. */
    fun editLast() {
        val c = _s.value.chat ?: return
        val at = c.messages.indexOfLast { it.role == "user" }
        if (at < 0 || _s.value.live != null) return
        draft(c.id, c.messages[at].content)
        _s.update { it.copy(chat = c.copy(messages = c.messages.take(at))) }
    }

    /** Whether answers are read out right now: asked at every piece, so the speaker button
     *  works in the middle of one. */
    private fun aloud() = _s.value.settings.speak || _s.value.talking
    @Volatile private var stopAsked = false

    private fun answer(question: Chat, instead: List<Msg> = emptyList()) {
        speaker.hush()
        val p = persona(question.persona)
        val ch = character(question.character)
        // character mode: the character's instructions and dials; otherwise the personality's
        val asksFile = ch == null && question.doc.isNotEmpty()
        val system = if (ch != null) Characters.prompt(ch, question.memory, aloud()) else if (asksFile) Docs.SYSTEM else p.prompt
        val voice = ch?.voice ?: p.voice
        val opts = GenOptions(ch?.temperature ?: if (asksFile) 0.2f else p.temperature, p.topP, 40, ch?.maxTokens ?: p.maxTokens,
                              question.thinking.ifBlank { if (ch != null) "off" else p.thinking })
        val asked = question.copy(updated = System.currentTimeMillis())
        stopAsked = false
        _s.update { it.copy(chat = asked, live = Live(chatId = asked.id, status = "reading…")) }
        if (instead.isEmpty()) save { store.save(asked) }
        viewModelScope.launch {
            val thought = StringBuilder()
            val answer = StringBuilder()
            var shown = 0L
            // a chat about a file: the model gets the passages that bear on the question with it.
            // They go into this one turn and not into the chat, or a few questions would fill it.
            var sources = emptyList<Source>()
            var read = ""
            var given = asked.messages
            var lost = false
            if (asksFile) withContext(Dispatchers.Default) {
                val doc = withContext(files) { store.docs.get(asked.doc) }
                val at = given.indexOfLast { it.role == "user" }
                if (doc == null) lost = true
                else if (at >= 0) {
                    val q = given[at].content
                    val before = given.take(at)
                    if (q == GO_ON) before.lastOrNull { it.sources.isNotEmpty() }?.let { sources = it.sources; read = it.read }
                    if (sources.isEmpty()) {
                        val room = _s.value.context * 45 / 100
                        val last = before.lastOrNull { it.role == "user" }?.content.orEmpty()
                        val others = StringBuilder()
                        if (!Docs.aboutAll(q) && !Docs.readWhole(doc, room)) {
                            _s.update { it.copy(live = Live(asked.id, status = "searching the file…")) }
                            withContext(engineDispatcher) { if (!stopAsked) runCatching {
                                engine?.generate("words-${System.nanoTime()}", Docs.WORDS_SYSTEM, listOf(Msg("user", (if (last.isEmpty()) "" else "Before: ${last.take(300)}\n") + "Question: ${q.take(600)}")),
                                    GenOptions(0.2f, 0.95f, 40, Docs.WORDS_ROOM, "off")) { kind, piece -> if (stopAsked) engine?.stop(); if (kind != "thought") others.append(piece) }
                            } }
                            _s.update { it.copy(live = Live(asked.id, status = "reading…")) }
                        }
                        val f = Docs.find(doc, q, last, room, others.toString())
                        sources = Docs.sources(doc, f)
                        read = when (f.how) {
                            Docs.How.ALL -> "It read the whole file."
                            Docs.How.MATCHED -> "It read ${f.passages.size} of the file's ${f.total} parts: the ones with your question's words."
                            Docs.How.SAMPLED -> "It read ${f.passages.size} of the file's ${f.total} parts, spread through it. The rest it hasn't seen."
                        }
                    }
                    given = before + given[at].copy(content = Docs.ask(doc, sources, q))
                }
            }
            val result = if (lost) GenResult("error", error = "The file's text isn't on the phone any more. Add the file again.") else withContext(engineDispatcher) {
                val e = engine
                if (stopAsked) GenResult("stopped") else if (e == null) GenResult("error", error = "No model is loaded.")
                else try {
                    e.generate(if (asksFile) "${asked.id}#${asked.messages.size}-${System.nanoTime()}" else asked.id, system, given, opts) { kind, piece ->
                        if (stopAsked) e.stop()  // a stop pressed before the engine had begun
                        if (kind == "thought") thought.append(piece) else {
                            answer.append(piece)
                            if (aloud()) speaker.feed(piece, voice)
                        }
                        // the screen is told 20 times a second, not at every word: drawing a long
                        // answer again for each one slows the phone that's writing it
                        val now = System.nanoTime() / 1_000_000
                        if (now - shown >= 50) {
                            shown = now
                            _s.update { s -> s.copy(live = Live(asked.id, thought.toString(), answer.toString())) }
                        }
                    }
                } catch (t: Throwable) {
                    GenResult("error", error = t.message ?: t.toString())
                }
            }
            val stopped = result.stop == "stopped" || stopAsked
            if (stopped) speaker.hush() else if (aloud()) speaker.finish(voice)
            val reply = Msg("assistant", answer.toString().trim(), thought.toString().trim(),
                            stats = result.summary(), stopped = stopped,
                            cut = if (!stopped && result.stop in setOf("length", "context") && result.genTokens > 0) result.stop else "",
                            sources = sources, read = read)
            val new = if (reply.content.isNotEmpty() || reply.thought.isNotEmpty()) listOf(reply) else instead
            // the chat as it is now, not as it was when asked: its name, story memory or
            // personality may have been changed while this was written
            val now = _s.value.chat?.takeIf { it.id == asked.id } ?: withContext(files) { store.chat(asked.id) } ?: asked
            val done = now.copy(messages = asked.messages + new, updated = System.currentTimeMillis())
            _s.update { it.copy(chat = if (it.chat?.id == done.id) done else it.chat, live = null) }
            save { store.save(done) }
            if (result.error.isNotEmpty()) fail(result.error)
        }
    }

    fun stop() {
        stopAsked = true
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
        notReady()?.let { fail(it); return }
        if (tools.state.value.dump != null) return
        if (!holdSound { if (_s.value.talking) { endTalk(); _s.update { it.copy(notice = "Talk ended: another app needed the sound.") } } }) {
            fail("Another app is using the sound (a call?). Try Talk again when it's done.")
            return
        }
        talkReady = false
        sending = false
        ears.beginConversation()
        _s.update { it.copy(talking = true, talkPhase = "starting", heard = "") }
        // IO: the microphone loop blocks its thread for as long as Talk lasts
        talkJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                ears.warm(_s.value.settings.pause)
                speaker.warm()
                talkReady = true
                ears.converse(
                    pauseS = { _s.value.settings.pause },
                    paused = { sending || _s.value.live != null || speaker.busy() },
                    onSpeech = { now -> _s.update { it.copy(talkPhase = if (now && it.talking) "hearing" else phase(it)) } },
                    onHeard = { said ->
                        sending = true  // the mic is set aside from this moment, not from when the model starts
                        _s.update { it.copy(heard = said, talkPhase = "thinking") }
                        viewModelScope.launch(Dispatchers.Main) {
                            try { if (_s.value.talking) send(said) } finally { sending = false }
                        }
                    })
            } catch (t: Throwable) {
                fail("Talk stopped: ${t.message ?: t}")
            } finally {
                talkReady = false
                sending = false
                releaseSound()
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
        if (_s.value.live != null) stop() else speaker.hush()
    }

    // Talk asks Android for the sound: music pauses while it lasts, and a phone call ends it
    private val audio by lazy { getApplication<Application>().getSystemService(android.media.AudioManager::class.java) }
    private var sound: android.media.AudioFocusRequest? = null

    internal fun holdSound(lost: () -> Unit): Boolean {
        val r = android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ASSISTANT)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setOnAudioFocusChangeListener { change ->
                if (change == android.media.AudioManager.AUDIOFOCUS_LOSS ||
                    change == android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) viewModelScope.launch(Dispatchers.Main) { lost() }
            }.build()
        val ok = audio.requestAudioFocus(r) == android.media.AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (ok) sound = r
        return ok
    }

    internal fun releaseSound() { sound?.let { audio.abandonAudioFocusRequest(it) }; sound = null }

    fun endTalk() {
        ears.endConversation()
        if (_s.value.live != null) stop() else speaker.hush()
        _s.update { it.copy(talking = false, talkPhase = "", heard = "") }
    }

    // ------------------------------------------------------------ voice
    fun listen() {
        if (_s.value.listening || _s.value.talking || _s.value.live != null || tools.state.value.dump != null) return
        notReady()?.let { fail(it); return }
        speaker.hush()
        dropHeard = false
        ears.beginRecording()  // now, not when the thread starts: a quick tap's stop comes after this
        _s.update { it.copy(listening = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val held = System.currentTimeMillis()
            val heard = try { ears.record() } catch (t: Throwable) {
                fail("The microphone didn't work: ${t.message}")
                null
            }
            _s.update { it.copy(listening = false, transcribing = false) }
            when {
                heard == null || dropHeard -> {}
                heard.isNotBlank() -> withContext(Dispatchers.Main) {
                    // if it can't be sent, what you said isn't lost: it's in the box
                    if (!send(heard)) _s.value.chat?.let { draft(it.id, heard) }
                }
                // held a while and nothing came of it: say so, rather than do nothing
                System.currentTimeMillis() - held > 800 ->
                    _s.update { it.copy(notice = "I didn't catch any words. Hold the mic, talk, then let go.") }
            }
        }
    }

    @Volatile private var dropHeard = false

    fun micRefused() = fail("Phosphor U needs the microphone to listen. You can allow it in " +
        "Android's settings for the app; everything you say stays on this phone.")

    fun stopListening() {
        _s.update { it.copy(transcribing = it.listening) }
        ears.stop()
    }

    // ------------------------------------------------------------ personalities, settings
    fun savePersona(p: Persona) = save { store.savePersona(p) }
    fun deletePersona(id: String) = save { store.deletePersona(id) }

    fun saveSettings(s: Settings) {
        speaker.speed = s.speed
        _s.update { it.copy(settings = s) }
        filing.launch {
            try { store.save(s) } catch (e: java.io.IOException) { fail("Couldn't save the settings: ${e.message}") }
        }
    }

    /** The app went to the background: the microphone is never kept open behind your back. */
    fun backgrounded() {
        onScreen = false
        // a brain dump is kept as you speak, so this ends the listening and loses nothing
        if (tools.state.value.dump != null) viewModelScope.launch {
            kotlinx.coroutines.delay(1_000)
            if (!onScreen && tools.state.value.dump != null) tools.endDump()
        }
        if (_s.value.listening) { dropHeard = true; stopListening() }  // held as you left: not sent
        // folding or unfolding hands the app from one display to the other, and it's off the
        // screen for a moment: that isn't leaving
        if (_s.value.talking) viewModelScope.launch {
            kotlinx.coroutines.delay(1_000)
            if (!onScreen && _s.value.talking) endTalk()
        }
    }

    fun foregrounded() { onScreen = true }
    @Volatile private var onScreen = true

    override fun onCleared() {
        tools.close()
        ears.endConversation()
        engine?.stop()
        worker.execute { engine?.unload() }
        worker.shutdown()
        releaseSound()
        speaker.release()
        Thread { ears.release() }.start()  // it may still be writing something down: don't wait here
    }

    // last, on purpose: Kotlin sets a class up from top to bottom, and starting uses all of it
    init { if (preview == null) start(app) }

    companion object {
        const val GO_ON = "Go on from where you stopped."
        const val MAX_CARD = 32 shl 20  // a card PNG is an image; 32 MB is far past any real one

        const val MAX_SHARED = 100_000  // characters from another app: more than any phone model holds

        fun titleFrom(text: String): String {
            val line = text.lineSequence().first().trim()
            return if (line.length <= 40) line else line.take(40).substringBeforeLast(' ') + "…"
        }
    }
}
