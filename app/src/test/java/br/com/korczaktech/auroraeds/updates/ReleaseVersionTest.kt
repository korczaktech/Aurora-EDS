package br.com.korczaktech.auroraeds.updates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseVersionTest {
    @Test
    fun newerPatchIsRecognized() {
        assertTrue(ReleaseVersion.compare("0.2.1", "0.2.0") > 0)
    }

    @Test
    fun olderAndEqualVersionsAreNotUpgrades() {
        assertEquals(0, ReleaseVersion.compare("v1.4.0", "1.4.0"))
        assertTrue(ReleaseVersion.compare("1.3.9", "1.4.0") < 0)
    }

    @Test
    fun comparesNumericMajorMinorAndPatchParts() {
        assertTrue(ReleaseVersion.compare("2.0.0", "1.99.99") > 0)
        assertTrue(ReleaseVersion.compare("1.10.0", "1.9.9") > 0)
    }
}
