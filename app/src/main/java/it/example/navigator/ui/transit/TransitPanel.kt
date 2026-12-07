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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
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
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    val dateLabel = state.serviceDate.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ITALIAN))

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Trasporto pubblico", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "ATB · autobus e funicolari   |   TEB · tram T1",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onClose) { Text("Chiudi") }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (state.operator == TransitOperator.ATB) {
                    FilledTonalButton(onClick = { viewModel.setOperator(TransitOperator.ATB) }) { Text("ATB") }
                } else {
                    OutlinedButton(onClick = { viewModel.setOperator(TransitOperator.ATB) }) { Text("ATB") }
                }
                if (state.operator == TransitOperator.TEB) {
                    FilledTonalButton(onClick = { viewModel.setOperator(TransitOperator.TEB) }) { Text("TEB · T1") }
                } else {
                    OutlinedButton(onClick = { viewModel.setOperator(TransitOperator.TEB) }) { Text("TEB · T1") }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = viewModel::refresh, enabled = !state.loading) { Text("Aggiorna dati") }
            }
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Cerca una fermata") },
                placeholder = { Text("Es. Bergamo FS, Porta Nuova…") },
            )
            Spacer(Modifier.height(6.dp))
            if (state.loading && state.stops.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(8.dp))
                    Text("Scaricamento e lettura dati ufficiali…")
                }
            } else if (state.error != null && state.stops.isEmpty()) {
                Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                Button(onClick = viewModel::refresh) { Text("Riprova") }
            } else {
                Text(
                    "${visibleStops.size} fermate · ${state.operator.displayName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyColumn(Modifier.weight(1f)) {
                    if (state.selectedStop != null) {
                        item(key = "selected-stop-details") {
                            val stop = state.selectedStop!!
                            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(stop.name, style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            "Fermata selezionata · dati programmati",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    TextButton(onClick = { viewModel.selectStop(stop) }) { Text("Ricarica") }
                                }
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(onClick = { viewModel.setServiceDate(state.serviceDate.minusDays(1)) }) {
                                        Text("‹ Giorno prima")
                                    }
                                    Text(dateLabel, style = MaterialTheme.typography.titleSmall)
                                    TextButton(onClick = { viewModel.setServiceDate(state.serviceDate.plusDays(1)) }) {
                                        Text("Giorno dopo ›")
                                    }
                                }
                                when {
                                    state.detailsLoading -> CircularProgressIndicator()
                                    state.detailsError != null -> Text(
                                        state.detailsError.orEmpty(),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                    state.details != null -> {
                                        val details = state.details!!
                                        Text(
                                            if (details.lines.isEmpty()) "Nessuna linea associata alla fermata"
                                            else "Linee: " + details.lines.joinToString(" · ") { it.publicCode },
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        if (details.departures.isEmpty()) {
                                            Text(
                                                "Nessuna partenza programmata trovata per questa data. Controlla il giorno di servizio o aggiorna i dati.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        } else {
                                            Text("Partenze programmate", style = MaterialTheme.typography.titleMedium)
                                            details.departures.forEach { departure ->
                                                Row(
                                                    Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        departure.departure?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "--:--",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                                        Text(
                                                            "${departure.line.publicCode} · ${departure.direction}",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                        )
                                                        Text(
                                                            "Corsa programmata",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                Divider(Modifier.padding(vertical = 8.dp))
                                TextButton(onClick = { viewModel.selectStop(stop) }) { Text("Aggiorna orari") }
                            }
                        }
                    }
                    items(visibleStops, key = { it.id }) { stop ->
                        Column(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    viewModel.selectStop(stop)
                                    onStopSelected(stop)
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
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
            Text(
                "Fonte: National Access Point italiano (NeTEx). Orari programmati, non in tempo reale. Ultimo aggiornamento: ogni 24 ore o su richiesta.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
