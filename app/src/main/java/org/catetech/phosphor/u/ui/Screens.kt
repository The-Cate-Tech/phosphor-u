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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import org.catetech.phosphor.u.Live
import org.catetech.phosphor.u.UState
import org.catetech.phosphor.u.UViewModel
import org.catetech.phosphor.u.data.Catalog
import org.catetech.phosphor.u.data.Character
import org.catetech.phosphor.u.data.Chat
import org.catetech.phosphor.u.data.Handoff
import org.catetech.phosphor.u.data.LEVELS
import org.catetech.phosphor.u.data.Msg
import org.catetech.phosphor.u.data.Persona
import org.catetech.phosphor.u.voice.VOICES

@Composable
fun App(vm: UViewModel) {
    val s by vm.state.collectAsState()
    Box(Modifier.fillMaxSize().background(Modern.bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        BackHandler(enabled = s.screen != "chats") { vm.go("chats") }
        Column(Modifier.fillMaxSize()) { Box(Modifier.weight(1f)) { when (s.screen) {
            "chat" -> ChatScreen(vm, s)
            "models" -> ModelsScreen(vm, s)
            "personas" -> PersonasScreen(vm, s)
            "characters" -> CharactersScreen(vm, s)
            "settings" -> SettingsScreen(vm, s)
            "actions" -> ActionsScreen(vm)
            "dump" -> DumpScreen(vm, s)
            "pixel" -> PixelScreen(vm, s)
            else -> ChatsScreen(vm, s)
        } }
        if (s.screen != "chat") Credit() }  // a chat keeps the whole screen for the chat
        s.notice?.let { msg ->
            LaunchedEffect(msg) { kotlinx.coroutines.delay(if (msg.length > 60) 5000L else 2500L); vm.dismissNotice() }
            Text(msg, color = Modern.text, fontSize = 14.sp, modifier = Modifier.align(Alignment.BottomCenter)
                .padding(bottom = 96.dp, start = 16.dp, end = 16.dp).clip(RoundedCornerShape(12.dp))
                .background(Modern.select).padding(horizontal = 16.dp, vertical = 10.dp))
        }
        s.lastCrash?.let { report ->
            val clip = androidx.compose.ui.platform.LocalClipboardManager.current
            AlertDialog(onDismissRequest = vm::dismissCrash, containerColor = Modern.face,
                title = { Text("Phosphor U stopped last time") },
                text = { Column {
                    Text("This is what went wrong. It stays on this phone; copy it into a bug " +
                         "report if you like.", color = Modern.label, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(report.lineSequence().take(14).joinToString("\n"), color = Modern.dim,
                         fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                } },
                confirmButton = { TextButton(onClick = {
                    clip.setText(androidx.compose.ui.text.AnnotatedString(report)); vm.dismissCrash()
                }) { Text("Copy") } },
                dismissButton = { TextButton(onClick = vm::dismissCrash) { Text("Close") } })
        }
        s.error?.let { msg ->
            AlertDialog(onDismissRequest = vm::dismissError, containerColor = Modern.face,
                confirmButton = { TextButton(onClick = vm::dismissError) { Text("OK") } },
                text = { Text(msg, color = Modern.text) })
        }
    }
}

// ---------------------------------------------------------------- shared pieces

/** The app, its version and who made it: along the bottom edge, small and out of the way. */
@Composable
private fun Credit() {
    Text("Phosphor U ${org.catetech.phosphor.u.BuildConfig.VERSION_NAME} · By Dennis Godowsky, a.k.a. Cate-Tech",
         color = Modern.dim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
         textAlign = androidx.compose.ui.text.style.TextAlign.Center,
         modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp))
}

/** What a button made of a symbol says to TalkBack. */
internal fun Modifier.says(what: String) = this.semantics { contentDescription = what }

internal val KEEP = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false)  // a stray tap mustn't lose your writing

@Composable
internal fun TopBar(title: String, sub: String? = null, back: (() -> Unit)? = null,
                   actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (back != null) TextButton(onClick = back, modifier = Modifier.says("Back")) { Text("‹", fontSize = 24.sp, color = Modern.label) }
        else Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Modern.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                 maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, color = Modern.dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
    HorizontalDivider(color = Modern.edge)
}

@Composable
internal fun Chip(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, active: Boolean = false,
                 onClick: () -> Unit) {
    Text(label, color = if (!enabled) Modern.disabled else if (active) Modern.accent else Modern.label,
         fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
         modifier = modifier.clip(RoundedCornerShape(14.dp)).background(if (active) Modern.select else Modern.face)
             .border(1.dp, if (active) Modern.accent else Modern.edge, RoundedCornerShape(14.dp))
             .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp))
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Modern.accent, unfocusedBorderColor = Modern.edge,
    focusedContainerColor = Modern.input, unfocusedContainerColor = Modern.input,
    cursorColor = Modern.accent, focusedTextColor = Modern.text, unfocusedTextColor = Modern.text)

private fun gb(bytes: Long) = "%.1f GB".format(bytes / 1e9)

// ---------------------------------------------------------------- chats

