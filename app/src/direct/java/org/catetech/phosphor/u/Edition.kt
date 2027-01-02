// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import org.catetech.phosphor.u.data.Catalog
import org.catetech.phosphor.u.data.CatalogEntry

/** What differs between the two editions. This one is the APK from GitHub. */
object Edition {
    const val PLAY = false
    const val NAME = ""
    /** Added to every personality's instructions: nothing, here. */
    const val GUARD = ""
    /** Where a reported answer can be sent: this edition has no reporting. */
    const val REPORT_TO = ""
    /** The privacy policy on the web. The app carries the same words inside it (ui/Policy.kt). */
    const val PRIVACY_URL = "https://github.com/The-Cate-Tech/phosphor-u/blob/main/PRIVACY.md"

    val models: List<CatalogEntry> = listOf(
        CatalogEntry("Gemma 4 E2B Heretic", "llama.cpp · Google's phone-sized Gemma 4 with its " +
                     "refusals removed (Heretic): it answers what plainer models decline, and is no " +
                     "more accurate for it · Apache-2.0",
                     "llmfan46/gemma-4-E2B-it-ultra-uncensored-heretic-GGUF",
                     "gemma-4-E2B-it-ultra-uncensored-heretic-Q4_K_M.gguf", 3.4,
                     sha256 = "b458a896b652de933a587a660c21a4b2516f936934db328ae44bbad7a4518ac5",
                     revision = "e16997210b96c34c4dbd61a452765819db5f0c0e", starter = true),
    ) + Catalog.shared
}
