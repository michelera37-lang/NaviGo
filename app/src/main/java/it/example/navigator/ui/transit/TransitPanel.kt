package it.example.navigator.ui.transit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import it.example.navigator.data.transit.TransitOperator
import it.example.navigator.data.transit.TransitStop

@Composable
fun TransitPanel(
    onClose: () -> Unit,
    onStopSelected: (TransitStop) -> Unit,
    viewModel: TransitViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val visibleStops = state.stops.filter {
        state.query.isBlank() || it.name.contains(state.query.trim(), ignoreCase = true)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Trasporto pubblico", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Fermate ufficiali · orari programmati",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onClose) { Text("Chiudi") }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.operator == TransitOperator.ATB) {
                    FilledTonalButton(onClick = { viewModel.setOperator(TransitOperator.ATB) }) { Text("ATB") }
                } else {
                    OutlinedButton(onClick = { viewModel.setOperator(TransitOperator.ATB) }) { Text("ATB") }
                }
                if (state.operator == TransitOperator.TEB) {
                    FilledTonalButton(onClick = { viewModel.setOperator(TransitOperator.TEB) }) { Text("TEB · Tram") }
                } else {
                    OutlinedButton(onClick = { viewModel.setOperator(TransitOperator.TEB) }) { Text("TEB · Tram") }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = viewModel::refresh, enabled = !state.loading) { Text("Aggiorna") }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Cerca una fermata") },
                placeholder = { Text("Es. Stazione, Città Alta…") },
            )
            Spacer(Modifier.height(8.dp))
            when {
                state.loading && state.stops.isEmpty() -> {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(8.dp))
                        Text("Scaricamento e lettura dati ufficiali…")
                    }
                }
                state.error != null && state.stops.isEmpty() -> {
                    Text(state.error ?: "", color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = viewModel::refresh) { Text("Riprova") }
                }
                else -> {
                    Text(
                        "${visibleStops.size} fermate · ${state.operator.displayName}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyColumn(Modifier.weight(1f)) {
                        items(visibleStops, key = { it.id }) { stop ->
                            Column(
                                Modifier.fillMaxWidth()
                                    .clickable { onStopSelected(stop) }
                                    .padding(vertical = 12.dp, horizontal = 4.dp),
                            ) {
                                Text(stop.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Apri sulla mappa · ${"%.5f".format(stop.latitude)}, ${"%.5f".format(stop.longitude)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Fonte: National Access Point italiano (NeTEx). Gli orari in questa fase sono programmati, non in tempo reale.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
