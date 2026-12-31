// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import org.catetech.phosphor.u.UState
import org.catetech.phosphor.u.UViewModel
import org.catetech.phosphor.u.data.Action
import org.catetech.phosphor.u.data.Actions
import org.catetech.phosphor.u.data.Handoff
import org.catetech.phosphor.u.data.Note
import org.catetech.phosphor.u.data.Notes
import org.catetech.phosphor.u.data.PixelCatalog
import org.catetech.phosphor.u.pixel.Art
import org.catetech.phosphor.u.pixel.ArtImage
import org.catetech.phosphor.u.pixel.Sketch
import org.catetech.phosphor.u.pixel.Sprite

private val quiet @Composable get() = ButtonDefaults.buttonColors(containerColor = Modern.face, contentColor = Modern.text)

// ---------------------------------------------------------------- over another app

/** The small window over another app: the text you picked, what to do with it, the answer. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActionWindow(vm: UViewModel, onReplace: (String) -> Unit, onOpen: () -> Unit, onClose: () -> Unit) {
    val t by vm.tools.state.collectAsState()
    val s by vm.state.collectAsState()
    val q = t.quick ?: return
    val clip = LocalClipboardManager.current
    var own by rememberSaveable { mutableStateOf("") }
    var languages by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable(onClickLabel = "Close", interactionSource = null, indication = null) { if (!q.working) onClose() }
        .statusBarsPadding().navigationBarsPadding().imePadding(), contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.padding(10.dp).widthIn(max = 640.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Modern.bg)
            .border(1.dp, Modern.edge, RoundedCornerShape(22.dp)).clickable(interactionSource = null, indication = null) {}.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Phosphor U", color = Modern.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(when {
                        s.loading != null -> "loading ${s.loading}…"
                        !s.started -> "starting…"
                        s.loaded == null -> "no model loaded"
                        else -> "on this phone, offline"
                    }, color = if (s.started && s.loaded == null && s.loading == null) Modern.amber else Modern.dim, fontSize = 12.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconBtn(Glyph.Close, "Close", onClick = onClose)
            }
            Text(q.text.trim(), color = Modern.dim, fontSize = 13.sp, maxLines = if (q.action == null) 4 else 2, overflow = TextOverflow.Ellipsis,
                 modifier = Modifier.padding(vertical = 8.dp))
            if (s.started && s.loaded == null && s.loading == null) {
                Text("Pick a model in Phosphor U first. After that, this works from any app.", color = Modern.label, fontSize = 14.sp)
                Button(onClick = onOpen, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("Open Phosphor U") }
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    t.actions.forEach { a -> Chip(a.name, enabled = !q.working, active = q.action?.id == a.id) { vm.tools.run(a) } }
                    Box {
                        Chip("Translate", enabled = !q.working, active = q.action?.id == "a-translate", icon = Glyph.Globe) { languages = true }
                        DropdownMenu(languages, { languages = false }) {
                            (listOf(s.settings.language) + Actions.LANGUAGES).distinct().forEach { l ->
                                DropdownMenuItem(text = { Text("Into $l") }, onClick = {
                                    languages = false; vm.saveSettings(s.settings.copy(language = l)); vm.tools.run(Actions.translate(l)) })
                            }
                        }
                    }
                    Chip("Listen", icon = Glyph.Speaker) { vm.tools.listen(q.text) }
                }
                OutlinedTextField(own, { own = it }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp), placeholder = { Text("Or say what to do with it", color = Modern.dim) },
                    trailingIcon = { TextButton(enabled = own.isNotBlank() && !q.working, modifier = Modifier.says("Do it"),
                        onClick = { vm.tools.run(Action("own", "Yours", own.trim())) }) { Icon(Glyph.Send, tint = if (own.isNotBlank() && !q.working) Modern.accent else Modern.disabled) } })
                if (q.action != null) {
                    Spacer(Modifier.height(10.dp))
                    Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).clip(RoundedCornerShape(14.dp)).background(Modern.face)
                        .verticalScroll(rememberScrollState()).padding(14.dp)) {
                        if (q.answer.isNotEmpty()) SelectionContainer { Text(q.answer, color = Modern.text, fontSize = 16.sp) }
                        else if (q.working) Text(if (s.loading != null || !s.started) "Waiting for the model to load…" else "Reading it…", color = Modern.dim)
                        if (q.problem.isNotEmpty()) Text(q.problem, color = Modern.amber, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                        // (Qwen3 1.7B turned Tuesday into Monday in Portuguese: docs/TESTING.md)
                        if (q.done && q.action?.id == "a-translate") Text("Check days, numbers and names: a phone-sized model can get them wrong.",
                            color = Modern.dim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (q.working) Button(onClick = vm.tools::quickStop, colors = quiet, modifier = Modifier.weight(1f)) { Text("Stop", color = Modern.red) }
                        else {
                            Button(enabled = q.answer.isNotEmpty(), onClick = { clip.setText(AnnotatedString(q.answer)); onClose() }, colors = quiet,
                                   modifier = Modifier.weight(1f)) { Text("Copy") }
                            Button(enabled = q.answer.isNotEmpty(), onClick = { vm.tools.listen(q.answer) }, colors = quiet, modifier = Modifier.weight(1f)) { Text("Listen") }
                            if (!q.readOnly) Button(enabled = q.done, onClick = { onReplace(q.answer) }, modifier = Modifier.weight(1f)) { Text("Replace") }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- actions

@Composable
fun ActionsScreen(vm: UViewModel) {
    val t by vm.tools.state.collectAsState()
    var editing by remember { mutableStateOf<Action?>(null) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Actions", "one tap on text, in any app", back = { vm.go("chats") })
        LazyColumn(Modifier.weight(1f)) {
            item {
                Text("Select text in any app, then tap Phosphor U in the menu over it (it may be under the three dots). Pick an action, and the " +
                     "answer can take the text's place. Nothing leaves this phone.", color = Modern.label, fontSize = 14.sp, modifier = Modifier.padding(16.dp))
                HorizontalDivider(color = Modern.edge)
            }
            items(t.actions.distinctBy { it.id }, key = { it.id }) { a ->
                Column(Modifier.fillMaxWidth().clickable { editing = a }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(a.name + if (a.builtIn) "" else "  ·  yours", color = Modern.text, fontSize = 16.sp)
                    Text(a.prompt, color = Modern.dim, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                HorizontalDivider(color = Modern.edge.copy(alpha = 0.5f))
            }
        }
        Button(onClick = { editing = Action("x" + System.currentTimeMillis().toString(36), "", "") },
               modifier = Modifier.fillMaxWidth().padding(16.dp)) { Text("New action") }
    }
    editing?.let { a ->
        var name by remember(a) { mutableStateOf(if (a.builtIn) "${a.name} (mine)" else a.name) }
        var prompt by remember(a) { mutableStateOf(a.prompt) }
        AlertDialog(onDismissRequest = { editing = null }, properties = KEEP, containerColor = Modern.face,
            title = { Text(if (a.builtIn) "Copy ${a.name}" else a.name.ifBlank { "New action" }) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("Name on the button") }, singleLine = true, colors = fieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(prompt, { prompt = it }, label = { Text("What to do with the text") }, minLines = 4, maxLines = 10, colors = fieldColors(),
                                  modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            } },
            confirmButton = { TextButton(enabled = name.isNotBlank() && prompt.isNotBlank(), onClick = {
                vm.tools.saveAction(a.copy(id = if (a.builtIn) "x" + System.currentTimeMillis().toString(36) else a.id, name = name.trim().take(40),
                    prompt = prompt.trim(), builtIn = false)); editing = null
            }) { Text("Save") } },
            dismissButton = { Row {
                if (!a.builtIn && t.actions.any { it.id == a.id }) TextButton(onClick = { vm.tools.deleteAction(a.id); editing = null }) { Text("Delete", color = Modern.red) }
                TextButton(onClick = { editing = null }) { Text("Cancel") }
            } })
    }
}

// ---------------------------------------------------------------- brain dump

@Composable
fun DumpScreen(vm: UViewModel, s: UState) {
    val t by vm.tools.state.collectAsState()
    val ctx = LocalContext.current
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val open = t.notes.firstOrNull { it.id == (t.dump ?: openId) }
    var into by remember { mutableStateOf<Note?>(null) }
    fun begin(n: Note?) { vm.tools.startDump(n); openId = vm.tools.state.value.dump }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) begin(into) else vm.micRefused() }
    fun start(n: Note?) {
        into = n
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) begin(n)
        else mic.launch(Manifest.permission.RECORD_AUDIO)
    }
    if (t.dump != null || t.sorting != null) StayAwake()
    if (open != null) { NoteScreen(vm, s, open, onBack = { if (t.dump != null) vm.tools.endDump(); openId = null }, onMore = { start(open) }); return }
    Column(Modifier.fillMaxSize()) {
        TopBar("Brain dump", "say it all, sort it after", back = { vm.go("chats") })
        LazyColumn(Modifier.weight(1f)) {
            if (t.notes.isEmpty()) item {
                Text("Talk for as long as you like: pauses are fine. The phone writes it down as you speak, and the model sorts it into " +
                     "to-dos, dates and notes. Your own words are always kept beside it.", color = Modern.dim, modifier = Modifier.padding(16.dp))
            }
            items(t.notes.distinctBy { it.id }, key = { it.id }) { n ->
                Column(Modifier.fillMaxWidth().clickable { openId = n.id }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(n.title.ifBlank { "Brain dump" }, color = Modern.text, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(n.created)) +
                         " · " + n.said, color = Modern.dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                HorizontalDivider(color = Modern.edge.copy(alpha = 0.5f))
            }
        }
        Button(onClick = { start(null) }, enabled = !s.talking && !s.listening, modifier = Modifier.fillMaxWidth().padding(16.dp)) { Icon(Glyph.Mic, tint = Modern.panel, size = 18.dp); Text("  Start talking") }
    }
}

@Composable
private fun NoteScreen(vm: UViewModel, s: UState, n: Note, onBack: () -> Unit, onMore: () -> Unit) {
    val t by vm.tools.state.collectAsState()
    val ctx = LocalContext.current
    val live = t.dump == n.id
    val sorting = t.sorting == n.id
    var editing by remember { mutableStateOf<String?>(null) }   // "text" or "said"
    var deleting by remember { mutableStateOf(false) }
    val keep = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri: Uri? ->
        if (uri != null) vm.writeTo(uri, "Saved.") { it.write(Notes.markdown(n).toByteArray()); null }
    }
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize()) {
        TopBar(n.title.ifBlank { "Brain dump" }, when {
            !live -> "${n.said.split(' ').count { it.isNotBlank() }} words"
            t.dumpPhase == "starting" -> "getting the microphone ready…"
            t.dumpPhase == "hearing" -> "listening · I hear you"
            t.dumpPhase == "finishing" -> "writing down the last of it…"
            else -> "listening"
        }, back = onBack)
        val scroll = rememberScrollState()
        if (live) androidx.compose.runtime.LaunchedEffect(n.said.length) { scroll.animateScrollTo(scroll.maxValue) }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(16.dp)) {
            if (n.text.isNotBlank()) {
                Checks(n.text) { vm.tools.saveNote(n.copy(text = it)) }
                Row { Act("Edit") { editing = "text" } }
                // a line with a date in it can go into your calendar: your calendar app opens with it filled in, and you save it there
                val dated = remember(n.text) { Notes.dated(n.text) }
                if (dated.isNotEmpty()) {
                    Text("Put in your calendar", color = Modern.dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
                    dated.forEach { (what, day) ->
                        Chip(what.take(34) + (if (what.length > 34) "…" else "") + " · " + day.format(java.time.format.DateTimeFormatter.ofPattern("EEE, MMM d")),
                             Modifier.padding(bottom = 6.dp), icon = Glyph.Calendar) {
                            val at = day.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
                            runCatching { ctx.startActivity(Intent(Intent.ACTION_INSERT).setData(android.provider.CalendarContract.Events.CONTENT_URI)
                                .putExtra(android.provider.CalendarContract.Events.TITLE, what).putExtra(android.provider.CalendarContract.EXTRA_EVENT_ALL_DAY, true)
                                .putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, at).putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, at)) }
                                .onFailure { vm.fail("No calendar app on this phone took it.") }
                        }
                    }
                }
                HorizontalDivider(color = Modern.edge, modifier = Modifier.padding(vertical = 12.dp))
            }
            Text("What you said", color = Modern.dim, fontSize = 12.sp)
            SelectionContainer { Text(n.said.ifBlank { if (live) "Go ahead, I'm listening." else "" }, color = if (n.said.isBlank()) Modern.dim else Modern.text,
                fontSize = 16.sp, modifier = Modifier.padding(top = 6.dp)) }
            if (!live) Row { Act("Edit") { editing = "said" } }
        }
        if (live) Button(onClick = vm.tools::endDump, enabled = t.dumpPhase != "finishing", modifier = Modifier.fillMaxWidth().padding(16.dp)) { Text("Done talking") }
        else Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            if (sorting) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Sorting it… ${t.sortStep}", color = Modern.amber, modifier = Modifier.weight(1f)); TextButton(onClick = vm.tools::stopSort) { Text("Stop") }
            }
            else Button(onClick = { vm.tools.sort(n) }, enabled = s.loaded != null && s.live == null && s.working == null && n.said.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()) { Text(if (s.loaded == null) "Sort it (load a model first)" else if (n.text.isBlank()) "Sort it" else "Sort it again") }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Add more", enabled = !sorting, icon = Glyph.Mic, onClick = onMore)
                Chip("Save .md") { keep.launch(Handoff.fileName(n.title.ifBlank { "brain dump" })) }
                Chip("Share") { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, (n.text.ifBlank { n.said }).take(200_000)), null)) }
                Chip("Delete") { deleting = true }
            }
        }
    }
    editing?.let { which ->
        var text by remember(which) { mutableStateOf(if (which == "text") n.text else n.said) }
        var title by remember(which) { mutableStateOf(n.title) }
        AlertDialog(onDismissRequest = { editing = null }, properties = KEEP, containerColor = Modern.face, title = { Text("Edit") }, text = { Column {
            OutlinedTextField(title, { title = it }, singleLine = true, label = { Text("Title") }, colors = fieldColors(), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(text, { text = it }, minLines = 6, maxLines = 14, colors = fieldColors(), modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        } }, confirmButton = { TextButton(onClick = {
            vm.tools.saveNote(if (which == "text") n.copy(title = title.trim(), text = text.trim()) else n.copy(title = title.trim(), said = text.trim())); editing = null
        }) { Text("Save") } }, dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } })
    }
    if (deleting) AlertDialog(onDismissRequest = { deleting = false }, containerColor = Modern.face, title = { Text("Delete this brain dump?") },
        text = { Text("Your words and what was made of them.", color = Modern.label) },
        confirmButton = { TextButton(onClick = { deleting = false; vm.tools.deleteNote(n.id); onBack() }) { Text("Delete", color = Modern.red) } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } })
}

/** Markdown with boxes you can tick: "- [ ] " and "- [x] " lines. */
@Composable
private fun Checks(text: String, onChange: (String) -> Unit) {
    val lines = text.lines()
    lines.forEachIndexed { i, l ->
        val box = Regex("^- \\[([ xX])] (.*)$").find(l)
        when {
            box != null -> {
                val on = box.groupValues[1] != " "
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                    onChange(lines.toMutableList().also { it[i] = "- [${if (on) " " else "x"}] ${box.groupValues[2]}" }.joinToString("\n"))
                }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(20.dp).clip(RoundedCornerShape(5.dp)).background(if (on) Modern.accent else Modern.bg)
                        .border(1.5.dp, if (on) Modern.accent else Modern.label, RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
                        if (on) Icon(Glyph.Check, tint = Modern.bg, size = 14.dp)
                    }
                    Text(box.groupValues[2], color = if (on) Modern.dim else Modern.text, fontSize = 16.sp, modifier = Modifier.padding(start = 12.dp))
                }
            }
            l.isNotBlank() -> SelectionContainer { Column(Modifier.padding(vertical = 3.dp)) { blocks(l).forEach { Part(it) } } }
        }
    }
}

