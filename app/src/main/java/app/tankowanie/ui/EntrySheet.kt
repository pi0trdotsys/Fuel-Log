package app.tankowanie.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tankowanie.AppLanguage
import app.tankowanie.data.Entry
import app.tankowanie.data.Kind
import app.tankowanie.data.Stats
import app.tankowanie.data.formatKm
import app.tankowanie.data.formatMoney
import app.tankowanie.data.formatPricePerLitre
import app.tankowanie.data.parseKm
import app.tankowanie.data.parseLitres
import app.tankowanie.data.parseMoney
import app.tankowanie.data.plainHundredths
import app.tankowanie.data.plainKm
import app.tankowanie.tr
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val olderDateFormat get() = DateTimeFormatter.ofPattern(tr("d.MM.yy", "d MMM yy"), AppLanguage.locale)
private val dateFormat get() = DateTimeFormatter.ofPattern("d MMM", AppLanguage.locale)

private fun localDate(timeMs: Long): LocalDate =
    Instant.ofEpochMilli(timeMs).atZone(ZoneId.systemDefault()).toLocalDate()

fun formatDate(timeMs: Long): String = when (val date = localDate(timeMs)) {
    LocalDate.now() -> tr("dziś", "today")
    LocalDate.now().minusDays(1) -> tr("wczoraj", "yesterday")
    else -> date.format(if (date.year == LocalDate.now().year) dateFormat else olderDateFormat)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntrySheet(
    kind: Kind,
    existing: Entry?,
    suggestions: List<Int>,
    stats: Stats,
    onDismiss: () -> Unit,
    onSave: (Entry) -> Unit,
    onDelete: (Entry) -> Unit,
) {
    var km by rememberSaveable { mutableStateOf(existing?.let { plainKm(it.tenthsKm) }.orEmpty()) }
    var litres by rememberSaveable { mutableStateOf(existing?.let { plainHundredths(it.centilitres) }.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(existing?.let { plainHundredths(it.grosze) }.orEmpty()) }
    var full by rememberSaveable { mutableStateOf(existing?.fullTank ?: true) }
    // null = teraz, czyli w chwili zapisu.
    var timeMs by rememberSaveable { mutableStateOf(existing?.timeMs) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }

    fun build(tenthsKm: Int? = parseKm(km)): Entry? {
        val time = timeMs ?: System.currentTimeMillis()
        return when (kind) {
            Kind.TRIP -> {
                val distance = tenthsKm ?: return null
                // Poprawka dystansu nie kasuje tego, co zmierzył GPS.
                existing?.copy(tenthsKm = distance, timeMs = time) ?: Entry.trip(distance, time)
            }
            Kind.REFUEL -> Entry.refuel(
                parseLitres(litres) ?: return null, parseMoney(amount) ?: return null, full, time,
            ).copy(id = existing?.id ?: 0)
        }
    }

    ModalBottomSheet(
        onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        dragHandle = null,
    ) {
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 24.dp, bottom = 12.dp)) {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            val submit = { build()?.let(onSave); Unit }

            if (kind == Kind.TRIP) {
                NumberField(tr("Podróż", "Trip"), "km", km, { km = it }, Modifier.focusRequester(focus), ImeAction.Done, submit)
                Hint(parseKm(km)?.let(stats::tripCostGrosze)?.let { tr("ok. ${formatMoney(it)} za paliwo", "about ${formatMoney(it)} of fuel") })
                if (existing == null && suggestions.isNotEmpty()) {
                    Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        suggestions.forEach { value ->
                            OutlinedButton(
                                { build(value)?.let(onSave) },
                                Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp),
                            ) { Text(formatKm(value), color = MaterialTheme.colorScheme.onSurface, style = numbers(18.sp)) }
                        }
                    }
                }
            } else {
                // Obok siebie, jak na wyświetlaczu dystrybutora.
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    NumberField(tr("Paliwo", "Fuel"), "l", litres, { litres = it }, Modifier.focusRequester(focus), ImeAction.Next, weight = Modifier.weight(1f))
                    NumberField(tr("Zapłacono", "Paid"), "zł", amount, { amount = it }, Modifier, ImeAction.Done, submit, Modifier.weight(1.15f))
                }
                val cl = parseLitres(litres)
                val grosze = parseMoney(amount)
                Hint(if (cl != null && grosze != null) formatPricePerLitre(cl, grosze) else null)
                FormRow(Modifier.toggleable(full, role = Role.Switch) { full = it }, tr("Do pełna", "Full tank")) { Switch(full, null) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            FormRow(Modifier.clickable { pickingDate = true }, tr("Data", "Date")) {
                Text(formatDate(timeMs ?: System.currentTimeMillis()), fontSize = 17.sp, textDecoration = TextDecoration.Underline)
            }
            BigButton(tr("Zapisz", "Save"), Modifier.fillMaxWidth().padding(top = 8.dp), enabled = build() != null, onClick = submit)
            if (existing != null) {
                TextButton({ onDelete(existing) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(tr("Usuń wpis", "Delete entry"), color = MaterialTheme.colorScheme.error, fontSize = 16.sp)
                }
            }
        }
    }

    if (pickingDate) {
        DateDialog(timeMs ?: System.currentTimeMillis(), { pickingDate = false }) {
            timeMs = it
            pickingDate = false
        }
    }
}

@Composable
internal fun FormRow(modifier: Modifier, label: String, value: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 17.sp)
        value()
    }
}

/** Stała wysokość, żeby formularz nie skakał podczas pisania. */
@Composable
private fun Hint(text: String?) {
    Text(
        text.orEmpty(),
        Modifier.padding(top = 8.dp, bottom = 12.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = numbers(18.sp),
    )
}

@Composable
internal fun NumberField(
    label: String,
    unit: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier,
    action: ImeAction,
    onDone: () -> Unit = {},
    weight: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    Column(weight) {
        Text(label, fontSize = 16.sp, color = colors.onSurfaceVariant)
        Row {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                modifier = modifier.weight(1f).alignByBaseline()
                    .onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = "$label, $unit" },
                singleLine = true,
                textStyle = numbers(52.sp, bold = true).copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.onSurface),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = action),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
            )
            Text(unit, Modifier.alignByBaseline().padding(start = 6.dp), color = colors.onSurfaceVariant, style = numbers(24.sp))
        }
        HorizontalDivider(thickness = 2.dp, color = if (focused) colors.onSurface else colors.outlineVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(timeMs: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    // DatePicker pracuje na północy UTC, a my trzymamy chwilę w strefie telefonu.
    val state = rememberDatePickerState(
        initialSelectedDateMillis = localDate(timeMs).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) =
                !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(LocalDate.now())
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({
                val picked = state.selectedDateMillis ?: return@TextButton onDismiss()
                val zone = ZoneId.systemDefault()
                val time = Instant.ofEpochMilli(timeMs).atZone(zone).toLocalTime()
                val date = Instant.ofEpochMilli(picked).atZone(ZoneOffset.UTC).toLocalDate()
                onPick(date.atTime(time).atZone(zone).toInstant().toEpochMilli())
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr("Anuluj", "Cancel")) } },
    ) { DatePicker(state) }
}
