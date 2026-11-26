package com.planner.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.planner.R
import com.planner.data.Jobs
import com.planner.data.Repo
import com.planner.ui.MainActivity
import com.planner.util.Jalali

private fun open(c: Context) =
    PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

fun refreshWidgets(c: Context) {
    val m = AppWidgetManager.getInstance(c)
    listOf(ClockWidgetProvider::class.java, CalendarWidgetProvider::class.java, WeekWidgetProvider::class.java).forEach { cls ->
        val ids = m.getAppWidgetIds(ComponentName(c, cls))
        if (ids.isNotEmpty()) c.sendBroadcast(
            Intent(c, cls).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        )
    }
}

class ClockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            val v = RemoteViews(c.packageName, R.layout.widget_clock)
            v.setTextViewText(R.id.date, Jalali.title(Jalali.today()))
            v.setOnClickPendingIntent(R.id.root, open(c))
            m.updateAppWidget(id, v)
        }
    }
}

class CalendarWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        val t = Jalali.today()
        val ev = Repo.dao(c).events()
        val first = Jalali.weekIdx(t.y, t.m, 1)
        val len = Jalali.monthLen(t.y, t.m)
        for (id in ids) {
            val v = RemoteViews(c.packageName, R.layout.widget_calendar)
            v.setTextViewText(R.id.title, "${Jalali.months[t.m - 1]} ${t.y}")
            for (i in 0 until 42) {
                val rid = c.resources.getIdentifier("d$i", "id", c.packageName)
                val day = i - first + 1
                if (day < 1 || day > len) {
                    v.setTextViewText(rid, ""); v.setInt(rid, "setBackgroundResource", 0); continue
                }
                val has = Jalali.eventsOn(ev, Jalali.D(t.y, t.m, day)).isNotEmpty()
                val fri = i % 7 == 6
                v.setTextViewText(rid, day.toString() + if (has) "•" else "")
                v.setTextColor(rid, if (day == t.d) Color.WHITE else if (fri) Color.parseColor("#ff8f8f") else Color.parseColor("#eef2ff"))
                v.setInt(rid, "setBackgroundResource", if (day == t.d) R.drawable.today_bg else 0)
            }
            v.setOnClickPendingIntent(R.id.root, open(c))
            m.updateAppWidget(id, v)
        }
    }
}

class WeekWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        val t = Jalali.today()
        val todayIdx = Jalali.weekIdx(t)
        val start = Jalali.plusDays(t, -todayIdx)
        val all = Repo.dao(c).slots()
        for (id in ids) {
            val v = RemoteViews(c.packageName, R.layout.widget_week)
            for (i in 0 until 7) {
                val d = Jalali.plusDays(start, i)
                val rid = c.resources.getIdentifier("w$i", "id", c.packageName)
                val slots = all.filter { it.day == i }.sortedBy { it.start }
                val txt = StringBuilder("${Jalali.wdLong[i]} ${d.d} ${Jalali.months[d.m - 1]}  ")
                if (slots.isEmpty()) txt.append("بدون برنامه")
                else txt.append(slots.joinToString(" ، ") { "${Jobs.of(it.job).name} %02d–%02d".format(it.start, it.end) })
                v.setTextViewText(rid, txt.toString())
                v.setTextColor(rid, if (i == todayIdx) Color.parseColor("#8fb0ff") else if (i == 6) Color.parseColor("#ff8f8f") else Color.parseColor("#eef2ff"))
            }
            v.setOnClickPendingIntent(R.id.root, open(c))
            m.updateAppWidget(id, v)
        }
    }
}
