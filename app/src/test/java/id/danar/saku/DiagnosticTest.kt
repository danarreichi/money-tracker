package id.danar.saku

import org.junit.Test
import org.junit.Assert.*

class DiagnosticTest {
    @Test fun stripsQuery() = assertEquals("/rest/v1/saku_entries",endpoint("/rest/v1/saku_entries?owner=eq.private"))
    @Test fun rejectsMessage() = assertEquals("",safeCode("user@example.org not confirmed"))
    @Test fun rateLimit() {
        val text=ApiFailure(429,"over_email_send_rate_limit",60).message.orEmpty()
        assertTrue(text.contains("email") && text.contains("60 detik"))
    }
    @Test fun confirmation() = assertTrue(ApiFailure(400,"email_not_confirmed",null).message!!.contains("belum dikonfirmasi"))
}
