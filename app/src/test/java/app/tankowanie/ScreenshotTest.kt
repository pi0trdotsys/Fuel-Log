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
import app.tankowanie.ui.JournalScreen
import app.tankowanie.ui.JournalTheme
import java.io.File
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Zrzuty do obejrzenia w build/screens, na przykładowych danych. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pl-w411dp-h891dp-xhdpi")
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val sample = run {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        listOf(
            21 to Entry.refuel(4612, 29470), 20 to Entry.trip(184), 18 to Entry.trip(3120),
            17 to Entry.trip(184), 14 to Entry.trip(2075), 13 to Entry.refuel(3987, 25676),
            12 to Entry.trip(184), 10 to Entry.trip(960), 9 to Entry.refuel(1500, 9585, fullTank = false),
            8 to Entry.trip(4130), 6 to Entry.trip(426), 5 to Entry.refuel(2874, 18249),
            3 to Entry.trip(184), 1 to Entry.trip(735), 0 to Entry.trip(184),
        ).mapIndexed { i, (ago, e) -> e.copy(id = i + 1L, timeMs = now - ago * day + i) }.reversed()
    }

    private fun save(name: String, bitmap: Bitmap) =
        File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
            .outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

    private fun app(dark: Boolean = false, entries: List<Entry> = sample) = rule.setContent {
        JournalTheme(dark) { JournalScreen(entries, {}, {}) }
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

    @Test fun trip() {
        app()
        rule.onNodeWithText("Podróż").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("23,4")
        shot("formularz-podroz", dialog = true)
    }

    @Test fun refuel() {
        app()
        rule.onNodeWithText("Tankowanie").performClick()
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
    @Test @Config(qualifiers = "pl-w800dp-h480dp-land-xhdpi") fun car() {
        val dao = object : EntryDao {
            override fun all() = flowOf(sample)
            override suspend fun save(entry: Entry) = Unit
            override suspend fun delete(id: Long) = Unit
        }
        val home = HomeScreen(TestCarContext.createCarContext(RuntimeEnvironment.getApplication()), dao)
        ScreenController(home).moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()
        val rows = (home.onGetTemplate() as ListTemplate).singleList!!.items.map { it as CarRow }
        rule.setContent {
            Column(Modifier.fillMaxSize().background(Color(0xFF101214)).padding(horizontal = 32.dp, vertical = 16.dp)) {
                Text("Tankowanie", color = Color.White, fontSize = 24.sp, modifier = Modifier.padding(bottom = 8.dp))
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
