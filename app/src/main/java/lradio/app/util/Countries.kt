package lradio.app.util

/**
 * Minimal ISO-3166-1 alpha-2 country list used by Edit User / Register screens.
 * Extend as needed.
 */
data class Country(val code: String, val name: String)

// A practical starter list (can be extended).
val COUNTRIES: List<Country> = listOf(
    Country("CY", "Cyprus"),
    Country("NL", "Netherlands"),
    Country("GB", "United Kingdom"),
    Country("US", "United States"),
    Country("CA", "Canada"),
    Country("DE", "Germany"),
    Country("FR", "France"),
    Country("ES", "Spain"),
    Country("IT", "Italy"),
    Country("GR", "Greece"),
    Country("AE", "United Arab Emirates"),
    Country("TR", "Turkey"),
    Country("RU", "Russia"),
    Country("UA", "Ukraine"),
    Country("PL", "Poland"),
    Country("SE", "Sweden"),
    Country("NO", "Norway"),
    Country("FI", "Finland"),
    Country("DK", "Denmark"),
    Country("PT", "Portugal"),
    Country("CH", "Switzerland"),
    Country("AT", "Austria"),
    Country("BE", "Belgium"),
    Country("IE", "Ireland"),
    Country("IL", "Israel"),
    Country("IN", "India"),
    Country("JP", "Japan"),
    Country("CN", "China"),
    Country("KR", "South Korea"),
    Country("BR", "Brazil"),
    Country("MX", "Mexico"),
    Country("AU", "Australia"),
    Country("NZ", "New Zealand"),
)

/**
 * Convert ISO alpha-2 code into a flag emoji.
 * For unknown/invalid codes returns white flag.
 */
fun countryFlagEmoji(code: String?): String {
    val c = (code ?: "").trim().uppercase()
    if (c.length != 2 || c.any { it !in 'A'..'Z' }) return "🏳️"
    val first = 0x1F1E6 + (c[0].code - 'A'.code)
    val second = 0x1F1E6 + (c[1].code - 'A'.code)
    return String(Character.toChars(first)) + String(Character.toChars(second))
}
