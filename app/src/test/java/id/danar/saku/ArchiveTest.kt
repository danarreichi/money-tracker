package id.danar.saku

import org.junit.Test
import org.junit.Assert.*
import java.io.ByteArrayInputStream
import org.json.JSONObject

class ArchiveTest {
    private val pass="demo-test-passphrase"
    private val plan=Entry(DEVICE,"plan-2026-12","2026-12-01",9000000,4000000,800000,"Anggaran","")
    private val tx=Entry(DEVICE,"tx-abc","2026-12-16",0,25000,0,"Makanan","Kopi, \"pagi\" ☕")
    private val rows=listOf(plan,tx)
    @Test fun portable() {
        val bytes=Archive.seal(rows,pass)
        assertFalse(String(bytes).contains("Makanan"))
        assertEquals(rows,Archive.open(Archive.read(ByteArrayInputStream(bytes)),pass,DEVICE))
    }
    @Test fun wrongPassword() {
        val bytes=Archive.seal(rows,pass)
        assertThrows(Exception::class.java){ Archive.open(bytes,"wrong-passphrase",DEVICE) }
    }
    @Test fun tamper() {
        val bytes=Archive.seal(rows,pass)
        bytes[50]=(bytes[50].toInt() xor 1).toByte()
        assertThrows(Exception::class.java){Archive.open(bytes,pass,DEVICE)}
    }
    @Test fun rejectTruncation() {
        assertThrows(Exception::class.java){Archive.open(ByteArray(14),pass,DEVICE)}
    }
    @Test fun refuseEmptyBackup() {
        assertThrows(IllegalArgumentException::class.java){Archive.seal(emptyList(),pass)}
    }
    @Test fun csvSafe() {
        assertTrue(String(Archive.csv(rows)).contains("\"Kopi, \"\"pagi\"\" ☕\""))
        assertTrue(String(Archive.csv(listOf(tx.copy(note="=1+1")))).contains("'=1+1"))
    }
    @Test fun accountOwnerNotExported() {
        val old=tx.json().put("owner","remote-user")
        val migrated=Entry.parse(LEGACY,old)
        assertEquals(tx.copy(book=LEGACY),migrated)
        assertFalse(migrated.json().has("owner"))
    }
    @Test fun rejectInvalidPlan() {
        assertThrows(IllegalArgumentException::class.java){Entry.parse(DEVICE,plan.json().put("amount",10000000))}
        assertThrows(IllegalArgumentException::class.java){Entry.parse(DEVICE,plan.json().put("fixed_cost",-1))}
    }
    @Test fun legacyJson() {
        for(row in rows) assertEquals(row,Entry.parse(DEVICE,JSONObject(row.json().toString())))
    }
}