@Composable
fun ChatsScreen(vm: UViewModel, s: UState) {
    var deleting by remember { mutableStateOf<Chat?>(null) }
    var renaming by remember { mutableStateOf<Chat?>(null) }
    var find by remember { mutableStateOf("") }
    val shown = remember(s.chats, find) {
        val words = find.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) s.chats else s.chats.filter { c ->
            words.all { w -> c.title.contains(w, true) || c.messages.any { it.content.contains(w, true) } }
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Phosphor U", color = Modern.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Text(when {
                    s.loading != null -> "loading ${s.loading}…"
                    s.loaded != null -> s.described.ifBlank { s.loaded.name }
                    else -> "no model loaded: Models below"
                }, color = if (s.loaded != null) Modern.dim else Modern.amber, fontSize = 13.sp, maxLines = 1,
                     overflow = TextOverflow.Ellipsis)
            }
            TextButton(onClick = { vm.go("settings") }, modifier = Modifier.says("Settings")) { Text("⚙", color = Modern.label, fontSize = 22.sp) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("⌬ Models") { vm.go("models") }
            Chip("🎭 Characters") { vm.go("characters") }
            Chip("☺ Personalities") { vm.go("personas") }
        }
        Spacer(Modifier.height(8.dp))
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> if (uri != null) vm.receiveFile(uri) }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("🎙 Brain dump") { vm.go("dump") }
            Chip("📄 Ask a file") { ask.launch(ASKABLE) }
            Chip("▦ Pixel") { vm.go("pixel") }
            Chip("✎ Actions") { vm.go("actions") }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = Modern.edge)
        // a few chats don't need a search box; many do
        if (s.chats.size > 7 || find.isNotEmpty()) OutlinedTextField(find, { find = it }, singleLine = true,
            colors = fieldColors(), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("Search your chats", color = Modern.dim) },
            trailingIcon = if (find.isEmpty()) null else ({ TextButton(onClick = { find = "" }, modifier = Modifier.says("Clear the search")) { Text("✕", color = Modern.label) } }))
        LazyColumn(Modifier.weight(1f)) {
            if (find.isNotEmpty() && shown.isEmpty()) item {
                Text("No chat has that in it.", color = Modern.dim, modifier = Modifier.padding(16.dp))
            }
            if (s.models.isEmpty() && s.loaded == null) item { StarterCard(vm, s) }
            if (s.chats.isEmpty()) item {
                Text(if (s.models.isEmpty()) "Everything here runs on this phone, offline. Start with ⌬ Models: " +
                    "download one, or import a .gguf you already have."
                else "No chats yet. Everything stays on this phone.", color = Modern.dim, modifier = Modifier.padding(16.dp))
            }
            items(shown.distinctBy { it.id }, key = { it.id }) { c ->
                Row(Modifier.fillMaxWidth().clickable { vm.open(c) }.padding(start = 16.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.title, color = Modern.text, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text((vm.character(c.character)?.let { "🎭 " + it.name } ?: vm.persona(c.persona).name) + " · " +
                             if (s.live?.chatId == c.id) "answering…"
                             else (c.messages.lastOrNull { it.role == "assistant" }?.content?.lineSequence()?.firstOrNull() ?: ""),
                             color = Modern.dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    ChatMenu(vm, c, onRename = { renaming = c }, onDelete = { deleting = c })
                }
                HorizontalDivider(color = Modern.edge.copy(alpha = 0.5f))
            }
        }
        Button(onClick = { vm.newChat() }, modifier = Modifier.fillMaxWidth().padding(16.dp)) { Text("New chat") }
    }
    deleting?.let { c ->
        AlertDialog(onDismissRequest = { deleting = null }, containerColor = Modern.face,
            title = { Text("Delete \"${c.title}\"?") },
            confirmButton = { TextButton(onClick = { vm.deleteChat(c); deleting = null }) { Text("Delete", color = Modern.red) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } })
    }
    renaming?.let { c -> RenameDialog(c.title, { vm.renameChat(c, it); renaming = null }) { renaming = null } }
}

/** What Android's file picker offers to ask about. */
internal val ASKABLE = arrayOf("application/pdf", "text/*", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/json", "application/xml", "application/x-sh", "application/octet-stream")

/** ⋮ on a chat: rename it, keep it as a file, share it, delete it. */
@Composable
private fun ChatMenu(vm: UViewModel, c: Chat, onRename: () -> Unit, onDelete: () -> Unit) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    val keep = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri: Uri? ->
        if (uri != null) vm.saveMarkdown(c, uri)
    }
    Box {
        TextButton(onClick = { open = true }, modifier = Modifier.says("More for ${c.title}")) { Text("⋮", color = Modern.label, fontSize = 18.sp) }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem(text = { Text("Rename") }, onClick = { open = false; onRename() })
            if (c.messages.isNotEmpty()) {
                DropdownMenuItem(text = { Text("Save as a file (.md)") }, onClick = { open = false; keep.launch(Handoff.fileName(c.title)) })
                DropdownMenuItem(text = { Text("Share the text") }, onClick = {
                    open = false
                    val text = vm.asMarkdown(c)
                    // Android can't pass more than about half a megabyte from app to app
                    if (text.length > 200_000) keep.launch(Handoff.fileName(c.title))
                    else ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, c.title).putExtra(Intent.EXTRA_TEXT, text), null))
                })
            }
            DropdownMenuItem(text = { Text("Delete", color = Modern.red) }, onClick = { open = false; onDelete() })
        }
    }
}

@Composable
private fun RenameDialog(title: String, onSave: (String) -> Unit, onClose: () -> Unit) {
    var name by remember { mutableStateOf(title) }
    AlertDialog(onDismissRequest = onClose, properties = KEEP, containerColor = Modern.face, title = { Text("Rename") },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, colors = fieldColors(), modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(name) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}

/** The first start: one model to begin with, a tap away (too big to ship inside the APK). */
@Composable
private fun StarterCard(vm: UViewModel, s: UState) {
    val e = Catalog.starter
    val progress = s.downloads[e.file]
    Column(Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(16.dp)).background(Modern.face)
        .padding(16.dp)) {
        Text("Start with a model", color = Modern.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text("${e.name}, ${e.approxGb} GB: ${e.about}", color = Modern.dim, fontSize = 13.sp,
             modifier = Modifier.padding(vertical = 6.dp))
        Text("Downloaded from Hugging Face once, checked, then everything runs on this phone. " +
             "Wi-Fi recommended.", color = Modern.dim, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        if (progress != null) {
            if (progress >= 0) LinearProgressIndicator({ progress }, Modifier.fillMaxWidth())
            else LinearProgressIndicator(Modifier.fillMaxWidth())
            StayAwake()
            Text("Keep Phosphor U on the screen until it's done: Android pauses apps that aren't. " +
                 "It goes on where it was if that happens.", color = Modern.dim, fontSize = 12.sp)
            TextButton(onClick = { vm.cancelDownload(e.file) }) { Text("Pause") }
        } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.download(e) }) { Text(if (e.file in s.partials) "Resume (${gb(s.partials[e.file]!!)} is here)" else "Download it") }
            TextButton(onClick = { vm.go("models") }) { Text("Other models") }
        }
    }
}

