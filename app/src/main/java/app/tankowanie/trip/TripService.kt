package app.tankowanie.trip

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import app.tankowanie.R
import app.tankowanie.background.Notifications
import app.tankowanie.data.EntryDao
import app.tankowanie.data.Journal
import app.tankowanie.data.formatKm
import app.tankowanie.tr
import app.tankowanie.update.holdUpdates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Mierzy trasę od połączenia z autem do rozłączenia. Uruchamia ją [CarReceiver]. */
class TripService : Service(), LocationListener {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var locations: LocationManager
    private lateinit var dao: EntryDao
    private var meter: TripMeter? = null
    private var entryId = 0L
    private var savedAtMs = 0L

    /** Po rozłączeniu telefon może już iść z kierowcą, więc tych odczytów nie liczymy. */
    private var inCar = true

    /** Rozłączenie na chwilę, np. przy starcie silnika, nie kończy trasy. */
    private val finish = Runnable { stopSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        locations = getSystemService(LocationManager::class.java)
        dao = Journal.dao(this)
    }

    @SuppressLint("MissingPermission") // sprawdza AutoTrips.canRecord przed startem usługi
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopSelf()
            ACTION_CAR_LEFT -> {
                inCar = false
                handler.removeCallbacks(finish)
                handler.postDelayed(finish, GRACE_MS)
            }
            else -> {
                inCar = true
                handler.removeCallbacks(finish)
                if (meter != null) return START_NOT_STICKY
                try {
                    ServiceCompat.startForeground(
                        this, Notifications.TRIP_ID, notification(tr("Czekam na GPS", "Waiting for GPS")),
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
                    )
                    val now = System.currentTimeMillis()
                    meter = TripMeter(now)
                    savedAtMs = now
                    running = true
                    holdUpdates(true)
                    locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000, 0f, this, Looper.getMainLooper())
                } catch (e: RuntimeException) {
                    // Cofnięta zgoda, odmowa startu w tle albo brak GPS. Podróż można wpisać ręcznie.
                    Log.w("Tankowanie", "Nie mogę zapisać trasy", e)
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onLocationChanged(location: Location) {
        val meter = meter ?: return
        if (!inCar) return
        meter.add(
            Fix(
                location.time, location.latitude, location.longitude,
                if (location.hasAccuracy()) location.accuracy else Float.MAX_VALUE,
                if (location.hasSpeed()) location.speed else null,
            ),
        )
        val now = System.currentTimeMillis()
        // Zapis co minutę: gdy system zabije proces, przepadnie najwyżej ostatni kawałek.
        if (now - savedAtMs >= SAVE_EVERY_MS) {
            savedAtMs = now
            save(last = false)
            getSystemService(android.app.NotificationManager::class.java)
                .notify(Notifications.TRIP_ID, notification(tr("Do tej pory ${formatKm((meter.metres / 100).toInt())}", "So far ${formatKm((meter.metres / 100).toInt())}")))
        }
        if (now - meter.lastMovementMs > IDLE_MS) stopSelf()
    }

    // Domyślne implementacje pojawiły się dopiero w API 30.
    override fun onProviderEnabled(provider: String) = Unit
    override fun onProviderDisabled(provider: String) = Unit

    @Deprecated("Wymagane przez API 29")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

    override fun onDestroy() {
        handler.removeCallbacks(finish)
        locations.removeUpdates(this)
        running = false
        holdUpdates(false)
        save(last = true)
        meter = null
        super.onDestroy()
    }

    private fun save(last: Boolean) {
        val meter = meter ?: return
        if (meter.metres < MIN_METRES) return
        val context = applicationContext
        // Zakres procesu, nie usługi: ostatni zapis musi się dokończyć po onDestroy.
        scope.launch {
            order.withLock {
                val entry = meter.entry(entryId)
                val id = dao.save(entry)
                if (entryId == 0L) entryId = id
                if (last) Notifications.tripSaved(context, entry)
            }
        }
    }

    private fun notification(text: String): Notification {
        val stop = PendingIntent.getService(
            this, 0, Intent(this, TripService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, Notifications.TRIP_CHANNEL)
            .setSmallIcon(R.drawable.ic_gauge_small)
            .setContentTitle(tr("Zapisuję trasę", "Recording a trip"))
            .setContentText(text)
            .setContentIntent(Notifications.openApp(this))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, tr("Zakończ", "Finish"), stop)
            .build()
    }

    private val order = Mutex()

    companion object {
        private const val ACTION_STOP = "stop"
        private const val ACTION_CAR_LEFT = "car_left"
        private const val GRACE_MS = 3 * 60_000L
        private const val IDLE_MS = 60 * 60_000L
        private const val SAVE_EVERY_MS = 60_000L
        private const val MIN_METRES = 500

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        @Volatile var running = false
            private set

        fun start(context: Context) {
            Notifications.createChannels(context)
            context.startForegroundService(Intent(context, TripService::class.java))
        }

        fun carLeft(context: Context) {
            if (running) context.startService(Intent(context, TripService::class.java).setAction(ACTION_CAR_LEFT))
        }
    }
}
