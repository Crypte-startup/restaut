package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OtpRequestDto(
    @Json(name = "phone_number") val phoneNumber: String,
    @Json(name = "purpose") val purpose: String // "login" | "register"
)

@JsonClass(generateAdapter = true)
data class OtpRequestResponseDto(
    @Json(name = "request_id") val requestId: String,
    @Json(name = "expires_in_seconds") val expiresInSeconds: Int,
    @Json(name = "channel") val channel: String = "sms"
)

@JsonClass(generateAdapter = true)
data class OtpVerifyDto(
    @Json(name = "phone_number") val phoneNumber: String,
    @Json(name = "otp_code") val otpCode: String,
    @Json(name = "request_id") val requestId: String,
    @Json(name = "full_name") val fullName: String? = null,
    @Json(name = "email") val email: String? = null
)

@JsonClass(generateAdapter = true)
data class AuthResponseDto(
    @Json(name = "access_token") val accessToken: String,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    @Json(name = "token_type") val tokenType: String = "bearer",
    @Json(name = "is_new_user") val isNewUser: Boolean = false,
    @Json(name = "user") val user: UserDto
)

@JsonClass(generateAdapter = true)
data class UserDto(
    @Json(name = "id") val id: String,
    @Json(name = "full_name") val fullName: String,
    @Json(name = "phone_number") val phoneNumber: String,
    @Json(name = "email") val email: String = "",
    @Json(name = "profile_image") val profileImage: String? = null
)

@JsonClass(generateAdapter = true)
data class UpdateProfileDto(
    @Json(name = "full_name") val fullName: String,
    @Json(name = "email") val email: String,
    @Json(name = "profile_image") val profileImage: String? = null
)

@JsonClass(generateAdapter = true)
data class AvatarUploadResponseDto(
    @Json(name = "profile_image") val profileImage: String,
    @Json(name = "user") val user: UserDto? = null
)

@JsonClass(generateAdapter = true)
data class RestaurantDto(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "description") val description: String,
    @Json(name = "image") val image: String,
    @Json(name = "address") val address: String,
    @Json(name = "opening_hours") val openingHours: String,
    @Json(name = "is_open") val isOpen: Boolean,
    @Json(name = "rating") val rating: Double? = null,
    @Json(name = "estimated_delivery_minutes") val estimatedDeliveryMinutes: String? = null,
    @Json(name = "delivery_fee_cdf") val deliveryFeeCdf: Long = 3500L,
    @Json(name = "categories") val categories: List<String> = emptyList(),
    @Json(name = "is_featured") val isFeatured: Boolean = false
)

@JsonClass(generateAdapter = true)
data class MealOptionChoiceDto(
    @Json(name = "id") val id: String,
    @Json(name = "label") val label: String,
    @Json(name = "price_delta_cdf") val priceDeltaCdf: Long = 0L,
    @Json(name = "available") val available: Boolean = true
)

@JsonClass(generateAdapter = true)
data class MealOptionGroupDto(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "required") val required: Boolean = false,
    @Json(name = "choices") val choices: List<MealOptionChoiceDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ExtraIngredientDto(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "price_cdf") val priceCdf: Long,
    @Json(name = "available") val available: Boolean = true
)

