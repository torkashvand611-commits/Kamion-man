package com.example.util

import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class JalaliDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) : Comparable<JalaliDate> {

    override fun compareTo(other: JalaliDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun formatNumeric(): String {
        val m = month.toString().padStart(2, '0')
        val d = day.toString().padStart(2, '0')
        return "${year}/$m/$d".toPersianDigits()
    }

    fun formatReadable(): String {
        return "${day.toString().toPersianDigits()} ${JalaliCalendar.monthName(month)} ${year.toString().toPersianDigits()}"
    }

    fun formatDayMonth(): String {
        return "${day.toString().toPersianDigits()} ${JalaliCalendar.monthName(month)}"
    }
}

object JalaliCalendar {

    private val persianMonths = listOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    val weekdayShortNames = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
    val weekdayFullNames = listOf(
        "شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه"
    )

    fun monthName(month: Int): String = persianMonths.getOrElse(month - 1) { "" }

    fun isJalaliLeap(year: Int): Boolean {
        val breaks = intArrayOf(
            -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181,
            1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
        )
        var jp = breaks[0]
        var jump = 0
        for (i in 1 until breaks.size) {
            val jm = breaks[i]
            jump = jm - jp
            if (year < jm) break
            jp = jm
        }
        var n = year - jp
        if (jump - n < 6) n = n - jump + ((jump + 4) / 33) * 33
        var leap = ((n + 1) % 33 - 1) % 4
        if (leap == -1) leap = 4
        return leap == 0
    }

    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        in 1..6 -> 31
        in 7..11 -> 30
        12 -> if (isJalaliLeap(year)) 30 else 29
        else -> 30
    }

    fun fromMillis(millis: Long): JalaliDate {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun toMillis(date: JalaliDate, hour: Int = 12, minute: Int = 0): Long {
        val (gy, gm, gd) = jalaliToGregorian(date.year, date.month, date.day)
        return Calendar.getInstance().apply {
            set(gy, gm - 1, gd, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun today(): JalaliDate = fromMillis(System.currentTimeMillis())

    fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun daysBetween(fromMillis: Long, toMillis: Long): Int {
        val startCal = Calendar.getInstance().apply {
            timeInMillis = fromMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance().apply {
            timeInMillis = toMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diff = endCal.timeInMillis - startCal.timeInMillis
        return TimeUnit.MILLISECONDS.toDays(diff).toInt()
    }

    /**
     * Returns weekday index where 0 = Saturday (شنبه) ... 6 = Friday (جمعه)
     */
    fun weekdayIndex(date: JalaliDate): Int {
        val (gy, gm, gd) = jalaliToGregorian(date.year, date.month, date.day)
        val cal = Calendar.getInstance().apply {
            set(gy, gm - 1, gd, 12, 0, 0)
        }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> 0
            Calendar.SUNDAY -> 1
            Calendar.MONDAY -> 2
            Calendar.TUESDAY -> 3
            Calendar.WEDNESDAY -> 4
            Calendar.THURSDAY -> 5
            Calendar.FRIDAY -> 6
            else -> 0
        }
    }

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return JalaliDate(jy, jm, jd)
    }

    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        val jyAdj = jy + 1595
        var days = -355668 + (365 * jyAdj) + ((jyAdj / 33) * 8) + (((jyAdj % 33) + 3) / 4) +
            jd + if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            days--
            gy += 100 * (days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val salA = intArrayOf(
            0, 31, if ((gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)) 29 else 28,
            31, 30, 31, 30, 31, 31, 30, 31, 30, 31
        )
        var gm = 0
        while (gm < 13 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return Triple(gy, gm, gd)
    }
}

fun String.toPersianDigits(): String {
    val persian = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    val sb = StringBuilder(length)
    for (ch in this) {
        if (ch in '0'..'9') {
            sb.append(persian[ch - '0'])
        } else {
            sb.append(ch)
        }
    }
    return sb.toString()
}

fun String.toEnglishDigits(): String {
    val sb = StringBuilder(length)
    for (ch in this) {
        when (ch) {
            in '۰'..'۹' -> sb.append(('0' + (ch - '۰')))
            in '٠'..'٩' -> sb.append(('0' + (ch - '٠')))
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

fun formatNumber(value: Long): String {
    val nf = NumberFormat.getNumberInstance(Locale.US)
    return nf.format(value).toPersianDigits()
}

fun formatNumber(value: Int): String = formatNumber(value.toLong())

fun formatToman(amount: Long): String {
    val sign = if (amount < 0) "−" else ""
    return "$sign${formatNumber(abs(amount))} تومان"
}

fun formatTomanShort(amount: Long): String {
    val absAmt = abs(amount)
    val sign = if (amount < 0) "−" else ""
    return when {
        absAmt >= 1_000_000_000L -> {
            val valStr = String.format(Locale.US, "%.1f", absAmt / 1_000_000_000.0).removeSuffix(".0")
            "$sign${valStr.toPersianDigits()} میلیارد"
        }
        absAmt >= 1_000_000L -> {
            val valStr = String.format(Locale.US, "%.1f", absAmt / 1_000_000.0).removeSuffix(".0")
            "$sign${valStr.toPersianDigits()} م"
        }
        absAmt >= 1_000L -> {
            val valStr = (absAmt / 1_000L).toString()
            "$sign${valStr.toPersianDigits()} هـ"
        }
        else -> "$sign${absAmt.toString().toPersianDigits()}"
    }
}

fun formatKm(km: Long): String = "${formatNumber(km)} کیلومتر"
