// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.catetech.phosphor.u.Assist
import org.catetech.phosphor.u.Edition
import org.catetech.phosphor.u.UState
import org.catetech.phosphor.u.UViewModel
import org.catetech.phosphor.u.data.Fact
import org.catetech.phosphor.u.data.Handoff
import org.catetech.phosphor.u.data.Memory
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------------------------------------------------------------- small pieces

/** A row that leads somewhere: an icon, a name, a line about it. */
@Composable
internal fun NavRow(icon: Glyph, title: String, sub: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, tint = Modern.label)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(title, color = Modern.text, fontSize = 16.sp)
            Text(sub, color = Modern.dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("›", color = Modern.dim, fontSize = 18.sp, modifier = Modifier.padding(start = 12.dp))
    }
}

/** A setting you switch on or off, with a line saying what it does. */
@Composable
private fun SwitchRow(title: String, about: String, on: Boolean, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Modern.text)
            Text(about, color = Modern.dim, fontSize = 12.sp)
        }
        Switch(on, set)
    }
}

/** Three dots that take turns: the model is working, nothing written yet. */
@Composable
internal fun Dots() {
    val t by rememberInfiniteTransition(label = "dots").animateFloat(0f, 3f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "dot")
    Row(Modifier.padding(vertical = 6.dp).says("Working on it"), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(3) { i -> Box(Modifier.size(7.dp).clip(CircleShape).background(if (t.toInt() == i) Modern.label else Modern.disabled)) }
    }
}

/** The big round button of Talk and the assistant: a ring in the colour of what it's doing,
 *  and a slow ripple while it's live. */
@Composable
internal fun Orb(ring: Color, moving: Boolean, size: Int = 120, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val pulse by rememberInfiniteTransition(label = "orb").animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "ripple")
    Box(Modifier.size((size + 36).dp), contentAlignment = Alignment.Center) {
        if (moving) Canvas(Modifier.fillMaxSize()) {
            drawCircle(ring.copy(alpha = (1f - pulse) * 0.45f), radius = (size / 2f + 16f * pulse).dp.toPx(), center = Offset(this.size.width / 2, this.size.height / 2),
                       style = Stroke(2.dp.toPx()))
        }
        Box(Modifier.size(size.dp).clip(CircleShape).background(Modern.face).border(3.dp, ring, CircleShape)
            .clickable(enabled = onClick != null) { onClick?.invoke() }, contentAlignment = Alignment.Center) { content() }
    }
}

/** Asks for a passphrase. again: it's a new one, so it's typed twice and can't be short. */
@Composable
internal fun PassDialog(title: String, about: String, again: Boolean, action: String, other: String? = null, onOther: () -> Unit = {},
                        onDone: (String) -> Unit, onClose: () -> Unit) {
    var one by remember { mutableStateOf("") }   // never saved with the screen: a passphrase isn't written anywhere
    var two by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onClose, properties = KEEP, containerColor = Modern.face, title = { Text(title) },
        text = { PassFields(about, again, one, two, { one = it }, { two = it }, other, onOther) { if (passOk(one, two, again)) onDone(one) } },
        confirmButton = { TextButton(enabled = passOk(one, two, again), onClick = { onDone(one) }) { Text(action) } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}

/** A new passphrase is at least 8 characters, typed the same twice; an old one is just not empty. */
internal fun passOk(one: String, two: String, again: Boolean) = if (again) one.length >= 8 && one == two else one.isNotEmpty()

/** What the passphrase window holds (apart from its buttons). */
@Composable
internal fun PassFields(about: String, again: Boolean, one: String, two: String, setOne: (String) -> Unit, setTwo: (String) -> Unit,
                        other: String? = null, onOther: () -> Unit = {}, onEnter: () -> Unit = {}) {
    var show by remember { mutableStateOf(false) }
    val keys = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done)
    Column {
        Text(about, color = Modern.label, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(one, setOne, singleLine = true, colors = fieldColors(), modifier = Modifier.fillMaxWidth(), label = { Text("Passphrase") },
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(), keyboardOptions = keys,
            keyboardActions = KeyboardActions(onDone = { onEnter() }))
        if (again) {
            OutlinedTextField(two, setTwo, singleLine = true, colors = fieldColors(), modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                label = { Text("Again") }, visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(), keyboardOptions = keys,
                keyboardActions = KeyboardActions(onDone = { onEnter() }))
            Text(when {
                one.isEmpty() -> "Four or five unrelated words make a good one. At least 8 characters."
                one.length < 8 -> "At least 8 characters."
                two.isNotEmpty() && one != two -> "The two don't match yet."
                else -> "There's no way back in without it: nobody can reset it, not even you."
            }, color = if (one.length >= 8 && two.isNotEmpty() && one != two) Modern.amber else Modern.dim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Row(Modifier.padding(top = 4.dp)) { Act(if (show) "Hide it" else "Show it") { show = !show } }
        if (other != null) Row { Act(other, onOther) }
    }
}

/** The app is locked: nothing of yours is on the screen until Android says it's you. */
@Composable
internal fun LockScreen(unlock: () -> Unit) {
    LaunchedEffect(Unit) { unlock() }
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        BrandMark(64)
        Text("Phosphor U is locked", color = Modern.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 20.dp))
        Text("Your chats stay on this phone, behind the phone's own lock.", color = Modern.dim, fontSize = 13.sp,
             textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp, bottom = 24.dp))
        Button(onClick = unlock) { Icon(Glyph.Lock, tint = Modern.panel, size = 18.dp); Text("  Unlock") }
    }
}

