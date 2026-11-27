package com.example.data.remote

import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface CryptyApiService {
    @GET("config")
    suspend fun getPublicConfig(): BackendConfigDto

    // Authentication (+243 OTP + JWT)
    @POST("auth/otp/request")
    suspend fun requestOtp(@Body request: OtpRequestDto): OtpRequestResponseDto

    @POST("auth/otp/verify")
    suspend fun verifyOtp(@Body request: OtpVerifyDto): AuthResponseDto

    @POST("auth/logout")
    suspend fun logout()

    @GET("users/me")
    suspend fun getCurrentUser(): UserDto

    @PUT("users/me")
    suspend fun updateProfile(@Body request: UpdateProfileDto): UserDto

    @Multipart
    @POST("users/me/avatar")
    suspend fun uploadProfileAvatar(@Part avatar: MultipartBody.Part): AvatarUploadResponseDto

    @DELETE("users/me")
    suspend fun deleteAccount()

    // Catalog
    @GET("restaurants")
    suspend fun getRestaurants(
        @Query("q") query: String? = null,
        @Query("category") category: String? = null
    ): List<RestaurantDto>

    @GET("restaurants/{id}")
    suspend fun getRestaurantById(@Path("id") id: String): RestaurantDto

    @GET("restaurants/{id}/meals")
    suspend fun getRestaurantMeals(@Path("id") id: String): List<MealDto>

    @GET("restaurants/{id}/reviews")
    suspend fun getRestaurantReviews(@Path("id") id: String): List<RestaurantReviewDto>

    @GET("meals/popular")
    suspend fun getPopularMeals(): List<MealDto>

    // Cart Revalidation
    @POST("cart/validate")
    suspend fun validateCart(@Body request: CartValidateRequestDto): CartValidateResponseDto

    // Addresses
    @GET("addresses")
    suspend fun getAddresses(): List<AddressDto>

    @POST("addresses")
    suspend fun createAddress(@Body address: AddressDto): AddressDto

    @PUT("addresses/{id}")
    suspend fun updateAddress(@Path("id") id: String, @Body address: AddressDto): AddressDto

    @DELETE("addresses/{id}")
    suspend fun deleteAddress(@Path("id") id: String)

    // Orders & Payments
    @POST("orders")
    suspend fun createOrder(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: CreateOrderRequestDto
    ): OrderDto

    @GET("orders")
    suspend fun getOrders(): List<OrderDto>

    @GET("orders/{id}")
    suspend fun getOrderById(@Path("id") orderId: String): OrderDto

    @POST("orders/{id}/cancel")
    suspend fun cancelOrder(
        @Path("id") orderId: String,
        @Body reason: Map<String, String>
    ): OrderDto

    @POST("orders/{id}/review")
    suspend fun submitOrderReview(
        @Path("id") orderId: String,
        @Body review: OrderReviewRequestDto
    ): OrderDto

    @POST("payments/mobile-money/initiate")
    suspend fun initiateMobileMoneyPayment(@Body request: MobileMoneyInitiateDto): PaymentVerificationDto

    @GET("payments/{transactionId}/status")
    suspend fun verifyPaymentStatus(@Path("transactionId") transactionId: String): PaymentVerificationDto

    // Notifications & Support
    @POST("notifications/fcm-token")
    suspend fun registerFcmToken(@Body token: FcmTokenDto)

    @POST("support/tickets")
    suspend fun submitSupportTicket(@Body ticket: SupportTicketDto)

    // Loyalty & Referral
    @GET("users/me/loyalty")
    suspend fun getLoyaltyStatus(): LoyaltyStatusDto

    @POST("users/me/referral")
    suspend fun applyReferralCode(@Body request: LoyaltyReferralRequestDto): LoyaltyStatusDto
}
