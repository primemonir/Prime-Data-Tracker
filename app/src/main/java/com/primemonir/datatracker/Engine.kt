package com.primemonir.datatracker

import androidx.compose.runtime.Immutable
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Prime Data Tracker v3 engine (pure — Android API ছোঁয় না)।
 *
 * মূলনীতি (V3-ENGINE.md): নিজের persistent daily ledger-ই source of truth।
 * Netstats (NetworkStatsManager primary, root dumpsys fallback) শুধু নতুন
 * data আনার উৎস; Android history থেকে bucket সরে গেলেও ledger-এর মান
 * কখনো নীরবে কমবে না (MAX-merge / monotonic guard)।
 * সব দিনের সীমানা Asia/Dhaka fixed। Byte সবসময় Long।
 */

val DHAKA: ZoneId = ZoneId.of("Asia/Dhaka")

@Immutable
data class PackConfig(
    val packName: String = "Robi ৳219 Pack",
    val limitGb: Double = 50.0,
    val warnGb: Double = 40.0,
    val dangerGb: Double = 45.0,
    val price: Double = 219.0,
    // 2026-12-26 21:42 +06:00 / 2027-01-25 21:42 +06:00
    val startMs: Long = 1798299720000L,
    val expiryMs: Long = 1800891720000L
) {
    val limitBytes: Double get() = limitGb * 1e9
    val limitBytesL: Long get() = (limitGb * 1e9).roundToLong()
    /** start বা limit বদলালে নতুন pack — পুরনো ledger archive-এ থাকে */
    val packId: String get() = "$startMs-${trimNumId(limitGb)}"
}

fun trimNumId(v: Double): String =
    if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()

enum class Network { MOBILE, WIFI }

data class Bucket(
    val uid: Int?,          // null = device total
    val src: String,
    val stSec: Long,
    val rx: Long,
    val tx: Long,
    val durSec: Long,
    val network: Network = Network.MOBILE
)

@Immutable
data class AppUsage(
    val uid: Int,
    val pkg: String,
    val name: String,
    val rx: Long,
    val tx: Long,
    val system: Boolean = uid < 10000
) {
    val total: Long get() = rx + tx
}

data class DayRecord(
    val date: LocalDate,
    val mobRx: Long = 0,
    val mobTx: Long = 0,
    val wifiRx: Long = 0,
    val wifiTx: Long = 0,
    val source: String = "NONE",
    val complete: Boolean = false,
    val updatedAtMs: Long = 0,
    val hourlyMobile: List<Long> = List(24) { 0L },
    /** false = ওই দিনের তথ্য পাওয়া যায়নি (হারানো দিন) — 0 খরচের দিন নয় */
    val hasData: Boolean = true
) {
    val mobile: Long get() = mobRx + mobTx
    val wifi: Long get() = wifiRx + wifiTx
    val total: Long get() = mobile + wifi
}

data class Adjustment(
    val id: String,
    val date: LocalDate,
    val bytes: Long,
    val kind: String,   // BACKFILL / MANUAL / MIGRATION
    val note: String
)

data class Ledger(
    val packId: String,
    val days: Map<LocalDate, DayRecord> = emptyMap(),
    val adjustments: List<Adjustment> = emptyList(),
    val appsPackMobile: List<AppUsage> = emptyList(),
    val appsPackWifi: List<AppUsage> = emptyList(),
    val appsTodayMobile: List<AppUsage> = emptyList(),
    val appsTodayWifi: List<AppUsage> = emptyList(),
    val appsTodayDate: LocalDate? = null,
    val createdAtMs: Long = 0,
    val lastCollectMs: Long = 0,
    val cfgSnapshot: PackConfig? = null
) {
    val adjustmentTotal: Long get() = adjustments.sumOf { it.bytes }
    val mobileSum: Long get() = days.values.sumOf { it.mobile }
}

enum class DataQuality { OK, STALE_SOURCE, NO_PERMISSION, PARTIAL_HISTORY, CLOCK_SKEW }

data class RawDay(
    val date: LocalDate,
    val mobRx: Long = 0,
    val mobTx: Long = 0,
    val wifiRx: Long = 0,
    val wifiTx: Long = 0,
    val hourlyMobile: List<Long>? = null,
    val hasData: Boolean = true
) {
    val mobile: Long get() = mobRx + mobTx
    val wifi: Long get() = wifiRx + wifiTx
}

data class RawCollect(
    val source: String,               // NETSTATS / DUMPSYS
    val days: List<RawDay> = emptyList(),
    val deviceTotalMobile: Long? = null,
    val deviceTotalWifi: Long? = null,
    val appsPackMobile: List<AppUsage> = emptyList(),
    val appsPackWifi: List<AppUsage> = emptyList(),
    val appsTodayMobile: List<AppUsage> = emptyList(),
    val appsTodayWifi: List<AppUsage> = emptyList(),
    val bucketCount: Int = 0
)

data class ReconcileResult(
    val ledger: Ledger,
    val quality: DataQuality,
    val note: String? = null
)

@Immutable
data class DayPoint(
    val date: LocalDate,
    val mobile: Long,
    val wifi: Long,
    val hasData: Boolean,
    val complete: Boolean,
    val coverage: Double,
    val isToday: Boolean
) {
    val total: Long get() = mobile + wifi
}

