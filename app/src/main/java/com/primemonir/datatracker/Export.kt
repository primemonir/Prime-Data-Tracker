package com.primemonir.datatracker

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
                "\"complete\":${r.complete},\"hasData\":${r.hasData}," +
                "\"hourlyMobile\":[${r.hourlyMobile.joinToString(",")}]}"
        }
        val adjs = ledger.adjustments.joinToString(",", "[", "]") { a ->
            "{\"id\":${jsonStr(a.id)},\"date\":${jsonStr(a.date.toString())}," +
                "\"bytes\":${a.bytes},\"kind\":${jsonStr(a.kind)},\"note\":${jsonStr(a.note)}}"
        }
        return "{" +
            "\"schema\":3,\"app\":\"PrimeDataTracker\",\"exportedAtMs\":$exportedAtMs," +
            "\"timezone\":\"Asia/Dhaka\"," +
            "\"pack\":{\"packId\":${jsonStr(cfg.packId)},\"name\":${jsonStr(cfg.packName)}," +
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

    data class ImportData(val cfg: PackConfig, val ledger: Ledger)

    fun parseJson(text: String): Result<ImportData> = try {
        val root = JsonParser(text).parse() as? Map<*, *>
            ?: throw IllegalArgumentException("JSON root object নয়")
        if ((root["app"] as? String) != "PrimeDataTracker")
            throw IllegalArgumentException("এটা Prime Data Tracker-এর backup নয়")
        val pack = root["pack"] as? Map<*, *> ?: throw IllegalArgumentException("pack নেই")
        fun num(m: Map<*, *>, k: String): Double =
            (m[k] as? Number)?.toDouble() ?: throw IllegalArgumentException("$k নেই")
        val cfg = PackConfig(
            packName = pack["name"] as? String ?: "Robi Pack",
            limitGb = num(pack, "limitGb"),
            warnGb = num(pack, "warnGb"),
            dangerGb = num(pack, "dangerGb"),
            price = num(pack, "price"),
            startMs = num(pack, "startMs").toLong(),
            expiryMs = num(pack, "expiryMs").toLong()
        )
        val days = mutableMapOf<LocalDate, DayRecord>()
        for (item in (root["days"] as? List<*> ?: emptyList<Any>())) {
            val m = item as? Map<*, *> ?: continue
            val date = LocalDate.parse(m["date"] as String)
            val hourly = (m["hourlyMobile"] as? List<*>)
                ?.mapNotNull { (it as? Number)?.toLong() } ?: emptyList()
            days[date] = DayRecord(
                date = date,
                mobRx = num(m, "mobileRx").toLong(), mobTx = num(m, "mobileTx").toLong(),
                wifiRx = num(m, "wifiRx").toLong(), wifiTx = num(m, "wifiTx").toLong(),
                source = m["source"] as? String ?: "IMPORT",
                complete = m["complete"] as? Boolean ?: false,
                hasData = m["hasData"] as? Boolean ?: true,
                hourlyMobile = if (hourly.size == 24) hourly else List(24) { 0L }
            )
        }
        fun apps(key: String): List<AppUsage> =
            ((root[key] as? List<*>) ?: emptyList<Any>()).mapNotNull { item ->
                val m = item as? Map<*, *> ?: return@mapNotNull null
                AppUsage(
                    uid = num(m, "uid").toInt(),
                    pkg = m["pkg"] as? String ?: "",
                    name = m["name"] as? String ?: "",
                    rx = num(m, "rx").toLong(), tx = num(m, "tx").toLong()
                )
            }
        val adjs = ((root["adjustments"] as? List<*>) ?: emptyList<Any>()).mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            Adjustment(
                id = m["id"] as? String ?: "import-${num(m, "bytes").toLong()}",
                date = LocalDate.parse(m["date"] as String),
                bytes = num(m, "bytes").toLong(),
                kind = m["kind"] as? String ?: "MANUAL",
                note = m["note"] as? String ?: ""
            )
        }
        Result.success(
            ImportData(
                cfg,
                Ledger(
                    packId = cfg.packId,
                    days = days,
                    adjustments = adjs,
                    appsPackMobile = apps("appsPackMobile"),
                    appsPackWifi = apps("appsPackWifi"),
                    appsTodayMobile = apps("appsTodayMobile"),
                    appsTodayWifi = apps("appsTodayWifi"),
                    appsTodayDate = (root["appsTodayDate"] as? String)
                        ?.let { LocalDate.parse(it) },
                    cfgSnapshot = cfg
                )
            )
        )
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Import merge: হিসাব কমানো যাবে না — দিন অনুযায়ী বড়টা (MAX-merge) */
    fun mergeImport(current: Ledger, imported: Ledger): Ledger {
        val days = current.days.toMutableMap()
        for ((date, rec) in imported.days) {
            val old = days[date]
            days[date] = if (old == null) rec else old.copy(
                mobRx = maxOf(old.mobRx, rec.mobRx),
                mobTx = maxOf(old.mobTx, rec.mobTx),
                wifiRx = maxOf(old.wifiRx, rec.wifiRx),
                wifiTx = maxOf(old.wifiTx, rec.wifiTx),
                complete = old.complete || rec.complete,
                hasData = old.hasData || rec.hasData,
                hourlyMobile = old.hourlyMobile.mapIndexed { i, v ->
                    maxOf(v, rec.hourlyMobile.getOrElse(i) { 0L })
                }
            )
        }
        val adjById = (current.adjustments + imported.adjustments).associateBy { it.id }
        return current.copy(
            days = days,
            adjustments = adjById.values.toList(),
            appsPackMobile = Engine.mergeAppsMax(current.appsPackMobile, imported.appsPackMobile),
            appsPackWifi = Engine.mergeAppsMax(current.appsPackWifi, imported.appsPackWifi)
        )
    }
}

/** ছোট recursive-descent JSON parser (object/array/string/number/bool/null) */
class JsonParser(private val text: String) {
    private var pos = 0
    fun parse(): Any? {
        val v = value()
        ws()
        if (pos != text.length) throw IllegalArgumentException("JSON-এর শেষে বাড়তি লেখা")
        return v
    }
    private fun ws() { while (pos < text.length && text[pos].isWhitespace()) pos++ }
    private fun value(): Any? {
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
