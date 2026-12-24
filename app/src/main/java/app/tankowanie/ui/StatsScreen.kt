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
import app.tankowanie.AppLanguage
import app.tankowanie.data.DrivingStats
import app.tankowanie.data.Kind
import app.tankowanie.data.Snapshot
import app.tankowanie.data.day
import app.tankowanie.data.formatLitres
import app.tankowanie.data.formatMoney
import app.tankowanie.data.plainConsumption
import app.tankowanie.tr
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private enum class Period(private val pl: String, private val en: String, val days: Long?) {
    MONTH("30 dni", "30 days", 30), YEAR("12 miesięcy", "12 months", 365), ALL("Wszystko", "All", null);

    val label: String get() = tr(pl, en)
}

internal fun formatShort(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("d MMM", AppLanguage.locale))
private fun oneDecimal(value: Double) = "%.1f".format(AppLanguage.locale, value)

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

        Section(tr("Jazda", "Driving"))
        Line(tr("Dystans", "Distance"), "${stats.km.roundToInt()} km")
        Line(tr("Trasy", "Trips"), "${stats.trips}")
        if (stats.trips > 0) Line(tr("Najdłuższa trasa", "Longest trip"), "${oneDecimal(stats.longestKm)} km")
        val gps = stats.measured
        if (gps != null) {
            Line(tr("Czas za kierownicą", "Time at the wheel"), formatDuration(gps.drivingS))
            Line(tr("Średnia prędkość bez postojów", "Average speed without stops"), "${gps.averageKmh} km/h")
            Line(tr("Najwyższa prędkość", "Top speed"), "${gps.maxKmh} km/h")
            Line(tr("Postoje na trasie", "Standing still"), tr("${gps.standingPercent}% czasu", "${gps.standingPercent}% of the time"))
            Line(tr("Gwałtowne hamowania", "Harsh braking"), tr("${oneDecimal(gps.brakesPer100Km)} na 100 km", "${oneDecimal(gps.brakesPer100Km)} per 100 km"))
            Line(tr("Gwałtowne przyspieszenia", "Hard acceleration"), tr("${oneDecimal(gps.startsPer100Km)} na 100 km", "${oneDecimal(gps.startsPer100Km)} per 100 km"))
        } else {
            Note(
                if (snapshot.settings.carAddress == null) {
                    tr("Czas, prędkość i styl jazdy pokażę, gdy włączysz automatyczny zapis tras w ustawieniach.", "Turn on automatic trips in the settings to see time, speed and driving style.")
                } else {
                    tr("Czas, prędkość i styl jazdy pokażę po pierwszej trasie zapisanej automatycznie.", "Time, speed and driving style will show after the first trip recorded automatically.")
                },
            )
        }

        Section(tr("Paliwo", "Fuel"))
        Line(tr("Wydatki", "Spent"), formatMoney(stats.spentGrosze))
        Line(tr("Zatankowano", "Refuelled"), formatLitres((stats.litres * 100).roundToInt()))

        val tanks = snapshot.stats.tanks.filter { it.consumption != null }.takeLast(8)
        if (tanks.size >= 2) {
            Section(tr("Spalanie kolejnych baków, l/100 km", "Consumption per tank, l/100 km"))
            BarChart(
                tanks.map { Bar(formatShort(it.entries.last().day()), it.consumption!!, plainConsumption(it.consumption)) },
                tr("Spalanie kolejnych baków", "Consumption per tank"),
            )
        }

        if (stats.km > 0) {
            Section(tr("Kiedy jeździsz, km", "When you drive, km"))
            BarChart(
                tr("pon wt śr czw pt sob nd", "Mon Tue Wed Thu Fri Sat Sun").split(' ').zip(stats.kmByWeekday) { day, km ->
                    Bar(day, km, "${km.roundToInt()}")
                },
                tr("Dystans według dnia tygodnia", "Distance by day of the week"),
            )
        }

        val fuel = snapshot.settings.fuel
        val from = today.minusDays(182)
        val average = snapshot.prices.weeks.filter { it.date >= from }.mapNotNull { w -> w.zloty[fuel]?.let { Point(w.date, it) } }
        if (average.size >= 2) {
            Section(tr("${fuel.label}: cena litra w pół roku, zł", "${fuel.label}: price per litre over six months, zł"))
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
