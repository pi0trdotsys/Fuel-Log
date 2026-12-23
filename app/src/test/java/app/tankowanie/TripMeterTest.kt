package app.tankowanie

import app.tankowanie.trip.Fix
import app.tankowanie.trip.TripMeter
import kotlin.math.cos
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripMeterTest {
    private val metre = 1 / 111_195.0
    private var time = 0L
    private var north = 0.0
    private val noise = Random(1)

    private fun TripMeter.drive(seconds: Int, speed: Float, jitter: Double = 0.0, accuracy: Float = 5f) = repeat(seconds) {
        time += 1000
        north += speed
        fun off() = (noise.nextDouble() - 0.5) * 2 * jitter * metre
        add(Fix(time, 52 + north * metre + off(), 21 + off() / cos(Math.toRadians(52.0)), accuracy, speed))
    }

    @Test fun `mierzy dystans czas i predkosc`() {
        val m = TripMeter(0)
        m.drive(600, 20f, jitter = 4.0)
        val e = m.entry(7)
        assertEquals(12_000.0, m.metres, 250.0)
        assertEquals(7L, e.id)
        assertEquals(600, e.durationS)
        assertEquals(72, e.maxKmh)
        assertTrue(e.movingS in 595..600)
    }

    @Test fun `postoj nie dodaje kilometrow`() {
        val m = TripMeter(0)
        m.drive(60, 15f)
        val before = m.metres
        m.drive(1200, 0f, jitter = 5.0)
        assertTrue("${m.metres - before}", m.metres - before < 60)
        assertTrue(m.entry(0).movingS < 65)
    }

    @Test fun `pomija niedokladne odczyty i przeskoki`() {
        val m = TripMeter(0)
        m.drive(30, 15f)
        val before = m.metres
        time += 1000
        m.add(Fix(time, 53.0, 21.0, 5f, 15f)) // 111 km dalej
        time += 1000
        m.add(Fix(time, 52.5, 21.0, 80f, 15f))
        m.drive(30, 15f)
        assertEquals(before + 450, m.metres, 60.0)
    }

    @Test fun `tunel liczy sie po wyjezdzie`() {
        val m = TripMeter(0)
        m.drive(60, 20f)
        time += 60_000
        north += 1200
        m.drive(60, 20f)
        assertEquals(3600.0, m.metres, 60.0)
    }

    @Test fun `gwaltowne hamowanie liczy sie raz a zwykle wcale`() {
        val m = TripMeter(0)
        m.drive(10, 20f)
        for (v in listOf(16f, 11f, 6f, 1f, 0f)) m.drive(1, v)
        m.drive(10, 0f)
        for (v in 1..15) m.drive(1, v.toFloat())
        for (v in 14 downTo 0) m.drive(1, v.toFloat())
        assertEquals(1, m.entry(0).harshBrakes)
        assertEquals(0, m.entry(0).harshStarts)
    }
}
