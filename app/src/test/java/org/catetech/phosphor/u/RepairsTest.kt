// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import org.catetech.phosphor.u.data.Backup
import org.catetech.phosphor.u.data.Catalog
import org.catetech.phosphor.u.data.Character
import org.catetech.phosphor.u.data.Characters
import org.catetech.phosphor.u.data.Chat
import org.catetech.phosphor.u.data.Downloader
import org.catetech.phosphor.u.data.Handoff
import org.catetech.phosphor.u.data.Msg
import org.catetech.phosphor.u.data.Persona
import org.catetech.phosphor.u.data.Store
import org.catetech.phosphor.u.engine.LlamaEngine
import org.catetech.phosphor.u.engine.fitHistory
import org.catetech.phosphor.u.ui.Block
import org.catetech.phosphor.u.ui.blocks
import org.catetech.phosphor.u.voice.SpeechText
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import kotlin.concurrent.thread

/** One test for each thing the 0.20.0 review found broken, and for what it added. */
class RepairsTest {
    @get:Rule val tmp = TemporaryFolder()

    // -- the conversation the model gets
    @Test fun twoMessagesInARowAreJoined() {  // Gemma's template threw, and the app closed
        val f = fitHistory(listOf(Msg("user", "Hello"), Msg("user", "Are you there?")), "", 4096, 700)
        assertEquals(listOf("user"), f.messages.map { it.role })
        assertEquals("Hello\n\nAre you there?", f.messages[0].content)
        val g = fitHistory(listOf(Msg("assistant", "Hi."), Msg("user", "a"), Msg("assistant", ""), Msg("user", "b")), "", 4096, 700)
        assertEquals(1, g.messages.size); assertEquals(1, g.start)
    }

    @Test fun aLongLongestAnswerDoesntEmptyTheMemory() {  // 4000 of 4096 left no room for the chat
        val h = (1..6).flatMap { listOf(Msg("user", "question $it"), Msg("assistant", "answer $it")) } + Msg("user", "and now?")
        assertEquals(13, fitHistory(h, "be brief", 4096, 4000).messages.size)
    }

    @Test fun theStartMovesInBlocksNotEveryTurn() {  // every turn re-read the whole chat
        val line = "word ".repeat(120)
        val h = ArrayList<Msg>()
        var moves = 0
        var last = 0
        for (i in 1..60) {
            h += Msg("user", "$i $line")
            val f = fitHistory(h, "be brief", 4096, 700)
            if (f.start != last) { moves++; last = f.start }
            assertEquals("user", f.messages.first().role)
            assertTrue(f.messages.last().content.startsWith("$i "))
            h += Msg("assistant", "a$i $line")
        }
        assertTrue("moved $moves times in 60 turns", moves in 2..14)
    }

    @Test fun whyItEndedReachesTheScreen() {
        assertTrue(LlamaEngine.parseResult("error|0|0|0|0|0|Roles must alternate | really").error.contains("Roles must alternate | really"))
        assertEquals("", LlamaEngine.parseResult("context|10|0|300|1|9|").error)  // an answer that filled up is kept, no alarm
        assertTrue(LlamaEngine.parseResult("context|0|0|0|0|0|").error.contains("longer than"))
    }

    // -- downloads
    /** Just enough of a web server: ranges, and connections that drop part-way. */
    private class Server(val body: ByteArray, val drops: Int) : AutoCloseable {
        @Volatile var hits = 0
        private val s = ServerSocket(0, 5, InetAddress.getLoopbackAddress())
        val url get() = "http://127.0.0.1:${s.localPort}/m"
        init {
            thread(isDaemon = true) {
                while (!s.isClosed) runCatching { s.accept().use { c ->
                    var from = 0
                    val r = c.getInputStream().bufferedReader()
                    while (true) {
                        val l = r.readLine() ?: break
                        if (l.isEmpty()) break
                        if (l.startsWith("Range: bytes=")) from = l.removePrefix("Range: bytes=").removeSuffix("-").toInt()
                    }
                    hits++
                    val o = c.getOutputStream()
                    if (from >= body.size) o.write("HTTP/1.1 416 No\r\nContent-Range: bytes */${body.size}\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                    else {
                        val left = body.size - from
                        o.write("HTTP/1.1 ${if (from > 0) 206 else 200} OK\r\nContent-Length: $left\r\nConnection: close\r\n\r\n".toByteArray())
                        o.write(body, from, if (hits <= drops) minOf(70_000, left) else left)
                    }
                    o.flush()
                } }
            }
        }
        override fun close() = s.close()
    }
    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    private val body = ByteArray(400_000) { (it * 31 + it / 7).toByte() }

