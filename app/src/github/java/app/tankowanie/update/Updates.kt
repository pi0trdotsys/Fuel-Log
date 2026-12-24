package app.tankowanie.update

import android.app.Application
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tankowanie.AppLanguage
import app.tankowanie.tr
import app.tankowanie.trip.TripService
import app.tankowanie.ui.Note

// Wariant „github": aktualizacje z wydań tego repozytorium, w języku aplikacji.

/** Od teraz aplikacja sama szuka nowej wersji, gdy ją otwierasz. */
fun startUpdates(app: Application) = AppUpdater.start(app)

/** Instalacja zamyka aplikację, więc nie może się zacząć w trakcie zapisu trasy. */
fun holdUpdates(hold: Boolean) = AppUpdater.setBusy(hold)

/** Okno z nową wersją i jej zmianami oraz, raz po aktualizacji, „Co nowego". */
@Composable
fun UpdateOffer() = UpdateHost(remember { UpdateTexts(AppLanguage.polish.value) })

@Composable
fun UpdateSettings() {
    UpdateCard(Modifier.padding(top = 28.dp), remember { UpdateTexts(AppLanguage.polish.value) })
    if (TripService.running) Note(tr("Trwa zapis trasy. Nową wersję zainstalujesz, gdy trasa się skończy.", "A trip is being recorded. You can install the new version when it ends."))
}
