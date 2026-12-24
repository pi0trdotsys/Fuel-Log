package app.tankowanie

import android.content.pm.PackageManager
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Google Play odrzuca aplikacje, które instalują własne aktualizacje. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayVariantTest {
    @Test
    fun asksForNoPermissionToInstallApps() {
        val app = RuntimeEnvironment.getApplication()
        val asked = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()
        assertEquals(emptyList<String>(), asked.filter { "INSTALL" in it || "UPDATE_PACKAGES" in it })
    }
}
