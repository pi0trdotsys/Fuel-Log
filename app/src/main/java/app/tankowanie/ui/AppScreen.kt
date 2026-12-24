package app.tankowanie.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tankowanie.data.Entry
import app.tankowanie.data.Forecast
import app.tankowanie.data.Kind
import app.tankowanie.data.Settings
import app.tankowanie.data.Snapshot
import app.tankowanie.data.Stats
import app.tankowanie.data.amount
import app.tankowanie.data.formatMoney
import app.tankowanie.data.frequentTrips
import app.tankowanie.data.plainConsumption
import app.tankowanie.data.title
import app.tankowanie.tr
import kotlinx.coroutines.launch

internal val Edge = 20.dp

enum class Tab(private val pl: String, private val en: String) {
    JOURNAL("Dziennik", "Journal"), STATS("Statystyki", "Statistics"), SETTINGS("Ustawienia", "Settings");

    val label: String get() = tr(pl, en)
}

@Composable
fun AppScreen(
    snapshot: Snapshot,
    onSave: (Entry) -> Unit,
    onDelete: (Entry) -> Unit,
    onSettings: ((Settings) -> Settings) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.JOURNAL) }
    // Otwarty formularz: rodzaj wpisu i id (0 = nowy). Przeżywa obrót ekranu.
    var formKind by rememberSaveable { mutableStateOf<Kind?>(null) }
    var formId by rememberSaveable { mutableStateOf(0L) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun open(kind: Kind, id: Long = 0) {
        formId = id
        formKind = kind
    }

    Scaffold(
        topBar = {
            Column(Modifier.fillMaxWidth().background(SignYellow).statusBarsPadding()) {
                Tabs(tab) { tab = it }
                when (tab) {
                    Tab.JOURNAL -> Range(snapshot)
                    Tab.STATS -> Consumption(snapshot.stats)
                    Tab.SETTINGS -> Unit
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (tab == Tab.JOURNAL) Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
                    .navigationBarsPadding().padding(horizontal = Edge, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BigButton(tr("Podróż", "Trip"), Modifier.weight(1f)) { open(Kind.TRIP) }
                BigButton(tr("Tankowanie", "Refuel"), Modifier.weight(1f)) { open(Kind.REFUEL) }
            }
        },
    ) { padding ->
        when (tab) {
            Tab.JOURNAL -> JournalList(snapshot, padding) { open(it.kind, it.id) }
            Tab.STATS -> StatsScreen(snapshot, padding)
            Tab.SETTINGS -> SettingsScreen(snapshot, padding, onSettings)
        }
    }

    formKind?.let { kind ->
        EntrySheet(
            kind = kind,
            existing = snapshot.entries.find { it.id == formId },
            suggestions = remember(snapshot.entries) { frequentTrips(snapshot.entries, limit = 3) },
            stats = snapshot.stats,
            onDismiss = { formKind = null },
            onSave = {
                onSave(it)
                formKind = null
            },
            onDelete = { entry ->
                onDelete(entry)
                formKind = null
                scope.launch {
                    val result = snackbar.showSnackbar(tr("Usunięto wpis", "Entry deleted"), actionLabel = tr("Cofnij", "Undo"))
                    if (result == SnackbarResult.ActionPerformed) onSave(entry)
                }
            },
        )
    }
}

@Composable
private fun Tabs(selected: Tab, onSelect: (Tab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Edge).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Tab.entries.forEach { tab ->
            Box(
                Modifier.selectable(tab == selected, role = Role.Tab) { onSelect(tab) }.heightIn(min = 48.dp)
                    .drawBehind {
                        if (tab == selected) {
                            val line = 3.dp.toPx()
                            drawRect(SignInk, Offset(0f, size.height - 8.dp.toPx()), Size(size.width, line))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    tab.label, color = SignInk, fontSize = 16.sp, maxLines = 1,
                    fontWeight = if (tab == selected) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun Hero(number: String?, unit: String, lines: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(start = Edge, end = Edge, top = 8.dp, bottom = 16.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        if (number != null) Row {
            // Rozmiar w dp: ta liczba i tak jest ogromna, a powiększona nie zmieściłaby się z jednostką.
            val huge = with(LocalDensity.current) { 96.dp.toSp() }
            Text(
                number, Modifier.alignByBaseline(),
                color = SignInk, style = numbers(huge, bold = true).copy(lineHeight = huge),
            )
            Text(unit, Modifier.alignByBaseline().padding(start = 10.dp), color = SignInk, style = numbers(26.sp))
        }
        lines()
    }
}

@Composable
private fun Hint(text: String) = Text(text, color = SignInk, fontSize = 22.sp, lineHeight = 30.sp)

/** Na wejściu odpowiedź na dwa pytania: ile jeszcze przejadę i kiedy zatankować. */
@Composable
private fun Range(snapshot: Snapshot) {
    val forecast = snapshot.forecast
    if (forecast == null) {
        Hero(null, "") { Hint(Forecast.missing(snapshot.stats, snapshot.settings).orEmpty()) }
        return
    }
    Hero("${forecast.rangeKm}", tr("km zasięgu", "km of range")) {
        val advice = forecast.advice
        Text(
            advice?.title() ?: tr("Na razie nie trzeba tankować", "No need to refuel yet"),
            color = SignInk, fontSize = 20.sp, fontWeight = FontWeight.Bold,
        )
        advice?.let { Text(it.amount(), color = SignInk, fontSize = 17.sp) }
    }
}

@Composable
private fun Consumption(stats: Stats) {
    val average = stats.averageConsumption
    if (average == null) {
        Hero(null, "") { Hint(tr("Spalanie policzę po drugim tankowaniu do pełna.", "I will know the consumption after the second full refuel.")) }
        return
    }
    Hero(plainConsumption(average), "l/100 km") {
        val tanks = stats.measuredTanks
        val cost = stats.tripCostGrosze(1000)?.let(::formatMoney)
        Text(
            tr(
                "Średnio z ${if (tanks == 1) "1 baku" else "$tanks baków"}, $cost za 100\u00A0km",
                "Average of ${if (tanks == 1) "1 tank" else "$tanks tanks"}, $cost per 100\u00A0km",
            ),
            color = SignInk, fontSize = 17.sp)
    }
}

@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick,
        modifier.heightIn(min = 60.dp),
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) { Text(text, fontSize = 18.sp) }
}
