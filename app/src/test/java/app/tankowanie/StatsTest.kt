package app.tankowanie

import app.tankowanie.data.Entry
import app.tankowanie.data.Stats
import app.tankowanie.data.formatKm
import app.tankowanie.data.formatMoney
import app.tankowanie.data.frequentTrips
import app.tankowanie.data.parseKm
import app.tankowanie.data.parseLitres
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatsTest {
    private fun journal(vararg e: Entry) =
        e.mapIndexed { i, entry -> entry.copy(id = i + 1L, timeMs = i * 1000L) }

    private fun trip(km: Int) = Entry.trip(km * 10)
    private fun fuel(l: Int, zl: Int, full: Boolean = true) = Entry.refuel(l * 100, zl * 100, full)

    @Test fun `jedno tankowanie nie daje jeszcze spalania`() {
        val s = Stats.of(journal(trip(100), fuel(40, 250), trip(300)))
        assertNull(s.averageConsumption)
        assertNull(s.groszePerKm)
        assertEquals(listOf(true, false), s.tanks.map { it.closed })
    }

    @Test fun `liczy od pelnego do pelnego i pomija podroze sprzed pierwszego`() {
        val s = Stats.of(journal(trip(999), fuel(50, 300), trip(200), trip(300), fuel(35, 210)))
        assertEquals(7.0, s.averageConsumption!!, 1e-9)
        assertEquals(42.0, s.groszePerKm!!, 1e-9)
        assertEquals(840, s.tripCostGrosze(200))
    }

    @Test fun `tankowanie nie do pelna wchodzi do odcinka`() {
        val s = Stats.of(journal(fuel(50, 300), trip(200), fuel(10, 60, false), trip(300), fuel(30, 180)))
        assertEquals(8.0, s.averageConsumption!!, 1e-9)
        assertEquals(listOf(null, 8.0), s.tanks.map { it.consumption })
    }

    @Test fun `srednia jest wazona dystansem`() {
        val s = Stats.of(journal(fuel(50, 300), trip(900), fuel(45, 270), trip(100), fuel(10, 60)))
        assertEquals(5.5, s.averageConsumption!!, 1e-9)
        assertEquals(10.0, s.lastConsumption!!, 1e-9)
    }

    @Test fun `paliwo bez podrozy przechodzi na nastepny odcinek`() {
        val s = Stats.of(journal(fuel(50, 300), fuel(5, 30), trip(500), fuel(30, 180)))
        assertEquals(7.0, s.averageConsumption!!, 1e-9)
    }

    @Test fun `kolejnosc na liscie nie ma znaczenia`() {
        val j = journal(fuel(50, 300), trip(500), fuel(35, 210))
        assertEquals(Stats.of(j), Stats.of(j.reversed()))
    }

    /** Trasa zmierzona GPS-em: zapisana z godziną startu i czasem trwania. */
    private fun measured(km: Int, startMin: Int, minutes: Int) =
        Entry.trip(km * 10, startMin * 60_000L).copy(durationS = minutes * 60, movingS = minutes * 60)

    @Test fun `trasa po tankowaniu wpisanym tuz po ruszeniu nalezy do nowego baku`() {
        val s = Stats.of(
            listOf(
                fuel(50, 300).copy(id = 1, timeMs = 0),
                measured(400, startMin = 60, minutes = 300).copy(id = 2),
                // Stacja, ruszenie o 10:00, wpis o 10:02, koniec trasy o 11:00.
                measured(60, startMin = 600, minutes = 60).copy(id = 3),
                fuel(28, 170).copy(id = 4, timeMs = 602 * 60_000L),
            ),
        )
        assertEquals(7.0, s.lastConsumption!!, 1e-9)
        assertEquals(listOf(0, 4000, 600), s.tanks.map { it.tenthsKm })
        assertEquals(listOf(true, true, false), s.tanks.map { it.closed })
    }

    @Test fun `trasa zakonczona przed tankowaniem zostaje w starym baku`() {
        val s = Stats.of(
            listOf(
                fuel(50, 300).copy(id = 1, timeMs = 0),
                measured(400, startMin = 60, minutes = 300).copy(id = 2),
                fuel(28, 170).copy(id = 3, timeMs = 361 * 60_000L),
            ),
        )
        assertEquals(listOf(0, 4000), s.tanks.map { it.tenthsKm })
        assertEquals(7.0, s.lastConsumption!!, 1e-9)
    }

    @Test fun `czyta liczby z przecinkiem i odrzuca smieci`() {
        assertEquals(234, parseKm("23,4"))
        assertEquals(12000, parseKm("1 200"))
        assertEquals(4235, parseLitres("42.35"))
        for (bad in listOf("", "0", "-5", "abc", "1,2,3", ",", "999999999999")) assertNull(bad, parseKm(bad))
    }

    @Test fun `formatuje po polsku`() {
        assertEquals("23 km", formatKm(230))
        assertEquals("23,4 km", formatKm(234))
        assertEquals("249,99 zł", formatMoney(24999))
    }

    @Test fun `podpowiada najczestsze dystanse`() {
        assertEquals(listOf(120, 500), frequentTrips(journal(trip(12), trip(7), trip(12), trip(50)), 2))
    }
}
