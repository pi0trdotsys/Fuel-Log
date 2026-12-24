package app.tankowanie.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tankowanie.data.Entry
import app.tankowanie.data.Kind
import app.tankowanie.data.Snapshot
import app.tankowanie.data.Stats
import app.tankowanie.data.Tank
import app.tankowanie.data.formatKm
import app.tankowanie.data.formatLitres
import app.tankowanie.data.formatMoney
import app.tankowanie.data.formatPricePerLitre
import app.tankowanie.data.plainConsumption
import app.tankowanie.tr

@Composable
fun JournalList(snapshot: Snapshot, padding: PaddingValues, onOpen: (Entry) -> Unit) {
    val stats = snapshot.stats
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        snapshot.forecast?.let { item(key = "dlaczego") { Reasons(it.reasons) } }
        stats.tanks.asReversed().forEachIndexed { index, tank ->
            item { TankHeader(tank, first = index == 0) }
            items(tank.entries.asReversed(), key = { it.id }) { entry ->
                EntryRow(entry, stats) { onOpen(entry) }
            }
        }
    }
}

/** Prognoza ma być do sprawdzenia, a nie do wierzenia na słowo. */
@Composable
private fun Reasons(reasons: List<String>) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.heightIn(min = 48.dp).padding(horizontal = Edge),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(tr("Skąd ta prognoza", "Why this forecast"), Modifier.weight(1f), fontSize = 16.sp)
            Text(if (open) tr("Ukryj", "Hide") else tr("Pokaż", "Show"), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
        }
        if (open) Column(Modifier.padding(horizontal = Edge).padding(bottom = 8.dp)) {
            reasons.forEach {
                Text(it, Modifier.padding(bottom = 10.dp), fontSize = 16.sp, lineHeight = 23.sp)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                    if (tank.closed) tr("Przed pierwszym pomiarem", "Before the first measurement") else tr("Obecny bak", "Current tank"),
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
            .clickable(onClickLabel = if (isTrip) tr("Edytuj podróż", "Edit trip") else tr("Edytuj tankowanie", "Edit refuel"), onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = Edge, vertical = 12.dp),
    ) {
        Text(formatDate(entry.timeMs), Modifier.alignByBaseline().width(dateWidth), color = quiet, fontSize = 15.sp)
        if (isTrip) {
            Column(Modifier.alignByBaseline().weight(1f)) {
                Text(formatKm(entry.tenthsKm), style = numbers(20.sp))
                if (entry.measured) Text(formatDuration(entry.durationS), color = quiet, style = numbers(16.sp))
            }
            stats.tripCostGrosze(entry.tenthsKm)?.let {
                Text(tr("ok. ${formatMoney(it)}", "about ${formatMoney(it)}"), Modifier.alignByBaseline(), color = quiet, style = numbers(18.sp))
            }
        } else {
            Column(Modifier.alignByBaseline().weight(1f)) {
                Text(formatLitres(entry.centilitres), style = numbers(20.sp, bold = true))
                Text(
                    formatPricePerLitre(entry.centilitres, entry.grosze) + if (entry.fullTank) "" else tr(", nie do pełna", ", not full"),
                    color = quiet, style = numbers(16.sp),
                )
            }
            Text(formatMoney(entry.grosze), Modifier.alignByBaseline(), style = numbers(20.sp, bold = true))
        }
    }
}

fun formatDuration(seconds: Int): String {
    val minutes = (seconds + 30) / 60
    return if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"
}
