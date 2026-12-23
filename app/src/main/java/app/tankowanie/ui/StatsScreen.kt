package app.tankowanie.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tankowanie.data.DrivingStats
import app.tankowanie.data.Kind
import app.tankowanie.data.Snapshot
import app.tankowanie.data.day
import app.tankowanie.data.formatLitres
import app.tankowanie.data.formatMoney
import app.tankowanie.data.plainConsumption
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private enum class Period(val label: String, val days: Long?) { MONTH("30 dni", 30), YEAR("12 miesięcy", 365), ALL("Wszystko", null) }

private val PL = Locale.forLanguageTag("pl-PL")
private val short = DateTimeFormatter.ofPattern("d MMM", PL)
internal fun formatShort(date: LocalDate): String = date.format(short)
private fun oneDecimal(value: Double) = "%.1f".format(PL, value)

@Composable
fun StatsScreen(snapshot: Snapshot, padding: PaddingValues) {
    var period by rememberSaveable { mutableStateOf(Period.MONTH) }
    val today = LocalDate.now()
    val stats = remember(snapshot, period, today) {
        DrivingStats.of(snapshot.entries, period.days?.let { today.minusDays(it - 1) })
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)
            .padding(horizontal = Edge).padding(top = 12.dp, bottom = 32.dp),
    ) {
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Period.entries.forEach { ChoiceButton(it.label, it == period) { period = it } }
        }

        Section("Jazda")
        Line("Dystans", "${stats.km.roundToInt()} km")
        Line("Trasy", "${stats.trips}")
        if (stats.trips > 0) Line("Najdłuższa trasa", "${oneDecimal(stats.longestKm)} km")
        val gps = stats.measured
        if (gps != null) {
            Line("Czas za kierownicą", formatDuration(gps.drivingS))
            Line("Średnia prędkość bez postojów", "${gps.averageKmh} km/h")
            Line("Najwyższa prędkość", "${gps.maxKmh} km/h")
            Line("Postoje na trasie", "${gps.standingPercent}% czasu")
            Line("Gwałtowne hamowania", "${oneDecimal(gps.brakesPer100Km)} na 100 km")
            Line("Gwałtowne przyspieszenia", "${oneDecimal(gps.startsPer100Km)} na 100 km")
        } else {
            Note(
                if (snapshot.settings.carAddress == null) {
                    "Czas, prędkość i styl jazdy pokażę, gdy włączysz automatyczny zapis tras w ustawieniach."
                } else {
                    "Czas, prędkość i styl jazdy pokażę po pierwszej trasie zapisanej automatycznie."
                },
            )
        }

        Section("Paliwo")
        Line("Wydatki", formatMoney(stats.spentGrosze))
        Line("Zatankowano", formatLitres((stats.litres * 100).roundToInt()))

        val tanks = snapshot.stats.tanks.filter { it.consumption != null }.takeLast(8)
        if (tanks.size >= 2) {
            Section("Spalanie kolejnych baków, l/100 km")
            BarChart(
                tanks.map { Bar(formatShort(it.entries.last().day()), it.consumption!!, plainConsumption(it.consumption)) },
                "Spalanie kolejnych baków",
            )
        }

        if (stats.km > 0) {
            Section("Kiedy jeździsz, km")
            BarChart(
                listOf("pon", "wt", "śr", "czw", "pt", "sob", "nd").zip(stats.kmByWeekday) { day, km ->
                    Bar(day, km, "${km.roundToInt()}")
                },
                "Dystans według dnia tygodnia",
            )
        }

        val fuel = snapshot.settings.fuel
        val from = today.minusDays(182)
        val average = snapshot.prices.weeks.filter { it.date >= from }.mapNotNull { w -> w.zloty[fuel]?.let { Point(w.date, it) } }
        if (average.size >= 2) {
            Section("${fuel.label}: cena litra w pół roku, zł")
            val own = snapshot.entries.filter { it.kind == Kind.REFUEL && it.day() >= average.first().date }
                .map { Point(it.day(), it.grosze.toDouble() / it.centilitres) }
            PriceChart(average, own, today)
        }
    }
}

@Composable
internal fun Section(title: String) {
    Text(title, Modifier.padding(top = 28.dp, bottom = 6.dp), fontSize = 17.sp)
    HorizontalDivider(Modifier.padding(bottom = 6.dp), thickness = 2.dp, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun Line(label: String, value: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) {}) {
        Text(
            label, Modifier.alignByBaseline().weight(1f).padding(end = 12.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp,
        )
        Text(value, Modifier.alignByBaseline(), style = numbers(20.sp))
    }
}

@Composable
internal fun Note(text: String) {
    Text(
        text, Modifier.padding(vertical = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp, lineHeight = 21.sp,
    )
}
