package com.primemonir.datatracker

import java.time.Instant
import java.time.LocalDate

/**
 * Export / import (pure) — CSV + JSON backup (V3-ENGINE §8)।
 * JSON হাতে লেখা writer/parser, যাতে JVM test-এ চলে।
 */
object Export {
    private fun csvField(s: String): String =
        if (s.any { it == ',' || it == '"' || it == '\n' })
            "\"" + s.replace("\"", "\"\"") + "\"" else s

    fun toCsvDays(ledger: Ledger): String {
        val sb = StringBuilder()
        sb.append("date,mobile_rx_bytes,mobile_tx_bytes,mobile_total_bytes,wifi_rx_bytes,wifi_tx_bytes,wifi_total_bytes,source,complete,has_data\n")
        for ((date, r) in ledger.days.toSortedMap()) {
            sb.append(
                "$date,${r.mobRx},${r.mobTx},${r.mobile},${r.wifiRx},${r.wifiTx},${r.wifi}," +
                    "${csvField(r.source)},${if (r.complete) 1 else 0},${if (r.hasData) 1 else 0}\n"
            )
        }
        for (adj in ledger.adjustments) {
            sb.append("${adj.date},0,0,${adj.bytes},0,0,0,${csvField("ADJUSTMENT:" + adj.kind)},1,1\n")
        }
        return sb.toString()
    }

    fun toCsvApps(ledger: Ledger): String {
        val sb = StringBuilder()
        sb.append("scope,network,uid,package,name,rx_bytes,tx_bytes,total_bytes\n")
        fun add(scope: String, net: String, apps: List<AppUsage>) {
            for (a in apps) {
                sb.append(
                    "$scope,$net,${a.uid},${csvField(a.pkg)},${csvField(a.name)}," +
                        "${a.rx},${a.tx},${a.total}\n"
                )
            }
        }
        add("pack", "mobile", ledger.appsPackMobile)
        add("pack", "wifi", ledger.appsPackWifi)
        add("today", "mobile", ledger.appsTodayMobile)
        add("today", "wifi", ledger.appsTodayWifi)
        return sb.toString()
    }

