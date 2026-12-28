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

    private fun deviceWindow(
        nsm: NetworkStatsManager, type: Int, startMs: Long, endMs: Long
    ): LongArray? {
        if (endMs <= startMs) return longArrayOf(0, 0)
        return try {
            val bucket = nsm.querySummaryForDevice(type, null, startMs, endMs)
            longArrayOf(max(bucket.rxBytes, 0), max(bucket.txBytes, 0))
        } catch (e: Exception) {
            null
        }
    }

    private fun appsWindow(
        ctx: Context, nsm: NetworkStatsManager, type: Int, startMs: Long, endMs: Long
    ): List<AppUsage> {
        if (endMs <= startMs) return emptyList()
        val byUid = HashMap<Int, LongArray>()
        try {
            val stats: NetworkStats = nsm.querySummary(type, null, startMs, endMs)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                // একই UID state/metered/roaming ভাগে একাধিক bucket — সব যোগ
                val a = byUid.getOrPut(bucket.uid) { LongArray(2) }
                a[0] += max(bucket.rxBytes, 0)
                a[1] += max(bucket.txBytes, 0)
            }
            stats.close()
        } catch (e: Exception) {
            return emptyList()
        }
        return byUid.entries.map { (uid, arr) ->
            val (pkg, name) = Engine.appName(uid, Store.uidToPkg(ctx), Store.pkgToName(ctx))
            AppUsage(uid, pkg, name, arr[0], arr[1])
        }.filter { it.total > 0 }.sortedByDescending { it.total }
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
            val hourly = if (d == today) {
                (0 until 24).map { h ->
                    val hStart = d.atTime(h, 0).atZone(zone).toInstant().toEpochMilli()
                    val hEnd = hStart + 3600_000L
                    val w = deviceWindow(
                        nsm, ConnectivityManager.TYPE_MOBILE,
                        max(hStart, cfg.startMs), min(hEnd, min(nowMs, cfg.expiryMs))
                    )
                    bucketCount++
                    if (w == null) 0L else w[0] + w[1]
                }
            } else null
            val hasData = (mob != null && mob[0] + mob[1] > 0) ||
                (wifi != null && wifi[0] + wifi[1] > 0) || d == today
            rawDays += RawDay(
                date = d,
                mobRx = mob?.get(0) ?: 0, mobTx = mob?.get(1) ?: 0,
                wifiRx = wifi?.get(0) ?: 0, wifiTx = wifi?.get(1) ?: 0,
                hourlyMobile = hourly,
                hasData = hasData
            )
        }

        val packEnd = min(nowMs, cfg.expiryMs)
        val devMob = deviceWindow(nsm, ConnectivityManager.TYPE_MOBILE, cfg.startMs, packEnd)
        val devWifi = deviceWindow(nsm, ConnectivityManager.TYPE_WIFI, cfg.startMs, nowMs)
        val todayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()

        return RawCollect(
            source = "NETSTATS",
            days = rawDays,
            deviceTotalMobile = devMob?.let { it[0] + it[1] },
            deviceTotalWifi = devWifi?.let { it[0] + it[1] },
            appsPackMobile = appsWindow(ctx, nsm, ConnectivityManager.TYPE_MOBILE, cfg.startMs, packEnd),
            appsPackWifi = appsWindow(ctx, nsm, ConnectivityManager.TYPE_WIFI, cfg.startMs, nowMs),
            appsTodayMobile = appsWindow(
                ctx, nsm, ConnectivityManager.TYPE_MOBILE,
                max(todayStart, cfg.startMs), packEnd
            ),
            appsTodayWifi = appsWindow(
                ctx, nsm, ConnectivityManager.TYPE_WIFI,
                max(todayStart, cfg.startMs), nowMs
            ),
            bucketCount = bucketCount
        )
    }
}
