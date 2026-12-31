// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import android.app.Application
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.catetech.phosphor.u.data.Chat
import org.catetech.phosphor.u.data.ModelFile
import org.catetech.phosphor.u.data.Msg
import org.catetech.phosphor.u.data.Personas
import org.catetech.phosphor.u.data.Characters
import org.catetech.phosphor.u.data.Settings
import org.catetech.phosphor.u.ui.App
import org.catetech.phosphor.u.ui.PhosphorTheme
import org.junit.Rule
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import org.junit.Test

/** The README's screenshots: the real screens, drawn on a computer with sample data
 *  (no phone, no model, nobody's chats). ./gradlew recordPaparazziDirectDebug writes them to
 *  src/test/snapshots/images/; scripts/screenshots.sh copies them to docs/screenshots/. */
class Screenshots {
    @get:Rule
    val paparazzi = if (System.getProperty("phosphor.store") == null) Paparazzi(deviceConfig = DeviceConfig.PIXEL_6_PRO.copy(softButtons = false),
                              theme = "android:Theme.Material.NoActionBar", showSystemUi = false)
        // for Google Play's listing (scripts/play-graphics.sh): 9:16, which is what Play asks of a phone screenshot, at the device's own size
        else Paparazzi(deviceConfig = DeviceConfig.PIXEL_2.copy(softButtons = false), theme = "android:Theme.Material.NoActionBar", showSystemUi = false,
                       useDeviceResolution = true)

    private val gemma = ModelFile("gemma-e2b", if (Edition.PLAY) "gemma-4-E2B-it-Q4_K_M.gguf" else "gemma-4-E2B-it-ultra-uncensored-heretic-Q4_K_M.gguf",
                                  "/sample/models/gemma.gguf", "gguf", 3_400_000_000)
    private val qwen = ModelFile("qwen3-4b", "Qwen3-4B-Q4_K_M.gguf", "/sample/models/qwen.gguf", "gguf", 2_500_000_000)
    private val litert = ModelFile("gemma-3n", "gemma-3n-E2B-it-int4.litertlm", "/sample/models/g3n.litertlm",
                                   "litertlm", 3_100_000_000)
    private val t = 1_765_000_000_000L
    private val base = UState(personas = Personas.builtIn, characters = Characters.builtIn, models = listOf(gemma, qwen, litert), loaded = gemma,
                              described = "Gemma 4 E2B · 4K context · CPU, 4 threads", thinks = true,
                              settings = Settings(model = gemma.id))

