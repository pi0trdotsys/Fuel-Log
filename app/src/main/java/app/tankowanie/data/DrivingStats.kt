package app.tankowanie.data

import java.time.LocalDate

/** Podsumowanie jazdy od podanego dnia. Prędkości i styl jazdy tylko z tras zmierzonych GPS-em. */
data class DrivingStats(
    val km: Double,
    val trips: Int,
    val longestKm: Double,
    val spentGrosze: Int,
    val litres: Double,
    /** Łączny dystans w każdym dniu tygodnia, od poniedziałku. */
    val kmByWeekday: List<Double>,
    val measured: Measured?,
) {
    data class Measured(
        val drivingS: Int,
        /** Średnia bez postojów. */
        val averageKmh: Int,
        val maxKmh: Int,
        /** Część czasu trasy spędzona w miejscu, 0-100. */
        val standingPercent: Int,
        val brakesPer100Km: Double,
        val startsPer100Km: Double,
    )

    companion object {
        fun of(entries: List<Entry>, from: LocalDate?): DrivingStats {
            val chosen = if (from == null) entries else entries.filter { !it.day().isBefore(from) }
            val (trips, refuels) = chosen.partition { it.kind == Kind.TRIP }
            val weekdays = MutableList(7) { 0.0 }
            for (t in trips) weekdays[t.day().dayOfWeek.value - 1] += t.tenthsKm / 10.0

            val gps = trips.filter { it.measured && it.movingS > 0 }
            val gpsKm = gps.sumOf { it.tenthsKm } / 10.0
            val total = gps.sumOf { it.durationS }
            val moving = gps.sumOf { it.movingS }
            return DrivingStats(
                km = trips.sumOf { it.tenthsKm } / 10.0,
                trips = trips.size,
                longestKm = (trips.maxOfOrNull { it.tenthsKm } ?: 0) / 10.0,
                spentGrosze = refuels.sumOf { it.grosze },
                litres = refuels.sumOf { it.centilitres } / 100.0,
                kmByWeekday = weekdays,
                measured = if (gpsKm == 0.0) null else Measured(
                    drivingS = total,
                    averageKmh = Math.round(gpsKm / moving * 3600).toInt(),
                    maxKmh = gps.maxOf { it.maxKmh },
                    standingPercent = Math.round((total - moving) * 100.0 / total).toInt(),
                    brakesPer100Km = gps.sumOf { it.harshBrakes } / gpsKm * 100,
                    startsPer100Km = gps.sumOf { it.harshStarts } / gpsKm * 100,
                ),
            )
        }
    }
}
