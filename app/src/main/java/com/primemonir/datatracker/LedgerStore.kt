package com.primemonir.datatracker

import android.content.Context
import java.io.File
import java.time.LocalDate

/**
 * Ledger persistence — atomic file write (tmp → rename, আগেরটা .bak)।
 * Format: tab-separated line, এক line = এক দিন (V3-ENGINE §4.2)।
 * Serialize/parse pure — JVM test-এ চলে।
 */
object LedgerFormat {
    private fun clean(s: String): String = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')

    fun serialize(ledger: Ledger): String {
        val sb = StringBuilder()
        sb.append("# prime-data-ledger v3 pack=${ledger.packId}\n")
        ledger.cfgSnapshot?.let { c ->
            sb.append("# cfg\t${clean(c.packName)}\t${c.limitGb}\t${c.warnGb}\t${c.dangerGb}\t${c.price}\t${c.startMs}\t${c.expiryMs}\n")
        }
        sb.append("# meta\t${ledger.createdAtMs}\t${ledger.lastCollectMs}\t${ledger.appsTodayDate ?: ""}\n")
        for ((date, r) in ledger.days.toSortedMap()) {
            sb.append(
                "$date\t${r.mobRx}\t${r.mobTx}\t${r.wifiRx}\t${r.wifiTx}\t${r.source}\t" +
                    "${if (r.complete) 1 else 0}\t${r.updatedAtMs}\t${if (r.hasData) 1 else 0}\t" +
                    r.hourlyMobile.joinToString(",") + "\n"
            )
        }
        fun appsSection(tag: String, apps: List<AppUsage>) {
            sb.append("# apps $tag\n")
            for (a in apps) {
                sb.append("${a.uid}\t${clean(a.pkg)}\t${clean(a.name)}\t${a.rx}\t${a.tx}\n")
            }
        }
        appsSection("pack-mobile", ledger.appsPackMobile)
        appsSection("pack-wifi", ledger.appsPackWifi)
        appsSection("today-mobile", ledger.appsTodayMobile)
        appsSection("today-wifi", ledger.appsTodayWifi)
        sb.append("# adjustments\n")
        for (adj in ledger.adjustments) {
            sb.append("${clean(adj.id)}\t${adj.date}\t${adj.bytes}\t${adj.kind}\t${clean(adj.note)}\n")
        }
        return sb.toString()
    }

    fun parse(text: String): Ledger? {
        var packId: String? = null
        var cfg: PackConfig? = null
        var createdAt = 0L
        var lastCollect = 0L
        var appsTodayDate: LocalDate? = null
        val days = mutableMapOf<LocalDate, DayRecord>()
        val adjustments = mutableListOf<Adjustment>()
        val apps = mutableMapOf<String, MutableList<AppUsage>>()
        var section = "days"
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trimEnd('\r')
            if (line.isEmpty()) continue
            try {
                when {
                    line.startsWith("# prime-data-ledger") -> {
                        packId = line.substringAfter("pack=", "").trim().ifEmpty { null }
                    }
                    line.startsWith("# cfg\t") -> {
                        val p = line.split("\t")
                        if (p.size >= 8) cfg = PackConfig(
                            packName = p[1], limitGb = p[2].toDouble(),
                            warnGb = p[3].toDouble(), dangerGb = p[4].toDouble(),
                            price = p[5].toDouble(), startMs = p[6].toLong(),
                            expiryMs = p[7].toLong()
                        )
                    }
                    line.startsWith("# meta\t") -> {
                        val p = line.split("\t")
                        createdAt = p.getOrNull(1)?.toLongOrNull() ?: 0L
                        lastCollect = p.getOrNull(2)?.toLongOrNull() ?: 0L
                        appsTodayDate = p.getOrNull(3)?.takeIf { it.isNotEmpty() }
                            ?.let { LocalDate.parse(it) }
                    }
                    line.startsWith("# apps ") -> section = line.removePrefix("# apps ").trim()
                    line.startsWith("# adjustments") -> section = "adjustments"
                    line.startsWith("#") -> { /* comment */ }
                    section == "days" -> {
                        val p = line.split("\t")
                        if (p.size < 8) continue
                        val date = LocalDate.parse(p[0])
                        val hourly = p.getOrNull(9)?.split(",")
                            ?.mapNotNull { it.toLongOrNull() } ?: emptyList()
                        days[date] = DayRecord(
                            date = date,
                            mobRx = p[1].toLong(), mobTx = p[2].toLong(),
                            wifiRx = p[3].toLong(), wifiTx = p[4].toLong(),
                            source = p[5], complete = p[6] == "1",
                            updatedAtMs = p[7].toLong(),
                            hasData = p.getOrNull(8) != "0",
                            hourlyMobile = if (hourly.size == 24) hourly else List(24) { 0L }
                        )
                    }
                    section == "adjustments" -> {
                        val p = line.split("\t")
                        if (p.size < 4) continue
                        adjustments += Adjustment(
                            id = p[0], date = LocalDate.parse(p[1]),
                            bytes = p[2].toLong(), kind = p[3],
                            note = p.getOrNull(4) ?: ""
                        )
                    }
                    else -> {
                        val p = line.split("\t")
                        if (p.size < 5) continue
                        val uid = p[0].toInt()
                        apps.getOrPut(section) { mutableListOf() } += AppUsage(
                            uid = uid, pkg = p[1], name = p[2],
                            rx = p[3].toLong(), tx = p[4].toLong()
                        )
                    }
                }
            } catch (e: Exception) {
                // corrupt line — বাকিগুলো পড়া চলবে, crash নয়
                continue
            }
        }
        val id = packId ?: cfg?.packId ?: return null
        return Ledger(
            packId = id,
            days = days,
            adjustments = adjustments,
            appsPackMobile = apps["pack-mobile"] ?: emptyList(),
            appsPackWifi = apps["pack-wifi"] ?: emptyList(),
            appsTodayMobile = apps["today-mobile"] ?: emptyList(),
            appsTodayWifi = apps["today-wifi"] ?: emptyList(),
            appsTodayDate = appsTodayDate,
            createdAtMs = createdAt,
            lastCollectMs = lastCollect,
            cfgSnapshot = cfg
        )
    }
}

