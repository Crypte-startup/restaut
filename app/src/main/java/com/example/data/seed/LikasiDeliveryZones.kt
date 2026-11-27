package com.example.data.seed

import com.example.domain.model.DeliveryZone

object LikasiDeliveryZones {
    val defaultZones: List<DeliveryZone> = listOf(
        DeliveryZone(
            neighborhood = "Centre-Ville",
            feeCdf = 2500L,
            estimatedMinutes = "20 - 30 min",
            isAvailable = true
        ),
        DeliveryZone(
            neighborhood = "Panda",
            feeCdf = 3000L,
            estimatedMinutes = "25 - 35 min",
            isAvailable = true
        ),
        DeliveryZone(
            neighborhood = "SNCC",
            feeCdf = 3000L,
            estimatedMinutes = "25 - 35 min",
            isAvailable = true
        ),
        DeliveryZone(
            neighborhood = "Kikula",
            feeCdf = 3500L,
            estimatedMinutes = "30 - 40 min",
            isAvailable = true
        ),
        DeliveryZone(
            neighborhood = "Shituru",
            feeCdf = 3500L,
            estimatedMinutes = "30 - 40 min",
            isAvailable = true
        ),
        DeliveryZone(
            neighborhood = "Mission",
            feeCdf = 3500L,
            estimatedMinutes = "30 - 40 min",
            isAvailable = true
        ),
        DeliveryZone(
            neighborhood = "Toyota",
            feeCdf = 4000L,
            estimatedMinutes = "35 - 45 min",
            isAvailable = true
        ),
        DeliveryZone(
            neighborhood = "Simba",
            feeCdf = 4000L,
            estimatedMinutes = "35 - 45 min",
            isAvailable = true
        ),
        DeliveryZone(
            neighborhood = "Buluo",
            feeCdf = 4500L,
            estimatedMinutes = "40 - 50 min",
            isAvailable = true
        ),
        DeliveryZone(
            neighborhood = "Kapolowe",
            feeCdf = 5500L,
            estimatedMinutes = "50 - 65 min",
            isAvailable = false,
            closureReason = "Zone temporairement fermée : livraison suspendue aujourd'hui sur l'axe Kapolowe."
        )
    )

    fun resolveZone(
        neighborhood: String?,
        zones: List<DeliveryZone> = defaultZones,
        fallbackFeeCdf: Long = 3500L
    ): DeliveryZone {
        val clean = neighborhood?.trim().orEmpty()
        if (clean.isEmpty()) {
            return DeliveryZone(
                neighborhood = "Likasi",
                feeCdf = fallbackFeeCdf,
                estimatedMinutes = "25 - 40 min",
                isAvailable = true
            )
        }
        val activeZones = zones.ifEmpty { defaultZones }
        val exact = activeZones.firstOrNull { it.neighborhood.equals(clean, ignoreCase = true) }
        if (exact != null) return exact

        val partial = activeZones.firstOrNull {
            clean.contains(it.neighborhood, ignoreCase = true) ||
                it.neighborhood.contains(clean, ignoreCase = true)
        }
        if (partial != null) return partial

        return DeliveryZone(
            neighborhood = clean,
            feeCdf = fallbackFeeCdf,
            estimatedMinutes = "30 - 45 min",
            isAvailable = true
        )
    }

    val defaultCenterLikasi: Pair<Double, Double> = -10.9886 to 26.7333

    private val neighborhoodCoordinates: Map<String, Pair<Double, Double>> = mapOf(
        "centre-ville" to (-10.9886 to 26.7333),
        "panda" to (-10.9992 to 26.7436),
        "sncc" to (-10.9845 to 26.7412),
        "kikula" to (-10.9718 to 26.7275),
        "shituru" to (-10.9765 to 26.7610),
        "mission" to (-10.9910 to 26.7215),
        "toyota" to (-10.9675 to 26.7390),
        "simba" to (-10.9795 to 26.7180),
        "buluo" to (-11.0120 to 26.7620),
        "kapolowe" to (-11.0320 to 26.7950)
    )

    fun coordinatesForNeighborhood(neighborhood: String?): Pair<Double, Double> {
        val clean = neighborhood?.trim()?.lowercase().orEmpty()
        if (clean.isEmpty()) return defaultCenterLikasi
        neighborhoodCoordinates[clean]?.let { return it }
        val match = neighborhoodCoordinates.entries.firstOrNull { (key, _) ->
            clean.contains(key) || key.contains(clean)
        }
        return match?.value ?: defaultCenterLikasi
    }
}
