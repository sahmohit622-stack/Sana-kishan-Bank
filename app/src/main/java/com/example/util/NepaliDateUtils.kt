package com.example.util

import java.util.*

/**
 * High-accuracy Bikram Sambat (B.S.) date and Nepal timezone (Asia/Kathmandu) time converter.
 * Supports BS 2000 to BS 2090.
 */
object NepaliDateUtils {

    // Number of days in each month for Nepali years 2000 to 2090
    // Index 0: Year, Index 1-12: Days in months Baisakh to Chaitra
    private val nepaliMonthDays = arrayOf(
        intArrayOf(2000, 30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        intArrayOf(2001, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2002, 31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        intArrayOf(2003, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        intArrayOf(2004, 30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        intArrayOf(2005, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2006, 31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        intArrayOf(2007, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        intArrayOf(2008, 31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 29, 31),
        intArrayOf(2009, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2010, 31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        intArrayOf(2011, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        intArrayOf(2012, 31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        intArrayOf(2013, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2014, 31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        intArrayOf(2015, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        intArrayOf(2016, 31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        intArrayOf(2017, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2018, 31, 32, 31, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        intArrayOf(2019, 31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        intArrayOf(2020, 31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2021, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2022, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        intArrayOf(2023, 31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        intArrayOf(2024, 31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2025, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2026, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        intArrayOf(2027, 30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        intArrayOf(2028, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2029, 31, 31, 32, 31, 32, 30, 30, 29, 30, 29, 30, 30),
        intArrayOf(2030, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        intArrayOf(2031, 30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        intArrayOf(2032, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2033, 31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        intArrayOf(2034, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        intArrayOf(2035, 30, 32, 31, 32, 31, 31, 29, 30, 30, 29, 29, 31),
        intArrayOf(2036, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2037, 31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        intArrayOf(2038, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        intArrayOf(2039, 31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        intArrayOf(2040, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2041, 31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        intArrayOf(2042, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        intArrayOf(2043, 31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        intArrayOf(2044, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2045, 31, 32, 31, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        intArrayOf(2046, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        intArrayOf(2047, 31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2048, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2049, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        intArrayOf(2050, 31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        intArrayOf(2051, 31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2052, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2053, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        intArrayOf(2054, 31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        intArrayOf(2055, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2056, 31, 31, 32, 31, 32, 30, 30, 29, 30, 29, 30, 30),
        intArrayOf(2057, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        intArrayOf(2058, 30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        intArrayOf(2059, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2060, 31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        intArrayOf(2061, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        intArrayOf(2062, 30, 32, 31, 32, 31, 31, 29, 30, 29, 30, 29, 31),
        intArrayOf(2063, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2064, 31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        intArrayOf(2065, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        intArrayOf(2066, 31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 29, 31),
        intArrayOf(2067, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2068, 31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        intArrayOf(2069, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        intArrayOf(2070, 31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        intArrayOf(2071, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2072, 31, 32, 31, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        intArrayOf(2073, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        intArrayOf(2074, 31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2075, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2076, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        intArrayOf(2077, 31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        intArrayOf(2078, 31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2079, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2080, 31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        intArrayOf(2081, 31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        intArrayOf(2082, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2083, 31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        intArrayOf(2084, 31, 31, 32, 31, 31, 30, 30, 30, 29, 30, 30, 30),
        intArrayOf(2085, 31, 32, 31, 32, 30, 31, 30, 30, 29, 30, 30, 30),
        intArrayOf(2086, 30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 30, 30),
        intArrayOf(2087, 31, 31, 32, 31, 31, 31, 30, 30, 29, 30, 30, 30),
        intArrayOf(2088, 30, 31, 32, 32, 30, 31, 30, 30, 29, 30, 30, 30),
        intArrayOf(2089, 30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 30, 30),
        intArrayOf(2090, 30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 30, 30),
    )

    private val nepaliMonthsNepali = arrayOf(
        "बैशाख", "जेठ", "असार", "साउन", "भदौ", "असोज",
        "कात्तिक", "मंसिर", "पुष", "माघ", "फागुन", "चैत"
    )

    private val nepaliDigits = arrayOf('०', '१', '२', '३', '४', '५', '६', '७', '८', '९')

    fun toNepaliDigits(input: String): String {
        val sb = StringBuilder()
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(nepaliDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Converts Gregorian Date to accurate Nepali Bikram Sambat (B.S.) Date.
     * Calculated in Asia/Kathmandu timezone.
     */
    fun getNepaliDate(date: Date = Date()): String {
        val tz = TimeZone.getTimeZone("Asia/Kathmandu")
        val cal = Calendar.getInstance(tz)
        cal.time = date

        val gYear = cal.get(Calendar.YEAR)
        val gMonth = cal.get(Calendar.MONTH) // 0-indexed
        val gDay = cal.get(Calendar.DAY_OF_MONTH)

        // Epoch: 2000-01-01 BS = 1943-04-14 AD (Epoch base day 0 is 1943-04-13 UTC)
        val baseCal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        baseCal.set(1943, Calendar.APRIL, 13, 0, 0, 0)
        baseCal.set(Calendar.MILLISECOND, 0)

        val targetCal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        targetCal.set(gYear, gMonth, gDay, 0, 0, 0)
        targetCal.set(Calendar.MILLISECOND, 0)

        val diffMillis = targetCal.timeInMillis - baseCal.timeInMillis
        var daysPassed = (diffMillis / (24L * 60 * 60 * 1000)).toInt()

        if (daysPassed <= 0) return "Before 2000 BS"

        var nepYear = 2000
        var nepMonth = 1
        var nepDay = 1

        var yearIdx = 0
        while (yearIdx < nepaliMonthDays.size) {
            val daysInYear = nepaliMonthDays[yearIdx].slice(1..12).sum()
            if (daysPassed <= daysInYear) {
                nepYear = nepaliMonthDays[yearIdx][0]
                break
            }
            daysPassed -= daysInYear
            yearIdx++
        }

        if (yearIdx >= nepaliMonthDays.size) return "After 2090 BS"

        var monthIdx = 1
        while (monthIdx <= 12) {
            val daysInMonth = nepaliMonthDays[yearIdx][monthIdx]
            if (daysPassed <= daysInMonth) {
                nepMonth = monthIdx
                nepDay = daysPassed
                break
            }
            daysPassed -= daysInMonth
            monthIdx++
        }

        val monthName = nepaliMonthsNepali[nepMonth - 1]
        return "$monthName $nepDay, $nepYear"
    }

    /**
     * Formats time in authentic Nepal timezone (Asia/Kathmandu).
     * e.g., बिहान ०९:३० बजे / दिउँसो ०२:४५ बजे / साँझ ०६:१५ बजे / राति ०९:०० बजे
     */
    fun getNepaliTime(date: Date = Date()): String {
        val tz = TimeZone.getTimeZone("Asia/Kathmandu")
        val cal = Calendar.getInstance(tz)
        cal.time = date

        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)

        val period = when (hour24) {
            in 4..11 -> "बिहान"
            12 -> "मध्यान्ह"
            in 13..16 -> "दिउँसो"
            in 17..19 -> "साँझ"
            else -> "राति"
        }

        val displayHour = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }

        val timeStr = String.format("%02d:%02d", displayHour, minute)
        return "$period $timeStr बजे"
    }

    /**
     * Complete Nepali Date and Time string.
     */
    fun getFullNepaliDateTime(date: Date = Date()): String {
        return "${getNepaliDate(date)} ${getNepaliTime(date)}"
    }
}
