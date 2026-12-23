package app.tankowanie

import android.graphics.Bitmap
import android.os.Looper
import androidx.car.app.ScreenManager
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.testing.ScreenController
import androidx.car.app.testing.TestCarContext
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.work.Configuration
import androidx.work.WorkManager
import app.tankowanie.car.HomeScreen
import app.tankowanie.data.Entry
import app.tankowanie.data.Journal
import app.tankowanie.data.SettingsStore
import app.tankowanie.data.Snapshot
import app.tankowanie.ui.MainActivity
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Prawdziwa aktywność, prawdziwa baza Room i ekran auta obok siebie. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pl-w411dp-h891dp-xhdpi")
class PhoneAndCarTest {
    /** Na telefonie robi to system przy starcie procesu, Robolectric tego nie odtwarza. */
    @get:Rule(order = 0) val workManager = object : ExternalResource() {
        override fun before() =
            WorkManager.initialize(RuntimeEnvironment.getApplication(), Configuration.Builder().build())
    }

    @get:Rule(order = 1) val phone = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String, dialog: Boolean = false) {
        phone.waitForIdle()
        val node = if (dialog) phone.onNode(isDialog()) else phone.onAllNodes(isRoot()).onFirst()
        val file = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use {
            node.captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun waitFor(text: String) = phone.waitUntil(10_000) {
        shadowOf(Looper.getMainLooper()).idle()
        phone.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun type(label: String, value: String) =
        phone.onNode(hasSetTextAction() and hasContentDescription(label)).performTextInput(value)

    @Test fun `wpisy z telefonu i auta trafiaja do jednego dziennika`() {
        val car = TestCarContext.createCarContext(phone.activity.application)
        val dao = Journal.dao(phone.activity)
        val home = HomeScreen(car, dao, Snapshot.flow(phone.activity))
        car.getCarService(ScreenManager::class.java).push(home)
        ScreenController(home).moveToState(Lifecycle.State.RESUMED)
        fun carText(row: Int) = (home.onGetTemplate() as ListTemplate).singleList
            ?.items?.get(row)?.let { (it as Row).texts.first().toString() }
        fun waitForCar(row: Int, text: String) = phone.waitUntil(10_000) {
            shadowOf(Looper.getMainLooper()).idle()
            carText(row) == text
        }

        waitFor("Podaj pojemność baku")
        SettingsStore.get(phone.activity).update { it.copy(tankLitres = 50) }
        waitFor("Zatankuj do pełna")
        shot("1-start")

        // Telefon -> auto
        phone.onNodeWithText("Tankowanie").performClick()
        phone.onNodeWithText("Zapisz").assertIsNotEnabled()
        type("Paliwo, l", "45")
        type("Zapłacono, zł", "289,50")
        shot("2-tankowanie", dialog = true)
        phone.onNodeWithText("Zapisz").performClick()
        waitForCar(5, "Tankowanie 45,00 l, 289,50 zł")

        phone.onNode(hasText("Podróż") and hasClickAction()).performClick()
        type("Podróż, km", "23,4")
        shot("3-podroz", dialog = true)
        phone.onNodeWithText("Zapisz").performClick()
        waitForCar(5, "Podróż 23,4 km")

        // Auto -> telefon: ten sam zapis, którego używa ekran auta
        runBlocking {
            dao.save(Entry.trip(4766))
            dao.save(Entry.refuel(3400, 21900))
        }
        waitFor("735")
        phone.onNodeWithText("Statystyki").performClick()
        waitFor("Średnio z 1 baku, 43,80 zł")
        phone.onNodeWithText("Dziennik").performClick()
        waitForCar(4, "6,8 l/100 km")
        shot("4-wynik")

        // Usuwanie z cofnięciem
        phone.onNodeWithText("476,6 km").performClick()
        phone.onNodeWithText("Usuń wpis").performClick()
        waitFor("Usunięto wpis")
        phone.onNodeWithText("Cofnij").performClick()
        waitFor("476,6 km")
    }
}
