package com.primemonir.datatracker

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.time.Instant

/** Logo tile — পুরো artwork, text crop নয়; সাদা tile dark-এও একই */
@Composable
fun PrimeLogo(size: Dp, radius: Dp = size * 0.24f) {
    Image(
        painter = painterResource(R.drawable.prime_logo),
        contentDescription = "Prime Data Tracker logo",
        modifier = Modifier.size(size).clip(RoundedCornerShape(radius))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(radius))
            .background(Color.White)
    )
}

@Composable
private fun V4Card(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .padding(18.dp),
        content = content
    )
}

private fun openUrl(ctx: Context, url: String) {
    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) { }
}

@Composable
fun AboutScreen(onCheckUpdate: () -> Unit, checking: Boolean) {
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        V4Card {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                PrimeLogo(112.dp, 28.dp)
                Spacer(Modifier.height(12.dp))
                Text("Prime Data Tracker", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "সংস্করণ ${Fmt.bn(Update.installedVersionName(ctx))} (${Fmt.bn(Update.installedVersionCode(ctx).toString())})",
                    fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Data pack-এর হিসাবরক্ষক — কত বাকি, আজ কত খরচ, এই গতিতে মেয়াদ পর্যন্ত চলবে কি না।",
                    fontSize = 13.5.sp, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(14.dp))
            Text("কী কী আছে", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            listOf(
                "নিজের ledger-এ প্রতিদিনের হিসাব — Android history সরে গেলেও মোট কমে না",
                "আজকের বাজেট, পূর্বাভাস ও আস্থার ভিত্তি সৎভাবে দেখানো",
                "App অনুযায়ী খরচ, দিনভিত্তিক chart ও heatmap (missing = ফাঁক, fake ০ নয়)",
                "CSV / JSON / PDF export, JSON import merge",
                "GitHub থেকে নিরাপদ auto-update (signer যাচাইসহ)"
            ).forEach {
                Text("• $it", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text("Privacy", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "সব হিসাব ফোনেই থাকে। Internet শুধু দিনে একবার GitHub-এ নতুন version আছে কি না " +
                    "দেখতে ব্যবহার হয় — তোমার হিসাব, app তালিকা বা ব্যক্তিগত তথ্য বাইরে যায় না। " +
                    "Ledger cloud backup-এও যায় না।",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { openUrl(ctx, "https://github.com/primemonir/Prime-Data-Tracker") },
                    modifier = Modifier.weight(1f)
                ) { Text("GitHub") }
                Button(onClick = onCheckUpdate, enabled = !checking, modifier = Modifier.weight(1f)) {
                    Text(if (checking) "Check হচ্ছে…" else "আপডেট চেক করুন")
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "License: MIT — ব্যবহার, কপি ও পরিবর্তন মুক্ত, copyright notice রাখতে হবে।",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        V4Card {
            Text("Developer", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text("Prime Monir", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            Text("Technology Builder · PRIME MONIR", fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text("কথার চেয়ে কাজেই আমার পরিচয়", fontSize = 14.sp,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(12.dp))
            listOf(
                "Website" to "https://prime-web.netlify.app",
                "YouTube" to "https://youtube.com/@pm-tech01",
                "Telegram" to "https://t.me/Primemonir"
            ).forEach { (label, url) ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .clickable { openUrl(ctx, url) }.padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(url.removePrefix("https://"), fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun DiagnosticsScreen(snapshot: Snapshot, onReconcile: () -> Unit, loading: Boolean) {
    val ctx = LocalContext.current
    var runTick by remember { mutableIntStateOf(0) }
    val ledger = remember(snapshot, runTick) { Store.currentLedger(ctx) }
    val s = snapshot.summary
    val sharedUids = remember(snapshot) {
        s.appsMobile.count { Store.packagesForUid(ctx, it.uid).size > 1 }
    }
    val checks = remember(snapshot, runTick) {
        listOf(
            "Usage access permission" to snapshot.permissionGranted,
            "Ledger file আছে" to snapshot.ledgerExists,
            "শেষ সফল হিসাব আছে" to (ledger.lastSuccessMs > 0 || s.collectedAtMs > 0),
            "Missing দিন নেই" to s.missingDays.isEmpty(),
            "Data quality ঠিক" to (s.quality == DataQuality.OK),
            "Pack config বৈধ" to snapshot.cfg.isValid(),
            "Update signer pin আছে" to Update.PINNED_SIGNER_SHA256.isNotEmpty()
        )
    }
    fun row(label: String, value: String) = label to value
    val rows = listOf(
        row("হিসাবের উৎস", s.source),
        row("Data quality", s.quality.name + (s.qualityNote?.let { " — $it" } ?: "")),
        row("শেষ সফল update", if (s.collectedAtMs > 0)
            Instant.ofEpochMilli(s.collectedAtMs).atZone(DHAKA).toString() else "—"),
        row("শেষ চেষ্টা", if (ledger.lastAttemptMs > 0)
            Instant.ofEpochMilli(ledger.lastAttemptMs).atZone(DHAKA).toString() else "—"),
        row("শেষ পুরো যাচাই (reconcile)", if (ledger.lastReconcileMs > 0)
            Instant.ofEpochMilli(ledger.lastReconcileMs).atZone(DHAKA).toString() else "এখনো হয়নি"),
        row("Ledger-এ দিন", Fmt.bn(ledger.days.size.toString())),
        row("Missing দিন", Fmt.bn(s.missingDays.size.toString())),
        row("Bucket সংখ্যা (শেষ collect)", Fmt.bn(s.bucketCount.toString())),
        row("হিসাবের বাইরে (unattributed)", Fmt.bytes(s.unattributedMobile)),
        row("Shared UID app", Fmt.bn(sharedUids.toString())),
        row("Prediction ভিত্তি", V4Insights.forecastBasis(s, snapshot.plan) ?: "পর্যাপ্ত তথ্য নেই"),
        row("App version", "${Update.installedVersionName(ctx)} (${Update.installedVersionCode(ctx)})"),
        row("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"),
        row("Device", "${Build.MANUFACTURER} ${Build.MODEL}")
    )
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        V4Card {
            Text("Diagnostics Center", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text("হিসাব নিয়ে সন্দেহ হলে নিজে যাচাই করো — সব মান আসল।",
                fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Button(onClick = { runTick++ }, modifier = Modifier.fillMaxWidth()) {
                Text("Run Diagnostics")
            }
            Spacer(Modifier.height(8.dp))
            checks.forEach { (label, ok) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Text(if (ok) "✓" else "!", color = if (ok) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(10.dp))
                    Text(label, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                    Text(if (ok) "ঠিক আছে" else "মনোযোগ দরকার", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        V4Card {
            rows.forEach { (label, value) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f))
                    Text(value, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onReconcile, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Text(if (loading) "যাচাই চলছে…" else "পুরো হিসাব যাচাই করো (Reconcile)")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val report = buildString {
                        append("Prime Data Tracker diagnostics\n")
                        rows.forEach { (l, v) -> append("$l: $v\n") }
                        checks.forEach { (l, ok) -> append("$l: ${if (ok) "OK" else "CHECK"}\n") }
                    }
                    val cm = ctx.getSystemService(ClipboardManager::class.java)
                    cm?.setPrimaryClip(ClipData.newPlainText("diagnostics", report))
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Diagnostic report copy করো") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun WizardScreen(
    snapshot: Snapshot,
    onDone: (AppSettings) -> Unit,
    onSettings: (AppSettings) -> Unit,
    onPackSaved: () -> Unit
) {
    val ctx = LocalContext.current
    var step by remember { mutableIntStateOf(snapshot.settings.wizardStep.coerceIn(0, 5)) }
    var packName by remember { mutableStateOf(snapshot.cfg.packName) }
    var limitText by remember { mutableStateOf(trimNumId(snapshot.cfg.limitGb)) }
    var priceText by remember { mutableStateOf(trimNumId(snapshot.cfg.price)) }
    var daysText by remember { mutableStateOf("30") }
    var notif by remember { mutableStateOf(snapshot.settings.notifications) }
    fun go(next: Int) {
        step = next
        onSettings(snapshot.settings.copy(wizardStep = next))
    }
    fun finish() = onDone(snapshot.settings.copy(
        wizardDone = true, wizardStep = 0, notifications = notif))
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(6) { i ->
                Box(
                    Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp))
                        .background(if (i <= step) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHigh)
                )
            }
        }
        when (step) {
            0 -> V4Card {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    PrimeLogo(96.dp, 24.dp)
                    Spacer(Modifier.height(14.dp))
                    Text("Prime Data Tracker", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Data pack-এর হিসাবরক্ষক। সব হিসাব ফোনেই থাকে, বাইরে যায় না।",
                        fontSize = 13.5.sp, textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(16.dp))
                Button(onClick = { go(1) }, modifier = Modifier.fillMaxWidth()) { Text("শুরু করো") }
            }
            1 -> V4Card {
                Text("Usage access permission", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "কোন app কত data খরচ করেছে জানতে এই অনুমতি লাগবে। " +
                        "না দিলে app-ভিত্তিক হিসাব দেখা যাবে না।",
                    fontSize = 13.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        try { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                        catch (_: Exception) { }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Permission দাও") }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { go(0) }, modifier = Modifier.weight(1f)) { Text("ফিরে যাও") }
                    Button(onClick = { go(2) }, modifier = Modifier.weight(1f)) { Text("পরের ধাপ") }
                }
            }
            2 -> V4Card {
                Text("Pack setup", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(packName, { packName = it }, label = { Text("Pack-এর নাম") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(limitText, { limitText = it }, label = { Text("মোট data (GB)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(priceText, { priceText = it }, label = { Text("দাম (৳)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(daysText, { daysText = it }, label = { Text("মেয়াদ (দিন)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                val limit = limitText.toDoubleOrNull() ?: 0.0
                val days = daysText.toLongOrNull() ?: 0L
                val valid = limit > 0 && days in 1..365
                if (!valid) Text("মোট data ও মেয়াদ ঠিক করে দাও",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { go(3) }, modifier = Modifier.weight(1f)) { Text("পরে করব") }
                    Button(
                        enabled = valid,
                        onClick = {
                            val now = System.currentTimeMillis()
                            val cfg = snapshot.cfg.copy(
                                packName = packName.ifBlank { "Robi Pack" },
                                limitGb = limit,
                                warnGb = limit * 0.8, dangerGb = limit * 0.9,
                                price = priceText.toDoubleOrNull() ?: 0.0,
                                startMs = now, expiryMs = now + days * 86400000L
                            )
                            Store.saveConfig(ctx, cfg)
                            onPackSaved()
                            go(3)
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Save করে এগোও") }
                }
            }
            3 -> V4Card {
                Text("সতর্কতা notification", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("বাজেট পার হলে বা data শেষের পথে গেলে জানিয়ে দেবে।",
                    fontSize = 13.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Alert notification", modifier = Modifier.weight(1f), fontSize = 14.sp)
                    Switch(checked = notif, onCheckedChange = { notif = it })
                }
                Spacer(Modifier.height(14.dp))
                Button(onClick = { go(4) }, modifier = Modifier.fillMaxWidth()) { Text("পরের ধাপ") }
            }
            4 -> V4Card {
                Text("হোম স্ক্রিনে widget", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "বাকি ${Fmt.bytes(snapshot.plan.remaining)} · আজ ${Fmt.bytes(snapshot.summary.todayMobile)}",
                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { go(5) }, modifier = Modifier.weight(1f)) { Text("পরে") }
                    Button(onClick = { go(5) }, modifier = Modifier.weight(1f)) { Text("ঠিক আছে") }
                }
                Text("Widget যোগ করতে drawer বা Settings থেকে \"হোম স্ক্রিনে widget\" বেছে নাও।",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp))
            }
            else -> V4Card {
                Text("হিসাব শুরু হয়েছে", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Text(
                    "বাকি ${Fmt.bytes(snapshot.plan.remaining)} · নিরাপদ বাজেট ${Fmt.bytes(snapshot.plan.safePerDay)}/দিন",
                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) { Text("হোমে যাও") }
            }
        }
        if (step in 1..4) {
            TextButton(onClick = { finish() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("পরে করব — সরাসরি হোমে যাও")
            }
        }
    }
}

/** PDF report (Android PdfDocument, কোনো library নয়) */
object PdfExport {
    fun write(ctx: Context, snapshot: Snapshot): File {
        val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "prime-data-report.pdf")
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val canvas = page.canvas
        val title = Paint().apply { textSize = 22f; isFakeBoldText = true }
        val body = Paint().apply { textSize = 13f }
        var y = 60f
        fun line(text: String, paint: Paint = body, gap: Float = 24f) {
            canvas.drawText(text, 48f, y, paint); y += gap
        }
        val cfg = snapshot.cfg; val s = snapshot.summary; val p = snapshot.plan
        line("Prime Data Tracker", title, 34f)
        line(cfg.packName)
        line("Used: ${Fmt.bytes(s.totalMobile)} / ${trimNumId(cfg.limitGb)} GB (${Fmt.pct(p.pctUsed)})")
        line("Remaining: ${Fmt.bytes(p.remaining)}")
        line("Today: ${Fmt.bytes(s.todayMobile)}  Budget/day: ${Fmt.bytes(p.safePerDay)}")
        line("WiFi total: ${Fmt.bytes(s.totalWifi)}")
        line("Status: ${Plan.statusLabel(p.status)}  Confidence: ${p.confidence}")
        y += 12f
        line("Top apps (mobile)", Paint().apply { textSize = 15f; isFakeBoldText = true }, 28f)
        s.appsMobile.take(15).forEach { app ->
            if (y > 790f) return@forEach
            line("${app.name}: ${Fmt.bytes(app.total)}")
        }
        doc.finishPage(page)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }
}