@Immutable
data class Summary(
    val totalMobile: Long = 0,
    val totalWifi: Long = 0,
    val rxMobile: Long = 0,
    val txMobile: Long = 0,
    val rxWifi: Long = 0,
    val txWifi: Long = 0,
    val todayMobile: Long = 0,
    val todayWifi: Long = 0,
    val perDay: List<DayPoint> = emptyList(),
    val appsMobile: List<AppUsage> = emptyList(),
    val appsWifi: List<AppUsage> = emptyList(),
    val appsTodayMobile: List<AppUsage> = emptyList(),
    val appsTodayWifi: List<AppUsage> = emptyList(),
    val unattributedMobile: Long = 0,
    val unattributedWifi: Long = 0,
    val hourlyToday: List<Long> = List(24) { 0L },
    val heatmapDates: List<LocalDate> = emptyList(),
    val heatmap: List<List<Long>> = emptyList(),   // 7 দিন × 6 slot (৪-ঘণ্টা)
    val weekNow: Long = 0,
    val weekPrev: Long = 0,
    val weekPrevAvailable: Boolean = false,
    val weekChangePct: Double? = null,
    val monthMobile: Long = 0,
    val monthWifi: Long = 0,
    val avgComplete: Double? = null,
    val avgLast3: Double? = null,
    val avgElapsed: Double? = null,
    val completeDays: Int = 0,
    val elapsedDays: Double = 0.0,
    val adjustmentTotal: Long = 0,
    val adjustments: List<Adjustment> = emptyList(),
    val quality: DataQuality = DataQuality.OK,
    val qualityNote: String? = null,
    val collectedAtMs: Long = 0L,
    val bucketCount: Int = 0,
    val source: String = "LEDGER",
    val missingDays: List<LocalDate> = emptyList()
) {
    val totalAll: Long get() = totalMobile + totalWifi
    val todayAll: Long get() = todayMobile + todayWifi
    val hasReliableAvg: Boolean get() = avgComplete != null
    fun remaining(cfg: PackConfig): Long = max(cfg.limitBytesL - totalMobile, 0L)
    fun pct(cfg: PackConfig): Double =
        if (cfg.limitBytesL > 0) totalMobile.toDouble() / cfg.limitBytesL * 100 else 0.0
}

object Engine {
    private val BUCKET_RE = Regex("""(?<![A-Za-z])st=(\d+)\b.*?\brb=(\d+)\b.*?\btb=(\d+)\b""")
    private val UID_RE = Regex("""(?<![A-Za-z])uid=(-?\d+)\b""")
    private val SET_RE = Regex("""(?<![A-Za-z])set=(\S+)""")
    private val TAG_RE = Regex("""(?<![A-Za-z])tag=(\S+)""")
    private val DURATION_RE = Regex("""bucketDuration=(\d+)""")
    private val IDENT_RE = Regex("""ident=\[(.*?)\](?:\s|$)""")
    private val IDENT_VPN_RE = Regex("""(?<![A-Za-z])type=(17|VPN|ETHERNET)\b""")
    private val IDENT_WIFI_RE = Regex("""(?<![A-Za-z])type=(1|WIFI)\b""")
    private val IDENT_MOBILE_RE = Regex("""(?<![A-Za-z])type=(0|MOBILE\w*)\b""")
    private val WHITESPACE_RE = Regex("""\s+""")

    /**
     * ident-এর network ধরন। VPN (17) / ETHERNET বাদ — double count রোধ।
     * metered=false আর বাদ নয় (v2-তে এটাই data হারানোর একটা পথ ছিল)।
     */
    private fun identNetwork(line: String): Network? = when {
        IDENT_VPN_RE.containsMatchIn(line) -> null
        IDENT_WIFI_RE.containsMatchIn(line) -> Network.WIFI
        "subscriberId=" in line && "subscriberId=null" !in line -> Network.MOBILE
        IDENT_MOBILE_RE.containsMatchIn(line) -> Network.MOBILE
        else -> null
    }

    private fun identSrc(line: String): String {
        val raw = IDENT_RE.find(line)?.groupValues?.get(1)?.replace(WHITESPACE_RE, "") ?: line
        val digest = MessageDigest.getInstance("MD5").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.substring(0, 8)
    }

    private fun sectionOf(line: String): String? {
        fun pre(p: String) = line.startsWith(p, ignoreCase = true)
        return when {
            pre("dev stats") -> "dev"
            pre("uid tag stats") || pre("uid_tag stats") -> "ignore"
            pre("uid stats") || pre("uid_stats") -> "uid"
            pre("xt stats") -> "ignore"
            pre("active interfaces") || pre("active uid interfaces") ||
                pre("all wifi interfaces") || pre("configs:") ||
                pre("directory:") || pre("top ") ||
                pre("bpfcoordinator") || pre("imsphonecalltracker") -> "ignore"
            else -> null
        }
    }

