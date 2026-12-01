package com.example.domain

import com.example.model.CurrencyOption
import com.example.model.DateFormatOption
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object AccountingFormatters {
  private val isoLock = Any()

  fun formatCurrency(
    paise: Long,
    currency: CurrencyOption = CurrencyOption.INR,
    showPositiveSign: Boolean = false,
  ): String {
    val isNegative = paise < 0L
    val absPaise = abs(paise)
    val whole = absPaise / 100L
    val cents = (absPaise % 100L).toInt()

    val groupedWhole =
      if (currency == CurrencyOption.INR) {
        formatIndianGrouping(whole)
      } else {
        formatStandardGrouping(whole)
      }

    val centsStr = cents.toString().padStart(2, '0')
    val prefix =
      when {
        isNegative -> "-"
        showPositiveSign && paise > 0L -> "+"
        else -> ""
      }
    val symbolPart = if (currency == CurrencyOption.AED) "AED " else currency.symbol
    return "$prefix$symbolPart$groupedWhole.$centsStr"
  }

  fun formatPlainDecimal(paise: Long): String {
    val isNegative = paise < 0L
    val absPaise = abs(paise)
    val whole = absPaise / 100L
    val cents = (absPaise % 100L).toInt().toString().padStart(2, '0')
    return "${if (isNegative) "-" else ""}$whole.$cents"
  }

  fun paiseToDouble(paise: Long): Double = paise / 100.0

  private fun formatIndianGrouping(whole: Long): String {
    val str = whole.toString()
    if (str.length <= 3) return str
    val lastThree = str.takeLast(3)
    val rest = str.dropLast(3)
    val sb = StringBuilder()
    var count = 0
    for (i in rest.length - 1 downTo 0) {
      sb.append(rest[i])
      count++
      if (count == 2 && i > 0) {
        sb.append(',')
        count = 0
      }
    }
    return sb.reverse().toString() + "," + lastThree
  }

  private fun formatStandardGrouping(whole: Long): String {
    val symbols = DecimalFormatSymbols(Locale.US)
    val df = DecimalFormat("#,##0", symbols)
    return df.format(whole)
  }

  fun parseAmountToPaise(rawInput: String): Long? {
    val cleaned = rawInput.trim().replace(",", "").replace("₹", "").replace("$", "").trim()
    if (cleaned.isEmpty()) return null
    return try {
      val bd = BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP)
      bd.movePointRight(2).longValueExact()
    } catch (_: Exception) {
      null
    }
  }

  fun todayIso(nowMillis: Long = System.currentTimeMillis()): String {
    val cal = Calendar.getInstance()
    cal.timeInMillis = nowMillis
    return calendarToIso(cal)
  }

  fun calendarToIso(cal: Calendar): String {
    val y = cal.get(Calendar.YEAR)
    val m = cal.get(Calendar.MONTH) + 1
    val d = cal.get(Calendar.DAY_OF_MONTH)
    return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
  }

  fun utcMillisToIso(utcMillis: Long): String {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    cal.timeInMillis = utcMillis
    return calendarToIso(cal)
  }

  fun isoToUtcMillis(isoDate: String): Long? {
    val parts = isoDate.split("-")
    if (parts.size != 3) return null
    return try {
      val y = parts[0].toInt()
      val m = parts[1].toInt() - 1
      val d = parts[2].toInt()
      val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
      cal.clear()
      cal.set(y, m, d, 0, 0, 0)
      cal.timeInMillis
    } catch (_: Exception) {
      null
    }
  }

  fun formatIsoDate(
    isoDate: String,
    formatOption: DateFormatOption = DateFormatOption.DD_MM_YYYY,
  ): String {
    if (isoDate.length != 10) return isoDate
    val parts = isoDate.split("-")
    if (parts.size != 3) return isoDate
    val yyyy = parts[0]
    val mm = parts[1]
    val dd = parts[2]
    return when (formatOption) {
      DateFormatOption.DD_MM_YYYY -> "$dd-$mm-$yyyy"
      DateFormatOption.DD_SLASH_MM_YYYY -> "$dd/$mm/$yyyy"
      DateFormatOption.YYYY_MM_DD -> "$yyyy-$mm-$dd"
      DateFormatOption.MM_DD_YYYY -> "$mm-$dd-$yyyy"
    }
  }

  fun parseDisplayOrIsoToIso(input: String): String? {
    val trimmed = input.trim()
    if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(trimmed)) {
      return if (isoToUtcMillis(trimmed) != null) trimmed else null
    }
    synchronized(isoLock) {
      for (pattern in listOf("dd-MM-yyyy", "dd/MM/yyyy", "MM-dd-yyyy")) {
        try {
          val parser = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
          val parsed: Date = parser.parse(trimmed) ?: continue
          val out = SimpleDateFormat("yyyy-MM-dd", Locale.US)
          return out.format(parsed)
        } catch (_: Exception) {
          // try next format
        }
      }
    }
    return null
  }

  fun currentFinancialYearLabel(nowMillis: Long = System.currentTimeMillis()): String {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1 // 1..12
    return if (month >= 4) {
      "$year-${year + 1}"
    } else {
      "${year - 1}-$year"
    }
  }

  fun currentFinancialYearStartIso(nowMillis: Long = System.currentTimeMillis()): String {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1
    val fyStartYear = if (month >= 4) year else year - 1
    return String.format(Locale.US, "%04d-04-01", fyStartYear)
  }

  fun daysBetweenIso(earlierIso: String, laterIso: String): Int {
    val startMs = isoToUtcMillis(earlierIso) ?: return 0
    val endMs = isoToUtcMillis(laterIso) ?: return 0
    return ((endMs - startMs) / 86_400_000L).toInt()
  }

  fun addDaysIso(baseIso: String, days: Int): String {
    val ms = isoToUtcMillis(baseIso) ?: return baseIso
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      timeInMillis = ms
      add(Calendar.DAY_OF_MONTH, days)
    }
    return calendarToIso(cal)
  }
}
