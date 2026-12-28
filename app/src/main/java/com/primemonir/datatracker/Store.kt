package com.primemonir.datatracker

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import java.io.File
import java.time.Instant
import kotlin.math.roundToLong

@Immutable
data class AppSettings(
    val themeMode: Int = 0,        // 0 system, 1 light, 2 dark
    val notifications: Boolean = true,
    val digitLang: Int = 0,        // 0 বাংলা, 1 English
    val sourceMode: Int = 0,       // 0 auto, 1 NetworkStats, 2 root dumpsys
    val notifBannerDismissed: Boolean = false,
    val daysRange: Int = 14,       // V4 Days range 7/14/30
    val wizardDone: Boolean = false,
    val wizardStep: Int = 0
)

@Immutable
data class Snapshot(
    val cfg: PackConfig,
    val summary: Summary,
    val plan: PlanResult,
    val settings: AppSettings,
    val permissionGranted: Boolean,
    val error: String? = null,
    val ledgerExists: Boolean = true
)

object Store {
    private const val PREFS = "prime_data_tracker"

    fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // V4 Double raw-bits: Float prefs-এ 50.123456 round হতো, packId পর্যন্ত বদলাত।
    // _bits key না থাকলে পুরনো Float পড়ে bits-এ লেখা (একবারই migration),
    // পুরনো key মোছা হয় না (downgrade safety) কিন্তু আর পড়া হয় না।
    private fun loadDouble(ctx: Context, key: String, def: Double): Double {
        val p = prefs(ctx)
        val bitsKey = key + "_bits"
        if (p.contains(bitsKey)) return Double.fromBits(p.getLong(bitsKey, def.toRawBits()))
        val legacy = if (p.contains(key)) p.getFloat(key, def.toFloat()).toDouble() else def
        p.edit().putLong(bitsKey, legacy.toRawBits()).apply()
        return legacy
    }

    fun loadConfig(ctx: Context): PackConfig {
        val p = prefs(ctx)
        val d = PackConfig()
        val cfg = PackConfig(
            packName = p.getString("pack_name", d.packName) ?: d.packName,
            limitGb = loadDouble(ctx, "limit_gb", d.limitGb),
            warnGb = loadDouble(ctx, "warn_gb", d.warnGb),
            dangerGb = loadDouble(ctx, "danger_gb", d.dangerGb),
            price = loadDouble(ctx, "price", d.price),
            startMs = p.getLong("start_ms", d.startMs),
            expiryMs = p.getLong("expiry_ms", d.expiryMs),
            packUuid = p.getString("pack_uuid", "") ?: ""
        )
        return ensurePackUuid(ctx, cfg)
    }

    /**
     * V4 UUID migration (idempotent): uuid না থাকলে বানিয়ে আগে prefs-এ
     * save (crash হলেও duplicate নয়), legacy ledger file থাকলে uuid
     * নামে copy (মূলটা এক version backup হিসেবে থাকে), mapping persist।
     */
    fun ensurePackUuid(ctx: Context, cfg: PackConfig): PackConfig {
        if (cfg.packUuid.isNotEmpty()) return cfg
        val p = prefs(ctx)
        val existing = p.getString("pack_uuid", "") ?: ""
        if (existing.isNotEmpty()) return cfg.copy(packUuid = existing)
        val uuid = java.util.UUID.randomUUID().toString()
        val legacy = cfg.legacyPackId
        p.edit().putString("pack_uuid", uuid)
            .putString("legacy_pack_map_$legacy", uuid).apply()
        try {
            val legacyFile = File(ctx.filesDir, "ledger-$legacy.tsv")
            val uuidFile = File(ctx.filesDir, "ledger-$uuid.tsv")
            if (legacyFile.exists() && !uuidFile.exists()) legacyFile.copyTo(uuidFile)
            val legacyBak = File(ctx.filesDir, "ledger-$legacy.tsv.bak")
            val uuidBak = File(ctx.filesDir, "ledger-$uuid.tsv.bak")
            if (legacyBak.exists() && !uuidBak.exists()) legacyBak.copyTo(uuidBak)
        } catch (_: Exception) { /* পরের launch-এ আবার চেষ্টা হবে */ }
        return cfg.copy(packUuid = uuid)
    }

    fun uuidForLegacy(ctx: Context, legacyPackId: String): String? =
        prefs(ctx).getString("legacy_pack_map_$legacyPackId", null)

