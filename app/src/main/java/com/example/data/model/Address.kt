package com.example.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Address(
    @SerialName("id") val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("neighborhood") val neighborhood: String,
    @SerialName("avenue") val avenue: String = "",
    @SerialName("landmark") val landmark: String,
    @SerialName("latitude") val latitude: Double? = null,
    @SerialName("longitude") val longitude: Double? = null,
    @SerialName("instructions") val instructions: String = "",
    @SerialName("label") val label: String = "Maison",
    @SerialName("phone_number") val phoneNumber: String = "",
    @SerialName("is_default") val isDefault: Boolean = false
) {
    fun formattedSummary(): String {
        val parts = buildList {
            add(neighborhood)
            if (avenue.isNotBlank()) add("Av. $avenue")
            if (landmark.isNotBlank()) add("Repère : $landmark")
        }
        return parts.joinToString(" • ")
    }
}
