package id.danar.saku

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class DriveTest {
    @Test fun emptyDrive() {
        assertTrue(Drive.Catalog.listBackups { JSONObject("""{"files":[]}""") }.isEmpty())
    }

    @Test fun readsBothBooksAcrossPages() {
        val paths=mutableListOf<String>()
        val files=Drive.Catalog.listBackups { path ->
            paths.add(path)
            if(paths.size==1) JSONObject("""{"files":[{"id":"two","name":"Saku.saku","modifiedTime":"2026-12-15T00:00:00Z"}],"nextPageToken":"a+/="}""")
            else JSONObject("""{"files":[{"id":"one","name":"Saku-lama.saku","modifiedTime":"2026-12-14T09:45:00.123Z"}]}""")
        }
        assertEquals(listOf("two","one"),files.map { it.id })
        assertTrue(files.first().label.startsWith("Data lokal"))
        assertTrue(files.last().label.startsWith("Akun lama"))
        assertTrue(paths.all { "spaces=appDataFolder" in it && "orderBy=modifiedTime%20desc" in it })
        assertTrue(paths.last().endsWith("pageToken=a%2B%2F%3D"))
    }
}
