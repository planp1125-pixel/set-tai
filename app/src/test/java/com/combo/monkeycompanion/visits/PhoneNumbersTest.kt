package com.combo.monkeycompanion.visits

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** v10.121: two phones that saved the same friend in different ways must send the same code. */
class PhoneNumbersTest {
    @Test fun indianNumbersSavedInManyWaysBecomeOne() {
        val forms = listOf("9876543210", "098765 43210", "+91 98765-43210", "0091 9876543210", "919876543210", "(+91) 98765 43210")
        forms.forEach { assertEquals(it, "+919876543210", PhoneNumbers.normalize(it, "IN")) }
        assertEquals(1, forms.map { PhoneNumbers.hash(PhoneNumbers.normalize(it, "IN")!!) }.toSet().size)
    }

    @Test fun landlinesShortCodesAndJunkAreSkipped() {
        listOf("044 2233 4455", "12345", "", "abc", "+91 12345 67890", "*121#").forEach {
            assertNull(it, PhoneNumbers.normalize(it, "IN"))
        }
    }

    @Test fun otherCountriesUseTheirCallingCode() {
        assertEquals("+971501234567", PhoneNumbers.normalize("050 123 4567", "AE"))
        assertEquals("+14155550123", PhoneNumbers.normalize("+1 (415) 555-0123", "IN"))
        assertNull(PhoneNumbers.normalize("4155550123", "ZZ"))
    }

    @Test fun theHashIsSha256OfTheE164Form() {
        assertEquals(64, PhoneNumbers.hash("+919876543210").length)
        assertEquals(java.security.MessageDigest.getInstance("SHA-256").digest("+919876543210".toByteArray())
            .joinToString("") { "%02x".format(it) }, PhoneNumbers.hash("+919876543210"))
        assertEquals(PhoneNumbers.hash("+919876543210"), PhoneNumbers.hash("+919876543210"))
        assertEquals("+91 98765 43210", PhoneNumbers.pretty("+919876543210"))
    }
}
