package app.tankowanie.data

import app.tankowanie.AppLanguage
import java.math.BigDecimal
import java.math.RoundingMode

private val MAX_INPUT = BigDecimal(100_000)

/** Czyta dodatnią liczbę z kropką lub przecinkiem; null, gdy to nie jest poprawna wartość. */
private fun parse(text: String, decimals: Int): Int? {
    val clean = text.filterNot { it.isWhitespace() }.replace(',', '.')
    if (!clean.matches(Regex("""\d+(\.\d*)?|\.\d+"""))) return null
    val value = clean.toBigDecimalOrNull() ?: return null
    if (value >= MAX_INPUT) return null
    return value.setScale(decimals, RoundingMode.HALF_UP).unscaledValue().toInt().takeIf { it > 0 }
}

fun parseKm(text: String): Int? = parse(text, 1)
fun parseLitres(text: String): Int? = parse(text, 2)
fun parseMoney(text: String): Int? = parse(text, 2)

/** Bez zbędnego ",0": 23 km, ale 23,4 km. */
fun plainKm(tenthsKm: Int): String =
    if (tenthsKm % 10 == 0) "${tenthsKm / 10}" else "%.1f".format(AppLanguage.locale, tenthsKm / 10.0)

fun plainHundredths(value: Int): String = "%.2f".format(AppLanguage.locale, value / 100.0)

fun formatKm(tenthsKm: Int) = "${plainKm(tenthsKm)} km"
fun formatLitres(centilitres: Int) = "${plainHundredths(centilitres)} l"
fun formatMoney(grosze: Int) = "${plainHundredths(grosze)} zł"
fun plainConsumption(value: Double): String = "%.1f".format(AppLanguage.locale, value)
fun formatConsumption(value: Double) = "${plainConsumption(value)} l/100 km"

/** Cena litra, np. do sprawdzenia, czy litry i kwota nie są zamienione. */
fun formatPricePerLitre(centilitres: Int, grosze: Int) = "%.2f zł/l".format(AppLanguage.locale, grosze.toDouble() / centilitres)
