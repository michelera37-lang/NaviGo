package it.example.navigator.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.example.navigator.AppConfig
import it.example.navigator.data.geocoding.GeocodingProvider
import it.example.navigator.data.geocoding.NominatimGeocoder
import it.example.navigator.data.geocoding.PlaceResult
import it.example.navigator.data.geocoding.RateLimitedException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SearchError { QUERY_TOO_SHORT, NO_RESULTS, NETWORK, RATE_LIMITED }

data class SearchUiState(
    val query: String = "",
    val loading: Boolean = false,
    val results: List<PlaceResult> = emptyList(),
    val selected: PlaceResult? = null,
    val error: SearchError? = null,
)

class SearchViewModel(
    private val geocoder: GeocodingProvider = NominatimGeocoder(AppConfig.USER_AGENT),
) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var searchJob: Job? = null

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query, error = null) }
    }

    /** Ricerca solo su richiesta esplicita (tasto Cerca), mai a ogni carattere digitato. */
    fun search() {
        val query = _state.value.query.trim()
        if (query.length < MIN_QUERY_LENGTH) {
            _state.update { it.copy(error = SearchError.QUERY_TOO_SHORT, results = emptyList()) }
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val results = geocoder.search(query)
                _state.update {
                    it.copy(
                        loading = false,
                        results = results,
                        error = if (results.isEmpty()) SearchError.NO_RESULTS else null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: RateLimitedException) {
                fail(SearchError.RATE_LIMITED)
            } catch (e: IOException) {
                fail(SearchError.NETWORK)
            } catch (e: Exception) {
                fail(SearchError.NETWORK)
            }
        }
    }

    fun onSelect(place: PlaceResult) {
        _state.update {
            it.copy(query = place.name, results = emptyList(), selected = place, error = null)
        }
    }

    fun onClearSelection() {
        _state.update { it.copy(selected = null) }
    }

    private fun fail(error: SearchError) {
        _state.update { it.copy(loading = false, results = emptyList(), error = error) }
    }

    companion object {
        const val MIN_QUERY_LENGTH = 3
    }
}