    fun rememberLegacyMapping(ctx: Context, legacyPackId: String, uuid: String) {
        prefs(ctx).edit().putString("legacy_pack_map_$legacyPackId", uuid).apply()
    }

    fun saveConfig(ctx: Context, cfgIn: PackConfig) {
        require(cfgIn.isValid()) { "Pack-এর মান অবৈধ" }
        val old = loadConfig(ctx)
        // Edit-এ UUID থাকে (একই pack); নতুন pack flow-ই নতুন UUID দেবে।
        val cfg = if (cfgIn.packUuid.isEmpty()) cfgIn.copy(packUuid = old.packUuid) else cfgIn
        val e = prefs(ctx).edit()
            .putString("pack_name", cfg.packName)
            .putLong("limit_gb_bits", cfg.limitGb.toRawBits())
            .putLong("warn_gb_bits", cfg.warnGb.toRawBits())
            .putLong("danger_gb_bits", cfg.dangerGb.toRawBits())
            .putLong("price_bits", cfg.price.toRawBits())
            // downgrade safety-র জন্য Float-ও হালনাগাদ (পড়া হয় না)
            .putFloat("limit_gb", cfg.limitGb.toFloat())
            .putFloat("warn_gb", cfg.warnGb.toFloat())
            .putFloat("danger_gb", cfg.dangerGb.toFloat())
            .putFloat("price", cfg.price.toFloat())
            .putLong("start_ms", cfg.startMs)
            .putLong("expiry_ms", cfg.expiryMs)
            .putString("pack_uuid", cfg.packUuid)
            .putString("legacy_pack_map_${cfg.legacyPackId}", cfg.packUuid)
        if (old.packId != cfg.packId) {
            e.putString("alert_pack_id", cfg.packId)
        }
        e.apply()
    }

    fun loadSettings(ctx: Context): AppSettings {
        val p = prefs(ctx)
        val s = AppSettings(
            themeMode = p.getInt("theme_mode", 0),
            notifications = p.getBoolean("notifications_on", true),
            digitLang = p.getInt("digit_lang", 0),
            sourceMode = p.getInt("source_mode", 0),
            notifBannerDismissed = p.getBoolean("notif_banner_dismissed", false),
            daysRange = p.getInt("days_range", 14),
            wizardDone = p.getBoolean("wizard_done", false),
            wizardStep = p.getInt("wizard_step", 0)
        )
        Fmt.digitLang = s.digitLang
        return s
    }

    fun saveSettings(ctx: Context, s: AppSettings) {
        prefs(ctx).edit()
            .putInt("theme_mode", s.themeMode)
            .putBoolean("notifications_on", s.notifications)
            .putInt("digit_lang", s.digitLang)
            .putInt("source_mode", s.sourceMode)
            .putBoolean("notif_banner_dismissed", s.notifBannerDismissed)
            .putInt("days_range", s.daysRange)
            .putBoolean("wizard_done", s.wizardDone)
            .putInt("wizard_step", s.wizardStep)
            .apply()
        Fmt.digitLang = s.digitLang
    }

    /** Widget-এর জন্য শেষ হিসাব cache (Long — v2-র Float নয়) */
    fun saveCache(ctx: Context, cfg: PackConfig, s: Summary, p: PlanResult) {
        prefs(ctx).edit()
            .putLong("cache_total_bytes", s.totalMobile)
            .putLong("cache_today_bytes", s.todayMobile)
            .putLong("cache_remaining_bytes", p.remaining)
            .putLong("cache_safe_bytes", p.safePerDay.roundToLong())
            .putLong("cache_at", s.collectedAtMs)
            .apply()
        updateWidgets(ctx)
    }

    fun cachedLong(ctx: Context, key: String): Long = prefs(ctx).getLong(key, 0L)
    fun cachedAt(ctx: Context): Long = prefs(ctx).getLong("cache_at", 0L)

    // UID→pkg / pkg→name memoization (v3.1): আগে প্রতি collect-এ
    // ৪টা app window × প্রতি UID ৩টা PackageManager IPC হতো।
    // Process-level cache; force collect-এ পরিষ্কার হয় যাতে
    // install/uninstall/label বদল manual refresh-এ ধরা পড়ে।
    private val uidPkgCache = java.util.concurrent.ConcurrentHashMap<Int, String>()
    private val pkgNameCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun uidToPkg(ctx: Context): (Int) -> String = { uid ->
        uidPkgCache.getOrPut(uid) {
            try {
                ctx.packageManager.getPackagesForUid(uid)?.firstOrNull() ?: ""
            } catch (e: Exception) { "" }
        }
    }

