package app.tankowanie

import android.os.Looper
import androidx.car.app.OnDoneCallback
import androidx.car.app.AppManager
import androidx.car.app.Screen
import androidx.car.app.ScreenManager
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.testing.ScreenController
import androidx.car.app.testing.TestAppManager
import androidx.car.app.testing.TestCarContext
import androidx.lifecycle.Lifecycle
import app.tankowanie.car.HomeScreen
import app.tankowanie.data.Entry
import app.tankowanie.data.EntryDao
import app.tankowanie.data.PriceStore
import app.tankowanie.data.Settings
import app.tankowanie.data.Snapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private class FakeDao(vararg start: Entry) : EntryDao {
    val data = MutableStateFlow(start.toList())
    override fun all() = data
    override suspend fun save(entry: Entry): Long {
        data.update { listOf(entry.copy(id = it.size + 1L)) + it }
        return data.value.first().id
    }
    override suspend fun delete(id: Long) = data.update { list -> list.filter { it.id != id } }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CarFlowTest {
    private lateinit var car: TestCarContext
    private val done = object : OnDoneCallback {}

    @Before fun setUp() {
        car = TestCarContext.createCarContext(RuntimeEnvironment.getApplication())
    }

    private fun start(dao: EntryDao): HomeScreen {
        val home = HomeScreen(car, dao, dao.all().map { Snapshot(it, Settings(tankLitres = 50), PriceStore.get(car).prices.value) })
        car.getCarService(ScreenManager::class.java).push(home)
        ScreenController(home).moveToState(Lifecycle.State.RESUMED)
        idle()
        return home
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
    private fun top(): Screen = car.getCarService(ScreenManager::class.java).top

    private fun rows(screen: Screen = top()): List<Row> = when (val t = screen.onGetTemplate()) {
        is ListTemplate -> t.singleList!!.items
        is SearchTemplate -> t.itemList!!.items
        else -> error("Nieoczekiwany szablon $t")
    }.map { it as Row }

    private fun titles() = rows().map { it.title.toString() }

    private fun tap(title: String) {
        rows().first { it.title.toString() == title }.onClickDelegate!!.sendClick(done)
        idle()
    }

    private fun type(text: String) {
        (top().onGetTemplate() as SearchTemplate).searchCallbackDelegate.sendSearchTextChanged(text, done)
        idle()
    }

    @Test fun `dodaje podroz i wraca na start`() {
        val dao = FakeDao()
        val home = start(dao)
        tap("Dodaj podróż")
        type("23,4")
        tap("Zapisz 23,4 km")

        assertEquals(234, dao.data.value.single().tenthsKm)
        assertEquals(home, top())
        val toasts = (car.getCarService(AppManager::class.java) as TestAppManager).toastsShown
        assertEquals(listOf("Zapisano"), toasts.map { it.toString() })
    }

    @Test fun `dodaje czesta podroz bez pisania`() {
        val dao = FakeDao(Entry.trip(120).copy(id = 1))
        start(dao)
        tap("Dodaj podróż")
        tap("12 km")
        assertEquals(listOf(120, 120), dao.data.value.map { it.tenthsKm })
    }

    @Test fun `dodaje tankowanie do pelna i nie do pelna`() {
        val dao = FakeDao()
        start(dao)
        for (choice in listOf("Zapisz: do pełna", "Zapisz: nie do pełna")) {
            tap("Dodaj tankowanie")
            type("42,3")
            tap("Dalej: 42,30 l")
            type("270")
            tap(choice)
        }
        assertEquals(listOf(false, true), dao.data.value.map { it.fullTank })
        assertTrue(dao.data.value.all { it.centilitres == 4230 && it.grosze == 27000 })
    }

    @Test fun `bledna liczba nie daje sie zapisac`() {
        start(FakeDao())
        tap("Dodaj podróż")
        type("abc")
        assertTrue(rows().isEmpty())
    }

    @Test fun `ekran startowy ma stale tytuly wierszy`() {
        val dao = FakeDao()
        start(dao)
        val before = titles()
        dao.data.value = listOf(
            Entry.refuel(3500, 21000, true, 3).copy(id = 3),
            Entry.trip(5000, 2).copy(id = 2),
            Entry.refuel(5000, 30000, true, 1).copy(id = 1),
        )
        idle()
        assertEquals(before, titles())
        assertEquals("Ok. 714 km", rows()[2].texts.first().toString())
        assertEquals("7,0 l/100 km", rows()[4].texts.first().toString())
    }
}