// ---------------------------------------------------------------- one chat

@Composable
fun ChatScreen(vm: UViewModel, s: UState) {
    val chat = s.chat ?: return
    val ctx = LocalContext.current
    val drafts by vm.draftsState.collectAsState()
    val text = drafts[chat.id].orEmpty()
    var deleting by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var personaMenu by remember { mutableStateOf(false) }
    var memoryOpen by remember { mutableStateOf(false) }
    val ch = vm.character(chat.character)
    val attach = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> if (uri != null) vm.attach(uri) }
    var thinkMenu by remember { mutableStateOf(false) }
    // each chat opens at its own end, from the first frame
    val list = remember(chat.id) { LazyListState(maxOf(chat.messages.size - 1, 0), Int.MAX_VALUE / 2) }
    val persona = vm.persona(chat.persona)
    val level = chat.thinking.ifBlank { if (ch != null) "off" else persona.thinking }
    // the answer being written, if it belongs to this chat (it keeps going if you open another)
    val live = s.live?.takeIf { it.chatId == chat.id }
    val busyElsewhere = s.live != null && live == null
    var talkAfterAsk by remember { mutableStateOf(false) }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) vm.micRefused() else if (talkAfterAsk) vm.startTalk()
        talkAfterAsk = false
    }
    fun hasMic() = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    // Talk is hands-free: the screen stays on while it lasts (turning off would end it)
    if (s.talking || live != null) StayAwake()
    val count = chat.messages.size + (if (live != null) 1 else 0)
    // The end of the answer is kept in view while it's written, until you drag the chat to
    // read something else; drag back down to the end and it follows again.
    var follow by remember(chat.id) { mutableStateOf(true) }
    LaunchedEffect(list) {
        launch { list.interactionSource.interactions.collect { if (it is DragInteraction.Start) follow = false } }
        snapshotFlow { list.isScrollInProgress to list.canScrollForward }.collect { (moving, more) -> if (!moving && !more) follow = true }
    }
    LaunchedEffect(list) {  // the keyboard opening mustn't hide the end
        snapshotFlow { list.layoutInfo.viewportSize.height }.collect {
            val n = list.layoutInfo.totalItemsCount
            if (follow && n > 0) list.scrollToItem(n - 1, Int.MAX_VALUE / 2)
        }
    }
    LaunchedEffect(live != null) { if (live != null) follow = true }
    LaunchedEffect(chat.id, count, live?.answer?.length, live?.thought?.length) {
        if (count > 0 && follow) list.scrollToItem(count - 1, Int.MAX_VALUE / 2)
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(chat.title, s.loaded?.name ?: "no model loaded", back = { vm.go("chats") }) {
            // in a scene, ＋ starts a new one with the same character
            TextButton(onClick = { if (ch != null) vm.startScene(ch) else vm.newChat(chat.persona) },
                       modifier = Modifier.says(if (ch != null) "New scene" else "New chat")) {
                Text("＋", color = Modern.label, fontSize = 20.sp)
            }
            if (chat.messages.isNotEmpty()) ChatMenu(vm, chat, onRename = { renaming = true }, onDelete = { deleting = true })
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, verticalArrangement = Arrangement.spacedBy(10.dp),
                   contentPadding = PaddingValues(12.dp)) {
            if (chat.messages.isEmpty() && live == null && chat.doc.isNotEmpty()) item {
                Text("Ask about ${chat.docName}. The model gets the parts of it that share your question's words, and you can see which under " +
                     "each answer. Small models get things wrong: check what matters.", color = Modern.dim)
            }
            else if (chat.messages.isEmpty() && live == null) item {
                Text("${ch?.name ?: persona.name}, on ${s.loaded?.name ?: "no model yet"}. Everything stays on this phone." +
                     (if (s.loaded == null) " Load a model under ⌬ Models first." else ""), color = Modern.dim)
            }
            itemsIndexed(chat.messages) { i, m ->
                val idle = s.live == null && !s.talking
                val lastYou = i == chat.messages.indexOfLast { it.role == "user" }
                if (m.role == "user") YouBubble(m.content, onEdit = if (idle && lastYou) vm::editLast else null,
                    // no answer came (it was stopped, or failed): ask again from here
                    onAgain = if (idle && i == chat.messages.lastIndex) vm::tryAgain else null)
                else AiBubble(m, null, onAgain = if (idle && i == chat.messages.lastIndex && chat.messages.any { it.role == "user" }) vm::tryAgain else null,
                              onMore = if (idle && i == chat.messages.lastIndex && m.cut.isNotEmpty() && m.content.isNotEmpty()) vm::goOn else null)
            }
            live?.let { l -> item { AiBubble(null, l) } }
        }
        if (deleting) AlertDialog(onDismissRequest = { deleting = false }, containerColor = Modern.face,
            title = { Text("Delete \"${chat.title}\"?") },
            confirmButton = { TextButton(onClick = { deleting = false; vm.deleteChat(chat) }) { Text("Delete", color = Modern.red) } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } })
        if (renaming) RenameDialog(chat.title, { vm.renameChat(chat, it); renaming = false }) { renaming = false }
        if (ch == null && (chat.doc.isNotEmpty() || s.reading != null)) Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("📄 " + (s.reading?.let { "Reading $it…" } ?: chat.docName), color = if (s.reading != null) Modern.amber else Modern.accent, fontSize = 13.sp,
                 maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (s.reading == null && s.live == null) Text("✕", color = Modern.label, fontSize = 15.sp, modifier = Modifier.says("Stop asking about this file")
                .clip(CircleShape).clickable { vm.detach() }.padding(horizontal = 12.dp, vertical = 4.dp))
        }
        // the personality and thinking chips give way first, so Talk and the speaker always fit
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f, fill = false)) {
                Chip(if (ch != null) "🎭 ${ch.name}" else "☺ ${persona.name}", active = ch != null) { personaMenu = true }
                DropdownMenu(personaMenu, { personaMenu = false }) {
                    if (ch != null) {
                        DropdownMenuItem(text = { Text("Story memory" + if (chat.memory.isBlank()) "" else " ✓") },
                                         onClick = { memoryOpen = true; personaMenu = false })
                        HorizontalDivider(color = Modern.edge)
                    }
                    Text("Characters", color = Modern.dim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                    s.characters.forEach { c ->
                        DropdownMenuItem(text = { Text("🎭 " + c.name) }, onClick = { vm.setCharacter(c.id); personaMenu = false })
                    }
                    HorizontalDivider(color = Modern.edge)
                    Text("Personalities", color = Modern.dim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                    s.personas.forEach { p ->
                        DropdownMenuItem(text = { Text(p.name) }, onClick = {
                            vm.setCharacter(""); vm.setPersona(p.id); personaMenu = false
                        })
                    }
                }
            }
            if (memoryOpen && ch != null) MemoryDialog(ch.name, chat.memory,
                onSave = { vm.setMemory(it); memoryOpen = false }, onClose = { memoryOpen = false })
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f, fill = false)) {
                Chip("Thinking: " + if (s.thinks) level.replaceFirstChar { it.uppercase() } else "n/a",
                     enabled = s.thinks) { thinkMenu = true }
                DropdownMenu(thinkMenu, { thinkMenu = false }) {
                    LEVELS.forEach { lv ->
                        DropdownMenuItem(text = { Text(lv.replaceFirstChar { it.uppercase() }) },
                                         onClick = { vm.setThinking(lv); thinkMenu = false })
                    }
                    Text("Off switches thinking off where the model can (Qwen3). gpt-oss always thinks; " +
                         "Low, Medium and High set how much.", color = Modern.dim, fontSize = 12.sp,
                         modifier = Modifier.padding(12.dp).widthIn(max = 260.dp))
                }
            }
            Spacer(Modifier.weight(0.01f))
            Spacer(Modifier.width(8.dp))
            Chip("🗣 Talk", active = s.talking, enabled = s.loaded != null && !busyElsewhere) {
                when {
                    s.talking -> vm.endTalk()
                    hasMic() -> vm.startTalk()
                    else -> { talkAfterAsk = true; mic.launch(Manifest.permission.RECORD_AUDIO) }
                }
            }
            Spacer(Modifier.width(6.dp))
            Chip(if (s.settings.speak) "🔊" else "🔇", active = s.settings.speak,
                 modifier = Modifier.says(if (s.settings.speak) "Reading answers aloud. Tap to turn off" else "Read answers aloud")) {
                if (s.settings.speak) vm.speaker.hush()
                vm.saveSettings(s.settings.copy(speak = !s.settings.speak))
            }
        }
        if (s.talking) TalkPanel(vm, s)
        else Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.Bottom) {
            // hold to talk: Moonshine listens while the button is held
            val listening = s.listening
            Text(if (listening) "●" else "🎙", fontSize = 20.sp, color = if (listening) Modern.red else Modern.text,
                 modifier = Modifier.says("Hold to talk").padding(bottom = 6.dp).clip(CircleShape)
                     .background(if (listening) Modern.select else Modern.bg)
                     .border(1.dp, if (listening) Modern.red else Modern.edge, CircleShape)
                     .pointerInput(Unit) {
                         detectTapGestures(onPress = {
                             if (!hasMic()) {
                                 mic.launch(Manifest.permission.RECORD_AUDIO)
                                 return@detectTapGestures
                             }
                             vm.listen()
                             // however the hold ends (let go, dragged off, the screen changed),
                             // the microphone closes
                             try { tryAwaitRelease() } finally { vm.stopListening() }
                         })
                     }.padding(10.dp))
            Spacer(Modifier.width(8.dp))
            OutlinedTextField(text, { vm.draft(chat.id, it) }, Modifier.weight(1f), maxLines = 6, colors = fieldColors(),
                placeholder = { Text(when {
                    s.listening -> "Listening… let go to send"
                    s.transcribing -> "Writing down what you said…"
                    busyElsewhere -> "Answering in another chat…"
                    else -> "Message"
                }, color = Modern.dim) }, shape = RoundedCornerShape(20.dp),
                trailingIcon = if (ch != null || text.isNotEmpty()) null else ({
                    TextButton(onClick = { attach.launch(ASKABLE) }, enabled = s.reading == null && s.live == null, modifier = Modifier.says("Add a file to ask about")) { Text("📎", fontSize = 18.sp) }
                }))
            Spacer(Modifier.width(8.dp))
            if (live != null) {
                Button(onClick = vm::stop, shape = CircleShape, colors = ButtonDefaults.buttonColors(
                    containerColor = Modern.face, contentColor = Modern.red), modifier = Modifier.says("Stop")) { Text("■") }
            } else {
                Button(onClick = { if (vm.send(text)) vm.draft(chat.id, "") }, shape = CircleShape, modifier = Modifier.says("Send"),
                       enabled = text.isNotBlank() && s.loaded != null && s.loading == null && s.live == null) { Text("↑") }
            }
        }
    }
}

