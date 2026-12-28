package com.primemonir.datatracker

import androidx.compose.runtime.Immutable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

/**
 * Pack plan math (pure) — V3-ENGINE §6।
 * কঠোর নিয়ম: আজকের খরচ নিরাপদ বাজেট ছাড়ালে status কখনো SAFE/WATCH নয়।
 */

enum class PaceStatus { EXPIRED, EXHAUSTED, DANGER, OVER, WATCH, SAFE, UNKNOWN }

@Immutable
data class PlanResult(
    val remaining: Long = 0,
    val overage: Long = 0,
    val pctUsed: Double = 0.0,
    val daysLeftExact: Double = 0.0,
    val daysLeftCal: Int = 0,
    val elapsedExact: Double = 0.0,
    val safePerDay: Double = 0.0,
    val todayUsed: Long = 0,
    val todayPctOfBudget: Double? = null,
    val avgComplete: Double? = null,
    val avgLast3: Double? = null,
    val projectedToday: Double? = null,
    val ratioAvg: Double? = null,
    val ratioToday: Double? = null,
    val ratio: Double? = null,
    val status: PaceStatus = PaceStatus.UNKNOWN,
    val rateProj: Double? = null,
    val rateOptimistic: Double? = null,
    val ratePessimistic: Double? = null,
    val exhaustEarliestMs: Long? = null,
    val exhaustLatestMs: Long? = null,
    val projectedSurplus: Double? = null,
    val cutPerDay: Double = 0.0,
    val cutPct: Double = 0.0,
    val confidence: String = "পর্যাপ্ত তথ্য নেই",
    val confidenceLevel: Int = 0,
    val willLastToExpiry: Boolean = false,
    val notStarted: Boolean = false
)

