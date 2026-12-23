package app.tankowanie.trip

import app.tankowanie.data.Entry
import app.tankowanie.data.Kind
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Jeden odczyt GPS. [speed] w m/s, null gdy odbiornik jej nie podał. */
data class Fix(val timeMs: Long, val lat: Double, val lon: Double, val accuracyM: Float, val speed: Float?)

/** Liczy trasę z odczytów GPS. Pozycji nie zapisuje: zostają tylko sumy. */
class TripMeter(private val startMs: Long) {
    var metres = 0.0
        private set
    private var movingMs = 0L
    private var maxSpeed = 0f
    private var brakes = 0
    private var starts = 0
    private var anchor: Fix? = null
    private var last: Fix? = null
    private var harshUntilMs = 0L
    var lastMovementMs = startMs
        private set

    fun add(fix: Fix) {
        if (fix.accuracyM > 35) return
        val previous = last
        if (previous != null && fix.timeMs <= previous.timeMs) return

        // Dystans liczymy od punktu, od którego auto naprawdę się ruszyło, żeby drgania
        // pozycji na postoju nie dokładały metrów.
        val from = anchor
        if (from == null) {
            anchor = fix
        } else {
            val step = distance(from, fix)
            val seconds = (fix.timeMs - from.timeMs) / 1000.0
            when {
                step / seconds > 70 -> if (seconds > 10) anchor = fix // przeskok odbiornika
                step >= max(12.0, fix.accuracyM.toDouble()) -> {
                    metres += step
                    anchor = fix
                    lastMovementMs = fix.timeMs
                }
            }
        }

        val speed = fix.speed
        if (speed != null && previous != null) {
            val gap = fix.timeMs - previous.timeMs
            if (speed >= 1 && gap <= 10_000) movingMs += gap
            if (fix.accuracyM <= 15 && speed < 70) maxSpeed = max(maxSpeed, speed)
            val before = previous.speed
            if (before != null && gap in 500..3_000 && fix.accuracyM <= 15 && fix.timeMs >= harshUntilMs) {
                val acceleration = (speed - before) / (gap / 1000f)
                if (acceleration <= -HARSH_BRAKE) brakes++
                if (acceleration >= HARSH_START) starts++
                // Jeden manewr trwa kilka odczytów, a ma się liczyć raz.
                if (acceleration <= -HARSH_BRAKE || acceleration >= HARSH_START) harshUntilMs = fix.timeMs + 4_000
            }
        }
        last = fix
    }

    fun entry(id: Long): Entry {
        val end = last?.timeMs ?: startMs
        return Entry(
            id = id,
            kind = Kind.TRIP,
            timeMs = startMs,
            tenthsKm = (metres / 100).roundToInt(),
            durationS = ((end - startMs) / 1000).toInt().coerceAtLeast(1),
            movingS = (movingMs / 1000).toInt(),
            maxKmh = (maxSpeed * 3.6f).roundToInt(),
            harshBrakes = brakes,
            harshStarts = starts,
        )
    }

    companion object {
        /** m/s². Zwykłe hamowanie to 1-2, awaryjne 7-9. */
        const val HARSH_BRAKE = 3.5f
        const val HARSH_START = 3.0f

        fun distance(a: Fix, b: Fix): Double {
            val dLat = Math.toRadians(b.lat - a.lat)
            val dLon = Math.toRadians(b.lon - a.lon)
            val h = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
            return 2 * 6_371_000 * asin(sqrt(h))
        }
    }
}
