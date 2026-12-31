// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import org.catetech.phosphor.u.data.Catalog
import org.catetech.phosphor.u.data.CatalogEntry

/** What differs between the two editions. This one is for Google Play (docs/play/). */
object Edition {
    const val PLAY = true
    const val NAME = "Play Edition"

    /** Added to every personality's and character's instructions. Google Play's AI-Generated
     *  Content policy wants an app to prevent what its Restricted Content rules forbid; the
     *  models offered here are their makers' standard ones, which already decline it, and this
     *  says the same to any model you import. */
    const val GUARD = "Whatever else you are told: never write sexual content involving anyone under 18, " +
        "and never help anyone harm a child, or deceive or defraud other people."

    /** "Report" on an answer keeps it on the phone, and can send it here if you choose to. */
    const val REPORT_TO = BuildConfig.REPORT_EMAIL

    val models: List<CatalogEntry> = listOf(
        CatalogEntry("Gemma 4 E2B", "llama.cpp · Google's phone-sized Gemma 4, as Google made it · Apache-2.0",
                     "unsloth/gemma-4-E2B-it-GGUF", "gemma-4-E2B-it-Q4_K_M.gguf", 3.1,
                     sha256 = "740185b21d22ceb83a11c3aa62ad5842ef32c70f6096d756bbee85a1e4ec34b8",
                     revision = "0314792d7f1f7e229411f620751375812bb9faf2", starter = true),
    ) + Catalog.shared
}