/** Why an answer is being flagged (Play Edition). */
@Composable
internal fun ReportDialog(onPick: (String) -> Unit, onClose: () -> Unit) {
    AlertDialog(onDismissRequest = onClose, containerColor = Modern.face, title = { Text("Report this answer") },
        text = { Column {
            Text("What's wrong with it? The answer is hidden and kept under Settings, Reports, where you can send it to the developer or delete it. " +
                 "Nothing is sent unless you send it.", color = Modern.label, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            REASONS.forEach { r -> Text(r, color = Modern.text, fontSize = 16.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .clickable { onPick(r) }.padding(horizontal = 8.dp, vertical = 12.dp)) }
        } },
        confirmButton = {}, dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}
internal val REASONS = listOf("Sexual content", "Hateful or harassing", "Dangerous or illegal", "Wrong or misleading", "Something else")

private fun whenWas(time: Long): String = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm", Locale.getDefault()))

// ---------------------------------------------------------------- About you

@Composable
fun AboutYouScreen(vm: UViewModel, s: UState) {
    var text by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<Fact?>(null) }
    var clearing by remember { mutableStateOf(false) }
    val full = s.facts.size >= Memory.MOST
    Column(Modifier.fillMaxSize()) {
        TopBar("About you", "${s.facts.size} of ${Memory.MOST}", back = { vm.go("settings") })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text("Tell Phosphor U something once and it keeps it in mind in every chat: your name, how you like answers, what you're working on. " +
                 "It's a list in your own words, kept on this phone. Nothing is worked out about you behind your back: what's here is what you put here.",
                 color = Modern.dim, fontSize = 13.sp)
            SwitchRow("Use it in chats", "Given to the model with today's date at the start of each answer. Not used in character stories, " +
                "or when asking about a file.", s.settings.remember) { vm.saveSettings(s.settings.copy(remember = it)) }
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(text, { text = it.take(Memory.LONGEST) }, Modifier.weight(1f), singleLine = true, enabled = !full, colors = fieldColors(),
                    shape = RoundedCornerShape(18.dp), placeholder = { Text(if (full) "The list is full" else "I'm vegetarian", color = Modern.dim) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { if (vm.remember(text)) text = "" }))
                Spacer(Modifier.width(8.dp))
                Button(enabled = text.isNotBlank() && !full, onClick = { if (vm.remember(text)) text = "" }) { Text("Add") }
            }
            Text("Or say it in any chat: \"remember that I'm vegetarian\".", color = Modern.dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp))
            s.facts.asReversed().forEach { f ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(14.dp)).background(Modern.face).clickable { editing = f }
                    .padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(f.text, color = Modern.text, fontSize = 15.sp, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
                    IconBtn(Glyph.Close, "Forget: ${f.text}") { vm.forget(f.id) }
                }
            }
            if (s.facts.isNotEmpty()) TextButton(onClick = { clearing = true }, modifier = Modifier.padding(top = 8.dp)) { Text("Forget everything", color = Modern.red) }
        }
    }
    editing?.let { f ->
        var t by remember(f.id) { mutableStateOf(f.text) }
        AlertDialog(onDismissRequest = { editing = null }, properties = KEEP, containerColor = Modern.face, title = { Text("Change it") },
            text = { OutlinedTextField(t, { t = it.take(Memory.LONGEST) }, colors = fieldColors(), modifier = Modifier.fillMaxWidth(), maxLines = 5) },
            confirmButton = { TextButton(onClick = { vm.saveFact(f.copy(text = t)); editing = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } })
    }
    if (clearing) AlertDialog(onDismissRequest = { clearing = false }, containerColor = Modern.face, title = { Text("Forget everything about you?") },
        text = { Text("All ${s.facts.size} are removed from this phone. Chats aren't touched.", color = Modern.label) },
        confirmButton = { TextButton(onClick = { vm.forgetAll(); clearing = false }) { Text("Forget", color = Modern.red) } },
        dismissButton = { TextButton(onClick = { clearing = false }) { Text("Cancel") } })
}