    private fun jsonStr(s: String): String = buildString {
        append('"')
        for (c in s) when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (c.code < 0x20) append(String.format("\\u%04x", c.code)) else append(c)
        }
        append('"')
    }

    private fun appsJson(apps: List<AppUsage>): String =
        apps.joinToString(",", "[", "]") { a ->
            "{\"uid\":${a.uid},\"pkg\":${jsonStr(a.pkg)},\"name\":${jsonStr(a.name)}," +
                "\"rx\":${a.rx},\"tx\":${a.tx}}"
        }

    fun toJson(cfg: PackConfig, ledger: Ledger, exportedAtMs: Long): String {
        val days = ledger.days.toSortedMap().values.joinToString(",", "[", "]") { r ->
            "{\"date\":${jsonStr(r.date.toString())},\"mobileRx\":${r.mobRx},\"mobileTx\":${r.mobTx}," +
                "\"wifiRx\":${r.wifiRx},\"wifiTx\":${r.wifiTx},\"source\":${jsonStr(r.source)}," +
                "\"complete\":${r.complete},\"hasData\":${r.hasData},\"updatedAtMs\":${r.updatedAtMs}," +
                "\"hourlyMobile\":[${r.hourlyMobile.joinToString(",")}]}"
        }
        val adjs = ledger.adjustments.joinToString(",", "[", "]") { a ->
            "{\"id\":${jsonStr(a.id)},\"date\":${jsonStr(a.date.toString())}," +
                "\"bytes\":${a.bytes},\"kind\":${jsonStr(a.kind)},\"note\":${jsonStr(a.note)}}"
        }
        return "{" +
            "\"schema\":4,\"app\":\"PrimeDataTracker\",\"exportedAtMs\":$exportedAtMs," +
            "\"timezone\":\"Asia/Dhaka\"," +
            "\"quality\":{\"lastQuality\":${jsonStr(ledger.lastQuality.name)},\"qualityAtMs\":${ledger.qualityAtMs},\"lastReconcileMs\":${ledger.lastReconcileMs}}," +
            "\"pack\":{\"packId\":${jsonStr(cfg.packId)},\"packUuid\":${jsonStr(cfg.packUuid)},\"legacyPackId\":${jsonStr(cfg.legacyPackId)},\"name\":${jsonStr(cfg.packName)}," +
            "\"limitGb\":${cfg.limitGb},\"warnGb\":${cfg.warnGb},\"dangerGb\":${cfg.dangerGb}," +
            "\"price\":${cfg.price},\"startMs\":${cfg.startMs},\"expiryMs\":${cfg.expiryMs}}," +
            "\"days\":$days," +
            "\"appsPackMobile\":${appsJson(ledger.appsPackMobile)}," +
            "\"appsPackWifi\":${appsJson(ledger.appsPackWifi)}," +
            "\"appsTodayMobile\":${appsJson(ledger.appsTodayMobile)}," +
            "\"appsTodayWifi\":${appsJson(ledger.appsTodayWifi)}," +
            "\"appsTodayDate\":${ledger.appsTodayDate?.let { jsonStr(it.toString()) } ?: "null"}," +
            "\"adjustments\":$adjs}"
    }

    data class ImportData(val cfg: PackConfig, val ledger: Ledger, val warnings: List<String> = emptyList())

    private val MAX_IMPORT_BYTES = 5_000_000
    private val ADJ_KINDS = setOf("BACKFILL", "MANUAL", "MIGRATION")

    /**
     * V4 import: পূর্ণ schema/range validation। একটাও গুরুতর fail হলে
     * পুরো import reject + কারণের তালিকা। Integer field-এ fraction/
     * exponent/Infinity reject (1e999 → Long.MAX_VALUE নীরব নয়)।
     */
    fun parseJson(text: String): Result<ImportData> = try {
        if (text.toByteArray(Charsets.UTF_8).size > MAX_IMPORT_BYTES)
            throw IllegalArgumentException("Backup file অনেক বড় (সর্বোচ্চ ৫ MB)")
        val root = JsonParser(text).parse() as? Map<*, *>
            ?: throw IllegalArgumentException("JSON root object নয়")
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        if ((root["app"] as? String) != "PrimeDataTracker")
            errors += "এটা Prime Data Tracker-এর backup নয়"
        val schema = (root["schema"] as? Number)?.toDouble()
        when {
            schema == null -> errors += "schema নেই"
            schema > 4 -> errors += "নতুন version-এর backup (schema ${schema.toInt()}) — আগে app update করো"
            schema < 3 -> errors += "অনেক পুরনো backup schema"
        }
        val tz = root["timezone"] as? String
        if (tz != null && tz != "Asia/Dhaka") warnings += "Backup-এর timezone $tz — দিনের হিসাব Asia/Dhaka ধরে পড়া হয়েছে"
        val pack = root["pack"] as? Map<*, *> ?: throw IllegalArgumentException("pack নেই")
        fun num(m: Map<*, *>, k: String): Double {
            val v = (m[k] as? Number)?.toDouble() ?: throw IllegalArgumentException("$k নেই")
            if (!v.isFinite()) throw IllegalArgumentException("$k অসীম/অবৈধ")
            return v
        }
        fun longField(m: Map<*, *>, k: String): Long {
            val v = num(m, k)
            if (v != kotlin.math.floor(v) || v > 9.0e15 || v < -9.0e15)
                throw IllegalArgumentException("$k পূর্ণসংখ্যা নয়")
            return v.toLong()
        }
        val cfg = PackConfig(
            packName = pack["name"] as? String ?: "Robi Pack",
            limitGb = num(pack, "limitGb"),
            warnGb = num(pack, "warnGb"),
            dangerGb = num(pack, "dangerGb"),
            price = num(pack, "price"),
            startMs = longField(pack, "startMs"),
            expiryMs = longField(pack, "expiryMs"),
            packUuid = pack["packUuid"] as? String ?: ""
        )
        if (!cfg.isValid()) errors += "Pack-এর মান অবৈধ (limit/expiry/দাম যাচাই করো)"
        val year2020 = 1577836800000L; val year2100 = 4102444800000L
        if (cfg.startMs !in year2020..year2100 || cfg.expiryMs !in year2020..year2100)
            errors += "Pack-এর তারিখ যুক্তিসংগত range-এর বাইরে"
        val startDate = Instant.ofEpochMilli(cfg.startMs).atZone(DHAKA).toLocalDate()
        val expiryDate = Instant.ofEpochMilli(cfg.expiryMs).atZone(DHAKA).toLocalDate()
        val byteCap = maxOf(cfg.limitBytesL * 10, 10_000_000_000L)

        val dayList = root["days"] as? List<*> ?: emptyList<Any>()
        if (dayList.size > 400) errors += "দিনের সংখ্যা অনেক বেশি"
        val days = mutableMapOf<LocalDate, DayRecord>()
        for (item in dayList) {
            val m = item as? Map<*, *> ?: run { errors += "দিনের record অবৈধ"; continue }
            val dateStr = m["date"] as? String ?: run { errors += "দিনের তারিখ নেই"; continue }
            val date = try { LocalDate.parse(dateStr) } catch (_: Exception) {
                errors += "তারিখ অবৈধ: $dateStr"; continue
            }
            if (date.isBefore(startDate) || date.isAfter(expiryDate.plusDays(1))) {
                errors += "তারিখ pack range-এর বাইরে: $date"; continue
            }
            val mobRx = longField(m, "mobileRx"); val mobTx = longField(m, "mobileTx")
            val wifiRx = longField(m, "wifiRx"); val wifiTx = longField(m, "wifiTx")
            if (listOf(mobRx, mobTx, wifiRx, wifiTx).any { it < 0 || it > byteCap }) {
                errors += "$date: byte মান অবৈধ"; continue
            }
            val hourlyRaw = (m["hourlyMobile"] as? List<*>)?.map {
                val v = (it as? Number)?.toDouble()
                if (v == null || !v.isFinite() || v != kotlin.math.floor(v) || v < 0) -1L else v.toLong()
            } ?: emptyList()
            var hourly = if (hourlyRaw.size == 24 && hourlyRaw.all { it >= 0 }) hourlyRaw else {
                if (hourlyRaw.isNotEmpty()) warnings += "$date: hourly হিসাব অবৈধ — বাদ দেওয়া হয়েছে"
                List(24) { 0L }
            }
            if (hourly.sum() > mobRx + mobTx + maxOf(5_000_000L, (mobRx + mobTx) / 50)) {
                warnings += "$date: hourly যোগফল দিনের মোটের বেশি — hourly বাদ"
                hourly = List(24) { 0L }
            }
            val rec = DayRecord(
                date = date, mobRx = mobRx, mobTx = mobTx, wifiRx = wifiRx, wifiTx = wifiTx,
                source = m["source"] as? String ?: "IMPORT",
                complete = m["complete"] as? Boolean ?: false,
                hasData = m["hasData"] as? Boolean ?: true,
                updatedAtMs = (m["updatedAtMs"] as? Number)?.toLong() ?: 0L,
                hourlyMobile = hourly
            )
            val old = days[date]
            days[date] = if (old == null) rec else mergeDayMax(old, rec) // duplicate = MAX, overwrite নয়
        }
        fun apps(key: String): List<AppUsage> {
            val list = (root[key] as? List<*>) ?: return emptyList()
            if (list.size > 2000) { errors += "$key: app সংখ্যা অনেক বেশি"; return emptyList() }
            val byUid = HashMap<Int, AppUsage>()
            for (item in list) {
                val m = item as? Map<*, *> ?: continue
                val uid = longField(m, "uid").toInt()
                val rx = longField(m, "rx"); val tx = longField(m, "tx")
                if (uid < -100 || rx < 0 || tx < 0 || rx > byteCap || tx > byteCap) {
                    errors += "$key: app হিসাব অবৈধ (uid $uid)"; continue
                }
                val a = AppUsage(uid, m["pkg"] as? String ?: "", m["name"] as? String ?: "", rx, tx)
                val o = byUid[uid]
                byUid[uid] = if (o == null) a else o.copy(rx = maxOf(o.rx, rx), tx = maxOf(o.tx, tx))
            }
            return byUid.values.filter { it.total > 0 }.sortedByDescending { it.total }
        }
        val adjList = (root["adjustments"] as? List<*>) ?: emptyList<Any>()
        if (adjList.size > 500) errors += "Adjustment সংখ্যা অনেক বেশি"
        val adjById = LinkedHashMap<String, Adjustment>()
        for (item in adjList) {
            val m = item as? Map<*, *> ?: continue
            val id = (m["id"] as? String)?.takeIf { it.isNotEmpty() }
                ?: run { errors += "Adjustment id নেই"; continue }
            val kind = m["kind"] as? String ?: "MANUAL"
            if (kind !in ADJ_KINDS) { errors += "Adjustment kind অবৈধ: $kind"; continue }
            val bytes = longField(m, "bytes")
            if (kotlin.math.abs(bytes) > byteCap) { errors += "Adjustment পরিমাণ অবৈধ"; continue }
            val date = try { LocalDate.parse(m["date"] as? String ?: "") } catch (_: Exception) {
                errors += "Adjustment তারিখ অবৈধ"; continue
            }
            val adj = Adjustment(id, date, bytes, kind, m["note"] as? String ?: "")
            val o = adjById[id]
            adjById[id] = if (o == null || bytes > o.bytes) adj else o
        }
        if (errors.isNotEmpty()) throw IllegalArgumentException(errors.joinToString("\n"))
        val q = root["quality"] as? Map<*, *>
        val quality = try { DataQuality.valueOf(q?.get("lastQuality") as? String ?: "OK") }
            catch (_: Exception) { DataQuality.PARTIAL_HISTORY }
        Result.success(
            ImportData(
                cfg,
                Ledger(
                    packId = cfg.packId,
                    days = days,
                    adjustments = adjById.values.toList(),
                    appsPackMobile = apps("appsPackMobile"),
                    appsPackWifi = apps("appsPackWifi"),
                    appsTodayMobile = apps("appsTodayMobile"),
                    appsTodayWifi = apps("appsTodayWifi"),
                    appsTodayDate = (root["appsTodayDate"] as? String)
                        ?.let { try { LocalDate.parse(it) } catch (_: Exception) { null } },
                    cfgSnapshot = cfg,
                    lastQuality = quality,
                    legacyPackId = cfg.legacyPackId
                ),
                warnings
            )
        )
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun mergeDayMax(old: DayRecord, rec: DayRecord): DayRecord {
        val hourly = when {
            rec.mobile > old.mobile -> rec.hourlyMobile
            old.mobile > rec.mobile -> old.hourlyMobile
            else -> {
                val merged = old.hourlyMobile.mapIndexed { i, v ->
                    maxOf(v, rec.hourlyMobile.getOrElse(i) { 0L })
                }.toMutableList()
                var excess = merged.sum() - maxOf(old.mobile, rec.mobile)
                if (excess > 0) {
                    val idx = merged.indices.maxByOrNull { merged[it] } ?: 0
                    merged[idx] = maxOf(0L, merged[idx] - excess)
                }
                merged
            }
        }
        return old.copy(
            mobRx = maxOf(old.mobRx, rec.mobRx), mobTx = maxOf(old.mobTx, rec.mobTx),
            wifiRx = maxOf(old.wifiRx, rec.wifiRx), wifiTx = maxOf(old.wifiTx, rec.wifiTx),
            // complete: দুই পক্ষই, অথবা complete পক্ষের মান >= অন্য পক্ষের
            complete = (old.complete && rec.complete) ||
                (old.complete && old.mobile >= rec.mobile) ||
                (rec.complete && rec.mobile >= old.mobile),
            hasData = old.hasData || rec.hasData,
            updatedAtMs = maxOf(old.updatedAtMs, rec.updatedAtMs),
            hourlyMobile = hourly
        )
    }

    private fun worseQuality(a: DataQuality, b: DataQuality): DataQuality {
        fun rank(q: DataQuality) = when (q) {
            DataQuality.OK -> 0; DataQuality.PARTIAL_HISTORY -> 1
            DataQuality.QUERY_FAILED -> 2; DataQuality.STALE_SOURCE -> 3
            DataQuality.CLOCK_SKEW -> 4; DataQuality.NO_PERMISSION -> 5
        }
        return if (rank(a) >= rank(b)) a else b
    }

    /**
     * Import merge: হিসাব কমানো যাবে না। Today snapshot-ও merge হয়
     * (V4): দুই পক্ষ আজ হলে per-uid MAX, শুধু imported আজ হলে সেটাই,
     * imported পুরনো হলে বাদ। @param today test-এর জন্য injectable।
     */
    fun mergeImport(current: Ledger, imported: Ledger, today: LocalDate = LocalDate.now(DHAKA)): Ledger {
        val days = current.days.toMutableMap()
        for ((date, rec) in imported.days) {
            val old = days[date]
            days[date] = if (old == null) rec else mergeDayMax(old, rec)
        }
        val adjById = LinkedHashMap<String, Adjustment>()
        for (adj in current.adjustments + imported.adjustments) {
            val o = adjById[adj.id]
            // একই id-তে বড়টা থাকে; সমান হলে current-এর note
            adjById[adj.id] = when {
                o == null -> adj
                adj.bytes > o.bytes -> adj
                else -> o
            }
        }
        val curToday = current.appsTodayDate == today
        val impToday = imported.appsTodayDate == today
        fun todayApps(cur: List<AppUsage>, imp: List<AppUsage>): List<AppUsage> = when {
            curToday && impToday -> Engine.mergeAppsMax(cur, imp)
            impToday -> imp
            curToday -> cur
            else -> emptyList()
        }
        val todayDate = when {
            curToday || impToday -> today
            else -> listOfNotNull(current.appsTodayDate, imported.appsTodayDate)
                .filter { !it.isAfter(today) }.maxOrNull()
        }
        return current.copy(
            days = days,
            adjustments = adjById.values.toList(),
            appsPackMobile = Engine.mergeAppsMax(current.appsPackMobile, imported.appsPackMobile),
            appsPackWifi = Engine.mergeAppsMax(current.appsPackWifi, imported.appsPackWifi),
            appsTodayMobile = todayApps(current.appsTodayMobile, imported.appsTodayMobile),
            appsTodayWifi = todayApps(current.appsTodayWifi, imported.appsTodayWifi),
            appsTodayDate = todayDate,
            lastQuality = worseQuality(current.lastQuality, imported.lastQuality),
            lastCollectMs = maxOf(current.lastCollectMs, imported.lastCollectMs),
            createdAtMs = listOf(current.createdAtMs, imported.createdAtMs).filter { it > 0 }.minOrNull() ?: 0L
        )
    }
}