    fun pkgToName(ctx: Context): (String) -> String = { pkg ->
        pkgNameCache.getOrPut(pkg) {
            try {
                val pm = ctx.packageManager
                val info = if (Build.VERSION.SDK_INT >= 33) {
                    pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION") pm.getApplicationInfo(pkg, 0)
                }
                pm.getApplicationLabel(info).toString()
            } catch (e: Exception) { "" }
        }
    }

    /**
     * Ledger লোড (না থাকলে v2 migration সহ নতুন)।
     * v2 cache_total ledger sum-এর চেয়ে বড় হলে পার্থক্য MIGRATION adjustment।
     */
    fun loadLedger(ctx: Context, cfg: PackConfig, nowMs: Long): Ledger {
        LedgerFiles.load(ctx, cfg.packId)?.let { return it }
        var ledger = Ledger(packId = cfg.packId, createdAtMs = nowMs, cfgSnapshot = cfg)
        val v2Cache = prefs(ctx).getFloat("cache_total", 0f).toDouble()
        if (v2Cache > 0) {
            // Fresh netstats দিয়ে sum জানা যাবে collect-এ; এখানে শুধু
            // সম্ভাব্য migration মান রেখে দিই, reconcile-এর পর মেলানো হবে
            ledger = ledger.copy(
                adjustments = listOf(
                    Adjustment(
                        id = "migration-${cfg.packId}",
                        date = Instant.ofEpochMilli(nowMs).atZone(DHAKA).toLocalDate(),
                        bytes = v2Cache.roundToLong(),
                        kind = "MIGRATION",
                        note = "v2 থেকে আনা হিসাব (যাচাই বাকি)"
                    )
                )
            )
        }
        return ledger
    }

    // Single-flight: একসঙ্গে একটাই collect; দ্বিতীয় caller error
    // snapshot পাবে না, চলমানটার ফল পর্যন্ত অপেক্ষা করে তারপর
    // freshness gate-এ আটকে যাবে (v3.1)।
    private val collectLock = java.util.concurrent.locks.ReentrantLock()

    /** শেষ সফল collect ৫ মিনিটের মধ্যে হলে fresh — resume-এ আবার নয় */
    fun isFresh(ctx: Context): Boolean {
        val at = cachedAt(ctx)
        if (at <= 0) return false
        val age = System.currentTimeMillis() - at
        if (age < 0 || age >= 5 * 60_000L) return false
        return LedgerFiles.exists(ctx, loadConfig(ctx).packId)
    }

    /** Ledger থেকে তাৎক্ষণিক snapshot (collect ছাড়া) — প্রথম paint-এর জন্য */
    fun loadSnapshot(ctx: Context): Snapshot {
        val cfg = loadConfig(ctx)
        val settings = loadSettings(ctx)
        val now = System.currentTimeMillis()
        val ledger = LedgerFiles.load(ctx, cfg.packId)
        // V4: persisted quality; NO_PERMISSION live অবস্থা দিয়ে override,
        // STALE/PARTIAL নিজে থেকে OK-তে সেরে যাবে না।
        val permissionNow = NetstatsSource.hasUsageAccess(ctx)
        val quality = when {
            ledger == null -> DataQuality.PARTIAL_HISTORY
            !permissionNow && ledger.lastQuality == DataQuality.OK -> DataQuality.NO_PERMISSION
            permissionNow && ledger.lastQuality == DataQuality.NO_PERMISSION -> DataQuality.OK
            else -> ledger.lastQuality
        }
        val summary = Engine.summarize(
            cfg, ledger ?: Ledger(cfg.packId, cfgSnapshot = cfg), now,
            quality = quality,
            qualityNote = ledger?.qualityNote,
            source = "LEDGER"
        )
        return Snapshot(
            cfg, summary, Plan.compute(cfg, summary, now), settings,
            permissionGranted = permissionNow,
            ledgerExists = ledger != null
        )
    }