/** Talk, hands-free: one big button that shows what the phone is doing. Tap it while the
 *  model answers or speaks to cut in; End goes back to typing. */
@Composable
private fun TalkPanel(vm: UViewModel, s: UState) {
    val (word, hint, ring) = when (s.talkPhase) {
        "starting" -> Triple("Getting ready", "loading the voice", Modern.dim)
        "hearing" -> Triple("Hearing you", "pause when you're done", Modern.accent)
        "thinking" -> Triple("Thinking", "tap to stop", Modern.amber)
        "speaking" -> Triple("Speaking", "tap to cut in", Modern.green)
        else -> Triple("Listening", "just talk", Modern.label)
    }
    val canCut = s.talkPhase == "thinking" || s.talkPhase == "speaking"
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
           horizontalAlignment = Alignment.CenterHorizontally) {
        if (s.heard.isNotBlank()) Text("You: " + s.heard, color = Modern.dim, fontSize = 13.sp, maxLines = 2,
                                       overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 10.dp))
        Box(Modifier.size(120.dp).clip(CircleShape).background(Modern.face)
                .border(3.dp, ring, CircleShape).clickable(enabled = canCut) { vm.interrupt() },
            contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(word, color = Modern.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(hint, color = Modern.dim, fontSize = 11.sp)
            }
        }
        TextButton(onClick = vm::endTalk, modifier = Modifier.padding(top = 6.dp)) {
            Text("End Talk", color = Modern.red)
        }
        Text("On this phone only. The microphone is off while it answers and speaks.",
             color = Modern.dim, fontSize = 11.sp)
    }
}

