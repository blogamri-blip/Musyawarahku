package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class DateQuickFilter(val label: String) {
    ALL("Semua"),
    TODAY("Hari Ini"),
    THIS_WEEK("Minggu Ini"),
    THIS_MONTH("Bulan Ini"),
    CUSTOM("Pilih Tanggal")
}

object DateUtils {
    private val idLocale: Locale = Locale.forLanguageTag("id-ID")

    fun todayDateKey(): Long {
        val cal = Calendar.getInstance()
        return calendarToDateKey(cal)
    }

    fun calendarToDateKey(cal: Calendar): Long {
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return year * 10000L + month * 100L + day
    }

    fun millisToDateKey(utcMillis: Long): Long {
        // Material3 DatePicker returns UTC midnight millis
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = utcMillis
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return year * 10000L + month * 100L + day
    }

    fun dateKeyToUtcMillis(dateKey: Long): Long {
        val year = (dateKey / 10000L).toInt()
        val month = ((dateKey % 10000L) / 100L).toInt() - 1
        val day = (dateKey % 100L).toInt()
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.clear()
        cal.set(year, month, day, 0, 0, 0)
        return cal.timeInMillis
    }

    fun dateKeyToLocalCalendar(dateKey: Long): Calendar {
        val year = (dateKey / 10000L).toInt()
        val month = ((dateKey % 10000L) / 100L).toInt() - 1
        val day = (dateKey % 100L).toInt()
        return Calendar.getInstance().apply {
            clear()
            set(year, month, day, 12, 0, 0)
        }
    }

    fun formatFullIndonesianDate(dateKey: Long): String {
        val cal = dateKeyToLocalCalendar(dateKey)
        val sdf = SimpleDateFormat("EEEE, d MMMM yyyy", idLocale)
        return sdf.format(cal.time)
    }

    fun formatMediumDate(dateKey: Long): String {
        val cal = dateKeyToLocalCalendar(dateKey)
        val sdf = SimpleDateFormat("d MMM yyyy", idLocale)
        return sdf.format(cal.time)
    }

    fun formatDayNumber(dateKey: Long): String {
        val day = (dateKey % 100L).toInt()
        return day.toString().padStart(2, '0')
    }

    fun formatMonthShort(dateKey: Long): String {
        val cal = dateKeyToLocalCalendar(dateKey)
        val sdf = SimpleDateFormat("MMM", idLocale)
        return sdf.format(cal.time).uppercase(idLocale)
    }

    fun formatYear(dateKey: Long): String {
        return (dateKey / 10000L).toString()
    }

    fun formatTimestamp(epochMs: Long): String {
        val sdf = SimpleDateFormat("d MMM yyyy, HH:mm", idLocale)
        return sdf.format(Date(epochMs))
    }

    fun getQuickFilterRange(filter: DateQuickFilter): Pair<Long?, Long?> {
        val today = Calendar.getInstance()
        return when (filter) {
            DateQuickFilter.ALL -> null to null
            DateQuickFilter.TODAY -> {
                val key = calendarToDateKey(today)
                key to key
            }
            DateQuickFilter.THIS_WEEK -> {
                val start = (today.clone() as Calendar).apply {
                    firstDayOfWeek = Calendar.MONDAY
                    set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                }
                val end = (start.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, 6)
                }
                calendarToDateKey(start) to calendarToDateKey(end)
            }
            DateQuickFilter.THIS_MONTH -> {
                val start = (today.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val end = (today.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                calendarToDateKey(start) to calendarToDateKey(end)
            }
            DateQuickFilter.CUSTOM -> null to null
        }
    }
}
