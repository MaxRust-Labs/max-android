package dev.maxgram.app.feature.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthCountriesTest {

    @Test
    fun filterByDialCode_prioritizesPrimaryCountry() {
        val plus7 = AuthCountries.filterCountries("+7")
        assertEquals("RU", plus7.first().code)
        assertTrue(plus7.any { it.code == "KZ" })

        val plus1 = AuthCountries.filterCountries("+1")
        assertEquals("GD", plus1.first().code)
        assertTrue(plus1.any { it.code == "KN" })
    }

    @Test
    fun filterByName_matchesCaseInsensitive() {
        val matches = AuthCountries.filterCountries("белар")
        assertEquals(listOf("BY"), matches.map { it.code })
    }

    @Test
    fun emptyFilter_pinsRussiaAndBelarusFirst() {
        val list = AuthCountries.filterCountries("")
        assertEquals("RU", list[0].code)
        assertEquals("BY", list[1].code)
        assertEquals(44, list.size)
    }

    @Test
    fun allCountries_haveUniqueIsoCodes_andOnlySupportedMaxCountries() {
        val codes = AuthCountries.all.map { it.code }
        assertEquals(44, codes.size)
        assertEquals(codes.size, codes.toSet().size)
        assertNull(AuthCountries.byCode("US"))
        assertNull(AuthCountries.byCode("DE"))
        assertNull(AuthCountries.byCode("GB"))
    }
}
