package br.com.korczaktech.auroraeds

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.korczaktech.auroraeds.compiler.NativeNebula
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NebulaNativeIntegrationTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun bundledCompilerStartsAndReportsVersion() {
        val result = NativeNebula.execute(context, listOf("--version"))
        assertEquals(result.output, 0, result.exitCode)
        assertTrue(result.output, result.output.contains("Nebula Compiler"))
    }

    @Test
    fun interpreterExecutesAnNbxFile() {
        val source = File(context.cacheDir, "aurora-integration.nbx")
        source.writeText(
            "funcao principal(): {\n" +
                "    exibir(\"AURORA_NEBULA_RUNTIME_OK\");\n" +
                "};\n"
        )
        try {
            val result = NativeNebula.execute(context, listOf("run", source.absolutePath))
            assertEquals(result.output, 0, result.exitCode)
            assertTrue(result.output, result.output.contains("AURORA_NEBULA_RUNTIME_OK"))
        } finally {
            source.delete()
        }
    }

    @Test
    fun semanticCheckAcceptsAValidNbxFile() {
        val source = File(context.cacheDir, "aurora-check.nbx")
        source.writeText(
            "funcao principal(): {\n" +
                "    exibir(\"AURORA_CHECK_OK\");\n" +
                "};\n"
        )
        try {
            val result = NativeNebula.execute(context, listOf("check", source.absolutePath))
            assertEquals(result.output, 0, result.exitCode)
            assertTrue(result.output, result.output.contains("Analise semantica concluida"))
        } finally {
            source.delete()
        }
    }
}
