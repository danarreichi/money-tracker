package id.danar.saku

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatisticsTest {
    private val march = YearMonth.of(2024, 3)

    private fun expense(day: String, amount: Long) =
        Entry("device", "tx-$day", day, 0, amount, 0, "Makanan", "")

    @Test fun currentMonthUsesSharedDaysIncludingLeapDay() {
        val rows = listOf(
            expense("2024-02-29", 100),
            expense("2024-03-29", 60),
            expense("2024-03-30", 90)
        )
        assertEquals(-40L, compareSpending(rows, march, march.atEndOfMonth())!!.difference)
        assertEquals(50L, compareSpending(rows, march, march.plusMonths(1).atDay(1))!!.difference)
    }

    @Test fun ignoresPlansAndLaterDatesAcrossNewYear() {
        val january = YearMonth.of(2026, 1)
        val rows = listOf(
            expense("2025-12-01", 500).copy(salary = 1000),
            expense("2025-12-20", 200),
            expense("2026-01-10", 70)
        )
        assertNull(compareSpending(rows, january, january.atDay(10)))
        assertEquals(-130L, compareSpending(rows, january, january.atDay(20))!!.difference)
    }
}
