// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.data

import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/** Answers worked out by the app's own code, not by the model: sums, percentages, units,
 *  dates, the time, timers and alarms. A phone-sized model guesses at arithmetic and has no
 *  clock; this doesn't guess. Only a message that is nothing but such a question is taken,
 *  and anything else goes to the model as before (the suite's rule: facts come from code,
 *  words from the model). */
object Instant {
    sealed class Do {
        data class Timer(val seconds: Int) : Do()
        data class Alarm(val hour: Int, val minute: Int) : Do()
        data class Remember(val what: String) : Do()
    }
    data class Reply(val text: String, val act: Do? = null)

    fun answer(message: String, now: ZonedDateTime = ZonedDateTime.now(), locale: Locale = Locale.getDefault()): Reply? {
        val raw = message.trim()
        if (raw.length > 160 || '\n' in raw) return null
        remember(raw)?.let { return it }
        var q = raw.lowercase(Locale.ROOT).replace('’', '\'').replace('‘', '\'').trimEnd('?', '!', '.', ' ').replace(Regex("\\s+"), " ")
        q = q.removePrefix("hey u, ").removePrefix("please ").removePrefix("can you ").removePrefix("could you ").removeSuffix(" please").trim()
        if (q.isEmpty()) return null
        return timer(q) ?: alarm(q, now, locale) ?: clock(q, now, locale) ?: dates(q, now, locale) ?: percent(q, locale) ?: convert(q, locale) ?: sum(q, locale)
    }

    // ------------------------------------------------------------ remember
    private val REMEMBER = Regex("^(?:please )?remember (?:that )?(.{3,300})$", RegexOption.IGNORE_CASE)
    private val NOT_A_FACT = Regex("^(?:when|how|what|why|who|where|if|to|me|it|this|that|the time|last)\\b", RegexOption.IGNORE_CASE)
    private fun remember(raw: String): Reply? {
        if (raw.endsWith("?")) return null
        val what = REMEMBER.find(raw)?.groupValues?.get(1)?.trim()?.trimEnd('.', '!', ' ') ?: return null
        if (NOT_A_FACT.containsMatchIn(what) || what.count { it == ' ' } < 1) return null
        val fact = what.replaceFirstChar { it.uppercase() }
        return Reply("I'll remember that: “$fact.” Everything I remember is under Settings, About you, where you can change or remove it.", Do.Remember(fact))
    }

    // ------------------------------------------------------------ numbers in words
    private val WORDS = mapOf("a" to 1.0, "an" to 1.0, "one" to 1.0, "two" to 2.0, "three" to 3.0, "four" to 4.0, "five" to 5.0, "six" to 6.0,
        "seven" to 7.0, "eight" to 8.0, "nine" to 9.0, "ten" to 10.0, "eleven" to 11.0, "twelve" to 12.0, "fifteen" to 15.0, "twenty" to 20.0,
        "twenty-five" to 25.0, "thirty" to 30.0, "forty" to 40.0, "forty-five" to 45.0, "fifty" to 50.0, "sixty" to 60.0, "ninety" to 90.0)
    private val WORD = WORDS.keys.sortedByDescending { it.length }.joinToString("|")
    private const val NUM = "-?\\$?\\d[\\d,]*(?:\\.\\d+)?|-?\\.\\d+"
    private fun num(s: String): Double? {
        val t = s.trim().replace("$", "")
        WORDS[t]?.let { return it }
        if (',' in t && !Regex("-?\\d{1,3}(,\\d{3})+(\\.\\d+)?").matches(t)) return null  // 3,5 could be 3.5 or 35: not guessed
        return t.replace(",", "").toDoubleOrNull()
    }

    // ------------------------------------------------------------ timers and alarms
    private const val UNIT_T = "hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s"
    private val PIECE = Regex("(\\d+(?:\\.\\d+)?|$WORD|half an?) ?($UNIT_T)\\b( and a half)?")
    private val DUR = "((?:(?:\\d+(?:\\.\\d+)?|$WORD|half an?) ?(?:$UNIT_T)(?: and a half)?(?:,? and |, | )?)+)"
    private val TIMERS = listOf(
        Regex("^(?:set|start|begin|make|create|run|put on) (?:a |an |the |me a )?(?:new )?(?:timer|countdown)(?: for| of)? $DUR$"),
        Regex("^(?:set |start )?(?:a |an )?$DUR (?:timer|countdown)$"),
        Regex("^(?:timer|countdown)(?: for| of)? $DUR$"))