    /**
     * Collect: source থেকে raw → ledger reconcile (কখনো কমে না) →
     * summary + plan + alerts। ব্যর্থ হলেও ledger-এর হিসাবই ফেরত যাবে,
     * শূন্য নয়। Background thread থেকে ডাকো।
     */
    /**
     * @param force true হলে freshness gate পেরিয়ে পুরো collect
     * (pull-to-refresh / manual update / pack বদল)। false হলে
     * ৫ মিনিটের মধ্যে সফল collect থাকলে ledger snapshot-ই ফেরত।
     * Background thread থেকে ডাকো।
     */
    /** V4: pull/manual = REFRESH (দ্রুত), RECONCILE = পুরো যাচাই, CACHED = শুধু ledger */
    fun collect(ctx: Context, mode: CollectMode): Snapshot {
        if (mode == CollectMode.CACHED) return loadSnapshot(ctx)
        collectLock.lock()
        try {
            if (mode == CollectMode.REFRESH && isFresh(ctx)) return loadSnapshot(ctx)
            if (mode == CollectMode.RECONCILE) {
                uidPkgCache.clear()
                pkgNameCache.clear()
            }
            val cfg = loadConfig(ctx)
            val settings = loadSettings(ctx)
            // শেষ reconcile > ৭ দিন হলে REFRESH-এর সঙ্গে RECONCILE-এ উন্নীত
            val ledger0 = LedgerFiles.load(ctx, cfg.packId)
            val effective = if (mode == CollectMode.REFRESH && ledger0 != null &&
                ledger0.lastReconcileMs > 0 &&
                System.currentTimeMillis() - ledger0.lastReconcileMs > 7L * 86400000L
            ) CollectMode.RECONCILE else mode
            return collectLocked(ctx, cfg, settings, effective)
        } finally {
            collectLock.unlock()
        }
    }

    /**
     * পুরনো caller: force=true = freshness bypass সহ REFRESH (pull/manual);
     * force=false = freshness gate সহ REFRESH (resume/widget/alarm)।
     * কোনোটাই আর পুরো RECONCILE নয় — সেটা Settings-এর আলাদা কাজ।
     */
    fun collect(ctx: Context, force: Boolean = false): Snapshot {
        if (!force) return collect(ctx, CollectMode.REFRESH)
        collectLock.lock()
        try {
            val cfg = loadConfig(ctx)
            return collectLocked(ctx, cfg, loadSettings(ctx), CollectMode.REFRESH)
        } finally { collectLock.unlock() }
    }

