package id.danar.saku

import org.junit.Assert.*
import org.junit.Test

class LedgerTest {
    @Test fun firstLaunchUsesDevice() = assertEquals(DEVICE,ledgerFor(""))
    @Test fun keepExistingAccount() = assertEquals("alice",ledgerFor("alice"))
    @Test fun neverUploadDeviceData() {
        for (uid in listOf("","alice",DEVICE)) assertFalse(canSync(DEVICE,uid))
    }
    @Test fun onlyActiveAccountCanSync() {
        assertFalse(canSync("alice","bob"))
        assertFalse(canSync("alice",""))
        assertTrue(canSync("alice","alice"))
    }
}
