package br.com.korczaktech.auroraeds.updates

import android.content.pm.PackageManager
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReleaseInstallationTest {
    @Test
    fun installedAuroraPackageExposesItsSigningCertificate() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val info = context.packageManager.getPackageInfo(context.packageName, flags)
        assertEquals("br.com.korczaktech.auroraeds", info.packageName)
        if (Build.VERSION.SDK_INT >= 28) {
            assertNotNull(info.signingInfo)
            assertTrue(info.signingInfo!!.apkContentsSigners.isNotEmpty())
        } else {
            @Suppress("DEPRECATION")
            assertTrue(info.signatures?.isNotEmpty() == true)
        }
    }
}
