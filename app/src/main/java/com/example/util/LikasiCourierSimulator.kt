package com.example.util

import com.example.data.seed.LikasiDeliveryZones
import com.example.domain.model.Address
import com.example.domain.model.Order
import com.example.domain.model.OrderStatus
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class GpsCoordinate(
    val latitude: Double,
    val longitude: Double
) {
    fun formatted(): String = String.format(Locale.US, "%.4f, %.4f", latitude, longitude)
}

data class CourierTelemetrySnapshot(
    val restaurantCoord: GpsCoordinate,
    val clientCoord: GpsCoordinate,
    val courierCoord: GpsCoordinate,
    val routeWaypoints: List<GpsCoordinate>,
    val progress: Float,
    val totalDistanceMeters: Int,
    val remainingDistanceMeters: Int,
    val estimatedRemainingMinutes: Int
)

object LikasiCourierSimulator {

    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val LIKASI_COURIER_SPEED_MPS = 7.8 // ~28 km/h moto/scooter Likasi

    private val restaurantCoordinates: Map<String, GpsCoordinate> = mapOf(
        "rest_panda_grill" to GpsCoordinate(-10.9992, 26.7436),
        "rest_likasi_burger" to GpsCoordinate(-10.9886, 26.7333),
        "rest_maman_kankolongo" to GpsCoordinate(-10.9718, 26.7275),
        "rest_shituru_bistro" to GpsCoordinate(-10.9765, 26.7610),
        "rest_buluo_patisserie" to GpsCoordinate(-11.0120, 26.7620)
    )

    fun resolveRestaurantCoordinates(
        restaurantId: String,
        restaurantName: String
    ): GpsCoordinate {
        restaurantCoordinates[restaurantId]?.let { return it }
        val lower = restaurantName.lowercase(Locale.ROOT)
        val matchedNeighborhood = listOf(
            "panda", "centre-ville", "kikula", "shituru", "buluo",
            "sncc", "mission", "toyota", "simba", "kapolowe"
        ).firstOrNull { lower.contains(it) }
        val (lat, lng) = if (matchedNeighborhood != null) {
            LikasiDeliveryZones.coordinatesForNeighborhood(matchedNeighborhood)
        } else {
            LikasiDeliveryZones.defaultCenterLikasi
        }
        return GpsCoordinate(lat, lng)
    }

    fun resolveClientCoordinates(
        address: Address,
        deviceGpsOverride: GpsCoordinate? = null
    ): GpsCoordinate {
        if (deviceGpsOverride != null) return deviceGpsOverride
        val lat = address.latitude
        val lng = address.longitude
        if (lat != null && lng != null) {
            return GpsCoordinate(lat, lng)
        }
        val (zoneLat, zoneLng) = LikasiDeliveryZones.coordinatesForNeighborhood(address.neighborhood)
        return GpsCoordinate(zoneLat, zoneLng)
    }

    fun buildLikasiRouteWaypoints(
        start: GpsCoordinate,
        end: GpsCoordinate
    ): List<GpsCoordinate> {
        val directMeters = haversineDistanceMeters(start, end)
        if (directMeters < 80) {
            return listOf(start, end)
        }
        // Subtle road-like curve via Likasi urban axis
        val dLat = end.latitude - start.latitude
        val dLng = end.longitude - start.longitude
        val wp1 = GpsCoordinate(
            latitude = start.latitude + dLat * 0.30 + dLng * 0.08,
            longitude = start.longitude + dLng * 0.30 - dLat * 0.06
        )
        val wp2 = GpsCoordinate(
            latitude = start.latitude + dLat * 0.65 - dLng * 0.05,
            longitude = start.longitude + dLng * 0.65 + dLat * 0.05
        )
        return listOf(start, wp1, wp2, end)
    }

    fun baseProgressForOrderStatus(status: OrderStatus): Float = when (status) {
        OrderStatus.COMMANDE_ENVOYEE,
        OrderStatus.EN_ATTENTE_CONFIRMATION,
        OrderStatus.CONFIRMEE,
        OrderStatus.EN_PREPARATION,
        OrderStatus.PRETE_A_RECUPERER -> 0.05f
        OrderStatus.RECUPEREE -> 0.18f
        OrderStatus.EN_COURS_DE_LIVRAISON -> 0.25f
        OrderStatus.LIVREE -> 1.0f
        OrderStatus.ANNULEE,
        OrderStatus.REMBOURSEE -> 0.0f
    }

