package it.example.navigator.navigation

import it.example.navigator.data.geocoding.PlaceResult
import it.example.navigator.data.routing.Route
import it.example.navigator.data.routing.TravelMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class NavPhase { IDLE, ACTIVE, ARRIVED }

data class NavigationRequest(
    val route: Route,
    val destination: PlaceResult,
    val mode: TravelMode,
)

data class NavigationUiState(
    val phase: NavPhase = NavPhase.IDLE,
    val destinationName: String = "",
    val mode: TravelMode = TravelMode.CAR,
    val route: Route? = null,
    val upcomingInstruction: String? = null,
    val distanceToUpcomingMeters: Double? = null,
    val remainingMeters: Double? = null,
    val remainingSeconds: Double? = null,
    val speedKmh: Double? = null,
    val hasFix: Boolean = false,
    val recalculating: Boolean = false,
    /** null = non ancora noto; false = il telefono non ha la voce italiana. */
    val voiceAvailable: Boolean? = null,
)

/**
 * Ponte tra il servizio di navigazione e l'interfaccia.
 * Singleton in memoria: vive quanto il processo dell'app.
 */
object NavigationRepository {
    private val _state = MutableStateFlow(NavigationUiState())
    val state: StateFlow<NavigationUiState> = _state.asStateFlow()

    @Volatile
    var pendingRequest: NavigationRequest? = null

    fun begin(request: NavigationRequest) {
        pendingRequest = request
        _state.value = NavigationUiState(
            phase = NavPhase.ACTIVE,
            destinationName = request.destination.name,
            mode = request.mode,
            route = request.route,
        )
    }

    fun update(block: (NavigationUiState) -> NavigationUiState) {
        _state.update(block)
    }

    fun reset() {
        pendingRequest = null
        _state.value = NavigationUiState()
    }
}