object Plan {
    fun compute(
        cfg: PackConfig,
        s: Summary,
        nowMs: Long,
        zone: ZoneId = DHAKA
    ): PlanResult {
        val used = s.totalMobile
        val limit = cfg.limitBytesL
        val remaining = max(limit - used, 0L)
        val overage = max(used - limit, 0L)
        val pctUsed = if (limit > 0) used.toDouble() / limit * 100 else 0.0
        val daysLeftExact = max((cfg.expiryMs - nowMs) / 86400000.0, 0.0)
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val expiryDate = Instant.ofEpochMilli(cfg.expiryMs).atZone(zone).toLocalDate()
        val daysLeftCal = max(
            java.time.temporal.ChronoUnit.DAYS.between(today, expiryDate).toInt() + 1, 0
        )
        val elapsedExact = max((min(nowMs, cfg.expiryMs) - cfg.startMs) / 86400000.0, 0.0)
        val notStarted = nowMs < cfg.startMs
        val totalDurationDays = max((cfg.expiryMs - cfg.startMs) / 86400000.0, 0.0)
        val safePerDay = when {
            notStarted && totalDurationDays > 0 -> limit.toDouble() / totalDurationDays
            daysLeftExact > 0 -> remaining.toDouble() / daysLeftExact
            else -> 0.0
        }

        val todayCoverage = Engine.coverageOf(cfg, today, nowMs, zone)
        val projectedToday = if (todayCoverage >= 0.25 && !notStarted)
            s.todayMobile / max(todayCoverage, 0.0001) else null

        val ratioAvg = if (s.avgComplete != null && safePerDay > 0)
            s.avgComplete / safePerDay else null
        val ratioToday = when {
            safePerDay <= 0 -> null
            projectedToday != null -> projectedToday / safePerDay
            todayCoverage >= 0.75 -> s.todayMobile / safePerDay
            else -> null
        }
        val ratio = listOfNotNull(ratioAvg, ratioToday).maxOrNull()

        val status = when {
            nowMs >= cfg.expiryMs -> PaceStatus.EXPIRED
            notStarted -> PaceStatus.UNKNOWN
            used >= limit && limit > 0 -> PaceStatus.EXHAUSTED
            safePerDay > 0 && s.todayMobile > 1.5 * safePerDay -> PaceStatus.DANGER
            ratio != null && ratio > 1.25 -> PaceStatus.DANGER
            safePerDay > 0 && s.todayMobile > safePerDay -> PaceStatus.OVER
            ratio != null && ratio > 1.0 -> PaceStatus.OVER
            ratio == null -> PaceStatus.UNKNOWN
            ratio > 0.85 -> PaceStatus.WATCH
            else -> PaceStatus.SAFE
        }

        // Weighted projection: শেষ ৩ দিন 0.5, পূর্ণ গড় 0.3, আজকের গতি 0.2
        val parts = listOfNotNull(
            s.avgLast3?.let { it to 0.5 },
            s.avgComplete?.let { it to 0.3 },
            projectedToday?.let { it to 0.2 }
        ).filter { it.first > 0 }
        val rateProj = if (parts.isEmpty()) null else {
            val w = parts.sumOf { it.second }
            parts.sumOf { it.first * it.second } / w
        }
        val rateOptimistic = s.avgComplete?.takeIf { it > 0 } ?: rateProj
        val ratePessimistic = listOfNotNull(s.avgLast3, projectedToday)
            .filter { it > 0 }.maxOrNull() ?: rateProj

        fun exhaustMs(rate: Double?): Long? =
            if (rate != null && rate > 0 && remaining > 0)
                nowMs + (remaining / rate * 86400000.0).toLong() else null
        val exhaustEarliest = exhaustMs(ratePessimistic)
        val exhaustLatest = exhaustMs(rateOptimistic)
        val projectedSurplus = rateProj?.let { remaining - it * daysLeftExact }
        val willLast = rateProj != null && projectedSurplus != null && projectedSurplus >= 0
        val cutPerDay = if (rateProj != null) max(rateProj - safePerDay, 0.0) else 0.0
        val cutPct = if (rateProj != null && rateProj > 0) cutPerDay / rateProj * 100 else 0.0

        var confLevel = when {
            s.completeDays >= 7 -> 3
            s.completeDays >= 3 -> 2
            s.completeDays >= 1 -> 1
            else -> 0
        }
        if (s.quality != DataQuality.OK && confLevel > 0) confLevel--
        if (used > 0 && kotlin.math.abs(s.adjustmentTotal) > used * 0.10 && confLevel > 0) confLevel--
        val confidence = when (confLevel) {
            3 -> "উচ্চ"; 2 -> "মাঝারি"; 1 -> "কম"; else -> "পর্যাপ্ত তথ্য নেই"
        }

        return PlanResult(
            remaining = remaining,
            overage = overage,
            pctUsed = pctUsed,
            daysLeftExact = daysLeftExact,
            daysLeftCal = daysLeftCal,
            elapsedExact = elapsedExact,
            safePerDay = safePerDay,
            todayUsed = s.todayMobile,
            todayPctOfBudget = if (safePerDay > 0) s.todayMobile / safePerDay * 100 else null,
            avgComplete = s.avgComplete,
            avgLast3 = s.avgLast3,
            projectedToday = projectedToday,
            ratioAvg = ratioAvg,
            ratioToday = ratioToday,
            ratio = ratio,
            status = status,
            rateProj = rateProj,
            rateOptimistic = rateOptimistic,
            ratePessimistic = ratePessimistic,
            exhaustEarliestMs = exhaustEarliest,
            exhaustLatestMs = exhaustLatest,
            projectedSurplus = projectedSurplus,
            cutPerDay = cutPerDay,
            cutPct = cutPct,
            confidence = confidence,
            confidenceLevel = confLevel,
            willLastToExpiry = willLast,
            notStarted = notStarted
        )
    }

