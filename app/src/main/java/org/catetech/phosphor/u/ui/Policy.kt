// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2027 Dennis Godowsky
package org.catetech.phosphor.u.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.catetech.phosphor.u.Edition

/** The privacy policy inside the app. Its words are PRIVACY.md at the top of the repository:
 *  the build copies that file in (app/build.gradle.kts), so the app and the web page can't
 *  say different things, and reading it here needs no connection. Google Play asks for the
 *  policy in the app as well as on the listing. */
const val POLICY_ASSET = "PRIVACY.md"

private val STARTS_A_LINE = Regex("""^\s*(#{1,6}\s|[-*•+]\s|\d{1,3}[.)]\s).*""")

/** A Markdown file wrapped at an editor's margin, as one line to a paragraph. The app's
 *  Markdown keeps line breaks, which is right for a model's answer and wrong for a document
 *  that was wrapped to be read in a text editor. Headings, list items and code stay apart. */
internal fun unwrapped(md: String): String {
    val out = ArrayList<String>()
    var code = false
    var open = false   // the last line written is a paragraph or a list item that can go on
    for (line in md.replace("\r\n", "\n").split("\n")) {
        val fence = line.trimStart().startsWith("```")
        if (fence || code) { if (fence) code = !code; out += line; open = false; continue }
        if (open && line.isNotBlank() && !STARTS_A_LINE.matches(line)) { out[out.lastIndex] = out.last().trimEnd() + " " + line.trim(); continue }
        out += line
        open = line.isNotBlank() && !line.trimStart().startsWith("#")
    }
    return out.joinToString("\n")
}

@Composable
fun PolicyScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val text by produceState<String?>(null) {
        value = withContext(Dispatchers.IO) { runCatching { ctx.assets.open(POLICY_ASSET).bufferedReader().use { it.readText() } }.getOrDefault("") }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Modern.bg).statusBarsPadding().navigationBarsPadding()) {
            TopBar("Privacy policy", back = onClose)
            text?.let { words -> PolicyText(words) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Edition.PRIVACY_URL))) } } }
        }
    }
}

/** The policy's words, and the way to the same page on the web. */
@Composable
internal fun PolicyText(text: String, onWeb: () -> Unit) {
    val parts = remember(text) { blocks(unwrapped(text)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        SelectionContainer { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { parts.forEach { Part(it) } } }
        Text((if (text.isBlank()) "The policy is on the web: " else "The same policy is on the web: ") + Edition.PRIVACY_URL +
             "\nOpening it there is done by your browser, not by Phosphor U.", color = Modern.dim, fontSize = 12.sp,
             modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        Chip("Open it in your browser", icon = Glyph.Globe, onClick = onWeb)
    }
}