    private fun collectLocked(
        ctx: Context, cfg: PackConfig, settings: AppSettings, mode: CollectMode
    ): Snapshot {
        val now = System.currentTimeMillis()
        var ledger = loadLedger(ctx, cfg, now)
        val permission = NetstatsSource.hasUsageAccess(ctx)

        // Clock পেছনে গেলে ledger অপরিবর্তিত
        if (ledger.lastCollectMs > 0 && now < ledger.lastCollectMs - 5 * 60_000L) {
            val summary = Engine.summarize(
                cfg, ledger, ledger.lastCollectMs,
                quality = DataQuality.CLOCK_SKEW,
                qualityNote = "ফোনের ঘড়ি পেছনে গেছে — জমানো হিসাব দেখানো হচ্ছে।",
                source = "LEDGER"
            )
            return Snapshot(
                cfg, summary, Plan.compute(cfg, summary, ledger.lastCollectMs),
                settings, permission, error = "ঘড়ির সময় পেছনে গেছে"
            )
        }

        // Past finalized day query বাদ (v3.1) — force / প্রথম collect /
        // migration যাচাইয়ে পুরো backfill, নইলে শুধু দরকারি দিন।
        val todayDate = Instant.ofEpochMilli(now).atZone(DHAKA).toLocalDate()
        val startDate = Instant.ofEpochMilli(cfg.startMs).atZone(DHAKA).toLocalDate()
        val effectiveMode = if (ledger.days.isEmpty() ||
            ledger.adjustments.any { it.kind == "MIGRATION" }
        ) CollectMode.RECONCILE else mode
        val queryDays = Engine.daysToQuery(
            startDate, todayDate, ledger.days, effectiveMode
        ).toSet()

        var raw: RawCollect? = null
        var error: String? = null
        when (settings.sourceMode) {
            1 -> raw = NetstatsSource.queryAll(ctx, cfg, now, days = queryDays)
            2 -> raw = tryDumpsys(ctx, cfg, now).also { if (it == null) error = dumpsysError }
            else -> {
                raw = NetstatsSource.queryAll(ctx, cfg, now, days = queryDays)
                if (raw == null) {
                    raw = tryDumpsys(ctx, cfg, now)
                    if (raw == null) error = dumpsysError
                }
            }
        }

        // Migration adjustment যাচাই: netstats sum cache-এর সমান/বেশি হলে
        // migration আর লাগবে না (double count রোধ); কম হলে পার্থক্যটুকুই থাকবে
        val migration = ledger.adjustments.firstOrNull { it.kind == "MIGRATION" }
        if (migration != null && raw != null) {
            val rawSum = raw.days.sumOf { it.mobile }
            val needed = migration.bytes - rawSum
            ledger = ledger.copy(
                adjustments = if (needed > 5_000_000L) {
                    ledger.adjustments.map {
                        if (it.id == migration.id) it.copy(
                            bytes = needed, note = "v2 থেকে আনা হিসাব"
                        ) else it
                    }
                } else {
                    ledger.adjustments.filter { it.id != migration.id }
                }
            )
        }

        // dumpsys ব্যর্থতাও সৎ quality পাবে (permission থাকলেও)
        val result = Engine.reconcile(
            cfg, ledger, raw, now,
            noPermission = raw == null && !permission,
            mode = effectiveMode
        )
        ledger = result.ledger
        LedgerFiles.save(ctx, ledger)

        val summary = Engine.summarize(
            cfg, ledger, now,
            quality = result.quality,
            qualityNote = result.note,
            bucketCount = raw?.bucketCount ?: 0,
            source = raw?.source ?: "LEDGER"
        )
        val plan = Plan.compute(cfg, summary, now)
        // cache_at শুধু সফল collect-এ — ব্যর্থতায় freshness gate retry আটকাবে না
        if (raw != null && summary.collectedAtMs > 0) saveCache(ctx, cfg, summary, plan)
        else updateWidgets(ctx)
        notifyAlerts(ctx, cfg, summary, plan, settings, now, ledger.lastCollectMs)
        return Snapshot(
            cfg, summary, plan, settings, permission,
            error = when {
                raw == null -> error ?: "হিসাব আনা যায়নি"
                raw.hasFailure -> "কিছু হিসাব আনা যায়নি — জমানো হিসাব দেখানো হচ্ছে"
                else -> null
            },
            ledgerExists = true
        )
    }

    @Volatile private var dumpsysError: String? = null

    private fun tryDumpsys(ctx: Context, cfg: PackConfig, now: Long): RawCollect? {
        return try {
            val dump = Engine.collectDump()
            val buckets = Engine.parseNetstats(dump)
            if (buckets.isEmpty()) {
                dumpsysError = "netstats bucket পাওয়া যায়নি"
                null
            } else {
                dumpsysError = null
                Engine.bucketsToRaw(cfg, buckets, uidToPkg(ctx), pkgToName(ctx), now)
            }
        } catch (e: Exception) {
            dumpsysError = e.message
            null
        }
    }

    private fun alertFlags(ctx: Context): MutableSet<String> =
        (prefs(ctx).getStringSet("alert_flags", emptySet()) ?: emptySet()).toMutableSet()

