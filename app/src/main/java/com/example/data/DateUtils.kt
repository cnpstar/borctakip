package com.example.data

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

data class DateParts(
    val year: Int,
    val month: Int, // 1..12
    val day: Int,   // 1..31
)

data class YearMonthKey(
    val year: Int,
    val month: Int, // 1..12
) : Comparable<YearMonthKey> {
    override fun compareTo(other: YearMonthKey): Int {
        val y = year.compareTo(other.year)
        return if (y != 0) y else month.compareTo(other.month)
    }

    fun plusMonths(delta: Int): YearMonthKey {
        val total = year * 12 + (month - 1) + delta
        val newYear = Math.floorDiv(total, 12)
        val newMonth = Math.floorMod(total, 12) + 1
        return YearMonthKey(newYear, newMonth)
    }
}

data class BillingPeriodRange(
    val yearMonth: YearMonthKey,
    val startEpochDay: Long,
    val endEpochDay: Long,
    val isPaydayCycle: Boolean,
    val labelTr: String,
) {
    operator fun contains(epochDay: Long): Boolean = epochDay in startEpochDay..endEpochDay
}

object DateUtils {
    private const val MILLIS_PER_DAY = 86_400_000L

    private val monthsFullTr = listOf(
        "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
        "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
    )

    private val monthsShortTr = listOf(
        "Oca", "Şub", "Mar", "Nis", "May", "Haz",
        "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara"
    )

    private val trLocale = Locale.forLanguageTag("tr-TR")
    private val currencyStripRegex = Regex("[\\s\\u00A0₺$€%]")
    private val tlStripRegex = Regex("(?i)TL")
    private val allowedNumberCharsRegex = Regex("^[+-]?[\\d.,]+$")
    private val singleDotThousandsRegex = Regex("^[+-]?[1-9]\\d{0,2}\\.\\d{3}$")
    private val validNumberBodyRegex = Regex("^[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)$")

    fun parseTurkishDouble(raw: String): Double? =
        parseTurkishNumber(raw = raw, singleDotIsThousands = true)

    fun parseTurkishDecimal(raw: String): Double? =
        parseTurkishNumber(raw = raw, singleDotIsThousands = false)

    private fun parseTurkishNumber(raw: String, singleDotIsThousands: Boolean): Double? {
        val cleaned = raw
            .replace(currencyStripRegex, "")
            .replace(tlStripRegex, "")
        if (cleaned.isEmpty() || !cleaned.matches(allowedNumberCharsRegex)) return null

        val hasDot = '.' in cleaned
        val hasComma = ',' in cleaned
        val normalized = when {
            hasDot && hasComma -> {
                val lastDot = cleaned.lastIndexOf('.')
                val lastComma = cleaned.lastIndexOf(',')
                val decSep = if (lastDot > lastComma) '.' else ','
                val thouSep = if (decSep == '.') ',' else '.'
                if (cleaned.indexOf(decSep) != cleaned.lastIndexOf(decSep)) return null
                cleaned.replace(thouSep.toString(), "").replace(decSep, '.')
            }
            hasComma -> {
                if (cleaned.indexOf(',') != cleaned.lastIndexOf(',')) return null
                cleaned.replace(',', '.')
            }
            hasDot -> {
                if (cleaned.indexOf('.') != cleaned.lastIndexOf('.')) {
                    cleaned.replace(".", "")
                } else if (singleDotIsThousands && cleaned.matches(singleDotThousandsRegex)) {
                    cleaned.replace(".", "")
                } else {
                    cleaned
                }
            }
            else -> cleaned
        }

        if (!normalized.matches(validNumberBodyRegex)) return null
        val value = normalized.toDoubleOrNull() ?: return null
        if (!value.isFinite()) return null
        return if (value == 0.0) 0.0 else value
    }

