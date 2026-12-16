package id.danar.saku

import org.junit.Test
import org.junit.Assert.*

class OtpTest {
    @Test fun leadingZero() = assertTrue(validOtp("001234"))
    @Test fun alternateLength() = assertTrue(validOtp("12345678"))
    @Test fun invalid() {
        for (v in listOf("", "12345", "12345x", "12345678901")) assertFalse(validOtp(v))
    }
    @Test fun countdown() {
        assertEquals(60L,remainingSeconds(61000,1000))
        assertEquals(1L,remainingSeconds(61000,60999))
        assertEquals(0L,remainingSeconds(61000,61000))
        assertEquals(0L,remainingSeconds(61000,65000))
    }
    @Test fun invalidToken() = assertTrue(ApiFailure(403,"otp_expired",null).message!!.contains("kedaluwarsa"))
}

class LinkTest {
    private val hash="a".repeat(56)
    private val link="$base/auth/v1/verify?token=$hash&type=signup&redirect_to=http%3A%2F%2Flocalhost"
    @Test fun extractsOnlySignupHash() = assertEquals(hash,signupHash(link))
    @Test fun rejectsOtherProject() = assertNull(signupHash(link.replace(base,"https://example.org")))
    @Test fun rejectsRecovery() = assertNull(signupHash(link.replace("signup","recovery")))
    @Test fun rejectsAmbiguousToken() = assertNull(signupHash("$link&token=$hash"))
}
