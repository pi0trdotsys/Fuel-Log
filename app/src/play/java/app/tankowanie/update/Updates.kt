package app.tankowanie.update

import android.app.Application
import androidx.compose.runtime.Composable

// Wariant „play": aplikację aktualizuje Google Play, więc nie ma tu czego sprawdzać ani pokazywać.

fun startUpdates(app: Application) = Unit

fun holdUpdates(hold: Boolean) = Unit

@Composable
fun UpdateOffer() = Unit

@Composable
fun UpdateSettings() = Unit