// ---------------------------------------------------------------- Phosphor Pixel

@Composable
fun PixelScreen(vm: UViewModel, s: UState) {
    val t by vm.tools.state.collectAsState()
    var sprites by rememberSaveable { mutableStateOf(t.made.firstOrNull()?.sprite != false) }
    var text by rememberSaveable { mutableStateOf("") }
    var open by remember { mutableStateOf<Art?>(null) }
    open?.let { a -> ArtScreen(vm, a) { open = null }; return }
    if (t.pixelLoad != null || t.making != null || t.drawing) StayAwake()
    val busy = t.making != null || t.drawing
    fun go() { if (sprites) vm.tools.sprites(text) else vm.tools.draw(text) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Phosphor Pixel", "tiny pictures, made on this phone", back = { vm.go("chats") })
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Pixel sprite", active = sprites, enabled = !busy) { sprites = true }
                    Chip("Stick figures & steps", active = !sprites, enabled = !busy) { sprites = false }
                }
            }
            if (sprites && !t.pixelReady) item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Modern.face).padding(16.dp)) {
                    Text("Get the sprite model", color = Modern.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("mini-pixel-art by AnticPan (MIT), 18 MB, from Hugging Face, once and checked. Then it works offline. It learned from " +
                         "pictures made with the Krea 2 image model, whose own terms may matter if you sell what you make.",
                         color = Modern.dim, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                    val p = t.pixelLoad
                    if (p != null) { LinearProgressIndicator({ p }, Modifier.fillMaxWidth()); TextButton(onClick = vm.tools::stopPixel) { Text("Pause") } }
                    else Button(onClick = vm.tools::getPixel) { Text("Download it") }
                }
            } else item {
                OutlinedTextField(text, { text = it.take(300) }, colors = fieldColors(), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth(), maxLines = 4,
                    placeholder = { Text(if (sprites) "red potion bottle, black cat, skull" else "a man waving at his dog, or: wake up -> coffee -> work", color = Modern.dim) })
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (sprites) "One thing, a few plain words." else if (s.loaded != null) "The chat model plans it, the app draws it." else "No model loaded: it draws the things it finds in your words.",
                         color = Modern.dim, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
                    if (busy) Button(onClick = { if (sprites) vm.tools.stopMaking() else vm.tools.stopDrawing() }, colors = quiet) { Text("Stop", color = Modern.red) }
                    else Button(onClick = ::go, enabled = text.isNotBlank() && (sprites || (s.live == null && s.working == null))) { Text(if (t.made.isEmpty()) "Make it" else "Again") }
                }
                t.making?.let { p -> LinearProgressIndicator({ p }, Modifier.fillMaxWidth().padding(top = 8.dp)) }
                if (t.drawing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
                if (t.missed.isNotEmpty()) Text("It doesn't know: ${t.missed.joinToString(", ")}. Those words were left out.", color = Modern.amber, fontSize = 12.sp,
                                                modifier = Modifier.padding(top = 8.dp))
            }
            if (t.made.isNotEmpty()) item {
                Text("Tap one to change it, keep it or share it.", color = Modern.dim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                if (t.made.first().sprite) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { t.made.forEach { a -> Thumb(a, Modifier.weight(1f)) { open = a } } }
                else Thumb(t.made.first(), Modifier.fillMaxWidth()) { open = t.made.first() }
            }
            if (t.arts.isNotEmpty()) item { Text("Your pictures", color = Modern.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp)) }
            items(t.arts.distinctBy { it.id }.chunked(4), key = { r -> r.first().id }) { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    r.forEach { a -> Thumb(a, Modifier.weight(1f), square = true) { open = a } }
                    repeat(4 - r.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (t.pixelReady && t.making == null) item { Act("Remove the sprite model (frees 18 MB)", vm.tools::removePixel) }
        }
    }
}

