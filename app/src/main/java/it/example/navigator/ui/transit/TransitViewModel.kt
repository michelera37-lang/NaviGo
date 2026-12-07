package it.example.navigator.ui.transit

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import it.example.navigator.data.transit.TransitOperator
import it.example.navigator.data.transit.TransitRepository
import it.example.navigator.data.transit.TransitStop
import java.io.IOException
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
    val loading: Boolean = false,
    val error: String? = null,
    val loadedAt: Long? = null,
)

class TransitViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TransitRepository(application)
    private val _state = MutableStateFlow(TransitUiState())
    val state: StateFlow<TransitUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    init { load() }

    fun setOperator(operator: TransitOperator) {
        if (_state.value.operator == operator) return
        _state.update { it.copy(operator = operator, query = "", stops = emptyList(), error = null) }
        load()
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query) }
    }

    fun refresh() = load(forceRefresh = true)

    private fun load(forceRefresh: Boolean = false) {
        loadJob?.cancel()
        val operator = _state.value.operator
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val stops = repository.getStops(operator, forceRefresh)
                _state.update {
                    it.copy(
                        loading = false,
                        stops = stops,
                        loadedAt = System.currentTimeMillis(),
                        error = null,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        loading = false,
                        error = error.message ?: "Dati trasporto non disponibili. Riprova.",
                    )
                }
            }
        }
    }
}
