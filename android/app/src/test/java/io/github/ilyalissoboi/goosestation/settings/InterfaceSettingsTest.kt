// SPDX-FileCopyrightText: 2026 GooseStation contributors
// SPDX-License-Identifier: GPL-3.0

package io.github.ilyalissoboi.goosestation.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InterfaceSettingsTest {
    // Desktop's key, so a data folder shared with desktop keeps one choice.
    @Test
    fun theUpdateKeyIsDesktops() {
        assertEquals(
            "AutoUpdater" to "CheckAtStartup",
            InterfaceSettings.CHECK_UPDATES_AT_START.let {
                it.section to
                    it.key
            },
        )
        assertEquals(true, InterfaceSettings.CHECK_UPDATES_AT_START.default)
    }

    @Test
    fun thePageHasTheUpdateSetting() {
        assertTrue(InterfaceSettings.CHECK_UPDATES_AT_START in InterfaceSettings.all)
    }

    // There's one channel, Preview, and the app checks its build's own: desktop's UpdateTag, which a folder shared with
    // an older desktop build may still hold as `latest`, isn't read.
    @Test
    fun theChannelIsntASetting() {
        assertFalse(InterfaceSettings.all.any { it.section == "AutoUpdater" && it.key == "UpdateTag" })
    }
}
