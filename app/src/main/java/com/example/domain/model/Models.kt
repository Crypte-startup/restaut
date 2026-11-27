package com.example.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

import com.example.data.seed.LikasiDeliveryZones

typealias User = com.example.data.model.User
typealias Restaurant = com.example.data.model.Restaurant
typealias Meal = com.example.data.model.Meal
typealias MealOptionChoice = com.example.data.model.MealOptionChoice
typealias MealOptionGroup = com.example.data.model.MealOptionGroup
typealias ExtraIngredient = com.example.data.model.ExtraIngredient
typealias Address = com.example.data.model.Address
typealias Order = com.example.data.model.Order
typealias OrderStatus = com.example.data.model.OrderStatus
typealias PaymentMethod = com.example.data.model.PaymentMethod
typealias PaymentStatus = com.example.data.model.PaymentStatus
typealias OrderItemSnapshot = com.example.data.model.OrderItemSnapshot
typealias OrderStatusEvent = com.example.data.model.OrderStatusEvent
typealias OrderReview = com.example.data.model.OrderReview
typealias RestaurantReview = com.example.data.model.RestaurantReview

enum class FoodCategory(val label: String) {
    TOUT("Tout"),
    BURGERS("Burgers"),
    PIZZA("Pizza"),
    POULET("Poulet"),
    POISSON("Poisson"),
    VIANDE("Viande"),
    RIZ("Riz"),
    SANDWICHES("Sandwiches"),
    DESSERTS("Desserts"),
    BOISSONS("Boissons"),
    CUISINE_LOCALE("Cuisine locale")
}

@Serializable
data class CartItem(
    @SerialName("id") val id: String,
    @SerialName("meal") val meal: Meal,
    @SerialName("restaurant_id") val restaurantId: String,
    @SerialName("restaurant_name") val restaurantName: String,
    @SerialName("quantity") val quantity: Int,
    @SerialName("selected_options") val selectedOptions: Map<String, MealOptionChoice> = emptyMap(),
    @SerialName("selected_extras") val selectedExtras: List<ExtraIngredient> = emptyList(),
    @SerialName("special_instructions") val specialInstructions: String = ""
) {
    val unitPriceCdf: Long
        get() {
            val optionsDelta = selectedOptions.values.sumOf { it.priceDeltaCdf }
            val extrasDelta = selectedExtras.sumOf { it.priceCdf }
            return meal.price + optionsDelta + extrasDelta
        }

    val lineTotalCdf: Long
        get() = unitPriceCdf * quantity
}

@Serializable
data class AppNotification(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("message") val message: String,
    @SerialName("type") val type: String,
    @SerialName("order_id") val orderId: String? = null,
    @SerialName("created_at_epoch_ms") val createdAtEpochMs: Long,
    @SerialName("is_read") val isRead: Boolean = false
)

@Serializable
data class PaymentMethodConfig(
    @SerialName("method") val method: PaymentMethod,
    @SerialName("enabled") val enabled: Boolean,
    @SerialName("disabled_reason") val disabledReason: String? = null
)

@Serializable
data class SupportConfig(
    @SerialName("phone_number") val phoneNumber: String = "",
    @SerialName("whatsapp_number") val whatsappNumber: String = "",
    @SerialName("support_hours") val supportHours: String = "08h00 - 22h00 (Likasi)",
    @SerialName("support_email") val supportEmail: String = ""
)

@Serializable
data class DeliveryZone(
    @SerialName("neighborhood") val neighborhood: String,
    @SerialName("fee_cdf") val feeCdf: Long,
    @SerialName("estimated_minutes") val estimatedMinutes: String,
    @SerialName("is_available") val isAvailable: Boolean = true,
    @SerialName("closure_reason") val closureReason: String? = null
)

@Serializable
data class BackendConfig(
    @SerialName("payment_methods") val paymentMethods: List<PaymentMethodConfig> = PaymentMethod.entries.map {
        PaymentMethodConfig(method = it, enabled = true)
    },
    @SerialName("service_fee_cdf") val serviceFeeCdf: Long = 500L,
    @SerialName("support") val support: SupportConfig = SupportConfig(),
    @SerialName("promo_banner_title") val activePromoBannerTitle: String = "Saveurs de Likasi livrées chaudes",
    @SerialName("promo_banner_subtitle") val activePromoBannerSubtitle: String = "Livraison directe et suivie personnellement par l'équipe CRYPTY.",
    @SerialName("promo_code_hint") val promoCodeHint: String = "LIKASI10",
    @SerialName("delivery_zones") val deliveryZones: List<DeliveryZone> = LikasiDeliveryZones.defaultZones
)

enum class BackendMode(val labelFr: String) {
    PRODUCTION_API("API FastAPI (HTTPS)"),
    DEVELOPMENT_SANDBOX("Mode Développement (Local)")
}

enum class ExploreSortOption(val labelFr: String) {
    PERTINENCE("Pertinence"),
    MEILLEURE_NOTE("Mieux notés"),
    DELAI_COURT("Plus rapides"),
    FRAIS_BAS("Livraison moins chère")
}

@Serializable
data class LoyaltySummary(
    @SerialName("points_balance") val pointsBalance: Int = 0,
    @SerialName("delivered_orders_count") val deliveredOrdersCount: Int = 0,
    @SerialName("referral_code") val referralCode: String = "",
    @SerialName("applied_referral_code") val appliedReferralCode: String? = null,
    @SerialName("referral_discount_available_cdf") val referralDiscountAvailableCdf: Long = 0L,
    @SerialName("points_reward_discount_cdf") val pointsRewardDiscountCdf: Long = 1500L,
    @SerialName("points_cost_for_reward") val pointsCostForReward: Int = 100
) {
    val canRedeemPoints: Boolean
        get() = pointsBalance >= pointsCostForReward
}
