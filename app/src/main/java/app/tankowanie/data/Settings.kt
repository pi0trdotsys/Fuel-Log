package app.tankowanie.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class Settings(
    val fuel: Fuel = Fuel.PB95,
    val tankLitres: Int? = null,
    /** l/100 km w dziesiątych; używane, dopóki nie ma własnego pomiaru. */
    val startConsumption: Int? = null,
    /** Auto, z którym połączenie Bluetooth rozpoczyna zapis trasy. */
    val carAddress: String? = null,
    val carName: String? = null,
)

class SettingsStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("ustawienia", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(
        Settings(
            fuel = Fuel.entries.find { it.name == prefs.getString("fuel", null) } ?: Fuel.PB95,
            tankLitres = prefs.getInt("tank", 0).takeIf { it > 0 },
            startConsumption = prefs.getInt("consumption", 0).takeIf { it > 0 },
            carAddress = prefs.getString("carAddress", null),
            carName = prefs.getString("carName", null),
        ),
    )
    val settings: StateFlow<Settings> = state

    fun update(change: (Settings) -> Settings) {
        val new = change(state.value)
        prefs.edit {
            putString("fuel", new.fuel.name)
            putInt("tank", new.tankLitres ?: 0)
            putInt("consumption", new.startConsumption ?: 0)
            putString("carAddress", new.carAddress)
            putString("carName", new.carName)
        }
        state.value = new
    }

    companion object {
        @Volatile private var instance: SettingsStore? = null
        fun get(context: Context): SettingsStore = instance ?: synchronized(this) {
            instance ?: SettingsStore(context.applicationContext).also { instance = it }
        }
    }
}
