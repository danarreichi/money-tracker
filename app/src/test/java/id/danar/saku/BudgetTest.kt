package id.danar.saku
import org.junit.Test
import org.junit.Assert.assertEquals

class BudgetTest {
    @Test fun remainingAllowanceTracksTodaysExpenses() {
        val before = budget(1_500_000, 60_200, 0, 14)
        assertEquals(102_842L, before.available)
        assertEquals(110_753L, before.tomorrow)
        assertEquals(82_842L, budget(1_500_000, 60_200, 20_000, 14).available)
    }

    @Test fun daily() = assertEquals(Budget(83333,136206,3950000),budget(4000000,0,50000,30))
    @Test fun overspend() = assertEquals(Budget(-63794,133928,3750000),budget(4000000,50000,200000,29))
    @Test fun lastDay() = assertEquals(Budget(50000,null,50000),budget(4000000,3900000,50000,1))
    @Test fun exhausted() = assertEquals(Budget(0,0,-10),budget(100,110,0,2))
    @Test fun fixedCosts() = assertEquals(106666L,budget(3200000,0,0,30).available)
}