    internal fun seconds(text: String): Int? {
        var total = 0.0; var any = false
        for (m in PIECE.findAll(text)) {
            val n = if (m.groupValues[1].startsWith("half")) 0.5 else num(m.groupValues[1]) ?: return null
            val unit = when (m.groupValues[2][0]) { 'h' -> 3600; 'm' -> 60; else -> 1 }
            total += (n + if (m.groupValues[3].isNotEmpty()) 0.5 else 0.0) * unit; any = true
        }
        return if (any && total >= 1 && total <= 86400) Math.round(total).toInt() else null
    }

    private fun span(seconds: Int): String {
        val h = seconds / 3600; val m = seconds % 3600 / 60; val s = seconds % 60
        fun p(n: Int, w: String) = if (n == 0) null else "$n $w${if (n == 1) "" else "s"}"
        return listOfNotNull(p(h, "hour"), p(m, "minute"), p(s, "second")).joinToString(" ")
    }

    private fun timer(q0: String): Reply? {
        val q = q0.replace(Regex("(?<=\\d|[a-z])-(?=hour|minute|second|min|sec)"), " ")
        val d = TIMERS.firstNotNullOfOrNull { it.find(q) }?.groupValues?.get(1) ?: return null
        val s = seconds(d) ?: return null
        return Reply("Timer set for ${span(s)}.", Do.Timer(s))
    }

    private const val TIME = "(\\d{1,2})(?:[:.](\\d{2}))? ?(am|pm|a\\.m\\.?|p\\.m\\.?)?(?: (?:in the |at )?(morning|afternoon|evening|tonight|night))?|noon|midnight"
    private val ALARMS = listOf(Regex("^(?:set|make|create|add) (?:an |a |the |my )?alarm (?:for|at) (?:$TIME)$"),
        Regex("^wake me(?: up)? at (?:$TIME)$"), Regex("^alarm (?:for|at) (?:$TIME)$"))

    private fun alarm(q: String, now: ZonedDateTime, locale: Locale): Reply? {
        val m = ALARMS.firstNotNullOfOrNull { it.find(q) } ?: return null
        val (hour, minute) = when {
            q.endsWith("noon") -> 12 to 0
            q.endsWith("midnight") -> 0 to 0
            else -> {
                var h = m.groupValues[1].toInt(); val min = m.groupValues[2].ifEmpty { "0" }.toInt()
                val half = m.groupValues[3].take(1).ifEmpty { when (m.groupValues[4]) { "morning" -> "a"; "" -> ""; else -> "p" } }
                if (min > 59 || h > 23 || (half.isNotEmpty() && (h == 0 || h > 12))) return null
                when {
                    half == "a" -> if (h == 12) h = 0
                    half == "p" -> if (h < 12) h += 12
                    h in 1..12 -> {  // no am or pm said: whichever comes next
                        val am = h % 12; val pm = am + 12; val t = now.hour * 60 + now.minute
                        h = if (am * 60 + min > t) am else if (pm * 60 + min > t) pm else am
                    }
                }
                h to min
            }
        }
        val at = now.withHour(hour).withMinute(minute).toLocalTime()
        return Reply("Alarm set for ${clockTime(at, locale)}.", Do.Alarm(hour, minute))
    }

    // ------------------------------------------------------------ the clock and the calendar
    private val ASK_TIME = setOf("what time is it", "what's the time", "what is the time", "whats the time", "current time", "what time is it now",
        "what time is it right now", "tell me the time", "do you know what time it is", "what's the time now")
    private val ASK_DATE = setOf("what is the date", "what's the date", "whats the date", "what is today's date", "what's today's date", "today's date",
        "what day is it", "what day is today", "what is today", "what's today", "what is the date today", "what's the date today",
        "what day is it today", "what's today's date today", "what is todays date", "whats todays date", "tell me the date", "what day of the week is it")