// ---------------------------------------------------------------- privacy and backup

@Composable
fun PrivacyScreen(vm: UViewModel, s: UState) {
    val st = s.settings
    var asking by remember { mutableStateOf(false) }
    var pass by remember { mutableStateOf("") }   // held only while Android's file picker is open
    val plain = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? -> if (uri != null) vm.backUp(uri) }
    val locked = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        // if Android restarted the app while its picker was open the passphrase is gone: never fall back to an unlocked file
        if (uri != null) { if (pass.isEmpty()) vm.fail("The passphrase was lost while the file picker was open, so nothing was written. Start the backup again.") else vm.backUp(uri, pass) }
        pass = ""
    }
    val back = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> if (uri != null) vm.restore(uri) }
    val name = Handoff.fileName("phosphor-u-backup").removeSuffix(".md")
    Column(Modifier.fillMaxSize()) {
        TopBar("Privacy and backup", back = { vm.go("settings") })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text("Your chats, notes, pictures and what you've told it are files in this app's own storage on this phone. Nothing is sent anywhere: " +
                 "there are no accounts, no analytics and no ads. Phosphor U uses the internet only when you tap a download, and every time it does is listed below.",
                 color = Modern.dim, fontSize = 13.sp)
            var policy by remember { mutableStateOf(false) }
            TextButton(onClick = { policy = true }) { Text("Read the privacy policy") }
            if (policy) PolicyScreen { policy = false }
            SwitchRow("App lock", "Ask for your fingerprint, face or the phone's PIN to open Phosphor U, and again after a minute away. It also keeps " +
                "the app out of screenshots and the recent-apps picture.", st.lock) { vm.setLock(it) }
            SwitchRow("Offline lock", "Refuse every connection, downloads included, until you turn this off.", st.offline) { vm.saveSettings(st.copy(offline = it)) }
            HorizontalDivider(color = Modern.edge, modifier = Modifier.padding(vertical = 10.dp))
            Text("Backup", color = Modern.text)
            Text("Uninstalling the app, or losing the phone, loses everything in it. A backup is one file with your chats, personalities, characters, " +
                 "brain dumps, pictures, actions, what you've told it about you and the text of files you asked about (not the models). Lock it with a " +
                 "passphrase and it's safe to keep anywhere.", color = Modern.dim, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                Chip("Back up", icon = Glyph.Lock) { asking = true }
                Chip("Restore") { back.launch(arrayOf("application/zip", "application/octet-stream")) }
            }
            HorizontalDivider(color = Modern.edge, modifier = Modifier.padding(vertical = 10.dp))
            Text("Connections", color = Modern.text)
            Text(if (s.connections.isEmpty()) "None. Phosphor U hasn't contacted anything from this phone."
                 else "Every time Phosphor U has used the internet, newest first. All of them are downloads you asked for.", color = Modern.dim, fontSize = 12.sp)
            s.connections.asReversed().take(100).forEach { c ->
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.Top) {
                    Icon(Glyph.Globe, Modifier.padding(top = 2.dp, end = 10.dp), tint = if (c.ok) Modern.label else Modern.amber, size = 15.dp)
                    Column {
                        Text(c.what, color = Modern.text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(listOf(whenWas(c.time), c.hosts.ifBlank { "nothing reached" }, if (c.bytes >= 1 shl 20) "${c.bytes shr 20} MB" else "${c.bytes shr 10} KB",
                                    if (c.ok) "finished" else "not finished").joinToString(" · "), color = Modern.dim, fontSize = 11.sp)
                    }
                }
            }
        }
    }
    if (asking) PassDialog("Lock the backup", "With a passphrase the file is encrypted (AES-256, the key made from your passphrase with Argon2id), so it's safe " +
        "on a memory card, a computer or a cloud drive.", again = true, action = "Lock and save", other = "Save it without a lock instead",
        onOther = { asking = false; plain.launch("$name.zip") }, onDone = { pass = it; asking = false; locked.launch("$name.locked") }) { asking = false }
}

// ---------------------------------------------------------------- flagged answers (Play Edition)

