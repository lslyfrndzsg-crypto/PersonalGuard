package com.personalguard.dns.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    @Test
    fun validatesNumericPinLengthAndDigits() {
        assertTrue(PinHasher.isValidPin("1234"))
        assertTrue(PinHasher.isValidPin("00428912"))
        assertTrue(PinHasher.isValidPin("123456789012"))

        assertFalse(PinHasher.isValidPin(""))
        assertFalse(PinHasher.isValidPin("123"))
        assertFalse(PinHasher.isValidPin("1234567890123"))
        assertFalse(PinHasher.isValidPin("12a4"))
        assertFalse(PinHasher.isValidPin("12 4"))
    }

    @Test
    fun hashesWithUniqueSaltAndVerifiesCorrectly() {
        val first = PinHasher.createHashedPin("482910")
        val second = PinHasher.createHashedPin("482910")

        assertNotEquals(first.saltHex, second.saltHex)
        assertNotEquals(first.hashHex, second.hashHex)

        assertTrue(PinHasher.verifyPin("482910", first.saltHex, first.hashHex))
        assertTrue(PinHasher.verifyPin("482910", second.saltHex, second.hashHex))
        assertFalse(PinHasher.verifyPin("482911", first.saltHex, first.hashHex))
        assertFalse(PinHasher.verifyPin("0000", first.saltHex, first.hashHex))
    }
}