object LedgerFiles {
    private fun fileFor(ctx: Context, packId: String): File =
        File(ctx.filesDir, "ledger-$packId.tsv")

    fun exists(ctx: Context, packId: String): Boolean =
        fileFor(ctx, packId).exists() ||
            File(ctx.filesDir, "ledger-$packId.tsv.bak").exists()

    fun load(ctx: Context, packId: String): Ledger? {
        val f = fileFor(ctx, packId)
        if (f.exists()) {
            try {
                LedgerFormat.parse(f.readText())?.let { return it }
            } catch (e: Exception) { /* bak চেষ্টা */ }
        }
        val bak = File(ctx.filesDir, "ledger-$packId.tsv.bak")
        if (bak.exists()) {
            try {
                return LedgerFormat.parse(bak.readText())
            } catch (e: Exception) { return null }
        }
        return null
    }

    fun save(ctx: Context, ledger: Ledger) {
        val f = fileFor(ctx, ledger.packId)
        val tmp = File(ctx.filesDir, "ledger-${ledger.packId}.tsv.tmp")
        val bak = File(ctx.filesDir, "ledger-${ledger.packId}.tsv.bak")
        tmp.writeText(LedgerFormat.serialize(ledger))
        if (f.exists()) {
            bak.delete()
            f.renameTo(bak)
        }
        if (!tmp.renameTo(f)) {
            tmp.copyTo(f, overwrite = true)
            tmp.delete()
        }
    }

    /** সব ledger file (archive সহ) — বর্তমান pack বাদে বাকিগুলো archive */
    fun listAll(ctx: Context): List<Pair<File, Ledger>> {
        val files = ctx.filesDir.listFiles { _, name ->
            name.startsWith("ledger-") && name.endsWith(".tsv")
        } ?: return emptyList()
        return files.mapNotNull { f ->
            try {
                LedgerFormat.parse(f.readText())?.let { f to it }
            } catch (e: Exception) { null }
        }.sortedByDescending { it.second.cfgSnapshot?.startMs ?: 0L }
    }

    fun deletePack(ctx: Context, packId: String) {
        fileFor(ctx, packId).delete()
        File(ctx.filesDir, "ledger-$packId.tsv.bak").delete()
        File(ctx.filesDir, "ledger-$packId.tsv.tmp").delete()
    }

    /** বর্তমান pack reset: archive copy রেখে মূল file মুছো */
    fun archiveAndDelete(ctx: Context, packId: String, nowMs: Long) {
        val f = fileFor(ctx, packId)
        if (f.exists()) {
            val arch = File(ctx.filesDir, "ledger-$packId-archived-$nowMs.tsv")
            f.copyTo(arch, overwrite = true)
        }
        deletePack(ctx, packId)
    }

    fun deleteAll(ctx: Context) {
        ctx.filesDir.listFiles { _, name -> name.startsWith("ledger-") }
            ?.forEach { it.delete() }
    }
}
