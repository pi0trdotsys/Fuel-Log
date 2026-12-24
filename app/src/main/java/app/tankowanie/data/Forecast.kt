package app.tankowanie.data

import app.tankowanie.AppLanguage
import app.tankowanie.tr
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

fun Entry.day(zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(timeMs).atZone(zone).toLocalDate()

/** Rada, kiedy i ile zatankować. */
data class Advice(
    /** Najpóźniejszy rozsądny dzień; dzisiejsza data znaczy "teraz". */
    val by: LocalDate,
    val litres: Int,
    val full: Boolean,
    val costGrosze: Int?,
)

/**
 * Szacunek, ile paliwa zostało i kiedy się skończy. Wszystko wynika z wpisów, więc pominięta
 * podróż zawyża zasięg.
 */
data class Forecast(
    val litres: Double,
    val rangeKm: Int,
    /** Dzień, w którym zacznie się rezerwa; null, gdy za mało danych albo dalej niż za 60 dni. */
    val reserveOn: LocalDate?,
    val advice: Advice?,
    val reasons: List<String>,
) {
    companion object {
        private const val RESERVE_SHARE = 0.15
        private const val HORIZON_DAYS = 60

        /** Zapas na tygodnie z większą jazdą niż zwykle: 9 na 10 przypadków. */
        private const val CAUTION = 1.28

        /** Mniejsza oszczędność nie jest warta osobnej wizyty na stacji. */
        private const val WORTH_ZLOTY = 2.0

        /** Czego brakuje, żeby cokolwiek policzyć; null, gdy prognoza jest możliwa. */
        fun missing(stats: Stats, settings: Settings): String? = when {
            settings.tankLitres == null -> tr("Podaj pojemność baku w ustawieniach, a policzę zasięg.", "Enter the tank size in the settings and I will work out the range.")
            stats.tanks.none { it.closed } -> tr("Zatankuj do pełna i dodaj wpis. Od tego momentu liczę zasięg.", "Fill the tank up and add an entry. I count the range from that moment.")
            consumption(stats, settings) == null ->
                tr("Zasięg policzę po następnym tankowaniu do pełna albo gdy podasz typowe spalanie w ustawieniach.", "I will know the range after the next full refuel, or once you enter your typical consumption in the settings.")
            else -> null
        }

        /** Trzy ostatnie baki, nowsze ważą więcej: łapią porę roku i zmianę stylu jazdy. */
        fun consumption(stats: Stats, settings: Settings): Double? {
            val recent = stats.tanks.filter { it.consumption != null }.takeLast(3)
            if (recent.isEmpty()) return settings.startConsumption?.let { it / 10.0 }
            var fuel = 0.0
            var km = 0.0
            recent.forEachIndexed { i, tank ->
                fuel += (i + 1) * tank.centilitres / 100.0
                km += (i + 1) * tank.tenthsKm / 10.0
            }
            return fuel / km * 100
        }

        fun of(
            entries: List<Entry>,
            stats: Stats,
            settings: Settings,
            prices: Prices,
            today: LocalDate = LocalDate.now(),
        ): Forecast? {
            if (missing(stats, settings) != null) return null
            val tank = settings.tankLitres!!.toDouble()
            val consumption = consumption(stats, settings)!!
            val reserve = tank * RESERVE_SHARE
            val litres = fuelLeft(entries, tank, consumption)
            val rangeKm = (litres / consumption * 100).roundToInt()

            val reasons = mutableListOf(
                tr("W baku jest ok. ${litres.roundToInt()} z ${tank.roundToInt()} l przy spalaniu ${formatConsumption(consumption)}.", "The tank holds about ${litres.roundToInt()} of ${tank.roundToInt()} l at ${formatConsumption(consumption)}."),
            )
            val habit = Habit.of(entries, today)
            if (habit == null) {
                reasons += tr("Termin podam po tygodniu wpisywania podróży, gdy poznam Twój rytm jazdy.", "I will name the day after a week of trips, once I know how you usually drive.")
                val advice = if (litres > reserve) null else advise(today, tank - litres, true, entries, settings, prices)
                return Forecast(litres, rangeKm, null, advice, reasons)
            }
            reasons += tr("Jeździsz średnio ${habit.mean.roundToInt()} km dziennie, najwięcej ${habit.busiest()}.", "You drive ${habit.mean.roundToInt()} km a day on average, the most ${habit.busiest()}.")

            // Ile dni do rezerwy: typowo oraz ostrożnie, gdyby jazdy było więcej.
            val kmToReserve = (litres - reserve) / consumption * 100
            var likely: LocalDate? = null
            var careful: LocalDate? = null
            var km = 0.0
            if (kmToReserve <= 0) {
                likely = today
                careful = today
            } else for (n in 1..HORIZON_DAYS) {
                val day = today.plusDays(n.toLong())
                km += habit.on(day)
                if (careful == null && km + CAUTION * habit.deviation * sqrt(n.toDouble()) >= kmToReserve) careful = day
                if (km >= kmToReserve) {
                    likely = day
                    break
                }
            }
            if (careful == null) {
                reasons += tr("Przy takiej jeździe paliwa starczy na ponad dwa miesiące.", "At this rate the fuel will last over two months.")
                return Forecast(litres, rangeKm, null, null, reasons)
            }
            likely?.let { reasons += tr("Rezerwa zacznie się ok. ${formatDay(it)}, a przy większej jeździe już ${formatDay(careful)}.", "The reserve starts around ${formatDay(it)}, or as early as ${formatDay(careful)} if you drive more.") }

            val latest = maxOf(today, careful.minusDays(1))
            val space = tank - litres
            val expected = prices.expectedChange(settings.fuel, today)
            prices.lastChange(settings.fuel, today)?.let { reasons += describePrice(it, expected, settings.fuel, prices) }

            val advice = when {
                latest == today -> {
                    // Ceny spadają: dolej na 10 dni, jeśli na reszcie baku coś się oszczędzi.
                    val needed = (10 * habit.mean * 1.3 / 100 * consumption + reserve - litres).coerceAtLeast(10.0)
                    val partial = needed < space * 0.6 && (space - needed) * -expected >= WORTH_ZLOTY
                    if (partial) reasons += tr("Dolej tylko na ok. 10 dni, resztę kupisz taniej.", "Add only enough for about 10 days and buy the rest cheaper.")
                    advise(today, if (partial) needed else space, !partial, entries, settings, prices)
                }
                expected > 0 && space >= tank / 3 && space * expected >= WORTH_ZLOTY -> {
                    reasons += tr("Tankując teraz, unikniesz podwyżki: ok. ${"%.0f".format(Locale.ROOT, space * expected)} zł na baku.", "Refuelling now beats the price rise: about ${"%.0f".format(Locale.ROOT, space * expected)} zł per tank.")
                    advise(today, space, true, entries, settings, prices)
                }
                else -> {
                    val days = ChronoUnit.DAYS.between(today, latest)
                    val used = (1..days).sumOf { habit.on(today.plusDays(it)) } / 100 * consumption
                    advise(latest, tank - max(litres - used, reserve), true, entries, settings, prices)
                }
            }
            return Forecast(litres, rangeKm, likely, advice, reasons)
        }

        /** Od ostatniego pełnego baku: dolane litry minus to, co spaliły podróże. */
        private fun fuelLeft(entries: List<Entry>, tank: Double, consumption: Double): Double {
            var left = 0.0
            for (e in entries.inTankOrder()) {
                left = when {
                    e.kind == Kind.TRIP -> max(0.0, left - e.tenthsKm / 1000.0 * consumption)
                    e.fullTank -> tank
                    else -> min(tank, left + e.centilitres / 100.0)
                }
            }
            return left
        }

        private fun advise(
            by: LocalDate, litres: Double, full: Boolean, entries: List<Entry>, settings: Settings, prices: Prices,
        ): Advice {
            val price = prices.latest(settings.fuel)?.let { it * stationFactor(entries, settings.fuel, prices) }
            return Advice(by, litres.roundToInt(), full, price?.let { (it * litres * 100).roundToInt() })
        }

        /** O ile drożej lub taniej niż średnio w kraju tankujesz (mediana z pięciu ostatnich razy). */
        fun stationFactor(entries: List<Entry>, fuel: Fuel, prices: Prices): Double {
            val ratios = entries.filter { it.kind == Kind.REFUEL }.sortedByDescending { it.timeMs }.take(5)
                .mapNotNull { e -> prices.on(e.day(), fuel)?.let { e.grosze.toDouble() / e.centilitres / it } }
                .sorted()
            return if (ratios.isEmpty()) 1.0 else ratios[ratios.size / 2].coerceIn(0.85, 1.25)
        }

        private fun describePrice(last: Double, expected: Double, fuel: Fuel, prices: Prices): String {
            val now = "%.2f".format(AppLanguage.locale, prices.latest(fuel)).let { price ->
                tr("${fuel.label} kosztuje średnio $price zł/l", "${fuel.label} costs $price zł/l on average")
            }
            val change = (abs(last) * 100).roundToInt()
            val direction = when {
                change == 0 -> tr("bez zmian w ostatnim tygodniu", "unchanged over the last week")
                last < 0 -> tr("o $change gr mniej niż tydzień temu", "$change gr less than a week ago")
                else -> tr("o $change gr więcej niż tydzień temu", "$change gr more than a week ago")
            }
            val next = when {
                expected < 0 -> tr("Spadki zwykle trwają dalej, więc nie ma pośpiechu.", "Falls usually go on, so there is no hurry.")
                expected > 0 -> tr("Po takim wzroście zwykle drożeje dalej.", "After a rise like this the price usually keeps going up.")
                else -> tr("Dalszy kierunek jest nieprzewidywalny, więc cena nie wpływa na termin.", "Where it goes next is anyone's guess, so the price does not affect the date.")
            }
            return "$now, $direction. $next"
        }
    }
}

/** Rytm jazdy z ostatnich ośmiu tygodni, osobno dla każdego dnia tygodnia. */
class Habit private constructor(private val byWeekday: DoubleArray, val mean: Double, val deviation: Double) {
    fun on(day: LocalDate): Double = byWeekday[day.dayOfWeek.value - 1]

    fun busiest(): String {
        val day = byWeekday.indices.maxBy { byWeekday[it] }
        return tr(
            listOf("w poniedziałki", "we wtorki", "w środy", "w czwartki", "w piątki", "w soboty", "w niedziele")[day],
            "on " + ENGLISH_DAYS[day] + "s",
        )
    }

    companion object {
        fun of(entries: List<Entry>, today: LocalDate): Habit? {
            val trips = entries.filter { it.kind == Kind.TRIP }
            val first = trips.minOfOrNull { it.day() } ?: return null
            val from = maxOf(first, today.minusDays(56))
            val days = ChronoUnit.DAYS.between(from, today).toInt()
            if (days < 7 || trips.size < 3) return null

            val km = DoubleArray(days)
            for (trip in trips) {
                val i = ChronoUnit.DAYS.between(from, trip.day()).toInt()
                if (i in km.indices) km[i] += trip.tenthsKm / 10.0
            }
            val mean = km.average()
            if (mean == 0.0) return null
            val weekday = DoubleArray(7) { w ->
                val values = km.filterIndexed { i, _ -> from.plusDays(i.toLong()).dayOfWeek.value - 1 == w }
                // Jeden długi wyjazd w sobotę nie robi reguły, więc ciągniemy wynik ku średniej.
                (values.sum() + 2 * mean) / (values.size + 2)
            }
            val deviation = sqrt(km.indices.sumOf { i ->
                val d = km[i] - weekday[from.plusDays(i.toLong()).dayOfWeek.value - 1]
                d * d
            } / days)
            return Habit(weekday, mean, deviation)
        }
    }
}

private val ENGLISH_DAYS = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

fun formatDay(day: LocalDate): String = day.format(DateTimeFormatter.ofPattern("d MMM", AppLanguage.locale))

/** Np. tr("Zatankuj dziś", "Refuel today"), "Zatankuj do czwartku, 31 gru". */
fun Advice.title(today: LocalDate = LocalDate.now()): String = when (ChronoUnit.DAYS.between(today, by)) {
    0L -> tr("Zatankuj dziś", "Refuel today")
    1L -> tr("Zatankuj do jutra", "Refuel by tomorrow")
    else -> (by.dayOfWeek.value - 1).let { day ->
        tr(
            "Zatankuj do ${listOf("poniedziałku", "wtorku", "środy", "czwartku", "piątku", "soboty", "niedzieli")[day]}, ${formatDay(by)}",
            "Refuel by ${ENGLISH_DAYS[day]}, ${formatDay(by)}",
        )
    }
}

fun Advice.amount(): String {
    val cost = costGrosze?.let { tr(", ok. ${(it / 100.0).roundToInt()} zł", ", about ${(it / 100.0).roundToInt()} zł") }.orEmpty()
    return if (full) tr("Do pełna: ok. $litres l$cost", "Fill up: about $litres l$cost") else tr("Tylko ok. $litres l$cost", "Only about $litres l$cost")
}
