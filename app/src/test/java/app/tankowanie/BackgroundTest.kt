package app.tankowanie

import android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.app.Application
import android.app.NotificationManager
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import app.tankowanie.background.DailyWorker
import app.tankowanie.data.Entry
import app.tankowanie.data.Fuel
import app.tankowanie.data.Journal
import app.tankowanie.data.Kind
import app.tankowanie.data.PriceStore
import app.tankowanie.data.Prices
import app.tankowanie.data.Settings
import app.tankowanie.data.SettingsStore
import app.tankowanie.data.Snapshot
import app.tankowanie.trip.CarReceiver
import app.tankowanie.trip.TripService
import java.io.File
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBluetoothDevice

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackgroundTest {
    private val app: Application = RuntimeEnvironment.getApplication()

    /** Każdy test ma świeży telefon, a obiekty trzymane w procesie pamiętałyby poprzedni. */
    @Before fun forgetPreviousPhone() {
        for (type in listOf(Journal::class.java, SettingsStore::class.java, PriceStore::class.java)) {
            type.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        }
    }

    private fun bluetooth(action: String, address: String) = CarReceiver().onReceive(
        app, Intent(action).putExtra(BluetoothDevice.EXTRA_DEVICE, ShadowBluetoothDevice.newInstance(address)),
    )

    @Test fun `trasa rusza tylko z wybranym autem i ze zgodami`() {
        val car = "00:11:22:33:AA:BB"
        SettingsStore.get(app).update { it.copy(carAddress = car, carName = "Auto") }

        bluetooth(BluetoothDevice.ACTION_ACL_CONNECTED, car)
        assertNull("bez zgody na lokalizację", shadowOf(app).nextStartedService)

        shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION, ACCESS_BACKGROUND_LOCATION)
        bluetooth(BluetoothDevice.ACTION_ACL_CONNECTED, "00:11:22:33:AA:CC")
        assertNull("słuchawki to nie auto", shadowOf(app).nextStartedService)

        bluetooth(BluetoothDevice.ACTION_ACL_CONNECTED, car)
        assertEquals(TripService::class.java.name, shadowOf(app).nextStartedService.component!!.className)
    }

    @Test fun `usluga zapisuje trase po rozlaczeniu`() {
        shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION, ACCESS_BACKGROUND_LOCATION)
        val service = Robolectric.buildService(TripService::class.java, Intent()).create().startCommand(0, 1)
        assertNotNull(shadowOf(service.get()).lastForegroundNotification)

        val start = System.currentTimeMillis()
        val gps = shadowOf(app.getSystemService(LocationManager::class.java))
        for (i in 1..120) {
            gps.simulateLocation(Location(LocationManager.GPS_PROVIDER).apply {
                time = start + i * 1000L
                elapsedRealtimeNanos = i * 1_000_000_000L
                latitude = 52 + i * 20 / 111_195.0
                longitude = 21.0
                accuracy = 5f
                speed = 20f
            })
            shadowOf(Looper.getMainLooper()).idle()
        }

        service.withIntent(Intent().setAction("car_left")).startCommand(0, 2)
        // Kierowca odchodzi z telefonem w kieszeni
        for (i in 121..220) {
            gps.simulateLocation(Location(LocationManager.GPS_PROVIDER).apply {
                time = start + i * 1000L
                elapsedRealtimeNanos = i * 1_000_000_000L
                latitude = 52 + (2400 + (i - 120) * 5) / 111_195.0
                longitude = 21.0
                accuracy = 5f
                speed = 5f
            })
            shadowOf(Looper.getMainLooper()).idle()
        }
        shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.MINUTES)
        assertTrue("krótkie rozłączenie nie kończy trasy", !shadowOf(service.get()).isStoppedBySelf)
        shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.MINUTES)
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
        service.destroy()

        val trip = runBlocking { withTimeout(10_000) { Journal.dao(app).all().first { it.isNotEmpty() } } }.single()
        assertEquals(Kind.TRIP, trip.kind)
        assertEquals(24, trip.tenthsKm)
        assertEquals(72, trip.maxKmh)
        val notifications = shadowOf(app.getSystemService(NotificationManager::class.java))
        for (i in 1..50) if (notifications.size() == 0) Thread.sleep(20)
        assertTrue(notifications.allNotifications.any { it.extras.getString("android.title")!!.contains("2,4 km") })
    }

    @Test fun `przypomina o tankowaniu raz na bak`() {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        // Zostaje ok. 5 l z 50, więc już po rezerwie
        val entries = listOf(Entry.refuel(4000, 24000, true, now - 20 * day)) +
            (1..16).map { Entry.trip(400, now - it * day) }
        val prices = PriceStore.get(app).prices.value
        fun remind(list: List<Entry>) = DailyWorker.remind(
            app, Snapshot(list, Settings(tankLitres = 50, startConsumption = 70), prices), LocalDate.now(),
        )
        val manager = app.getSystemService(NotificationManager::class.java)

        remind(entries)
        val title = shadowOf(manager).allNotifications.single().extras.getString("android.title")
        assertEquals("Zatankuj dziś", title)

        manager.cancelAll()
        remind(entries)
        assertEquals("następnego dnia cisza", 0, shadowOf(manager).size())

        remind(entries + Entry.refuel(4500, 27000, true, now))
        assertEquals("po zatankowaniu też", 0, shadowOf(manager).size())
    }

    @Test fun `stara baza zachowuje wpisy`() {
        val schema = JSONObject(File("schemas/app.tankowanie.data.Journal/1.json").readText()).getJSONObject("database")
        val path = app.getDatabasePath("dziennik.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
            val table = schema.getJSONArray("entities").getJSONObject(0)
            db.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", "entries"))
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO entries (kind,timeMs,tenthsKm,centilitres,grosze,fullTank) VALUES ('TRIP',5,234,0,0,0)")
            db.version = 1
        }
        val entries = runBlocking { Journal.dao(app).all().first() }
        assertEquals(listOf(Entry.trip(234, 5).copy(id = 1)), entries)
    }

    @Test fun `ceny z aplikacji sa czytelne a zepsuty plik odrzucony`() {
        val prices = PriceStore.get(app).prices.value
        assertTrue(prices.weeks.size > 100)
        for (fuel in Fuel.entries) assertNotNull(prices.latest(fuel))
        assertThrows(Exception::class.java) { Prices.parse("<html>Request Rejected</html>") }
        assertThrows(Exception::class.java) {
            Prices.parse("""{"weeks":[{"date":"2026-12-14","PB95":580},{"date":"2026-12-21","PB95":581}]}""")
        }
    }
}