/** The screen stays on while this is showing: Talk, an answer being written, a download. */
@Composable
internal fun StayAwake() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        val before = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = before }
    }
}

/** Character mode's story memory: what the character keeps to, however long the chat gets
 *  (the oldest messages fall out of a phone's small context; this never does). */
@Composable
private fun MemoryDialog(name: String, memory: String, onSave: (String) -> Unit, onClose: () -> Unit) {
    var text by remember { mutableStateOf(memory) }
    AlertDialog(onDismissRequest = onClose, properties = KEEP, containerColor = Modern.face,
        title = { Text("Story memory") },
        text = { Column {
            Text("What $name should always remember: names, what happened, promises, where you " +
                 "are. It stays with the story when early messages no longer fit.",
                 color = Modern.dim, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(text, { text = it }, minLines = 5, maxLines = 12, colors = fieldColors(),
                              modifier = Modifier.fillMaxWidth(),
                              placeholder = { Text("e.g. We found the captain's log. Jonas is hiding something.", color = Modern.dim) })
        } },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}

/** A small word under a bubble that does something. */
@Composable
internal fun Act(label: String, onClick: () -> Unit) = Text(label, color = Modern.label, fontSize = 12.sp,
    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp))

@Composable
private fun YouBubble(text: String, onEdit: (() -> Unit)? = null, onAgain: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        SelectionContainer {
            Text(text, color = Modern.text, fontSize = 16.sp, modifier = Modifier.widthIn(max = 520.dp).padding(start = 40.dp)
                .clip(RoundedCornerShape(18.dp)).background(Modern.select).padding(horizontal = 14.dp, vertical = 10.dp))
        }
        if (onEdit != null || onAgain != null) Row {
            if (onAgain != null) Act("Ask again", onAgain)
            if (onEdit != null) Act("Edit", onEdit)
        }
    }
}

