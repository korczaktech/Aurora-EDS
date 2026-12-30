package br.com.korczaktech.auroraeds.updates

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkIntegrityTest {
    @Test
    fun acceptsMatchingSha256AndRejectsDifferentHash() {
        val file = File.createTempFile("aurora-integrity", ".apk")
        try {
            file.writeText("APK test payload")
            val expected = MessageDigest.getInstance("SHA-256")
                .digest(file.readBytes())
                .joinToString("") { "%02x".format(it) }

            assertTrue(ApkIntegrity.matchesSha256(file, expected))
            assertFalse(ApkIntegrity.matchesSha256(file, "0".repeat(64)))
            assertFalse(ApkIntegrity.matchesSha256(File(file.parentFile, "missing.apk"), expected))
        } finally {
            file.delete()
        }
    }
}
