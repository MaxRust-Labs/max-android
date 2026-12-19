package dev.maxgram.app.feature.auth

import java.util.Locale

data class AuthCountry(
    val code: String,
    val nameRu: String,
    val dialCode: String,
    val flagEmoji: String,
    val digits: Int,
    val groupSizes: List<Int>,
    val groupSeparators: List<String>,
) {
    val maskHint: String
        get() = buildString {
            groupSizes.forEachIndexed { idx, size ->
                append(groupSeparators.getOrElse(idx) { if (idx == 0) "" else " " })
                repeat(size) { append('0') }
            }
        }
}

private fun country(
    code: String,
    nameRu: String,
    dialCode: String,
    digits: Int,
    groupSizes: List<Int>,
    groupSeparators: List<String>? = null,
): AuthCountry {
    val seps = groupSeparators ?: List(groupSizes.size) { if (it == 0) "" else " " }
    return AuthCountry(
        code = code,
        nameRu = nameRu,
        dialCode = dialCode,
        flagEmoji = isoToFlagEmoji(code),
        digits = digits,
        groupSizes = groupSizes,
        groupSeparators = seps,
    )
}

internal fun isoToFlagEmoji(isoCode: String): String {
    val upper = isoCode.uppercase(Locale.ROOT)
    if (upper.length != 2 || upper.any { it !in 'A'..'Z' }) return "🌐"
    val first = 0x1F1E6 + (upper[0] - 'A')
    val second = 0x1F1E6 + (upper[1] - 'A')
    return String(Character.toChars(first)) + String(Character.toChars(second))
}

object AuthCountries {
    val DEFAULT_RU: AuthCountry = country("RU", "Россия", "+7", 10, listOf(3, 3, 2, 2))

    private val pinnedCodes = listOf("RU", "BY")

    private val primaryByDialCode = mapOf(
        "+7" to "RU",
        "+1" to "GD",
    )

    val all: List<AuthCountry> = listOf(
        DEFAULT_RU,
        country("BY", "Беларусь", "+375", 9, listOf(2, 3, 2, 2)),
        country("AZ", "Азербайджан", "+994", 9, listOf(2, 3, 2, 2)),
        country("AM", "Армения", "+374", 8, listOf(2, 3, 3)),
        country("AF", "Афганистан", "+93", 9, listOf(2, 3, 4)),
        country("BO", "Боливия", "+591", 8, listOf(1, 3, 4)),
        country("BR", "Бразилия", "+55", 11, listOf(2, 5, 4)),
        country("VE", "Венесуэла", "+58", 10, listOf(3, 3, 4)),
        country("VN", "Вьетнам", "+84", 9, listOf(2, 3, 4)),
        country("GM", "Гамбия", "+220", 7, listOf(3, 4)),
        country("GD", "Гренада", "+1", 10, listOf(3, 3, 4)),
        country("GE", "Грузия", "+995", 9, listOf(3, 3, 3)),
        country("EG", "Египет", "+20", 10, listOf(2, 4, 4)),
        country("IN", "Индия", "+91", 10, listOf(5, 5)),
        country("ID", "Индонезия", "+62", 10, listOf(3, 3, 4)),
        country("IQ", "Ирак", "+964", 10, listOf(3, 3, 4)),
        country("KZ", "Казахстан", "+7", 10, listOf(3, 3, 2, 2)),
        country("KH", "Камбоджа", "+855", 9, listOf(2, 3, 4)),
        country("QA", "Катар", "+974", 8, listOf(4, 4)),
        country("CN", "Китай", "+86", 11, listOf(3, 4, 4)),
        country("CO", "Колумбия", "+57", 10, listOf(3, 3, 4)),
        country("CG", "Конго - Браззавиль", "+242", 9, listOf(2, 3, 4)),
        country("CD", "Конго - Киншаса", "+243", 9, listOf(3, 3, 3)),
        country("CU", "Куба", "+53", 8, listOf(1, 3, 4)),
        country("KW", "Кувейт", "+965", 8, listOf(4, 4)),
        country("KG", "Кыргызстан", "+996", 9, listOf(3, 3, 3)),
        country("LA", "Лаос", "+856", 9, listOf(2, 3, 4)),
        country("LB", "Ливан", "+961", 8, listOf(2, 3, 3)),
        country("MY", "Малайзия", "+60", 9, listOf(2, 3, 4)),
        country("MD", "Молдова", "+373", 8, listOf(2, 3, 3)),
        country("MM", "Мьянма (Бирма)", "+95", 9, listOf(2, 3, 4)),
        country("NI", "Никарагуа", "+505", 8, listOf(4, 4)),
        country("AE", "ОАЭ", "+971", 9, listOf(2, 3, 4)),
        country("PK", "Пакистан", "+92", 10, listOf(3, 7)),
        country("PW", "Палау", "+680", 7, listOf(3, 4)),
        country("SA", "Саудовская Аравия", "+966", 9, listOf(2, 3, 4)),
        country("KN", "Сент-Китс и Невис", "+1", 10, listOf(3, 3, 4)),
        country("TJ", "Таджикистан", "+992", 9, listOf(2, 3, 4)),
        country("TH", "Таиланд", "+66", 9, listOf(2, 3, 4)),
        country("TZ", "Танзания", "+255", 9, listOf(3, 3, 3)),
        country("TM", "Туркменистан", "+993", 8, listOf(2, 3, 3)),
        country("TR", "Турция", "+90", 10, listOf(3, 3, 2, 2)),
        country("UZ", "Узбекистан", "+998", 9, listOf(2, 3, 2, 2)),
        country("ZA", "Южно-Африканская Республика", "+27", 9, listOf(2, 3, 4)),
    ).distinctBy { it.code }

