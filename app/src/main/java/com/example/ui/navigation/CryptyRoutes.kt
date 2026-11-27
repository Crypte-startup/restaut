package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface CryptyRoute {
    // Auth flow
    @Serializable data object Welcome : CryptyRoute
    @Serializable data class PhoneAuth(val isRegister: Boolean) : CryptyRoute
    @Serializable data object OtpVerify : CryptyRoute
    @Serializable data object ProfileSetup : CryptyRoute

    // Main 5-tab destinations
    @Serializable data object Home : CryptyRoute
    @Serializable data object Explore : CryptyRoute
    @Serializable data object Favorites : CryptyRoute
    @Serializable data object Orders : CryptyRoute
    @Serializable data object Profile : CryptyRoute

    // Detail & transactional destinations
    @Serializable data class RestaurantDetail(val restaurantId: String) : CryptyRoute
    @Serializable data class MealDetail(val mealId: String, val restaurantId: String) : CryptyRoute
    @Serializable data object Cart : CryptyRoute
    @Serializable data object Checkout : CryptyRoute
    @Serializable data object AddressManagement : CryptyRoute
    @Serializable data class OrderTracking(val orderId: String) : CryptyRoute
    @Serializable data object Notifications : CryptyRoute
    @Serializable data class Support(val orderId: String? = null) : CryptyRoute
    @Serializable data class Legal(val docType: String) : CryptyRoute
}
