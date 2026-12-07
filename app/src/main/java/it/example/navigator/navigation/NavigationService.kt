package it.example.navigator.navigation

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import it.example.navigator.AppConfig
import it.example.navigator.MainActivity
import it.example.navigator.R
import it.example.navigator.data.routing.RoutePoint
import it.example.navigator.data.routing.RoutingProvider
import it.example.navigator.data.routing.ValhallaRouter
import it.example.navigator.ui.map.arrivalTime
import it.example.navigator.ui.map.formatDistance
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Servizio in primo piano che segue il GPS durante la navigazione, anche a schermo bloccato.
 * Usa solo il GPS di sistema (nessun servizio Google) e si avvia mentre l'app è visibile:
 * per questo basta il permesso di posizione "mentre l'app è in uso".
 */
class NavigationService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val router: RoutingProvider = ValhallaRouter(AppConfig.USER_AGENT)

    private var locationManager: LocationManager? = null
    private var listener: LocationListener? = null
    private var voice: VoiceAnnouncer? = null
    private var engine: NavigationEngine? = null
    private var request: NavigationRequest? = null
    private var recalcJob: Job? = null
    private var lastRecalcAtMs = -RECALC_COOLDOWN_MS
    private var lastNotificationKey = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            CHANNEL_ID, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        // Chi ci avvia con startForegroundService() ci chiede di mostrare subito la notifica.
        try {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID,
                buildNotification(getString(R.string.nav_waiting_gps), ""),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            )
        } catch (e: SecurityException) {
            stopSelf() // permesso di posizione mancante
            return START_NOT_STICKY
        }
        if (listener != null) return START_NOT_STICKY // già in corso

        val req = NavigationRepository.pendingRequest
        if (req == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            engine = NavigationEngine(req.route, req.mode)
        } catch (e: IllegalArgumentException) {
            stopSelf()
            return START_NOT_STICKY
        }
        request = req
        voice = VoiceAnnouncer(this) { available ->
            NavigationRepository.update { it.copy(voiceAvailable = available) }
        }
        startLocationUpdates()
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        val manager = getSystemService(LocationManager::class.java)
        locationManager = manager
        val newListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                handleLocation(location)
            }
        }
        listener = newListener
        try {
            manager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER, 1000L, 0f, newListener, Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            stopSelf()
        } catch (e: IllegalArgumentException) {
            stopSelf()
        }
    }

    private fun handleLocation(location: Location) {
        val current = engine ?: return
        val update = current.onLocation(
            location.latitude, location.longitude,
            if (location.hasAccuracy()) location.accuracy else null,
        )
        if (update.announcements.isNotEmpty()) {
            voice?.speak(update.announcements.joinToString(" "))
        }
        NavigationRepository.update {
            it.copy(
                phase = if (update.arrived) NavPhase.ARRIVED else it.phase,
                hasFix = true,
                upcomingInstruction = update.upcomingInstruction,
                distanceToUpcomingMeters = update.distanceToUpcomingMeters,
                remainingMeters = update.remainingMeters,
                remainingSeconds = update.remainingSeconds,
                speedKmh = if (location.hasSpeed()) location.speed * 3.6 else null,
            )
        }
        updateNotification(update)
        if (update.arrived) {
            stopLocationUpdates()
            scope.launch {
                delay(ARRIVAL_LINGER_MS) // il tempo di finire la frase vocale
                stopSelf()
            }
        } else if (update.offRoute) {
            maybeRecalculate(location)
        }
    }

    private fun maybeRecalculate(location: Location) {
        val req = request ?: return
        val now = SystemClock.elapsedRealtime()
        if (recalcJob?.isActive == true || now - lastRecalcAtMs < RECALC_COOLDOWN_MS) return
        lastRecalcAtMs = now
        NavigationRepository.update { it.copy(recalculating = true) }
        recalcJob = scope.launch {
            try {
                val routes = router.route(
                    RoutePoint(location.latitude, location.longitude),
                    RoutePoint(req.destination.latitude, req.destination.longitude),
                    req.mode,
                )
                val route = routes.first()
                engine = NavigationEngine(route, req.mode, announceStart = false)
                request = req.copy(route = route)
                NavigationRepository.update { it.copy(route = route, recalculating = false) }
                voice?.speak(RECALCULATED_PHRASE)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Nessun percorso o rete assente: si riprova dopo la pausa.
                NavigationRepository.update { it.copy(recalculating = false) }
            }
        }
    }

    private fun updateNotification(update: NavUpdate) {
        val title = update.upcomingInstruction ?: getString(R.string.nav_follow_route)
        val text = getString(
            R.string.notif_text,
            formatDistance(update.distanceToUpcomingMeters ?: update.remainingMeters),
            arrivalTime(update.remainingSeconds),
        )
        val key = "$title|$text"
        if (key == lastNotificationKey) return
        lastNotificationKey = key
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(title, text))
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, NavigationService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setContentIntent(openApp)
            .addAction(0, getString(R.string.notif_end), stop)
            .build()
    }

    private fun stopLocationUpdates() {
        listener?.let { locationManager?.removeUpdates(it) }
    }

    override fun onDestroy() {
        stopLocationUpdates()
        listener = null
        voice?.shutdown()
        scope.cancel()
        // Se si è arrivati, l'interfaccia deve ancora mostrare "Sei arrivato" finché l'utente chiude.
        NavigationRepository.update {
            if (it.phase == NavPhase.ARRIVED) it else NavigationUiState()
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "it.example.navigator.action.START_NAVIGATION"
        const val ACTION_STOP = "it.example.navigator.action.STOP_NAVIGATION"
        private const val CHANNEL_ID = "navigation"
        private const val NOTIFICATION_ID = 42
        private const val RECALC_COOLDOWN_MS = 15_000L
        private const val ARRIVAL_LINGER_MS = 6_000L
        private const val RECALCULATED_PHRASE = "Percorso ricalcolato."
    }
}