    @Composable
    private fun Host(content: @Composable () -> Unit) {
        val owner = object : LifecycleOwner, OnBackPressedDispatcherOwner, ActivityResultRegistryOwner {
            private val reg = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
            override val lifecycle: Lifecycle get() = reg
            override val onBackPressedDispatcher = OnBackPressedDispatcher()
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>,
                                             input: I, options: ActivityOptionsCompat?) = Unit
            }
        }
        CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides owner,
                                 LocalActivityResultRegistryOwner provides owner) {
            PhosphorTheme { content() }
        }
    }

    private fun shot(name: String, s: UState) =
        paparazzi.snapshot(name) { Host { App(UViewModel(Application(), s)) } }

    private fun shot(name: String, s: UState, t: ToolState) =
        paparazzi.snapshot(name) { Host { App(UViewModel(Application(), s, t)) } }

    // -- 0.21.0: sprites really made by the model (mini-pixel-art), kept as the palette and a
    // string: src/test/resources/sprites.txt
    private val sprites by lazy { javaClass.getResource("/sprites.txt")!!.readText().trim().lines().map { l ->
        val (name, px) = l.split('|'); org.catetech.phosphor.u.pixel.Art("s" + l.hashCode(), name, px.split(',').map { java.lang.Long.parseLong(it, 36).toInt() }) } }
    private fun sketch(p: String, s: String) = org.catetech.phosphor.u.pixel.Art("d" + p.hashCode(), p, scene = s)

    @Test fun over() = paparazzi.snapshot("11-actions") { Host { org.catetech.phosphor.u.ui.ActionWindow(UViewModel(Application(), base.copy(started = true),
        ToolState(quick = Quick("hey mike, i cant make it to teh meeting on tuesday at 3pm becuase my daughter has a dentist apointment. can we do thursday insted?",
            false, org.catetech.phosphor.u.data.Actions.builtIn[0], "Hey Mike, I can't make it to the meeting on Tuesday at 3 pm because my daughter has a dentist appointment. Can we do Thursday instead?", done = true))), {}, {}, {}) } }

    @Test fun actions() = shot("x-actions", base.copy(screen = "actions"), ToolState())

    private val note = org.catetech.phosphor.u.data.Note("n1", "Shed, drives and the recital", "Okay so I need to call the roofer about the leak in the shed, that's got to happen before it rains " +
        "on Saturday. And the NAS, I need to order two more drives, the eight terabyte ones. The recital is January fourteenth at six, I have to get flowers.",
        "## To do\n\n- [x] Call the roofer about the leak in the shed before it rains on Saturday\n- [ ] Order two more eight terabyte drives\n- [ ] Get flowers for the recital\n\n" +
        "## Dates\n\n- January fourteenth at six: the recital\n\n## Notes\n\n- The app needs a better first screen", created = t, updated = t)
    @Test fun dump() = shot("12-brain-dump", base.copy(screen = "dump"), ToolState(notes = listOf(note), dump = "n1", dumpPhase = "hearing"))
    @Test fun dumps() = shot("x-dumps", base.copy(screen = "dump"), ToolState(notes = listOf(note)))

    @Test fun file() = shot("13-ask-a-file", base.copy(screen = "chat", chat = Chat("c9", "lease.pdf", doc = "d", docName = "lease.pdf", messages = listOf(
        Msg("user", "How much is the rent, and when is it late?", time = t),
        Msg("assistant", "The rent is 1,250 dollars, due on the first day of each month [1]. A late fee of 50 dollars applies after the fifth [2].", time = t + 9000,
            stats = "11.4 tok/s", read = "It read 7 of the file's 61 parts: the ones with your question's words.",
            sources = (1..7).map { org.catetech.phosphor.u.data.Source(it, "page ${it + 15}", "…") })))))

    @Test fun pixel() = shot("14-pixel", base.copy(screen = "pixel"), ToolState(pixelReady = true, made = sprites.take(4), arts = sprites.drop(4) +
        sketch("a man waving at his dog", "sun\nhouse\nperson, wave, happy\ndog") + sketch("my morning", "Wake up -> Coffee -> Work")))
    @Test fun drawn() = shot("15-drawing", base.copy(screen = "pixel"), ToolState(made = listOf(sketch("a man waving at his dog on a sunny day", "sun\nhouse\nperson, wave, happy, \"Here, boy!\"\ndog"))))
    @Test fun pixelFirst() = shot("x-pixel-first", base.copy(screen = "pixel"), ToolState())

    @Test fun firstStart() = shot("1-first-start", UState(personas = Personas.builtIn))

    private val day = 86_400_000L
    private val now = System.currentTimeMillis()
    @Test fun chats() = shot("2-chats", base.copy(chats = listOf(
        Chat("a0", "Packing list for the lake", "assistant", pinned = true, updated = now - 5 * day, messages = listOf(
            Msg("user", "…"), Msg("assistant", "Tent, stove, the blue cooler, and the dog's lead."))),
        Chat("a1", "Offline on the train", "assistant", updated = now - 60_000, messages = listOf(
            Msg("user", "…"), Msg("assistant", "Everything you type here stays on the phone."))),
        Chat("a2", "What does chmod 640 do?", "coach", updated = now - 3_600_000, messages = listOf(
            Msg("user", "…"), Msg("assistant", "It sets the file's permissions in three digits."))),
        Chat("a3", "The lighthouse keeper", "storyteller", updated = now - day, messages = listOf(
            Msg("user", "…"), Msg("assistant", "The lamp had not turned in forty years."))),
        Chat("a4", "Tighten my cover letter", "writer", updated = now - 4 * day, messages = listOf(
            Msg("user", "…"), Msg("assistant", "Here it is, a third shorter."))))))

    // -- 0.22.0
    @Test fun starters() = shot("16-new-chat", base.copy(screen = "chat", chat = Chat("n1")))
    @Test fun instant() = shot("17-instant", base.copy(screen = "chat", chat = Chat("i1", "18% tip on 64.50", messages = listOf(
        Msg("user", "18% tip on 64.50"), Msg("assistant", org.catetech.phosphor.u.data.Instant.answer("18% tip on 64.50")!!.text, by = "app"),
        Msg("user", "how many days until Easter"), Msg("assistant", org.catetech.phosphor.u.data.Instant.answer("how many days until Easter")!!.text, by = "app"),
        Msg("user", "5 miles in km"), Msg("assistant", org.catetech.phosphor.u.data.Instant.answer("5 miles in km")!!.text, by = "app"),
        Msg("user", "set a timer for 10 minutes"), Msg("assistant", org.catetech.phosphor.u.data.Instant.answer("set a timer for 10 minutes")!!.text, by = "app")))))
    @Test fun assistant() = paparazzi.snapshot("18-assistant") { Host { org.catetech.phosphor.u.ui.AssistWindow(UViewModel(Application(), base.copy(started = true),
        ToolState(assist = Assist("what's a good name for a grey cat?", "Ash suits a grey cat, and it's short enough to call across a garden. Smoke and Pewter are good too."))), {}, {}, {}, {}) } }
    @Test fun listening() = paparazzi.snapshot("x-assistant-listening") { Host { org.catetech.phosphor.u.ui.AssistWindow(UViewModel(Application(), base.copy(started = true),
        ToolState(assist = Assist(listening = true, hearing = true))), {}, {}, {}, {}) } }
    @Test fun aboutYou() = shot("19-about-you", base.copy(screen = "about", facts = listOf("My name is Dana", "I'm vegetarian", "Keep answers short unless I ask for more",
        "I work nights, so my morning is your evening", "My sister's birthday is March 3rd").mapIndexed { i, f -> org.catetech.phosphor.u.data.Fact("f$i", f) }))
    @Test fun privacy() = shot("20-privacy", base.copy(screen = "privacy", settings = Settings(model = gemma.id, lock = true), connections = listOf(
        org.catetech.phosphor.u.data.Connection(now - 9 * day, "huggingface.co, cas-bridge.xethub.hf.co", gemma.name, 3_400_000_000, true),
        org.catetech.phosphor.u.data.Connection(now - 2 * day, "huggingface.co", "mini-pixel-art.onnx", 5_800_000, true))))
    @Test fun guide() = shot("21-guide", base.copy(screen = "guide"))
    @Test fun locked() = shot("x-locked", base.copy(locked = true, chats = listOf(Chat("a1", "A private chat", messages = listOf(Msg("user", "secret"))))))
    @Test fun passphrase() = paparazzi.snapshot("x-passphrase") { Host { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(org.catetech.phosphor.u.ui.Modern.face).padding(24.dp)) {
        org.catetech.phosphor.u.ui.PassFields("With a passphrase the file is encrypted, so it's safe on a memory card, a computer or a cloud drive.", true,
            "correct horse", "correct hors", {}, {}, "Save it without a lock instead") } } }
    @Test fun reports() = shot("x-reports", base.copy(screen = "reports", reports = listOf(org.catetech.phosphor.u.data.Report("r1", now, "Wrong or misleading", gemma.name,
        "The Great Wall of China is visible from the Moon with the naked eye.", "Can you see the Great Wall from space?"))))

    @Test fun aChat() = shot("3-chat", base.copy(screen = "chat", chat = Chat("c1",
        "What does chmod 640 do?", "coach", thinking = "medium", messages = listOf(
            Msg("user", "What does chmod 640 do to a file?", time = t),
            Msg("assistant", thought = "Three octal digits: owner, group, others. 6 is read and " +
                "write, 4 is read, 0 is nothing. Give a safe example and how to check it.",
                content = "chmod 640 notes.txt sets three permissions, one digit each:\n\n" +
                    "6 for you, the owner: read and write.\n4 for the file's group: read only.\n" +
                    "0 for everyone else: nothing.\n\nCheck it with ls -l notes.txt; you'll see " +
                    "-rw-r-----. It changes only who may open the file, and chmod 644 undoes it.",
                time = t + 6_000, stats = "11.8 tok/s")))))

    @Test fun models() = shot("4-models", base.copy(screen = "models"))

    @Test fun personalities() = shot("5-personalities", base.copy(screen = "personas"))

    @Test fun settings() = shot("6-settings", base.copy(screen = "settings"))

    /** Not in the README: a chat longer than the screen opens at its end. */
    @Test fun long() = shot("x-long", base.copy(screen = "chat", chat = Chat("c5", "A long one", "assistant",
        messages = (1..12).flatMap { listOf(Msg("user", "Question $it", time = t), Msg("assistant", "Answer $it. " + "More of it. ".repeat(40) + "END $it", time = t)) })))

    @Test fun formatted() = shot("10-formatted", base.copy(screen = "chat", chat = Chat("c4", "Find big files",
        "coach", messages = listOf(
            Msg("user", "How do I find what's filling my disk?", time = t),
            Msg("assistant", "Start with **du**, which only reads:\n\n```bash\ndu -h --max-depth=1 ~ | sort -h\n```\n\n" +
                "- `-h` prints sizes you can read\n- `sort -h` puts the biggest last\n\nNothing is changed or deleted.",
                time = t + 3_000, stats = "12.1 tok/s · 64 tokens", cut = "length")))))

    @Test fun characters() = shot("8-characters", base.copy(screen = "characters"))

    @Test fun aScene() = shot("9-scene", base.copy(screen = "chat", chat = Chat("c3", "Brother Anselm: Who had the key?",
        character = "c-anselm", thinking = "off", memory = "The manuscript is the Book of Hours.", messages = listOf(
            Msg("assistant", Characters.builtIn[1].greeting, time = t),
            Msg("user", "Who had the key to the scriptorium last night?", time = t + 1_000),
            Msg("assistant", "*He turns the iron key over in his fingers.* Only two of us, my friend. " +
                "Myself, and Brother Odo, who sleeps like the dead and snores like the living. " +
                "Yet this morning the key was here, on its nail, and the book was not.",
                time = t + 6_000, stats = "11.2 tok/s")))))

    @Test fun talk() = shot("7-talk", base.copy(screen = "chat", talking = true, talkPhase = "speaking",
        heard = "What's a good first command to learn?", chat = Chat("c2", "What's a good first command to learn?",
        "coach", messages = listOf(
            Msg("user", "What's a good first command to learn?", time = t),
            Msg("assistant", "Start with pwd. It prints the folder you're in, changes nothing, " +
                "and every other command makes more sense once you know where you are.",
                time = t + 3_000, stats = "12.4 tok/s")))))
}
