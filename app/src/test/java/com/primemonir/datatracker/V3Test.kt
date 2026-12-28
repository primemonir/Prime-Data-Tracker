package com.primemonir.datatracker

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * v3 regression test — মূল বাগ: 27 Dec মোট 3.71GB → 28 Dec মোট 2.46GB
 * (শুধু আজ), গড় 1.24, "নিরাপদ" — এটা আর কখনো হবে না।
 */
class V3Test {
    private val cfg = PackConfig()
    private val zone = ZoneId.of("Asia/Dhaka")

    private fun ms(date: LocalDate, hour: Int = 12): Long =
        date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun rawDay(date: LocalDate, mobileGb: Double, wifiGb: Double = 0.0) = RawDay(
        date = date,
        mobRx = (mobileGb * 0.9e9).toLong(), mobTx = (mobileGb * 0.1e9).toLong(),
        wifiRx = (wifiGb * 0.9e9).toLong(), wifiTx = (wifiGb * 0.1e9).toLong(),
        hasData = true
    )

    @Test fun ledgerNeverShrinks() {
        val d26 = LocalDate.of(2026, 12, 26)
        val d27 = LocalDate.of(2026, 12, 27)
        val d28 = LocalDate.of(2026, 12, 28)
        // 27 Dec সন্ধ্যা: মোট 3.71GB ledger-এ জমল
        var ledger = Ledger(cfg.packId, cfgSnapshot = cfg)
        val raw1 = RawCollect(
            source = "NETSTATS",
            days = listOf(rawDay(d26, 0.71), rawDay(d27, 3.0)),
            deviceTotalMobile = 3_710_000_000L
        )
        ledger = Engine.reconcile(cfg, ledger, raw1, ms(d27, 21), zone).ledger
        var summary = Engine.summarize(cfg, ledger, ms(d27, 21), zone)
        assertEquals(3.71e9, summary.totalMobile.toDouble(), 1e7)

        // 28 Dec: Android history থেকে 26–27 সরে গেছে, শুধু আজ 2.46GB আসে
        val raw2 = RawCollect(
            source = "NETSTATS",
            days = listOf(
                RawDay(d26, 0, 0, 0, 0, hasData = false),
                RawDay(d27, 0, 0, 0, 0, hasData = false),
                rawDay(d28, 2.46)
            ),
            deviceTotalMobile = 2_460_000_000L
        )
        val result = Engine.reconcile(cfg, ledger, raw2, ms(d28, 21), zone)
        ledger = result.ledger
        summary = Engine.summarize(
            cfg, ledger, ms(d28, 21), zone,
            quality = result.quality, qualityNote = result.note
        )
        // মোট কমবে না: 3.71 + 2.46 = 6.17GB
        assertEquals(6.17e9, summary.totalMobile.toDouble(), 1e7)
        assertEquals(DataQuality.STALE_SOURCE, result.quality)
        assertNotNull(result.note)
        // গড় পূর্ণ দিন (27 Dec) ভিত্তিক — 1.24-এর মতো ভুল নয়
        assertNotNull(summary.avgComplete)
        assertTrue(summary.avgComplete!! > 2.9e9)
    }

    @Test fun todayOverBudgetNeverSafe() {
        // §6.8 worked example: used 6.17, আজ 2.46, বাজেট ~1.57
        val d27 = LocalDate.of(2026, 12, 27)
        val d28 = LocalDate.of(2026, 12, 28)
        val ledger = Ledger(
            cfg.packId,
            days = mapOf(
                d27 to DayRecord(d27, mobRx = 3_339_000_000, mobTx = 371_000_000,
                    source = "NETSTATS", complete = true),
                d28 to DayRecord(d28, mobRx = 2_214_000_000, mobTx = 246_000_000,
                    source = "NETSTATS", complete = false)
            ),
            cfgSnapshot = cfg
        )
        val now = ms(d28, 21)
        val summary = Engine.summarize(cfg, ledger, now, zone)
        val plan = Plan.compute(cfg, summary, now, zone)
        assertEquals(6.17e9, summary.totalMobile.toDouble(), 1e7)
        assertTrue(plan.safePerDay in 1.4e9..1.7e9)
        assertEquals(PaceStatus.DANGER, plan.status)
        val insight = Plan.insightText(cfg, summary, plan)
        assertFalse(insight.contains("নিরাপদ বাজেটের মধ্যে"))
        assertTrue(insight.contains("বাজেটের"))
        // Projection মেয়াদের আগে
        assertNotNull(plan.exhaustEarliestMs)
        assertTrue(plan.exhaustEarliestMs!! < cfg.expiryMs)
        assertFalse(plan.willLastToExpiry)
    }

