// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.catetech.phosphor.u.UState
import org.catetech.phosphor.u.UViewModel
import org.catetech.phosphor.u.data.Chat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** How the home screen sorts and labels your chats. */
object Home {
    /** Pinned first, then by day: Today, Yesterday, Earlier. Each newest first. */
    fun groups(chats: List<Chat>, now: Long, zone: ZoneId): List<Pair<String, List<Chat>>> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        fun day(c: Chat) = Instant.ofEpochMilli(c.updated).atZone(zone).toLocalDate()
        val (pinned, rest) = chats.sortedByDescending { it.updated }.partition { it.pinned }
        return listOf("Pinned" to pinned, "Today" to rest.filter { !day(it).isBefore(today) }, "Yesterday" to rest.filter { day(it) == today.minusDays(1) },
                      "Earlier" to rest.filter { day(it).isBefore(today.minusDays(1)) }).filter { it.second.isNotEmpty() }
    }

    /** When a chat was last touched: the time today, else the date. */
    fun stamp(time: Long, now: Long, zone: ZoneId, locale: Locale): String {
        val t = Instant.ofEpochMilli(time).atZone(zone); val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return when {
            t.toLocalDate() == today -> t.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)).replace('\u202F', ' ')
            t.year == today.year -> t.format(DateTimeFormatter.ofPattern("MMM d", locale))
            else -> t.format(DateTimeFormatter.ofPattern("MMM d, yyyy", locale))
        }
    }

    /** The chats with every word of the search in them, and for each the place it was found. */
    fun find(chats: List<Chat>, query: String): List<Pair<Chat, String>> {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return chats.map { it to "" }
        return chats.mapNotNull { c ->
            if (!words.all { w -> c.title.contains(w, true) || c.messages.any { it.content.contains(w, true) } }) return@mapNotNull null
            val hit = c.messages.firstOrNull { m -> words.any { m.content.contains(it, true) } }?.content.orEmpty()
            val at = words.map { hit.indexOf(it, ignoreCase = true) }.filter { it >= 0 }.minOrNull() ?: 0
            c to if (hit.isEmpty()) "" else (if (at > 30) "…" else "") + hit.substring(maxOf(0, at - 30), minOf(hit.length, at + 90)).replace('\n', ' ').trim()
        }
    }

    val STARTERS = listOf(
        Triple("Explain", "how a heat pump works, simply", "Explain how a heat pump works, in simple words."),
        Triple("Write", "a polite reminder about an unpaid invoice", "Write a short, polite email reminding a client about an unpaid invoice."),
        Triple("Plan", "five dinners for the week on a budget", "Plan five simple dinners for this week on a tight budget."),
        Triple("Learn", "five bash commands worth knowing", "Teach me five bash commands worth knowing, one at a time."))
    val INSTANT = listOf("15% of 84", "72 f in c", "how many days until Easter", "set a timer for 10 minutes")
}

