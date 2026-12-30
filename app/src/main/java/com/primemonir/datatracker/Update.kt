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
 * App Update System (2026-12-31): dual-source — ১) Prime Web
 * /api/app-updates?app=prime-data-tracker ২) GitHub prime-downloads
 * mirror config ৩) GitHub latest release। দিনে ১বার fail-silent auto
 * check; manual-এ নতুন না থাকলে হুবহু UP_TO_DATE_MESSAGE।
 * Download-এর পর size+SHA-256+package/version/signer যাচাই ছাড়া
 * installer নয়। App-এ কোনো token নেই।
 */
object Update {
    const val REPO = "primemonir/Prime-Data-Tracker"
    const val APP_ID = "prime-data-tracker"
    const val UP_TO_DATE_MESSAGE = "App Already Up To Date — Latest Version"
    private const val PRIME_WEB_CONFIG =
        "https://primemonir.netlify.app/api/app-updates?app=prime-data-tracker"
    private const val GITHUB_CONFIG =
        "https://raw.githubusercontent.com/primemonir/prime-downloads/main/app-updates/prime-data-tracker.json"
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
        val tag: String,
        val forceUpdate: Boolean = false
    )

    sealed class CheckResult {
        data class Available(val info: ReleaseInfo) : CheckResult()
        object UpToDate : CheckResult()
        data class Notice(
            val title: String, val body: String, val url: String,
            val maintenance: Boolean
        ) : CheckResult()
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

    /** Announcement একই লেখা একবারই (maintenance সবসময়) */
    fun shouldShowNotice(ctx: Context, n: CheckResult.Notice): Boolean {
        if (n.maintenance) return true
        val key = (n.title + "|" + n.body).hashCode().toString()
        return prefs(ctx).getString("update_notice_seen", "") != key
    }

    fun markNoticeSeen(ctx: Context, n: CheckResult.Notice) {
        if (n.maintenance) return
        val key = (n.title + "|" + n.body).hashCode().toString()
        prefs(ctx).edit().putString("update_notice_seen", key).apply()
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
            if (!assetName.startsWith("Prime-Data-Tracker") && !assetName.startsWith("PrimeDataTracker")) continue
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


    private fun rolloutBucket(installId: String): Int {
        var hash = 0
        val key = "$PACKAGE:$installId"
        for (c in key) hash = hash * 31 + c.code
        return (hash and Int.MAX_VALUE) % 100
    }

    private fun active(until: String, nowMs: Long): Boolean {
        if (until.isEmpty()) return true
        val t = try {
            java.time.Instant.parse(until).toEpochMilli()
        } catch (_: Exception) { return false }
        return t > nowMs
    }

    private fun noticeOf(block: JSONObject?, maintenance: Boolean, nowMs: Long): CheckResult.Notice? {
        if (block == null || !block.optBoolean("enabled")) return null
        val until = if (maintenance) block.optString("until", "")
            else block.optString("expiresAt", "")
        if (!active(until, nowMs)) return null
        val title = block.optString("title", "").trim()
        val body = (if (maintenance) block.optString("message", "")
            else block.optString("body", "")).trim()
        if (title.isEmpty() && body.isEmpty() && !maintenance) return null
        val url = if (maintenance) block.optString("buttonUrl", "")
            else block.optString("url", "")
        return CheckResult.Notice(
            title.ifEmpty { if (maintenance) "Under maintenance" else "Prime Data Tracker" },
            body.ifEmpty { "Please try again later." },
            if (url.startsWith("https://")) url else "",
            maintenance
        )
    }

    /**
     * Prime Web / GitHub mirror config parse (schemaVersion 1)।
     * null = config ব্যবহারযোগ্য নয়, পরের source-এ যাও।
     * Pure — JVM test-এ চলে (installId/now বাইরে থেকে)।
     */
    fun parseConfig(
        json: String, installedCode: Long,
        installId: String = "test", nowMs: Long = System.currentTimeMillis()
    ): CheckResult? {
        val root = try { JSONObject(json) } catch (_: Exception) { return null }
        if (root.optInt("schemaVersion", -1) != 1) return null
        val global = root.optJSONObject("global")
        val app = root.optJSONObject("app")
            ?: root.optJSONArray("apps")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
                    .firstOrNull { it.optString("id") == APP_ID }
            }
        // App entry নেই = এই config আমাদের চেনে না; global maintenance
        // থাকলে সেটাই, নইলে পরের source (mirror-এ entry থাকতে পারে)।
        if (app == null || app.optString("packageName") != PACKAGE) {
            return noticeOf(global?.optJSONObject("maintenance"), true, nowMs)
        }
        noticeOf(global?.optJSONObject("maintenance"), true, nowMs)?.let { return it }
        noticeOf(app.optJSONObject("maintenance"), true, nowMs)?.let { return it }
        val signer = app.optString("signerSha256", "").lowercase()
        if (signer.isNotEmpty() && signer != PINNED_SIGNER_SHA256) return null
        val code = app.optInt("latestVersionCode", -1)
        val name = app.optString("latestVersionName", "")
        val sha = app.optString("sha256", "").lowercase()
        val size = app.optLong("sizeBytes", 0L)
        val url = app.optString("updateUrl", "")
            .ifEmpty { app.optString("fallbackUrl", "") }
        val minSupported = app.optInt("minSupportedVersionCode", 0)
        val force = app.optBoolean("forceUpdate") ||
            (minSupported > 0 && installedCode < minSupported)
        if (code > installedCode) {
            val rollout = app.optInt("rolloutPercent", 100)
            if (!force && rolloutBucket(installId) >= rollout) {
                // এই install এখনো rollout-এ নেই
            } else {
                val uri = try { Uri.parse(url) } catch (_: Exception) { null }
                val host = uri?.host ?: ""
                val hostOk = host == "github.com" ||
                    host.endsWith(".githubusercontent.com") ||
                    host == "primemonir.netlify.app" ||
                    host == "prime-web.netlify.app"
                if (uri?.scheme != "https" || !hostOk) return null
                if (!Regex("[0-9a-f]{64}").matches(sha)) return null
                if (size <= 0 || size > 100_000_000L) return null
                if (name.isEmpty()) return null
                val notes = app.optJSONArray("changelog")?.let { arr ->
                    (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotEmpty() } }
                        .joinToString("\n")
                } ?: app.optString("changelog", "")
                val asset = url.substringBefore('?').substringAfterLast('/')
                    .takeIf { it.endsWith(".apk") } ?: "PrimeDataTracker.apk"
                return CheckResult.Available(
                    ReleaseInfo(code, name, sha, notes, asset, size, url,
                        "v$name", forceUpdate = force)
                )
            }
        }
        noticeOf(app.optJSONObject("announcement"), false, nowMs)?.let { return it }
        noticeOf(global?.optJSONObject("announcement"), false, nowMs)?.let { return it }
        return CheckResult.UpToDate
    }

    private fun installId(ctx: Context): String {
        val p = prefs(ctx)
        var id = p.getString("update_install_id", null)
        if (id.isNullOrEmpty()) {
            id = java.util.UUID.randomUUID().toString()
            p.edit().putString("update_install_id", id).apply()
        }
        return id
    }

    /** Config source fetch; ব্যর্থ হলে null (পরের source)। */
    private fun fetchConfig(ctx: Context, url: String, nowMs: Long): CheckResult? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent",
                    "PrimeDataTracker/${installedVersionName(ctx)} (Android)")
            }
            if (conn.responseCode != 200) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.size > 256 * 1024) return null
            parseConfig(String(bytes, Charsets.UTF_8),
                installedVersionCode(ctx), installId(ctx), nowMs)
        } catch (_: Exception) { null } finally { conn?.disconnect() }
    }

    /** Background thread থেকে ডাকো। Auto-তে caller fail-silent রাখবে। */
    fun check(ctx: Context, manual: Boolean): CheckResult {
        val now = System.currentTimeMillis()
        if (!manual && !shouldAutoCheck(ctx, now)) return CheckResult.UpToDate
        prefs(ctx).edit().putLong("update_last_attempt", now).apply()
        // ১) Prime Web, ২) GitHub mirror — যেটা আগে ঠিকমতো উত্তর দেয়
        for (url in listOf(PRIME_WEB_CONFIG, GITHUB_CONFIG)) {
            val r = fetchConfig(ctx, url, now) ?: continue
            if (r is CheckResult.Available && !manual &&
                !r.info.forceUpdate && isSnoozed(ctx, r.info.versionCode, now)
            ) return CheckResult.UpToDate
            return r
        }
        // ৩) GitHub latest release (শেষ fallback)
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
                        !(host == "github.com" || host.endsWith(".githubusercontent.com") ||
                            host == "primemonir.netlify.app" ||
                            host == "prime-web.netlify.app")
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
