// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import org.catetech.phosphor.u.data.Fact
import org.catetech.phosphor.u.data.Instant
import org.catetech.phosphor.u.data.Instant.Do
import org.catetech.phosphor.u.data.Memory
import org.catetech.phosphor.u.data.Vault
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/** What the app works out itself, what it remembers, and the locked backup. */
class InstantTest {
    // Thursday 31 December 2026, 3:42 in the afternoon
    private val now = ZonedDateTime.of(2026, 12, 31, 15, 42, 0, 0, ZoneId.of("America/New_York"))
    private fun a(q: String) = Instant.answer(q, now, Locale.US)
    private fun t(q: String) = a(q)?.text

    @Test fun sums() {
        assertEquals("2 + 2 = 4", t("what is 2+2?"))
        assertEquals("12 × 4 = 48", t("12 x 4"))
        assertEquals("1,234 × 5 = 6,170", t("What's 1,234 times 5"))
        assertEquals("(3 + 4) × 2 = 14", t("(3 + 4) * 2"))
        assertEquals("10 ÷ 4 = 2.5", t("10 divided by 4"))
        assertEquals("2^10 = 1,024", t("2^10 ="))
        assertEquals("√144 = 12", t("square root of 144"))
        assertEquals("50 + 10% = 55", t("50 + 10%"))
        assertEquals("200 − 15% = 170", t("what is 200 minus 15 percent"))
        assertEquals("0.1 + 0.2 = 0.3", t("0.1 + 0.2"))
        assertEquals("7 − 10 = -3", t("7 - 10"))
        assertEquals("You can't divide by zero.", t("what is 5/0"))
        assertEquals("3 × -2 = -6", t("3 * -2"))
        assertEquals("19.99 × 3 = 59.97", t("\$19.99 * 3"))
    }
    @Test fun whatOnlyLooksLikeASumIsLeftToTheModel() {
        for (q in listOf("12/25", "555-1234", "2026-12-31", "what is love", "42", "what is 42", "3,5 + 1", "I have 2 + 2 cats", "what is 2 +", "1/2 cup of sugar or 2/3",
                         "time", "date", "5", "-5", "what is the meaning of 2+2 in the bible", "c++", "2 ++ 2 == 5", "a + b"))
            assertNull(q, a(q))
        assertNull(a("what is 2+2\nand why"))
        assertNull(a("1+".repeat(100) + "1"))
        assertEquals("12 ÷ 25 = 0.48", t("what is 12/25"))
        assertEquals("12 ÷ 4 = 3", t("12 / 4"))
    }
    @Test fun percentages() {
        assertEquals("15% of 240 = 36", t("15% of 240"))
        assertEquals("15% of 240 = 36", t("What is 15 percent of 240?"))
        assertEquals("A 20% tip on 45.50 is 9.10. With the tip: 54.60.", t("20% tip on \$45.50"))
        assertEquals("A 18% tip on 60.00 is 10.80. With the tip: 70.80.", t("tip on 60 at 18%"))
        assertEquals("30 is 25% of 120.", t("30 is what percent of 120"))
        assertEquals("30 is 25% of 120.", t("what percentage of 120 is 30?"))
    }
    @Test fun units() {
        assertEquals("5 miles = 8.047 kilometers", t("5 miles in km"))
        assertEquals("72 °F = 22.2 °C", t("72 f to c"))
        assertEquals("100 °C = 212 °F", t("convert 100 celsius to fahrenheit"))
        assertEquals("1 US gallon = 16 US cups", t("how many cups in a gallon?"))
        assertEquals("180 pounds = 81.65 kilograms", t("180 lbs in kg"))
        assertEquals("6 feet = 182.9 centimeters", t("6 ft to cm"))
        assertEquals("90 minutes = 1.5 hours", t("90 minutes in hours"))
        assertEquals("65 mph = 104.6 km/h", t("65 mph to km/h"))
        assertEquals("1 kilometer = 0.6214 miles", t("what is 1 km in miles"))
        assertEquals("2,500 grams = 5.512 pounds", t("2,500 g to lb"))
        for (q in listOf("5 miles in sink", "5 kg in km", "2 cups in the sink", "3 m to go", "5 miles in miles", "a man in a hat", "one to one")) assertNull(q, a(q))
    }
    @Test fun theClock() {
        assertEquals("It's 3:42 PM.", t("What time is it?"))
        assertEquals("Today is Thursday, December 31, 2026.", t("what's the date"))
        assertEquals("Today is Thursday, December 31, 2026.", t("What day is it today?"))
    }
    @Test fun theCalendar() {
        assertEquals("14 days until Thursday, January 14, 2027 (2 weeks).", t("how many days until January 14th"))
        assertEquals("1 day until Friday, January 1, 2027.", t("days until new year's day"))
        assertEquals("359 days until Saturday, December 25, 2027 (51 weeks and 2 days).", t("how long until christmas"))
        assertEquals("That's today: Thursday, December 31, 2026.", t("how many days until 12/31"))
        assertEquals("6 days since Friday, December 25, 2026.", t("how many days since christmas"))
        assertEquals("July 4, 2027 is a Sunday.", t("what day of the week is july 4"))
        assertEquals("June 6, 1944 was a Tuesday.", t("what day was June 6, 1944?"))
        assertEquals("January 14, 2027 is a Thursday.", t("what day is 2027-01-14"))
        assertEquals("87 days until Sunday, March 28, 2027 (12 weeks and 3 days).", t("how many days until easter"))
        assertNull(a("how many days until I retire")); assertNull(a("how many days until february 30"))
    }
    @Test fun easterIsReckonedRight() {
        for ((y, m, d) in listOf(Triple(2024, 3, 31), Triple(2025, 4, 20), Triple(2026, 4, 5), Triple(2027, 3, 28), Triple(2038, 4, 25), Triple(1961, 4, 2)))
            assertEquals(LocalDate.of(y, m, d), Instant.easter(y))
        assertEquals(LocalDate.of(2027, 2, 10), Instant.date("ash wednesday", now.toLocalDate(), Locale.US))
        assertEquals(LocalDate.of(2027, 11, 25), Instant.date("thanksgiving", now.toLocalDate(), Locale.US))
    }
    @Test fun dayFirstWhereThatsTheCustom() {
        assertEquals(LocalDate.of(2027, 3, 4), Instant.date("3/4", now.toLocalDate(), Locale.US))
        assertEquals(LocalDate.of(2027, 4, 3), Instant.date("3/4", now.toLocalDate(), Locale.UK))
        assertEquals(LocalDate.of(2027, 1, 14), Instant.date("14 January", now.toLocalDate(), Locale.UK))
    }
    @Test fun aDateInASentence() {
        val d = now.toLocalDate()
        assertEquals(LocalDate.of(2027, 1, 14), Instant.dateIn("Nora has her recital on January fourteenth... on Jan 14th at six", d, Locale.US))
        assertEquals(LocalDate.of(2027, 1, 2), Instant.dateIn("Call the roofer before it rains on Saturday", d, Locale.US))
        assertEquals(d.plusDays(1), Instant.dateIn("back up the phone tomorrow", d, Locale.US))
        assertNull(Instant.dateIn("The app needs a better first screen", d, Locale.US))
        assertNull(Instant.dateIn("May I have marching orders", d, Locale.US))
    }
    @Test fun timers() {
        assertEquals(Do.Timer(600), a("set a timer for 10 minutes")?.act)
        assertEquals("Timer set for 1 hour 30 minutes.", t("Set a timer for an hour and a half"))
        assertEquals(Do.Timer(5400), a("timer 1 hour 30 minutes")?.act)
        assertEquals(Do.Timer(300), a("5 minute timer")?.act)
        assertEquals(Do.Timer(300), a("start a five-minute timer")?.act)
        assertEquals(Do.Timer(1800), a("Please set a timer for half an hour.")?.act)
        assertEquals(Do.Timer(45), a("timer for 45 seconds")?.act)
        assertEquals(Do.Timer(150), a("set a timer for 2 minutes and 30 seconds")?.act)
        for (q in listOf("set a timer", "how do timers work", "set a timer for the pasta", "timer for 3 days and 2 hours", "set a timer for 0 minutes"))
            assertNull(q, a(q)?.act as? Do.Timer)
    }
    @Test fun alarms() {
        assertEquals(Do.Alarm(6, 30), a("set an alarm for 6:30 am")?.act)
        assertEquals("Alarm set for 6:30 AM.", t("wake me up at 6:30 am"))
        assertEquals(Do.Alarm(19, 0), a("set an alarm for 7")?.act)        // it's 3:42 pm: the next 7 is this evening
        assertEquals(Do.Alarm(3, 0), a("alarm at 3")?.act)                 // 3 pm has gone: 3 in the morning
        assertEquals(Do.Alarm(21, 15), a("set an alarm for 9:15 pm")?.act)
        assertEquals(Do.Alarm(7, 0), a("wake me at 7 in the morning")?.act)
        assertEquals(Do.Alarm(12, 0), a("set an alarm for noon")?.act)
        assertEquals(Do.Alarm(0, 0), a("set an alarm for 12 am")?.act)
        assertEquals(Do.Alarm(18, 5), a("set an alarm for 18:05")?.act)
        for (q in listOf("set an alarm for 25:00", "set an alarm for 7:75", "set an alarm for 13 pm", "set an alarm", "wake me up before you go-go")) assertNull(q, a(q))
    }
    @Test fun rememberingIsAskedForInPlainWords() {
        assertEquals(Do.Remember("I'm vegetarian"), a("Remember that I'm vegetarian.")?.act)
        assertEquals(Do.Remember("My daughter's name is Nora"), a("please remember my daughter's name is Nora")?.act)
        for (q in listOf("Remember when we talked about Rome?", "remember to buy milk", "Remember the Alamo?", "remember me", "do you remember my name",
                         "Remember how it ended", "remember", "remember that"))
            assertNull(q, a(q))
    }

