// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import org.catetech.phosphor.u.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 0.21.0's tools, the parts with no phone in them: actions, brain dumps, asking a file. */
class ToolsLogicTest {
    // -- actions
    @Test fun whatModelsWrapAroundAnAnswerIsTakenOff() {
        assertEquals("Hello there.", Actions.clean("\"Hello there.\"", "helo ther"))
        assertEquals("Hello.", Actions.clean("<text>\nHello.\n</text>", "helo"))
        assertEquals("a\nb", Actions.clean("```text\na\nb\n```", "a b"))
        assertEquals("“Yes.”", Actions.clean("“Yes.”", "“yes”"))                     // the text had its own
        assertEquals("\"A\" and \"B\"", Actions.clean("\"A\" and \"B\"", "a and b"))  // not a pair around it all
        assertEquals("```\nls\n```", Actions.clean("```\nls\n```", "```\nls\n```"))
    }
    @Test fun aTextTooLongToComeBackWholeIsRefused() {
        assertTrue(Actions.fits("word ".repeat(1000), 4096)); assertFalse(Actions.fits("word ".repeat(1500), 4096))
        assertTrue(Actions.fits("word ".repeat(1500), 8192))
    }
    @Test fun builtInActionsAreUnique() {
        assertEquals(Actions.builtIn.size, Actions.builtIn.map { it.id }.toSet().size)
        assertTrue("\n\n<text>\nx\n</text>\n\n" in Actions.ask(Actions.builtIn[0], " x "))
    }

    // -- brain dump
    @Test fun aSortedDumpIsRead() {
        val s = Notes.parse("TITLE: Weekend plans\nNOTES:\n- The shed leaks\nTO DO:\n- Call the roofer\n- Buy a tarp\nDATES:\n- Friday: dentist")
        assertEquals("Weekend plans", s.title); assertEquals(listOf("The shed leaks"), s.notes)
        assertEquals(listOf("Call the roofer", "Buy a tarp"), s.todo); assertEquals(listOf("Friday: dentist"), s.dates)
    }
    @Test fun aMessyOneIsReadToo() {
        val s = Notes.parse("**Title:** \"Garage\"\n\n## Notes:\n* one\n**To-Do:**\n1. [ ] Sweep\n- [x] Paint\n**Dates:** none\n- Date: the 4th is a holiday\n")
        assertEquals("Garage", s.title); assertEquals(listOf("one"), s.notes); assertEquals(listOf("Sweep", "Paint"), s.todo)
        assertEquals(listOf("Date: the 4th is a holiday"), s.dates)
        assertTrue(Notes.parse("NOTES:\nTO DO:\nNone\nDATES:\n- N/A").empty)
    }
    @Test fun partsAreJoinedWithoutRepeats() {
        val s = Notes.parse("TITLE: A\nTO DO:\n- Call Bob") + Notes.parse("TITLE: B\nTO DO:\n- call Bob.\n- Mow")
        assertEquals("A", s.title); assertEquals(listOf("Call Bob", "Mow"), s.todo)
        assertEquals("## To do\n\n- [ ] Call Bob\n- [ ] Mow", Notes.write(s))
    }
    @Test fun aThingIsSaidOnceAndNothingIsMadeUp() {  // what Qwen3 1.7B did on 29 December 2026
        val said = "I need to call the roofer about the leak in the shed before Saturday. The kitchen light was lovely."
        val s = Notes.check(Notes.parse("TO DO:\n- Call the roofer about the leak in the shed\n- Keep names, numbers and dates as they were said.\nNOTES:\n" +
            "- Need to call the roofer about the leak in the shed before Saturday\n- The kitchen light was lovely"), said)
        assertEquals(listOf("Need to call the roofer about the leak in the shed before Saturday"), s.todo); assertEquals(listOf("The kitchen light was lovely"), s.notes)
    }
    @Test fun aDateYouSaidIsNeverLost() {  // what Gemma 4 E2B did on 29 December 2026
        val s = Notes.check(Notes.parse("TO DO:\n- get flowers for the recital\n- call Bob on Friday"),
            "Oh and Nora has her recital on January fourteenth at six, I have to get flowers for the recital. I may call Bob on Friday. We march on.")
        assertEquals(listOf("Oh and Nora has her recital on January fourteenth at six, I have to get flowers for the recital."), s.dates)
        val run = Notes.check(Notes.Sorted(notes = listOf("word word")), "word ".repeat(100) + "tomorrow " + "word ".repeat(100))
        assertTrue(run.dates.single().let { "tomorrow" in it && it.length < 210 })
    }
    @Test fun aLongDumpIsCutBetweenSentencesAndNothingIsLost() {
        val said = (1..900).joinToString(" ") { "This is sentence number $it." }
        val parts = Notes.parts(said, 4096)
        assertTrue(parts.size > 1); assertEquals(said, parts.joinToString(" ")); assertTrue(parts.all { it.endsWith(".") })
        val breathless = "word ".repeat(6000).trim()
        assertEquals(breathless.filter { it != ' ' }, Notes.parts(breathless, 2048).joinToString("").filter { it != ' ' })
        assertEquals(0, Notes.parts("  ", 4096).size)
    }

