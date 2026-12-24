package app.tankowanie.trip

import android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.POST_NOTIFICATIONS
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.companion.AssociationRequest
import android.companion.BluetoothDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import app.tankowanie.data.Settings
import app.tankowanie.tr

/** Czego jeszcze brakuje, żeby trasy zapisywały się same. Kolejność ma znaczenie. */
enum class SetupStep {
    BLUETOOTH, CAR, LOCATION, BACKGROUND, NOTIFICATIONS;

    val button: String
        get() = when (this) {
            BLUETOOTH, CAR -> tr("Wybierz auto", "Choose the car")
            LOCATION -> tr("Zezwól na lokalizację", "Allow location")
            BACKGROUND -> tr("Zezwól zawsze", "Allow all the time")
            NOTIFICATIONS -> tr("Zezwól na powiadomienia", "Allow notifications")
        }

    val why: String
        get() = when (this) {
            BLUETOOTH -> tr(
                "Zapis zaczyna się, gdy telefon połączy się z autem przez Bluetooth.",
                "Recording starts when the phone connects to the car over Bluetooth.",
            )
            CAR -> tr("Wskaż auto spośród sparowanych urządzeń Bluetooth.", "Pick your car from the paired Bluetooth devices.")
            LOCATION -> tr(
                "Dystans mierzy GPS. Zapisuję tylko sumy, bez miejsc i przebiegu trasy.",
                "GPS measures the distance. I save only the totals, never the places or the route.",
            )
            BACKGROUND -> tr(
                "Telefon jest wtedy w kieszeni, więc potrzebna jest lokalizacja \"zawsze\". Używam jej tylko podczas połączenia z autem.",
                "The phone is in your pocket then, so location has to be allowed \"all the time\". I use it only while connected to the car.",
            )
            NOTIFICATIONS -> tr(
                "Dam znać, gdy zapiszę trasę i gdy pora zatankować.",
                "I will tell you when a trip is saved and when it is time to refuel.",
            )
        }
}

object AutoTrips {
    private fun has(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun nextStep(context: Context, settings: Settings): SetupStep? = when {
        Build.VERSION.SDK_INT >= 31 && !has(context, BLUETOOTH_CONNECT) -> SetupStep.BLUETOOTH
        settings.carAddress == null || !associated(context, settings.carAddress) -> SetupStep.CAR
        !has(context, ACCESS_FINE_LOCATION) -> SetupStep.LOCATION
        !has(context, ACCESS_BACKGROUND_LOCATION) -> SetupStep.BACKGROUND
        Build.VERSION.SDK_INT >= 33 && !has(context, POST_NOTIFICATIONS) -> SetupStep.NOTIFICATIONS
        else -> null
    }

    /** Kopia zapasowa przenosi na nowy telefon wybór auta, ale nie powiązanie w systemie. */
    @Suppress("DEPRECATION") // następca wymaga API 33
    private fun associated(context: Context, address: String): Boolean = runCatching {
        context.getSystemService(CompanionDeviceManager::class.java).associations.any { it.equals(address, ignoreCase = true) }
    }.getOrDefault(false)

    @Suppress("DEPRECATION")
    fun forget(context: Context, address: String) {
        runCatching { context.getSystemService(CompanionDeviceManager::class.java).disassociate(address) }
    }

    /** Powiadomienia są miłe, ale do samego zapisu niepotrzebne. */
    fun canRecord(context: Context): Boolean =
        has(context, ACCESS_FINE_LOCATION) && has(context, ACCESS_BACKGROUND_LOCATION)

    fun permissions(step: SetupStep): Array<String> = when (step) {
        SetupStep.BLUETOOTH -> arrayOf(BLUETOOTH_CONNECT)
        SetupStep.CAR -> emptyArray()
        SetupStep.LOCATION -> arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)
        SetupStep.BACKGROUND -> arrayOf(ACCESS_BACKGROUND_LOCATION)
        SetupStep.NOTIFICATIONS -> arrayOf(POST_NOTIFICATIONS)
    }

    @SuppressLint("MissingPermission") // krok BLUETOOTH jest przed krokiem CAR
    fun pairedDevices(context: Context): List<BluetoothDevice> =
        context.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices.orEmpty()
            .sortedBy { it.name ?: it.address }

    /**
     * Wiąże aplikację z autem. Bez tego Android 12+ nie pozwala zacząć pomiaru w tle.
     * [confirm] dostaje systemowe okno do pokazania, [failed] opis błędu.
     */
    fun associate(context: Context, device: BluetoothDevice, confirm: (IntentSender) -> Unit, failed: (String) -> Unit) {
        val manager = context.getSystemService(CompanionDeviceManager::class.java)
        if (manager == null || !context.packageManager.hasSystemFeature(PackageManager.FEATURE_COMPANION_DEVICE_SETUP)) {
            failed(tr("Ten telefon nie pozwala powiązać auta z aplikacją.", "This phone cannot link a car with the app."))
            return
        }
        val request = AssociationRequest.Builder()
            .addDeviceFilter(BluetoothDeviceFilter.Builder().setAddress(device.address).build())
            .setSingleDevice(true)
            .build()
        manager.associate(request, object : CompanionDeviceManager.Callback() {
            // Android 12 i starsze; od 13 system woła onAssociationPending.
            @Suppress("OVERRIDE_DEPRECATION")
            override fun onDeviceFound(intentSender: IntentSender) = confirm(intentSender)
            override fun onAssociationPending(intentSender: IntentSender) = confirm(intentSender)
            override fun onFailure(error: CharSequence?) = failed(tr("Nie udało się powiązać auta. Włącz Bluetooth i spróbuj w aucie.", "Could not link the car. Turn on Bluetooth and try inside the car."))
        }, null)
    }
}
