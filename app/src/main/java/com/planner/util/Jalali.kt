package com.planner.util

import android.icu.util.Calendar
import android.icu.util.ULocale
import com.planner.data.Event
import java.time.Instant
import java.time.ZoneId

object Jalali {
    val months = listOf("فروردین","اردیبهشت","خرداد","تیر","مرداد","شهریور","مهر","آبان","آذر","دی","بهمن","اسفند")
    val wdShort = listOf("ش","ی","د","س","چ","پ","ج")
    val wdLong = listOf("شنبه","یک‌شنبه","دوشنبه","سه‌شنبه","چهارشنبه","پنج‌شنبه","جمعه")

    private fun cal(ms: Long = System.currentTimeMillis()) =
        Calendar.getInstance(ULocale("fa_IR@calendar=persian")).also { it.timeInMillis = ms }

    data class D(val y: Int, val m: Int, val d: Int)

    fun today(): D = fromMs(System.currentTimeMillis())

    fun fromMs(ms: Long): D = cal(ms).let { D(it.get(Calendar.YEAR), it.get(Calendar.MONTH) + 1, it.get(Calendar.DAY_OF_MONTH)) }

    private fun at(y: Int, m: Int, d: Int, h: Int = 12): Calendar = cal().also {
        it.clear(); it.set(y, m - 1, d, h, 0, 0)
    }

    fun monthLen(y: Int, m: Int): Int = at(y, m, 1).getActualMaximum(Calendar.DAY_OF_MONTH)

    /** 0=Saturday ... 6=Friday */
    fun weekIdx(y: Int, m: Int, d: Int): Int = at(y, m, d).get(Calendar.DAY_OF_WEEK) % 7
    fun weekIdx(x: D) = weekIdx(x.y, x.m, x.d)

    fun plusDays(dt: D, n: Int): D {
        val c = at(dt.y, dt.m, dt.d); c.add(Calendar.DAY_OF_MONTH, n)
        return D(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    fun plusMonths(dt: D, n: Int): D {
        var t = dt.y * 12 + (dt.m - 1) + n
        return D(t / 12, t % 12 + 1, 1)
    }

    fun toMs(dt: D, hour: Int): Long = at(dt.y, dt.m, dt.d, hour).timeInMillis

    fun gregorian(dt: D): String {
        val l = Instant.ofEpochMilli(at(dt.y, dt.m, dt.d).timeInMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        return "%d/%02d/%02d".format(l.year, l.monthValue, l.dayOfMonth)
    }

    fun title(dt: D) = "${wdLong[weekIdx(dt)]} ${dt.d} ${months[dt.m - 1]} ${dt.y}"

    fun eventsOn(all: List<Event>, dt: D): List<Event> = all.filter {
        if (it.kind == "once") it.jy == dt.y && it.jm == dt.m && it.jd == dt.d
        else it.jm == dt.m && it.jd == dt.d
    }

    fun yearsText(e: Event, year: Int) =
        if (e.kind == "birthday") "${year - e.jy} سالگی" else "${year - e.jy} سال"
}
