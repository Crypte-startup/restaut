package com.example.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MealOptionChoice(
    @SerialName("id") val id: String,
    @SerialName("label") val label: String,
    @SerialName("price_delta_cdf") val priceDeltaCdf: Long = 0L,
    @SerialName("available") val available: Boolean = true
)

@Serializable
data class MealOptionGroup(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("required") val required: Boolean = false,
    @SerialName("choices") val choices: List<MealOptionChoice> = emptyList()
)

@Serializable
data class ExtraIngredient(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("price_cdf") val priceCdf: Long,
    @SerialName("available") val available: Boolean = true
)

@Serializable
data class Meal(
    @SerialName("id") val id: String,
    @SerialName("restaurant_id") val restaurantId: String,
    @SerialName("name") val name: String,
    @SerialName("description") val description: String,
    @SerialName("image") val image: String,
    @SerialName("price") val price: Long,
    @SerialName("category") val category: String,
    @SerialName("available") val available: Boolean = true,
    @SerialName("drawable_key") val drawableKey: String = "poulet",
    @SerialName("is_popular") val isPopular: Boolean = false,
    @SerialName("options") val options: List<MealOptionGroup> = emptyList(),
    @SerialName("extras") val extras: List<ExtraIngredient> = emptyList()
) {
    val priceCdf: Long get() = price
}