@JsonClass(generateAdapter = true)
data class MealDto(
    @Json(name = "id") val id: String,
    @Json(name = "restaurant_id") val restaurantId: String,
    @Json(name = "name") val name: String,
    @Json(name = "description") val description: String,
    @Json(name = "image") val image: String,
    @Json(name = "price_cdf") val priceCdf: Long,
    @Json(name = "category") val category: String,
    @Json(name = "available") val available: Boolean = true,
    @Json(name = "is_popular") val isPopular: Boolean = false,
    @Json(name = "options") val options: List<MealOptionGroupDto> = emptyList(),
    @Json(name = "extras") val extras: List<ExtraIngredientDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AddressDto(
    @Json(name = "id") val id: String? = null,
    @Json(name = "user_id") val userId: String? = null,
    @Json(name = "label") val label: String = "Maison",
    @Json(name = "neighborhood") val neighborhood: String,
    @Json(name = "avenue") val avenue: String = "",
    @Json(name = "landmark") val landmark: String,
    @Json(name = "latitude") val latitude: Double? = null,
    @Json(name = "longitude") val longitude: Double? = null,
    @Json(name = "instructions") val instructions: String = "",
    @Json(name = "phone_number") val phoneNumber: String = "",
    @Json(name = "is_default") val isDefault: Boolean = false
)

@JsonClass(generateAdapter = true)
data class CartValidationItemDto(
    @Json(name = "meal_id") val mealId: String,
    @Json(name = "quantity") val quantity: Int,
    @Json(name = "option_choice_ids") val optionChoiceIds: List<String> = emptyList(),
    @Json(name = "extra_ids") val extraIds: List<String> = emptyList(),
    @Json(name = "special_instructions") val specialInstructions: String = ""
)

@JsonClass(generateAdapter = true)
data class CartValidateRequestDto(
    @Json(name = "restaurant_id") val restaurantId: String,
    @Json(name = "items") val items: List<CartValidationItemDto>,
    @Json(name = "promo_code") val promoCode: String? = null,
    @Json(name = "delivery_neighborhood") val deliveryNeighborhood: String? = null,
    @Json(name = "redeem_loyalty_points") val redeemLoyaltyPoints: Boolean = false,
    @Json(name = "referral_code") val referralCode: String? = null
)

@JsonClass(generateAdapter = true)
data class CartValidateResponseDto(
    @Json(name = "valid") val valid: Boolean,
    @Json(name = "subtotal_cdf") val subtotalCdf: Long,
    @Json(name = "delivery_fee_cdf") val deliveryFeeCdf: Long,
    @Json(name = "service_fee_cdf") val serviceFeeCdf: Long,
    @Json(name = "discount_cdf") val discountCdf: Long,
    @Json(name = "total_cdf") val totalCdf: Long,
    @Json(name = "unavailable_meal_ids") val unavailableMealIds: List<String> = emptyList(),
    @Json(name = "promo_message") val promoMessage: String? = null,
    @Json(name = "zone_closed") val zoneClosed: Boolean = false,
    @Json(name = "zone_message") val zoneMessage: String? = null,
    @Json(name = "loyalty_discount_cdf") val loyaltyDiscountCdf: Long = 0L
)

@JsonClass(generateAdapter = true)
data class CreateOrderRequestDto(
    @Json(name = "restaurant_id") val restaurantId: String,
    @Json(name = "address_id") val addressId: String,
    @Json(name = "contact_phone") val contactPhone: String,
    @Json(name = "payment_method") val paymentMethod: String,
    @Json(name = "promo_code") val promoCode: String? = null,
    @Json(name = "items") val items: List<CartValidationItemDto>,
    @Json(name = "scheduled_slot_label") val scheduledSlotLabel: String? = null,
    @Json(name = "cash_tendered_cdf") val cashTenderedCdf: Long? = null,
    @Json(name = "delivery_instructions") val deliveryInstructions: String? = null,
    @Json(name = "redeem_loyalty_points") val redeemLoyaltyPoints: Boolean = false,
    @Json(name = "referral_code") val referralCode: String? = null
)

@JsonClass(generateAdapter = true)
data class OrderItemDto(
    @Json(name = "meal_id") val mealId: String,
    @Json(name = "meal_name") val mealName: String,
    @Json(name = "quantity") val quantity: Int,
    @Json(name = "unit_price_cdf") val unitPriceCdf: Long,
    @Json(name = "options_summary") val optionsSummary: String = "",
    @Json(name = "special_instructions") val specialInstructions: String = "",
    @Json(name = "selected_options") val selectedOptions: Map<String, MealOptionChoiceDto> = emptyMap(),
    @Json(name = "selected_extras") val selectedExtras: List<ExtraIngredientDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OrderStatusEventDto(
    @Json(name = "status") val status: String,
    @Json(name = "timestamp_epoch_ms") val timestampEpochMs: Long,
    @Json(name = "note") val note: String = ""
)

@JsonClass(generateAdapter = true)
data class OrderReviewDto(
    @Json(name = "restaurant_rating") val restaurantRating: Int,
    @Json(name = "delivery_rating") val deliveryRating: Int,
    @Json(name = "comment") val comment: String = "",
    @Json(name = "submitted_at_epoch_ms") val submittedAtEpochMs: Long
)

@JsonClass(generateAdapter = true)
data class OrderReviewRequestDto(
    @Json(name = "restaurant_rating") val restaurantRating: Int,
    @Json(name = "delivery_rating") val deliveryRating: Int,
    @Json(name = "comment") val comment: String = ""
)

@JsonClass(generateAdapter = true)
data class OrderDto(
    @Json(name = "id") val id: String,
    @Json(name = "reference") val reference: String,
    @Json(name = "restaurant_id") val restaurantId: String,
    @Json(name = "restaurant_name") val restaurantName: String,
    @Json(name = "user_id") val userId: String,
    @Json(name = "items") val items: List<OrderItemDto>,
    @Json(name = "subtotal_cdf") val subtotalCdf: Long,
    @Json(name = "delivery_fee_cdf") val deliveryFeeCdf: Long,
    @Json(name = "service_fee_cdf") val serviceFeeCdf: Long = 0L,
    @Json(name = "discount_cdf") val discountCdf: Long = 0L,
    @Json(name = "promo_code") val promoCode: String? = null,
    @Json(name = "total_cdf") val totalCdf: Long,
    @Json(name = "payment_method") val paymentMethod: String,
    @Json(name = "payment_status") val paymentStatus: String,
    @Json(name = "order_status") val orderStatus: String,
    @Json(name = "delivery_address") val deliveryAddress: AddressDto,
    @Json(name = "contact_phone") val contactPhone: String,
    @Json(name = "created_at_epoch_ms") val createdAtEpochMs: Long,
    @Json(name = "status_history") val statusHistory: List<OrderStatusEventDto> = emptyList(),
    @Json(name = "refund_info") val refundInfo: String? = null,
    @Json(name = "cancellation_reason") val cancellationReason: String? = null,
    @Json(name = "scheduled_slot_label") val scheduledSlotLabel: String? = null,
    @Json(name = "cash_tendered_cdf") val cashTenderedCdf: Long? = null,
    @Json(name = "review") val review: OrderReviewDto? = null
)

@JsonClass(generateAdapter = true)
data class DeliveryZoneDto(
    @Json(name = "neighborhood") val neighborhood: String,
    @Json(name = "fee_cdf") val feeCdf: Long,
    @Json(name = "estimated_minutes") val estimatedMinutes: String = "25 - 40 min",
    @Json(name = "is_available") val isAvailable: Boolean = true,
    @Json(name = "closure_reason") val closureReason: String? = null
)

@JsonClass(generateAdapter = true)
data class PaymentMethodConfigDto(
    @Json(name = "method") val method: String,
    @Json(name = "enabled") val enabled: Boolean,
    @Json(name = "disabled_reason") val disabledReason: String? = null
)

@JsonClass(generateAdapter = true)
data class SupportConfigDto(
    @Json(name = "phone_number") val phoneNumber: String = "",
    @Json(name = "whatsapp_number") val whatsappNumber: String = "",
    @Json(name = "support_hours") val supportHours: String = "08h00 - 22h00 (Likasi)",
    @Json(name = "support_email") val supportEmail: String = ""
)

@JsonClass(generateAdapter = true)
data class BackendConfigDto(
    @Json(name = "payment_methods") val paymentMethods: List<PaymentMethodConfigDto>,
    @Json(name = "service_fee_cdf") val serviceFeeCdf: Long = 500L,
    @Json(name = "support") val support: SupportConfigDto,
    @Json(name = "promo_banner_title") val promoBannerTitle: String = "",
    @Json(name = "promo_banner_subtitle") val promoBannerSubtitle: String = "",
    @Json(name = "delivery_zones") val deliveryZones: List<DeliveryZoneDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MobileMoneyInitiateDto(
    @Json(name = "order_id") val orderId: String,
    @Json(name = "provider") val provider: String,
    @Json(name = "payer_phone") val payerPhone: String
)

@JsonClass(generateAdapter = true)
data class PaymentVerificationDto(
    @Json(name = "transaction_id") val transactionId: String,
    @Json(name = "order_id") val orderId: String,
    @Json(name = "payment_status") val paymentStatus: String,
    @Json(name = "message") val message: String
)

@JsonClass(generateAdapter = true)
data class SupportTicketDto(
    @Json(name = "order_id") val orderId: String? = null,
    @Json(name = "subject") val subject: String,
    @Json(name = "description") val description: String
)

@JsonClass(generateAdapter = true)
data class FcmTokenDto(
    @Json(name = "token") val token: String,
    @Json(name = "platform") val platform: String = "android"
)

@JsonClass(generateAdapter = true)
data class RestaurantReviewDto(
    @Json(name = "id") val id: String,
    @Json(name = "order_id") val orderId: String = "",
    @Json(name = "restaurant_id") val restaurantId: String = "",
    @Json(name = "author_name") val authorName: String = "Client CRYPTY",
    @Json(name = "restaurant_rating") val restaurantRating: Int,
    @Json(name = "delivery_rating") val deliveryRating: Int = 5,
    @Json(name = "comment") val comment: String = "",
    @Json(name = "submitted_at_epoch_ms") val submittedAtEpochMs: Long
)

@JsonClass(generateAdapter = true)
data class LoyaltyReferralRequestDto(
    @Json(name = "referral_code") val referralCode: String
)

@JsonClass(generateAdapter = true)
data class LoyaltyStatusDto(
    @Json(name = "points_balance") val pointsBalance: Int = 0,
    @Json(name = "referral_code") val referralCode: String = "",
    @Json(name = "applied_referral_code") val appliedReferralCode: String? = null,
    @Json(name = "referral_discount_available_cdf") val referralDiscountAvailableCdf: Long = 0L
)
