package it.example.navigator.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import it.example.navigator.AppConfig
import it.example.navigator.R
import it.example.navigator.data.geocoding.PlaceResult
import it.example.navigator.data.routing.Route
import it.example.navigator.data.routing.RoutePoint
import it.example.navigator.data.routing.TravelMode
import it.example.navigator.data.transit.TransitStop
import it.example.navigator.ui.transit.TransitPanel
import it.example.navigator.navigation.NavPhase
import it.example.navigator.navigation.NavigationController
import it.example.navigator.navigation.NavigationRepository
import it.example.navigator.navigation.NavigationUiState
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

@Composable
fun MapScreen(
    viewModel: SearchViewModel = viewModel(),
    routeViewModel: RouteViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val routeState by routeViewModel.state.collectAsStateWithLifecycle()
    val navState by NavigationRepository.state.collectAsStateWithLifecycle()
    val navActive = navState.phase != NavPhase.IDLE

    var hasLocationPermission by remember { mutableStateOf(context.hasAnyLocationPermission()) }
    var hasFineLocation by remember { mutableStateOf(context.hasFineLocationPermission()) }
    var askedNotifications by remember { mutableStateOf(false) }
    var showDirections by remember { mutableStateOf(false) }
    var showTransitPanel by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasLocationPermission = grants.values.any { it }
        hasFineLocation = context.hasFineLocationPermission()
    }

    val startNavigation: () -> Unit = {
        val route = routeState.routes.getOrNull(routeState.selectedIndex)
        val place = state.selected
        if (route != null && place != null) {
            NavigationController.start(context, route, place, routeState.mode)
        }
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { startNavigation() } // si parte comunque: senza notifica il servizio funziona lo stesso

    val requestLocation: () -> Unit = {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            )
        )
    }

    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context)
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }

    // MapView non è un componente Compose: ne inoltro il ciclo di vita a mano.
    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> mapView.onCreate(null)
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { m ->
            map = m
            m.cameraPosition = CameraPosition.Builder()
                .target(LatLng(AppConfig.START_LAT, AppConfig.START_LON))
                .zoom(AppConfig.START_ZOOM)
                .build()
            m.setStyle(AppConfig.MAP_STYLE_URL) { loaded ->
                addResultLayer(loaded)
                addRouteLayers(loaded)
                style = loaded
            }
        }
    }

    // Il pallino della posizione si attiva solo dopo il consenso dell'utente.
    LaunchedEffect(hasLocationPermission, map, style) {
        val m = map
        val s = style
        if (hasLocationPermission && m != null && s != null) enableLocation(context, m, s)
    }

    // Durante la navigazione lo schermo resta acceso e la mappa segue la direzione di marcia.
    LaunchedEffect(navState.phase) { mapView.keepScreenOn = navState.phase == NavPhase.ACTIVE }
    LaunchedEffect(navState.phase, map, style, hasLocationPermission) {
        val m = map ?: return@LaunchedEffect
        val s = style ?: return@LaunchedEffect
        if (navState.phase == NavPhase.ACTIVE && hasLocationPermission) {
            enableLocation(context, m, s)
            val component = m.locationComponent
            component.renderMode = RenderMode.GPS
            component.zoomWhileTracking(17.0)
            component.tiltWhileTracking(45.0)
            component.cameraMode = CameraMode.TRACKING_GPS
        } else if (m.locationComponent.isLocationComponentActivated && m.cameraPosition.tilt > 1.0) {
            m.locationComponent.tiltWhileTracking(0.0)
            m.locationComponent.renderMode = RenderMode.COMPASS
            m.animateCamera(CameraUpdateFactory.tiltTo(0.0))
        }
    }

    LaunchedEffect(state.selected, map, style) {
        val m = map ?: return@LaunchedEffect
        val s = style ?: return@LaunchedEffect
        showSelected(s, state.selected)
        state.selected?.let { place ->
            if (m.locationComponent.isLocationComponentActivated) {
                m.locationComponent.cameraMode = CameraMode.NONE
            }
            m.animateCamera(
                CameraUpdateFactory.newLatLngZoom(LatLng(place.latitude, place.longitude), 15.0)
            )
        }
    }

    // Un nuovo luogo selezionato (o la chiusura) azzera il percorso precedente.
    LaunchedEffect(state.selected) { routeViewModel.clear() }
    LaunchedEffect(routeState.routes) { showDirections = false }

    // In navigazione si mostra solo il percorso seguito (che cambia se viene ricalcolato).
    val navRoute = navState.route
    val shownRoutes = remember(navActive, navRoute, routeState.routes) {
        if (navActive && navRoute != null) listOf(navRoute) else routeState.routes
    }
    val shownIndex = if (navActive) 0 else routeState.selectedIndex
    LaunchedEffect(shownRoutes, shownIndex, style) {
        val s = style ?: return@LaunchedEffect
        showRoutes(s, shownRoutes, shownIndex)
    }

    // Inquadra il percorso lasciando libera la mappa sopra la scheda in basso.
    LaunchedEffect(routeState.routes, showDirections, map) {
        val m = map ?: return@LaunchedEffect
        if (navActive) return@LaunchedEffect
        val route = routeState.routes.firstOrNull() ?: return@LaunchedEffect
        if (route.shape.size < 2) return@LaunchedEffect
        val bounds = LatLngBounds.Builder()
            .includes(route.shape.map { LatLng(it.lat, it.lon) })
            .build()
        if (m.locationComponent.isLocationComponentActivated) {
            m.locationComponent.cameraMode = CameraMode.NONE
        }
        val d = context.resources.displayMetrics.density
        val bottomDp = if (showDirections) 460 else 270
        m.animateCamera(
            CameraUpdateFactory.newLatLngBounds(
                bounds, (40 * d).toInt(), (130 * d).toInt(), (40 * d).toInt(), (bottomDp * d).toInt()
            )
        )
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

        Column(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(12.dp)
        ) {
            if (navActive) {
                NavigationBanner(navState)
            } else {
                SearchPanel(
                    state = state,
                    focusManager = focusManager,
                    onQueryChange = viewModel::onQueryChange,
                    onSearch = viewModel::search,
                    onSelect = viewModel::onSelect,
                    onOpenTransit = { showTransitPanel = true },
                )
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(12.dp),
            horizontalAlignment = Alignment.End,
        ) {
            FilledTonalButton(
                onClick = {
                    val m = map
                    if (!hasLocationPermission) {
                        requestLocation()
                    } else if (m != null && m.locationComponent.isLocationComponentActivated) {
                        m.locationComponent.cameraMode =
                            if (navActive) CameraMode.TRACKING_GPS else CameraMode.TRACKING
                    }
                }
            ) {
                Text(stringResource(if (navActive) R.string.nav_recenter else R.string.my_location))
            }
            Spacer(Modifier.height(8.dp))

            val place = state.selected
            if (navActive) {
                NavigationBottomBar(
                    nav = navState,
                    onEnd = { NavigationController.stop(context) },
                )
            } else if (place != null) {
                RoutePanel(
                    place = place,
                    state = routeState,
                    showDirections = showDirections,
                    onToggleDirections = { showDirections = !showDirections },
                    onModeChange = routeViewModel::setMode,
                    onCalculate = {
                        val m = map
                        val origin = if (
                            m != null && hasLocationPermission &&
                            m.locationComponent.isLocationComponentActivated
                        ) {
                            m.locationComponent.lastKnownLocation?.let {
                                RoutePoint(it.latitude, it.longitude)
                            }
                        } else null
                        routeViewModel.calculate(origin, place)
                    },
                    onSelectRoute = routeViewModel::selectRoute,
                    onStart = {
                        when {
                            !hasFineLocation -> requestLocation()
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !askedNotifications && !context.hasNotificationPermission() -> {
                                askedNotifications = true
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            else -> startNavigation()
                        }
                    },
                    onClose = viewModel::onClearSelection,
                )
            }
        }

        if (showTransitPanel) {
            TransitPanel(
                onClose = { showTransitPanel = false },
                onStopSelected = { stop ->
                    showTransitPanel = false
                    map?.let { currentMap ->
                        if (currentMap.locationComponent.isLocationComponentActivated) {
                            currentMap.locationComponent.cameraMode = CameraMode.NONE
                        }
                        currentMap.animateCamera(
                            CameraUpdateFactory.newLatLngZoom(
                                LatLng(stop.latitude, stop.longitude),
                                16.0,
                            )
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun SearchPanel(
    state: SearchUiState,
    focusManager: FocusManager,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSelect: (PlaceResult) -> Unit,
    onOpenTransit: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
    ) {
        Column {
            TextField(
                value = state.query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    focusManager.clearFocus()
                    onSearch()
                }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            TextButton(
                onClick = onOpenTransit,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Trasporto pubblico · ATB e TEB")
            }
            if (state.loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            state.error?.let { error ->
                Text(
                    text = stringResource(error.messageRes()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            if (state.results.isNotEmpty()) {
                LazyColumn(Modifier.heightIn(max = 260.dp)) {
                    items(state.results) { place ->
                        ResultRow(place = place, onClick = { onSelect(place) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultRow(place: PlaceResult, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            text = place.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = place.displayName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Scheda in basso, compatta di default: nome, mezzo, riepilogo e pulsante Avvia.
 * Le indicazioni passo passo si aprono solo a richiesta, così la mappa resta visibile.
 */
@Composable
private fun RoutePanel(
    place: PlaceResult,
    state: RouteUiState,
    showDirections: Boolean,
    onToggleDirections: () -> Unit,
    onModeChange: (TravelMode) -> Unit,
    onCalculate: () -> Unit,
    onSelectRoute: (Int) -> Unit,
    onStart: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClose) { Text(stringResource(R.string.route_close)) }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModeButton(R.string.mode_car, state.mode == TravelMode.CAR) { onModeChange(TravelMode.CAR) }
                ModeButton(R.string.mode_walk, state.mode == TravelMode.WALK) { onModeChange(TravelMode.WALK) }
                ModeButton(R.string.mode_bike, state.mode == TravelMode.BIKE) { onModeChange(TravelMode.BIKE) }
            }
            Spacer(Modifier.height(10.dp))

            val route = state.routes.getOrNull(state.selectedIndex)
            if (route == null) {
                Button(
                    onClick = onCalculate,
                    enabled = !state.loading,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.route_calculate)) }
                if (state.loading) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                state.error?.let { error ->
                    Text(
                        text = stringResource(error.messageRes()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "${formatDuration(route.durationSeconds)} · ${formatDistance(route.distanceMeters)}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                        Text(
                            text = stringResource(R.string.route_arrival, arrivalTime(route.durationSeconds)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(onClick = onStart) { Text(stringResource(R.string.route_start)) }
                }
                if (state.routes.size > 1) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.routes.forEachIndexed { index, alt ->
                            val label = stringResource(
                                R.string.route_alternative, index + 1, formatDuration(alt.durationSeconds)
                            )
                            if (index == state.selectedIndex) {
                                FilledTonalButton(onClick = { onSelectRoute(index) }) { Text(label, maxLines = 1) }
                            } else {
                                OutlinedButton(onClick = { onSelectRoute(index) }) { Text(label, maxLines = 1) }
                            }
                        }
                    }
                }
                TextButton(onClick = onToggleDirections) {
                    Text(stringResource(if (showDirections) R.string.directions_hide else R.string.directions_show))
                }
                if (showDirections) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        route.maneuvers.forEach { m ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = m.instruction,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = formatDistance(m.distanceMeters),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 12.dp),
                                )
                            }
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.route_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ModeButton(@StringRes label: Int, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        FilledTonalButton(onClick = onClick) { Text(stringResource(label), maxLines = 1) }
    } else {
        OutlinedButton(onClick = onClick) { Text(stringResource(label), maxLines = 1) }
    }
}

/** Banner di guida in alto: distanza e istruzione in grande, leggibili a colpo d'occhio. */
@Composable
private fun NavigationBanner(nav: NavigationUiState) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            when {
                nav.phase == NavPhase.ARRIVED -> Text(
                    text = stringResource(R.string.nav_arrived),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                !nav.hasFix -> Text(
                    text = stringResource(R.string.nav_waiting_gps),
                    style = MaterialTheme.typography.headlineSmall,
                )
                nav.recalculating -> Text(
                    text = stringResource(R.string.nav_recalculating),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
                else -> {
                    nav.distanceToUpcomingMeters?.let {
                        Text(
                            text = formatDistance(it),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = nav.upcomingInstruction ?: stringResource(R.string.nav_follow_route),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
            }
            if (nav.voiceAvailable == false) {
                Text(
                    text = stringResource(R.string.nav_voice_unavailable),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun NavigationBottomBar(nav: NavigationUiState, onEnd: () -> Unit) {
    val arrived = nav.phase == NavPhase.ARRIVED
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                val seconds = nav.remainingSeconds
                val meters = nav.remainingMeters
                if (!arrived && seconds != null && meters != null) {
                    Text(
                        text = formatDuration(seconds),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "${formatDistance(meters)} · " +
                            stringResource(R.string.route_arrival, arrivalTime(seconds)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = nav.destinationName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            nav.speedKmh?.let {
                if (nav.mode == TravelMode.CAR && !arrived) {
                    Text(
                        text = "${it.toInt()} km/h",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(end = 16.dp),
                    )
                }
            }
            Button(
                onClick = onEnd,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary,
                ),
            ) {
                Text(stringResource(if (arrived) R.string.nav_done else R.string.nav_end))
            }
        }
    }
}

@StringRes
private fun RouteError.messageRes(): Int = when (this) {
    RouteError.NO_LOCATION -> R.string.error_no_location
    RouteError.NO_ROUTE -> R.string.error_no_route
    RouteError.NETWORK -> R.string.error_route_network
    RouteError.RATE_LIMITED -> R.string.error_route_rate_limited
}

@StringRes
private fun SearchError.messageRes(): Int = when (this) {
    SearchError.QUERY_TOO_SHORT -> R.string.error_query_short
    SearchError.NO_RESULTS -> R.string.error_no_results
    SearchError.NETWORK -> R.string.error_network
    SearchError.RATE_LIMITED -> R.string.error_rate_limited
}

private fun Context.hasFineLocationPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

private fun Context.hasAnyLocationPermission(): Boolean =
    hasFineLocationPermission() ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

private fun Context.hasNotificationPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission")
private fun enableLocation(context: Context, map: MapLibreMap, style: Style) {
    val component = map.locationComponent
    if (!component.isLocationComponentActivated) {
        component.activateLocationComponent(
            LocationComponentActivationOptions.builder(context, style)
                .useDefaultLocationEngine(true)
                .build()
        )
        component.isLocationComponentEnabled = true
        component.cameraMode = CameraMode.TRACKING
        component.renderMode = RenderMode.COMPASS
    }
}

private const val RESULT_SOURCE_ID = "search-result-source"
private const val RESULT_LAYER_ID = "search-result-layer"

private fun addResultLayer(style: Style) {
    style.addSource(GeoJsonSource(RESULT_SOURCE_ID))
    style.addLayer(
        CircleLayer(RESULT_LAYER_ID, RESULT_SOURCE_ID).withProperties(
            PropertyFactory.circleRadius(9f),
            PropertyFactory.circleColor(AndroidColor.parseColor("#FF2A85")),
            PropertyFactory.circleStrokeColor(AndroidColor.parseColor("#0B0F19")),
            PropertyFactory.circleStrokeWidth(3f),
        )
    )
}

private fun showSelected(style: Style, place: PlaceResult?) {
    val source = style.getSourceAs<GeoJsonSource>(RESULT_SOURCE_ID) ?: return
    if (place == null) {
        source.setGeoJson(FeatureCollection.fromFeatures(emptyList<Feature>()))
    } else {
        source.setGeoJson(Feature.fromGeometry(Point.fromLngLat(place.longitude, place.latitude)))
    }
}

private const val ROUTE_ALT_SOURCE_ID = "route-alt-source"
private const val ROUTE_ALT_LAYER_ID = "route-alt-layer"
private const val ROUTE_MAIN_SOURCE_ID = "route-main-source"
private const val ROUTE_MAIN_LAYER_ID = "route-main-layer"

private fun addRouteLayers(style: Style) {
    style.addSource(GeoJsonSource(ROUTE_ALT_SOURCE_ID))
    style.addSource(GeoJsonSource(ROUTE_MAIN_SOURCE_ID))
    // Sotto il pallino della destinazione: prima le alternative (spente), poi il percorso scelto.
    style.addLayerBelow(
        LineLayer(ROUTE_ALT_LAYER_ID, ROUTE_ALT_SOURCE_ID).withProperties(
            PropertyFactory.lineColor(AndroidColor.parseColor("#3A4766")),
            PropertyFactory.lineWidth(5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
        RESULT_LAYER_ID,
    )
    style.addLayerBelow(
        LineLayer(ROUTE_MAIN_LAYER_ID, ROUTE_MAIN_SOURCE_ID).withProperties(
            PropertyFactory.lineColor(AndroidColor.parseColor("#00F0FF")),
            PropertyFactory.lineWidth(7f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
        RESULT_LAYER_ID,
    )
}

private fun showRoutes(style: Style, routes: List<Route>, selectedIndex: Int) {
    val main = style.getSourceAs<GeoJsonSource>(ROUTE_MAIN_SOURCE_ID) ?: return
    val alt = style.getSourceAs<GeoJsonSource>(ROUTE_ALT_SOURCE_ID) ?: return
    fun feature(route: Route): Feature =
        Feature.fromGeometry(
            LineString.fromLngLats(route.shape.map { Point.fromLngLat(it.lon, it.lat) })
        )
    val selected = routes.getOrNull(selectedIndex)
    main.setGeoJson(
        FeatureCollection.fromFeatures(
            if (selected != null && selected.shape.size >= 2) listOf(feature(selected)) else emptyList<Feature>()
        )
    )
    alt.setGeoJson(
        FeatureCollection.fromFeatures(
            routes.filterIndexed { i, r -> i != selectedIndex && r.shape.size >= 2 }.map(::feature)
        )
    )
}