/** The suite's mark: the dark tile of the icons, with a phosphor-green U. */
@Composable
internal fun BrandMark(size: Int = 30) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.24f).dp)).background(Brush.verticalGradient(listOf(Modern.face, Modern.panel)))
        .border(1.dp, Modern.edge, RoundedCornerShape((size * 0.24f).dp)), contentAlignment = Alignment.Center) {
        Text("U", color = Modern.phosphor, fontSize = (size * 0.56f).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun Heading(text: String) = Text(text.uppercase(), color = Modern.dim, fontSize = 11.sp, fontWeight = FontWeight.Medium,
    letterSpacing = 0.8.sp, modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp))

/** Home: your tools, your chats, and a box to ask anything from. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(vm: UViewModel, s: UState) {
    var deleting by remember { mutableStateOf<Chat?>(null) }
    var renaming by remember { mutableStateOf<Chat?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var find by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> if (uri != null) vm.receiveFile(uri) }
    val found = remember(s.chats, find) { Home.find(s.chats, if (searching) find else "") }
    val where = remember(found) { found.associate { it.first.id to it.second } }
    val groups = remember(found) { Home.groups(found.map { it.first }, System.currentTimeMillis(), ZoneId.systemDefault()) }
    val seeking = searching && find.isNotBlank()

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            BrandMark()
            Text("Phosphor U", color = Modern.text, fontSize = 21.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 12.dp))
            IconBtn(Glyph.Search, "Search your chats", tint = if (searching) Modern.accent else Modern.label) { searching = !searching; if (!searching) find = "" }
            IconBtn(Glyph.Help, "What Phosphor U can do") { vm.go("guide") }
            IconBtn(Glyph.Sliders, "Settings") { vm.go("settings") }
        }
        // the model, and the way to the others
        Row(Modifier.padding(horizontal = 14.dp, vertical = 4.dp).clip(RoundedCornerShape(12.dp)).clickable { vm.go("models") }.says("Models")
            .padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(when { s.loading != null -> Modern.amber; s.loaded != null -> Modern.green; else -> Modern.disabled }))
            Text(when {
                s.loading != null -> "Loading ${s.loading}…"
                s.loaded != null -> s.described.ifBlank { s.loaded.name }
                s.models.isEmpty() -> "No model yet: tap to get one"
                else -> "No model loaded: tap to pick one"
            }, color = if (s.loaded != null || s.loading != null) Modern.label else Modern.amber, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                 modifier = Modifier.weight(1f, fill = false).padding(start = 10.dp))
            Text("  ›", color = Modern.dim, fontSize = 15.sp)
        }
        if (searching) OutlinedTextField(find, { find = it }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), placeholder = { Text("Search your chats", color = Modern.dim) },
            trailingIcon = if (find.isEmpty()) null else ({ IconBtn(Glyph.Close, "Clear the search") { find = "" } }))

        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 8.dp)) {
            if (s.models.isEmpty() && s.loaded == null && !seeking) item { StarterCard(vm, s) }
            if (!seeking) item {
                val tools = listOf(
                    Tool(Glyph.Wave, "Talk", "hands-free") { vm.talkNow() }, Tool(Glyph.Mic, "Brain dump", "say it, sort it") { vm.go("dump") },
                    Tool(Glyph.File, "Ask a file", "PDF, Word, text") { ask.launch(ASKABLE) }, Tool(Glyph.Grid, "Pixel", "sprites, sketches") { vm.go("pixel") },
                    Tool(Glyph.Person, "Characters", "stories with you") { vm.go("characters") }, Tool(Glyph.Pencil, "Actions", "on any text") { vm.go("actions") })
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tools.chunked(3).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { t -> ToolTile(t, Modifier.weight(1f)) } } }
                }
            }
            if (seeking && found.isEmpty()) item { Text("No chat has that in it.", color = Modern.dim, modifier = Modifier.padding(20.dp)) }
            if (s.chats.isEmpty() && !seeking) item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Text(if (s.models.isEmpty()) "Everything here runs on this phone, offline. Get a model above to start chatting."
                         else "No chats yet. Ask anything below: it stays on this phone.", color = Modern.dim, fontSize = 14.sp)
                    Text("These the app works out itself, at once, with no model:", color = Modern.dim, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Home.INSTANT.forEach { q -> Chip(q, icon = Glyph.Bolt) { vm.ask(q) } }
                    }
                }
            }
            groups.forEach { (name, chats) ->
                if (groups.size > 1 || name == "Pinned") item(key = "h:$name") { Heading(name) } else item(key = "h:$name") { Heading("Chats") }
                items(chats.distinctBy { it.id }, key = { it.id }) { c ->
                    Row(Modifier.fillMaxWidth().clickable { vm.open(c) }.padding(start = 20.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (c.pinned) Icon(Glyph.Pin, Modifier.padding(end = 6.dp), tint = Modern.accent, size = 13.dp)
                                Text(c.title, color = Modern.text, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(where[c.id].orEmpty().ifEmpty {
                                (vm.character(c.character)?.name ?: vm.persona(c.persona).name) + " · " + if (s.live?.chatId == c.id) "answering…"
                                else (c.messages.lastOrNull { it.role == "assistant" }?.content?.lineSequence()?.firstOrNull() ?: "") },
                                color = Modern.dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                        }
                        Text(Home.stamp(c.updated, System.currentTimeMillis(), ZoneId.systemDefault(), Locale.getDefault()), color = Modern.dim, fontSize = 11.sp,
                             modifier = Modifier.padding(start = 8.dp))
                        ChatMenu(vm, c, onRename = { renaming = c }, onDelete = { deleting = c })
                    }
                }
            }
        }
        // ask anything: a new chat begins with what you type
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
            IconBtn(Glyph.Plus, "New chat", Modifier.padding(bottom = 4.dp)) { vm.newChat("assistant") }
            OutlinedTextField(text, { text = it }, Modifier.weight(1f), maxLines = 4, colors = fieldColors(), shape = RoundedCornerShape(24.dp),
                              placeholder = { Text("Ask anything", color = Modern.dim) })
            Spacer(Modifier.width(8.dp))
            RoundBtn(Glyph.Send, "Ask", Modern.accent, Modern.panel, Modifier.padding(bottom = 4.dp), enabled = text.isNotBlank()) { vm.ask(text); text = "" }
        }
    }
    deleting?.let { c ->
        AlertDialog(onDismissRequest = { deleting = null }, containerColor = Modern.face, title = { Text("Delete \"${c.title}\"?") },
            confirmButton = { TextButton(onClick = { vm.deleteChat(c); deleting = null }) { Text("Delete", color = Modern.red) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } })
    }
    renaming?.let { c -> RenameDialog(c.title, { vm.renameChat(c, it); renaming = null }) { renaming = null } }
}

private class Tool(val icon: Glyph, val name: String, val about: String, val go: () -> Unit)

@Composable
private fun ToolTile(t: Tool, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Modern.face).border(1.dp, Modern.edge, RoundedCornerShape(16.dp))
        .clickable(onClick = t.go).padding(horizontal = 12.dp, vertical = 12.dp)) {
        Icon(t.icon, tint = Modern.text, size = 22.dp)
        Spacer(Modifier.height(10.dp))
        Text(t.name, color = Modern.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(t.about, color = Modern.dim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** An empty chat: who you're talking to, a few ways to begin, and what the app answers itself. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Starters(who: String, s: UState, onPick: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
        Text("$who. Everything you say here stays on this phone.", color = Modern.dim, fontSize = 13.sp)
        if (s.loaded == null && s.loading == null) Text("No model is loaded: pick one under Models. Sums, dates and timers work without one.",
            color = Modern.amber, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(14.dp))
        Home.STARTERS.chunked(2).forEach { row ->
            Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (title, about, prompt) ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).border(1.dp, Modern.edge, RoundedCornerShape(16.dp)).clickable { onPick(prompt) }.padding(12.dp)) {
                        Text(title, color = Modern.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(about, color = Modern.dim, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
        Text("Worked out by the app itself, at once:", color = Modern.dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Home.INSTANT.forEach { q -> Chip(q, icon = Glyph.Bolt) { onPick(q) } }
        }
    }
}
