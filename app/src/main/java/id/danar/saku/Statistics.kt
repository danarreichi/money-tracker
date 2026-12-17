package id.danar.saku

import java.time.LocalDate
import java.time.YearMonth

data class SpendingComparison(val period: String, val difference: Long)

fun compareSpending(entries: List<Entry>, month: YearMonth, today: LocalDate): SpendingComparison? {
    val previous = month.minusMonths(1)
    val current = month == YearMonth.from(today)
    val cutoff = if (current) minOf(today.dayOfMonth, previous.lengthOfMonth()) else 31
    val prefix = "$month-"
    val previousPrefix = "$previous-"
    var difference = 0L
    var hasPrevious = false
    for (entry in entries) {
        if (entry.salary > 0) continue
        val prior = entry.day.startsWith(previousPrefix)
        if (!prior && !entry.day.startsWith(prefix)) continue
        if (current && LocalDate.parse(entry.day).dayOfMonth > cutoff) continue
        if (prior) {
            hasPrevious = true
            difference -= entry.amount
        } else {
            difference += entry.amount
        }
    }
    if (!hasPrevious) return null
    val period = when {
        !current -> "bulan lalu"
        cutoff == 1 -> "tanggal 1 bulan lalu"
        else -> "tanggal 1–$cutoff bulan lalu"
    }
    return SpendingComparison(period, difference)
}
