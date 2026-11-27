package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "restaurants")
data class RestaurantEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val image: String,
    val drawableKey: String,
    val address: String,
    val openingHours: String,
    val isOpen: Boolean,
    val rating: Double?,
    val estimatedDeliveryMinutes: String?,
    val deliveryFeeCdf: Long,
    val categoriesJson: String,
    val isFeatured: Boolean
)

@Entity(tableName = "meals")
data class MealEntity(
    @PrimaryKey val id: String,
    val restaurantId: String,
    val name: String,
    val description: String,
    val image: String,
    val drawableKey: String,
    val priceCdf: Long,
    val category: String,
    val available: Boolean,
    val isPopular: Boolean,
    val optionsJson: String,
    val extrasJson: String
)

@Entity(tableName = "cart_items")
data class CartItemEntity(
    @PrimaryKey val id: String,
    val mealId: String,
    val mealJson: String,
    val restaurantId: String,
    val restaurantName: String,
    val quantity: Int,
    val selectedOptionsJson: String,
    val selectedExtrasJson: String,
    val specialInstructions: String
)

@Entity(tableName = "addresses")
data class AddressEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val label: String,
    val neighborhood: String,
    val avenue: String,
    val landmark: String,
    val latitude: Double?,
    val longitude: Double?,
    val instructions: String,
    val phoneNumber: String,
    val isDefault: Boolean
)

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey val id: String,
    val reference: String,
    val restaurantId: String,
    val restaurantName: String,
    val userId: String,
    val itemsJson: String,
    val subtotalCdf: Long,
    val deliveryFeeCdf: Long,
    val serviceFeeCdf: Long,
    val discountCdf: Long,
    val promoCode: String?,
    val totalCdf: Long,
    val paymentMethodKey: String,
    val paymentStatusKey: String,
    val orderStatusKey: String,
    val deliveryAddressJson: String,
    val contactPhone: String,
    val createdAtEpochMs: Long,
    val statusHistoryJson: String,
    val refundInfo: String?,
    val cancellationReason: String?,
    val scheduledSlotLabel: String? = null,
    val cashTenderedCdf: Long? = null,
    val reviewJson: String? = null
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val compositeKey: String, // "restaurant:<id>" or "meal:<id>"
    val targetId: String,
    val targetType: String, // "restaurant" | "meal"
    val addedAtEpochMs: Long
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val message: String,
    val type: String,
    val orderId: String?,
    val createdAtEpochMs: Long,
    val isRead: Boolean
)
