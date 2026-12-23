package app.tankowanie.background

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.tankowanie.R
import app.tankowanie.data.Advice
import app.tankowanie.data.Entry
import app.tankowanie.data.amount
import app.tankowanie.data.formatKm
import app.tankowanie.data.title
import app.tankowanie.ui.MainActivity

object Notifications {
    const val TRIP_CHANNEL = "trasa"
    private const val ADVICE_CHANNEL = "tankowanie"
    const val TRIP_ID = 1
    private const val SAVED_ID = 2
    private const val ADVICE_ID = 3

    fun createChannels(context: Context) = context.getSystemService(NotificationManager::class.java)
        .createNotificationChannels(
            listOf(
                NotificationChannel(TRIP_CHANNEL, "Zapis trasy", NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(ADVICE_CHANNEL, "Pora zatankować", NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )

    fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    // Bez zgody na powiadomienia notify() po prostu nic nie robi.
    private fun show(context: Context, id: Int, channel: String, title: String, text: String) {
        createChannels(context)
        context.getSystemService(NotificationManager::class.java).notify(
            id,
            NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_gauge_small)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(openApp(context))
                .setAutoCancel(true)
                .build(),
        )
    }

    fun tripSaved(context: Context, trip: Entry) = show(
        context, SAVED_ID, TRIP_CHANNEL, "Zapisana trasa: ${formatKm(trip.tenthsKm)}", "Dotknij, żeby zobaczyć dziennik.",
    )

    fun refuel(context: Context, advice: Advice, rangeKm: Int) = show(
        context, ADVICE_ID, ADVICE_CHANNEL, advice.title(), "Zasięg ok. $rangeKm km. ${advice.amount()}.",
    )
}