    // -- About you
    @Test fun whatYouToldItGoesWithTheInstructionsNewestKept() {
        val few = listOf(Fact("1", "I'm vegetarian"), Fact("2", "I live in North Carolina"))
        val f = Memory.frame("Be brief.", few, now, Locale.US)
        assertTrue(f.startsWith("Be brief.\n\nToday is Thursday, December 31, 2026.\n\nWhat the person")); assertTrue(f.endsWith("- I'm vegetarian\n- I live in North Carolina"))
        assertEquals("Today is Thursday, December 31, 2026.", Memory.frame("", emptyList(), now, Locale.US))
        assertEquals("Be brief.", Memory.frame("Be brief.", emptyList(), null))
        val many = (1..60).map { Fact("$it", "Fact number $it about me, which is fairly long as these things go") }
        val g = Memory.frame("", many, null)
        assertTrue("number 60 " in g); assertFalse("number 1 " in g); assertTrue(g.length < 1600)
    }
    @Test fun nothingIsRememberedTwiceAndTheListHasAnEnd() {
        var l = Memory.add(emptyList(), "  I'm   vegetarian ", "a")!!
        assertEquals("I'm vegetarian", l.single().text)
        assertSame(l, Memory.add(l, "im vegetarian!", "b")); assertSame(l, Memory.add(l, "  ", "c"))
        repeat(Memory.MOST - 1) { l = Memory.add(l, "fact $it", "f$it")!! }
        assertNull(Memory.add(l, "one too many", "z")); assertEquals(Memory.LONGEST, Memory.clean("x".repeat(999)).length)
    }

