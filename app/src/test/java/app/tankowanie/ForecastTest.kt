package app.tankowanie

import app.tankowanie.data.DrivingStats
import app.tankowanie.data.Entry
import app.tankowanie.data.Forecast
import app.tankowanie.data.Fuel
import app.tankowanie.data.Prices
import app.tankowanie.data.Settings
import app.tankowanie.data.Stats
import app.tankowanie.data.WeekPrice
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastTest {
    private val today = LocalDate.of(2026, 12, 23)
    private val settings = Settings(tankLitres = 50)

    private fun at(daysAgo: Int, hour: Int = 12) =
        today.minusDays(daysAgo.toLong()).atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun trip(daysAgo: Int, km: Int) = Entry.trip(km * 10, at(daysAgo))
    private fun full(daysAgo: Int, litres: Int, zloty: Double = 6.0) =
        Entry.refuel(litres * 100, (litres * zloty * 100).toInt(), true, at(daysAgo, 18))

    private fun ids(entries: List<Entry>) = entries.mapIndexed { i, e -> e.copy(id = i + 1L) }

    /** Ceny z dwóch ostatnich tygodni. */
    private fun prices(before: Double, now: Double, last: LocalDate = LocalDate.of(2026, 12, 21)) = Prices(
        listOf(
            WeekPrice(last.minusDays(7), mapOf(Fuel.PB95 to before, Fuel.LPG to before)),
            WeekPrice(last, mapOf(Fuel.PB95 to now, Fuel.LPG to now)),
        ),
    )

    /** 40 km dziennie, spalanie 7 l/100 km, ostatni pełny bak [sinceFull] dni temu. */
    private fun steady(sinceFull: Int, km: Int = 40): List<Entry> = ids(
        listOf(full(sinceFull + 10, 40)) +
            (sinceFull + 9 downTo sinceFull).map { trip(it, km) } + full(sinceFull, km * 7 / 10) +
            (sinceFull - 1 downTo 0).map { trip(it, km) },
    )

    private fun forecast(entries: List<Entry>, prices: Prices = prices(6.0, 6.0), s: Settings = settings) =
        Forecast.of(entries, Stats.of(entries), s, prices, today)

    @Test fun `mowi czego brakuje`() {
        assertTrue(Forecast.missing(Stats(), Settings())!!.contains("pojemność"))
        assertTrue(Forecast.missing(Stats(), settings)!!.contains("Zatankuj do pełna"))
        val once = Stats.of(ids(listOf(full(1, 40))))
        assertNotNull(Forecast.missing(once, settings))
        assertNull(Forecast.missing(once, settings.copy(startConsumption = 70)))
    }

    @Test fun `zasieg to pelny bak minus przejechane kilometry`() {
        // 5 dni po 40 km = 14 l, zostaje 36 l
        val f = forecast(steady(5))!!
        assertEquals(36.0, f.litres, 0.01)
        assertEquals(514, f.rangeKm)
    }

    @Test fun `trasa trwajaca przy wpisywaniu tankowania zmniejsza zasieg`() {
        // Ruszenie o 20:00, pełny bak wpisany o 20:02, koniec o 21:00 po 100 km, czyli 7 l.
        val start = at(0, 20)
        val entries = steady(5) + listOf(
            Entry.trip(1000, start).copy(id = 98, durationS = 3600, movingS = 3500),
            Entry.refuel(1400, 8400, true, start + 2 * 60_000).copy(id = 99),
        )
        assertEquals(43.0, forecast(entries)!!.litres, 0.01)
    }

    @Test fun `tankowanie nie do pelna dolewa najwyzej do pelna`() {
        val some = steady(5) + Entry.refuel(1000, 6000, false, at(0, 20)).copy(id = 99)
        assertEquals(46.0, forecast(some)!!.litres, 0.01)
        val tooMuch = steady(5) + Entry.refuel(9000, 6000, false, at(0, 20)).copy(id = 99)
        assertEquals(50.0, forecast(tooMuch)!!.litres, 0.01)
    }

    @Test fun `rowna jazda daje przewidywalny termin`() {
        // Do rezerwy (7,5 l) zostaje 28,5 l = 407 km, czyli 11 dni po 40 km
        val f = forecast(steady(5))!!
        assertEquals(today.plusDays(11), f.reserveOn)
        assertEquals(today.plusDays(10), f.advice!!.by)
        assertTrue(f.advice.full)
        assertEquals(42, f.advice.litres)
    }

    @Test fun `nierowna jazda przyspiesza termin`() {
        val uneven = ids(steady(5).map { e ->
            if (e.tenthsKm == 0) e else e.copy(tenthsKm = if ((e.timeMs / 86_400_000) % 2 == 0L) 800 else 1)
        })
        val f = forecast(uneven, s = settings)!!
        assertTrue("${f.advice!!.by} ${f.reserveOn}", f.advice.by.isBefore(f.reserveOn!!.minusDays(1)))
    }

    @Test fun `na rezerwie radzi zatankowac dzis`() {
        val f = forecast(steady(16))!!
        assertEquals(today, f.advice!!.by)
        assertTrue(f.advice.full)
    }

    @Test fun `przy ostrym spadku cen dolewa tylko troche`() {
        // Przy 40 km dziennie 10 dni to prawie cały bak, więc dolewka się nie opłaca
        assertTrue(forecast(steady(16), prices(7.0, 6.5))!!.advice!!.full)
        val f = forecast(steady(32, km = 20), prices(7.0, 6.5))!!
        assertEquals(today, f.advice!!.by)
        assertFalse(f.advice.full)
        assertTrue("${f.advice.litres}", f.advice.litres in 15..25)
    }

    @Test fun `przed podwyzka radzi zatankowac od razu`() {
        assertEquals(today, forecast(steady(8), prices(6.0, 6.5))!!.advice!!.by)
        // Zwykły wzrost benzyny niczego nie zapowiada
        assertTrue(forecast(steady(8), prices(6.0, 6.1))!!.advice!!.by.isAfter(today))
    }

    @Test fun `stare ceny nie wplywaja na rade`() {
        val old = prices(6.0, 6.5, today.minusDays(30))
        assertEquals(0.0, old.expectedChange(Fuel.PB95, today), 0.0)
        assertNull(old.lastChange(Fuel.PB95, today))
    }

    @Test fun `koszt uwzglednia ze tankujesz drozej niz srednia`() {
        val dear = ids(steady(5).map { if (it.centilitres > 0) it.copy(grosze = (it.centilitres * 6.6).toInt()) else it })
        val weeks = Prices((0L..6).map { WeekPrice(LocalDate.of(2026, 12, 21).minusWeeks(6 - it), mapOf(Fuel.PB95 to 6.0)) })
        assertEquals(1.1, Forecast.stationFactor(dear, Fuel.PB95, weeks), 0.01)
    }

    @Test fun `bez tygodnia jazdy podaje zasieg bez terminu`() {
        val fresh = ids(listOf(full(3, 40), trip(2, 50), trip(1, 50)))
        val f = forecast(fresh, s = settings.copy(startConsumption = 70))!!
        assertEquals(614, f.rangeKm)
        assertNull(f.advice)
    }

    @Test fun `statystyki jazdy licza style tylko z tras GPS`() {
        val gps = trip(1, 50).copy(durationS = 3600, movingS = 3000, maxKmh = 121, harshBrakes = 2, harshStarts = 1)
        val s = DrivingStats.of(listOf(trip(40, 500), trip(2, 100), gps, full(1, 30)), today.minusDays(29))
        assertEquals(150.0, s.km, 0.01)
        assertEquals(2, s.trips)
        assertEquals(60, s.measured!!.averageKmh)
        assertEquals(17, s.measured.standingPercent)
        assertEquals(4.0, s.measured.brakesPer100Km, 0.01)
        assertEquals(150.0, s.kmByWeekday.sum(), 0.01)
        assertNull(DrivingStats.of(listOf(trip(1, 10)), null).measured)
    }
}