    private fun notifyAlerts(
        ctx: Context, cfg: PackConfig, s: Summary, p: PlanResult,
        settings: AppSettings, nowMs: Long, lastSuccessMs: Long
    ) {
        if (!settings.notifications) return
        val flags = alertFlags(ctx)
        val decisions = Alerts.decide(cfg, s, p, flags, nowMs, DHAKA, lastSuccessMs)
        if (decisions.isEmpty()) return
        val top = decisions.first()
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel("data_alerts", "Data সতর্কতা", NotificationManager.IMPORTANCE_HIGH)
        )
        val intent = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(ctx, "data_alerts")
            .setSmallIcon(R.drawable.ic_stat_chart)
            .setContentTitle(top.title)
            .setContentText(top.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(top.body))
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        try {
            nm.notify(top.notifId, notif)
            // সবচেয়ে গুরুতরটাই যাবে, বাকিগুলো flag বসিয়ে চুপ (বন্যা নয়)
            flags += decisions.map { it.key }
            prefs(ctx).edit().putStringSet("alert_flags", flags).apply()
        } catch (e: SecurityException) {
            // permission না থাকলে flag বসাব না — পরে দিলে আসবে
        }
    }

    fun schedulePeriodic(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            ctx, 2001, Intent(ctx, CollectReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + 6 * 3600_000L,
            6 * 3600_000L,
            pi
        )
        // মধ্যরাতের পর yesterday finalize (inexact, exact-alarm permission লাগে না)
        val midnight = java.time.LocalDate.now(DHAKA).plusDays(1)
            .atStartOfDay(DHAKA).toInstant().toEpochMilli() + 5 * 60_000L
        val pi2 = PendingIntent.getBroadcast(
            ctx, 2002, Intent(ctx, CollectReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, midnight, 86400000L, pi2)
    }

    /** Shared UID: এক UID-তে একাধিক package (নাম ভাগ করা যায় না, সৎ chip) */
    fun packagesForUid(ctx: Context, uid: Int): List<String> = try {
        ctx.packageManager.getPackagesForUid(uid)?.toList() ?: emptyList()
    } catch (_: Exception) { emptyList() }

    /** VPN চলমান কিনা (app-wise হিসাব বদলাতে পারে — শর্তসাপেক্ষ note) */
    fun isVpnActive(ctx: Context): Boolean = try {
        val cm = ctx.getSystemService(android.net.ConnectivityManager::class.java)
        val net = cm?.activeNetwork
        val caps = if (net != null) cm.getNetworkCapabilities(net) else null
        caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) == true
    } catch (_: Exception) { false }

    fun reducedMotion(ctx: Context): Boolean = try {
        android.provider.Settings.Global.getFloat(
            ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) == 0f
    } catch (_: Exception) { false }

    fun updateWidgets(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, DataWidget::class.java))
        for (id in ids) DataWidget.update(ctx, mgr, id)
    }

    // ---- Calibration / adjustment ----

    fun addAdjustment(ctx: Context, bytes: Long, kind: String, note: String): Snapshot {
        val cfg = loadConfig(ctx)
        val now = System.currentTimeMillis()
        val ledger = loadLedger(ctx, cfg, now)
        val adj = Adjustment(
            id = "adj-$now",
            date = Instant.ofEpochMilli(now).atZone(DHAKA).toLocalDate(),
            bytes = bytes, kind = kind, note = note
        )
        LedgerFiles.save(ctx, ledger.copy(adjustments = ledger.adjustments + adj, cfgSnapshot = cfg))
        return loadSnapshot(ctx)
    }

    /** Operator-এর দেখানো মোট খরচ বসালে delta adjustment হবে */
    fun setManualTotal(ctx: Context, enteredUsedBytes: Long): Snapshot {
        val snap = loadSnapshot(ctx)
        val delta = enteredUsedBytes - snap.summary.totalMobile
        return addAdjustment(
            ctx, delta, "MANUAL",
            "Operator-এর হিসাব অনুযায়ী সংশোধন (মোট ${Fmt.bytes(enteredUsedBytes)})"
        )
    }

    fun deleteAdjustment(ctx: Context, id: String): Snapshot {
        val cfg = loadConfig(ctx)
        val now = System.currentTimeMillis()
        val ledger = loadLedger(ctx, cfg, now)
        LedgerFiles.save(
            ctx,
            ledger.copy(adjustments = ledger.adjustments.filter { it.id != id })
        )
        return loadSnapshot(ctx)
    }

    // ---- Reset স্তর ----

    fun resetAlerts(ctx: Context) {
        prefs(ctx).edit().remove("alert_flags").apply()
    }

    fun resetCurrentPack(ctx: Context) {
        val cfg = loadConfig(ctx)
        LedgerFiles.archiveAndDelete(ctx, cfg.packId, System.currentTimeMillis())
        resetAlerts(ctx)
    }

    fun resetAll(ctx: Context) {
        LedgerFiles.deleteAll(ctx)
        prefs(ctx).edit().clear().apply()
    }

    // ---- Export share ----

    fun exportFile(ctx: Context, name: String, content: String): File {
        val dir = File(ctx.cacheDir, "exports")
        dir.mkdirs()
        val f = File(dir, name)
        f.writeText(content)
        return f
    }

    fun shareIntent(ctx: Context, file: File, mime: String): Intent {
        val uri = FileProvider.getUriForFile(
            ctx, "com.primemonir.datatracker.fileprovider", file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun currentLedger(ctx: Context): Ledger {
        val cfg = loadConfig(ctx)
        return loadLedger(ctx, cfg, System.currentTimeMillis())
    }
}
