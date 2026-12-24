package app.tankowanie.data

import android.content.Context
import android.util.AtomicFile
import app.tankowanie.tr
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class Fuel(private val pl: String, private val en: String) {
    PB95("Benzyna", "Petrol"), ON("Diesel", "Diesel"), LPG("LPG", "LPG");

    val label: String get() = tr(pl, en)
}

data class WeekPrice(val date: LocalDate, val zloty: Map<Fuel, Double>)

/** Średnie ceny w Polsce, tydzień po tygodniu, od najstarszej. */
data class Prices(val weeks: List<WeekPrice>) {
    fun latest(fuel: Fuel): Double? = weeks.lastOrNull { fuel in it.zloty }?.zloty?.get(fuel)

    /** Cena z tygodnia, w którym wypada [date]. */
    fun on(date: LocalDate, fuel: Fuel): Double? =
        weeks.lastOrNull { !it.date.isAfter(date) }
            ?.takeIf { ChronoUnit.DAYS.between(it.date, date) <= 21 }?.zloty?.get(fuel)

    /** Zmiana w ostatnim tygodniu, w zł/l. Null, gdy dane są za stare, żeby o czymś świadczyły. */
    fun lastChange(fuel: Fuel, today: LocalDate): Double? {
        val (previous, last) = weeks.filter { fuel in it.zloty }.takeLast(2).takeIf { it.size == 2 } ?: return null
        if (ChronoUnit.DAYS.between(last.date, today) > 16) return null
        return last.zloty.getValue(fuel) - previous.zloty.getValue(fuel)
    }

    /**
     * Spodziewana zmiana w następnym tygodniu, w zł/l. Reguły pochodzą ze sprawdzenia 160 tygodni
     * (12.2023 - 12.2026): spadki zwykle trwają dalej, a wzrosty benzyny i diesla są nieprzewidywalne,
     * chyba że to gwałtowny skok. LPG zmienia się wolno i trzyma kierunek.
     */
    fun expectedChange(fuel: Fuel, today: LocalDate): Double {
        val last = lastChange(fuel, today) ?: return 0.0
        return when {
            last <= -0.03 -> (last * 0.35).coerceIn(-0.10, -0.03)
            fuel == Fuel.LPG && last >= 0.05 -> (last * 0.6).coerceAtMost(0.10)
            last >= 0.30 -> (last * 0.35).coerceAtMost(0.15)
            else -> 0.0
        }
    }

    companion object {
        fun parse(json: String): Prices {
            val array = JSONObject(json).getJSONArray("weeks")
            val weeks = List(array.length()) { i ->
                val week = array.getJSONObject(i)
                WeekPrice(
                    LocalDate.parse(week.getString("date")),
                    Fuel.entries.filter { week.has(it.name) }.associateWith { week.getDouble(it.name) },
                )
            }.sortedBy { it.date }
            require(weeks.size >= 2 && weeks.all { w -> w.zloty.values.all { it in 1.0..15.0 } }) { "Złe dane o cenach" }
            return Prices(weeks)
        }
    }
}

/** Ceny z ostatniego udanego pobrania, a przed pierwszym z pliku dołączonego do aplikacji. */
class PriceStore private constructor(private val context: Context) {
    private val file = AtomicFile(File(context.filesDir, "prices.json"))
    private val state = MutableStateFlow(load())
    val prices: StateFlow<Prices> = state

    private fun load(): Prices {
        val bundled = Prices.parse(context.assets.open("prices.json").bufferedReader().use { it.readText() })
        val saved = runCatching { Prices.parse(file.readFully().decodeToString()) }.getOrNull() ?: return bundled
        return if (saved.weeks.last().date >= bundled.weeks.last().date) saved else bundled
    }

    /** Zwraca false, gdy się nie udało; zostają wtedy poprzednie ceny. */
    suspend fun refresh(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val connection = URL(ADDRESS).openConnection() as HttpURLConnection
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            val text = try {
                check(connection.responseCode == 200)
                connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
            val fresh = Prices.parse(text)
            if (fresh.weeks.last().date > state.value.weeks.last().date) {
                val out = file.startWrite()
                out.write(text.toByteArray())
                file.finishWrite(out)
                state.value = fresh
            }
        }.isSuccess
    }

    companion object {
        /** Gałąź "data" odświeża co tydzień .github/workflows/prices.yml. */
        const val ADDRESS = "https://raw.githubusercontent.com/pi0trdotsys/Fuel-Log/data/prices.json"

        @Volatile private var instance: PriceStore? = null
        fun get(context: Context): PriceStore = instance ?: synchronized(this) {
            instance ?: PriceStore(context.applicationContext).also { instance = it }
        }
    }
}