    fun parseNetstats(text: String): List<Bucket> {
        val records = mutableListOf<Bucket>()
        var section: String? = null
        var curUid: Int? = null
        var curNet: Network? = null
        var curSrc: String? = null
        var curDur = 7200L
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            val sec = sectionOf(line)
            if (sec != null) {
                section = sec; curUid = null; curNet = null; curSrc = null
                continue
            }
            if (section != "dev" && section != "uid") continue
            if ("ident=" in line) {
                val uid = UID_RE.find(line)?.groupValues?.get(1)?.toIntOrNull()
                    ?: if (section == "dev") -1 else null
                curNet = identNetwork(line)
                curDur = 7200L
                if (section == "dev" || uid == -1) {
                    curUid = null
                    curSrc = "dev:" + identSrc(line)
                } else if (uid != null) {
                    curUid = uid
                    val set = SET_RE.find(line)?.groupValues?.get(1) ?: ""
                    val tag = TAG_RE.find(line)?.groupValues?.get(1) ?: ""
                    curSrc = "uid$uid:${identSrc(line)}:$set:$tag"
                } else {
                    curNet = null
                }
                continue
            }
            val dm = DURATION_RE.find(line)
            if (dm != null) {
                val dur = dm.groupValues[1].toLongOrNull() ?: 7200000L
                curDur = if (dur > 100000) dur / 1000 else dur
                if (curDur <= 0) curDur = 7200L
                continue
            }
            val net = curNet ?: continue
            if (curSrc == null) continue
            val m = BUCKET_RE.find(line) ?: continue
            var st = m.groupValues[1].toLongOrNull() ?: continue
            val rb = m.groupValues[2].toLongOrNull() ?: continue
            val tb = m.groupValues[3].toLongOrNull() ?: continue
            if (st > 100_000_000_000L) st /= 1000
            if (rb == 0L && tb == 0L) continue
            records += Bucket(curUid, curSrc!!, st, rb, tb, curDur, net)
        }
        // একই src+st একাধিকবার এলে বড়টা রাখো, যোগ নয় (double count রোধ)
        val best = HashMap<Pair<String, Long>, Bucket>()
        for (r in records) {
            val key = r.src to r.stSec
            val old = best[key]
            if (old == null || r.rx + r.tx >= old.rx + old.tx) best[key] = r
        }
        return best.values.toList()
    }

    /** Root দিয়ে dump পড়ো। ব্যর্থ হলে error message সহ exception। */
    fun collectDump(): String {
        val proc = try {
            ProcessBuilder("su", "-c", "dumpsys netstats detail")
                .redirectErrorStream(true).start()
        } catch (e: Exception) {
            throw IllegalStateException("su চালানো যায়নি: ${e.message}")
        }
        val out = StringBuilder()
        val reader = Thread {
            proc.inputStream.bufferedReader().forEachLine { out.append(it).append('\n') }
        }
        reader.start()
        val finished = proc.waitFor(60, java.util.concurrent.TimeUnit.SECONDS)
        if (!finished) {
            proc.destroyForcibly()
            throw IllegalStateException("netstats পড়তে সময় বেশি লাগছে (timeout)")
        }
        reader.join(5000)
        val text = out.toString()
        if (text.length < 1000 || "Dev stats" !in text) {
            throw IllegalStateException(
                "netstats পাওয়া যায়নি। KernelSU Next → Superuser-এ এই app-কে Allow করো।"
            )
        }
        return text
    }

    fun specialUidName(uid: Int): String? = when (uid) {
        -5 -> "Hotspot (tethering)"
        -4 -> "মুছে ফেলা app"
        1000 -> "Android system"
        1001 -> "Radio (system)"
        1010 -> "WiFi (system)"
        1016 -> "VPN (system)"
        1021 -> "GPS (system)"
        1051 -> "NFC (system)"
        1060 -> "System (UID 1060)"
        else -> null
    }

    fun appName(uid: Int, uidToPkg: (Int) -> String, pkgToName: (String) -> String): Pair<String, String> {
        specialUidName(uid)?.let { return "" to it }
        val pkg = uidToPkg(uid)
        val name = when {
            pkg.isNotEmpty() -> pkgToName(pkg).ifEmpty { pkg.substringAfterLast('.') }
            uid in 0..9999 -> "System (UID $uid)"
            else -> "অজানা app (UID $uid)"
        }
        return pkg to name
    }

    /**
     * Dumpsys bucket → RawCollect। Bucket pack/day/hour সীমানা পার হলে
     * আনুপাতিক ভাগ। Device total থাকলে দিনের হিসাব সেটা দিয়ে, নইলে app যোগফল।
     */
    fun bucketsToRaw(
        cfg: PackConfig,
        buckets: List<Bucket>,
        uidToPkg: (Int) -> String,
        pkgToName: (String) -> String,
        nowMs: Long,
        zone: ZoneId = DHAKA
    ): RawCollect {
        val startSec = cfg.startMs / 1000.0
        val nowSec = nowMs / 1000.0
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()

        // [network][date] -> [rx, tx]
        val devDay = HashMap<Network, HashMap<LocalDate, DoubleArray>>()
        val appDay = HashMap<Network, HashMap<LocalDate, DoubleArray>>()
        val devHourly = HashMap<LocalDate, DoubleArray>()
        val appHourly = HashMap<LocalDate, DoubleArray>()
        val perAppPack = HashMap<Network, HashMap<Int, DoubleArray>>()
        val perAppToday = HashMap<Network, HashMap<Int, DoubleArray>>()
        val devTotal = HashMap<Network, DoubleArray>()
        val appTotal = HashMap<Network, DoubleArray>()

        fun acc(map: HashMap<Network, HashMap<LocalDate, DoubleArray>>, net: Network,
                day: LocalDate, rx: Double, tx: Double) {
            val a = map.getOrPut(net) { HashMap() }.getOrPut(day) { DoubleArray(2) }
            a[0] += rx; a[1] += tx
        }

        for (rec in buckets) {
            if (rec.durSec <= 0 || rec.rx < 0 || rec.tx < 0) continue
            val left = max(rec.stSec.toDouble(), startSec)
            val right = min((rec.stSec + rec.durSec).toDouble(), nowSec)
            if (right <= left) continue
            val ratio = (right - left) / rec.durSec
            val rb = rec.rx * ratio
            val tb = rec.tx * ratio
            val isDev = rec.uid == null
            val tot = (if (isDev) devTotal else appTotal).getOrPut(rec.network) { DoubleArray(2) }
            tot[0] += rb; tot[1] += tb

            // ঘণ্টা সীমানায় ভাগ (দিনও এর ভেতরেই পড়ে)
            val duration = right - left
            var cursor = left
            while (cursor < right) {
                val local = Instant.ofEpochSecond(cursor.toLong()).atZone(zone)
                val boundaryDt = local.toLocalDate().atTime(local.hour, 0).atZone(zone).plusHours(1)
                var boundary = min(right, boundaryDt.toEpochSecond().toDouble())
                if (boundary <= cursor) boundary = right
                val frac = (boundary - cursor) / duration
                val day = local.toLocalDate()
                acc(if (isDev) devDay else appDay, rec.network, day, rb * frac, tb * frac)
                if (rec.network == Network.MOBILE) {
                    val h = (if (isDev) devHourly else appHourly)
                        .getOrPut(day) { DoubleArray(24) }
                    h[local.hour] += (rb + tb) * frac
                }
                if (!isDev) {
                    val uid = rec.uid!!
                    val a = perAppPack.getOrPut(rec.network) { HashMap() }
                        .getOrPut(uid) { DoubleArray(2) }
                    a[0] += rb * frac; a[1] += tb * frac
                    if (day == today) {
                        val t = perAppToday.getOrPut(rec.network) { HashMap() }
                            .getOrPut(uid) { DoubleArray(2) }
                        t[0] += rb * frac; t[1] += tb * frac
                    }
                }
                cursor = boundary
            }
        }

        val dates = sortedSetOf<LocalDate>()
        devDay.values.forEach { dates += it.keys }
        appDay.values.forEach { dates += it.keys }
        val days = dates.map { day ->
            fun pick(net: Network): DoubleArray {
                val dev = devDay[net]?.get(day)
                if (dev != null && dev[0] + dev[1] > 0) return dev
                return appDay[net]?.get(day) ?: DoubleArray(2)
            }
            val mob = pick(Network.MOBILE)
            val wifi = pick(Network.WIFI)
            val hourly = (devHourly[day]?.takeIf { it.sum() > 0 } ?: appHourly[day])
                ?.map { it.roundToLong() }
            RawDay(
                date = day,
                mobRx = mob[0].roundToLong(), mobTx = mob[1].roundToLong(),
                wifiRx = wifi[0].roundToLong(), wifiTx = wifi[1].roundToLong(),
                hourlyMobile = hourly,
                hasData = true
            )
        }

        fun appsOf(map: HashMap<Network, HashMap<Int, DoubleArray>>, net: Network): List<AppUsage> =
            (map[net] ?: emptyMap()).entries.map { (uid, arr) ->
                val (pkg, name) = appName(uid, uidToPkg, pkgToName)
                AppUsage(uid, pkg, name, arr[0].roundToLong(), arr[1].roundToLong())
            }.filter { it.total > 0 }.sortedByDescending { it.total }

        fun totalOf(net: Network): Long? {
            val dev = devTotal[net]
            if (dev != null && dev[0] + dev[1] > 0) return (dev[0] + dev[1]).roundToLong()
            val app = appTotal[net]
            if (app != null && app[0] + app[1] > 0) return (app[0] + app[1]).roundToLong()
            return null
        }

        return RawCollect(
            source = "DUMPSYS",
            days = days,
            deviceTotalMobile = totalOf(Network.MOBILE),
            deviceTotalWifi = totalOf(Network.WIFI),
            appsPackMobile = appsOf(perAppPack, Network.MOBILE),
            appsPackWifi = appsOf(perAppPack, Network.WIFI),
            appsTodayMobile = appsOf(perAppToday, Network.MOBILE),
            appsTodayWifi = appsOf(perAppToday, Network.WIFI),
            bucketCount = buckets.size
        )
    }

    /**
     * Bucket-এর byte দিন অনুযায়ী ভাগ — conservation: segment যোগফল মূল
     * bucket-এর সমান (residual সবচেয়ে বড় segment-এ)।
     */
    fun prorateByDay(
        bucketStartMs: Long, bucketEndMs: Long, bytes: Long,
        windowStartMs: Long, windowEndMs: Long, zone: ZoneId = DHAKA
    ): List<Pair<LocalDate, Long>> {
        val left = max(bucketStartMs, windowStartMs)
        val right = min(bucketEndMs, windowEndMs)
        if (right <= left || bucketEndMs <= bucketStartMs) return emptyList()
        val totalMs = (bucketEndMs - bucketStartMs).toDouble()
        val segments = mutableListOf<Pair<LocalDate, Double>>()
        var cursor = left
        while (cursor < right) {
            val local = Instant.ofEpochMilli(cursor).atZone(zone)
            val nextDay = local.toLocalDate().plusDays(1).atStartOfDay(zone)
                .toInstant().toEpochMilli()
            val boundary = min(right, nextDay)
            val amount = bytes * (boundary - cursor) / totalMs
            segments += local.toLocalDate() to amount
            cursor = boundary
        }
        val target = (bytes * (right - left) / totalMs).roundToLong()
        val rounded = segments.map { it.first to it.second.roundToLong() }.toMutableList()
        val residual = target - rounded.sumOf { it.second }
        if (rounded.isNotEmpty() && residual != 0L) {
            val idx = rounded.indices.maxByOrNull { rounded[it].second } ?: 0
            rounded[idx] = rounded[idx].first to rounded[idx].second + residual
        }
        return rounded
    }

    /**
     * কোন দিনগুলো source থেকে query করতে হবে (v3.1 perf)।
     * নিয়ম: আজ + আগের ২ দিন সবসময়; তার আগের দিন শুধু যদি ledger-এ
     * পূর্ণ (complete + hasData) record না থাকে, অথবা record-টা দিন
     * শেষ হওয়ার আগেই লেখা হয়ে থাকে। forceFull (manual refresh /
     * প্রথম collect / migration যাচাই) হলে সব দিন — পুরনো আচরণ।
     * Ledger-ই source of truth, reconcile monotonic, device-total
     * cross-check আগের মতোই থাকে — তাই বাদ দেওয়া দিনের মান হারায় না।
     */
    fun daysToQuery(
        startDate: LocalDate,
        today: LocalDate,
        ledgerDays: Map<LocalDate, DayRecord>,
        forceFull: Boolean,
        zone: ZoneId = DHAKA
    ): List<LocalDate> {
        if (startDate.isAfter(today)) return emptyList()
        val out = mutableListOf<LocalDate>()
        var d = startDate
        var guard = 0
        while (!d.isAfter(today) && guard < 400) {
            guard++
            val keep = when {
                forceFull -> true
                !d.isBefore(today.minusDays(2)) -> true
                else -> {
                    val rec = ledgerDays[d]
                    val dayEndMs = d.plusDays(1).atStartOfDay(zone)
                        .toInstant().toEpochMilli()
                    rec == null || !rec.hasData || !rec.complete ||
                        rec.updatedAtMs < dayEndMs
                }
            }
            if (keep) out += d
            d = d.plusDays(1)
        }
        if (out.isEmpty() || out.last() != today) out += today
        return out
    }

    fun coverageOf(cfg: PackConfig, date: LocalDate, nowMs: Long, zone: ZoneId = DHAKA): Double {
        val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val left = max(dayStart, cfg.startMs)
        val right = min(dayEnd, min(nowMs, cfg.expiryMs))
        if (right <= left) return 0.0
        return ((right - left).toDouble() / 86400000.0).coerceIn(0.0, 1.0)
    }

    private fun tolOf(value: Long): Long = max(5_000_000L, (value * 0.02).roundToLong())

    /** App snapshot MAX-merge: কোনো app-এর মান কমবে না। */
    fun mergeAppsMax(old: List<AppUsage>, new: List<AppUsage>): List<AppUsage> {
        val map = HashMap<Int, AppUsage>()
        for (a in old) map[a.uid] = a
        for (a in new) {
            val o = map[a.uid]
            map[a.uid] = if (o == null) a else a.copy(
                rx = max(o.rx, a.rx), tx = max(o.tx, a.tx),
                pkg = a.pkg.ifEmpty { o.pkg }, name = a.name.ifEmpty { o.name }
            )
        }
        return map.values.filter { it.total > 0 }.sortedByDescending { it.total }
    }

    /**
     * Ledger + fresh raw → নতুন ledger। নিয়ম (V3-ENGINE §4.4):
     * কোনো দিনের মান নীরবে কমবে না; কম এলে পুরনোটা + STALE_SOURCE flag।
     * Device total ledger-এর চেয়ে বেশি হলে excess BACKFILL adjustment।
     */
    fun reconcile(
        cfg: PackConfig,
        ledger: Ledger,
        raw: RawCollect?,
        nowMs: Long,
        zone: ZoneId = DHAKA,
        noPermission: Boolean = false
    ): ReconcileResult {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val startDate = Instant.ofEpochMilli(cfg.startMs).atZone(zone).toLocalDate()
        var quality = if (noPermission) DataQuality.NO_PERMISSION else DataQuality.OK
        var note: String? = null
        val days = ledger.days.toMutableMap()
        var adjustments = ledger.adjustments

        if (raw != null) {
            for (rd in raw.days) {
                if (rd.date.isBefore(startDate) || rd.date.isAfter(today)) continue
                val old = days[rd.date]
                val isToday = rd.date == today
                if (old == null) {
                    days[rd.date] = DayRecord(
                        date = rd.date, mobRx = rd.mobRx, mobTx = rd.mobTx,
                        wifiRx = rd.wifiRx, wifiTx = rd.wifiTx,
                        source = raw.source, complete = !isToday,
                        updatedAtMs = nowMs,
                        hourlyMobile = rd.hourlyMobile ?: List(24) { 0L },
                        hasData = rd.hasData
                    )
                    continue
                }
                var tol = tolOf(old.mobile)
                if (old.source != raw.source && old.source != "NONE") tol *= 2
                val mobShrank = rd.mobile < old.mobile - tol
                val wifiShrank = rd.wifi < old.wifi - tolOf(old.wifi)
                if (mobShrank || wifiShrank) {
                    // Android history থেকে কম হিসাব — সংরক্ষিতটাই থাকবে
                    if (quality == DataQuality.OK) {
                        quality = DataQuality.STALE_SOURCE
                        note = "Android history থেকে কিছু হিসাব সরে গেছে — জমানো (ledger) হিসাব দেখানো হচ্ছে, মোট কমবে না।"
                    }
                }
                val takeMob = !mobShrank && (isToday || rd.mobile > old.mobile + tol || !old.hasData)
                val takeWifi = !wifiShrank && (isToday || rd.wifi > old.wifi + tolOf(old.wifi) || !old.hasData)
                val hourly = when {
                    rd.hourlyMobile == null -> old.hourlyMobile
                    mobShrank -> old.hourlyMobile.mapIndexed { i, v -> max(v, rd.hourlyMobile.getOrElse(i) { 0L }) }
                    rd.hourlyMobile.sum() >= old.hourlyMobile.sum() -> rd.hourlyMobile
                    else -> old.hourlyMobile
                }
                days[rd.date] = old.copy(
                    mobRx = if (takeMob) rd.mobRx else old.mobRx,
                    mobTx = if (takeMob) rd.mobTx else old.mobTx,
                    wifiRx = if (takeWifi) rd.wifiRx else old.wifiRx,
                    wifiTx = if (takeWifi) rd.wifiTx else old.wifiTx,
                    source = if (takeMob || takeWifi) {
                        if (old.source != "NONE" && old.source != raw.source) "MERGED" else raw.source
                    } else old.source,
                    complete = !isToday,
                    updatedAtMs = nowMs,
                    hourlyMobile = hourly,
                    hasData = old.hasData || rd.hasData
                )
            }

            // Cross-check: device total বনাম ledger + adjustment
            val devTotal = raw.deviceTotalMobile
            if (devTotal != null && devTotal > 0) {
                val ledgerSum = days.values.sumOf { it.mobile } + adjustments.sumOf { it.bytes }
                val tol = tolOf(max(ledgerSum, devTotal))
                when {
                    devTotal > ledgerSum + tol -> {
                        val excess = devTotal - ledgerSum
                        val existing = adjustments.firstOrNull { it.kind == "BACKFILL" }
                        adjustments = if (existing != null) {
                            adjustments.map {
                                if (it.id == existing.id) it.copy(
                                    bytes = it.bytes + excess, date = today,
                                    note = "আগের হিসাব (device total থেকে backfill)"
                                ) else it
                            }
                        } else {
                            adjustments + Adjustment(
                                id = "backfill-${cfg.packId}", date = today,
                                bytes = excess, kind = "BACKFILL",
                                note = "আগের হিসাব (device total থেকে backfill)"
                            )
                        }
                    }
                    devTotal < ledgerSum - tol -> {
                        if (quality == DataQuality.OK) {
                            quality = DataQuality.STALE_SOURCE
                            note = "Android history থেকে কিছু হিসাব সরে গেছে — জমানো (ledger) হিসাব দেখানো হচ্ছে, মোট কমবে না।"
                        }
                    }
                }
            }
        }

        // হারানো দিন শনাক্ত: pack শুরুর পরের complete দিন যার record নেই,
        // অথবা প্রথম nonzero দিনের আগের 0-দিন (তথ্য নেই বলে ধরা হবে)
        val firstNonZero = days.values.filter { it.mobile > 0 }.minOfOrNull { it.date }
        val missing = mutableListOf<LocalDate>()
        var d = startDate
        while (d.isBefore(today)) {
            val rec = days[d]
            val unknown = rec == null || !rec.hasData ||
                (rec.mobile == 0L && (firstNonZero == null || d.isBefore(firstNonZero)))
            if (unknown) missing += d
            d = d.plusDays(1)
        }
        if (missing.isNotEmpty() && quality == DataQuality.OK) {
            quality = DataQuality.PARTIAL_HISTORY
            note = "শুরুর দিকের ${Fmt.bn(missing.size.toString())} দিনের হিসাব পাওয়া যায়নি — " +
                "সেটিংস → হিসাব সংশোধনে হারানো পরিমাণ বসিয়ে মেলাতে পারো।"
        }

        val appsPackMobile = if (raw != null && raw.appsPackMobile.isNotEmpty())
            mergeAppsMax(ledger.appsPackMobile, raw.appsPackMobile) else ledger.appsPackMobile
        val appsPackWifi = if (raw != null && raw.appsPackWifi.isNotEmpty())
            mergeAppsMax(ledger.appsPackWifi, raw.appsPackWifi) else ledger.appsPackWifi
        val sameDay = ledger.appsTodayDate == today
        val appsTodayMobile = when {
            raw == null -> if (sameDay) ledger.appsTodayMobile else emptyList()
            !sameDay -> raw.appsTodayMobile
            raw.appsTodayMobile.isEmpty() -> ledger.appsTodayMobile
            else -> mergeAppsMax(ledger.appsTodayMobile, raw.appsTodayMobile)
        }
        val appsTodayWifi = when {
            raw == null -> if (sameDay) ledger.appsTodayWifi else emptyList()
            !sameDay -> raw.appsTodayWifi
            raw.appsTodayWifi.isEmpty() -> ledger.appsTodayWifi
            else -> mergeAppsMax(ledger.appsTodayWifi, raw.appsTodayWifi)
        }

        val merged = ledger.copy(
            days = days,
            adjustments = adjustments,
            appsPackMobile = appsPackMobile,
            appsPackWifi = appsPackWifi,
            appsTodayMobile = appsTodayMobile,
            appsTodayWifi = appsTodayWifi,
            appsTodayDate = today,
            createdAtMs = if (ledger.createdAtMs == 0L) nowMs else ledger.createdAtMs,
            lastCollectMs = if (raw != null) nowMs else ledger.lastCollectMs,
            cfgSnapshot = cfg
        )
        return ReconcileResult(merged, quality, note)
    }

    fun summarize(
        cfg: PackConfig,
        ledger: Ledger,
        nowMs: Long,
        zone: ZoneId = DHAKA,
        quality: DataQuality = DataQuality.OK,
        qualityNote: String? = null,
        bucketCount: Int = 0,
        source: String = "LEDGER"
    ): Summary {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val startDate = Instant.ofEpochMilli(cfg.startMs).atZone(zone).toLocalDate()
        val firstNonZero = ledger.days.values.filter { it.mobile > 0 }.minOfOrNull { it.date }

        fun known(rec: DayRecord?): Boolean {
            if (rec == null) return false
            if (!rec.hasData) return false
            if (rec.mobile == 0L && rec.date.isBefore(today) &&
                (firstNonZero == null || rec.date.isBefore(firstNonZero))) return false
            return true
        }

        val perDay = mutableListOf<DayPoint>()
        var d = startDate
        val lastDate = maxOf(today, startDate)
        while (!d.isAfter(lastDate)) {
            val rec = ledger.days[d]
            perDay += DayPoint(
                date = d,
                mobile = rec?.mobile ?: 0,
                wifi = rec?.wifi ?: 0,
                hasData = known(rec) || d == today,
                complete = d.isBefore(today),
                coverage = coverageOf(cfg, d, nowMs, zone),
                isToday = d == today
            )
            d = d.plusDays(1)
        }

        val adjTotal = ledger.adjustmentTotal
        val totalMobile = max(ledger.mobileSum + adjTotal, 0L)
        val totalWifi = ledger.days.values.sumOf { it.wifi }
        val todayRec = ledger.days[today]
        val elapsed = max((min(nowMs, cfg.expiryMs) - cfg.startMs) / 86400000.0, 0.0)

        val completePts = perDay.filter { it.complete && it.hasData && it.coverage >= 0.5 }
        val avgComplete = if (completePts.isNotEmpty()) {
            val numerator = max(completePts.sumOf { it.mobile } + adjTotal, 0L).toDouble()
            val denom = completePts.sumOf { it.coverage }
            if (denom > 0) numerator / denom else null
        } else null
        val last3 = completePts.takeLast(3)
        val avgLast3 = if (last3.isNotEmpty()) {
            val denom = last3.sumOf { it.coverage }
            if (denom > 0) last3.sumOf { it.mobile }.toDouble() / denom else null
        } else null
        val avgElapsed = if (elapsed >= 1.0) totalMobile / elapsed else null

        // সপ্তাহ তুলনা: পূর্ণ ৭ দিন বনাম আগের পূর্ণ ৭ দিন (আজ বাদ)
        fun completeSum(endOffset: Long, count: Int): Pair<Long, Boolean> {
            var sum = 0L
            var ok = true
            for (i in 0 until count) {
                val date = today.minusDays(endOffset + i)
                val pt = perDay.firstOrNull { it.date == date }
                if (pt == null || !pt.complete || !pt.hasData || pt.coverage < 0.5) ok = false
                sum += pt?.mobile ?: 0
            }
            return sum to ok
        }
        val (weekCompleteNow, nowOk) = completeSum(1, 7)
        val (weekCompletePrev, prevOk) = completeSum(8, 7)
        val weekPrevAvailable = nowOk && prevOk
        val weekChange = if (weekPrevAvailable && weekCompletePrev > 0)
            (weekCompleteNow - weekCompletePrev).toDouble() / weekCompletePrev * 100 else null
        val weekNowRolling = perDay.filter {
            !it.date.isBefore(today.minusDays(6)) && !it.date.isAfter(today)
        }.sumOf { it.mobile }

        val monthPts = perDay.filter { it.date.year == today.year && it.date.month == today.month }
        val heatDates = (6 downTo 0).map { today.minusDays(it.toLong()) }
        val heatmap = heatDates.map { date ->
            val hourly = ledger.days[date]?.hourlyMobile ?: List(24) { 0L }
            (0 until 6).map { slot -> (0 until 4).sumOf { hourly.getOrElse(slot * 4 + it) { 0L } } }
        }
        val missing = perDay.filter { it.complete && !it.hasData }.map { it.date }

        return Summary(
            totalMobile = totalMobile,
            totalWifi = totalWifi,
            rxMobile = ledger.days.values.sumOf { it.mobRx },
            txMobile = ledger.days.values.sumOf { it.mobTx },
            rxWifi = ledger.days.values.sumOf { it.wifiRx },
            txWifi = ledger.days.values.sumOf { it.wifiTx },
            todayMobile = todayRec?.mobile ?: 0,
            todayWifi = todayRec?.wifi ?: 0,
            perDay = perDay,
            appsMobile = ledger.appsPackMobile,
            appsWifi = ledger.appsPackWifi,
            appsTodayMobile = if (ledger.appsTodayDate == today) ledger.appsTodayMobile else emptyList(),
            appsTodayWifi = if (ledger.appsTodayDate == today) ledger.appsTodayWifi else emptyList(),
            unattributedMobile = max(
                ledger.mobileSum - ledger.appsPackMobile.sumOf { it.total }, 0L
            ),
            unattributedWifi = max(
                totalWifi - ledger.appsPackWifi.sumOf { it.total }, 0L
            ),
            hourlyToday = todayRec?.hourlyMobile ?: List(24) { 0L },
            heatmapDates = heatDates,
            heatmap = heatmap,
            weekNow = weekNowRolling,
            weekPrev = weekCompletePrev,
            weekPrevAvailable = weekPrevAvailable,
            weekChangePct = weekChange,
            monthMobile = monthPts.sumOf { it.mobile },
            monthWifi = monthPts.sumOf { it.wifi },
            avgComplete = avgComplete,
            avgLast3 = avgLast3,
            avgElapsed = avgElapsed,
            completeDays = completePts.size,
            elapsedDays = elapsed,
            adjustmentTotal = adjTotal,
            adjustments = ledger.adjustments,
            quality = quality,
            qualityNote = qualityNote,
            collectedAtMs = if (ledger.lastCollectMs > 0) ledger.lastCollectMs else nowMs,
            bucketCount = bucketCount,
            source = source,
            missingDays = missing
        )
    }
}

