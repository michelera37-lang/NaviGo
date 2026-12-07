package it.example.navigator.ui.transit

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import it.example.navigator.data.transit.TransitOperator
import it.example.navigator.data.transit.TransitRepository
import it.example.navigator.data.transit.TransitStop
import it.example.navigator.data.transit.TransitStopDetails
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TransitUiState(
    val operator: TransitOperator = TransitOperator.ATB,
    val query: String = "",
    val stops: List<TransitStop> = emptyList(),
    val selectedStop: TransitStop? = null,
    val details: TransitStopDetails? = null,
    val serviceDate: LocalDate = LocalDate.now(),
    val loading: Boolean = false,
    val detailsLoading: Boolean = false,
    val error: String? = null,
    val detailsError: String? = null,
    val loadedAt: Long? = null,
)

class TransitViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TransitRepository(application)
    private val _state = MutableStateFlow(TransitUiState())
    val state: StateFlow<TransitUiState> = _state.asStateFlow()
    private var loadJob: Job? = null
    private var detailsJob: Job? = null

    init { load() }

    fun setOperator(operator: TransitOperator) {
        if (_state.value.operator == operator) return
        detailsJob?.cancel()
        _state.update {
            it.copy(
                operator = operator, query = "", stops = emptyList(),
                selectedStop = null, details = null, detailsError = null, error = null,
            )
        }
        load()
    }

    fun setQuery(query: String) { _state.update { it.copy(query = query) } }

    fun selectStop(stop: TransitStop) {
        _state.update { it.copy(selectedStop = stop, details = null, detailsError = null) }
        loadDetails()
    }

    fun setServiceDate(date: LocalDate) {
        _state.update { it.copy(serviceDate = date, details = null, detailsError = null) }
        if (_state.value.selectedStop != null) loadDetails()
    }

    fun refresh() = load(forceRefresh = true)

    private fun load(forceRefresh: Boolean = false) {
        loadJob?.cancel()
        val operator = _state.value.operator
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val stops = repository.getStops(operator, forceRefresh)
                _state.update { it.copy(loading = false, stops = stops, loadedAt = System.currentTimeMillis(), error = null) }
                _state.value.selectedStop?.let { loadDetails() }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update { it.copy(loading = false, error = error.message ?: "Dati trasporto non disponibili. Riprova.") }
            }
        }
    }

    private fun loadDetails() {
        detailsJob?.cancel()
        val snapshot = _state.value
        val stop = snapshot.selectedStop ?: return
        detailsJob = viewModelScope.launch {
            _state.update { it.copy(detailsLoading = true, detailsError = null) }
            try {
                val details = repository.getStopDetails(snapshot.operator, stop, snapshot.serviceDate)
                _state.update {
                    if (it.selectedStop?.id == stop.id && it.serviceDate == snapshot.serviceDate) {
                        it.copy(details = details, detailsLoading = false, detailsError = null)
                    } else it
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update {
                    it.copy(detailsLoading = false, detailsError = error.message ?: "Orari non disponibili per questa data.")
                }
            }
        }
    }
}
