package com.primemonir.datatracker

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlin.concurrent.thread

private val WIDGET_TIME_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM, h:mm a")

class DataWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        for (id in ids) update(ctx, mgr, id)
        // পেছনে নতুন হিসাব এনে widget আবার আঁকো
        thread {
            try { Store.collect(ctx) } catch (e: Exception) { /* cache-ই থাকবে */ }
        }
    }

    companion object {
        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            Store.loadSettings(ctx) // digit language প্রয়োগ
            val cfg = Store.loadConfig(ctx)
            val total = Store.cachedLong(ctx, "cache_total_bytes")
            val today = Store.cachedLong(ctx, "cache_today_bytes")
            val remaining = Store.cachedLong(ctx, "cache_remaining_bytes")
                .let { if (it == 0L && total == 0L) cfg.limitBytesL else it }
            val safe = Store.cachedLong(ctx, "cache_safe_bytes")
            val at = Store.cachedAt(ctx)
            val pct = if (cfg.limitBytesL > 0)
                (total.toDouble() / cfg.limitBytesL * 100).toInt() else 0
            val views = RemoteViews(ctx.packageName, R.layout.widget_data)
            views.setTextViewText(R.id.widget_pack, cfg.packName)
            views.setTextViewText(R.id.widget_remaining, "বাকি ${Fmt.bytes(remaining)}")
            views.setTextViewText(
                R.id.widget_used,
                "${Fmt.bytes(total)} / ${Fmt.bn(trimNumId(cfg.limitGb))} GB · ${Fmt.bn(pct.toString())}% শেষ"
            )
            views.setTextViewText(
                R.id.widget_today,
                if (safe > 0) "আজ ${Fmt.bytes(today)} · বাজেট ${Fmt.bytes(safe)}/দিন"
                else "আজ ${Fmt.bytes(today)}"
            )
            val stale = at == 0L || System.currentTimeMillis() - at > 6L * 3600_000L
            val timeStr = if (at > 0) {
                Fmt.bn(
                    Instant.ofEpochMilli(at).atZone(DHAKA)
                        .format(WIDGET_TIME_FMT)
                )
            } else "—"
            views.setTextViewText(
                R.id.widget_updated,
                if (stale) "পুরনো হিসাব · update $timeStr" else "update $timeStr"
            )
            views.setProgressBar(R.id.widget_progress, 100, pct.coerceIn(0, 100), false)
            val pi = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pi)
            val refreshPi = PendingIntent.getBroadcast(
                ctx, 3001,
                Intent(ctx, CollectReceiver::class.java).setAction("com.primemonir.datatracker.WIDGET_REFRESH"),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_refresh, refreshPi)
            mgr.updateAppWidget(id, views)
        }
    }
}

class CollectReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_TIMEZONE_CHANGED ||
            intent.action == Intent.ACTION_TIME_CHANGED
        ) {
            Store.schedulePeriodic(ctx)
        }
        val pending = goAsync()
        thread {
            try { Store.collect(ctx) } catch (e: Exception) { /* পরের বার আবার */ }
            pending.finish()
        }
    }
}