    fun todayEpochDay(): Long {
        val cal = Calendar.getInstance()
        return epochDayOf(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun currentYearMonth(): YearMonthKey {
        val parts = toDateParts(todayEpochDay())
        return YearMonthKey(parts.year, parts.month)
    }

    fun epochDayOf(year: Int, month: Int, day: Int): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, day.coerceIn(1, maxDay))
        }
        return utc.timeInMillis / MILLIS_PER_DAY
    }

    fun millisUtcToEpochDay(utcMillis: Long): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        return epochDayOf(
            year = utc.get(Calendar.YEAR),
            month = utc.get(Calendar.MONTH) + 1,
            day = utc.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun millisLocalToEpochDay(
        epochMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val local = Calendar.getInstance(timeZone).apply {
            timeInMillis = epochMillis
        }
        return epochDayOf(
            year = local.get(Calendar.YEAR),
            month = local.get(Calendar.MONTH) + 1,
            day = local.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun epochDayToUtcMillis(epochDay: Long): Long = epochDay * MILLIS_PER_DAY

    fun toDateParts(epochDay: Long): DateParts {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * MILLIS_PER_DAY
        }
        return DateParts(
            year = utc.get(Calendar.YEAR),
            month = utc.get(Calendar.MONTH) + 1,
            day = utc.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun yearMonthOf(epochDay: Long): YearMonthKey {
        val parts = toDateParts(epochDay)
        return YearMonthKey(parts.year, parts.month)
    }

    fun addMonths(epochDay: Long, monthsToAdd: Int): Long {
        val start = toDateParts(epochDay)
        val ym = YearMonthKey(start.year, start.month).plusMonths(monthsToAdd)
        return epochDayOf(ym.year, ym.month, start.day)
    }

    fun addMonthsAnchored(anchorDay: Int, fromEpochDay: Long, monthsToAdd: Int): Long {
        val start = toDateParts(fromEpochDay)
        val ym = YearMonthKey(start.year, start.month).plusMonths(monthsToAdd)
        return epochDayOf(ym.year, ym.month, anchorDay.coerceIn(1, 31))
    }

    fun resolveBillingPeriod(
        yearMonth: YearMonthKey,
        mode: com.example.data.model.BillingCycleMode,
        paydayOfMonth: Int,
    ): BillingPeriodRange {
        if (mode == com.example.data.model.BillingCycleMode.CALENDAR_MONTH) {
            val start = epochDayOf(yearMonth.year, yearMonth.month, 1)
            val nextStart = epochDayOf(yearMonth.plusMonths(1).year, yearMonth.plusMonths(1).month, 1)
            val end = nextStart - 1L
            return BillingPeriodRange(
                yearMonth = yearMonth,
                startEpochDay = start,
                endEpochDay = end,
                isPaydayCycle = false,
                labelTr = formatMonthYear(yearMonth),
            )
        }
        val safePayday = paydayOfMonth.coerceIn(1, 31)
        val start = epochDayOf(yearMonth.year, yearMonth.month, safePayday)
        val nextYm = yearMonth.plusMonths(1)
        val nextStart = epochDayOf(nextYm.year, nextYm.month, safePayday)
        val end = (nextStart - 1L).coerceAtLeast(start)
        val startParts = toDateParts(start)
        val endParts = toDateParts(end)
        val label = "${startParts.day} ${monthsShortTr[(startParts.month - 1).coerceIn(0, 11)]} – " +
            "${endParts.day} ${monthsShortTr[(endParts.month - 1).coerceIn(0, 11)]}"
        return BillingPeriodRange(
            yearMonth = yearMonth,
            startEpochDay = start,
            endEpochDay = end,
            isPaydayCycle = true,
            labelTr = label,
        )
    }

    fun currentBillingYearMonth(
        todayEpochDay: Long = todayEpochDay(),
        mode: com.example.data.model.BillingCycleMode,
        paydayOfMonth: Int,
    ): YearMonthKey {
        val todayYm = yearMonthOf(todayEpochDay)
        if (mode == com.example.data.model.BillingCycleMode.CALENDAR_MONTH) {
            return todayYm
        }
        val thisMonthStart = epochDayOf(todayYm.year, todayYm.month, paydayOfMonth.coerceIn(1, 31))
        return if (todayEpochDay >= thisMonthStart) {
            todayYm
        } else {
            todayYm.plusMonths(-1)
        }
    }

    fun daysUntil(dueEpochDay: Long, today: Long = todayEpochDay()): Long = dueEpochDay - today

    fun formatDateShort(epochDay: Long): String {
        val p = toDateParts(epochDay)
        val monthName = monthsShortTr[(p.month - 1).coerceIn(0, 11)]
        return "${p.day} $monthName ${p.year}"
    }

    fun formatDateDayMonth(epochDay: Long): String {
        val p = toDateParts(epochDay)
        val monthName = monthsFullTr[(p.month - 1).coerceIn(0, 11)]
        return "${p.day} $monthName"
    }

    fun formatMonthYear(ym: YearMonthKey): String {
        val monthName = monthsFullTr[(ym.month - 1).coerceIn(0, 11)]
        return "$monthName ${ym.year}"
    }

    fun formatMonthShort(ym: YearMonthKey): String =
        monthsShortTr[(ym.month - 1).coerceIn(0, 11)]

    fun formatRelativeDue(dueEpochDay: Long, isPaid: Boolean, today: Long = todayEpochDay()): String {
        if (isPaid) return "Ödendi"
        val diff = dueEpochDay - today
        return when {
            diff < 0 -> "${abs(diff)} gün gecikti"
            diff == 0L -> "Son gün bugün!"
            diff == 1L -> "Yarın son gün"
            diff <= 7L -> "$diff gün kaldı"
            else -> formatDateShort(dueEpochDay)
        }
    }

    fun formatCurrency(amount: Double, showDecimals: Boolean = true): String {
        val safeAmount = if (!amount.isFinite() || abs(amount) < 0.005) 0.0 else amount
        val symbols = DecimalFormatSymbols(trLocale).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        val hasCents = abs(safeAmount - safeAmount.toLong()) > 0.005
        val pattern = if (showDecimals && hasCents) "#,##0.00" else "#,##0"
        val df = DecimalFormat(pattern, symbols)
        return "${df.format(safeAmount)} ₺"
    }

    fun formatCompactCurrency(amount: Double): String {
        if (!amount.isFinite()) return "0 ₺"
        val sign = if (amount < -0.005) "-" else ""
        val magnitude = abs(amount)
        return when {
            magnitude >= 999_500.0 -> "$sign${String.format(trLocale, "%.1fM ₺", magnitude / 1_000_000.0)}"
            magnitude >= 9_950.0 -> "$sign${String.format(trLocale, "%.0fB ₺", magnitude / 1_000.0)}"
            magnitude >= 999.5 -> "$sign${String.format(trLocale, "%.1fB ₺", magnitude / 1_000.0)}"
            else -> "$sign${magnitude.roundToLong()} ₺"
        }
    }

    fun formatTime(hour: Int, minute: Int): String =
        String.format(trLocale, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun formatUsd(amount: Double): String {
        val symbols = DecimalFormatSymbols(trLocale).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        val df = DecimalFormat("#,##0.00", symbols)
        return "$${df.format(amount)}"
    }

    fun formatEur(amount: Double): String {
        val symbols = DecimalFormatSymbols(trLocale).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        val df = DecimalFormat("#,##0.00", symbols)
        return "€${df.format(amount)}"
    }

    fun formatRate(rate: Double): String {
        val symbols = DecimalFormatSymbols(trLocale).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        val df = DecimalFormat("#,##0.00", symbols)
        return "${df.format(rate)} ₺"
    }
}
