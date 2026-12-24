package app.tankowanie

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row as CarRow
import androidx.car.app.testing.ScreenController
import androidx.car.app.testing.TestCarContext
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import app.tankowanie.car.HomeScreen
import app.tankowanie.data.Entry
import app.tankowanie.data.EntryDao
import app.tankowanie.data.PriceStore
import app.tankowanie.data.Settings
import app.tankowanie.data.Snapshot
import app.tankowanie.ui.AppScreen
import app.tankowanie.ui.JournalTheme
import app.tankowanie.ui.Tab
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pl-w411dp-h891dp-xhdpi")
class ScreenshotTest : Screenshots("")

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-rGB-w411dp-h891dp-xhdpi")
class EnglishScreenshotTest : Screenshots("en/")

/** Zrzuty do obejrzenia w build/screens, na przykładowych danych, w obu językach. */
abstract class Screenshots(private val folder: String) {
    @get:Rule val rule = createComposeRule()

    /** Dwa miesiące zwykłej jazdy: dojazdy, weekendy i cztery tankowania. */
    private val sample = run {
        val today = LocalDate.now()
        val list = mutableListOf<Entry>()
        fun at(ago: Int, hour: Int) =
            today.minusDays(ago.toLong()).atTime(hour, 5).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        fun gps(ago: Int, hour: Int, tenths: Int, minutes: Int, max: Int, brakes: Int = 0) {
            list += Entry.trip(tenths, at(ago, hour)).copy(
                durationS = minutes * 60, movingS = minutes * 49, maxKmh = max, harshBrakes = brakes, harshStarts = brakes / 2,
            )
        }
        for (ago in 58 downTo 1) when (today.minusDays(ago.toLong()).dayOfWeek.value) {
            in 1..5 -> { gps(ago, 7, 184, 31, 93, if (ago % 9 == 0) 1 else 0); gps(ago, 16, 191, 38, 91) }
            6 -> gps(ago, 11, if (ago % 4 == 0) 1240 else 426, if (ago % 4 == 0) 84 else 40, 134, 2)
            else -> list += Entry.trip(120, at(ago, 12))
        }
        for ((ago, litres, price) in listOf(Triple(57, 4120, 6.49), Triple(42, 3610, 6.05), Triple(27, 3840, 5.79), Triple(12, 3590, 5.92))) {
            list += Entry.refuel(litres, (litres * price).toInt(), true, at(ago, 19))
        }
        list.sortedByDescending { it.timeMs }.let { l -> l.mapIndexed { i, e -> e.copy(id = (l.size - i).toLong()) } }
    }

    private fun snapshot(entries: List<Entry> = sample) = Snapshot(
        entries, Settings(tankLitres = 50), PriceStore.get(RuntimeEnvironment.getApplication()).prices.value,
    )

    private fun save(name: String, bitmap: Bitmap) =
        File("build/screens/$folder$name.png").apply { parentFile!!.mkdirs() }
            .outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

    private fun app(dark: Boolean = false, entries: List<Entry> = sample) = rule.setContent {
        JournalTheme(dark) { AppScreen(snapshot(entries), {}, {}, {}) }
    }

    private fun shot(name: String, dialog: Boolean = false) {
        rule.waitForIdle()
        val node = if (dialog) rule.onNode(isDialog()) else rule.onAllNodes(isRoot()).onFirst()
        save(name, node.captureToImage().asAndroidBitmap())
    }

    @Test fun light() { app(); shot("telefon-jasny") }
    @Test fun dark() { app(dark = true); shot("telefon-ciemny") }
    @Test fun empty() { app(entries = emptyList()); shot("telefon-pusty") }

    @Test @Config(fontScale = 1.6f) fun bigFont() { app(); shot("telefon-duza-czcionka") }

    @Test @Config(qualifiers = "+h2300dp") fun stats() {
        app()
        rule.onNodeWithText(Tab.STATS.label).performClick()
        shot("statystyki")
    }

    @Test fun settings() {
        app()
        rule.onNodeWithText(Tab.SETTINGS.label).performClick()
        shot("ustawienia")
    }

    @Test fun reasons() {
        app()
        rule.onNodeWithText(tr("Skąd ta prognoza", "Why this forecast")).performClick()
        shot("prognoza")
    }

    @Test @Config(qualifiers = "+h2300dp") fun statsDark() {
        app(dark = true)
        rule.onNodeWithText(Tab.STATS.label).performClick()
        shot("statystyki-ciemne")
    }

    @Test fun trip() {
        app()
        rule.onNodeWithText(tr("Podróż", "Trip")).performClick()
        rule.onNode(hasSetTextAction()).performTextInput("23,4")
        shot("formularz-podroz", dialog = true)
    }

    @Test fun refuel() {
        app()
        rule.onNodeWithText(tr("Tankowanie", "Refuel")).performClick()
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("42,30")
        rule.onAllNodes(hasSetTextAction())[1].performTextInput("271,14")
        shot("formularz-tankowanie", dialog = true)
    }

    @Test fun icon() {
        val b = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
        RuntimeEnvironment.getApplication().getDrawable(R.drawable.ic_launcher)!!
            .apply { setBounds(0, 0, 192, 192) }.draw(Canvas(b))
        save("ikona", b)
    }

    /** Prawdziwa treść szablonu, ale wygląd tylko przybliżony: w aucie rysuje go Android Auto. */
    @Test @Config(qualifiers = "+w800dp-h480dp-land") fun car() {
        val dao = object : EntryDao {
            override fun all() = flowOf(sample)
            override suspend fun save(entry: Entry) = 0L
            override suspend fun delete(id: Long) = Unit
        }
        val home = HomeScreen(TestCarContext.createCarContext(RuntimeEnvironment.getApplication()), dao, flowOf(snapshot()))
        ScreenController(home).moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()
        val rows = (home.onGetTemplate() as ListTemplate).singleList!!.items.map { it as CarRow }
        rule.setContent {
            Column(Modifier.fillMaxSize().background(Color(0xFF101214)).padding(horizontal = 32.dp, vertical = 16.dp)) {
                Text(tr("Tankowanie", "Fuel Log"), color = Color.White, fontSize = 24.sp, modifier = Modifier.padding(bottom = 8.dp))
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(row.title.toString(), color = Color.White, fontSize = 22.sp)
                            Text(row.texts.first().toString(), color = Color(0xFFB0B5B8), fontSize = 18.sp)
                        }
                        if (row.isBrowsable) Text("›", color = Color(0xFFB0B5B8), fontSize = 30.sp)
                    }
                }
            }
        }
        shot("auto-przyblizenie")
    }
}
