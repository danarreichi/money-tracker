package id.danar.saku

import org.junit.Assert.*
import org.junit.Test

class MoneyInputTest {
    @Test fun thousands() {
        val steps=listOf("2","5","000").runningFold("") { s,k -> enterDigits(s,k) }
        assertEquals(listOf("Rp0","Rp2","Rp25","Rp25.000"),steps.map(::amountLabel))
        assertEquals("Rp9.000.000",amountLabel("9000000"))
        assertEquals("Rp999.999.999.999",amountLabel("999999999999"))
    }
    @Test fun eraseRegroups() {
        assertEquals("Rp999",amountLabel(enterDigits("9999",ERASE)))
        assertEquals("",enterDigits("",ERASE))
    }
    @Test fun noLeadingZeros() {
        assertEquals("0",enterDigits("","000"))
        assertEquals("7",enterDigits("0","7"))
    }
    @Test fun editAmount() {
        assertEquals("5",enterDigits("9000","5",true))
        assertEquals("900",enterDigits("9000",ERASE,true))
    }
    @Test fun rejectOverflow() {
        assertEquals("1000000000",enterDigits("1000000000","000"))
        assertEquals("80",enterDigits("80","."))
    }
    @Test fun computedAmount() {
        assertEquals("4000000",difference("9000000","5000000"))
        assertEquals("",difference("100","101"))
        assertEquals("0",difference("10","10"))
    }
    @Test fun noteBackspace() {
        assertEquals("Kopi",dropLastLetter("Kopi😀"))
        assertEquals("",dropLastLetter(""))
    }
}
