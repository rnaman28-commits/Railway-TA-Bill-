package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

object RailwayFormatters {

    fun currentYearMonth(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun currentIsoDate(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun currentTimeDisplay(): String =
        SimpleDateFormat("dd/MM/yyyy, hh:mm a", Locale.US).format(Date())

    fun isoToUtcMillis(iso: String): Long? {
        val parts = iso.trim().split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31) return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, m - 1, d, 0, 0, 0)
        }
        return cal.timeInMillis
    }

    fun utcMillisToIso(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(millis))
    }

    fun escHtml(s: String?): String = buildString {
        (s ?: "").forEach { c ->
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(c)
            }
        }
    }

    fun formatMonthName(ym: String): String {
        val parts = ym.split("-")
        if (parts.size != 2) return ym
        val names = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
        val mIdx = parts[1].toIntOrNull()?.minus(1) ?: return ym
        val monthName = names.getOrNull(mIdx) ?: parts[1]
        return "$monthName ${parts[0]}"
    }

    fun formatHindiMonth(ym: String): String {
        val parts = ym.split("-")
        if (parts.size != 2) return ""
        val hindi = listOf(
            "जनवरी", "फरवरी", "मार्च", "अप्रैल", "मई", "जून",
            "जुलाई", "अगस्त", "सितम्बर", "अक्टूबर", "नवम्बर", "दिसम्बर"
        )
        val mIdx = parts[1].toIntOrNull()?.minus(1) ?: return ""
        return hindi.getOrNull(mIdx) ?: ""
    }

    fun formatDocxDate(iso: String): String {
        val parts = iso.split("-")
        return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else iso
    }

    fun formatShortDate(iso: String): String {
        val parts = iso.split("-")
        return if (parts.size == 3 && parts[0].length >= 4) {
            "${parts[2]}-${parts[1]}-${parts[0].takeLast(2)}"
        } else iso
    }

    fun parseTimeToMinutes(time: String?): Int? {
        val raw = time?.trim()?.uppercase(Locale.US)?.takeIf { it.isNotBlank() } ?: return null
        val isPm = raw.endsWith("PM")
        val isAm = raw.endsWith("AM")
        val cleaned = raw.removeSuffix("PM").removeSuffix("AM").trim()
        val parts = cleaned.split(":")
        if (parts.size != 2) return null
        var h = parts[0].trim().toIntOrNull() ?: return null
        val m = parts[1].trim().toIntOrNull() ?: return null
        if (m !in 0..59) return null
        if (isPm || isAm) {
            if (h !in 1..12) return null
            if (isAm && h == 12) h = 0
            if (isPm && h != 12) h += 12
        } else {
            if (h !in 0..23) return null
        }
        return h * 60 + m
    }

    fun autoCalcTaSlab(dep: String, arr: String): Double? {
        val depMins = parseTimeToMinutes(dep) ?: return null
        val arrMins = parseTimeToMinutes(arr) ?: return null
        var mins = arrMins - depMins
        if (mins < 0) mins += 24 * 60
        val hrs = mins / 60.0
        return when {
            hrs > 12.0 -> 1.0
            hrs >= 6.0 -> 0.7
            else -> 0.3
        }
    }

    fun numberToIndianWords(value: Double): String {
        var n = value.roundToInt()
        if (n <= 0) return "Rupees Zero Only"
        val words = convertIndianInt(n)
        return "Rupees $words Only"
    }

    fun numberToUpperWordsNoRupees(value: Double): String {
        val n = value.roundToInt()
        if (n <= 0) return "ZERO"
        return convertIndianInt(n).uppercase(Locale.US)
    }

    private fun convertIndianInt(number: Int): String {
        var n = number
        val a = listOf(
            "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten",
            "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen"
        )
        val b = listOf("", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety")

        fun under(x: Int): String = if (x < 20) a[x] else {
            b[x / 10] + if (x % 10 != 0) " ${a[x % 10]}" else ""
        }

        fun group(x: Int): String = if (x >= 100) {
            "${a[x / 100]} Hundred ${under(x % 100)}".trim()
        } else under(x)

        val units = listOf("Crore" to 10_000_000, "Lakh" to 100_000, "Thousand" to 1_000, "" to 1)
        val sb = StringBuilder()
        for ((label, v) in units) {
            val q = n / v
            if (q > 0) {
                sb.append(group(q))
                if (label.isNotEmpty()) sb.append(" ").append(label)
                sb.append(" ")
                n %= v
            }
        }
        return sb.toString().trim()
    }
}