    /**
     * Smart insight — আজ বনাম বাজেট সবার আগে। আজ বাজেট ছাড়ালে
     * কখনো "নিরাপদ" বলা হবে না (v2 বাগের সরাসরি fix)।
     */
    fun insightText(cfg: PackConfig, s: Summary, p: PlanResult): String {
        val todayStr = Fmt.bytes(s.todayMobile)
        val budgetStr = Fmt.bytes(p.safePerDay)
        return when (p.status) {
            PaceStatus.EXPIRED ->
                "Pack-এর মেয়াদ শেষ। মোট খরচ ${Fmt.bytes(s.totalMobile)}, বাকি ছিল ${Fmt.bytes(p.remaining)}। নতুন pack শুরু করো।"
            PaceStatus.EXHAUSTED ->
                "FUP সীমা পার — speed কমে যাবে। সীমার চেয়ে ${Fmt.bytes(p.overage)} বেশি খরচ হয়েছে।"
            PaceStatus.DANGER -> {
                val pct = p.todayPctOfBudget?.let { Fmt.pct(it) } ?: ""
                "আজই বাজেটের $pct খরচ হয়ে গেছে (আজ $todayStr, নিরাপদ বাজেট $budgetStr/দিন)। " +
                    "এই গতিতে pack মেয়াদের আগেই শেষ হবে — আজ বাকি সময়টা সাবধানে চলো।"
            }
            PaceStatus.OVER ->
                if (p.safePerDay > 0 && s.todayMobile > p.safePerDay)
                    "আজকের খরচ ($todayStr) নিরাপদ বাজেট ($budgetStr/দিন) ছাড়িয়ে গেছে। " +
                        "কাল থেকে একটু কমালে মেয়াদ পর্যন্ত টানবে।"
                else
                    "গড় খরচ নিরাপদ বাজেটের বেশি (গড় ${Fmt.bytes(p.avgComplete ?: 0.0)}/দিন, বাজেট $budgetStr/দিন)। " +
                        "এই গতিতে pack মেয়াদের আগেই শেষ হতে পারে।"
            PaceStatus.WATCH ->
                "বাজেটের কাছাকাছি চলছো — আজ $todayStr, নিরাপদ বাজেট $budgetStr/দিন। একটু সাবধানে থাকলেই মেয়াদ পর্যন্ত চলবে।"
            PaceStatus.SAFE ->
                "গতি নিরাপদ বাজেটের মধ্যে — আজ $todayStr, নিরাপদ বাজেট $budgetStr/দিন। এভাবে চললে মেয়াদ পর্যন্ত চলবে।"
            PaceStatus.UNKNOWN ->
                if (p.notStarted)
                    "Pack এখনো শুরু হয়নি। শুরু হলে নিরাপদ বাজেট হবে $budgetStr/দিন।"
                else
                    "হিসাব জমছে — আজ খরচ $todayStr, নিরাপদ বাজেট $budgetStr/দিনের মধ্যে থাকো। " +
                        "একটা পূর্ণ দিন গেলেই গড় ও পূর্বাভাস আসবে।"
        }
    }

    fun statusLabel(status: PaceStatus): String = when (status) {
        PaceStatus.EXPIRED -> "মেয়াদ শেষ"
        PaceStatus.EXHAUSTED -> "FUP সীমা পার"
        PaceStatus.DANGER -> "গতি অনেক বেশি"
        PaceStatus.OVER -> "বাজেট ছাড়িয়েছে"
        PaceStatus.WATCH -> "বাজেটের কাছাকাছি"
        PaceStatus.SAFE -> "নিরাপদ গতিতে"
        PaceStatus.UNKNOWN -> "হিসাব জমছে"
    }
}

data class AppInsight(
    val app: AppUsage,
    val dailyRate: Double,
    val gainHalfDays: Double,
    val gainFullDays: Double
)

object Insights {
    /** কোন app কমালে কতদিন বাড়বে (V3-ENGINE §6.6) */
    fun appInsights(
        apps: List<AppUsage>,
        p: PlanResult,
        elapsedDays: Double
    ): List<AppInsight> {
        val rate = p.rateProj ?: return emptyList()
        if (rate <= 0 || p.remaining <= 0) return emptyList()
        val denom = max(elapsedDays, 1.0)
        fun effectiveDays(r: Double): Double =
            if (r <= 0) p.daysLeftExact else min(p.remaining / r, p.daysLeftExact)
        val base = effectiveDays(rate)
        return apps
            .filter { it.uid >= 10000 }
            .map { app ->
                val daily = app.total / denom
                AppInsight(
                    app = app,
                    dailyRate = daily,
                    gainHalfDays = effectiveDays(rate - 0.5 * daily) - base,
                    gainFullDays = effectiveDays(rate - daily) - base
                )
            }
            .filter { it.dailyRate >= 50_000_000.0 && it.gainHalfDays >= 0.5 }
            .sortedByDescending { it.gainHalfDays }
            .take(3)
    }
}

