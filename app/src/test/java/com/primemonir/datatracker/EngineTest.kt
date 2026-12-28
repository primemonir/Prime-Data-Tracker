package com.primemonir.datatracker

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class EngineTest {
    private val cfg = PackConfig() // 50GB, ৳219, start 2026-12-26 21:42 +06
    private val zone = ZoneId.of("Asia/Dhaka")

    @Test fun fmtNumNotBroken() {
        assertEquals("৪.৩৮", Fmt.num(219.0 / 50))
        assertEquals("১.১৯", Fmt.num(1.19, 2))
        assertEquals("২১৯", Fmt.num(219.0, 0))
        assertFalse(Fmt.num(4.38).contains("%"))
    }

    @Test fun fmtBytesAndPct() {
        assertEquals("২৭১ MB", Fmt.bytes(271_000_000L))
        assertEquals("৪৯.৭৩ GB", Fmt.bytes(49_730_000_000L))
        assertEquals("০.৫%", Fmt.pct(0.54))
        assertEquals("০ B", Fmt.bytes(0L))
    }

    @Test fun fmtDigitLanguageSwitch() {
        try {
            Fmt.digitLang = 1
            assertEquals("4.38", Fmt.num(4.38))
            assertEquals("50.00 GB", Fmt.bytes(50_000_000_000L))
        } finally {
            Fmt.digitLang = 0
        }
        assertEquals("৪.৩৮", Fmt.num(4.38))
    }

    @Test fun calcReconciles() {
        val used = 271_000_000L
        assertEquals(cfg.limitBytesL - used, Calc.remaining(cfg, used))
        assertEquals(0.542, Calc.pct(cfg, used), 0.001)
        assertEquals(4.38, Calc.costPerGb(cfg), 0.001)
        assertEquals(219.0, Calc.consumedValue(cfg, used) + Calc.remainingValue(cfg, used), 0.01)
        assertEquals(0L, Calc.remaining(cfg, cfg.limitBytesL * 2))
    }

    @Test fun parseMobileWifiAndDedupe() {
        val dump = """
            Dev stats:
            Complete history:
              ident=[{type=0, subscriberId=4700, metered=true}] uid=-1
                bucketDuration=7200000
                st=1798297200 rb=1000000 tb=500000
                st=1798297200 rb=1000000 tb=500000
              ident=[{type=1, metered=false}] uid=-1
                bucketDuration=7200000
                st=1798297200 rb=999000000 tb=0
              ident=[{type=17, metered=false}] uid=-1
                bucketDuration=7200000
                st=1798297200 rb=555000000 tb=0
              ident=[{type=0, subscriberId=4700, metered=false}] uid=-1
                bucketDuration=7200000
                st=1798304400 rb=2000000 tb=0
            Uid stats:
              ident=[{type=0, subscriberId=4700, metered=true}] uid=10234 set=DEFAULT tag=0x0
                bucketDuration=7200000
                st=1798297200 rb=800000 tb=200000
              ident=[{type=1, metered=false}] uid=10234 set=DEFAULT tag=0x0
                bucketDuration=7200000
                st=1798297200 rb=700000 tb=100000
        """.trimIndent()
        val buckets = Engine.parseNetstats(dump)
        // mobile dev (dedupe) + wifi dev + metered=false mobile dev + uid mobile + uid wifi
        // VPN বাদ
        assertEquals(5, buckets.size)
        assertEquals(2, buckets.count { it.network == Network.WIFI })
        assertEquals(3, buckets.count { it.network == Network.MOBILE })
        assertEquals(10234, buckets.first { it.uid != null }.uid)
    }

    @Test fun safeBudget() {
        val now = cfg.startMs + 15L * 86400_000
        assertEquals(50e9 / 15, Calc.safeDailyBudget(cfg, 0L, now), 1e7)
        assertEquals(0.0, Calc.safeDailyBudget(cfg, 0L, cfg.expiryMs + 1), 0.0)
    }

    @Test fun prorateConservation() {
        // bucket মধ্যরাত পার হয়: 23:00–01:00 Dhaka, 2GB
        val day = LocalDate.of(2026, 12, 27)
        val start = day.atTime(23, 0).atZone(zone).toInstant().toEpochMilli()
        val end = start + 2L * 3600_000
        val segments = Engine.prorateByDay(start, end, 2_000_000_000L, start, end, zone)
        assertEquals(2, segments.size)
        assertEquals(2_000_000_000L, segments.sumOf { it.second })
        assertEquals(day, segments[0].first)
        assertEquals(day.plusDays(1), segments[1].first)
        // window অর্ধেক কাটলে যোগফল অর্ধেক
        val half = Engine.prorateByDay(
            start, end, 2_000_000_000L, start + 3600_000, end, zone
        )
        assertEquals(1_000_000_000L, half.sumOf { it.second })
    }

    @Test fun dhakaDayBoundary() {
        // UTC 18:30 = Dhaka পরের দিন 00:30
        val utc = java.time.Instant.parse("2026-12-27T18:30:00Z").toEpochMilli()
        val date = java.time.Instant.ofEpochMilli(utc).atZone(zone).toLocalDate()
        assertEquals(LocalDate.of(2026, 12, 28), date)
        assertEquals(0.096, Engine.coverageOf(
            cfg, LocalDate.of(2026, 12, 26), cfg.startMs + 86400000L, zone
        ), 0.01)
    }
}
