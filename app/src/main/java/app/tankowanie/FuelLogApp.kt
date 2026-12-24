package app.tankowanie

import android.app.Application
import android.content.res.Configuration
import app.tankowanie.background.Notifications

/** Ustala język, zanim zadziała cokolwiek: ekran, zapis trasy w tle, przypomnienie albo ekran auta. */
class FuelLogApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLanguage.refresh(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        AppLanguage.refresh(this)
        // Android pokazuje nazwy rodzajów powiadomień w swoich ustawieniach.
        Notifications.createChannels(this)
    }
}