/** Alert সিদ্ধান্ত (pure) — পাঠানো Store-এর কাজ। V3-ENGINE §7.1 */
data class AlertDecision(
    val key: String,
    val type: String,
    val priority: Int,      // বড় = বেশি গুরুতর
    val title: String,
    val body: String,
    val notifId: Int
)

object Alerts {
    fun decide(
        cfg: PackConfig,
        s: Summary,
        p: PlanResult,
        flags: Set<String>,
        nowMs: Long,
        zone: ZoneId = DHAKA,
        lastSuccessMs: Long = 0L
    ): List<AlertDecision> {
        val today: LocalDate = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val out = mutableListOf<AlertDecision>()
        fun add(type: String, scope: String, priority: Int, title: String, body: String, notifId: Int) {
            val key = "alert:${cfg.packId}:$type:$scope"
            if (key !in flags) out += AlertDecision(key, type, priority, title, body, notifId)
        }
        val usedGb = s.totalMobile / 1e9
        if (usedGb >= cfg.limitGb) add(
            "limit", "once", 100, "Data শেষের পথে",
            "${cfg.packName}: ${Fmt.bytes(s.totalMobile)} খরচ — FUP সীমা পার। Speed কমে যাবে।", 1001
        )
        if (usedGb >= cfg.dangerGb) add(
            "danger", "once", 90, "জরুরি সতর্কতা",
            "${cfg.packName}: ${Fmt.bytes(s.totalMobile)} খরচ, বাকি ${Fmt.bytes(p.remaining)}।", 1001
        )
        if (usedGb >= cfg.warnGb) add(
            "warn", "once", 60, "Data সতর্কতা",
            "${cfg.packName}: ${Fmt.bytes(s.totalMobile)} খরচ, বাকি ${Fmt.bytes(p.remaining)}।", 1003
        )
        if (p.safePerDay > 0 && !p.notStarted && p.status != PaceStatus.EXPIRED) {
            val todayStr = today.toString()
            if (s.todayMobile >= 1.5 * p.safePerDay) add(
                "today150", todayStr, 85, "আজ বাজেটের দেড় গুণ খরচ",
                "আজ ${Fmt.bytes(s.todayMobile)} খরচ, নিরাপদ বাজেট ${Fmt.bytes(p.safePerDay)}/দিন। বাকি ${Fmt.bytes(p.remaining)}।", 1002
            )
            if (s.todayMobile >= p.safePerDay) add(
                "today100", todayStr, 80, "আজকের বাজেট শেষ",
                "আজ ${Fmt.bytes(s.todayMobile)} খরচ — নিরাপদ বাজেট ${Fmt.bytes(p.safePerDay)} পার। বাকি ${Fmt.bytes(p.remaining)}।", 1002
            )
            if (s.todayMobile >= 0.8 * p.safePerDay) add(
                "today80", todayStr, 50, "আজকের বাজেটের ৮০% শেষ",
                "আজ ${Fmt.bytes(s.todayMobile)} খরচ, নিরাপদ বাজেট ${Fmt.bytes(p.safePerDay)}/দিন।", 1002
            )
            if (p.status == PaceStatus.DANGER) add(
                "pace", todayStr, 70, "গতি অনেক বেশি",
                "এই গতিতে pack মেয়াদের আগেই শেষ হবে। দিনে ${Fmt.bytes(p.cutPerDay)} কমাতে হবে।", 1002
            )
            val exhaust = p.exhaustEarliestMs
            if (exhaust != null && p.confidenceLevel >= 1 &&
                exhaust < cfg.expiryMs - 3L * 86400000L && !p.willLastToExpiry
            ) add(
                "early", todayStr, 40, "Pack আগেই শেষ হতে পারে",
                "বর্তমান গতিতে মেয়াদের আগেই data শেষ হবে। বাকি ${Fmt.bytes(p.remaining)}, নিরাপদ বাজেট ${Fmt.bytes(p.safePerDay)}/দিন।", 1003
            )
        }
        if (lastSuccessMs > 0 && nowMs - lastSuccessMs > 12L * 3600_000L) add(
            "stale", today.toString(), 20, "হিসাব পুরনো হয়ে গেছে",
            "১২ ঘণ্টার বেশি সময় ধরে নতুন হিসাব আসেনি। App খুলে update করো।", 1003
        )
        if (s.quality == DataQuality.STALE_SOURCE || s.quality == DataQuality.PARTIAL_HISTORY) add(
            "discrepancy", "once", 30, "হিসাবে গরমিল ধরা পড়েছে",
            s.qualityNote ?: "Android history থেকে কিছু হিসাব সরে গেছে — জমানো হিসাব দেখানো হচ্ছে।", 1003
        )
        val msToExpiry = cfg.expiryMs - nowMs
        if (msToExpiry in 1..(2L * 86400000L) && cfg.limitBytesL > 0 &&
            p.remaining > cfg.limitBytesL * 0.20
        ) add(
            "expirysoon", "once", 25, "মেয়াদ শেষের পথে, data বাকি",
            "আর ${Fmt.num(msToExpiry / 86400000.0, 1)} দিনে মেয়াদ শেষ, অথচ বাকি ${Fmt.bytes(p.remaining)}।", 1003
        )
        return out.sortedByDescending { it.priority }
    }
}

