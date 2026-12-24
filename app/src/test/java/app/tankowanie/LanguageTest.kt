package app.tankowanie

import app.tankowanie.data.Fuel
import app.tankowanie.data.formatMoney
import app.tankowanie.data.formatPricePerLitre
import app.tankowanie.data.parseKm
import app.tankowanie.data.parseMoney
import app.tankowanie.data.plainKm
import app.tankowanie.trip.SetupStep
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Aplikacja mówi po polsku i po angielsku, a zmiana języka nie rusza zapisanych danych. */
class LanguageTest {
    @After
    fun backToPolish() = AppLanguage.setForTest(polish = true)

    @Test
    fun numbersFollowTheLanguage() {
        assertEquals("23,4", plainKm(234))
        assertEquals("271,14 zł", formatMoney(27_114))
        AppLanguage.setForTest(polish = false)
        assertEquals("23.4", plainKm(234))
        assertEquals("271.14 zł", formatMoney(27_114))
        assertEquals("6.41 zł/l", formatPricePerLitre(4_230, 27_114))
        // To, co aplikacja wpisze do pola edycji, musi dać się odczytać z powrotem.
        assertEquals(234, parseKm(plainKm(234)))
        assertEquals(27_114, parseMoney("271,14"))
    }

    /** Rodzaj paliwa zapisuje się pod nazwą stałej, więc tłumaczenie etykiety niczego nie psuje. */
    @Test
    fun fuelIsStoredUnderTheSameName() {
        assertEquals(listOf("PB95", "ON", "LPG"), Fuel.entries.map { it.name })
        assertEquals("Benzyna", Fuel.PB95.label)
        AppLanguage.setForTest(polish = false)
        assertEquals("Petrol", Fuel.PB95.label)
    }

    @Test
    fun everySetupStepIsInBothLanguages() {
        val polish = SetupStep.entries.map { it.button to it.why }
        AppLanguage.setForTest(polish = false)
        SetupStep.entries.forEachIndexed { i, step ->
            assertNotEquals(polish[i].first, step.button)
            assertNotEquals(polish[i].second, step.why)
        }
    }

    /** `tr()` wymaga obu języków; ten test pilnuje, żeby nikt nie wpisał polskiego napisu z jej pominięciem. */
    @Test
    fun polishTextStandsOnlyNextToEnglish() {
        val pairs = Regex("(MONTH|YEAR|ALL|PB95|JOURNAL|STATS|SETTINGS)\\(\"[^\"]*\", \"[^\"]*\"")
        val missing = File("src").walk()
            .filter { it.extension == "kt" && "/test" !in it.path && it.name != "AppLanguage.kt" }
            .flatMap { file ->
                val code = file.readText()
                    .replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), "")
                    .replace(Regex("(?m)^\\s*//.*$|\\s// .*$"), "")
                    .replace(pairs, "")
                    .replace(Regex("Log\\.w\\(.*|\"Złe dane o cenach\""), "")
                Regex("\"[^\"\\n]*[ąćęłńóśźżĄĆĘŁŃÓŚŹŻ][^\"\\n]*\"").findAll(withoutPairs(code)).map { it.value }
                    // Złoty zostaje złotym w obu językach.
                    .filter { Regex("[ąćęłńóśźżĄĆĘŁŃÓŚŹŻ]").containsMatchIn(it.replace("zł", "")) }
                    .map { "${file.name}: $it" }
            }.toList()
        assertEquals(emptyList<String>(), missing)
    }

    /** Kod bez wywołań `tr(…)` razem z ich zawartością. */
    private fun withoutPairs(code: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < code.length) {
            val call = code.startsWith("tr(", i) && (i == 0 || !code[i - 1].isLetterOrDigit())
            if (!call) {
                out.append(code[i++])
                continue
            }
            var depth = 0
            i += 2
            do {
                if (code[i] == '(') depth++
                if (code[i] == ')') depth--
                i++
            } while (depth > 0 && i < code.length)
        }
        return out.toString()
    }
}
