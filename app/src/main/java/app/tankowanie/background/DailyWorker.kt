package app.tankowanie.background

import android.content.Context
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.tankowanie.data.Kind
import app.tankowanie.data.PriceStore
import app.tankowanie.data.Snapshot
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/** Raz dziennie: nowe ceny, jeśli mogły się pojawić, i przypomnienie, gdy pora zatankować. */
class DailyWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val today = LocalDate.now()
        val store = PriceStore.get(context)
        // Ceny są z poniedziałku i ukazują się w tym samym tygodniu, więc częściej nie ma po co pytać.
        if (ChronoUnit.DAYS.between(store.prices.value.weeks.last().date, today) >= 7) store.refresh()
        remind(context, Snapshot.flow(context).first(), today)
        return Result.success()
    }

    companion object {
        private const val KEY = "bak"

        /** Jedno przypomnienie na bak, a nie codziennie to samo. */
        fun remind(context: Context, snapshot: Snapshot, today: LocalDate) {
            val forecast = snapshot.forecast ?: return
            val advice = forecast.advice ?: return
            if (ChronoUnit.DAYS.between(today, advice.by) > 1) return

            val prefs = context.getSharedPreferences("przypomnienia", Context.MODE_PRIVATE)
            val lastRefuel = snapshot.entries.filter { it.kind == Kind.REFUEL }.maxOfOrNull { it.timeMs } ?: 0L
            if (prefs.getLong(KEY, -1) == lastRefuel) return
            Notifications.refuel(context, advice, forecast.rangeKm)
            prefs.edit { putLong(KEY, lastRefuel) }
        }

        // Bez warunku sieci: przypomnienie działa też offline, a ceny spróbują jutro.
        fun schedule(context: Context) = WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "codziennie", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<DailyWorker>(1, TimeUnit.DAYS).build(),
        )
    }
}