    @Test fun reconcileBackfillGap() {
        val d27 = LocalDate.of(2026, 12, 27)
        val d28 = LocalDate.of(2026, 12, 28)
        var ledger = Ledger(cfg.packId, cfgSnapshot = cfg)
        // ledger-এ শুধু আজ 1GB, কিন্তু device total 4GB (আগের দিন collect মিস)
        val raw = RawCollect(
            source = "NETSTATS",
            days = listOf(rawDay(d28, 1.0)),
            deviceTotalMobile = 4_000_000_000L
        )
        ledger = Engine.reconcile(cfg, ledger, raw, ms(d28, 20), zone).ledger
        val summary = Engine.summarize(cfg, ledger, ms(d28, 20), zone)
        assertEquals(4.0e9, summary.totalMobile.toDouble(), 1e7)
        assertEquals(1, ledger.adjustments.count { it.kind == "BACKFILL" })
        // daily chart-এ backfill ঢুকবে না
        val todayPoint = summary.perDay.first { it.date == d28 }
        assertEquals(1.0e9, todayPoint.mobile.toDouble(), 1e7)
        // আবার একই collect-এ backfill দ্বিগুণ হবে না
        ledger = Engine.reconcile(cfg, ledger, raw, ms(d28, 21), zone).ledger
        val summary2 = Engine.summarize(cfg, ledger, ms(d28, 21), zone)
        assertEquals(4.0e9, summary2.totalMobile.toDouble(), 1e7)
        assertEquals(1, ledger.adjustments.count { it.kind == "BACKFILL" })
    }

    @Test fun avgCompleteExcludesPartialFirstDay() {
        val d26 = LocalDate.of(2026, 12, 26) // coverage 0.096
        val d27 = LocalDate.of(2026, 12, 27)
        val d28 = LocalDate.of(2026, 12, 28)
        val ledger = Ledger(
            cfg.packId,
            days = mapOf(
                d26 to DayRecord(d26, mobRx = 900_000_000, mobTx = 100_000_000,
                    complete = true),
                d27 to DayRecord(d27, mobRx = 1_800_000_000, mobTx = 200_000_000,
                    complete = true),
                d28 to DayRecord(d28, mobRx = 450_000_000, mobTx = 50_000_000,
                    complete = false)
            ),
            cfgSnapshot = cfg
        )
        val summary = Engine.summarize(cfg, ledger, ms(d28, 12), zone)
        // গড় শুধু 27 Dec (2GB) — 26-এর আংশিক সন্ধ্যা ঢুকবে না
        assertEquals(2.0e9, summary.avgComplete!!, 1e7)
        assertEquals(1, summary.completeDays)
    }

    @Test fun projectionWeightedRange() {
        // শেষ দিনগুলো ভারী হলে pessimistic তারিখ optimistic-এর আগে
        val start = LocalDate.of(2026, 12, 27)
        val days = (0 until 6).associate { i ->
            val date = start.plusDays(i.toLong())
            val gb = if (i < 3) 1.0 else 3.0
            date to DayRecord(
                date, mobRx = (gb * 0.9e9).toLong(), mobTx = (gb * 0.1e9).toLong(),
                complete = i < 5
            )
        }
        val ledger = Ledger(cfg.packId, days = days, cfgSnapshot = cfg)
        val now = ms(start.plusDays(5), 18)
        val summary = Engine.summarize(cfg, ledger, now, zone)
        val plan = Plan.compute(cfg, summary, now, zone)
        assertNotNull(plan.rateProj)
        assertTrue(plan.ratePessimistic!! > plan.rateOptimistic!!)
        assertTrue(plan.exhaustEarliestMs!! < plan.exhaustLatestMs!!)
        assertTrue(plan.confidenceLevel >= 1)
    }

