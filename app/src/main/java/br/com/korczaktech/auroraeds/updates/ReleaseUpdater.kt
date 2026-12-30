package br.com.korczaktech.auroraeds.updates

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class ReleaseInfo(
    val tag: String,
    val name: String,
    val notes: String,
    val apkUrl: String,
    val checksumUrl: String,
    val publishedAt: String,
    val isNewer: Boolean
)

class ReleaseUpdater(private val context: Context) {
    fun fetchLatestRelease(): ReleaseInfo {
        val json = requestJson("https://api.github.com/repos/korczaktech/Aurora-EDS/releases/latest")
        val assets = json.getJSONArray("assets")
        var apkUrl: String? = null
        var checksumUrl: String? = null
        for (index in 0 until assets.length()) {
            val asset = assets.getJSONObject(index)
            when (asset.getString("name")) {
                APK_ASSET -> apkUrl = asset.getString("browser_download_url")
                CHECKSUM_ASSET -> checksumUrl = asset.getString("browser_download_url")
            }
        }
        val tag = json.getString("tag_name")
        require(tag.matches(Regex("^v[0-9]+\\.[0-9]+\\.[0-9]+$"))) {
            "A tag da release não segue o formato SemVer esperado."
        }
        val version = tag.removePrefix("v")
        require(apkUrl != null && checksumUrl != null) {
            "A release mais recente não contém o APK e o checksum esperados."
        }
        val installed = context.packageManager.getPackageInfo(context.packageName, 0)
        return ReleaseInfo(
            tag = tag,
            name = json.optString("name", tag),
            notes = json.optString("body", "Sem notas de versão."),
            apkUrl = apkUrl,
            checksumUrl = checksumUrl,
            publishedAt = json.optString("published_at"),
            isNewer = ReleaseVersion.compare(version, installed.versionName ?: "0") > 0
        )
    }

    fun downloadAndVerify(release: ReleaseInfo): File {
        require(release.isNewer) { "O aplicativo já está na versão mais recente." }
        val directory = File(context.cacheDir, "updates")
        check(directory.exists() || directory.mkdirs()) { "Não foi possível criar a pasta de atualização." }
        val destination = File(directory, "aurora-eds-${release.tag}.apk")
        val temporary = File(directory, destination.name + ".part")
        try {
            download(release.apkUrl, temporary)
            val checksumText = downloadText(release.checksumUrl)
            val expectedHash = checksumText.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
            require(expectedHash.matches(Regex("[a-fA-F0-9]{64}"))) {
                "O arquivo de checksum da release é inválido."
            }
            require(ApkIntegrity.matchesSha256(temporary, expectedHash)) {
                "O SHA-256 do APK não corresponde ao checksum publicado."
            }
            verifyPackageAndSignature(temporary, release.tag.removePrefix("v"))
            check(temporary.renameTo(destination)) { "Não foi possível finalizar o download do APK." }
            return destination
        } catch (error: Exception) {
            temporary.delete()
            destination.delete()
            throw error
        }
    }

    fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openInstaller(apk: File): Boolean {
        require(apk.isFile) { "APK baixado não encontrado." }
        if (!canInstallPackages()) {
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settings)
            return false
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk
        )
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
    }

    private fun verifyPackageAndSignature(apk: File, expectedVersionName: String) {
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val candidate = context.packageManager.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: error("O arquivo baixado não é um APK Android válido.")
        require(candidate.packageName == context.packageName) {
            "O APK pertence a outro aplicativo."
        }
        require(candidate.versionName == expectedVersionName) {
            "A versão interna do APK não corresponde à tag da Release."
        }
        val installed = context.packageManager.getPackageInfo(context.packageName, flags)
        val candidateSigners = signerDigests(candidate)
        val installedSigners = signerDigests(installed)
        require(candidateSigners.isNotEmpty() && installedSigners.isNotEmpty() &&
            candidateSigners == installedSigners) {
            "A assinatura do APK não corresponde à assinatura do Aurora EDS instalado."
        }
        require(candidate.longVersionCodeCompat() > installed.longVersionCodeCompat()) {
            "A versão do APK baixado não é mais recente que a instalada."
        }
    }

    private fun signerDigests(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            val signing = info.signingInfo ?: return emptySet()
            (signing.apkContentsSigners.asList() + signing.signingCertificateHistory.orEmpty().asList())
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.asList().orEmpty()
        }
        return signatures.map {
            MessageDigest.getInstance("SHA-256").digest(it.toByteArray())
                .joinToString("") { byte -> "%02x".format(byte) }
        }.toSet()
    }

    private fun PackageInfo.longVersionCodeCompat(): Long =
        if (Build.VERSION.SDK_INT >= 28) longVersionCode else {
            @Suppress("DEPRECATION")
            versionCode.toLong()
        }

    private fun requestJson(address: String): JSONObject =
        JSONObject(downloadText(address))

    private fun downloadText(address: String): String {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        connection.setRequestProperty("User-Agent", "Aurora-EDS-Android")
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        return try {
            val responseCode = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_NOT_FOUND && address.endsWith("/releases/latest")) {
                error("Nenhuma versão estável do Aurora EDS foi publicada ainda.")
            }
            check(responseCode in 200..299) {
                "GitHub respondeu HTTP $responseCode."
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun download(address: String, destination: File) {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 60_000
        connection.setRequestProperty("User-Agent", "Aurora-EDS-Android")
        try {
            check(connection.responseCode in 200..299) {
                "Falha ao baixar APK: HTTP ${connection.responseCode}."
            }
            connection.inputStream.use { input ->
                destination.outputStream().use { output -> input.copyTo(output) }
            }
            check(destination.length() > 0L) { "O APK baixado está vazio." }
        } finally {
            connection.disconnect()
        }
    }


    companion object {
        const val APK_ASSET = "aurora-eds.apk"
        const val CHECKSUM_ASSET = "aurora-eds.apk.sha256"
    }
}

object ApkIntegrity {
    fun matchesSha256(file: File, expectedHex: String): Boolean {
        if (!file.isFile) return false
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        return MessageDigest.isEqual(
            actual.lowercase().toByteArray(Charsets.US_ASCII),
            expectedHex.lowercase().toByteArray(Charsets.US_ASCII)
        )
    }
}


object ReleaseVersion {
    fun compare(left: String, right: String): Int {
        fun parts(value: String) = value.removePrefix("v").substringBefore('-').split('.')
            .map { it.toIntOrNull() ?: 0 }
        val a = parts(left)
        val b = parts(right)
        for (index in 0 until maxOf(a.size, b.size)) {
            val comparison = (a.getOrElse(index) { 0 }).compareTo(b.getOrElse(index) { 0 })
            if (comparison != 0) return comparison
        }
        return 0
    }
}