/** কেন্দ্রীয় হিসাব — UI কোথাও নিজে formula বানাবে না। */
object Calc {
    fun remaining(cfg: PackConfig, used: Long) = max(cfg.limitBytesL - used, 0L)
    fun pct(cfg: PackConfig, used: Long) =
        if (cfg.limitBytesL > 0) used.toDouble() / cfg.limitBytesL * 100 else 0.0
    fun safeDailyBudget(cfg: PackConfig, used: Long, nowMs: Long): Double {
        val daysLeft = (cfg.expiryMs - nowMs) / 86400000.0
        return if (daysLeft > 0) remaining(cfg, used).toDouble() / daysLeft else 0.0
    }
    fun costPerGb(cfg: PackConfig) = if (cfg.limitGb > 0) cfg.price / cfg.limitGb else 0.0
    fun consumedValue(cfg: PackConfig, used: Long) = costPerGb(cfg) * used / 1e9
    fun remainingValue(cfg: PackConfig, used: Long) =
        costPerGb(cfg) * remaining(cfg, used) / 1e9
}

/**
 * সংখ্যা format। Locale.US বাধ্যতামূলক — নইলে দশমিক চিহ্ন বদলে যায়।
 * digitLang: 0 = বাংলা অঙ্ক (default), 1 = English digits (setting)।
 */
