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

/** Czego jeszcze brakuje, żeby trasy zapisywały się same. Kolejność ma znaczenie. */
enum class SetupStep(val button: String, val why: String) {
    BLUETOOTH("Wybierz auto", "Zapis zaczyna się, gdy telefon połączy się z autem przez Bluetooth."),
    CAR("Wybierz auto", "Wskaż auto spośród sparowanych urządzeń Bluetooth."),
    LOCATION("Zezwól na lokalizację", "Dystans mierzy GPS. Zapisuję tylko sumy, bez miejsc i przebiegu trasy."),
    BACKGROUND(
        "Zezwól zawsze",
        "Telefon jest wtedy w kieszeni, więc potrzebna jest lokalizacja \"zawsze\". Używam jej tylko podczas połączenia z autem.",
    ),
    NOTIFICATIONS("Zezwól na powiadomienia", "Dam znać, gdy zapiszę trasę i gdy pora zatankować."),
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
            failed("Ten telefon nie pozwala powiązać auta z aplikacją.")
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
            override fun onFailure(error: CharSequence?) = failed("Nie udało się powiązać auta. Włącz Bluetooth i spróbuj w aucie.")
        }, null)
    }
}
