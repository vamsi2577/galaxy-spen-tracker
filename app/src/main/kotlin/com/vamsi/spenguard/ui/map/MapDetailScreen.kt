package com.vamsi.spenguard.ui.map

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vamsi.spenguard.data.db.SpenEvent
import com.vamsi.spenguard.data.db.SpenEventDao
import com.vamsi.spenguard.data.prefs.SpenPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

@HiltViewModel
class MapDetailViewModel @Inject constructor(
    private val dao: SpenEventDao,
    private val prefs: SpenPreferences
) : ViewModel() {
    private val _event = MutableStateFlow<SpenEvent?>(null)
    val event = _event.asStateFlow()
    val alertRadius = prefs.alertDistanceMeters

    fun loadEvent(id: Long) {
        viewModelScope.launch {
            _event.value = dao.getById(id)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapDetailScreen(
    eventId: Long,
    onNavigateBack: () -> Unit,
    viewModel: MapDetailViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val event by viewModel.event.collectAsStateWithLifecycle()
    val alertRadius by viewModel.alertRadius.collectAsStateWithLifecycle(50)

    LaunchedEffect(eventId) { viewModel.loadEvent(eventId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Where I left it", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { padding ->
        val e = event
        if (e == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val lat = e.latitude
        val lng = e.longitude

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (lat != null && lng != null) {
                OsmMap(
                    lat = lat,
                    lng = lng,
                    radiusMeters = alertRadius.toDouble(),
                    title = e.address ?: "S Pen removed here",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.LocationOff, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.error)
                        Text("No GPS coordinates saved", style = MaterialTheme.typography.bodyLarge)
                        Text("Location was unavailable at removal time", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
                    }
                }
            }

            // Info card at the bottom
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val dateStr = remember(e.removedAt) {
                        SimpleDateFormat("EEEE, MMM d 'at' h:mm a", Locale.getDefault())
                            .format(Date(e.removedAt))
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                text = if (e.isApproximate) "≈ ${e.address ?: "Unknown"}" else e.address ?: "Unknown",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (lat != null && lng != null) {
                                Text(
                                    text = "%.5f°, %.5f°".format(lat, lng),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(0.6f)
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text(dateStr, style = MaterialTheme.typography.bodyMedium)
                    }

                    Text(
                        text = "Alert radius: ${alertRadius}m",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                    )

                    if (lat != null && lng != null) {
                        Button(
                            onClick = {
                                val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(S+Pen+Location)")
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open in Maps")
                        }
                    }
                }
            }
        }
    }
}

/**
 * OpenStreetMap view (osmdroid) — free, no API key. Renders a pin at the removal
 * location with a translucent circle showing the alert radius.
 */
@Composable
private fun OsmMap(
    lat: Double,
    lng: Double,
    radiusMeters: Double,
    title: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val point = remember(lat, lng) { GeoPoint(lat, lng) }

    val mapView = remember {
        // Required one-time config: set a user agent so OSM tile servers accept requests.
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(17.0)
        }
    }

    // Keep the map's content in sync with the event's coordinates / radius.
    LaunchedEffect(point, radiusMeters) {
        mapView.controller.setCenter(point)
        mapView.overlays.clear()

        val marker = Marker(mapView).apply {
            position = point
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            this.title = title
        }
        mapView.overlays.add(marker)

        val circle = Polygon(mapView).apply {
            points = Polygon.pointsAsCircle(point, radiusMeters)
            fillPaint.color = AndroidColor.argb(28, 255, 0, 0)
            outlinePaint.color = AndroidColor.argb(110, 255, 0, 0)
            outlinePaint.strokeWidth = 4f
        }
        mapView.overlays.add(circle)
        mapView.invalidate()
    }

    // Forward Android lifecycle to the MapView so tiles load/pause correctly.
    DisposableEffect(Unit) {
        mapView.onResume()
        onDispose { mapView.onPause() }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}