    fun supportsActiveSimulation(status: OrderStatus): Boolean =
        status == OrderStatus.RECUPEREE || status == OrderStatus.EN_COURS_DE_LIVRAISON

    fun interpolateAlongRoute(
        waypoints: List<GpsCoordinate>,
        progress: Float
    ): GpsCoordinate {
        if (waypoints.isEmpty()) {
            val (lat, lng) = LikasiDeliveryZones.defaultCenterLikasi
            return GpsCoordinate(lat, lng)
        }
        if (waypoints.size == 1) return waypoints.first()
        val clamped = progress.coerceIn(0f, 1f)
        if (clamped <= 0f) return waypoints.first()
        if (clamped >= 1f) return waypoints.last()

        val segmentLengths = DoubleArray(waypoints.size - 1) { idx ->
            haversineDistanceMeters(waypoints[idx], waypoints[idx + 1]).toDouble().coerceAtLeast(1.0)
        }
        val total = segmentLengths.sum()
        val targetDist = total * clamped
        var accumulated = 0.0
        for (i in segmentLengths.indices) {
            val segLen = segmentLengths[i]
            if (accumulated + segLen >= targetDist || i == segmentLengths.lastIndex) {
                val localT = ((targetDist - accumulated) / segLen).coerceIn(0.0, 1.0)
                val a = waypoints[i]
                val b = waypoints[i + 1]
                return GpsCoordinate(
                    latitude = a.latitude + (b.latitude - a.latitude) * localT,
                    longitude = a.longitude + (b.longitude - a.longitude) * localT
                )
            }
            accumulated += segLen
        }
        return waypoints.last()
    }

    fun haversineDistanceMeters(a: GpsCoordinate, b: GpsCoordinate): Int {
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val dLat = lat2 - lat1
        val dLng = Math.toRadians(b.longitude - a.longitude)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) * sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(h), sqrt((1.0 - h).coerceAtLeast(0.0)))
        return (EARTH_RADIUS_METERS * c).roundToInt()
    }

    fun computeTelemetry(
        order: Order,
        simulationProgress: Float,
        clientGpsOverride: GpsCoordinate? = null
    ): CourierTelemetrySnapshot {
        val restaurantCoord = resolveRestaurantCoordinates(order.restaurantId, order.restaurantName)
        val clientCoord = resolveClientCoordinates(order.deliveryAddress, clientGpsOverride)
        val waypoints = buildLikasiRouteWaypoints(restaurantCoord, clientCoord)
        val clampedProgress = when (order.orderStatus) {
            OrderStatus.LIVREE -> 1.0f
            OrderStatus.ANNULEE, OrderStatus.REMBOURSEE -> 0.0f
            else -> simulationProgress.coerceIn(0f, 1f)
        }
        val courierCoord = interpolateAlongRoute(waypoints, clampedProgress)
        val totalMeters = (0 until waypoints.lastIndex).sumOf { idx ->
            haversineDistanceMeters(waypoints[idx], waypoints[idx + 1])
        }.coerceAtLeast(100)
        val remainingMeters = ((1.0f - clampedProgress) * totalMeters).roundToInt().coerceAtLeast(0)
        val etaMinutes = if (remainingMeters <= 40) {
            0
        } else {
            ((remainingMeters / LIKASI_COURIER_SPEED_MPS) / 60.0).roundToInt().coerceAtLeast(1)
        }

        return CourierTelemetrySnapshot(
            restaurantCoord = restaurantCoord,
            clientCoord = clientCoord,
            courierCoord = courierCoord,
            routeWaypoints = waypoints,
            progress = clampedProgress,
            totalDistanceMeters = totalMeters,
            remainingDistanceMeters = remainingMeters,
            estimatedRemainingMinutes = etaMinutes
        )
    }

    fun formatDistance(meters: Int): String {
        return if (meters < 1000) {
            "$meters m"
        } else {
            String.format(Locale.FRANCE, "%.1f km", meters / 1000.0)
        }
    }
}