    /** 3:42 PM, or 15:42 where that's the custom (with a plain space: newer systems put a narrow one). */
    private fun clockTime(t: java.time.LocalTime, locale: Locale) =
        t.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)).replace('\u202F', ' ').replace('\u00A0', ' ')

    private fun long(d: LocalDate, locale: Locale) = d.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", locale))

    private fun clock(q: String, now: ZonedDateTime, locale: Locale): Reply? = when (q) {
        in ASK_TIME -> Reply("It's ${clockTime(now.toLocalTime(), locale)}.")
        in ASK_DATE -> Reply("Today is ${long(now.toLocalDate(), locale)}.")
        else -> null
    }

    private val MONTHS = listOf("january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december")
    private val MONTH = MONTHS.joinToString("|") { it + "|" + it.take(3) } + "|sept"
    private val DAYS = DayOfWeek.values().associateBy { it.name.lowercase() }
    private fun month(s: String) = MONTHS.indexOfFirst { it.startsWith(s.take(3)) } + 1

    /** Easter Sunday (Gregorian), by the usual reckoning. */
    internal fun easter(year: Int): LocalDate {
        val a = year % 19; val b = year / 100; val c = year % 100; val d = b / 4; val e = b % 4
        val f = (b + 8) / 25; val g = (b - f + 1) / 3; val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4; val k = c % 4; val l = (32 + 2 * e + 2 * i - h - k) % 7; val m = (a + 11 * h + 22 * l) / 451
        return LocalDate.of(year, (h + l - 7 * m + 114) / 31, (h + l - 7 * m + 114) % 31 + 1)
    }

    private val NAMED: Map<String, (Int) -> LocalDate> = mapOf(
        "christmas" to { y -> LocalDate.of(y, 12, 25) }, "christmas day" to { y -> LocalDate.of(y, 12, 25) }, "christmas eve" to { y -> LocalDate.of(y, 12, 24) },
        "new year" to { y -> LocalDate.of(y, 1, 1) }, "new years" to { y -> LocalDate.of(y, 1, 1) }, "new year's" to { y -> LocalDate.of(y, 1, 1) },
        "new year's day" to { y -> LocalDate.of(y, 1, 1) }, "new years day" to { y -> LocalDate.of(y, 1, 1) }, "new year's eve" to { y -> LocalDate.of(y, 12, 31) },
        "new years eve" to { y -> LocalDate.of(y, 12, 31) }, "halloween" to { y -> LocalDate.of(y, 10, 31) },
        "valentine's day" to { y -> LocalDate.of(y, 2, 14) }, "valentines day" to { y -> LocalDate.of(y, 2, 14) },
        "st patrick's day" to { y -> LocalDate.of(y, 3, 17) }, "st. patrick's day" to { y -> LocalDate.of(y, 3, 17) },
        "easter" to ::easter, "easter sunday" to ::easter, "good friday" to { y -> easter(y).minusDays(2) }, "ash wednesday" to { y -> easter(y).minusDays(46) },
        "palm sunday" to { y -> easter(y).minusDays(7) }, "pentecost" to { y -> easter(y).plusDays(49) },
        "thanksgiving" to { y -> LocalDate.of(y, 11, 1).with(TemporalAdjusters.dayOfWeekInMonth(4, DayOfWeek.THURSDAY)) })

    private val D_MONTH_FIRST = Regex("^($MONTH)\\.? (\\d{1,2})(?:st|nd|rd|th)?(?:,? (\\d{4}))?$")
    private val D_DAY_FIRST = Regex("^(\\d{1,2})(?:st|nd|rd|th)?(?: of)? ($MONTH)\\.?(?:,? (\\d{4}))?$")
    private val D_SLASH = Regex("^(\\d{1,2})/(\\d{1,2})(?:/(\\d{2}|\\d{4}))?$")

    /** A date as people write one. past: a date with no year is the last one, not the next. */
    private val ONES = listOf("first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth")
    private val SPOKEN: Map<String, Int> = (ONES.mapIndexed { i, w -> w to i + 1 } + listOf("tenth" to 10, "eleventh" to 11, "twelfth" to 12, "thirteenth" to 13,
        "fourteenth" to 14, "fifteenth" to 15, "sixteenth" to 16, "seventeenth" to 17, "eighteenth" to 18, "nineteenth" to 19, "twentieth" to 20, "thirtieth" to 30,
        "thirty-first" to 31, "thirty first" to 31) + ONES.flatMapIndexed { i, w -> listOf("twenty-$w" to 21 + i, "twenty $w" to 21 + i) }).toMap()
    private val ORD = SPOKEN.keys.sortedByDescending { it.length }.joinToString("|")
    private val SAID_AFTER = Regex("(?<!\\b(?:i|it|we|you|they|he|she|that|there|this|which|who) )\\b($MONTH)\\.? (?:the )?($ORD)\\b")  // not "it may first need…"
    private val SAID_BEFORE = Regex("\\b($ORD) (?:day )?of ($MONTH)\\b")
    /** Speech is written down in words: "January fourteenth", "the third of June". Beside a month
     *  those become numbers; anywhere else ("wait a second") they're left alone. */
    internal fun spoken(lower: String): String =
        SAID_BEFORE.replace(SAID_AFTER.replace(lower) { "${it.groupValues[1]} ${SPOKEN[it.groupValues[2]]}" }) { "${SPOKEN[it.groupValues[1]]} of ${it.groupValues[2]}" }

    internal fun date(text: String, now: LocalDate, locale: Locale, past: Boolean = false): LocalDate? {
        val t = spoken(text.trim().lowercase(Locale.ROOT)).removePrefix("on ").removePrefix("the ").removePrefix("next ").removePrefix("this ").trim()
        fun near(make: (Int) -> LocalDate?): LocalDate? {
            val d = runCatching { make(now.year) }.getOrNull() ?: return null
            return if (past && d.isAfter(now)) runCatching { make(now.year - 1) }.getOrNull()
                   else if (!past && d.isBefore(now)) runCatching { make(now.year + 1) }.getOrNull() else d
        }
        fun at(y: String, m: Int, d: Int): LocalDate? =
            if (y.isEmpty()) near { LocalDate.of(it, m, d) } else runCatching { LocalDate.of(if (y.length == 2) 2000 + y.toInt() else y.toInt(), m, d) }.getOrNull()
        when (t) { "today", "tonight" -> return now; "tomorrow" -> return now.plusDays(1); "yesterday" -> return now.minusDays(1) }
        DAYS[t]?.let { return if (past) now.with(TemporalAdjusters.previous(it)) else now.with(TemporalAdjusters.next(it)) }
        NAMED[t]?.let { f -> return near(f) }
        Regex("^(.+?),? (\\d{4})$").find(t)?.let { m -> NAMED[m.groupValues[1]]?.let { f -> return runCatching { f(m.groupValues[2].toInt()) }.getOrNull() } }
        Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").find(t)?.let { m -> return at(m.groupValues[1], m.groupValues[2].toInt(), m.groupValues[3].toInt()) }
        D_MONTH_FIRST.find(t)?.let { m -> return at(m.groupValues[3], month(m.groupValues[1]), m.groupValues[2].toInt()) }
        D_DAY_FIRST.find(t)?.let { m -> return at(m.groupValues[3], month(m.groupValues[2]), m.groupValues[1].toInt()) }
        D_SLASH.find(t)?.let { m ->
            val (a, b) = m.groupValues[1].toInt() to m.groupValues[2].toInt()
            return if (locale.country == "US" || locale.country.isEmpty()) at(m.groupValues[3], a, b) else at(m.groupValues[3], b, a)
        }
        return null
    }

    /** The first date mentioned in a sentence ("flowers for the recital on January 14th"), for
     *  putting it in the calendar. Always today or later. */
    fun dateIn(text: String, now: LocalDate = LocalDate.now(), locale: Locale = Locale.getDefault()): LocalDate? {
        val t = spoken(text.lowercase(Locale.ROOT))
        val found = Regex("\\b(?:(?:$MONTH)\\.? \\d{1,2}(?:st|nd|rd|th)?(?:,? \\d{4})?|\\d{1,2}(?:st|nd|rd|th)?(?: of)? (?:$MONTH)\\b\\.?(?:,? \\d{4})?|" +
            "\\d{4}-\\d{2}-\\d{2}|\\d{1,2}/\\d{1,2}(?:/\\d{2,4})?|today|tonight|tomorrow|" + DAYS.keys.joinToString("|") + "|" +
            NAMED.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) } + ")\\b").findAll(t)
        return found.firstNotNullOfOrNull { date(it.value, now, locale) }
    }

    private val UNTIL = listOf(Regex("^(?:how many|how long|number of) days? (?:are |is it |are there |is there )?(?:left )?(?:until|till|til|to|before) (.+)$"),
        Regex("^days? (?:until|till|til|to) (.+)$"), Regex("^how long (?:until|till|til) (.+)$"), Regex("^how many days (?:away )?is (.+?)(?: away)?$"))
    private val SINCE = listOf(Regex("^how many days (?:since|has it been since|have passed since|ago was) (.+)$"), Regex("^days? since (.+)$"),
        Regex("^how long (?:since|ago was) (.+)$"))
    private val WEEKDAY = Regex("^what day (?:of the week )?(?:is|was|will|does|did) (?:be )?(.+?)(?: fall on| on| be)?$")

    private fun dates(q: String, now: ZonedDateTime, locale: Locale): Reply? {
        val today = now.toLocalDate()
        UNTIL.firstNotNullOfOrNull { it.find(q) }?.let { m ->
            val d = date(m.groupValues[1], today, locale) ?: return null
            val n = ChronoUnit.DAYS.between(today, d)
            return Reply(when {
                n == 0L -> "That's today: ${long(d, locale)}."
                n < 0 -> "${long(d, locale)} was ${-n} day${if (n == -1L) "" else "s"} ago."
                else -> "$n day${if (n == 1L) "" else "s"} until ${long(d, locale)}" + (if (n >= 14) " (${weeks(n)})" else "") + "."
            })
        }
        SINCE.firstNotNullOfOrNull { it.find(q) }?.let { m ->
            val d = date(m.groupValues[1], today, locale, past = true) ?: return null
            val n = ChronoUnit.DAYS.between(d, today)
            if (n < 0) return null
            return Reply(if (n == 0L) "That's today." else "$n day${if (n == 1L) "" else "s"} since ${long(d, locale)}" + (if (n >= 14) " (${weeks(n)})" else "") + ".")
        }
        WEEKDAY.find(q)?.let { m ->
            val d = date(m.groupValues[1], today, locale, past = " was " in " $q " || " did " in " $q ") ?: return null
            val day = d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, locale)
            val verb = if (d.isBefore(today)) "was" else "is"
            return Reply("${d.format(DateTimeFormatter.ofPattern("MMMM d, yyyy", locale))} $verb a $day.")
        }
        return null
    }
    private fun weeks(n: Long) = "${n / 7} weeks" + if (n % 7 > 0) " and ${n % 7} day${if (n % 7 == 1L) "" else "s"}" else ""

    // ------------------------------------------------------------ showing a number
    internal fun show(v: Double, locale: Locale, most: Int = 10): String {
        if (v.isNaN() || v.isInfinite()) return "too big to work out"
        if (v != 0.0 && (abs(v) >= 1e15 || abs(v) < 1e-9)) return String.format(locale, "%.6g", v)
        val r = java.math.BigDecimal(v).round(java.math.MathContext(most)).stripTrailingZeros()
        return NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = maxOf(r.scale(), 0); isGroupingUsed = true }.format(r)
    }
    private fun round(v: Double, locale: Locale): String = show(v, locale, if (abs(v) >= 1000) 6 else 4)

    // ------------------------------------------------------------ percentages
    private const val ASK = "(?:what is |what's |whats |calculate |how much is |work out )?"
    private val OF = Regex("^$ASK($NUM) ?(?:%|percent|per cent) of ($NUM)$")
    private val TIP = listOf(Regex("^$ASK(?:a |an )?($NUM) ?(?:%|percent|per cent) (?:tip|gratuity) (?:on|for) ($NUM)$") to false,
        Regex("^${ASK}tip (?:on|for) ($NUM) at ($NUM) ?(?:%|percent)$") to true)
    private val WHAT_PCT = listOf(Regex("^($NUM) is what (?:percent|percentage|%) of ($NUM)$") to false,
        Regex("^what (?:percent|percentage|%) of ($NUM) is ($NUM)$") to true)

    private fun percent(q: String, locale: Locale): Reply? {
        OF.find(q)?.let { m ->
            val a = num(m.groupValues[1]) ?: return null; val b = num(m.groupValues[2]) ?: return null
            return Reply("${show(a, locale)}% of ${show(b, locale)} = ${show(a / 100 * b, locale)}")
        }
        for ((r, swap) in TIP) r.find(q)?.let { m ->
            val x = num(m.groupValues[1]) ?: return null; val y = num(m.groupValues[2]) ?: return null
            val (pct, bill) = if (swap) y to x else x to y
            val tip = Math.round(pct / 100 * bill * 100) / 100.0
            return Reply("A ${show(pct, locale)}% tip on ${money(bill, locale)} is ${money(tip, locale)}. With the tip: ${money(bill + tip, locale)}.")
        }
        for ((r, swap) in WHAT_PCT) r.find(q)?.let { m ->
            val x = num(m.groupValues[1]) ?: return null; val y = num(m.groupValues[2]) ?: return null
            val (part, whole) = if (swap) y to x else x to y
            if (whole == 0.0) return Reply("Nothing is a percentage of zero.")
            return Reply("${show(part, locale)} is ${round(part / whole * 100, locale)}% of ${show(whole, locale)}.")
        }
        return null
    }
    private fun money(v: Double, locale: Locale) = NumberFormat.getNumberInstance(locale).apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }.format(v)

    // ------------------------------------------------------------ units
    private class U(val kind: String, val one: String, val many: String, val factor: Double, vararg val names: String)
    private val UNITS = listOf(
        U("length", "millimeter", "millimeters", 0.001, "mm", "millimeter", "millimeters", "millimetre", "millimetres"),
        U("length", "centimeter", "centimeters", 0.01, "cm", "centimeter", "centimeters", "centimetre", "centimetres"),
        U("length", "meter", "meters", 1.0, "m", "meter", "meters", "metre", "metres"),
        U("length", "kilometer", "kilometers", 1000.0, "km", "kms", "kilometer", "kilometers", "kilometre", "kilometres", "k"),
        U("length", "inch", "inches", 0.0254, "in", "inch", "inches", "\""),
        U("length", "foot", "feet", 0.3048, "ft", "foot", "feet", "'"),
        U("length", "yard", "yards", 0.9144, "yd", "yds", "yard", "yards"),
        U("length", "mile", "miles", 1609.344, "mi", "mile", "miles"),
        U("mass", "milligram", "milligrams", 1e-6, "mg", "milligram", "milligrams"),
        U("mass", "gram", "grams", 0.001, "g", "gram", "grams"),
        U("mass", "kilogram", "kilograms", 1.0, "kg", "kgs", "kilo", "kilos", "kilogram", "kilograms"),
        U("mass", "ounce", "ounces", 0.028349523125, "oz", "ounce", "ounces"),
        U("mass", "pound", "pounds", 0.45359237, "lb", "lbs", "pound", "pounds"),
        U("mass", "stone", "stone", 6.35029318, "st", "stone", "stones"),
        U("volume", "milliliter", "milliliters", 0.001, "ml", "milliliter", "milliliters", "millilitre", "millilitres"),
        U("volume", "liter", "liters", 1.0, "l", "liter", "liters", "litre", "litres"),
        U("volume", "teaspoon", "teaspoons", 0.00492892159375, "tsp", "teaspoon", "teaspoons"),
        U("volume", "tablespoon", "tablespoons", 0.01478676478125, "tbsp", "tablespoon", "tablespoons"),
        U("volume", "US fluid ounce", "US fluid ounces", 0.0295735295625, "fl oz", "floz", "fluid ounce", "fluid ounces"),
        U("volume", "US cup", "US cups", 0.2365882365, "cup", "cups"),
        U("volume", "US pint", "US pints", 0.473176473, "pt", "pint", "pints"),
        U("volume", "US quart", "US quarts", 0.946352946, "qt", "quart", "quarts"),
        U("volume", "US gallon", "US gallons", 3.785411784, "gal", "gallon", "gallons"),
        U("speed", "mph", "mph", 0.44704, "mph", "miles per hour", "mile per hour"),
        U("speed", "km/h", "km/h", 1 / 3.6, "km/h", "kph", "kmh", "kmph", "kilometers per hour", "kilometres per hour"),
        U("speed", "m/s", "m/s", 1.0, "m/s", "meters per second", "metres per second"),
        U("speed", "knot", "knots", 0.514444444, "kn", "knot", "knots"),
        U("time", "second", "seconds", 1.0, "s", "sec", "secs", "second", "seconds"),
        U("time", "minute", "minutes", 60.0, "min", "mins", "minute", "minutes"),
        U("time", "hour", "hours", 3600.0, "h", "hr", "hrs", "hour", "hours"),
        U("time", "day", "days", 86400.0, "day", "days"),
        U("time", "week", "weeks", 604800.0, "week", "weeks"),
        U("temp", "°C", "°C", 1.0, "c", "°c", "celsius", "centigrade", "degrees celsius", "degrees c", "degree celsius"),
        U("temp", "°F", "°F", 1.0, "f", "°f", "fahrenheit", "degrees fahrenheit", "degrees f", "degree fahrenheit"),
        U("temp", "K", "K", 1.0, "kelvin", "kelvins"))
    private val BY_NAME = UNITS.flatMap { u -> u.names.map { it to u } }.toMap()
    private const val UNIT = "[a-z°'\"/ .]{1,24}?"
    private val CONVERT = listOf(
        Regex("^(?:convert |what is |what's |whats |how much is |how many is )?($NUM|$WORD) ?($UNIT) (?:in|to|into|as|=|equals?|is how many|are how many) ($UNIT)$") to false,
        Regex("^how many ($UNIT) (?:are |is )?(?:there )?in ($NUM|$WORD) ?($UNIT)$") to true)

    private fun unit(s: String): U? = BY_NAME[s.trim().removePrefix("us ").trim().trimEnd('.')]

    private fun convert(q: String, locale: Locale): Reply? {
        for ((r, howMany) in CONVERT) r.find(q)?.let { m ->
            val g = m.groupValues
            val (n, from, to) = if (howMany) Triple(num(g[2]), unit(g[3]), unit(g[1])) else Triple(num(g[1]), unit(g[2]), unit(g[3]))
            if (n == null || from == null || to == null || from.kind != to.kind || from === to) return@let
            val out = if (from.kind == "temp") {
                val c = when (from.one) { "°F" -> (n - 32) * 5 / 9; "K" -> n - 273.15; else -> n }
                when (to.one) { "°F" -> c * 9 / 5 + 32; "K" -> c + 273.15; else -> c }
            } else n * from.factor / to.factor
            fun name(v: Double, u: U) = if (u.kind == "temp" || u.kind == "speed") u.one else if (abs(v) == 1.0) u.one else u.many
            val shown = if (from.kind == "temp") show(Math.round(out * 10) / 10.0, locale) else round(out, locale)
            return Reply("${show(n, locale)} ${name(n, from)} = $shown ${name(out, to)}")
        }
        return null
    }

    // ------------------------------------------------------------ sums
    private val ASKED = Regex("^(?:what is |what's |whats |calculate |compute |solve |how much is |work out |evaluate |what does )(.+?)(?: equals?| equal to| come to| make)?$")

    private fun sum(q: String, locale: Locale): Reply? {
        val asked = ASKED.find(q)
        var e = (asked?.groupValues?.get(1) ?: q).trim().trimEnd('=').trim()
        val wantsAnswer = asked != null || q.trimEnd().endsWith("=")
        val symbols = e
        e = e.replace(" multiplied by ", "*").replace(" times ", "*").replace(" divided by ", "/").replace(" over ", "/").replace(" plus ", "+")
            .replace(" minus ", "-").replace(" to the power of ", "^").replace(" raised to ", "^").replace(" squared", "^2").replace(" cubed", "^3")
            .replace("square root of ", "sqrt ")
        val worded = e != symbols  // "ten divided by four" is plainly a sum
        e = e.replace("the ", "").replace("×", "*").replace("÷", "/").replace("−", "-").replace("–", "-")
            .replace("**", "^").replace(" percent", "%").replace(Regex("(?<=\\d) ?x ?(?=\\d)"), "*")
        if (!Regex("^[\\d.,+\\-*/^()%\\s$]+$").matches(e.replace("sqrt", "")) || e.none { it.isDigit() }) return null
        // a bare "12/25" or "555-1234" is more likely a date or a number than a sum: without
        // "what is" in front, it has to look like one
        val clearly = worded || e.any { it in "+*^(" } || "sqrt" in e || Regex("\\d\\s+[-/]\\s+[\\d(.]").containsMatchIn(e)
        if (!wantsAnswer && !clearly) return null
        if (!e.any { it in "+*/^%" } && "sqrt" !in e && !Regex("[\\d)%]\\s*-").containsMatchIn(e)) return null
        val v = try { Sum(e).value() } catch (_: ArithmeticException) { return Reply("You can't divide by zero.") } catch (_: IllegalArgumentException) { return null }
        val pretty = e.replace(Regex("\\s+"), "").replace("sqrt", "√").replace("*", " × ").replace("/", " ÷ ").replace("+", " + ")
            .replace(Regex("(?<=[\\d)%])-"), " − ").replace("$", "")
        return Reply("$pretty = ${show(v, locale)}")
    }

    /** A small calculator: + − × ÷, powers, brackets, square roots and percentages. */
    private class Sum(private val s: String) {
        private var i = 0
        private var percent: Double? = null  // the last thing read was just "N%"
        fun value(): Double { val v = expr(); skip(); require(i == s.length); return v }
        private fun skip() { while (i < s.length && (s[i] == ' ' || s[i] == '$')) i++ }
        private fun eat(c: Char): Boolean { skip(); return if (i < s.length && s[i] == c) { i++; true } else false }
        private fun expr(): Double {
            var v = term()
            while (true) {
                val plus = eat('+'); if (!plus && !eat('-')) return v
                val r = term()
                val p = percent
                val add = if (p != null) v * p else r  // 50 + 10% is 55, as on a calculator
                v = if (plus) v + add else v - add
            }
        }
        private fun term(): Double {
            var v = power(); var pure = percent
            while (true) {
                val times = eat('*'); if (!times && !eat('/')) { percent = pure; return v }
                pure = null
                val r = power()
                if (!times && r == 0.0) throw ArithmeticException()
                v = if (times) v * r else v / r
            }
        }
        private fun power(): Double {
            val b = unary(); val pure = percent
            if (eat('^')) { val e = power(); percent = null; require(abs(e) <= 1000); return b.pow(e) }
            percent = pure; return b
        }
        private fun unary(): Double { if (eat('-')) { val v = unary(); percent = percent?.let { -it }; return -v }; return primary() }
        private fun primary(): Double {
            skip(); percent = null
            if (s.startsWith("sqrt", i)) { i += 4; val v = unary(); require(v >= 0); percent = null; return sqrt(v) }
            if (eat('(')) { val v = expr(); require(eat(')')); percent = null; return v }
            val from = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.' || s[i] == ',')) i++
            val n = num(s.substring(from, i)) ?: throw IllegalArgumentException()
            if (i < s.length && s[i] == '%') { i++; percent = n / 100; return n / 100 }
            return n
        }
    }
}
