package com.primemonir.datatracker

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Process
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

/**
 * Primary source: NetworkStatsManager (root লাগবে না) — V3-ENGINE §3।
 * subscriberId সবসময় null (Android 10+ সীমাবদ্ধতা; dual-SIM হলে সব SIM
 * একসঙ্গে গোনা হবে — UI footnote-এ সৎ নোট আছে)।
 * Permission না থাকলে query নীরবে শূন্য দেয়, তাই আগে check বাধ্যতামূলক।
 */
object NetstatsSource {

    fun hasUsageAccess(ctx: Context): Boolean {
        return try {
            val ops = ctx.getSystemService(AppOpsManager::class.java) ?: return false
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                ctx.packageName
            ) == AppOpsManager.MODE_ALLOWED
        } catch (e: Exception) {
            false
        }
    }

    /** V4: failure আর zero আলাদা — FieldResult status সহ। */
    private fun deviceWindow(
        nsm: NetworkStatsManager, type: Int, startMs: Long, endMs: Long
    ): FieldResult {
        if (endMs <= startMs) return FieldResult(0, 0, QueryStatus.EMPTY_WINDOW)
        return try {
            val bucket = nsm.querySummaryForDevice(type, null, startMs, endMs)
            FieldResult(max(bucket.rxBytes, 0), max(bucket.txBytes, 0), QueryStatus.OK)
        } catch (e: Exception) {
            FieldResult(0, 0, QueryStatus.FAILED)
        }
    }

    private fun appsWindow(
        ctx: Context, nsm: NetworkStatsManager, type: Int, startMs: Long, endMs: Long
    ): AppsResult {
        if (endMs <= startMs) return AppsResult.Ok(emptyList())
        val byUid = HashMap<Int, LongArray>()
        var stats: NetworkStats? = null
        try {
            stats = nsm.querySummary(type, null, startMs, endMs)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                val a = byUid.getOrPut(bucket.uid) { LongArray(2) }
                a[0] += max(bucket.rxBytes, 0)
                a[1] += max(bucket.txBytes, 0)
            }
        } catch (e: Exception) {
            return AppsResult.Failed(e.javaClass.simpleName)
        } finally {
            try { stats?.close() } catch (_: Exception) { }
        }
        return AppsResult.Ok(byUid.entries.map { (uid, arr) ->
            val (pkg, name) = Engine.appName(uid, Store.uidToPkg(ctx), Store.pkgToName(ctx))
            AppUsage(uid, pkg, name, arr[0], arr[1])
        }.filter { it.total > 0 }.sortedByDescending { it.total })
    }

    /**
     * পুরো collect-এর raw data। Permission না থাকলে null (caller fallback
     * বা সৎ banner দেখাবে — নীরব শূন্য নয়)।
     */
    /**
     * @param days কোন দিনগুলো query হবে; null = pack শুরুর পর সব দিন।
     * v3.1-এ স্বাভাবিক collect-এ finalized পুরনো দিন বাদ যায়
     * (Engine.daysToQuery) — device total ও app window আগের মতোই।
     */
    fun queryAll(
        ctx: Context,
        cfg: PackConfig,
        nowMs: Long,
        zone: ZoneId = DHAKA,
        days: Set<LocalDate>? = null
    ): RawCollect? {
        if (!hasUsageAccess(ctx)) return null
        val nsm = ctx.getSystemService(NetworkStatsManager::class.java) ?: return null
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val startDate = Instant.ofEpochMilli(cfg.startMs).atZone(zone).toLocalDate()
        var bucketCount = 0

        val rawDays = mutableListOf<RawDay>()
        val failures = mutableListOf<QueryFailure>()
        val dateList = days?.sorted() ?: run {
            val all = mutableListOf<LocalDate>()
            var dd = startDate
            var g = 0
            while (!dd.isAfter(today) && g < 400) {
                g++; all += dd; dd = dd.plusDays(1)
            }
            all
        }
        for (d in dateList) {
            val dayStart = d.atStartOfDay(zone).toInstant().toEpochMilli()
            val dayEnd = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            // Mobile pack-সীমানায় আটকানো; WiFi শুধু তথ্য, মেয়াদের পরেও চলবে
            val mobStart = max(dayStart, cfg.startMs)
            val mobEnd = min(dayEnd, min(nowMs, cfg.expiryMs))
            val wifiStart = max(dayStart, cfg.startMs)
            val wifiEnd = min(dayEnd, nowMs)
            val mob = deviceWindow(nsm, ConnectivityManager.TYPE_MOBILE, mobStart, mobEnd)
            val wifi = deviceWindow(nsm, ConnectivityManager.TYPE_WIFI, wifiStart, wifiEnd)
            bucketCount += 2
            var hourlyFailed = false
            val hourly = if (d == today) {
                (0 until 24).map { h ->
                    val hStart = d.atTime(h, 0).atZone(zone).toInstant().toEpochMilli()
                    val hEnd = hStart + 3600_000L
                    val w = deviceWindow(
                        nsm, ConnectivityManager.TYPE_MOBILE,
                        max(hStart, cfg.startMs), min(hEnd, min(nowMs, cfg.expiryMs))
                    )
                    bucketCount++
                    if (w.status == QueryStatus.FAILED) { hourlyFailed = true; 0L } else w.total
                }
            } else null
            if (mob.status == QueryStatus.FAILED) failures += QueryFailure("mobile:$d", "FAILED")
            if (wifi.status == QueryStatus.FAILED) failures += QueryFailure("wifi:$d", "FAILED")
            if (hourlyFailed) failures += QueryFailure("hourly:$d", "FAILED")
            // hasData derived: mobile সফল হলেই; আজ বলে জোর করে true নয়।
            // সফল query-তে 0 = সত্যিকারের 0 (আগের nonzero-শর্ত poisoning করত)
            val hasData = mob.known
            rawDays += RawDay(
                date = d,
                mobRx = mob.rx, mobTx = mob.tx,
                wifiRx = wifi.rx, wifiTx = wifi.tx,
                hourlyMobile = if (hourlyFailed) null else hourly,
                hasData = hasData,
                mobileStatus = mob.status,
                wifiStatus = wifi.status,
                hourlyStatus = when {
                    d != today -> QueryStatus.NOT_QUERIED
                    hourlyFailed -> QueryStatus.FAILED
                    else -> QueryStatus.OK
                }
            )
        }

        val packEnd = min(nowMs, cfg.expiryMs)
        val devMob = deviceWindow(nsm, ConnectivityManager.TYPE_MOBILE, cfg.startMs, packEnd)
        val devWifi = deviceWindow(nsm, ConnectivityManager.TYPE_WIFI, cfg.startMs, nowMs)
        val todayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()

        val apM = appsWindow(ctx, nsm, ConnectivityManager.TYPE_MOBILE, cfg.startMs, packEnd)
        val apW = appsWindow(ctx, nsm, ConnectivityManager.TYPE_WIFI, cfg.startMs, nowMs)
        val atM = appsWindow(ctx, nsm, ConnectivityManager.TYPE_MOBILE, max(todayStart, cfg.startMs), packEnd)
        val atW = appsWindow(ctx, nsm, ConnectivityManager.TYPE_WIFI, max(todayStart, cfg.startMs), nowMs)
        fun appsOf(r: AppsResult) = (r as? AppsResult.Ok)?.apps ?: emptyList()
        listOf("appsPackMobile" to apM, "appsPackWifi" to apW, "appsTodayMobile" to atM, "appsTodayWifi" to atW)
            .forEach { (name, r) -> if (r is AppsResult.Failed) failures += QueryFailure(name, r.kind) }
        if (devMob.status == QueryStatus.FAILED) failures += QueryFailure("deviceTotalMobile", "FAILED")
        if (devWifi.status == QueryStatus.FAILED) failures += QueryFailure("deviceTotalWifi", "FAILED")
        return RawCollect(
            source = "NETSTATS",
            days = rawDays,
            deviceTotalMobile = if (devMob.known) devMob.total else null,
            deviceTotalWifi = if (devWifi.known) devWifi.total else null,
            appsPackMobile = appsOf(apM),
            appsPackWifi = appsOf(apW),
            appsTodayMobile = appsOf(atM),
            appsTodayWifi = appsOf(atW),
            bucketCount = bucketCount,
            appsPackMobileResult = apM,
            appsPackWifiResult = apW,
            appsTodayMobileResult = atM,
            appsTodayWifiResult = atW,
            failures = failures,
            deviceTotalMobileStatus = devMob.status,
            deviceTotalWifiStatus = devWifi.status
        )
    }
}
