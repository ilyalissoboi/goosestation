// SPDX-FileCopyrightText: 2026 GooseStation contributors
// SPDX-License-Identifier: GPL-3.0

package io.github.ilyalissoboi.goosestation.update

import io.github.ilyalissoboi.goosestation.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class AppVersionTest {
    @Test
    fun parsesADescribedCommit() {
        assertEquals(AppVersion.Parsed(0, 1, 0, 574, "ec4c2bf2e", false), AppVersion.parse("0.1-574-gec4c2bf2e"))
    }

    @Test
    fun parsesATagAlone() {
        assertEquals(AppVersion.Parsed(0, 1, 0, 0, null, false), AppVersion.parse("0.1"))
    }

    @Test
    fun parsesDirty() {
        assertEquals(AppVersion.Parsed(0, 1, 0, 3, "abc1234", true), AppVersion.parse("0.1-3-gabc1234-dirty"))
        assertEquals(100003, AppVersion.code("0.1-3-gabc1234-dirty"))
    }

    @Test
    fun codeFollowsTheFormula() {
        assertEquals(100574, AppVersion.code("0.1-574-gec4c2bf2e"))
        assertEquals(100200007, AppVersion.code("1.2-7-gaaaaaaa"))
        assertEquals(100209999, AppVersion.code("1.2-9999-gaaaaaaa"))
        assertEquals(2099999999, AppVersion.code("20.999.9-9999-gaaaaaaa"))
    }

    @Test
    fun codeRefusesOutOfRange() {
        assertNull(AppVersion.code("21.0"))
        assertNull(AppVersion.code("0.1000"))
        assertNull(AppVersion.code("0.1-10000-gaaaaaaa"))
        assertNull(AppVersion.code("0.1.10"))
        assertNull(AppVersion.code("0.1.1-10000-gaaaaaaa"))
    }

    @Test
    fun parsesAPatchVersion() {
        assertEquals(AppVersion.Parsed(0, 3, 1, 0, null, false), AppVersion.parse("0.3.1"))
        assertEquals(AppVersion.Parsed(0, 3, 1, 12, "abc1234", true), AppVersion.parse("0.3.1-12-gabc1234-dirty"))
    }

    // A patch version comes after every commit of its MAJOR.MINOR and before the next MINOR.
    @Test
    fun patchCodesSitBetweenMinors() {
        assertEquals(310000, AppVersion.code("0.3.1"))
        assertEquals(310012, AppVersion.code("0.3.1-12-gabc1234"))
        assertEquals(320000, AppVersion.code("0.3.2"))
        assertTrue(AppVersion.code("0.3-9999-gaaaaaaa")!! < AppVersion.code("0.3.1")!!)
        assertTrue(AppVersion.code("0.3.9-9999-gaaaaaaa")!! < AppVersion.code("0.4")!!)
    }

    @Test
    fun unparseableIsNull() {
        for (name in listOf("0.0-unknown", "", "v0.1", "0.1-5", "0.1-5-gXYZ", "0.1.", "0.1.2.3", "0.1.x-5-gabc1234")) {
            assertNull(name, AppVersion.parse(name))
            assertNull(name, AppVersion.code(name))
        }
    }

    @Test
    fun shortDropsTheHash() {
        assertEquals("0.1-512", AppVersion.short("0.1-512-g1a2b3c4"))
        assertEquals("0.1-512", AppVersion.short("0.1-512-g1a2b3c4-dirty"))
        assertEquals("0.1", AppVersion.short("0.1"))
        assertEquals("0.0-unknown", AppVersion.short("0.0-unknown"))
        assertEquals("0.3.1", AppVersion.short("0.3.1"))
        assertEquals("0.3.1-4", AppVersion.short("0.3.1-4-g1a2b3c4-dirty"))
    }

    // The unit tests run on the debug variant: its ID, its fixed code, no channel, and Gradle's code for its version.
    @Test
    fun buildConfigAgreesWithTheFormula() {
        assumeTrue(AppVersion.parse(BuildConfig.VERSION_NAME) != null)
        assertEquals(AppVersion.code(BuildConfig.VERSION_NAME), BuildConfig.GIT_VERSION_CODE)
        assertEquals(1, BuildConfig.VERSION_CODE)
        assertEquals("io.github.ilyalissoboi.goosestation.debug", BuildConfig.APPLICATION_ID)
        assertEquals("", BuildConfig.UPDATE_CHANNEL)
    }
}
