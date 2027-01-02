// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u

import org.catetech.phosphor.u.data.Catalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The edition from GitHub is the app as it always was: nothing added to your prompts. */
class DirectEditionTest {
    @Test fun nothingIsAddedToWhatYouAsk() {
        assertFalse(Edition.PLAY); assertEquals("", Edition.NAME); assertEquals("", Edition.GUARD)
        assertEquals("org.catetech.phosphor.u", BuildConfig.APPLICATION_ID)
        assertTrue(Catalog.starter.file.contains("heretic", ignoreCase = true))
        assertEquals("https://github.com/The-Cate-Tech/phosphor-u/blob/main/PRIVACY.md", Edition.PRIVACY_URL)
    }
}
