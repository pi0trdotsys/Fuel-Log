package app.tankowanie.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tankowanie.data.Entry
import app.tankowanie.data.Kind
import app.tankowanie.data.Stats
import app.tankowanie.data.Tank
import app.tankowanie.data.formatKm
import app.tankowanie.data.formatLitres
import app.tankowanie.data.formatMoney
import app.tankowanie.data.formatPricePerLitre
import app.tankowanie.data.frequentTrips
import app.tankowanie.data.plainConsumption
import kotlinx.coroutines.launch

private val Edge = 20.dp

@Composable
fun JournalScreen(entries: List<Entry>, onSave: (Entry) -> Unit, onDelete: (Entry) -> Unit) {
    val stats = remember(entries) { Stats.of(entries) }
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
        topBar = { Result(stats) },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
                    .navigationBarsPadding().padding(horizontal = Edge, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BigButton("Podróż", Modifier.weight(1f)) { open(Kind.TRIP) }
                BigButton("Tankowanie", Modifier.weight(1f)) { open(Kind.REFUEL) }
            }
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            stats.tanks.asReversed().forEachIndexed { index, tank ->
                item { TankHeader(tank, first = index == 0) }
                items(tank.entries.asReversed(), key = { it.id }) { entry ->
                    EntryRow(entry, stats) { open(entry.kind, entry.id) }
                }
            }
        }
    }

    formKind?.let { kind ->
        EntrySheet(
            kind = kind,
            existing = entries.find { it.id == formId },
            suggestions = remember(entries) { frequentTrips(entries, limit = 3) },
            stats = stats,
            onDismiss = { formKind = null },
            onSave = {
                onSave(it)
                formKind = null
            },
            onDelete = { entry ->
                onDelete(entry)
                formKind = null
                scope.launch {
                    val result = snackbar.showSnackbar("Usunięto wpis", actionLabel = "Cofnij")
                    if (result == SnackbarResult.ActionPerformed) onSave(entry)
                }
            },
        )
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

/** Jedna liczba, po którą otwiera się tę aplikację. */
@Composable
private fun Result(stats: Stats) {
    Column(
        Modifier.fillMaxWidth().background(SignYellow).statusBarsPadding()
            .padding(start = Edge, end = Edge, top = 20.dp, bottom = 16.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        val average = stats.averageConsumption
        if (average == null) {
            Text(
                if (stats.tanks.any { it.closed }) {
                    "Spalanie policzę po następnym tankowaniu do pełna."
                } else {
                    "Zatankuj do pełna i dodaj wpis. Od tego momentu liczę spalanie."
                },
                color = SignInk,
                fontSize = 22.sp,
                lineHeight = 30.sp,
            )
            return@Column
        }
        // Rozmiar w dp: ta liczba i tak jest ogromna, a powiększona nie zmieściłaby się z jednostką.
        val huge = with(LocalDensity.current) { 104.dp.toSp() }
        Row {
            Text(
                plainConsumption(average), Modifier.alignByBaseline(),
                color = SignInk, style = numbers(huge, bold = true).copy(lineHeight = huge),
            )
            Text(
                "l/100 km", Modifier.alignByBaseline().padding(start = 10.dp),
                color = SignInk, style = numbers(26.sp),
            )
        }
        val tanks = if (stats.measuredTanks == 1) "1 baku" else "${stats.measuredTanks} baków"
        val cost = stats.tripCostGrosze(1000)?.let(::formatMoney)
        Text("Średnio z $tanks, $cost za 100\u00A0km", color = SignInk, fontSize = 16.sp)
    }
}

/** Historia jest podzielona na baki, bo spalanie mierzymy od pełnego do pełnego. */
@Composable
private fun TankHeader(tank: Tank, first: Boolean) {
    Column(Modifier.padding(horizontal = Edge).padding(top = if (first) 12.dp else 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            val consumption = tank.consumption
            if (consumption != null) {
                Text(plainConsumption(consumption), Modifier.alignByBaseline(), style = numbers(30.sp, bold = true))
                Text(
                    "l/100 km", Modifier.alignByBaseline().padding(start = 6.dp).weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = numbers(17.sp),
                )
            } else {
                Text(
                    if (tank.closed) "Przed pierwszym pomiarem" else "Obecny bak",
                    Modifier.alignByBaseline().weight(1f), fontSize = 17.sp,
                )
            }
            if (tank.tenthsKm > 0) {
                Text(formatKm(tank.tenthsKm), Modifier.alignByBaseline(), style = numbers(20.sp))
            }
        }
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun EntryRow(entry: Entry, stats: Stats, onClick: () -> Unit) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val isTrip = entry.kind == Kind.TRIP
    // Kolumna rośnie razem z czcionką, żeby "wczoraj" się nie łamało.
    val dateWidth = with(LocalDensity.current) { 15.sp.toDp() * 4.8f }
    Row(
        Modifier.fillMaxWidth()
            .clickable(onClickLabel = if (isTrip) "Edytuj podróż" else "Edytuj tankowanie", onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = Edge, vertical = 12.dp),
    ) {
        Text(formatDate(entry.timeMs), Modifier.alignByBaseline().width(dateWidth), color = quiet, fontSize = 15.sp)
        if (isTrip) {
            Text(formatKm(entry.tenthsKm), Modifier.alignByBaseline().weight(1f), style = numbers(20.sp))
            stats.tripCostGrosze(entry.tenthsKm)?.let {
                Text("ok. ${formatMoney(it)}", Modifier.alignByBaseline(), color = quiet, style = numbers(18.sp))
            }
        } else {
            Column(Modifier.alignByBaseline().weight(1f)) {
                Text(formatLitres(entry.centilitres), style = numbers(20.sp, bold = true))
                Text(
                    formatPricePerLitre(entry.centilitres, entry.grosze) + if (entry.fullTank) "" else ", nie do pełna",
                    color = quiet, style = numbers(16.sp),
                )
            }
            Text(formatMoney(entry.grosze), Modifier.alignByBaseline(), style = numbers(20.sp, bold = true))
        }
    }
}
