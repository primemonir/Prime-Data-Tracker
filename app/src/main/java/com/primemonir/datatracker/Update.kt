package com.primemonir.datatracker

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import org.json.JSONObject

/**
 * V4 auto-update (V4-UPDATE.md): GitHub latest release, দিনে ১বার
 * fail-silent check, metadata versionCode-ই authoritative, download-এর
 * পর size+SHA-256+package/version/signer যাচাই ছাড়া installer নয়।
 * App-এ কোনো token নেই — public repo, unauthenticated read।
 */
object Update {
    const val REPO = "primemonir/Prime-Data-Tracker"
    const val PACKAGE = "com.primemonir.datatracker"
    /** Master cert SHA-256 (apksigner/keytool দিয়ে যাচাই করে pin, 2026-12-28) */
    const val PINNED_SIGNER_SHA256 =
        "706cfbd653324b7795980b1c387627d5b14c467e20f68b8270292806c4a4046b"
    private val META_RE = Regex(
        """<!--\s*prime-update\s+versionCode=(\d+)\s+versionName=([\d.]+)\s+sha256=([0-9a-f]{64})\s*-->"""
    )

    data class ReleaseInfo(
        val versionCode: Int,
        val versionName: String,
        val sha256: String,
        val notes: String,
        val assetName: String,
        val assetSize: Long,
        val downloadUrl: String,
        val tag: String
    )

    sealed class CheckResult {
        data class Available(val info: ReleaseInfo) : CheckResult()
        object UpToDate : CheckResult()
        data class Failed(val message: String) : CheckResult()
    }

    fun installedVersionCode(ctx: Context): Long = try {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
    } catch (_: Exception) { 0L }

    fun installedVersionName(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.0.0"
    } catch (_: Exception) { "1.0.0" }

    private fun prefs(ctx: Context) = Store.prefs(ctx)

    /** Auto check দিনে ১বার; snooze থাকলে ওই version-এ চুপ */
    fun shouldAutoCheck(ctx: Context, nowMs: Long): Boolean {
        val last = prefs(ctx).getLong("update_last_attempt", 0L)
        return nowMs - last >= 24L * 3600_000L
    }

    fun isSnoozed(ctx: Context, versionCode: Int, nowMs: Long): Boolean {
        val v = prefs(ctx).getInt("update_snoozed_version", -1)
        val until = prefs(ctx).getLong("update_snooze_until", 0L)
        return v >= versionCode && nowMs < until
    }

    fun snooze(ctx: Context, versionCode: Int, nowMs: Long) {
        prefs(ctx).edit()
            .putInt("update_snoozed_version", versionCode)
            .putLong("update_snooze_until", nowMs + 24L * 3600_000L)
            .apply()
    }

    fun lastCheckMs(ctx: Context): Long = prefs(ctx).getLong("update_last_attempt", 0L)

