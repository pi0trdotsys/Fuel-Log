package app.tankowanie.ui

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.tankowanie.background.DailyWorker
import app.tankowanie.update.UpdateOffer
import app.tankowanie.update.startUpdates

class MainActivity : ComponentActivity() {
    private val model: JournalViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        showAppSplash()
        super.onCreate(savedInstanceState)
        // Pod paskiem stanu jest zawsze żółte tło, więc ikony muszą być ciemne.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        DailyWorker.schedule(this)
        startUpdates(application)
        setContent {
            JournalTheme {
                val snapshot by model.snapshot.collectAsState()
                snapshot?.let { AppScreen(it, model::save, model::delete, model::change) }
                UpdateOffer()
            }
        }
    }
}
