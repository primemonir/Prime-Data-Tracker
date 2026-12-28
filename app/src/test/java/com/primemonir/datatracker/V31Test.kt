package com.primemonir.datatracker

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * v3.1 perf test — past complete day query বাদ দিলেও হিসাবের
 * semantics ভাঙবে না, আর Fmt-এর হাতে লেখা format পুরনো
 * String.format-এর সঙ্গে মিলবে।
 */
class V31Test {
    private val cfg = PackConfig()
    private val zone = ZoneId.of("Asia/Dhaka")

    private fun ms(date: LocalDate, hour: Int = 12): Long =
        date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun finalized(date: LocalDate, mobileGb: Double) = DayRecord(
        date = date,
        mobRx = (mobileGb * 0.9e9).toLong(), mobTx = (mobileGb * 0.1e9).toLong(),
        source = "NETSTATS", complete = true,
        // দিন শেষের পরের দিন দুপুরে লেখা — finalized
        updatedAtMs = ms(date.plusDays(1)),
        hasData = true
    )

    @Test fun daysToQuerySkipsFinalizedPastDays() {
        val start = LocalDate.of(2026, 12, 26)
        val today = LocalDate.of(2027, 1, 10)
        val ledgerDays = (0L..12L).associate { i ->
            val d = start.plusDays(i)
            d to finalized(d, 1.0)
        }
        val q = Engine.daysToQuery(start, today, ledgerDays, forceFull = false, zone)
        // শুধু আজ + আগের ২ দিন
        assertEquals(
            listOf(today.minusDays(2), today.minusDays(1), today), q
        )
    }

    @Test fun daysToQueryForceFullReturnsAll() {
        val start = LocalDate.of(2026, 12, 26)
        val today = LocalDate.of(2027, 1, 10)
        val ledgerDays = (0L..12L).associate { i ->
            val d = start.plusDays(i)
            d to finalized(d, 1.0)
        }
        val q = Engine.daysToQuery(start, today, ledgerDays, forceFull = true, zone)
        assertEquals(16, q.size)
        assertEquals(start, q.first())
        assertEquals(today, q.last())
    }

    @Test fun daysToQueryKeepsMissingAndUnfinalizedDays() {
        val start = LocalDate.of(2026, 12, 26)
        val today = LocalDate.of(2027, 1, 10)
        val missing = LocalDate.of(2026, 12, 30)
        val noData = LocalDate.of(2026, 12, 31)
        val incomplete = LocalDate.of(2027, 1, 2)
        val writtenSameDay = LocalDate.of(2027, 1, 3)
        val ledgerDays = (0L..12L).associate { i ->
            val d = start.plusDays(i)
            d to when (d) {
                noData -> finalized(d, 1.0).copy(hasData = false)
                incomplete -> finalized(d, 1.0).copy(complete = false)
                writtenSameDay -> finalized(d, 1.0).copy(updatedAtMs = ms(d, 21))
                else -> finalized(d, 1.0)
            }
        } - missing
        val q = Engine.daysToQuery(start, today, ledgerDays, forceFull = false, zone)
        assertTrue(missing in q)
        assertTrue(noData in q)
        assertTrue(incomplete in q)
        assertTrue(writtenSameDay in q)
        // finalized পুরনো দিন বাদ
        assertFalse(LocalDate.of(2026, 12, 27) in q)
        assertFalse(LocalDate.of(2027, 1, 5) in q)
    }

    @Test fun reconcileWithSkippedPastDaysKeepsTotal() {
        val start = LocalDate.of(2026, 12, 26)
        val today = LocalDate.of(2027, 1, 10)
        // 13টা finalized দিন × 1GB ledger-এ আছে
        val ledgerDays = (0L..12L).associate { i ->
            val d = start.plusDays(i)
            d to finalized(d, 1.0)
        }
        val ledger = Ledger(
            cfg.packId, days = ledgerDays, cfgSnapshot = cfg,
            lastCollectMs = ms(today.minusDays(1))
        )
        // স্বাভাবিক collect: শুধু শেষ ৩ দিন query হয়েছে, আজ 0.5GB
        fun rawDay(date: LocalDate, gb: Double) = RawDay(
            date = date,
            mobRx = (gb * 0.9e9).toLong(), mobTx = (gb * 0.1e9).toLong(),
            hasData = true
        )
        val raw = RawCollect(
            source = "NETSTATS",
            days = listOf(
                rawDay(today.minusDays(2), 1.0),
                rawDay(today.minusDays(1), 1.0),
                rawDay(today, 0.5)
            ),
            deviceTotalMobile = 15_500_000_000L
        )
        val result = Engine.reconcile(cfg, ledger, raw, ms(today), zone)
        val summary = Engine.summarize(cfg, result.ledger, ms(today), zone)
        // 13GB finalized + Jan8/9 2GB + আজ 0.5GB = 15.5GB, backfill adjustment নয়
        assertEquals(15.5e9, summary.totalMobile.toDouble(), 1e7)
        assertEquals(0L, summary.adjustmentTotal)
        assertEquals(DataQuality.OK, result.quality)
    }

    @Test fun fmtMatchesStringFormatSemantics() {
        Fmt.digitLang = 1
        try {
            assertEquals("1.19", Fmt.num(1.185, 2))       // half-up
            assertEquals("1.18", Fmt.num(1.184, 2))
            assertEquals("0.5%", Fmt.pct(0.54))
            assertEquals("0.6%", Fmt.pct(0.55))
            assertEquals("100.0%", Fmt.pct(99.95))
            assertEquals("271 MB", Fmt.bytes(271_000_000L))
            assertEquals("1000 MB", Fmt.bytes(999_600_000L))
            assertEquals("49.73 GB", Fmt.bytes(49_730_000_000L))
            assertEquals("1.00 GB", Fmt.bytes(999_999_999L + 1L))
            assertEquals("999 KB", Fmt.bytes(999_499L))
            assertEquals("0 B", Fmt.bytes(0L))
            assertEquals("219", Fmt.num(219.0, 0))
            assertEquals("-1.50", Fmt.num(-1.5, 2))
            assertEquals("4.38", Fmt.num(219.0 / 50))
        } finally {
            Fmt.digitLang = 0
        }
        assertEquals("৪.৩৮", Fmt.num(4.38))
    }
}