    // -- the locked backup
    private fun lock(text: String, pass: String) = Vault.lock(text.toByteArray(), pass.toCharArray(), memoryKiB = 1024, passes = 1)
    @Test fun aLockedBackupOpensOnlyWithItsPassphrase() {
        val locked = lock("the chats", "correct horse")
        assertTrue(Vault.isLocked(locked)); assertFalse(Vault.isLocked("PK\u0003\u0004 a plain zip".toByteArray()))
        assertFalse("the chats" in String(locked, Charsets.ISO_8859_1))
        assertEquals("the chats", String(Vault.unlock(locked, "correct horse".toCharArray())))
        assertThrows(Vault.WrongPassphrase::class.java) { Vault.unlock(locked, "correct horsf".toCharArray()) }
        assertFalse(lock("the chats", "correct horse").contentEquals(locked))  // a new salt each time
    }
    @Test fun aChangedFileIsNoticed() {
        val locked = lock("the chats, all of them", "pw")
        for (at in listOf(locked.size - 1, locked.size / 2 + 20, 40, 30)) {  // the text, the nonce, the salt
            val bad = locked.copyOf().also { it[at] = (it[at] + 1).toByte() }
            assertThrows(Vault.WrongPassphrase::class.java) { Vault.unlock(bad, "pw".toCharArray()) }
        }
        // the settings in its head can't be turned up to stall the phone, or changed at all
        val greedy = locked.copyOf().also { it[19] = 0x7f }
        assertEquals("it's damaged", assertThrows(java.io.IOException::class.java) { Vault.unlock(greedy, "pw".toCharArray()) }.message)
        assertThrows(java.io.IOException::class.java) { Vault.unlock(locked.copyOf(30), "pw".toCharArray()) }
        assertTrue("newer" in assertThrows(java.io.IOException::class.java) { Vault.unlock(locked.copyOf().also { it[18] = 2 }, "pw".toCharArray()) }.message!!)
    }
    @Test fun theRealSettingsWork() {  // 64 MB and three passes, as on the phone
        val t = System.nanoTime()
        val locked = Vault.lock(ByteArray(100_000) { it.toByte() }, "a long passphrase".toCharArray())
        assertEquals(100_000, Vault.unlock(locked, "a long passphrase".toCharArray()).size)
        println("Argon2id twice at 64 MiB, 3 passes: ${(System.nanoTime() - t) / 1_000_000} ms")
    }
}
