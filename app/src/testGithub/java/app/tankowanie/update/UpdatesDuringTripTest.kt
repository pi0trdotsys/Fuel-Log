package app.tankowanie.update

import android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.app.Application
import android.content.Intent
import android.os.Looper
import app.tankowanie.trip.TripService
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Instalacja zamyka aplikację, więc w trakcie zapisu trasy nie może jej ani proponować, ani zacząć. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UpdatesDuringTripTest {
    private val app: Application = RuntimeEnvironment.getApplication()

    @Test fun `nowa wersja czeka na koniec trasy`() {
        // Build debug czyta wydania z tego katalogu zamiast z GitHuba.
        File(app.filesDir, "update-test").mkdirs()
        File(app.filesDir, "update-test/releases.json").writeText(
            """[{"tag_name":"v99.0","body":"- Nowość","assets":[{"name":"fuel-log-99.0.apk",
            "browser_download_url":"https://github.com/pi0trdotsys/Fuel-Log/releases/download/v99.0/fuel-log-99.0.apk"}]}]""",
        )
        AppUpdater.check(app)
        waitFor(AppUpdater.Phase.AVAILABLE)
        assertTrue("poza trasą", AppUpdater.offerDue(app))

        shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION, ACCESS_BACKGROUND_LOCATION)
        val trip = Robolectric.buildService(TripService::class.java, Intent()).create().startCommand(0, 1)
        assertFalse("w trakcie trasy", AppUpdater.offerDue(app))
        AppUpdater.update(app)
        assertFalse("pobieranie ani instalacja nie rusza", AppUpdater.state().working())

        trip.destroy()
        assertTrue("po trasie", AppUpdater.offerDue(app))
    }

    private fun waitFor(phase: AppUpdater.Phase) {
        repeat(100) {
            shadowOf(Looper.getMainLooper()).idle()
            if (AppUpdater.state().phase == phase) return
            Thread.sleep(50)
        }
        assertEquals(phase, AppUpdater.state().phase)
    }
}
