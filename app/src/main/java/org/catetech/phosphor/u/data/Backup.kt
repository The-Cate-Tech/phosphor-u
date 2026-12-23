// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Everything you made, in one zip of plain JSON: chats, your personalities and your
 *  characters. Not the models (they're big, and you can get them again). Android's own
 *  backup stays off, so this file is the only copy there is, and it's yours to keep.
 *  It isn't encrypted; the screen says so. */
object Backup {
    data class Restored(val chats: Int, val personas: Int, val characters: Int)
    private const val MAX_ENTRY = 64 shl 20  // one chat is text: far past any real one
    private const val MAX_ENTRIES = 100_000

    fun write(store: Store, out: OutputStream): Int {
        val chats = store.chats()
        ZipOutputStream(out).use { zip ->
            fun put(name: String, text: String) { zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray()); zip.closeEntry() }
            put("phosphor-u.json", """{"format":1}""")
            put("personas.json", json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Persona.serializer()), store.personas().filterNot { it.builtIn }))
            put("characters.json", json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Character.serializer()), store.characters().filterNot { it.builtIn }))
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
        var ours = false
        ZipInputStream(input).use { zip ->
            var n = 0
            while (true) {
                val e = zip.nextEntry ?: break
                if (++n > MAX_ENTRIES) throw IOException("there's too much in it")
                if (e.isDirectory) continue
                val known = e.name == "phosphor-u.json" || e.name == "personas.json" || e.name == "characters.json" ||
                    (e.name.startsWith("chats/") && e.name.endsWith(".json"))
                if (!known) continue
                val text = readEntry(zip)
                try {
                    when {
                        e.name == "phosphor-u.json" -> ours = true
                        e.name == "personas.json" -> personas = json.decodeFromString(text)
                        e.name == "characters.json" -> characters = json.decodeFromString(text)
                        else -> chats += json.decodeFromString<Chat>(text)
                    }
                } catch (x: IllegalArgumentException) { throw IOException("${e.name} in it is damaged") }
            }
        }
        if (!ours) throw IOException("that isn't a Phosphor U backup")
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
        return Restored(kept, ps.size, cs.size)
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
