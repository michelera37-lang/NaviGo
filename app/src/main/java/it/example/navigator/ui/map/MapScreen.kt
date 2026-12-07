package it.example.navigator.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

    var hasLocationPermission by remember { mutableStateOf(context.hasLocationPermission()) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants -> hasLocationPermission = grants.values.any { it } }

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

    LaunchedEffect(state.selected, map, style) {
        val m = map ?: return@LaunchedEffect
        val s = style ?: return@LaunchedEffect
        showSelected(s, state.selected)
        state.selected?.let { place ->
            if (m.locationComponent.isLocationComponentActivated) {
                m.locationComponent.cameraMode = CameraMode.NONE
            }
            m.animateCamera(
                CameraUpdateFactory.newLatLngZoom(LatLng(place.latitude, place.longitude), 16.0)
            )
        }
    }

    // Un nuovo luogo selezionato (o la chiusura) azzera il percorso precedente.
    LaunchedEffect(state.selected) { routeViewModel.clear() }

    LaunchedEffect(routeState.routes, routeState.selectedIndex, style) {
        val s = style ?: return@LaunchedEffect
        showRoutes(s, routeState.routes, routeState.selectedIndex)
    }

    LaunchedEffect(routeState.routes, map) {
        val m = map ?: return@LaunchedEffect
        val route = routeState.routes.firstOrNull() ?: return@LaunchedEffect
        if (route.shape.size < 2) return@LaunchedEffect
        val bounds = LatLngBounds.Builder()
            .includes(route.shape.map { LatLng(it.lat, it.lon) })
            .build()
        if (m.locationComponent.isLocationComponentActivated) {
            m.locationComponent.cameraMode = CameraMode.NONE
        }
        val d = context.resources.displayMetrics.density
        m.animateCamera(
            CameraUpdateFactory.newLatLngBounds(
                bounds, (40 * d).toInt(), (140 * d).toInt(), (40 * d).toInt(), (320 * d).toInt()
            )
        )
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(12.dp)
        ) {
            SearchPanel(
                state = state,
                focusManager = focusManager,
                onQueryChange = viewModel::onQueryChange,
                onSearch = viewModel::search,
                onSelect = viewModel::onSelect,
            )
            Spacer(Modifier.weight(1f))
            state.selected?.let { place ->
                RoutePanel(
                    place = place,
                    state = routeState,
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
                    onClose = viewModel::onClearSelection,
                )
                Spacer(Modifier.height(8.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                FilledTonalButton(
                    onClick = {
                        val m = map
                        if (!hasLocationPermission) {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                )
                            )
                        } else if (m != null && m.locationComponent.isLocationComponentActivated) {
                            m.locationComponent.cameraMode = CameraMode.TRACKING
                        }
                    }
                ) {
                    Text(stringResource(R.string.my_location))
                }
            }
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
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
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

@Composable
private fun RoutePanel(
    place: PlaceResult,
    state: RouteUiState,
    onModeChange: (TravelMode) -> Unit,
    onCalculate: () -> Unit,
    onSelectRoute: (Int) -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClose) { Text(stringResource(R.string.route_close)) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeButton(R.string.mode_car, state.mode == TravelMode.CAR) { onModeChange(TravelMode.CAR) }
                ModeButton(R.string.mode_walk, state.mode == TravelMode.WALK) { onModeChange(TravelMode.WALK) }
                ModeButton(R.string.mode_bike, state.mode == TravelMode.BIKE) { onModeChange(TravelMode.BIKE) }
            }
            Spacer(Modifier.height(12.dp))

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
                RouteSummary(route)
                if (state.routes.size > 1) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.routes.forEachIndexed { index, alt ->
                            val label = stringResource(
                                R.string.route_alternative, index + 1, formatDuration(alt.durationSeconds)
                            )
                            if (index == state.selectedIndex) {
                                FilledTonalButton(onClick = { onSelectRoute(index) }) { Text(label) }
                            } else {
                                OutlinedButton(onClick = { onSelectRoute(index) }) { Text(label) }
                            }
                        }
                    }
                }
                LazyColumn(Modifier.heightIn(max = 160.dp).padding(top = 8.dp)) {
                    items(route.maneuvers) { m ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = m.instruction,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = formatDistance(m.distanceMeters),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.route_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ModeButton(@StringRes label: Int, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        FilledTonalButton(onClick = onClick) { Text(stringResource(label)) }
    } else {
        OutlinedButton(onClick = onClick) { Text(stringResource(label)) }
    }
}

@Composable
private fun RouteSummary(route: Route) {
    Column {
        Text(
            text = "${formatDuration(route.durationSeconds)} · ${formatDistance(route.distanceMeters)}",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.secondary,
        )
        Text(
            text = stringResource(R.string.route_arrival, arrivalTime(route.durationSeconds)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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

private fun Context.hasLocationPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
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
    }
    component.isLocationComponentEnabled = true
    component.cameraMode = CameraMode.TRACKING
    component.renderMode = RenderMode.COMPASS
}

private const val RESULT_SOURCE_ID = "search-result-source"
private const val RESULT_LAYER_ID = "search-result-layer"

private fun addResultLayer(style: Style) {
    style.addSource(GeoJsonSource(RESULT_SOURCE_ID))
    style.addLayer(
        CircleLayer(RESULT_LAYER_ID, RESULT_SOURCE_ID).withProperties(
            PropertyFactory.circleRadius(9f),
            PropertyFactory.circleColor(AndroidColor.parseColor("#22D3EE")),
            PropertyFactory.circleStrokeColor(AndroidColor.parseColor("#05070A")),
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
    // Sotto il pallino della destinazione: prima le alternative (grigie), poi il percorso scelto.
    style.addLayerBelow(
        LineLayer(ROUTE_ALT_LAYER_ID, ROUTE_ALT_SOURCE_ID).withProperties(
            PropertyFactory.lineColor(AndroidColor.parseColor("#5B6675")),
            PropertyFactory.lineWidth(5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
        RESULT_LAYER_ID,
    )
    style.addLayerBelow(
        LineLayer(ROUTE_MAIN_LAYER_ID, ROUTE_MAIN_SOURCE_ID).withProperties(
            PropertyFactory.lineColor(AndroidColor.parseColor("#2D7BFF")),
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
