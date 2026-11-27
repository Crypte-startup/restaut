package com.example.ui.screens.orders

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.model.Order
import com.example.domain.model.OrderStatus
import com.example.ui.theme.CryptyCharcoalMuted
import com.example.ui.theme.CryptyOrange
import com.example.ui.theme.CryptyOrangeContainer
import com.example.ui.theme.CryptySuccess
import com.example.ui.theme.CryptySuccessContainer
import com.example.util.CourierTelemetrySnapshot
import com.example.util.GpsCoordinate
import com.example.util.LikasiCourierSimulator
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.delay
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File
import kotlin.math.roundToInt

@Composable
fun CourierLiveMapCard(
    order: Order,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val baseProgress = remember(order.id, order.orderStatus) {
        LikasiCourierSimulator.baseProgressForOrderStatus(order.orderStatus)
    }
    var simulationProgress by remember(order.id, order.orderStatus) {
        mutableFloatStateOf(baseProgress)
    }
    var isSimulating by remember(order.id, order.orderStatus) {
        mutableStateOf(LikasiCourierSimulator.supportsActiveSimulation(order.orderStatus))
    }
    var clientGpsOverride by remember(order.id) { mutableStateOf<GpsCoordinate?>(null) }
    var gpsFeedback by remember(order.id) { mutableStateOf<String?>(null) }

    val fusedClient = remember(context) { LocationServices.getFusedLocationProviderClient(context) }

    @SuppressLint("MissingPermission")
    fun fetchDeviceGpsPosition() {
        gpsFeedback = "Recherche de votre position GPS..."
        val tokenSource = CancellationTokenSource()
        fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    val coord = GpsCoordinate(loc.latitude, loc.longitude)
                    clientGpsOverride = coord
                    gpsFeedback = "Position GPS client synchronisée (${coord.formatted()})."
                } else {
                    fusedClient.lastLocation.addOnSuccessListener { last ->
                        if (last != null) {
                            val coord = GpsCoordinate(last.latitude, last.longitude)
                            clientGpsOverride = coord
                            gpsFeedback = "Dernière position GPS appliquée (${coord.formatted()})."
                        } else {
                            gpsFeedback = "Signal GPS indisponible ; repère du quartier ${order.deliveryAddress.neighborhood} conservé."
                        }
                    }
                }
            }
            .addOnFailureListener {
                gpsFeedback = "Signal GPS indisponible ; repère du quartier ${order.deliveryAddress.neighborhood} conservé."
            }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchDeviceGpsPosition()
        } else {
            gpsFeedback = "Autorisation GPS refusée : utilisation des coordonnées de livraison."
        }
    }

    // Real-time courier GPS ticker during active delivery simulation
    LaunchedEffect(order.id, order.orderStatus, isSimulating) {
        if (order.orderStatus == OrderStatus.LIVREE) {
            simulationProgress = 1.0f
            return@LaunchedEffect
        }
        if (order.orderStatus == OrderStatus.ANNULEE || order.orderStatus == OrderStatus.REMBOURSEE) {
            simulationProgress = 0.0f
            return@LaunchedEffect
        }
        while (isSimulating && simulationProgress < 0.99f) {
            delay(1000L)
            simulationProgress = (simulationProgress + 0.04f).coerceAtMost(1.0f)
            if (simulationProgress >= 1.0f) {
                isSimulating = false
            }
        }
    }

    val telemetry = remember(order, simulationProgress, clientGpsOverride) {
        LikasiCourierSimulator.computeTelemetry(
            order = order,
            simulationProgress = simulationProgress,
            clientGpsOverride = clientGpsOverride
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("tracking_likasi_route_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Carte & suivi GPS du livreur",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isSimulating) CryptyOrangeContainer else CryptySuccessContainer,
                    modifier = Modifier
                        .semantics(mergeDescendants = true) {}
                        .testTag("tracking_gps_simulation_badge")
                ) {
                    Text(
                        text = when {
                            order.orderStatus == OrderStatus.LIVREE || telemetry.progress >= 0.99f -> "Arrivé chez le client"
                            isSimulating -> "Simulation GPS • ${(telemetry.progress * 100).roundToInt()}%"
                            else -> "GPS en pause • ${(telemetry.progress * 100).roundToInt()}%"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isSimulating) CryptyOrange else CryptySuccess,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            CourierOsmOrCanvasMap(telemetry = telemetry, restaurantName = order.restaurantName, neighborhood = order.deliveryAddress.neighborhood)

            LinearProgressIndicator(
                progress = { telemetry.progress },
                color = if (telemetry.progress >= 0.99f) CryptySuccess else CryptyOrange,
                trackColor = CryptyOrangeContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .testTag("tracking_courier_route_progress")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (telemetry.remainingDistanceMeters <= 40) {
                            "Livreur arrivé à destination"
                        } else {
                            "Distance restante : ${LikasiCourierSimulator.formatDistance(telemetry.remainingDistanceMeters)} • ~${telemetry.estimatedRemainingMinutes} min"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = CryptyOrange,
                        modifier = Modifier.testTag("tracking_courier_distance_label")
                    )
                    Text(
                        text = "Position GPS livreur : ${telemetry.courierCoord.formatted()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CryptyCharcoalMuted,
                        modifier = Modifier.testTag("tracking_courier_coords_label")
                    )
                }
            }

            if (order.orderStatus != OrderStatus.ANNULEE && order.orderStatus != OrderStatus.REMBOURSEE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (order.orderStatus != OrderStatus.LIVREE) {
                        OutlinedButton(
                            onClick = { isSimulating = !isSimulating },
                            border = BorderStroke(1.dp, CryptyOrange),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("tracking_sim_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isSimulating) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = CryptyOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isSimulating) "Pause" else "Simuler",
                                color = CryptyOrange,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                simulationProgress = (simulationProgress + 0.25f).coerceAtMost(1.0f)
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("tracking_sim_step_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FastForward,
                                contentDescription = "Avancer le livreur",
                                tint = CryptyOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "+25%",
                                color = CryptyOrange,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        TextButton(
                            onClick = {
                                simulationProgress = baseProgress
                                isSimulating = true
                            },
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("tracking_sim_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Replay,
                                contentDescription = "Rejouer la simulation GPS",
                                tint = CryptyCharcoalMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        val fineGranted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        val coarseGranted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (fineGranted || coarseGranted) {
                            fetchDeviceGpsPosition()
                        } else {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    colors = ButtonDefaults.outlinedButtonColors(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("tracking_client_gps_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.GpsFixed,
                        contentDescription = null,
                        tint = CryptyOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Actualiser avec ma position GPS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (gpsFeedback != null) {
                    Text(
                        text = gpsFeedback!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = CryptyOrange
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Storefront, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Départ : ${order.restaurantName} (${telemetry.restaurantCoord.formatted()})",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = CryptySuccess, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Destination : ${order.deliveryAddress.neighborhood} — ${order.deliveryAddress.landmark}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Point client GPS : ${telemetry.clientCoord.formatted()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CryptyCharcoalMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun CourierOsmOrCanvasMap(
    telemetry: CourierTelemetrySnapshot,
    restaurantName: String,
    neighborhood: String
) {
    val context = LocalContext.current
    val isInspectionOrRobolectric = LocalInspectionMode.current ||
        Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    if (isInspectionOrRobolectric) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFF3F6FA),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .testTag("courier_live_map")
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val pts = telemetry.routeWaypoints
                    val minLat = pts.minOf { it.latitude }
                    val maxLat = pts.maxOf { it.latitude }
                    val minLng = pts.minOf { it.longitude }
                    val maxLng = pts.maxOf { it.longitude }
                    val latSpan = (maxLat - minLat).coerceAtLeast(0.002)
                    val lngSpan = (maxLng - minLng).coerceAtLeast(0.002)

                    fun toCanvasOffset(c: GpsCoordinate): Offset {
                        val x = ((c.longitude - minLng) / lngSpan).toFloat().coerceIn(0f, 1f)
                        val y = (1f - ((c.latitude - minLat) / latSpan).toFloat()).coerceIn(0f, 1f)
                        return Offset(
                            x = w * 0.14f + x * (w * 0.72f),
                            y = h * 0.22f + y * (h * 0.56f)
                        )
                    }

                    val fullPath = Path().apply {
                        pts.forEachIndexed { idx, coord ->
                            val offset = toCanvasOffset(coord)
                            if (idx == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
                        }
                    }
                    drawPath(
                        path = fullPath,
                        color = Color(0xFFBDC6D1),
                        style = Stroke(
                            width = 6f,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                        )
                    )

                    val startOffset = toCanvasOffset(telemetry.restaurantCoord)
                    val courierOffset = toCanvasOffset(telemetry.courierCoord)
                    val clientOffset = toCanvasOffset(telemetry.clientCoord)

                    drawLine(
                        color = CryptyOrange,
                        start = startOffset,
                        end = courierOffset,
                        strokeWidth = 7f,
                        cap = StrokeCap.Round
                    )

                    // Restaurant marker
                    drawCircle(color = CryptyOrange, radius = 14f, center = startOffset)
                    drawCircle(color = Color.White, radius = 6f, center = startOffset)

                    // Client destination marker
                    drawCircle(color = CryptySuccess, radius = 14f, center = clientOffset)
                    drawCircle(color = Color.White, radius = 6f, center = clientOffset)

                    // Animated courier GPS dot
                    drawCircle(color = CryptyOrange.copy(alpha = 0.24f), radius = 26f, center = courierOffset)
                    drawCircle(color = CryptyOrange, radius = 14f, center = courierOffset)
                    drawCircle(color = Color.White, radius = 5f, center = courierOffset)
                }

                Text(
                    text = "Carte GPS Likasi • OpenStreetMap",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = CryptyCharcoalMuted,
                    modifier = Modifier.align(Alignment.TopStart)
                )
                Row(
                    modifier = Modifier.align(Alignment.BottomStart),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.DeliveryDining, contentDescription = null, tint = CryptyOrange, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$restaurantName → $neighborhood",
                        style = MaterialTheme.typography.labelSmall,
                        color = CryptyCharcoalMuted
                    )
                }
            }
        }
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val mapView = remember {
        Configuration.getInstance().apply {
            osmdroidBasePath = File(context.cacheDir, "osmdroid")
            osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
            userAgentValue = context.packageName
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 12.0
            maxZoomLevel = 19.0
            controller.setZoom(14.5)
            controller.setCenter(GeoPoint(telemetry.courierCoord.latitude, telemetry.courierCoord.longitude))
        }
    }

    val routeLine = remember(mapView) {
        Polyline(mapView).apply {
            outlinePaint.color = AndroidColor.parseColor("#FF7A1A")
            outlinePaint.strokeWidth = 9f
        }
    }
    val restaurantMarker = remember(mapView) {
        Marker(mapView).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            title = "Restaurant : $restaurantName"
        }
    }
    val clientMarker = remember(mapView) {
        Marker(mapView).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            title = "Client : $neighborhood"
        }
    }
    val courierMarker = remember(mapView) {
        Marker(mapView).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            title = "Livreur CRYPTY"
        }
    }

    DisposableEffect(mapView) {
        mapView.overlays.add(routeLine)
        mapView.overlays.add(restaurantMarker)
        mapView.overlays.add(clientMarker)
        mapView.overlays.add(courierMarker)
        onDispose {
            mapView.overlays.clear()
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    LaunchedEffect(telemetry.restaurantCoord, telemetry.clientCoord) {
        val pts = telemetry.routeWaypoints.map { GeoPoint(it.latitude, it.longitude) }
        val north = pts.maxOf { it.latitude } + 0.004
        val south = pts.minOf { it.latitude } - 0.004
        val east = pts.maxOf { it.longitude } + 0.004
        val west = pts.minOf { it.longitude } - 0.004
        runCatching {
            mapView.zoomToBoundingBox(BoundingBox(north, east, south, west), true)
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(14.dp))
            .testTag("courier_live_map")
    ) {
        AndroidView(
            factory = { mapView },
            update = { mv ->
                routeLine.setPoints(telemetry.routeWaypoints.map { GeoPoint(it.latitude, it.longitude) })
                restaurantMarker.position = GeoPoint(telemetry.restaurantCoord.latitude, telemetry.restaurantCoord.longitude)
                clientMarker.position = GeoPoint(telemetry.clientCoord.latitude, telemetry.clientCoord.longitude)
                courierMarker.position = GeoPoint(telemetry.courierCoord.latitude, telemetry.courierCoord.longitude)
                courierMarker.snippet = "${LikasiCourierSimulator.formatDistance(telemetry.remainingDistanceMeters)} restant"
                mv.invalidate()
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
