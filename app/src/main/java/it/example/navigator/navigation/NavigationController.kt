package it.example.navigator.navigation

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import it.example.navigator.data.geocoding.PlaceResult
import it.example.navigator.data.routing.Route
import it.example.navigator.data.routing.TravelMode

/** Avvia e ferma la navigazione dall'interfaccia. */
object NavigationController {

    fun start(context: Context, route: Route, destination: PlaceResult, mode: TravelMode) {
        NavigationRepository.begin(NavigationRequest(route, destination, mode))
        ContextCompat.startForegroundService(
            context,
            Intent(context, NavigationService::class.java).setAction(NavigationService.ACTION_START),
        )
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, NavigationService::class.java))
        NavigationRepository.reset()
    }
}