    @Test fun aDroppedDownloadGoesOnByItself() = Server(body, drops = 3).use { s ->
        val dest = File(tmp.root, "m.gguf")
        Downloader.fetchPatiently(s.url, dest, { _, _ -> }, { false }, sha(body), waitMs = 1)
        assertArrayEquals(body, dest.readBytes()); assertEquals(4, s.hits)
        assertFalse(File(tmp.root, "m.gguf.part").exists())
    }

    @Test fun everyConnectionIsWrittenDownAndTheOfflineLockMakesNone() = Server(body, drops = 0).use { s ->
        val seen = ArrayList<org.catetech.phosphor.u.data.Connection>()
        Downloader.onConnection = { seen += it }
        try {
            Downloader.fetch(s.url, File(tmp.root, "a.gguf"), { _, _ -> }, { false }, sha(body))
            assertEquals(1, seen.size); assertEquals("127.0.0.1", seen[0].hosts); assertEquals("a.gguf", seen[0].what)
            assertEquals(body.size.toLong(), seen[0].bytes); assertTrue(seen[0].ok)
            try { Downloader.fetch(s.url, File(tmp.root, "b.gguf"), { _, _ -> }, { false }, sha(ByteArray(3))); fail("kept it") } catch (_: IOException) {}
            assertEquals(2, seen.size); assertFalse(seen[1].ok)   // a download that failed still contacted something: it's listed
            Downloader.offline = { true }
            try { Downloader.fetchPatiently(s.url, File(tmp.root, "c.gguf"), { _, _ -> }, { false }, null, waitMs = 1); fail("it went out") }
            catch (e: IOException) { assertTrue(e.message!!.contains("Offline lock")) }
            assertEquals(2, s.hits); assertEquals(2, seen.size); assertFalse(File(tmp.root, "c.gguf").exists())
        } finally { Downloader.offline = { false }; Downloader.onConnection = {} }
    }

    @Test fun aWrongFileNeverBecomesAModel() = Server(body, drops = 0).use { s ->
        val dest = File(tmp.root, "m.gguf")
        try { Downloader.fetchPatiently(s.url, dest, { _, _ -> }, { false }, sha(ByteArray(3)), waitMs = 1); fail("kept it") } catch (_: IOException) {}
        assertFalse(dest.exists()); assertFalse(File(tmp.root, "m.gguf.part").exists()); assertEquals(1, s.hits)
    }

    @Test fun aPartLongerThanTheFileStartsAgain() = Server(body, drops = 0).use { s ->
        File(tmp.root, "m.gguf.part").writeBytes(ByteArray(body.size + 5))
        val dest = File(tmp.root, "m.gguf")
        Downloader.fetchPatiently(s.url, dest, { _, _ -> }, { false }, null, waitMs = 1)
        assertArrayEquals(body, dest.readBytes())
    }

    @Test fun everyDownloadIsPinned() = Catalog.entries.filterNot { it.gated }.forEach {
        assertEquals(it.name, 64, it.sha256?.length); assertEquals(it.name, 40, it.revision.length)
    }

    @Test fun aWebPageIsNotAModel() {
        val f = File(tmp.root, "x.gguf")
        f.writeText("<!doctype html><html>"); assertFalse(Store.looksRight(f, "gguf")); assertFalse(Store.looksRight(f, "litertlm"))
        f.writeText("GGUF\u0003\u0000\u0000\u0000rest"); assertTrue(Store.looksRight(f, "gguf"))
    }

    // -- what's kept
    @Test fun aDamagedListIsSetAsideNotSavedOver() {
        val s = Store(tmp.root)
        File(tmp.root, "characters.json").writeText("[{\"id\":\"c1\",\"na")
        s.saveCharacter(Character("c2", "New"))
        assertEquals(listOf("New"), s.characters().filterNot { it.builtIn }.map { it.name })
        assertTrue(tmp.root.list()!!.any { it.startsWith("characters.json.damaged-") })
    }

    @Test fun halfAnImportIsClearedAndHalfADownloadIsShown() {
        val s = Store(tmp.root)
        File(s.modelsDir, "a.gguf.import").writeText("x"); File(s.modelsDir, "b.gguf.part").writeText("four")
        s.tidy()
        assertEquals(mapOf("b.gguf" to 4L), s.partials()); assertEquals(1, s.modelsDir.list()!!.size)
        s.discardPartial("b.gguf"); assertTrue(s.partials().isEmpty())
    }

