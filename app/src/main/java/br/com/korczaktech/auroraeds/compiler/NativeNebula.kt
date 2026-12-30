package br.com.korczaktech.auroraeds.compiler

import android.content.Context
import java.io.File

data class NebulaExecutionResult(val exitCode: Int, val output: String) {
    val succeeded: Boolean get() = exitCode == 0
}

object NativeNebula {
    @Volatile private var loaded = false
    @Volatile private var loadError: String? = null
    private external fun invokeNative(args: Array<String>, outputPath: String): Int

    @Synchronized private fun ensureLoaded() {
        if (loaded) return
        loadError?.let { error(it) }
        try {
            System.loadLibrary("nebula")
            loaded = true
        } catch (error: UnsatisfiedLinkError) {
            val message = "Biblioteca nativa Nebula indisponível: " + error.message
            loadError = message
            throw IllegalStateException(message, error)
        }
    }

    fun execute(context: Context, args: List<String>): NebulaExecutionResult {
        require(args.isNotEmpty()) { "Informe um comando do compilador." }
        val output = File.createTempFile("nebula-", ".log", context.cacheDir)
        return try {
            ensureLoaded()
            val exitCode = invokeNative(args.toTypedArray(), output.absolutePath)
            NebulaExecutionResult(exitCode, output.readText(Charsets.UTF_8))
        } catch (error: LinkageError) {
            NebulaExecutionResult(-1, "Falha ao vincular o compilador nativo: " + (error.message ?: "erro JNI desconhecido."))
        } catch (error: Exception) {
            NebulaExecutionResult(-1, error.message ?: "Falha ao executar o compilador.")
        } finally {
            output.delete()
        }
    }
}
