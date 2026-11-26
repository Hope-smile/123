package com.planner.util

import android.app.*
import android.content.*
import androidx.core.app.NotificationCompat
import com.planner.R
import com.planner.data.*
import com.planner.ui.MainActivity

object Scheduler {
    const val CH = "planner"
    data class N(val at: Long, val title: String, val body: String)

    private fun channel(c: Context) {
        c.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CH, "یادآوری‌ها", NotificationManager.IMPORTANCE_HIGH))
    }

    fun show(c: Context, id: Int, title: String, body: String) {
        channel(c)
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, CH)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title).setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH).build()
        try { c.getSystemService(NotificationManager::class.java).notify(id, n) } catch (_: SecurityException) {}
    }

    private fun pi(c: Context, i: Int, title: String, body: String): PendingIntent {
        val it = Intent(c, AlarmReceiver::class.java).putExtra("t", title).putExtra("b", body).putExtra("id", 5000 + i)
        return PendingIntent.getBroadcast(c, 1000 + i, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun hh(h: Int) = "%02d:00".format(h)

    /** All notifications due in the coming weeks, computed from current data and settings. */
    fun build(c: Context): List<N> {
        val dao = Repo.dao(c)
        val ev = dao.events(); val slots = dao.slots()
        val annOn = Settings.bool(c, Settings.ANN_ON, true)
        val annDays = Settings.int(c, Settings.ANN_DAYS, 3)
        val annHour = Settings.int(c, Settings.ANN_HOUR, 9)
        val wkOn = Settings.bool(c, Settings.WK_ON, true)
        val wkHours = Settings.int(c, Settings.WK_HOURS, 2)
        val digOn = Settings.bool(c, Settings.DIG_ON, true)
        val digHour = Settings.int(c, Settings.DIG_HOUR, 8)
        val now = System.currentTimeMillis()
        val out = ArrayList<N>()
        var day = Jalali.today()
        for (off in 0..37) {
            if (off > 0) day = Jalali.plusDays(day, 1)
            val wd = Jalali.weekIdx(day)
            val todays = slots.filter { it.day == wd }.sortedBy { it.start }
            val evs = Jalali.eventsOn(ev, day)
            if (digOn && off <= 13) {
                val at = Jalali.toMs(day, digHour)
                if (at > now) {
                    val lines = ArrayList<String>()
                    evs.forEach { lines += if (it.kind == "once") it.title else "${it.title} (${Jalali.yearsText(it, day.y)})" }
                    todays.forEach { lines += "${Jobs.of(it.job).name} ${hh(it.start)}–${hh(it.end)}" }
                    out += N(at, "برنامهٔ امروز", if (lines.isEmpty()) "برنامه‌ای برای امروز نیست" else lines.joinToString("\n"))
                }
            }
            if (wkOn && off <= 30) todays.forEach { s ->
                val at = Jalali.toMs(day, s.start) - wkHours * 3_600_000L
                if (at > now) out += N(at, "شیفت ${Jobs.of(s.job).name}",
                    "ساعت ${hh(s.start)} تا ${hh(s.end)} (${Jalali.title(day)})")
            }
            if (annOn) evs.filter { it.kind != "once" }.forEach { e ->
                val at = Jalali.toMs(Jalali.plusDays(day, -annDays), annHour)
                if (at > now) out += N(at, if (e.kind == "birthday") "تولد نزدیک است" else "مناسبت نزدیک است",
                    "${e.title} — ${Jalali.yearsText(e, day.y)}، $annDays روز دیگر (${day.d} ${Jalali.months[day.m - 1]})")
            }
        }
        return out.sortedBy { it.at }.take(150)
    }

    fun reschedule(c: Context) {
        val app = c.applicationContext
        val am = app.getSystemService(AlarmManager::class.java)
        val p = app.getSharedPreferences("planner", Context.MODE_PRIVATE)
        for (i in 0 until p.getInt("alarmCount", 0)) am.cancel(pi(app, i, "", ""))
        val list = build(app)
        val exact = am.canScheduleExactAlarms()
        list.forEachIndexed { i, n ->
            val x = pi(app, i, n.title, n.body)
            try {
                if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, n.at, x)
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, n.at, x)
            } catch (_: SecurityException) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, n.at, x) }
        }
        p.edit().putInt("alarmCount", list.size).apply()
    }

    /** Call after any data/settings change. */
    fun changed(c: Context) {
        reschedule(c)
        com.planner.widget.refreshWidgets(c)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Scheduler.show(c, i.getIntExtra("id", 1), i.getStringExtra("t") ?: "", i.getStringExtra("b") ?: "")
        Scheduler.reschedule(c)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { Scheduler.changed(c) }
}