    @Test fun projectionRateZero() {
        val ledger = Ledger(cfg.packId, cfgSnapshot = cfg)
        val now = cfg.startMs + 3600_000
        val summary = Engine.summarize(cfg, ledger, now, zone)
        val plan = Plan.compute(cfg, summary, now, zone)
        assertNull(plan.rateProj)
        assertEquals(PaceStatus.UNKNOWN, plan.status)
        assertTrue(plan.safePerDay > 0)
    }

    @Test fun appInsightDaysGained() {
        val apps = listOf(
            AppUsage(10123, "com.example.big", "BigApp", 9_000_000_000, 1_000_000_000),
            AppUsage(10124, "com.example.small", "SmallApp", 90_000_000, 10_000_000),
            AppUsage(-5, "", "Hotspot (tethering)", 5_000_000_000, 0)
        )
        val plan = PlanResult(
            remaining = 20_000_000_000, daysLeftExact = 20.0,
            rateProj = 2.0e9, safePerDay = 1.0e9
        )
        val insights = Insights.appInsights(apps, plan, elapsedDays = 10.0)
        // BigApp: দৈনিক 1GB, অর্ধেক কমালে rate 1.5GB → 10 দিন থেকে 13.3 দিন
        assertEquals(1, insights.size)
        assertEquals("BigApp", insights[0].app.name)
        assertEquals(3.33, insights[0].gainHalfDays, 0.1)
        assertTrue(insights[0].gainFullDays > insights[0].gainHalfDays)
    }

    @Test fun weekCompareCompleteOnly() {
        val start = LocalDate.of(2026, 12, 27)
        // 14 পূর্ণ দিন + আজ আংশিক ভারী দিন
        val days = (0 until 15).associate { i ->
            val date = start.plusDays(i.toLong())
            val gb = when {
                i < 7 -> 1.0        // আগের সপ্তাহ
                i < 14 -> 2.0       // শেষ সপ্তাহ
                else -> 9.0         // আজ (আংশিক) — তুলনায় ঢুকবে না
            }
            date to DayRecord(
                date, mobRx = (gb * 0.9e9).toLong(), mobTx = (gb * 0.1e9).toLong(),
                complete = i < 14
            )
        }
        val ledger = Ledger(cfg.packId, days = days, cfgSnapshot = cfg)
        val now = ms(start.plusDays(14), 12)
        val summary = Engine.summarize(cfg, ledger, now, zone)
        assertTrue(summary.weekPrevAvailable)
        assertEquals(7.0e9, summary.weekPrev.toDouble(), 1e7)
        assertEquals(100.0, summary.weekChangePct!!, 0.1)
    }

    @Test fun weekCompareUnavailableWhenShort() {
        val d27 = LocalDate.of(2026, 12, 27)
        val ledger = Ledger(
            cfg.packId,
            days = mapOf(d27 to DayRecord(d27, mobRx = 900_000_000, mobTx = 100_000_000,
                complete = true)),
            cfgSnapshot = cfg
        )
        val summary = Engine.summarize(cfg, ledger, ms(d27.plusDays(1), 12), zone)
        assertFalse(summary.weekPrevAvailable)
        assertNull(summary.weekChangePct)
    }