object Fmt {
    @Volatile var digitLang: Int = 0
    private val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
    fun bn(s: String): String {
        if (digitLang == 1) return s
        return buildString {
            for (c in s) append(if (c in '0'..'9') bnDigits[c - '0'] else c)
        }
    }
    /**
     * হাতে লেখা fixed-point format (v3.1: String.format-এর pattern parse
     * গরম পথে ধীর ছিল)। Rounding String.format-এর মতোই half-up,
     * দশমিক চিহ্ন সবসময় '.'। বড়/অস্বাভাবিক মানে BigDecimal fallback।
     */
    private fun fixed(v: Double, digits: Int): String {
        if (!v.isFinite()) return bn(v.toString())
        val factor = when (digits) {
            0 -> 1.0; 1 -> 10.0; 2 -> 100.0
            else -> Math.pow(10.0, digits.toDouble())
        }
        val scaled = kotlin.math.abs(v) * factor
        if (scaled >= 9.0e15) {
            return bn(
                java.math.BigDecimal.valueOf(v)
                    .setScale(digits, java.math.RoundingMode.HALF_UP)
                    .toPlainString()
            )
        }
        val rounded = kotlin.math.floor(scaled + 0.5).toLong()
        val sign = if (v < 0) "-" else ""
        if (digits == 0) return bn(sign + rounded.toString())
        val f = factor.toLong()
        val intPart = rounded / f
        val fracPart = (rounded % f).toString().padStart(digits, '0')
        return bn("$sign$intPart.$fracPart")
    }
    fun bytes(b: Long): String = bytes(b.toDouble())
    fun bytes(b: Double): String = when {
        b >= 1e9 -> fixed(b / 1e9, 2) + " GB"
        b >= 1e6 -> fixed(b / 1e6, 0) + " MB"
        b >= 1e3 -> fixed(b / 1e3, 0) + " KB"
        else -> fixed(b, 0) + " B"
    }
    fun gb(b: Long): String = bytes(b)
    fun gb(b: Double): String = bytes(b)
    fun pct(p: Double): String = fixed(p, 1) + "%"
    fun num(v: Double, digits: Int = 2): String = fixed(v, digits)
    fun int(v: Int): String = bn(v.toString())
    fun long(v: Long): String = bn(v.toString())
}