    // -- asking a file
    @Test fun passageNumbersArentReadAloud() {
        assertEquals("Rent is due on the first. A fee applies.", org.catetech.phosphor.u.voice.SpeechText.say("Rent is due on the first [1]. A fee applies [2, 3]."))
    }
    private val none: (ByteArray) -> List<String> = { throw IOException("no pdf here") }
    private fun lease() = Doc("d", "lease.pdf", (1..60).map { p ->
        "Section $p. General terms number $p apply to the premises and to the tenant's use of the common areas. ".repeat(6) + when (p) {
            17 -> "The monthly rent is 1,250 dollars, due on the first day of each month."
            42 -> "Pets: one dog under forty pounds is allowed with a deposit of 300 dollars."
            else -> ""
        } }, paged = true)

    @Test fun theRightPageIsFound() {
        for ((q, page) in listOf("How much is the rent?" to 17, "Can I have a dog?" to 42, "what's the pet deposit" to 42)) {
            val f = Docs.find(lease(), q, "", 1800)
            assertEquals(Docs.How.MATCHED, f.how); assertTrue(q, f.passages.any { it.page == page })
            assertTrue(f.passages.sumOf { org.catetech.phosphor.u.engine.approxTokens(it.text) } < 1800)
        }
    }
    @Test fun otherWordsFindWhatTheQuestionsOwnDont() {
        assertFalse(Docs.find(lease(), "Can I have a cat?", "", 1200).passages.any { it.page == 42 })
        assertTrue(Docs.find(lease(), "Can I have a cat?", "", 1200, "pet, animal, dog").passages.any { it.page == 42 })
    }
    @Test fun aFollowUpRemembersWhatItWasAbout() {
        assertTrue(Docs.find(lease(), "And how much is that?", "Is a dog allowed?", 1800).passages.any { it.page == 42 })
    }
    @Test fun aShortFileIsReadWholeAndAQuestionAboutAllOfALongOneFromAllThroughIt() {
        assertEquals(Docs.How.ALL, Docs.find(Doc("d", "a.txt", listOf("Short. Very short.")), "What is it?", "", 1800).how)
        val f = Docs.find(lease(), "Summarize this", "", 1800)
        assertEquals(Docs.How.SAMPLED, f.how); assertEquals(1, f.passages.first().page); assertTrue(f.passages.last().page > 40)
        assertEquals(Docs.How.SAMPLED, Docs.find(lease(), "zebra xylophone", "", 1800).how)
        assertEquals(Docs.How.MATCHED, Docs.find(lease(), "What does it say about dogs?", "", 1800).how.let { if (it == Docs.How.SAMPLED) Docs.How.MATCHED else it })
    }
    @Test fun splittingLosesNothing() {
        val d = Doc("d", "a", listOf("one two three. ".repeat(200), "x".repeat(3000)))
        assertEquals(d.pages.joinToString("").filter { !it.isWhitespace() }, Docs.split(d).joinToString("") { it.text }.filter { !it.isWhitespace() })
    }
    private fun docx(xml: String) = ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { it.putNextEntry(ZipEntry("word/document.xml")); it.write(xml.toByteArray()); it.closeEntry() } }.toByteArray()
    @Test fun wordAndTextFilesAreRead() {
        val w = Docs.read("i", "a.docx", docx("<w:document><w:p><w:r><w:t>Tom &amp; Jerry</w:t></w:r><w:r><w:t xml:space=\"preserve\"> ran &lt;fast&gt;</w:t></w:r></w:p><w:p><w:tbl/><w:t>Next</w:t></w:p></w:document>"), none)
        assertEquals("Tom & Jerry ran <fast>\nNext", w.pages[0])
        assertEquals("héllo", Docs.read("i", "a.txt", "héllo".toByteArray(), none).pages[0])
        assertEquals("héllo", Docs.read("i", "a.txt", "héllo".toByteArray(Charsets.ISO_8859_1), none).pages[0])
        assertEquals("hi", Docs.read("i", "a.txt", byteArrayOf(-1, -2) + "hi".toByteArray(Charsets.UTF_16LE), none).pages[0])
    }
    @Test fun whatIsntTextIsRefusedInWords() {
        fun why(name: String, b: ByteArray, pdf: (ByteArray) -> List<String> = none) = assertThrows(IOException::class.java) { Docs.read("i", name, b, pdf) }.message!!
        assertTrue("isn't text" in why("a.txt", byteArrayOf(1, 0, 2, 0, 5)))
        assertTrue("scan" in why("a.pdf", "%PDF-1.4".toByteArray()) { listOf(" ", "\n") })
        assertTrue("no text" in why("a.txt", "  ".toByteArray()))
        assertTrue("Word" in why("a.docx", "nope".toByteArray()))
    }

    // -- kept, and in the backup
    @Test fun theBackupHoldsTheNewThingsAndRestoresThem() {
        fun dir() = File.createTempFile("phosphor", "").let { it.delete(); it.mkdirs(); it }
        val a = Store(dir()); val b = Store(dir())
        a.saveAction(Action("x1", "Pirate", "Talk like one")); a.notes.save(Note("n1", "T", "said", "- [ ] do")); a.arts.save(org.catetech.phosphor.u.pixel.Art("p1", "cat", List(256) { it }))
        a.docs.save(Doc("d1", "f.txt", listOf("text"))); a.docs.save(Doc("d2", "loose.txt", listOf("text")))
        a.save(Chat("c1", doc = "d1", docName = "f.txt", messages = listOf(Msg("assistant", "x", sources = listOf(Source(1, "page 1", "t"))))))
        val z = ByteArrayOutputStream().also { Backup.write(a, it) }.toByteArray()
        val r = Backup.read(b, ByteArrayInputStream(z))
        assertEquals(1, r.chats); assertEquals(3, r.others)
        assertEquals("Pirate", b.actions().last().name); assertEquals("said", b.notes.get("n1")!!.said); assertTrue(b.arts.get("p1")!!.sprite)
        assertEquals("text", b.docs.get("d1")!!.pages[0]); assertNull(b.docs.get("d2")); assertEquals("page 1", b.chat("c1")!!.messages[0].sources[0].where)
        a.dropLooseDocs(); assertNotNull(a.docs.get("d1")); assertNull(a.docs.get("d2"))
    }
    @Test fun aChatFrom0200StillOpens() {
        val c = json.decodeFromString<Chat>("""{"id":"a","title":"Old","messages":[{"role":"user","content":"hi","time":1,"stats":"","stopped":false,"cut":""}],"updated":5}""")
        assertEquals("", c.doc); assertTrue(c.messages[0].sources.isEmpty())
    }
}
