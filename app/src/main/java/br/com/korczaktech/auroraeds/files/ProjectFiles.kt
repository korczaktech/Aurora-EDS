package br.com.korczaktech.auroraeds.files

import android.content.Context
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ProjectFiles(context: Context) {
    private val root = File(context.filesDir, "projects").apply { mkdirs() }

    fun list(): List<File> = root.walkTopDown().filter { it.isFile && it.extension == "nbx" }.toList()
    fun read(file: File): String = file.readText()

    fun save(name: String, content: String): File {
        val safeName = name.substringAfterLast('/').substringAfterLast('\\')
            .let { if (it.endsWith(".nbx")) it else "$it.nbx" }
        require(safeName.matches(Regex("[\\p{L}\\p{N}_ .-]+\\.nbx")))
        return save(File(root, safeName), content)
    }

    fun save(file: File, content: String): File {
        val base = root.canonicalFile.toPath()
        val destination = file.canonicalFile
        require(destination.toPath().startsWith(base)) { "O arquivo está fora da pasta do projeto." }
        require(destination.extension == "nbx" &&
            destination.name.matches(Regex("[\\p{L}\\p{N}_ .-]+\\.nbx"))) {
            "Nome de arquivo Nebula inválido."
        }
        destination.parentFile?.mkdirs()
        return destination.apply { writeText(content) }
    }

    fun create(name: String): File = save(name, "")
    fun rootDirectory(): File = root

    fun importProject(input: InputStream) {
        val base = root.canonicalFile
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val target = File(base, entry.name).canonicalFile
                require(target.toPath().startsWith(base.toPath())) { "Arquivo ZIP contém caminho inválido." }
                if (entry.isDirectory) target.mkdirs() else {
                    target.parentFile?.mkdirs()
                    target.outputStream().use { zip.copyTo(it) }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    }

    fun exportProject(output: OutputStream) {
        ZipOutputStream(output).use { zip ->
            list().forEach { file ->
                zip.putNextEntry(ZipEntry(file.relativeTo(root).invariantSeparatorsPath))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }
}
