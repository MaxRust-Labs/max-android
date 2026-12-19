package dev.maxgram.app.feature.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneMaskFormatterTest {

    @Test
    fun formatNational_russia_groupsDigits() {
        val ru = AuthCountries.DEFAULT_RU
        assertEquals("", PhoneMaskFormatter.formatNational("", ru))
        assertEquals("928", PhoneMaskFormatter.formatNational("928", ru))
        assertEquals("928 4", PhoneMaskFormatter.formatNational("9284", ru))
        assertEquals("928 447 02 37", PhoneMaskFormatter.formatNational("9284470237", ru))
        assertEquals("928 447 02 37", PhoneMaskFormatter.formatNational("9284470237999", ru))
    }

    @Test
    fun applyFormattedEdit_backspaceOnSpaceRemovesDigit() {
        val ru = AuthCountries.DEFAULT_RU
        val result = PhoneMaskFormatter.applyFormattedEdit(
            previousFormatted = "928 ",
            newFormatted = "928",
            country = ru,
        )
        assertEquals("92", result)
    }

    @Test
    fun parsePastedPhone_handlesPlus7And8Prefix() {
        val gd = AuthCountries.byCode("GD")!!
        val (country1, digits1) = PhoneMaskFormatter.parsePastedPhone("+7 (928) 447-02-37", gd)
        assertEquals("RU", country1.code)
        assertEquals("9284470237", digits1)

        val (country2, digits2) = PhoneMaskFormatter.parsePastedPhone("89284470237", gd)
        assertEquals("RU", country2.code)
        assertEquals("9284470237", digits2)

        val (country3, digits3) = PhoneMaskFormatter.parsePastedPhone("+375 29 123 45 67", AuthCountries.DEFAULT_RU)
        assertEquals("BY", country3.code)
        assertEquals("291234567", digits3)
    }

    @Test
    fun completenessAndE164() {
        val ru = AuthCountries.DEFAULT_RU
        assertFalse(PhoneMaskFormatter.isComplete("928447023", ru))
        assertTrue(PhoneMaskFormatter.isComplete("9284470237", ru))
        assertEquals("+79284470237", PhoneMaskFormatter.toE164(ru, "928 447 02 37"))
    }

    @Test
    fun deletingMiddleSeparatorKeepsFollowingDigits() {
        val edited = PhoneMaskFormatter.applyFormattedEdit(
            previousFormatted = "928 447 02 37",
            newFormatted = "928447 02 37",
            country = AuthCountries.DEFAULT_RU,
        )
        assertEquals("924470237", edited)
    }

    @Test
    fun internationalPasteNormalizesNonAsciiDigits() {
        val (country, digits) = PhoneMaskFormatter.parsePastedPhone(
            "+７ ９２８ ４４７ ０２ ３７",
            AuthCountries.DEFAULT_RU,
        )
        assertEquals("RU", country.code)
        assertEquals("9284470237", digits)
    }
}
