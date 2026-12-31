// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.data

import org.catetech.phosphor.u.pixel.Art
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Everything you made, in one zip of plain JSON: chats, your personalities and your
 *  characters, actions, brain dumps, pictures and the text of files you asked about. Not the models (they're big, and you can get them again). Android's own
 *  backup stays off, so this file is the only copy there is, and it's yours to keep.
 *  It isn't encrypted; the screen says so. */
object Backup {
    data class Restored(val chats: Int, val personas: Int, val characters: Int, val others: Int = 0)
    private const val MAX_ENTRY = 64 shl 20  // one chat is text: far past any real one
    private const val MAX_ENTRIES = 100_000

    fun write(store: Store, out: OutputStream): Int {
        val chats = store.chats()
        ZipOutputStream(out).use { zip ->
            fun put(name: String, text: String) { zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray()); zip.closeEntry() }
            put("phosphor-u.json", """{"format":1}""")
            put("personas.json", json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Persona.serializer()), store.personas().filterNot { it.builtIn }))
            put("characters.json", json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Character.serializer()), store.characters().filterNot { it.builtIn }))
            put("memory.json", json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Fact.serializer()), store.facts()))
            put("actions.json", json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Action.serializer()), store.actions().filterNot { it.builtIn }))
            store.notes.all().forEach { put("notes/${it.id}.json", json.encodeToString(Note.serializer(), it)) }
            store.arts.all().forEach { put("arts/${it.id}.json", json.encodeToString(Art.serializer(), it)) }
            for (id in chats.map { it.doc }.filter { it.isNotEmpty() }.distinct())
                store.docs.get(id)?.let { put("docs/$id.json", json.encodeToString(Doc.serializer(), it)) }
            chats.forEach { put("chats/${it.id}.json", json.encodeToString(Chat.serializer(), it)) }
        }
        return chats.size
    }

    /** Adds what's in the backup to what's here. The same chat in both: the newer one is
     *  kept. The whole file is read and understood before anything is saved, and no name
     *  inside it is ever used as a path. */
    fun read(store: Store, input: InputStream): Restored {
        val chats = ArrayList<Chat>()
        var personas = emptyList<Persona>()
        var characters = emptyList<Character>()
        var actions = emptyList<Action>()
        var facts = emptyList<Fact>()
        val notes = ArrayList<Note>()
        val arts = ArrayList<Art>()
        val docs = ArrayList<Doc>()
        var ours = false
        ZipInputStream(input).use { zip ->
            var n = 0
            while (true) {
                val e = zip.nextEntry ?: break
                if (++n > MAX_ENTRIES) throw IOException("there's too much in it")
                if (e.isDirectory) continue
                val known = e.name == "phosphor-u.json" || e.name == "personas.json" || e.name == "characters.json" || e.name == "actions.json" || e.name == "memory.json" ||
                    (e.name.endsWith(".json") && listOf("chats/", "notes/", "arts/", "docs/").any { e.name.startsWith(it) })
                if (!known) continue
                val text = readEntry(zip)
                try {
                    when {
                        e.name == "phosphor-u.json" -> ours = true
                        e.name == "personas.json" -> personas = json.decodeFromString(text)
                        e.name == "characters.json" -> characters = json.decodeFromString(text)
                        e.name == "actions.json" -> actions = json.decodeFromString(text)
                        e.name == "memory.json" -> facts = json.decodeFromString(text)
                        e.name.startsWith("notes/") -> notes += json.decodeFromString<Note>(text)
                        e.name.startsWith("arts/") -> arts += json.decodeFromString<Art>(text)
                        e.name.startsWith("docs/") -> docs += json.decodeFromString<Doc>(text)
                        else -> chats += json.decodeFromString<Chat>(text)
                    }
                } catch (x: IllegalArgumentException) { throw IOException("${e.name} in it is damaged") }
            }
        }
        if (!ours) throw IOException("that isn't a Phosphor U backup")
        var others = 0
        // a file's text goes in before the chat that asks about it
        docs.filter { it.id.isNotBlank() && store.docs.get(it.id) == null }.forEach { store.docs.save(it) }
        notes.filter { n -> n.id.isNotBlank() && (store.notes.get(n.id)?.updated ?: 0) < n.updated }.forEach { store.notes.save(it); others++ }
        arts.filter { a -> a.id.isNotBlank() && (store.arts.get(a.id)?.updated ?: 0) < a.updated }.forEach { store.arts.save(it); others++ }
        if (facts.isNotEmpty()) {  // what the backup knew about you, added to what's here: nothing twice
            var mine = store.facts()
            for (f in facts) mine = Memory.add(mine, f.text, f.id.ifBlank { store.newId() }) ?: break
            if (mine.size != store.facts().size) { others += mine.size - store.facts().size; store.saveFacts(mine) }
        }
        val builtInA = Actions.builtIn.map { it.id }.toSet()
        actions.filter { it.id.isNotBlank() && it.id !in builtInA }.forEach { store.saveAction(it); others++ }
        var kept = 0
        for (c in chats) {
            if (c.id.isBlank()) continue
            val here = store.chat(c.id)
            if (here == null || here.updated < c.updated) { store.save(c); kept++ }
        }
        val builtInP = Personas.builtIn.map { it.id }.toSet()
        val builtInC = Characters.builtIn.map { it.id }.toSet()
        val ps = personas.filter { it.id.isNotBlank() && it.id !in builtInP }.onEach(store::savePersona)
        val cs = characters.filter { it.id.isNotBlank() && it.id !in builtInC }.onEach(store::saveCharacter)
        return Restored(kept, ps.size, cs.size, others)
    }

    private fun readEntry(zip: ZipInputStream): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1 shl 16)
        while (true) {
            val n = zip.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > MAX_ENTRY) throw IOException("something in it is too big")
        }
        return out.toString("UTF-8")
    }
}