    private val byDialCodeDesc: List<AuthCountry> by lazy {
        all.sortedWith(
            compareByDescending<AuthCountry> { it.dialCode.length }
                .thenByDescending { isPrimaryForDialCode(it) }
                .thenBy { it.nameRu },
        )
    }

    private val sortedAlphabetical: List<AuthCountry> by lazy {
        val pinned = pinnedCodes.mapNotNull { code -> all.firstOrNull { it.code == code } }
        val rest = all
            .filterNot { it.code in pinnedCodes }
            .sortedBy { it.nameRu.lowercase(Locale.ROOT) }
        pinned + rest
    }

    fun isPrimaryForDialCode(country: AuthCountry): Boolean =
        primaryByDialCode[country.dialCode] == country.code

    fun byCode(code: String): AuthCountry? =
        all.firstOrNull { it.code.equals(code, ignoreCase = true) }

    fun findByFullPhone(raw: String): Pair<AuthCountry, String>? {
        val cleaned = raw.trim()
        val digits = cleaned.filter(Char::isDigit)
        if (digits.isEmpty()) return null
        val withPlus = if (cleaned.startsWith("+")) "+$digits" else null
        if (withPlus != null) {
            val match = byDialCodeDesc.firstOrNull { withPlus.startsWith(it.dialCode) }
            if (match != null) {
                val dialDigitsLen = match.dialCode.length - 1
                val national = digits.drop(dialDigitsLen).take(match.digits)
                return match to national
            }
        }
        // Common Russian 8XXXXXXXXXX paste convenience
        if (digits.length == 11 && digits.startsWith("8")) {
            return DEFAULT_RU to digits.drop(1)
        }
        return null
    }

    fun filterCountries(query: String): List<AuthCountry> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return sortedAlphabetical
        val dialQuery = q.removePrefix("+")
        val isDialLike = q.all { it == '+' || it.isDigit() } && dialQuery.isNotEmpty()
        val matches = sortedAlphabetical.filter { c ->
            c.nameRu.lowercase(Locale.ROOT).contains(q) ||
                c.code.lowercase(Locale.ROOT).contains(q) ||
                c.dialCode.contains(q) ||
                (isDialLike && c.dialCode.removePrefix("+").contains(dialQuery))
        }
        return if (isDialLike) {
            matches.sortedWith(
                compareByDescending<AuthCountry> { it.dialCode == "+$dialQuery" }
                    .thenByDescending { isPrimaryForDialCode(it) }
                    .thenBy { it.dialCode.length }
                    .thenBy { it.nameRu.lowercase(Locale.ROOT) },
            )
        } else {
            matches
        }
    }
}
