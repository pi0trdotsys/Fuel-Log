package app.tankowanie.trip

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.IntentCompat
import app.tankowanie.data.SettingsStore

/** Telefon połączył się z autem albo rozłączył. */
class CarReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val car = SettingsStore.get(context).settings.value.carAddress ?: return
        val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        if (device?.address != car) return
        when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> if (AutoTrips.canRecord(context)) {
                // System może odmówić startu w tle, np. gdy powiązanie z autem zostało usunięte.
                runCatching { TripService.start(context) }.onFailure { Log.w("Tankowanie", "Nie mogę zapisać trasy", it) }
            }
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> TripService.carLeft(context)
        }
    }
}
