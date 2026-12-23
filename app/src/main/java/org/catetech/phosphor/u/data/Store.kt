// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.data

import kotlinx.serialization.encodeToString
import java.io.File
import java.security.SecureRandom

/** Everything Phosphor U keeps, as JSON in the app's private storage: nothing leaves the
 *  phone, and Android's backup is off (AndroidManifest.xml). */
class Store(private val root: File) {
    private val chatsDir = File(root, "chats").apply { mkdirs() }
    val modelsDir = File(root, "models").apply { mkdirs() }
    private val lock = Any()

    private fun write(f: File, text: String) = synchronized(lock) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        try {
            // on the storage itself before it takes the old one's place: a phone that dies
            // in between keeps the old one, never an empty one
            java.io.FileOutputStream(tmp).use { it.write(text.toByteArray()); it.fd.sync() }
            if (!tmp.renameTo(f)) throw java.io.IOException("couldn't write ${f.name}")
        } catch (e: java.io.IOException) {
            tmp.delete()
            throw e
        }
    }

    /** A list of yours that can't be read is set aside, not saved over. */
    private inline fun <reified T> list(name: String): List<T> = synchronized(lock) {
        val f = File(root, name)
        if (!f.exists()) return emptyList()
        try { json.decodeFromString<List<T>>(f.readText()) } catch (_: IllegalArgumentException) {
            f.renameTo(File(root, "$name.damaged-${System.currentTimeMillis()}"))
            emptyList()
        }
    }

    /** What an import or a save left half-done when the app was stopped. (A half-finished
     *  download is kept: it can be resumed, and the Models screen shows it.) */
    fun tidy() = synchronized(lock) {
        (modelsDir.listFiles().orEmpty().filter { it.name.endsWith(".import") } +
            chatsDir.listFiles().orEmpty().filter { it.name.endsWith(".tmp") }).forEach { it.delete() }
    }

    /** Half-finished downloads: the model's file name, and how much of it is here. */
    fun partials(): Map<String, Long> = modelsDir.listFiles().orEmpty().filter { it.name.endsWith(".part") }
        .associate { it.name.removeSuffix(".part") to it.length() }

    fun discardPartial(file: String) { File(modelsDir, File(file).name + ".part").delete() }

    // -- a model being loaded: still here at the next start when loading it ended the app
    private val loadingMark = File(root, "loading-model")
    fun markLoading(id: String) { runCatching { loadingMark.writeText(id) } }
    fun clearLoading() { loadingMark.delete() }
    fun wasLoading(): String? = if (loadingMark.exists()) runCatching { loadingMark.readText() }.getOrNull() else null

    // -- chats
    fun chats(): List<Chat> = synchronized(lock) {
        chatsDir.listFiles { f -> f.name.endsWith(".json") }.orEmpty().mapNotNull {
            runCatching { json.decodeFromString<Chat>(it.readText()) }.getOrNull()
        }.sortedByDescending { it.updated }
    }

    fun chat(id: String): Chat? = synchronized(lock) {
        runCatching { json.decodeFromString<Chat>(File(chatsDir, "${safe(id)}.json").readText()) }.getOrNull()
    }

    fun save(chat: Chat) = write(File(chatsDir, "${safe(chat.id)}.json"),
                                 json.encodeToString(Chat.serializer(), chat))

    fun delete(chat: Chat) = synchronized(lock) { File(chatsDir, "${safe(chat.id)}.json").delete() }

    fun newId(): String {
        val b = ByteArray(8)
        SecureRandom().nextBytes(b)
        return b.joinToString("") { "%02x".format(it) }
    }

    // -- personalities: the built-in ones, then yours
    fun personas(): List<Persona> = Personas.builtIn + mine()

    private fun mine(): List<Persona> = list("personas.json")

    fun savePersona(p: Persona) = synchronized(lock) {
        val list = mine().filterNot { it.id == p.id } + p.copy(builtIn = false)
        write(File(root, "personas.json"), json.encodeToString(list))
    }

    fun deletePersona(id: String) = synchronized(lock) {
        write(File(root, "personas.json"), json.encodeToString(mine().filterNot { it.id == id }))
    }

    // -- characters: the built-in ones, then yours
    fun characters(): List<Character> = Characters.builtIn + myCharacters()

    private fun myCharacters(): List<Character> = list("characters.json")

    fun saveCharacter(c: Character) = synchronized(lock) {
        val list = myCharacters().filterNot { it.id == c.id } + c.copy(builtIn = false)
        write(File(root, "characters.json"), json.encodeToString(list))
    }

    fun deleteCharacter(id: String) = synchronized(lock) {
        write(File(root, "characters.json"), json.encodeToString(myCharacters().filterNot { it.id == id }))
    }

    // -- models on this phone
    fun models(): List<ModelFile> = synchronized(lock) {
        modelsDir.listFiles().orEmpty().filter { it.isFile && kindOf(it.name) != null }
            .map { ModelFile(it.name, it.name.substringBeforeLast('.'), it.absolutePath, kindOf(it.name)!!, it.length()) }
            .sortedBy { it.name.lowercase() }
    }

    // -- settings
    fun settings(): Settings = synchronized(lock) {
        runCatching { json.decodeFromString<Settings>(File(root, "settings.json").readText()) }
            .getOrDefault(Settings())
    }

    fun save(s: Settings) = write(File(root, "settings.json"), json.encodeToString(Settings.serializer(), s))

    companion object {
        /** Whether a file really is what its name says: a web page saved as model.gguf isn't. */
        fun looksRight(f: File, kind: String): Boolean {
            val head = ByteArray(8)
            val n = f.inputStream().use { it.read(head) }
            return when (kind) {
                "gguf" -> n >= 4 && String(head, 0, 4, Charsets.ISO_8859_1) == "GGUF"
                else -> n == 8 && !String(head, Charsets.ISO_8859_1).trimStart().startsWith("<")
            }
        }

        fun kindOf(name: String): String? = when {
            name.endsWith(".gguf", true) -> "gguf"
            name.endsWith(".litertlm", true) || name.endsWith(".task", true) -> "litertlm"
            else -> null
        }
        private fun safe(id: String) = id.filter { it.isLetterOrDigit() }.take(32)
    }
}
