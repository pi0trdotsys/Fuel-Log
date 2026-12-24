package app.tankowanie.ui

import android.app.Activity
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.tankowanie.AppLanguage
import app.tankowanie.data.Fuel
import app.tankowanie.data.Settings
import app.tankowanie.data.Snapshot
import app.tankowanie.data.parseKm
import app.tankowanie.data.plainHundredths
import app.tankowanie.data.plainKm
import app.tankowanie.tr
import app.tankowanie.trip.AutoTrips
import app.tankowanie.trip.SetupStep
import app.tankowanie.update.UpdateSettings
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(snapshot: Snapshot, padding: PaddingValues, onChange: ((Settings) -> Settings) -> Unit) {
    val settings = snapshot.settings
    Column(
        Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = Edge).padding(bottom = 32.dp),
    ) {
        Section(tr("Auto", "Car"))
        Row(Modifier.padding(vertical = 8.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Fuel.entries.forEach { fuel ->
                ChoiceButton(fuel.label, fuel == settings.fuel) { onChange { it.copy(fuel = fuel) } }
            }
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            var tank by rememberSaveable { mutableStateOf(settings.tankLitres?.toString().orEmpty()) }
            NumberField(tr("Pojemność baku", "Tank size"), "l", tank, { text ->
                tank = text
                onChange { it.copy(tankLitres = parseKm(text)?.let { t -> (t + 5) / 10 }?.takeIf { l -> l in 10..200 }) }
            }, Modifier, ImeAction.Next, weight = Modifier.weight(1f))
            var consumption by rememberSaveable { mutableStateOf(settings.startConsumption?.let(::plainKm).orEmpty()) }
            NumberField(tr("Typowe spalanie", "Typical use"), "l/100", consumption, { text ->
                consumption = text
                onChange { it.copy(startConsumption = parseKm(text)?.takeIf { c -> c in 10..400 }) }
            }, Modifier, ImeAction.Done, weight = Modifier.weight(1.15f))
        }
        Note(tr("Typowego spalania używam tylko do czasu, aż zmierzę prawdziwe.", "The typical value counts only until I have measured the real one."))

        Section(tr("Automatyczny zapis tras", "Automatic trips"))
        AutoTripsSetup(settings, onChange)

        Section(tr("Ceny paliw", "Fuel prices"))
        val last = snapshot.prices.weeks.last()
        last.zloty[settings.fuel]?.let {
            Note(
                tr(
                    "${settings.fuel.label}: średnio ${plainHundredths((it * 100).roundToInt())} zł/l, stan na ${formatShort(last.date)}. " +
                        "Źródło: Komisja Europejska, Weekly Oil Bulletin. Nowe ceny pobieram raz w tygodniu.",
                    "${settings.fuel.label}: ${plainHundredths((it * 100).roundToInt())} zł/l on average as of ${formatShort(last.date)}. " +
                        "Source: European Commission, Weekly Oil Bulletin. New prices are downloaded once a week.",
                ),
            )
        }

        // Nazwa po obu stronach, żeby dało się ją znaleźć także w obcym języku.
        Section(tr("Język · Language", "Language · Język"))
        LanguageChoice()

        UpdateSettings()
        StudioBadge()
    }
}

