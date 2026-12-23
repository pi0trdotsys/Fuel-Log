package app.tankowanie.data

/**
 * Wpisy od jednego pełnego baku do następnego, od najstarszego.
 * [consumption] jest znane, gdy odcinek zaczyna się i kończy pełnym bakiem.
 */
data class Tank(val entries: List<Entry>, val closed: Boolean, val consumption: Double?) {
    val tenthsKm: Int = entries.sumOf { it.tenthsKm }
    val centilitres: Int = entries.sumOf { it.centilitres }
    val grosze: Int = entries.sumOf { it.grosze }
}

/**
 * Wyliczenia z dziennika. Spalanie liczymy od pełnego do pełnego baku: litry dolane po
 * pierwszym pełnym tankowaniu dzielimy przez podróże wpisane między pełnymi tankowaniami.
 */
data class Stats(
    /** Od najstarszego. Ostatni może być otwarty, czyli jeszcze bez tankowania do pełna. */
    val tanks: List<Tank> = emptyList(),
) {
    private val measured = tanks.filter { it.consumption != null }
    private val measuredKm = measured.sumOf { it.tenthsKm.toLong() }

    val measuredTanks: Int = measured.size

    /** l/100 km ze wszystkich zmierzonych baków, ważone dystansem. */
    val averageConsumption: Double? =
        if (measured.isEmpty()) null
        else consumption(measured.sumOf { it.centilitres.toLong() }, measuredKm)

    val lastConsumption: Double? = measured.lastOrNull()?.consumption

    /** Koszt paliwa w groszach na km. */
    val groszePerKm: Double? =
        if (measured.isEmpty()) null else measured.sumOf { it.grosze.toLong() } * 10.0 / measuredKm

    fun tripCostGrosze(tenthsKm: Int): Int? =
        groszePerKm?.let { Math.round(it * tenthsKm / 10.0).toInt() }

    companion object {
        fun of(entries: List<Entry>): Stats {
            val tanks = mutableListOf<Tank>()
            var current = mutableListOf<Entry>()
            var started = false

            for (e in entries.sortedWith(compareBy({ it.timeMs }, { it.id }))) {
                current += e
                if (e.kind != Kind.REFUEL || !e.fullTank) continue
                val km = current.sumOf { it.tenthsKm.toLong() }
                // Bez podróży nie ma czego dzielić: odcinek trwa do następnego pełnego baku.
                if (started && km == 0L) continue
                val fuel = current.sumOf { it.centilitres.toLong() }
                tanks += Tank(current, closed = true, if (started) consumption(fuel, km) else null)
                current = mutableListOf()
                started = true
            }
            if (current.isNotEmpty()) tanks += Tank(current, closed = false, consumption = null)
            return Stats(tanks)
        }

        // (cl / 100) / (dziesiąte km / 10) * 100
        private fun consumption(centilitres: Long, tenthsKm: Long) = centilitres * 10.0 / tenthsKm
    }
}

/** Najczęstsze dystanse, do dodania podróży jednym dotknięciem. Przy remisie nowsze pierwsze. */
fun frequentTrips(entries: List<Entry>, limit: Int): List<Int> =
    entries.filter { it.kind == Kind.TRIP }
        .sortedByDescending { it.timeMs }
        .groupBy { it.tenthsKm }
        .entries.sortedByDescending { it.value.size }
        .take(limit)
        .map { it.key }
