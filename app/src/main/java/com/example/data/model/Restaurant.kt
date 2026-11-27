package com.example.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Restaurant(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("description") val description: String,
    @SerialName("image") val image: String,
    @SerialName("address") val address: String,
    @SerialName("opening_hours") val openingHours: String,
    @SerialName("is_open") val isOpen: Boolean,
    @SerialName("drawable_key") val drawableKey: String = "hero_promo",
    @SerialName("rating") val rating: Double? = null,
    @SerialName("estimated_delivery_minutes") val estimatedDeliveryMinutes: String? = null,
    @SerialName("delivery_fee_cdf") val deliveryFeeCdf: Long = 3500L,
    @SerialName("categories") val categories: List<String> = emptyList(),
    @SerialName("is_featured") val isFeatured: Boolean = false
)

@Serializable
data class RestaurantReview(
    @SerialName("id") val id: String,
    @SerialName("order_id") val orderId: String,
    @SerialName("restaurant_id") val restaurantId: String,
    @SerialName("author_name") val authorName: String,
    @SerialName("restaurant_rating") val restaurantRating: Int,
    @SerialName("delivery_rating") val deliveryRating: Int,
    @SerialName("comment") val comment: String = "",
    @SerialName("submitted_at_epoch_ms") val submittedAtEpochMs: Long
)