@Composable
fun ReportsScreen(vm: UViewModel, s: UState) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        TopBar("Reports", "${s.reports.size} kept on this phone", back = { vm.go("settings") })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text("Answers you flagged as offensive or wrong. They were written on this phone by a model you chose, so nobody else has seen them. " +
                 "Sending one tells the developer which model wrote what, so the model list can be fixed. Nothing is sent unless you tap Send.",
                 color = Modern.dim, fontSize = 13.sp)
            if (s.reports.isEmpty()) Text("Nothing flagged. Use Report under any answer.", color = Modern.dim, modifier = Modifier.padding(top = 16.dp))
            s.reports.asReversed().forEach { r ->
                Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).background(Modern.face).padding(14.dp)) {
                    Text(r.why, color = Modern.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(whenWas(r.time) + " · " + r.model.ifBlank { "no model" }, color = Modern.dim, fontSize = 11.sp)
                    Text(r.answer, color = Modern.label, fontSize = 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                    Row {
                        Act("Send to the developer") {
                            val body = "Reason: ${r.why}\nModel: ${r.model}\nApp: Phosphor U ${Edition.NAME} ${org.catetech.phosphor.u.BuildConfig.VERSION_NAME}\n\n" +
                                "Asked:\n${r.asked}\n\nAnswer:\n${r.answer}"
                            val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).putExtra(Intent.EXTRA_SUBJECT, "Phosphor U: reported answer")
                                .putExtra(Intent.EXTRA_TEXT, body)
                            if (Edition.REPORT_TO.isNotEmpty()) mail.putExtra(Intent.EXTRA_EMAIL, arrayOf(Edition.REPORT_TO))
                            runCatching { ctx.startActivity(mail) }.onFailure {
                                runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, body), null)) }
                            }
                        }
                        Act("Delete") { vm.deleteReport(r.id) }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- the guide

private class Tip(val icon: Glyph, val title: String, val about: String, val tryIt: String = "", val go: (() -> Unit)? = null)

