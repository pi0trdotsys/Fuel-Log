package app.tankowanie.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tankowanie.data.Entry
import app.tankowanie.data.Journal
import app.tankowanie.data.Settings
import app.tankowanie.data.SettingsStore
import app.tankowanie.data.Snapshot
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class JournalViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = Journal.dao(app)
    private val settings = SettingsStore.get(app)

    /** null, dopóki baza się nie wczyta. */
    val snapshot = Snapshot.flow(app).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(entry: Entry) { viewModelScope.launch { dao.save(entry) } }
    fun delete(entry: Entry) { viewModelScope.launch { dao.delete(entry.id) } }
    fun change(change: (Settings) -> Settings) = settings.update(change)
}
