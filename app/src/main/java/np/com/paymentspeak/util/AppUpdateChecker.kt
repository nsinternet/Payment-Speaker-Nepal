package np.com.paymentspeak.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class AppUpdateInfo(
    val latestVersion: String,
    val apkDownloadUrl: String,
    val releasePageUrl: String
)

sealed class UpdateCheckOutcome {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckOutcome()
    data class UpToDate(val latestVersion: String) : UpdateCheckOutcome()
    data object RepoOrReleaseNotFound : UpdateCheckOutcome()
    data class Error(val reason: String) : UpdateCheckOutcome()
}

object AppUpdateChecker {

    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/nsinternet/Payment-Speaker-Nepal/releases/latest"
    private const val RELEASES_LIST_API =
        "https://api.github.com/repos/nsinternet/Payment-Speaker-Nepal/releases?per_page=1"
    private const val FALLBACK_RELEASE_URL =
        "https://github.com/nsinternet/Payment-Speaker-Nepal/releases/latest"
    private const val MAX_APK_BYTES = 50L * 1024L * 1024L

    private fun isTrustedGithubUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        return try {
            val parsed = URL(rawUrl)
            if (!parsed.protocol.equals("https", ignoreCase = true)) return false
            val host = parsed.host.lowercase()
            host == "github.com" ||
                host.endsWith(".github.com") ||
                host.endsWith(".githubusercontent.com")
        } catch (_: Exception) {
            false
        }
    }

    private fun fetchGithubJson(apiUrl: String): Pair<Int, String?> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                useCaches = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "PaymentSpeakNepal-Android")
            }
            val code = conn.responseCode
            val body = if (code in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
            code to body
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseReleaseJson(json: JSONObject, currentVersion: String): UpdateCheckOutcome {
        val rawTag = json.optString("tag_name").trim()
        if (rawTag.isBlank() || rawTag.length > 32) {
            return UpdateCheckOutcome.RepoOrReleaseNotFound
        }

        val latestClean = rawTag.removePrefix("v").removePrefix("V")
            .filter { it.isDigit() || it == '.' }
            .trim('.')
        if (latestClean.isBlank()) {
            return UpdateCheckOutcome.RepoOrReleaseNotFound
        }

        val currentClean = currentVersion.removePrefix("v").removePrefix("V")
            .filter { it.isDigit() || it == '.' }
            .trim('.')

        if (compareVersions(latestClean, currentClean) <= 0) {
            return UpdateCheckOutcome.UpToDate("v$latestClean")
        }

        val rawHtmlUrl = json.optString("html_url", FALLBACK_RELEASE_URL)
        val htmlUrl = if (isTrustedGithubUrl(rawHtmlUrl)) rawHtmlUrl else FALLBACK_RELEASE_URL

        var apkUrl = ""
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                val download = asset.optString("browser_download_url")
                if (!isTrustedGithubUrl(download)) continue
                if (name.endsWith("-release.apk", ignoreCase = true)) {
                    apkUrl = download
                    break
                }
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = download
                }
            }
        }

        if (!isTrustedGithubUrl(apkUrl)) {
            return UpdateCheckOutcome.RepoOrReleaseNotFound
        }

        return UpdateCheckOutcome.UpdateAvailable(
            AppUpdateInfo(
                latestVersion = "v$latestClean",
                apkDownloadUrl = apkUrl,
                releasePageUrl = htmlUrl
            )
        )
    }

    suspend fun checkForUpdateOutcome(currentVersion: String): UpdateCheckOutcome =
        withContext(Dispatchers.IO) {
            try {
                val (code, body) = fetchGithubJson(LATEST_RELEASE_API)
                if (code in 200..299 && body != null) {
                    return@withContext parseReleaseJson(JSONObject(body), currentVersion)
                }
                if (code == 404) {
                    val (listCode, listBody) = fetchGithubJson(RELEASES_LIST_API)
                    if (listCode in 200..299 && listBody != null) {
                        val arr = org.json.JSONArray(listBody)
                        if (arr.length() > 0) {
                            return@withContext parseReleaseJson(arr.getJSONObject(0), currentVersion)
                        }
                    }
                    return@withContext UpdateCheckOutcome.RepoOrReleaseNotFound
                }
                if (code == 403 || code == 429) {
                    return@withContext UpdateCheckOutcome.Error("GitHub rate limit reached. Try again in a few minutes.")
                }
                UpdateCheckOutcome.Error("Update server returned HTTP $code.")
            } catch (_: Exception) {
                UpdateCheckOutcome.Error("No internet connection or unable to reach GitHub.")
            }
        }

    suspend fun checkForUpdate(currentVersion: String): AppUpdateInfo? {
        return (checkForUpdateOutcome(currentVersion) as? UpdateCheckOutcome.UpdateAvailable)?.info
    }

    suspend fun fetchUpdatePackage(context: Context, apkUrl: String): File? = withContext(Dispatchers.IO) {
        if (!isTrustedGithubUrl(apkUrl)) return@withContext null

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "payment-speak-update.apk")

        var currentUrl = apkUrl
        var redirects = 0
        var conn: HttpURLConnection? = null
        var readyConnection: HttpURLConnection? = null

        try {
            while (redirects < 5) {
                if (!isTrustedGithubUrl(currentUrl)) return@withContext null
                conn?.disconnect()
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "PaymentSpeakNepal-Android")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location") ?: return@withContext null
                    val resolved = URL(URL(currentUrl), location).toString()
                    if (!isTrustedGithubUrl(resolved)) return@withContext null
                    currentUrl = resolved
                    redirects++
                    continue
                }
                if (code !in 200..299) return@withContext null
                readyConnection = conn
                break
            }

            val activeConn = readyConnection ?: return@withContext null
            var totalBytes = 0L
            activeConn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        totalBytes += read
                        if (totalBytes > MAX_APK_BYTES) {
                            targetFile.delete()
                            return@withContext null
                        }
                        output.write(buffer, 0, read)
                    }
                }
            }

            @Suppress("DEPRECATION")
            val archiveInfo = context.packageManager.getPackageArchiveInfo(targetFile.absolutePath, 0)
            val matchesPackage = archiveInfo?.packageName == context.packageName

            if (targetFile.exists() && targetFile.length() > 100_000L && matchesPackage) {
                targetFile
            } else {
                targetFile.delete()
                null
            }
        } catch (_: Exception) {
            targetFile.delete()
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun canInstallUpdates(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    fun requestInstallPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun hasSignatureConflict(context: Context, apkFile: File): Boolean {
        return try {
            val pm = context.packageManager
            val flags = certLookupFlags()
            @Suppress("DEPRECATION")
            val installedInfo = pm.getPackageInfo(context.packageName, flags)
            @Suppress("DEPRECATION")
            val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)

            val installedHashes = extractCertHashes(installedInfo)
            val archiveHashes = extractCertHashes(archiveInfo)

            installedHashes.isNotEmpty() &&
                archiveHashes.isNotEmpty() &&
                installedHashes.intersect(archiveHashes).isEmpty()
        } catch (_: Exception) {
            false
        }
    }

    fun openReleasePage(context: Context, url: String) {
        val safeUrl = if (isTrustedGithubUrl(url)) url else FALLBACK_RELEASE_URL
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun cleanStaleUpdates(context: Context) {
        try {
            val updatesDir = File(context.cacheDir, "updates")
            if (updatesDir.exists() && updatesDir.isDirectory) {
                updatesDir.listFiles()?.forEach { file ->
                    if (file.isFile && file.name.endsWith(".apk")) {
                        file.delete()
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    fun uninstallCurrentApp(context: Context) {
        val intent = Intent(
            Intent.ACTION_DELETE,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun installApk(context: Context, apkFile: File) {
        @Suppress("DEPRECATION")
        val archiveInfo = context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
        if (archiveInfo?.packageName != context.packageName) return

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    @Suppress("DEPRECATION")
    private fun certLookupFlags(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        } else {
            PackageManager.GET_SIGNATURES
        }
    }

    @Suppress("DEPRECATION")
    private fun extractCertHashes(info: PackageInfo?): Set<String> {
        if (info == null) return emptySet()
        val sigs: Array<Signature>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            val modern = signingInfo?.apkContentsSigners
                ?.takeIf { it.isNotEmpty() }
                ?: signingInfo?.signingCertificateHistory
            if (modern != null && modern.isNotEmpty()) modern else info.signatures
        } else {
            info.signatures
        }
        if (sigs.isNullOrEmpty()) return emptySet()
        return sigs.mapNotNull { sha256Hex(it.toByteArray()) }.toSet()
    }

    private fun sha256Hex(bytes: ByteArray): String? {
        return try {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            digest.joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    private fun compareVersions(a: String, b: String): Int {
        val partsA = a.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val partsB = b.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
