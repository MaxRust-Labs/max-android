package dev.maxgram.app.feature.auth

object PhoneMaskFormatter {

    fun extractDigits(input: String): String = buildString {
        input.forEach { ch -> ch.digitToIntOrNull()?.let { append(it) } }
    }

    fun clampDigits(rawDigits: String, country: AuthCountry): String =
        extractDigits(rawDigits).take(country.digits)

    fun formatNational(rawDigits: String, country: AuthCountry): String {
        val digits = clampDigits(rawDigits, country)
        if (digits.isEmpty()) return ""
        val out = StringBuilder(digits.length + country.groupSizes.size)
        var cursor = 0
        for (i in country.groupSizes.indices) {
            if (cursor >= digits.length) break
            val sep = country.groupSeparators.getOrElse(i) { if (i == 0) "" else " " }
            out.append(sep)
            val take = minOf(country.groupSizes[i], digits.length - cursor)
            out.append(digits, cursor, cursor + take)
            cursor += take
        }
        if (cursor < digits.length) {
            if (out.isNotEmpty()) out.append(' ')
            out.append(digits, cursor, digits.length)
        }
        return out.toString()
    }

    /**
     * Handles edits coming from a formatted text field so pressing Backspace on a separator
     * removes the preceding digit instead of stalling.
     */
    fun applyFormattedEdit(
        previousFormatted: String,
        newFormatted: String,
        country: AuthCountry,
    ): String {
        val oldDigits = extractDigits(previousFormatted)
        var newDigits = extractDigits(newFormatted)
        if (newFormatted.length < previousFormatted.length && newDigits == oldDigits) {
            val prefix = previousFormatted.commonPrefixWith(newFormatted)
            val index = prefix.count(Char::isDigit) - 1
            if (index >= 0) newDigits = newDigits.removeRange(index, index + 1)
        }
        return clampDigits(newDigits, country)
    }

    fun isComplete(rawDigits: String, country: AuthCountry): Boolean =
        clampDigits(rawDigits, country).length == country.digits

    fun toE164(country: AuthCountry, rawDigits: String): String =
        country.dialCode + clampDigits(rawDigits, country)

    fun formatDisplayPhone(country: AuthCountry, rawDigits: String): String {
        val national = formatNational(rawDigits, country)
        return if (national.isEmpty()) country.dialCode else "${country.dialCode} $national"
    }

    /**
     * Resolves pasted text (e.g. "+7 928 447 02 37", "8(928)447-02-37", "9284470237")
     * against the country list or current country.
     */
    fun parsePastedPhone(raw: String, currentCountry: AuthCountry): Pair<AuthCountry, String> {
        val digits = extractDigits(raw)
        val international = raw.trimStart().startsWith('+')
        val normalized = if (international) "+$digits" else digits
        AuthCountries.findByFullPhone(normalized)?.let { (country, number) ->
            val selected = if (international && country.dialCode == currentCountry.dialCode) {
                currentCountry
            } else {
                country
            }
            return selected to clampDigits(number, selected)
        }
        val dialDigits = currentCountry.dialCode.removePrefix("+")
        val national = if (digits.length > currentCountry.digits && digits.startsWith(dialDigits)) {
            digits.drop(dialDigits.length)
        } else {
            digits
        }
        return currentCountry to clampDigits(national, currentCountry)
    }
}
