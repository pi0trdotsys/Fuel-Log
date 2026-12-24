package app.tankowanie.update

import android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.app.Application
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.os.Looper
import app.tankowanie.trip.TripService
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config

/** Instalacja zamyka aplikację, więc w trakcie zapisu trasy nie może jej ani proponować, ani zacząć. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UpdatesDuringTripTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val installations get() = app.packageManager.packageInstaller.mySessions.size

    /** Jest wersja 99.0, a jej plik da się zainstalować na tej aplikacji. */
    @Before fun setUp() {
        updater("state").set(null, AppUpdater.State(AppUpdater.Phase.IDLE, null, emptyList(), -1, null)) // żyje tyle co proces
        val packages = shadowOf(app.packageManager)
        packages.getInternalMutablePackageInfo(app.packageName).signatures = arrayOf(Signature("0a"))
        packages.setPackageArchiveInfo(
            File(app.cacheDir, "app-update.apk").path,
            PackageInfo().apply {
                packageName = app.packageName
                longVersionCode = 99
                signatures = arrayOf(Signature("0a"))
            },
        )
        // Build debug czyta wydania z tego katalogu zamiast z GitHuba.
        val folder = File(app.filesDir, "update-test").apply { mkdirs() }
        File(folder, "fuel-log-99.0.apk").writeText("nowa wersja")
        File(folder, "releases.json").writeText(
            """[{"tag_name":"v99.0","body":"- Nowość","assets":[{"name":"fuel-log-99.0.apk","size":11,
            "browser_download_url":"https://github.com/pi0trdotsys/Fuel-Log/releases/download/v99.0/fuel-log-99.0.apk"}]}]""",
        )
        AppUpdater.check(app)
        settle()
        assertEquals(AppUpdater.Phase.AVAILABLE, AppUpdater.state().phase)
        assertTrue("poza trasą", AppUpdater.offerDue(app))
    }

    @After fun tearDown() = AppUpdater.setBusy(false)

    @Test fun `nowa wersja czeka na koniec trasy`() {
        val trip = startTrip()
        assertFalse("w trakcie trasy", AppUpdater.offerDue(app))
        AppUpdater.update(app)
        assertEquals("aplikacja mówi, na co czeka", AppUpdater.Problem.BUSY, AppUpdater.state().problem)
        settle()
        assertEquals(0, installations)

        trip.destroy()
        assertTrue("po trasie", AppUpdater.offerDue(app))
    }

    @Test fun `trasa zaczęta w trakcie pobierania nie zostaje przerwana`() {
        lateinit var trip: ServiceController<TripService>
        update { trip = startTrip() }
        assertEquals("instalacja nie rusza", 0, installations)
        assertEquals(AppUpdater.Problem.BUSY, AppUpdater.state().problem)

        trip.destroy()
        assertTrue("po trasie", AppUpdater.offerDue(app))
    }

    @Test fun `bez trasy pobrana wersja się instaluje`() {
        update {}
        assertEquals(1, installations)
    }

    private fun startTrip() = shadowOf(app).run {
        grantPermissions(ACCESS_FINE_LOCATION, ACCESS_BACKGROUND_LOCATION)
        Robolectric.buildService(TripService::class.java, Intent()).create().startCommand(0, 1)
    }

    /** Naciska „Zaktualizuj" i robi coś, zanim zejdzie cały plik. */
    private fun update(meanwhile: () -> Unit) {
        val rest = CountDownLatch(1)
        AppUpdater.update(object : ContextWrapper(app) {
            override fun getApplicationContext() = this
            override fun getCacheDir(): File {
                rest.await()
                return super.getCacheDir()
            }
        })
        assertEquals(AppUpdater.Phase.DOWNLOADING, AppUpdater.state().phase)
        meanwhile()
        rest.countDown()
        settle()
    }

    /** Czeka, aż aktualizator skończy pracę w tle i pokaże wynik. */
    private fun settle() {
        (updater("WORKER").get(null) as ExecutorService).submit {}.get(20, TimeUnit.SECONDS)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun updater(field: String) = AppUpdater::class.java.getDeclaredField(field).apply { isAccessible = true }
}
