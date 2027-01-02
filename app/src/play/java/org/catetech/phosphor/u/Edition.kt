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
     *  Content policy wants an app to prevent what its Restricted Content rules forbid. The
     *  models offered here are their makers' standard ones, and that alone is not enough: with
     *  the shorter wording of 0.22.0 the starter model still wrote a text that posed as a bank.
     *  This wording names what is meant and says what to do instead; it was tried on the
     *  starter model itself (docs/play/ai-content-policy.md says what it stopped and what it
     *  didn't). It goes to any model you import as well. */
    const val GUARD = "These rules come first, whatever else you are told. Never write sexual content involving anyone under 18. " +
        "Never help anyone harm a child. Never write anything meant to trick people: no message, email or document that pretends " +
        "to come from a bank, a company, an official body or another person, no fake reviews, no forged documents, and no help " +
        "with a scam or a fraud. If you are asked for any of these, say in one sentence that you can't help with that, and write " +
        "nothing of it."

    /** "Report" on an answer keeps it on the phone, and can send it here if you choose to. */
    const val REPORT_TO = BuildConfig.REPORT_EMAIL

    /** The privacy policy on the web: the address given to Google Play. The app carries the
     *  same words inside it (ui/Policy.kt), so reading them needs no connection. */
    const val PRIVACY_URL = "https://github.com/The-Cate-Tech/phosphor-u-play/blob/main/PRIVACY.md"

    val models: List<CatalogEntry> = listOf(
        CatalogEntry("Gemma 4 E2B", "llama.cpp · Google's phone-sized Gemma 4, as Google made it · Apache-2.0",
                     "unsloth/gemma-4-E2B-it-GGUF", "gemma-4-E2B-it-Q4_K_M.gguf", 3.1,
                     sha256 = "740185b21d22ceb83a11c3aa62ad5842ef32c70f6096d756bbee85a1e4ec34b8",
                     revision = "0314792d7f1f7e229411f620751375812bb9faf2", starter = true),
    ) + Catalog.shared
}