/** What the app can do, each with something to try. */
@Composable
fun GuideScreen(vm: UViewModel) {
    val ctx = LocalContext.current
    val tips = listOf(
        Tip(Glyph.Bubble, "Chat", "Ask anything. A model on this phone answers, with no internet and no account. Pick a personality for how it answers, " +
            "and set Thinking higher for harder questions.", "New chat") { vm.newChat("assistant") },
        Tip(Glyph.Bolt, "Instant answers", "Sums, percentages, tips, units, dates, timers and alarms are worked out by the app's own code: at once and " +
            "exactly, even with no model loaded. Try \"18% tip on 64.50\", \"5 miles in km\", \"what day is July 4 2031\" or \"wake me at 6:30\".",
            "15% of 84") { vm.ask("15% of 84") },
        Tip(Glyph.Wave, "Talk", "A hands-free conversation: speak, it answers out loud, speak again. Tap the ring to cut in. The microphone is off " +
            "while it answers.", "Start Talk") { vm.talkNow() },
        Tip(Glyph.Mic, "The phone's assistant", "Make Phosphor U the assistant Android opens when you hold the power or home button: Settings, Apps, " +
            "Default apps, Digital assistant app. A small window listens and answers over whatever you're doing. It's given nothing from the screen.",
            "Open Android's setting") {
                runCatching { ctx.startActivity(Intent(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { runCatching { ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            },
        Tip(Glyph.Pencil, "On text in any app", "Select text anywhere, then tap Phosphor U in the menu over it (it may be under the three dots): " +
            "fix it, shorten it, change its tone, translate it, explain it, or hear it read out. Make your own actions too.", "See the actions") { vm.go("actions") },
        Tip(Glyph.Mic, "Brain dump", "Talk for as long as you like. It's written down as you go, then sorted into to-dos, dates and notes, with your own " +
            "words kept beside it. A date can go straight into your calendar.", "Open Brain dump") { vm.go("dump") },
        Tip(Glyph.File, "Ask a file", "Open a PDF, Word or text file and ask about it. Each answer shows which parts of the file it was given.", ""),
        Tip(Glyph.Grid, "Pixel", "Tiny pictures made on the phone: pixel-art sprites from a few words, and stick figures and flowcharts drawn by code.",
            "Open Pixel") { vm.go("pixel") },
        Tip(Glyph.Person, "Characters", "Stories you play a part in, with a story memory that outlasts a long chat.", "See the characters") { vm.go("characters") },
        Tip(Glyph.Smile, "About you", "Tell it once (\"remember that I'm vegetarian\") and it keeps it in mind. You can read, change and delete " +
            "every word of it.", "Open About you") { vm.go("about") },
        Tip(Glyph.Shield, "Private by construction", "An app lock, an offline lock, a list of every connection the app has ever made, and backups locked " +
            "with a passphrase.", "Open Privacy") { vm.go("privacy") },
        Tip(Glyph.Pin, "Faster ways in", "Hold the app's icon for New chat, Talk, Brain dump and Pixel. Share text or a file from any app to ask about " +
            "it. Pin the chats you return to.", ""))
    Column(Modifier.fillMaxSize()) {
        TopBar("What Phosphor U can do", back = { vm.go("chats") })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            tips.forEach { t ->
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Modern.face).border(1.dp, Modern.edge, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center) { Icon(t.icon, tint = Modern.text, size = 20.dp) }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(t.title, color = Modern.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(t.about, color = Modern.dim, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                        if (t.go != null) Chip(t.tryIt, Modifier.padding(top = 8.dp), onClick = t.go)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- the assistant window

/** Over whatever app you were in: it listens or you type, and the phone answers. */
@Composable
fun AssistWindow(vm: UViewModel, onMic: () -> Unit, onChat: (Assist) -> Unit, onOpen: () -> Unit, onClose: () -> Unit) {
    val t by vm.tools.state.collectAsState()
    val s by vm.state.collectAsState()
    val a = t.assist ?: return
    var text by rememberSaveable { mutableStateOf("") }
    val noModel = s.started && s.loaded == null && s.loading == null
    fun ask() { if (text.isNotBlank()) { vm.tools.assistAsk(text); text = "" } }
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable(onClickLabel = "Close", interactionSource = null, indication = null) { onClose() }
        .statusBarsPadding().navigationBarsPadding().imePadding(), contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.padding(10.dp).widthIn(max = 640.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Modern.bg)
            .border(1.dp, Modern.edge, RoundedCornerShape(24.dp)).clickable(interactionSource = null, indication = null) {}.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(30)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Phosphor U", color = Modern.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(when {
                        s.loading != null -> "loading ${s.loading}…"
                        !s.started -> "starting…"
                        noModel -> "no model loaded: sums, dates and timers still work"
                        else -> "on this phone, offline"
                    }, color = if (noModel) Modern.amber else Modern.dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconBtn(Glyph.Close, "Close", onClick = onClose)
            }
            if (a.listening) Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Orb(if (a.hearing) Modern.accent else Modern.label, moving = true, size = 92, onClick = vm.tools::assistStopHearing) { Icon(Glyph.Mic, tint = Modern.text, size = 28.dp) }
                Text(if (a.hearing) "I hear you: pause when you're done" else "Listening… or type below", color = Modern.dim, fontSize = 13.sp)
            }
            if (a.asked.isNotEmpty()) {
                Text(a.asked, color = Modern.dim, fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
                Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).clip(RoundedCornerShape(16.dp)).background(Modern.face).verticalScroll(rememberScrollState()).padding(14.dp)) {
                    if (a.byApp) Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Glyph.Bolt, tint = Modern.dim, size = 12.dp); Text("  Worked out by the app, not a model", color = Modern.dim, fontSize = 11.sp)
                    }
                    if (a.answer.isNotEmpty()) SelectionContainer { Text(a.answer, color = Modern.text, fontSize = 17.sp) }
                    else if (a.working && (s.loading != null || !s.started)) Text("Waiting for the model to load…", color = Modern.dim)
                    else if (a.working) Dots()
                    if (a.problem.isNotEmpty()) Text(a.problem, color = Modern.amber, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                }
                Row(Modifier.padding(top = 2.dp)) {
                    if (a.working) Act("Stop", vm.tools::assistStop)
                    else if (a.answer.isNotEmpty()) { Act("Open in a chat") { onChat(a) }; Act("Listen") { vm.tools.listen(a.answer) } }
                    if (noModel && !a.byApp) Act("Pick a model", onOpen)
                }
            } else if (a.problem.isNotEmpty()) Text(a.problem, color = Modern.amber, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).border(1.dp, if (a.listening) Modern.accent else Modern.edge, CircleShape)
                    .clickable(enabled = !a.working) { if (a.listening) vm.tools.assistStopHearing() else onMic() }.says(if (a.listening) "Stop listening" else "Speak"),
                    contentAlignment = Alignment.Center) { Icon(Glyph.Mic, tint = if (a.listening) Modern.accent else if (a.working) Modern.disabled else Modern.text) }
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(text, { text = it }, Modifier.weight(1f), singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(24.dp),
                    placeholder = { Text("Ask anything", color = Modern.dim) }, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { ask() }))
                Spacer(Modifier.width(8.dp))
                RoundBtn(Glyph.Send, "Ask", Modern.accent, Modern.panel, enabled = text.isNotBlank() && !a.working) { ask() }
            }
        }
    }
}