@Composable
private fun AutoTripsSetup(settings: Settings, onChange: ((Settings) -> Settings) -> Unit) {
    val context = LocalContext.current
    // Zgody można zmienić poza aplikacją, więc sprawdzamy je po każdym powrocie.
    var checked by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        checked++
        onPauseOrDispose { }
    }
    val step = remember(checked, settings) { AutoTrips.nextStep(context, settings) }
    var picking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var chosen by remember { mutableStateOf<BluetoothDevice?>(null) }

    val permissions = rememberLauncherForActivityResult(RequestMultiplePermissions()) { granted ->
        checked++
        val activity = context.activity()
        val blocked = granted.isNotEmpty() && granted.values.none { it } && activity != null &&
            granted.keys.none { ActivityCompat.shouldShowRequestPermissionRationale(activity, it) }
        // Po dwóch odmowach system nie pokazuje już pytania; zostają ustawienia telefonu.
        if (blocked) context.startActivity(
            Intent(ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
        ) else if (AutoTrips.nextStep(context, settings) == SetupStep.CAR) picking = true
    }
    val association = rememberLauncherForActivityResult(StartIntentSenderForResult()) { result ->
        val device = chosen
        if (result.resultCode == Activity.RESULT_OK && device != null) {
            @Suppress("MissingPermission") // zgoda BLUETOOTH_CONNECT jest wcześniejszym krokiem
            val name = device.name ?: device.address
            onChange { it.copy(carAddress = device.address, carName = name) }
        }
    }

    if (step == null) {
        Note(tr("Włączony. Gdy telefon połączy się z autem ${settings.carName}, zacznę mierzyć trasę, a po rozłączeniu ją zapiszę.", "On. When the phone connects to ${settings.carName}, I start measuring the trip, and save it when it disconnects."))
        // Xiaomi domyślnie nie pozwala budzić aplikacji w tle, a stanu tego przełącznika nie da się oficjalnie odczytać.
        if (Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)) {
            Note(tr("Na telefonie Xiaomi włącz jeszcze autostart aplikacji Tankowanie w ustawieniach telefonu. Bez tego system może nie obudzić jej w aucie.", "On a Xiaomi phone also turn on autostart for Fuel Log in the phone settings. Without it the system may not wake the app in the car."))
        }
    } else {
        Note(step.why)
        BigButton(step.button, Modifier.fillMaxWidth()) {
            error = null
            if (step == SetupStep.CAR) picking = true else permissions.launch(AutoTrips.permissions(step))
        }
    }
    error?.let { Text(it, Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error, fontSize = 15.sp) }
    if (settings.carAddress != null) {
        TextButton(
            {
                AutoTrips.forget(context, settings.carAddress)
                onChange { it.copy(carAddress = null, carName = null) }
            },
            Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp),
        ) { Text(tr("Odłącz auto ${settings.carName}", "Unlink ${settings.carName}"), fontSize = 16.sp) }
    }

    if (picking) {
        val devices = remember { AutoTrips.pairedDevices(context) }
        AlertDialog(
            onDismissRequest = { picking = false },
            shape = RoundedCornerShape(12.dp),
            title = { Text(tr("Które to auto?", "Which one is your car?"), fontSize = 20.sp) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (devices.isEmpty()) Text(tr("Nie ma sparowanych urządzeń. Połącz telefon z autem w ustawieniach Bluetooth.", "No paired devices. Connect the phone to the car in the Bluetooth settings."))
                    devices.forEach { device ->
                        @Suppress("MissingPermission")
                        val name = device.name ?: device.address
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                                picking = false
                                chosen = device
                                AutoTrips.associate(
                                    context, device,
                                    confirm = { association.launch(IntentSenderRequest.Builder(it).build()) },
                                    failed = { error = it },
                                )
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) { Text(name, fontSize = 17.sp) }
                    }
                }
            },
            confirmButton = { TextButton({ picking = false }) { Text(tr("Anuluj", "Cancel")) } },
        )
    }
}

private fun Context.activity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}

/** Język aplikacji: jak w telefonie, polski albo angielski. */
@Composable
private fun LanguageChoice() {
    val context = LocalContext.current
    val chosen = AppLanguage.chosen(context)
    FlowRow(
        Modifier.padding(vertical = 8.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(null to tr("Jak w telefonie", "Same as phone"), "pl" to "Polski", "en" to "English").forEach { (tag, name) ->
            ChoiceButton(name, tag == chosen) {
                AppLanguage.choose(context, tag)
                // Od Androida 13 ekran odświeża sam system.
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) context.activity()?.recreate()
            }
        }
    }
}

/** Wybór jednej z kilku krótkich opcji. */
@Composable
internal fun ChoiceButton(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(6.dp),
        color = if (selected) colors.primary else colors.surface,
        contentColor = if (selected) colors.onPrimary else colors.onSurface,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outline),
    ) {
        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, fontSize = 16.sp)
        }
    }
}