    /** Pure parse — JVM test-এ চলে। Metadata না মিললে null (অনুমান নয়)। */
    fun parseRelease(json: String, installedCode: Long): ReleaseInfo? {
        val root = try { JSONObject(json) } catch (_: Exception) { return null }
        if (root.optBoolean("draft") || root.optBoolean("prerelease")) return null
        val body = root.optString("body", "")
        val m = META_RE.find(body) ?: return null
        val code = m.groupValues[1].toIntOrNull() ?: return null
        val name = m.groupValues[2]
        val sha = m.groupValues[3]
        val tag = root.optString("tag_name", "")
        if (tag.removePrefix("v") != name) return null
        if (code <= installedCode) return null
        val assets = root.optJSONArray("assets") ?: return null
        var found: ReleaseInfo? = null
        var apkCount = 0
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            val assetName = a.optString("name", "")
            if (!assetName.endsWith(".apk")) continue
            apkCount++
            if (!assetName.startsWith("Prime-Data-Tracker-v")) continue
            if (a.optString("state") != "uploaded") continue
            val size = a.optLong("size", 0L)
            if (size <= 0 || size > 100_000_000L) continue
            val url = a.optString("browser_download_url", "")
            val uri = try { Uri.parse(url) } catch (_: Exception) { null }
            if (uri?.scheme != "https" || uri.host != "github.com") continue
            found = ReleaseInfo(
                code, name, sha,
                notes = body.replace(META_RE, "").trim(),
                assetName = assetName, assetSize = size,
                downloadUrl = url, tag = tag
            )
        }
        return if (apkCount == 1) found else null
    }

    /** Background thread থেকে ডাকো। Auto-তে caller fail-silent রাখবে। */
    fun check(ctx: Context, manual: Boolean): CheckResult {
        val now = System.currentTimeMillis()
        if (!manual && !shouldAutoCheck(ctx, now)) return CheckResult.UpToDate
        prefs(ctx).edit().putLong("update_last_attempt", now).apply()
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("https://api.github.com/repos/$REPO/releases/latest")
                .openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty(
                    "User-Agent",
                    "PrimeDataTracker/${installedVersionName(ctx)} (Android)"
                )
                val etag = prefs(ctx).getString("update_etag", null)
                if (!etag.isNullOrEmpty()) setRequestProperty("If-None-Match", etag)
            }
            when (val code = conn.responseCode) {
                304 -> CheckResult.UpToDate
                404 -> CheckResult.Failed("এখনো কোনো release প্রকাশ হয়নি")
                403, 429 -> CheckResult.Failed("GitHub-এর সীমা শেষ, কিছুক্ষণ পর চেষ্টা করুন")
                200 -> {
                    conn.getHeaderField("ETag")?.let {
                        prefs(ctx).edit().putString("update_etag", it).apply()
                    }
                    val bytes = conn.inputStream.use { it.readBytes() }
                    if (bytes.size > 256 * 1024)
                        return CheckResult.Failed("Release তথ্য যাচাই করা যায়নি")
                    val info = parseRelease(
                        String(bytes, Charsets.UTF_8), installedVersionCode(ctx)
                    )
                    when {
                        info == null -> CheckResult.UpToDate
                        !manual && isSnoozed(ctx, info.versionCode, now) ->
                            CheckResult.UpToDate
                        else -> CheckResult.Available(info)
                    }
                }
                else -> CheckResult.Failed("সার্ভারে পৌঁছানো যায়নি (HTTP $code)")
            }
        } catch (e: Exception) {
            CheckResult.Failed("ইন্টারনেট সংযোগ নেই / সার্ভারে পৌঁছানো যায়নি")
        } finally {
            conn?.disconnect()
        }
    }

    @Volatile var downloadCancelled = false

    /**
     * Download + যাচাই। Progress callback (downloaded,total)।
     * সফল হলে যাচাই-করা APK file, নইলে error message সহ Result.failure।
     */
    fun downloadAndVerify(
        ctx: Context, info: ReleaseInfo,
        onProgress: (Long, Long) -> Unit
    ): Result<File> {
        downloadCancelled = false
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val part = File(dir, info.assetName + ".part")
        val dest = File(dir, info.assetName)
        var url = info.downloadUrl
        var hops = 0
        try {
            while (true) {
                if (downloadCancelled) { part.delete(); return Result.failure(Exception("বাতিল করা হয়েছে")) }
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "PrimeDataTracker/${installedVersionName(ctx)} (Android)")
                }
                val code = conn.responseCode
                if (code in 301..308) {
                    val loc = conn.getHeaderField("Location")
                        ?: return fail(part, "Download redirect অবৈধ")
                    conn.disconnect()
                    if (++hops > 5) return fail(part, "Download redirect অনেক বেশি")
                    val uri = Uri.parse(loc)
                    val host = uri.host ?: ""
                    if (uri.scheme != "https" ||
                        !(host == "github.com" || host.endsWith(".githubusercontent.com"))
                    ) return fail(part, "Download-এর ঠিকানা যাচাই হয়নি")
                    url = loc
                    continue
                }
                if (code != 200) { conn.disconnect(); return fail(part, "Download ব্যর্থ (HTTP $code)") }
                val total = if (conn.contentLengthLong > 0) conn.contentLengthLong else info.assetSize
                var done = 0L
                conn.inputStream.use { input ->
                    part.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            if (downloadCancelled) {
                                part.delete()
                                return Result.failure(Exception("বাতিল করা হয়েছে"))
                            }
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            if (done > 100_000_000L) return fail(part, "File অনেক বড়")
                            onProgress(done, total)
                        }
                    }
                }
                conn.disconnect()
                break
            }
        } catch (e: Exception) {
            return fail(part, "Download ব্যর্থ: ${e.message}")
        }
        if (part.length() != info.assetSize) return fail(part, "File-এর আকার মেলেনি")
        val sha = sha256File(part)
        if (sha != info.sha256) return fail(part, "File যাচাই (SHA-256) মেলেনি")
        if (!part.renameTo(dest)) { part.copyTo(dest, overwrite = true); part.delete() }
        val verifyError = verifyApk(ctx, dest, info)
        if (verifyError != null) { dest.delete(); return Result.failure(Exception(verifyError)) }
        return Result.success(dest)
    }

    private fun fail(part: File, msg: String): Result<File> {
        part.delete()
        return Result.failure(Exception(msg))
    }

    fun sha256File(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun signerSha256(ctx: Context, apkPath: String?): String? = try {
        val pm = ctx.packageManager
        val pi = if (apkPath == null) {
            if (Build.VERSION.SDK_INT >= 28)
                pm.getPackageInfo(ctx.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            else @Suppress("DEPRECATION") pm.getPackageInfo(ctx.packageName, PackageManager.GET_SIGNATURES)
        } else {
            if (Build.VERSION.SDK_INT >= 28)
                pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNING_CERTIFICATES)
            else @Suppress("DEPRECATION") pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNATURES)
        } ?: return null
        val sig = if (Build.VERSION.SDK_INT >= 28) {
            pi.signingInfo?.apkContentsSigners?.firstOrNull()
        } else {
            @Suppress("DEPRECATION") pi.signatures?.firstOrNull()
        } ?: return null
        MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
            .joinToString("") { "%02x".format(it) }
    } catch (_: Exception) { null }

    /** null = ঠিক আছে; নইলে Bengali error। Installer কখনো launch হবে না fail-এ। */
    fun verifyApk(ctx: Context, apk: File, info: ReleaseInfo): String? {
        val pm = ctx.packageManager
        val pi = pm.getPackageArchiveInfo(apk.absolutePath, 0)
            ?: return "APK পড়া যায়নি"
        if (pi.packageName != PACKAGE) return "APK-র package মেলেনি"
        val code = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode
            else @Suppress("DEPRECATION") pi.versionCode.toLong()
        if (code != info.versionCode.toLong() || code <= installedVersionCode(ctx))
            return "APK-র version মেলেনি"
        val signer = signerSha256(ctx, apk.absolutePath)
            ?: return "APK-র signer যাচাই হয়নি"
        if (signer != PINNED_SIGNER_SHA256) return "APK-র signer আসল নয়"
        val installedSigner = signerSha256(ctx, null)
        if (installedSigner != null && installedSigner != signer)
            return "পুরনো version অন্য signer-এ install করা — update-এর উপর install হবে না। " +
                "আগে পুরনো version uninstall করে নতুনটা install করতে হবে (তখন হিসাব/config মুছে যাবে, আগে JSON backup নাও)।"
        return null
    }

    fun canInstall(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

    fun installPermissionIntent(ctx: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${ctx.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun launchInstaller(ctx: Context, apk: File) {
        val uri = FileProvider.getUriForFile(
            ctx, "com.primemonir.datatracker.fileprovider", apk
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }
}