@Composable
private fun AiBubble(m: Msg?, live: Live?, onAgain: (() -> Unit)? = null, onMore: (() -> Unit)? = null) {
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    val thought = m?.thought ?: live?.thought ?: ""
    val answer = m?.content ?: live?.answer ?: ""
    var open by remember { mutableStateOf(false) }
    val parts = remember(answer) { blocks(answer) }
    Column(Modifier.fillMaxWidth(0.94f).widthIn(max = 760.dp).clip(RoundedCornerShape(18.dp)).background(Modern.face).padding(14.dp)) {
        if (thought.isNotBlank()) {
            val words = remember(thought) { thought.split(' ', '\n').count { it.isNotBlank() } }
            Text((if (open) "▾ " else "▸ ") + (if (live != null && answer.isEmpty()) "Thinking… " else "Thought ") +
                 "($words words)", color = Modern.dim, fontSize = 13.sp, modifier = Modifier.clickable { open = !open }.padding(vertical = 4.dp))
            if (open) SelectionContainer {
                Text(thought, color = Modern.dim, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
            }
        }
        if (answer.isNotEmpty()) SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { parts.forEach { Part(it) } }
        }
        else if (live != null && thought.isBlank()) Text(live.status.ifBlank { "…" }, color = Modern.dim, fontSize = 14.sp)
        if (m != null) {
            val why = when {
                m.cut.isEmpty() -> null
                m.content.isEmpty() -> "It used all its room thinking. Set Thinking lower, or give this personality a longer answer."
                m.cut == "length" -> "It reached its longest answer."
                else -> "It filled the model's context."
            }
            if (why != null) Text(why, color = Modern.amber, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            if (m.sources.isNotEmpty()) Sources(m.read, m.sources)
            if (m.stats.isNotBlank() || m.stopped) {
                Text(listOfNotNull(m.stats.ifBlank { null }, if (m.stopped) "stopped" else null).joinToString(" · "),
                     color = Modern.dim, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            }
            if (answer.isNotEmpty() || onAgain != null) Row {
                if (answer.isNotEmpty()) Act("Copy") { clip.setText(androidx.compose.ui.text.AnnotatedString(answer)) }
                if (onAgain != null) Act("Try again", onAgain)
                if (onMore != null) Act("Continue", onMore)
            }
        }
    }
}

@Composable
internal fun Part(b: Block) {
    when (b) {
        is Block.Words -> Row {
            if (b.bullet.isNotEmpty()) Text(b.bullet, color = Modern.dim, fontSize = 16.sp,
                                            modifier = Modifier.padding(start = (b.indent.coerceAtMost(4) * 14).dp, end = 8.dp))
            Text(b.text, color = Modern.text, fontSize = if (b.heading) 18.sp else 16.sp,
                 fontWeight = if (b.heading) FontWeight.SemiBold else null)
        }
        is Block.Code -> Text(b.text, color = Modern.label, fontSize = 13.sp,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, softWrap = false,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Modern.input)
                .horizontalScroll(rememberScrollState()).padding(12.dp))
    }
}

// ---------------------------------------------------------------- models

@Composable
fun ModelsScreen(vm: UViewModel, s: UState) {
    val ctx = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.import(uri)
    }
    val memory = remember { ctx.getSystemService(android.app.ActivityManager::class.java)?.let {
        android.app.ActivityManager.MemoryInfo().also(it::getMemoryInfo).totalMem } ?: 0L }
    var deleting by remember { mutableStateOf<org.catetech.phosphor.u.data.ModelFile?>(null) }
    if (s.downloads.isNotEmpty() || s.importing != null) StayAwake()
    deleting?.let { m ->
        AlertDialog(onDismissRequest = { deleting = null }, containerColor = Modern.face,
            title = { Text("Delete ${m.name}?") },
            text = { Text("It frees ${gb(m.bytes)}. To use it again you'd have to download or import it again.", color = Modern.label) },
            confirmButton = { TextButton(onClick = { vm.deleteModel(m); deleting = null }) { Text("Delete", color = Modern.red) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } })
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("Models", "on this phone · one loaded at a time", back = { vm.go("chats") })
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
            item { Text("On this phone", color = Modern.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
            if (s.models.isEmpty()) item {
                Text("None yet. Download one below, or import a .gguf or .litertlm you already have.",
                     color = Modern.dim, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
            }
            items(s.models, key = { "have:" + it.id }) { m ->
                var menu by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth().clickable(enabled = s.loading == null && s.loaded?.id != m.id) { vm.load(m) }
                    .padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(m.name, color = Modern.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${gb(m.bytes)} · ${if (m.kind == "gguf") "llama.cpp (CPU)" else "LiteRT-LM (${s.settings.liteRtBackend.uppercase()})"}",
                             color = Modern.dim, fontSize = 12.sp)
                        if (memory > 0 && m.bytes > memory * 6 / 10) Text("big for this phone's ${gb(memory)} of memory: Android may close the app",
                             color = Modern.amber, fontSize = 12.sp)
                    }
                    when {
                        s.loading == m.name -> Text("loading…", color = Modern.amber, fontSize = 12.sp)
                        s.loaded?.id == m.id -> Text("loaded", color = Modern.green, fontSize = 12.sp)
                    }
                    Box {
                        TextButton(onClick = { menu = true }, modifier = Modifier.says("More for ${m.name}")) { Text("⋮", color = Modern.label) }
                        DropdownMenu(menu, { menu = false }) {
                            if (s.loaded?.id == m.id) DropdownMenuItem(text = { Text("Unload (free the memory)") },
                                onClick = { vm.unload(); menu = false })
                            DropdownMenuItem(text = { Text("Delete from the phone", color = Modern.red) },
                                onClick = { deleting = m; menu = false })
                        }
                    }
                }
                HorizontalDivider(color = Modern.edge.copy(alpha = 0.5f))
            }
            item {
                Spacer(Modifier.height(8.dp))
                Button(onClick = { pick.launch(arrayOf("*/*")) }, enabled = s.importing == null,
                       modifier = Modifier.fillMaxWidth()) {
                    Text(if (s.importing != null) "Copying ${s.importing}…" else "Import a model file")
                }
                if (s.importing != null) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
                Spacer(Modifier.height(20.dp))
                Text("Download", color = Modern.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("From Hugging Face, only when you tap, and each checked before it's used. Phosphor U makes " +
                     "no other connection. Keep the app on the screen while one downloads.",
                     color = Modern.dim, fontSize = 12.sp)
            }
            items(Catalog.entries, key = { "get:" + it.file }) { e ->
                val have = s.models.any { it.id == e.file }
                val progress = s.downloads[e.file]
                val part = s.partials[e.file]?.takeIf { !have && progress == null }
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e.name, color = Modern.text, fontSize = 15.sp)
                            Text("${e.about} · ~${e.approxGb} GB", color = Modern.dim, fontSize = 12.sp)
                        }
                        when {
                            have -> Text("on the phone", color = Modern.green, fontSize = 12.sp)
                            progress != null -> TextButton(onClick = { vm.cancelDownload(e.file) }) { Text("Pause") }
                            e.gated -> TextButton(onClick = {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(e.page)))
                            }) { Text("Open page") }
                            else -> TextButton(onClick = { vm.download(e) }) { Text(if (part != null) "Resume" else "Download") }
                        }
                    }
                    if (part != null) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${gb(part)} of it is on the phone", color = Modern.amber, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { vm.discardPartial(e.file) }) { Text("Discard", color = Modern.red) }
                    }
                    if (progress != null) {
                        if (progress >= 0) LinearProgressIndicator({ progress }, Modifier.fillMaxWidth().padding(top = 4.dp))
                        else LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
                    }
                }
                HorizontalDivider(color = Modern.edge.copy(alpha = 0.5f))
            }
            item {
                Text("Gated models: Hugging Face asks you to accept the licence while signed in. Download it " +
                     "in your browser, then Import it here. Phosphor never signs in for you.",
                     color = Modern.dim, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

// ---------------------------------------------------------------- personalities

@Composable
fun PersonasScreen(vm: UViewModel, s: UState) {
    var editing by remember { mutableStateOf<Persona?>(null) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Personalities", "who the model is in a chat", back = { vm.go("chats") })
        LazyColumn(Modifier.weight(1f)) {
            items(s.personas.distinctBy { it.id }, key = { it.id }) { p ->
                Column(Modifier.fillMaxWidth().clickable { editing = p }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(p.name + if (p.builtIn) "" else "  ·  yours", color = Modern.text, fontSize = 16.sp)
                    Text(p.prompt.ifBlank { "No instructions: the model as it is." }, color = Modern.dim, fontSize = 13.sp,
                         maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                HorizontalDivider(color = Modern.edge.copy(alpha = 0.5f))
            }
        }
        Button(onClick = {
            editing = Persona(id = "p" + System.currentTimeMillis().toString(36), name = "", prompt = "")
        }, modifier = Modifier.fillMaxWidth().padding(16.dp)) { Text("New personality") }
    }
    editing?.let { p -> PersonaEditor(p, onSave = { vm.savePersona(it); editing = null },
        onDelete = if (p.builtIn || s.personas.none { it.id == p.id }) null else ({ vm.deletePersona(p.id); editing = null }),
        onClose = { editing = null }) }
}

@Composable
private fun PersonaEditor(p: Persona, onSave: (Persona) -> Unit, onDelete: (() -> Unit)?, onClose: () -> Unit) {
    // a built-in one is saved as your own copy, so the original stays
    var name by remember { mutableStateOf(if (p.builtIn) "${p.name} (mine)" else p.name) }
    var prompt by remember { mutableStateOf(p.prompt) }
    var temp by remember { mutableStateOf(p.temperature) }
    var thinking by remember { mutableStateOf(p.thinking) }
    var voice by remember { mutableStateOf(p.voice) }
    var length by remember { mutableStateOf(p.maxTokens.toFloat()) }
    AlertDialog(onDismissRequest = onClose, properties = KEEP, containerColor = Modern.face,
        title = { Text(if (p.builtIn) "Copy ${p.name}" else if (p.name.isBlank()) "New personality" else p.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, colors = fieldColors(),
                                  modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(prompt, { prompt = it }, label = { Text("Who they are, how they talk") },
                                  minLines = 4, maxLines = 10, colors = fieldColors(), modifier = Modifier.fillMaxWidth())
                Text("Temperature ${"%.1f".format(temp)}: low is steady, high is surprising", color = Modern.dim, fontSize = 12.sp,
                     modifier = Modifier.padding(top = 10.dp))
                Slider(temp, { temp = (it * 10).roundToInt() / 10f }, valueRange = 0f..1.5f)
                Text("Longest answer: ${length.toInt()} tokens", color = Modern.dim, fontSize = 12.sp)
                Slider(length, { length = (it / 100).roundToInt() * 100f }, valueRange = 200f..4000f)
                Text("Thinking", color = Modern.dim, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LEVELS.forEach { lv -> Chip(lv, active = thinking == lv) { thinking = lv } }
                }
                Text("Voice", color = Modern.dim, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                var voiceMenu by remember { mutableStateOf(false) }
                Box {
                    Chip(VOICES.getOrElse(voice) { VOICES[0] }) { voiceMenu = true }
                    DropdownMenu(voiceMenu, { voiceMenu = false }) {
                        VOICES.forEachIndexed { i, v -> DropdownMenuItem(text = { Text(v) }, onClick = { voice = i; voiceMenu = false }) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                onSave(p.copy(id = if (p.builtIn) "p" + System.currentTimeMillis().toString(36) else p.id,
                              name = name.trim(), prompt = prompt.trim(), temperature = temp, thinking = thinking,
                              voice = voice, maxTokens = length.toInt(), builtIn = false))
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Delete", color = Modern.red) }
                TextButton(onClick = onClose) { Text("Cancel") }
            }
        })
}

// ---------------------------------------------------------------- characters

@Composable
fun CharactersScreen(vm: UViewModel, s: UState) {
    var open by remember { mutableStateOf<Character?>(null) }
    var editing by remember { mutableStateOf<Character?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.importCard(uri)
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("Characters", "someone for the model to play, in a story with you", back = { vm.go("chats") })
        LazyColumn(Modifier.weight(1f)) {
            items(s.characters.distinctBy { it.id }, key = { it.id }) { c ->
                Column(Modifier.fillMaxWidth().clickable { open = c }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text("🎭 " + c.name + if (c.builtIn) "" else "  ·  yours", color = Modern.text, fontSize = 16.sp)
                    Text(c.scene.ifBlank { c.about }.ifBlank { "No scene yet." }, color = Modern.dim, fontSize = 13.sp,
                         maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                HorizontalDivider(color = Modern.edge.copy(alpha = 0.5f))
            }
            item {
                Text("Import a character card from another app (.json, or the .png with the card inside), or a " +
                     "card or story from Phosphor on your computer (.md). It's copied in and stays on this phone.",
                     color = Modern.dim, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { editing = Character(id = "c" + System.currentTimeMillis().toString(36), name = "") },
                   modifier = Modifier.weight(1f)) { Text("New character") }
            Button(onClick = { pick.launch(arrayOf("application/json", "image/png", "text/plain", "text/markdown", "application/octet-stream")) },
                   modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(
                       containerColor = Modern.face, contentColor = Modern.text)) { Text("Import a card") }
        }
    }
    open?.let { c ->
        AlertDialog(onDismissRequest = { open = null }, containerColor = Modern.face,
            title = { Text(c.name) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                if (c.scene.isNotBlank()) Text(c.scene, color = Modern.label, fontSize = 14.sp)
                if (c.you.isNotBlank()) Text("You play " + c.you, color = Modern.dim, fontSize = 13.sp,
                                             modifier = Modifier.padding(top = 8.dp))
                if (c.about.isNotBlank()) Text(c.about, color = Modern.dim, fontSize = 13.sp,
                                               modifier = Modifier.padding(top = 8.dp))
            } },
            confirmButton = { TextButton(onClick = { vm.startScene(c); open = null }) { Text("Start a scene") } },
            dismissButton = { Row {
                if (!c.builtIn) TextButton(onClick = { vm.deleteCharacter(c.id); open = null }) {
                    Text("Delete", color = Modern.red)
                }
                TextButton(onClick = { editing = c; open = null }) { Text(if (c.builtIn) "Copy" else "Edit") }
            } })
    }
    editing?.let { c -> CharacterEditor(c, onSave = { vm.saveCharacter(it); editing = null }, onClose = { editing = null }) }
}

@Composable
private fun CharacterEditor(c: Character, onSave: (Character) -> Unit, onClose: () -> Unit) {
    // a built-in one is saved as your own copy, so the original stays
    var name by remember { mutableStateOf(if (c.builtIn) "${c.name} (mine)" else c.name) }
    var about by remember { mutableStateOf(c.about) }
    var scene by remember { mutableStateOf(c.scene) }
    var you by remember { mutableStateOf(c.you) }
    var greeting by remember { mutableStateOf(c.greeting) }
    var examples by remember { mutableStateOf(c.examples) }
    var temp by remember { mutableStateOf(c.temperature) }
    var length by remember { mutableStateOf(c.maxTokens.toFloat()) }
    var voice by remember { mutableStateOf(c.voice) }
    var voiceMenu by remember { mutableStateOf(false) }
    @Composable fun field(label: String, value: String, set: (String) -> Unit, lines: Int = 3) {
        OutlinedTextField(value, set, label = { Text(label) }, minLines = lines, maxLines = 10, colors = fieldColors(),
                          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
    }
    AlertDialog(onDismissRequest = onClose, properties = KEEP, containerColor = Modern.face,
        title = { Text(if (c.name.isBlank()) "New character" else if (c.builtIn) "Copy ${c.name}" else c.name) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, colors = fieldColors(),
                              modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
            field("Who they are, how they talk", about, { about = it }, 4)
            field("The scene: the world, and where it starts", scene, { scene = it })
            field("Who you play", you, { you = it }, 2)
            field("Their first line", greeting, { greeting = it }, 2)
            field("How they talk (a few example lines)", examples, { examples = it }, 2)
            Text("Temperature ${"%.1f".format(temp)}: higher is wilder", color = Modern.dim, fontSize = 12.sp)
            Slider(temp, { temp = (it * 10).roundToInt() / 10f }, valueRange = 0.3f..1.5f)
            Text("Longest reply: ${length.toInt()} tokens", color = Modern.dim, fontSize = 12.sp)
            Slider(length, { length = (it / 100).roundToInt() * 100f }, valueRange = 200f..2000f)
            Text("Voice", color = Modern.dim, fontSize = 12.sp)
            Box {
                Chip(VOICES.getOrElse(voice) { VOICES[0] }) { voiceMenu = true }
                DropdownMenu(voiceMenu, { voiceMenu = false }) {
                    VOICES.forEachIndexed { i, v -> DropdownMenuItem(text = { Text(v) }, onClick = { voice = i; voiceMenu = false }) }
                }
            }
        } },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                onSave(c.copy(id = if (c.builtIn) "c" + System.currentTimeMillis().toString(36) else c.id,
                              name = name.trim(), about = about.trim(), scene = scene.trim(), you = you.trim(),
                              greeting = greeting.trim(), examples = examples.trim(), temperature = temp,
                              maxTokens = length.toInt(), voice = voice, builtIn = false))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}

// ---------------------------------------------------------------- settings

@Composable
fun SettingsScreen(vm: UViewModel, s: UState) {
    val st = s.settings
    Column(Modifier.fillMaxSize()) {
        TopBar("Settings", back = { vm.go("chats") })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text("Context: ${st.context} tokens", color = Modern.text)
            Text("How much of the conversation the model holds. More takes more memory; a model " +
                 "reloads to use a new value.", color = Modern.dim, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                listOf(2048, 4096, 8192, 16384).forEach { n ->
                    Chip("${n / 1024}K", active = st.context == n) { vm.saveSettings(st.copy(context = n)) }
                }
            }
            Text("CPU threads: ${if (st.threads == 0) "automatic" else st.threads}", color = Modern.text,
                 modifier = Modifier.padding(top = 12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                listOf(0, 2, 4, 6, 8).forEach { n ->
                    Chip(if (n == 0) "auto" else "$n", active = st.threads == n) { vm.saveSettings(st.copy(threads = n)) }
                }
            }
            Text("LiteRT-LM runs on", color = Modern.text, modifier = Modifier.padding(top = 12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                Chip("GPU", active = st.liteRtBackend == "gpu") { vm.saveSettings(st.copy(liteRtBackend = "gpu")) }
                Chip("CPU", active = st.liteRtBackend == "cpu") { vm.saveSettings(st.copy(liteRtBackend = "cpu")) }
            }
            Text("The GPU falls back to the CPU by itself when it can't run a model. Tensor's TPU " +
                 "isn't open to apps outside Google's list yet.", color = Modern.dim, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Read answers out loud (Kokoro)", color = Modern.text, modifier = Modifier.weight(1f))
                Switch(st.speak, { vm.saveSettings(st.copy(speak = it)) })
            }
            Text("Speed ${"%.1f".format(st.speed)}×", color = Modern.dim, fontSize = 12.sp)
            Slider(st.speed, { vm.saveSettings(st.copy(speed = (it * 10).roundToInt() / 10f)) }, valueRange = 0.6f..1.6f)
            TextButton(onClick = { vm.speaker.say("This is Phosphor U, speaking from your phone.", 0) }) {
                Text("Test the voice")
            }
            Text("Talk: your turn ends after ${"%.1f".format(st.pause)} s of quiet", color = Modern.text, modifier = Modifier.padding(top = 12.dp))
            Text("Longer if it cuts in while you're still thinking; shorter if it feels slow.", color = Modern.dim, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                listOf(0.5f, 0.7f, 1.0f, 1.5f, 2.5f).forEach { n ->
                    Chip("$n s", active = st.pause == n) { vm.saveSettings(st.copy(pause = n)) }
                }
            }
            val out = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
                if (uri != null) vm.backUp(uri)
            }
            val back = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
                if (uri != null) vm.restore(uri)
            }
            Text("Your chats", color = Modern.text, modifier = Modifier.padding(top = 12.dp))
            Text("They're only on this phone: uninstalling the app, or losing the phone, loses them. A backup is one " +
                 "zip with your chats, personalities, characters, brain dumps, pictures, actions and the text of files you asked about (not the models). It isn't encrypted: keep it " +
                 "somewhere you trust.", color = Modern.dim, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                Chip("Back up") { out.launch(Handoff.fileName("phosphor-u-backup").removeSuffix(".md") + ".zip") }
                Chip("Restore") { back.launch(arrayOf("application/zip", "application/octet-stream")) }
            }
            if (s.loaded != null) {
                Text("Loaded: ${s.described}", color = Modern.dim, fontSize = 12.sp, modifier = Modifier.padding(top = 16.dp))
                TextButton(onClick = { s.loaded.let { vm.load(it) } }) { Text("Reload with these settings") }
            }
            var licences by remember { mutableStateOf(false) }
            Text("Phosphor U ${org.catetech.phosphor.u.BuildConfig.VERSION_NAME} · free software, " +
                 "GPL-3.0-or-later. Built on llama.cpp (MIT), LiteRT-LM (Apache-2.0), sherpa-onnx (Apache-2.0), " +
                 "Moonshine (MIT), Silero VAD (MIT), Kokoro (Apache-2.0) and PdfBox-Android (Apache-2.0). Nothing you say or type leaves this phone.",
                 color = Modern.dim, fontSize = 12.sp, modifier = Modifier.padding(top = 24.dp))
            TextButton(onClick = { licences = true }) { Text("Licences and source") }
            if (licences) LicencesScreen { licences = false }
        }
    }
}