    @Test fun uidSpecialBuckets() {
        assertEquals("Hotspot (tethering)", Engine.specialUidName(-5))
        assertEquals("মুছে ফেলা app", Engine.specialUidName(-4))
        assertEquals("VPN (system)", Engine.specialUidName(1016))
        val (pkg, name) = Engine.appName(-5, { "" }, { "" })
        assertEquals("", pkg)
        assertEquals("Hotspot (tethering)", name)
        // unattributed কখনো ঋণাত্মক নয়
        val d27 = LocalDate.of(2026, 12, 27)
        val ledger = Ledger(
            cfg.packId,
            days = mapOf(d27 to DayRecord(d27, mobRx = 100_000_000, mobTx = 0,
                complete = true)),
            appsPackMobile = listOf(
                AppUsage(10123, "com.x", "X", 500_000_000, 0)
            ),
            cfgSnapshot = cfg
        )
        val summary = Engine.summarize(cfg, ledger, ms(d27.plusDays(1), 12), zone)
        assertEquals(0L, summary.unattributedMobile)
    }

    @Test fun exportRoundTrip() {
        val d27 = LocalDate.of(2026, 12, 27)
        val ledger = Ledger(
            cfg.packId,
            days = mapOf(
                d27 to DayRecord(
                    d27, mobRx = 900_000_000, mobTx = 100_000_000,
                    wifiRx = 500_000_000, wifiTx = 50_000_000,
                    source = "NETSTATS", complete = true,
                    hourlyMobile = List(24) { it * 1_000_000L }
                )
            ),
            adjustments = listOf(
                Adjustment("adj-1", d27, 3_710_000_000, "MANUAL", "হারানো, হিসাব \"test\"")
            ),
            appsPackMobile = listOf(
                AppUsage(10123, "com.example", "App, With Comma", 800_000_000, 100_000_000)
            ),
            cfgSnapshot = cfg
        )
        val json = Export.toJson(cfg, ledger, 123456789L)
        val parsed = Export.parseJson(json)
        assertTrue(parsed.isSuccess)
        val back = parsed.getOrThrow()
        assertEquals(cfg.packId, back.cfg.packId)
        assertEquals(ledger.days[d27]!!.mobile, back.ledger.days[d27]!!.mobile)
        assertEquals(ledger.days[d27]!!.wifi, back.ledger.days[d27]!!.wifi)
        assertEquals(ledger.adjustments[0].bytes, back.ledger.adjustments[0].bytes)
        assertEquals("App, With Comma", back.ledger.appsPackMobile[0].name)
        // CSV quoting
        val csvApps = Export.toCsvApps(ledger)
        assertTrue(csvApps.contains("\"App, With Comma\""))
        val csvDays = Export.toCsvDays(ledger)
        assertTrue(csvDays.contains("2026-12-27,900000000,100000000,1000000000"))
        // ভুল JSON crash নয়
        assertTrue(Export.parseJson("{ভুল").isFailure)
        assertTrue(Export.parseJson("{}").isFailure)
    }

    @Test fun ledgerFormatRoundTrip() {
        val d27 = LocalDate.of(2026, 12, 27)
        val ledger = Ledger(
            cfg.packId,
            days = mapOf(
                d27 to DayRecord(
                    d27, mobRx = 900_000_000, mobTx = 100_000_000,
                    wifiRx = 1, wifiTx = 2, source = "MERGED", complete = true,
                    updatedAtMs = 999L, hasData = true,
                    hourlyMobile = List(24) { it.toLong() }
                )
            ),
            adjustments = listOf(
                Adjustment("adj-1", d27, -500_000_000, "MANUAL", "note")
            ),
            appsPackMobile = listOf(AppUsage(10123, "com.x", "X App", 10, 20)),
            appsTodayDate = d27,
            createdAtMs = 111L, lastCollectMs = 222L,
            cfgSnapshot = cfg
        )
        val text = LedgerFormat.serialize(ledger)
        val back = LedgerFormat.parse(text)
        assertNotNull(back)
        assertEquals(ledger.packId, back!!.packId)
        assertEquals(ledger.days[d27], back.days[d27])
        assertEquals(ledger.adjustments, back.adjustments)
        assertEquals(ledger.appsPackMobile, back.appsPackMobile)
        assertEquals(cfg, back.cfgSnapshot)
        // corrupt line crash নয়
        val corrupt = text + "\nভাঙা\tline\txyz\n2026-13-45\t1\t2\n"
        assertNotNull(LedgerFormat.parse(corrupt))
        assertNull(LedgerFormat.parse("কিছুই নেই"))
    }

