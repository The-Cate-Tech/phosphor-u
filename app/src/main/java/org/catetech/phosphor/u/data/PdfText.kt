// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.data

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.IOException

/** A PDF's text, a page at a time (PdfBox-Android, Apache-2.0). It's Java, so a PDF made to
 *  break its reader can't write over the app's memory; and only the text is taken: links,
 *  scripts and attachments in it are never touched. */
object PdfText {
    fun pages(ctx: Context, bytes: ByteArray): List<String> {
        PDFBoxResourceLoader.init(ctx.applicationContext)
        try {
            PDDocument.load(bytes, "", null, null, MemoryUsageSetting.setupMixed(64L shl 20).setTempDir(ctx.cacheDir)).use { d ->
                if (d.numberOfPages > 3000) throw IOException("it has more pages than Phosphor U can read (3,000)")
                val s = PDFTextStripper().apply { sortByPosition = true }
                return (1..d.numberOfPages).map { s.startPage = it; s.endPage = it; s.getText(d) }
            }
        } catch (e: InvalidPasswordException) { throw IOException("it's locked with a password") }
        catch (e: StackOverflowError) { throw IOException("it's damaged") }
        catch (e: OutOfMemoryError) { throw IOException("it's too big for this phone's memory") }
        catch (e: RuntimeException) { throw IOException("it's damaged (${e.javaClass.simpleName})") }
    }
}