/** V4 P4: anomaly — baseline (পূর্ণ দিনের median) থাকলেই, নইলে null (fake নয়) */
data class Anomaly(val date: LocalDate, val bytes: Long, val baselineMedian: Double, val ratio: Double)

object V4Insights {
    fun anomalies(s: Summary): List<Anomaly> {
        val complete = s.perDay.filter { it.complete && it.hasData && it.coverage >= 0.5 }
        if (complete.size < 5) return emptyList()
        val sorted = complete.map { it.mobile }.sorted()
        val median = if (sorted.size % 2 == 1) sorted[sorted.size / 2].toDouble()
            else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
        if (median <= 0) return emptyList()
        return complete.filter { it.mobile > median * 2.5 && it.mobile - median > 200_000_000L }
            .map { Anomaly(it.date, it.mobile, median, it.mobile / median) }
    }

    /** Forecast confidence-এর ভিত্তি এক লাইনে — সংখ্যা লুকানো নয় */
    fun forecastBasis(s: Summary, p: PlanResult): String? {
        if (p.rateProj == null || s.completeDays < 1) return null
        return "শেষ ${Fmt.bn(s.completeDays.toString())} পূর্ণ দিনের গড় ${Fmt.bytes(p.rateProj)}/দিন ধরে · আস্থা ${p.confidence}"
    }

    fun insightLines(cfg: PackConfig, s: Summary, p: PlanResult): List<String> {
        val out = mutableListOf<String>()
        out += Plan.insightText(cfg, s, p)
        forecastBasis(s, p)?.let { out += it }
        anomalies(s).lastOrNull()?.let {
            out += "${Fmt.bn(it.date.dayOfMonth.toString())} তারিখে খরচ ছিল ${Fmt.bytes(it.bytes)} — স্বাভাবিক দিনের প্রায় ${Fmt.num(it.ratio, 1)} গুণ।"
        }
        val top = s.appsTodayMobile.firstOrNull()
        if (top != null && s.todayMobile > 0 && top.total > s.todayMobile * 0.4) {
            out += "আজকের খরচের বড় অংশ ${top.name} (${Fmt.bytes(top.total)})।"
        }
        return out
    }
}