    @Test fun edgeStates() {
        // pack শুরু হয়নি
        val before = cfg.startMs - 86400000L
        var summary = Engine.summarize(cfg, Ledger(cfg.packId), before, zone)
        var plan = Plan.compute(cfg, summary, before, zone)
        assertTrue(plan.notStarted)
        assertEquals(PaceStatus.UNKNOWN, plan.status)
        assertEquals(50e9 / 30, plan.safePerDay, 1e7)

        // expired
        val after = cfg.expiryMs + 86400000L
        summary = Engine.summarize(cfg, Ledger(cfg.packId), after, zone)
        plan = Plan.compute(cfg, summary, after, zone)
        assertEquals(PaceStatus.EXPIRED, plan.status)
        assertEquals(0.0, plan.safePerDay, 0.0)

        // exhausted
        val d27 = LocalDate.of(2026, 12, 27)
        val ledger = Ledger(
            cfg.packId,
            days = mapOf(d27 to DayRecord(d27, mobRx = 50_000_000_000, mobTx = 1_000_000_000,
                complete = true)),
            cfgSnapshot = cfg
        )
        summary = Engine.summarize(cfg, ledger, ms(d27.plusDays(1), 12), zone)
        plan = Plan.compute(cfg, summary, ms(d27.plusDays(1), 12), zone)
        assertEquals(PaceStatus.EXHAUSTED, plan.status)
        assertEquals(1_000_000_000L, plan.overage)
        assertEquals(0L, plan.remaining)

        // limit 0 guard — NaN/Infinity নয়
        val zeroCfg = cfg.copy(limitGb = 0.0)
        summary = Engine.summarize(zeroCfg, Ledger(zeroCfg.packId), ms(d27, 12), zone)
        plan = Plan.compute(zeroCfg, summary, ms(d27, 12), zone)
        assertFalse(plan.pctUsed.isNaN())
        assertFalse(plan.safePerDay.isInfinite())
    }

    @Test fun alertDedupeAndPriority() {
        val d28 = LocalDate.of(2026, 12, 28)
        val ledger = Ledger(
            cfg.packId,
            days = mapOf(
                LocalDate.of(2026, 12, 27) to DayRecord(
                    LocalDate.of(2026, 12, 27),
                    mobRx = 40_500_000_000, mobTx = 500_000_000, complete = true
                ),
                d28 to DayRecord(d28, mobRx = 2_700_000_000, mobTx = 300_000_000,
                    complete = false)
            ),
            cfgSnapshot = cfg
        )
        val now = ms(d28, 20)
        val summary = Engine.summarize(cfg, ledger, now, zone)
        val plan = Plan.compute(cfg, summary, now, zone)
        val alerts = Alerts.decide(cfg, summary, plan, emptySet(), now, zone)
        assertTrue(alerts.isNotEmpty())
        // সবচেয়ে গুরুতরটা সবার আগে (warn সীমা পার / আজ বাজেট)
        assertEquals(alerts.maxOf { it.priority }, alerts.first().priority)
        // flag বসালে একই alert আর আসবে না
        val flags = alerts.map { it.key }.toSet()
        val again = Alerts.decide(cfg, summary, plan, flags, now, zone)
        assertTrue(again.isEmpty())
    }

