package com.primemonir.datatracker

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.time.LocalDate

/**
 * Ledger persistence — atomic file write (tmp → rename, আগেরটা .bak)।
 * Format: tab-separated line, এক line = এক দিন (V3-ENGINE §4.2)।
 * Serialize/parse pure — JVM test-এ চলে।
 */
enum class LedgerIntegrity { OK, UNVERIFIED, MISMATCH }

object LedgerFormat {
    private fun clean(s: String): String = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')

    fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    /** শেষের checksum line বাদে বাকি অংশের integrity যাচাই */
    fun integrityOf(text: String): LedgerIntegrity {
        val marker = "\n# sha256\t"
        val idx = text.lastIndexOf(marker)
        if (idx < 0) return LedgerIntegrity.UNVERIFIED
        val body = text.substring(0, idx + 1)
        val claimed = text.substring(idx + marker.length).trim().lowercase()
        return if (claimed == sha256Hex(body)) LedgerIntegrity.OK else LedgerIntegrity.MISMATCH
    }

    fun serialize(ledger: Ledger): String {
        val sb = StringBuilder()
        val legacy = ledger.legacyPackId.ifEmpty { ledger.cfgSnapshot?.legacyPackId ?: "" }
        sb.append("# prime-data-ledger v4 pack=${ledger.packId} legacy=$legacy\n")
        ledger.cfgSnapshot?.let { c ->
            sb.append("# cfg\t${clean(c.packName)}\t${c.limitGb}\t${c.warnGb}\t${c.dangerGb}\t${c.price}\t${c.startMs}\t${c.expiryMs}\t${c.packUuid}\n")
        }
        sb.append("# meta\t${ledger.createdAtMs}\t${ledger.lastCollectMs}\t${ledger.appsTodayDate ?: ""}\n")
        sb.append(
            "# quality\t${ledger.lastQuality.name}\t${ledger.qualityAtMs}\t${ledger.lastAttemptMs}\t" +
                "${ledger.lastSuccessMs}\t${ledger.lastReconcileMs}\t${clean(ledger.lastSource)}\t" +
                "${clean(ledger.qualityNote ?: "")}\n"
        )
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
        val body = sb.toString()
        return body + "# sha256\t" + sha256Hex(body) + "\n"
    }

    fun parse(text: String): Ledger? {
        var packId: String? = null
        var legacyId = ""
        var cfg: PackConfig? = null
        var createdAt = 0L
        var lastCollect = 0L
        var quality = DataQuality.OK
        var qualityNote: String? = null
        var qualityAt = 0L; var lastAttempt = 0L; var lastSuccess = 0L; var lastReconcile = 0L
        var lastSource = ""
        var corruptLines = 0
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
                        val rest = line.substringAfter("pack=", "").trim()
                        packId = rest.substringBefore(" ").trim().ifEmpty { null }
                        legacyId = rest.substringAfter("legacy=", "").substringBefore(" ").trim()
                    }
                    line.startsWith("# quality\t") -> {
                        val p = line.split("\t")
                        quality = try { DataQuality.valueOf(p.getOrNull(1) ?: "OK") }
                            catch (_: Exception) { DataQuality.PARTIAL_HISTORY }
                        qualityAt = p.getOrNull(2)?.toLongOrNull() ?: 0L
                        lastAttempt = p.getOrNull(3)?.toLongOrNull() ?: 0L
                        lastSuccess = p.getOrNull(4)?.toLongOrNull() ?: 0L
                        lastReconcile = p.getOrNull(5)?.toLongOrNull() ?: 0L
                        lastSource = p.getOrNull(6) ?: ""
                        qualityNote = p.getOrNull(7)?.takeIf { it.isNotEmpty() }
                    }
                    line.startsWith("# cfg\t") -> {
                        val p = line.split("\t")
                        if (p.size >= 8) cfg = PackConfig(
                            packName = p[1], limitGb = p[2].toDouble(),
                            warnGb = p[3].toDouble(), dangerGb = p[4].toDouble(),
                            price = p[5].toDouble(), startMs = p[6].toLong(),
                            expiryMs = p[7].toLong(),
                            packUuid = p.getOrNull(8) ?: ""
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
                corruptLines++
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
            cfgSnapshot = cfg,
            // checksum mismatch / corrupt line থাকলে সৎ quality — নীরব OK নয়।
            // v3.1 file (checksum নেই, corrupt নেই): quality OK-ই থাকে
            // (স্পষ্ট default সিদ্ধান্ত, V4 test-এ বাঁধা)।
            lastQuality = when {
                integrityOf(text) == LedgerIntegrity.MISMATCH || corruptLines > 0 ->
                    if (quality == DataQuality.OK) DataQuality.PARTIAL_HISTORY else quality
                else -> quality
            },
            qualityNote = qualityNote ?: if (integrityOf(text) == LedgerIntegrity.MISMATCH || corruptLines > 0)
                "Ledger file-এ গরমিল ধরা পড়েছে — যাচাই করা হিসাব দেখানো হচ্ছে।" else null,
            qualityAtMs = qualityAt,
            lastAttemptMs = lastAttempt,
            lastSuccessMs = lastSuccess,
            lastReconcileMs = lastReconcile,
            lastSource = lastSource,
            legacyPackId = legacyId.ifEmpty { cfg?.legacyPackId ?: "" }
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
        fun read(f: File): Pair<Ledger, LedgerIntegrity>? = try {
            if (!f.exists()) null else {
                val text = f.readText()
                LedgerFormat.parse(text)?.let { it to LedgerFormat.integrityOf(text) }
            }
        } catch (e: Exception) { null }
        val main = read(fileFor(ctx, packId))
        val bak = read(File(ctx.filesDir, "ledger-$packId.tsv.bak"))
        if (main == null) return bak?.first
        if (bak == null) return main.first
        // অর্ধেক-corrupt main-এর চেয়ে checksum-ঠিক / বেশি দিন / বেশি মোট bak জেতে
        fun score(x: Pair<Ledger, LedgerIntegrity>): Long =
            (if (x.second == LedgerIntegrity.OK) 1_000_000_000_000L else 0L) +
                x.first.days.size * 1_000_000_000L + x.first.mobileSum.coerceAtMost(999_999_999L)
        return if (score(bak) > score(main)) bak.first else main.first
    }

    fun save(ctx: Context, ledger: Ledger) {
        val f = fileFor(ctx, ledger.packId)
        val tmp = File(ctx.filesDir, "ledger-${ledger.packId}.tsv.tmp")
        val bak = File(ctx.filesDir, "ledger-${ledger.packId}.tsv.bak")
        // tmp write + fsync; যেকোনো ধাপ fail হলে পুরনো main অক্ষত
        FileOutputStream(tmp).use { out ->
            out.write(LedgerFormat.serialize(ledger).toByteArray(Charsets.UTF_8))
            out.flush()
            try { out.fd.sync() } catch (_: Exception) { }
        }
        if (f.exists()) {
            val bakTmp = File(ctx.filesDir, "ledger-${ledger.packId}.tsv.bak.tmp")
            bakTmp.delete()
            if (!f.renameTo(bakTmp)) throw IllegalStateException("ledger backup rename ব্যর্থ")
            bak.delete()
            if (!bakTmp.renameTo(bak)) { bakTmp.renameTo(f); throw IllegalStateException("ledger backup rename ব্যর্থ") }
        }
        if (!tmp.renameTo(f)) {
            // main সরানো হয়ে থাকলে ফেরত আনার চেষ্টা, তারপর copy fallback
            if (!f.exists() && bak.exists()) bak.copyTo(f, overwrite = true)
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
