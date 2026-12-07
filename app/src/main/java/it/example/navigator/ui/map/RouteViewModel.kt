package it.example.navigator.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.example.navigator.AppConfig
import it.example.navigator.data.geocoding.PlaceResult
import it.example.navigator.data.geocoding.RateLimitedException
import it.example.navigator.data.routing.NoRouteException
import it.example.navigator.data.routing.Route
import it.example.navigator.data.routing.RoutePoint
import it.example.navigator.data.routing.RoutingProvider
import it.example.navigator.data.routing.TravelMode
import it.example.navigator.data.routing.ValhallaRouter
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RouteError { NO_LOCATION, NO_ROUTE, NETWORK, RATE_LIMITED }

data class RouteUiState(
    val mode: TravelMode = TravelMode.CAR,
    val loading: Boolean = false,
    val routes: List<Route> = emptyList(),
    val selectedIndex: Int = 0,
    val error: RouteError? = null,
)

class RouteViewModel(
    private val router: RoutingProvider = ValhallaRouter(AppConfig.USER_AGENT),
) : ViewModel() {

    private val _state = MutableStateFlow(RouteUiState())
    val state: StateFlow<RouteUiState> = _state.asStateFlow()

    private var job: Job? = null

    /** Cambiare mezzo invalida i percorsi già calcolati. */
    fun setMode(mode: TravelMode) {
        job?.cancel()
        _state.update { RouteUiState(mode = mode) }
    }

    /** [from] è null se la posizione dell'utente non è ancora nota. */
    fun calculate(from: RoutePoint?, to: PlaceResult) {
        if (from == null) {
            _state.update { it.copy(error = RouteError.NO_LOCATION) }
            return
        }
        job?.cancel()
        val mode = _state.value.mode
        job = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, routes = emptyList()) }
            try {
                val routes = router.route(from, RoutePoint(to.latitude, to.longitude), mode)
                _state.update { it.copy(loading = false, routes = routes, selectedIndex = 0) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: NoRouteException) {
                fail(RouteError.NO_ROUTE)
            } catch (e: RateLimitedException) {
                fail(RouteError.RATE_LIMITED)
            } catch (e: IOException) {
                fail(RouteError.NETWORK)
            } catch (e: Exception) {
                fail(RouteError.NETWORK)
            }
        }
    }

    fun selectRoute(index: Int) {
        _state.update { if (index in it.routes.indices) it.copy(selectedIndex = index) else it }
    }

    fun clear() {
        job?.cancel()
        _state.update { RouteUiState(mode = it.mode) }
    }

    private fun fail(error: RouteError) {
        _state.update { it.copy(loading = false, routes = emptyList(), error = error) }
    }
}