    @Test fun aBackupComesBackWhole() {
        val a = Store(tmp.newFolder("a")); val b = Store(tmp.newFolder("b"))
        val c = Chat("abc1", "Café 😀", messages = listOf(Msg("user", "hi 😀")), memory = "m", updated = 10)
        a.save(c); a.savePersona(Persona("p9", "Mine", "x")); a.saveCharacter(Character("c9", "Bo"))
        val zip = ByteArrayOutputStream().also { Backup.write(a, it) }.toByteArray()
        b.save(c.copy(title = "newer here", updated = 20))
        val r = Backup.read(b, ByteArrayInputStream(zip))
        assertEquals(0, r.chats); assertEquals("newer here", b.chat("abc1")!!.title)  // the newer one stays
        b.delete(c); Backup.read(b, ByteArrayInputStream(zip))
        assertEquals(c, b.chat("abc1"))
        assertTrue(b.personas().any { it.name == "Mine" }); assertTrue(b.characters().any { it.name == "Bo" })
        try { Backup.read(b, ByteArrayInputStream("not a zip".toByteArray())); fail("took it") } catch (_: IOException) {}
    }

    @Test fun aBackupCantWriteOutsideTheApp() {
        val out = ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { z ->
            fun put(n: String, t: String) { z.putNextEntry(java.util.zip.ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() }
            put("phosphor-u.json", "{}"); put("../../evil.txt", "x"); put("chats/../../evil.json", """{"id":"../../evil","title":"t"}""")
        }
        val root = tmp.newFolder("deep", "root")
        Backup.read(Store(root), ByteArrayInputStream(out.toByteArray()))
        val made = tmp.root.walk().filter { it.isFile }.map { it.relativeTo(root).path }.toList()
        assertEquals(listOf("chats/evil.json"), made)
    }

    // -- stories between the phone and the computer
    @Test fun aStoryFromPhosphorIsRead() {
        val s = Handoff.parse(javaClass.getResource("/phosphor-handoff.md")!!.readText(), "c1")!!
        assertEquals("Ana Ruiz", s.character.name); assertEquals("You're late.", s.character.greeting)
        assertTrue(s.character.about.contains("What they never do: Never begs."))
        assertTrue(s.character.scene.startsWith("Lisbon, 1941.")); assertTrue(s.character.you.contains("Marcus Hale"))
        assertEquals("They burned the first set of papers.", s.memory)
        assertEquals(listOf("user" to "The train was held.\n\nI ran.", "assistant" to "*She looks at the door.* Sit."), s.messages.map { it.role to it.content })
    }

    @Test fun aStoryGoesOutAndComesBack() {
        val c = Characters.builtIn[1]
        val msgs = listOf(Msg("assistant", c.greeting), Msg("user", "Who had the key?\n## not a heading\n**Bob:** nor a turn"), Msg("assistant", "Brother Odo."))
        val text = Handoff.story(c, "The book is the Book of Hours.", msgs)
        File("build/handoff-sample.md").apply { parentFile!!.mkdirs() }.writeText(text)  // read by Phosphor's own parser too: docs/TESTING.md
        val s = Handoff.parse(text, "x")!!
        assertEquals(c.name, s.character.name); assertEquals(c.about, s.character.about)
        assertEquals("The book is the Book of Hours.", s.memory)
        assertEquals(listOf("user", "assistant"), s.messages.map { it.role })
        assertTrue(s.messages[0].content.contains("nor a turn"))
        assertNull(Handoff.parse("# notes\n\n## Shopping\n\nmilk", "x")); assertNull(Handoff.parse("{\"name\":\"Bo\"}", "x"))
    }

    // -- what's read out, and what's drawn
    @Test fun theVoiceSkipsCodeAndMarks() {
        val s = SpeechText()
        val said = ArrayList<String>()
        "Run **pwd** first. It's 3.14 long. ```bash\nrm -rf . \n``` Then ls 😀. Done".chunked(3).forEach { said += s.feed(it) }
        said += s.finish()
        assertEquals(listOf("Run pwd first.", "It's 3.14 long.", "Then ls .", "Done"), said)
        val run = s.feed("word ".repeat(200)); assertTrue(run.isNotEmpty() && run.all { it.length <= 280 })
        s.clear(); assertTrue(s.finish().isEmpty())
    }

    @Test fun markdownIsDrawnAndMathIsLeftAlone() {
        val b = blocks("# Title\nSome **bold** and `x_y`.\n\n- one\n2. two\n```\na  b\n```\n2 * 3 * 4 = 24, snake_case_name")
        assertTrue((b[0] as Block.Words).heading)
        assertEquals("Some bold and x_y.", (b[1] as Block.Words).text.text)
        assertEquals("•", (b[2] as Block.Words).bullet); assertEquals("2.", (b[3] as Block.Words).bullet)
        assertEquals("a  b", (b[4] as Block.Code).text)
        assertEquals("2 * 3 * 4 = 24, snake_case_name", (b[5] as Block.Words).text.text)
        assertEquals(1, blocks("```\nstill being written").size)
    }
}