    @Test fun wifiSeparateAndTotal() {
        val d27 = LocalDate.of(2026, 12, 27)
        val d28 = LocalDate.of(2026, 12, 28)
        var ledger = Ledger(cfg.packId, cfgSnapshot = cfg)
        val raw = RawCollect(
            source = "NETSTATS",
            days = listOf(rawDay(d27, 2.0, 5.0), rawDay(d28, 1.0, 3.0)),
            deviceTotalMobile = 3_000_000_000L,
            deviceTotalWifi = 8_000_000_000L,
            appsPackMobile = listOf(AppUsage(10123, "com.x", "X", 2_000_000_000, 0)),
            appsPackWifi = listOf(AppUsage(10123, "com.x", "X", 7_000_000_000, 0))
        )
        ledger = Engine.reconcile(cfg, ledger, raw, ms(d28, 20), zone).ledger
        val summary = Engine.summarize(cfg, ledger, ms(d28, 20), zone)
        assertEquals(3.0e9, summary.totalMobile.toDouble(), 1e7)
        assertEquals(8.0e9, summary.totalWifi.toDouble(), 1e7)
        assertEquals(11.0e9, summary.totalAll.toDouble(), 1e7)
        assertEquals(1.0e9, summary.todayMobile.toDouble(), 1e7)
        assertEquals(3.0e9, summary.todayWifi.toDouble(), 1e7)
        // pack হিসাব শুধু mobile দিয়ে
        val plan = Plan.compute(cfg, summary, ms(d28, 20), zone)
        assertEquals(47.0e9, plan.remaining.toDouble(), 1e7)
    }

    @Test fun calibrationAdjustment() {
        // হারানো 3.71GB হাতে বসালে মোট মেলে
        val d28 = LocalDate.of(2026, 12, 28)
        val ledger = Ledger(
            cfg.packId,
            days = mapOf(d28 to DayRecord(d28, mobRx = 2_214_000_000,
                mobTx = 246_000_000, complete = false)),
            adjustments = listOf(
                Adjustment("adj-1", d28, 3_710_000_000, "MANUAL",
                    "হারানো হিসাব হাতে যোগ (৩.৭১ GB)")
            ),
            cfgSnapshot = cfg
        )
        val summary = Engine.summarize(cfg, ledger, ms(d28, 21), zone)
        assertEquals(6.17e9, summary.totalMobile.toDouble(), 1e7)
        assertEquals(3_710_000_000L, summary.adjustmentTotal)
        // আজকের খরচে adjustment ঢুকবে না
        assertEquals(2.46e9, summary.todayMobile.toDouble(), 1e7)
    }

    @Test fun missingDaysPartialHistory() {
        // pack মাঝপথে প্রথম install: শুরুর দিনগুলোর তথ্য নেই
        val d28 = LocalDate.of(2026, 12, 28)
        var ledger = Ledger(cfg.packId, cfgSnapshot = cfg)
        val raw = RawCollect(
            source = "NETSTATS",
            days = listOf(
                RawDay(LocalDate.of(2026, 12, 26), 0, 0, 0, 0, hasData = false),
                RawDay(LocalDate.of(2026, 12, 27), 0, 0, 0, 0, hasData = false),
                rawDay(d28, 2.46)
            ),
            deviceTotalMobile = 2_460_000_000L
        )
        val result = Engine.reconcile(cfg, ledger, raw, ms(d28, 21), zone)
        assertEquals(DataQuality.PARTIAL_HISTORY, result.quality)
        val summary = Engine.summarize(
            cfg, result.ledger, ms(d28, 21), zone,
            quality = result.quality, qualityNote = result.note
        )
        assertEquals(2, summary.missingDays.size)
        // হারানো দিন গড়ে ঢুকবে না (0 ধরে গড় কমানো নয়)
        assertNull(summary.avgComplete)
    }

    @Test fun importMergeNeverShrinks() {
        val d27 = LocalDate.of(2026, 12, 27)
        val current = Ledger(
            cfg.packId,
            days = mapOf(d27 to DayRecord(d27, mobRx = 2_700_000_000,
                mobTx = 300_000_000, complete = true)),
            cfgSnapshot = cfg
        )
        val imported = Ledger(
            cfg.packId,
            days = mapOf(d27 to DayRecord(d27, mobRx = 900_000_000,
                mobTx = 100_000_000, complete = true)),
            cfgSnapshot = cfg
        )
        val merged = Export.mergeImport(current, imported)
        assertEquals(3_000_000_000L, merged.days[d27]!!.mobile)
    }
}