/** ছোট recursive-descent JSON parser (object/array/string/number/bool/null) */
class JsonParser(private val text: String) {
    private var pos = 0
    private var depth = 0
    fun parse(): Any? {
        val v = value()
        ws()
        if (pos != text.length) throw IllegalArgumentException("JSON-এর শেষে বাড়তি লেখা")
        return v
    }
    private fun ws() { while (pos < text.length && text[pos].isWhitespace()) pos++ }
    private fun value(): Any? {
        if (++depth > 32) throw IllegalArgumentException("JSON অনেক গভীরে nested")
        try { return valueInner() } finally { depth-- }
    }
    private fun valueInner(): Any? {
        ws()
        if (pos >= text.length) throw IllegalArgumentException("JSON অসম্পূর্ণ")
        return when (text[pos]) {
            '{' -> obj()
            '[' -> arr()
            '"' -> str()
            't' -> { expect("true"); true }
            'f' -> { expect("false"); false }
            'n' -> { expect("null"); null }
            else -> number()
        }
    }
    private fun expect(lit: String) {
        if (!text.startsWith(lit, pos)) throw IllegalArgumentException("JSON ভুল: $lit")
        pos += lit.length
    }
    private fun obj(): Map<String, Any?> {
        pos++ // {
        val map = mutableMapOf<String, Any?>()
        ws()
        if (pos < text.length && text[pos] == '}') { pos++; return map }
        while (true) {
            ws()
            val key = str()
            ws()
            if (pos >= text.length || text[pos] != ':')
                throw IllegalArgumentException("JSON object-এ : নেই")
            pos++
            map[key] = value()
            ws()
            if (pos >= text.length) throw IllegalArgumentException("JSON অসম্পূর্ণ")
            when (text[pos]) {
                ',' -> pos++
                '}' -> { pos++; return map }
                else -> throw IllegalArgumentException("JSON object ভুল")
            }
        }
    }
    private fun arr(): List<Any?> {
        pos++ // [
        val list = mutableListOf<Any?>()
        ws()
        if (pos < text.length && text[pos] == ']') { pos++; return list }
        while (true) {
            list += value()
            ws()
            if (pos >= text.length) throw IllegalArgumentException("JSON অসম্পূর্ণ")
            when (text[pos]) {
                ',' -> pos++
                ']' -> { pos++; return list }
                else -> throw IllegalArgumentException("JSON array ভুল")
            }
        }
    }
    private fun str(): String {
        if (text[pos] != '"') throw IllegalArgumentException("JSON string আশা করা হয়েছিল")
        pos++
        val sb = StringBuilder()
        while (pos < text.length) {
            val c = text[pos++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= text.length) break
                    when (val e = text[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'u' -> {
                            if (pos + 4 > text.length) throw IllegalArgumentException("JSON unicode ভুল")
                            sb.append(text.substring(pos, pos + 4).toInt(16).toChar())
                            pos += 4
                        }
                        else -> throw IllegalArgumentException("JSON escape ভুল: $e")
                    }
                }
                else -> sb.append(c)
            }
        }
        throw IllegalArgumentException("JSON string অসম্পূর্ণ")
    }
    private fun number(): Double {
        val start = pos
        while (pos < text.length && text[pos] in "-+0123456789.eE") pos++
        if (start == pos) throw IllegalArgumentException("JSON মান ভুল")
        return text.substring(start, pos).toDoubleOrNull()
            ?: throw IllegalArgumentException("JSON সংখ্যা ভুল")
    }
}