@Composable
private fun Thumb(a: Art, modifier: Modifier, square: Boolean = a.sprite, onClick: () -> Unit) {
    val b = remember(a) { ArtImage.of(a, false).asImageBitmap() }
    Image(b, "Picture: ${a.prompt}", filterQuality = if (a.sprite) FilterQuality.None else FilterQuality.Medium,
        contentScale = ContentScale.Fit, modifier = modifier.then(if (square) Modifier.aspectRatio(1f) else Modifier.aspectRatio(b.width.toFloat() / b.height))
            .clip(RoundedCornerShape(12.dp)).background(if (a.sprite) Modern.face else Color.White).clickable(onClick = onClick).padding(if (a.sprite) 8.dp else 0.dp))
}

/** One picture, big: paint on a sprite, or change a drawing's list; then keep, save or share it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArtScreen(vm: UViewModel, first: Art, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val t by vm.tools.state.collectAsState()
    var art by remember { mutableStateOf(first) }
    var undo by remember { mutableStateOf(listOf<Art>()) }
    var colour by remember { mutableStateOf(first.px.let { Sprite.colours(it, 1).firstOrNull() } ?: 0xFF33FF8A.toInt()) }
    var fill by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    val kept = t.arts.any { it.id == art.id }
    fun change(a: Art) { if (a != art) { undo = (undo + art).takeLast(50); art = a } }
    fun back() { if (undo.isNotEmpty()) leaving = true else onClose() }
    BackHandler { back() }
    val png = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { u: Uri? -> if (u != null) vm.tools.export(art, u, false) }
    val svg = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/svg+xml")) { u: Uri? -> if (u != null) vm.tools.export(art, u, true) }
    Column(Modifier.fillMaxSize()) {
        TopBar(art.prompt.ifBlank { "Picture" }, if (art.sprite) "tap or drag to paint" else "drawn by the app: sharp at any size", back = ::back) {
            TextButton(enabled = undo.isNotEmpty(), onClick = { art = undo.last(); undo = undo.dropLast(1) }) { Text("Undo") }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (art.sprite) {
                val now = androidx.compose.runtime.rememberUpdatedState(art)
                val paint = androidx.compose.runtime.rememberUpdatedState(colour to fill)
                Canvas(Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp)).says("The sprite, 16 by 16 pixels")
                    .pointerInput(art.id) { awaitEachGesture {
                        // one stroke is one undo
                        val before = now.value
                        var px = before.px
                        fun at(o: Offset) {
                            val x = (o.x / size.width * Sprite.SIZE).toInt(); val y = (o.y / size.height * Sprite.SIZE).toInt()
                            px = if (paint.value.second) Sprite.fill(px, x, y, paint.value.first) else Sprite.set(px, x, y, paint.value.first)
                            art = before.copy(px = px)
                        }
                        val down = awaitFirstDown(); down.consume(); at(down.position)
                        while (true) {
                            val e = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!e.pressed) break
                            e.consume(); if (!paint.value.second) at(e.position)
                        }
                        if (px != before.px) undo = (undo + before).takeLast(50)
                    } }) {
                    val c = size.width / Sprite.SIZE
                    for (y in 0 until Sprite.SIZE) for (x in 0 until Sprite.SIZE) {
                        val p = art.px[y * Sprite.SIZE + x]
                        drawRect(if (p != 0) Color(p) else if ((x + y) % 2 == 0) Color(0xFF1C2029) else Color(0xFF242934), Offset(x * c, y * c), Size(c + 0.6f, c + 0.6f))
                    }
                }
                Spacer(Modifier.height(12.dp))
                val swatches = remember(first) { (Sprite.colours(first.px, 14) + listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFE5484D.toInt(), 0xFFF5A623.toInt(), 0xFFF7D038.toInt(), 0xFF33FF8A.toInt(), 0xFF3B82F6.toInt(), 0xFF8B5CF6.toInt())).distinct() }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    swatches.forEach { c -> Box(Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(Color(c)).border(if (colour == c) 3.dp else 1.dp,
                        if (colour == c) Modern.accent else Modern.edge, RoundedCornerShape(8.dp)).clickable { colour = c }.says("Colour #%06X".format(c and 0xFFFFFF))) }
                }
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Pencil", active = !fill && colour != 0) { fill = false; if (colour == 0) colour = swatches.first() }
                    Chip("Fill", active = fill) { fill = !fill }
                    Chip("Eraser", active = colour == 0) { colour = 0; fill = false }
                    Chip("Flip") { change(art.copy(px = Sprite.flip(art.px))) }
                    Chip("Phosphor green") { change(art.copy(px = Sprite.tint(art.px, 0xFF33FF8A.toInt()))) }
                    Chip("Grey") { change(art.copy(px = Sprite.tint(art.px, 0xFFF2F2F2.toInt()))) }
                }
            } else {
                val picture = remember(art.scene) { ArtImage.sketch(Sketch.draw(Sketch.read(art.scene)), 1200).asImageBitmap() }
                Image(picture, "Drawing: ${art.prompt}", Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)))
                // what's typed stays as typed; the picture follows whenever it can be drawn
                var typed by remember { mutableStateOf(art.scene) }
                androidx.compose.runtime.LaunchedEffect(art.scene) { if (Sketch.read(typed) != Sketch.read(art.scene)) typed = art.scene }
                OutlinedTextField(typed, { v -> typed = v.take(1000); if (!Sketch.read(typed).empty) change(art.copy(scene = typed)) }, label = { Text("What's in it: change the list, and the picture follows") },
                    colors = fieldColors(), modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
                Text("A person can wave, walk, run, sit, jump, cheer, point, sleep or kneel, and be happy, sad, angry or surprised. Put words they say in \"quotes\".",
                     color = Modern.dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.tools.saveArt(art); undo = emptyList() }, enabled = !kept || undo.isNotEmpty()) { Text(if (kept && undo.isEmpty()) "Kept" else "Keep it") }
            Button(colors = quiet, onClick = {
                val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", vm.tools.shareable(art))
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
            }) { Text("Share") }
            Button(colors = quiet, onClick = { png.launch(ArtImage.fileName(art, ".png")) }) { Text("PNG") }
            if (!art.sprite) Button(colors = quiet, onClick = { svg.launch(ArtImage.fileName(art, ".svg")) }) { Text("SVG") }
            if (kept) Button(colors = quiet, onClick = { vm.tools.deleteArt(art.id); onClose() }) { Text("Delete", color = Modern.red) }
        }
    }
    if (leaving) AlertDialog(onDismissRequest = { leaving = false }, containerColor = Modern.face, title = { Text("Keep your changes?") },
        confirmButton = { TextButton(onClick = { vm.tools.saveArt(art); onClose() }) { Text("Keep") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Drop them", color = Modern.red) } })
}

/** The passages of the file an answer was given, folded away under it. */
@Composable
internal fun Sources(read: String, sources: List<org.catetech.phosphor.u.data.Source>) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text((if (open) "▾ " else "▸ ") + "From the file (${sources.size})", color = Modern.accent, fontSize = 13.sp,
             modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { open = !open }.padding(vertical = 6.dp, horizontal = 2.dp))
        Text(read, color = Modern.dim, fontSize = 12.sp)
        if (open) SelectionContainer { Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            sources.forEach { Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Modern.input).padding(10.dp)) {
                Text("[${it.n}] ${it.where}", color = Modern.accent, fontSize = 12.sp)
                Text(it.text, color = Modern.label, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            } }
        } }
    }
}
