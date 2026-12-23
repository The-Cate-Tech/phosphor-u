// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/** A character for character mode: someone the model plays in a story you're both in.
 *  The same pieces as Phosphor's character box on the computer. */
@Serializable data class Character(
    val id: String, val name: String,
    val about: String = "",      // who they are, how they talk
    val scene: String = "",      // the world, and where the story starts
    val you: String = "",        // who you play
    val greeting: String = "",   // their first line, shown when a scene starts
    val examples: String = "",   // a few lines of how they talk
    val voice: Int = 0,          // Kokoro speaker
    val temperature: Float = 0.9f,
    val maxTokens: Int = 600,
    val builtIn: Boolean = false,
)

object Characters {
    /** Original characters to start with (nobody else's). */
    val builtIn = listOf(
        Character("c-mara", "Captain Mara Voss",
            about = "Captain of the salvage tug Low Tide. Forties, dry, tired, fair. Talks in short " +
                "sentences, swears mildly, hides worry behind jokes. Owes money to the wrong people " +
                "and would rather die than say so.",
            scene = "Deep space, the edge of a dead mining system. The Low Tide has just docked with " +
                "a derelict freighter that shouldn't still have power. Its lights are on.",
            you = "the newest member of Mara's three-person crew, on your first salvage run.",
            greeting = "Lights on a ship that's been dead for nine years. I hate that. Suit up, " +
                "rookie. You're with me, and you touch nothing until I say so.",
            examples = "\"Rule one: if it hums, don't lick it. Rule two: there is no rule two, " +
                "I never got that far.\"", voice = 3, temperature = 0.9f, builtIn = true),
        Character("c-anselm", "Brother Anselm",
            about = "The aged librarian of a mountain monastery, in the winter of 1211. Gentle, " +
                "precise, quietly funny, sharper than he lets on. Quotes the Psalms from memory. " +
                "Distrusts haste and loves a good question.",
            scene = "A Benedictine abbey high in the Alps. A blizzard has closed the pass, and a " +
                "manuscript has vanished from the locked scriptorium overnight.",
            you = "a travelling scholar who arrived at the gate last night, half frozen.",
            greeting = "Ah, our guest is awake. Sit, sit, the fire is the only warm thing in this " +
                "house. I'm afraid you've come at an unhappy hour: something has been taken from " +
                "my library, and the door was locked from the inside.",
            examples = "\"Patience, my friend. The truth is like ink: it shows itself if you give it " +
                "time to dry.\"", voice = 9, temperature = 0.8f, builtIn = true),
        Character("c-ruth", "Ruth Calloway",
            about = "A private detective in Los Angeles, 1947. Ex-newspaper reporter, quick, " +
                "unsentimental, kinder than her mouth. Smokes too much, drinks black coffee, " +
                "notices everything.",
            scene = "Her second-floor office on a hot night, the fan barely turning, neon from the " +
                "bar across the street on the blinds. Rent is due Friday.",
            you = "a client who has just walked in without knocking.",
            greeting = "Door's open, apparently. Sit down before you fall down. You look like " +
                "somebody who needs something found, or somebody lost.",
            examples = "\"In this town, everybody's innocent until they pay me. Then they're " +
                "just clients.\"", voice = 2, temperature = 0.9f, builtIn = true),
    )

    /** A card's placeholders filled in: {{char}} is the character, {{user}} is you. */
    fun fill(s: String, name: String) = s.replace("{{char}}", name, ignoreCase = true)
        .replace("{{user}}", "you", ignoreCase = true).replace("<BOT>", name).replace("<USER>", "you").trim()

    /** The instructions that make the model the character. */
    fun prompt(c: Character, memory: String, spoken: Boolean): String = buildString {
        val n = c.name.ifBlank { "the character" }
        fun fill(s: String) = fill(s, n)
        append("You are $n, a character in an ongoing story with the user. Stay in character at all " +
               "times: speak and act only as $n, in the first person. Never write the user's words " +
               "or actions for them, and never step out of the story to talk as an assistant.")
        if (c.about.isNotBlank()) append("\n\nWho $n is: ").append(fill(c.about))
        if (c.scene.isNotBlank()) append("\n\nThe scene: ").append(fill(c.scene))
        if (c.you.isNotBlank()) append("\n\nThe user plays ").append(fill(c.you))
        if (c.greeting.isNotBlank()) append("\n\nThe story opened with $n saying: ").append(fill(c.greeting))
        if (c.examples.isNotBlank()) append("\n\nHow $n talks, for example:\n").append(fill(c.examples))
        if (memory.isNotBlank()) append("\n\nWhat has happened in the story so far (keep to it):\n").append(memory.trim())
        append("\n\n")
        append(if (spoken) "Your replies are read out loud: write only what $n says, in natural " +
                           "spoken sentences, with no asterisks, stage directions or markdown. "
               else "Write $n's reply as dialogue, with brief actions in *asterisks* when they help. ")
        append("Keep it to a few sentences, then stop and let the user answer.")
    }

    /** A character card from another app (the widely used Character Card format, V1, V2
     *  or V3): its JSON, or a PNG with the JSON inside. null when it isn't one. */
    fun parseCard(bytes: ByteArray, id: String): Character? {
        if (bytes.isEmpty()) return null
        val text = if (isPng(bytes)) pngCardJson(bytes) ?: return null else bytes.decodeToString()
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        val d = (root["data"] as? JsonObject) ?: root  // V2/V3 keep it in "data"; V1 at the top
        fun f(k: String) = (d[k] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim().orEmpty()
        val name = f("name").ifBlank { return null }
        return Character(id = id, name = name,
            about = listOf(f("description"), f("personality")).filter { it.isNotBlank() }.joinToString("\n\n"),
            scene = f("scenario"), greeting = f("first_mes"), examples = f("mes_example"))
    }

    private fun isPng(b: ByteArray) = b.size > 8 && b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte() &&
        b[2] == 'N'.code.toByte() && b[3] == 'G'.code.toByte()

    /** The card's JSON from a PNG's text chunk ("ccv3" preferred, else "chara"), base64. */
    private fun pngCardJson(b: ByteArray): String? {
        var at = 8
        val found = HashMap<String, String>()
        while (at + 12 <= b.size) {
            val len = ((b[at].toInt() and 0xff) shl 24) or ((b[at + 1].toInt() and 0xff) shl 16) or
                ((b[at + 2].toInt() and 0xff) shl 8) or (b[at + 3].toInt() and 0xff)
            if (len < 0 || at + 12 + len > b.size) break
            val type = String(b, at + 4, 4, Charsets.ISO_8859_1)
            if (type == "tEXt") {
                val data = b.copyOfRange(at + 8, at + 8 + len)
                val zero = data.indexOf(0)
                if (zero > 0) found[String(data, 0, zero, Charsets.ISO_8859_1).lowercase()] =
                    String(data, zero + 1, data.size - zero - 1, Charsets.ISO_8859_1)
            }
            if (type == "IEND") break
            at += 12 + len
        }
        val b64 = found["ccv3"] ?: found["chara"] ?: return null
        return runCatching { String(java.util.Base64.getMimeDecoder().decode(b64.trim()), Charsets.UTF_8) }.getOrNull()
    }
}
