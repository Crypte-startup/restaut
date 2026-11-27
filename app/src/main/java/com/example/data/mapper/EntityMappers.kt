package com.example.data.mapper

import com.example.BuildConfig
import com.example.data.local.AddressEntity
import com.example.data.local.CartItemEntity
import com.example.data.local.MealEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.OrderEntity
import com.example.data.local.RestaurantEntity
import com.example.data.remote.AddressDto
import com.example.data.remote.BackendConfigDto
import com.example.data.remote.MealDto
import com.example.data.remote.OrderDto
import com.example.data.remote.RestaurantDto
import com.example.data.remote.RestaurantReviewDto
import com.example.data.remote.UserDto
import com.example.data.seed.LikasiDeliveryZones
import com.example.domain.model.Address
import com.example.domain.model.AppNotification
import com.example.domain.model.BackendConfig
import com.example.domain.model.CartItem
import com.example.domain.model.DeliveryZone
import com.example.domain.model.ExtraIngredient
import com.example.domain.model.Meal
import com.example.domain.model.MealOptionChoice
import com.example.domain.model.MealOptionGroup
import com.example.domain.model.Order
import com.example.domain.model.OrderItemSnapshot
import com.example.domain.model.OrderReview
import com.example.domain.model.OrderStatus
import com.example.domain.model.OrderStatusEvent
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PaymentMethodConfig
import com.example.domain.model.PaymentStatus
import com.example.domain.model.Restaurant
import com.example.domain.model.RestaurantReview
import com.example.domain.model.SupportConfig
import com.example.domain.model.User
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object EntityMappers {
    private val json = Json { ignoreUnknownKeys = true }

    fun Restaurant.toEntity() = RestaurantEntity(
        id = id,
        name = name,
        description = description,
        image = image,
        drawableKey = drawableKey,
        address = address,
        openingHours = openingHours,
        isOpen = isOpen,
        rating = rating,
        estimatedDeliveryMinutes = estimatedDeliveryMinutes,
        deliveryFeeCdf = deliveryFeeCdf,
        categoriesJson = json.encodeToString(categories),
        isFeatured = isFeatured
    )

    fun RestaurantEntity.toDomain() = Restaurant(
        id = id,
        name = name,
        description = description,
        image = image,
        drawableKey = drawableKey,
        address = address,
        openingHours = openingHours,
        isOpen = isOpen,
        rating = rating,
        estimatedDeliveryMinutes = estimatedDeliveryMinutes,
        deliveryFeeCdf = deliveryFeeCdf,
        categories = runCatching { json.decodeFromString<List<String>>(categoriesJson) }.getOrDefault(emptyList()),
        isFeatured = isFeatured
    )

    fun RestaurantDto.toDomain() = Restaurant(
        id = id,
        name = name,
        description = description,
        image = image,
        drawableKey = inferDrawableKey(categories.firstOrNull().orEmpty()),
        address = address,
        openingHours = openingHours,
        isOpen = isOpen,
        rating = rating,
        estimatedDeliveryMinutes = estimatedDeliveryMinutes,
        deliveryFeeCdf = deliveryFeeCdf,
        categories = categories,
        isFeatured = isFeatured
    )

    fun Meal.toEntity() = MealEntity(
        id = id,
        restaurantId = restaurantId,
        name = name,
        description = description,
        image = image,
        drawableKey = drawableKey,
        priceCdf = price,
        category = category,
        available = available,
        isPopular = isPopular,
        optionsJson = json.encodeToString(options),
        extrasJson = json.encodeToString(extras)
    )

    fun MealEntity.toDomain() = Meal(
        id = id,
        restaurantId = restaurantId,
        name = name,
        description = description,
        image = image,
        price = priceCdf,
        category = category,
        available = available,
        drawableKey = drawableKey,
        isPopular = isPopular,
        options = runCatching { json.decodeFromString<List<MealOptionGroup>>(optionsJson) }.getOrDefault(emptyList()),
        extras = runCatching { json.decodeFromString<List<ExtraIngredient>>(extrasJson) }.getOrDefault(emptyList())
    )

    fun MealDto.toDomain() = Meal(
        id = id,
        restaurantId = restaurantId,
        name = name,
        description = description,
        image = image,
        price = priceCdf,
        category = category,
        available = available,
        drawableKey = inferDrawableKey(category),
        isPopular = isPopular,
        options = options.map { grp ->
            MealOptionGroup(
                id = grp.id,
                name = grp.name,
                required = grp.required,
                choices = grp.choices.map { MealOptionChoice(it.id, it.label, it.priceDeltaCdf, it.available) }
            )
        },
        extras = extras.map { ExtraIngredient(it.id, it.name, it.priceCdf, it.available) }
    )

    fun CartItem.toEntity() = CartItemEntity(
        id = id,
        mealId = meal.id,
        mealJson = json.encodeToString(meal),
        restaurantId = restaurantId,
        restaurantName = restaurantName,
        quantity = quantity,
        selectedOptionsJson = json.encodeToString(selectedOptions),
        selectedExtrasJson = json.encodeToString(selectedExtras),
        specialInstructions = specialInstructions
    )

    fun CartItemEntity.toDomain(): CartItem? {
        val decodedMeal = runCatching { json.decodeFromString<Meal>(mealJson) }.getOrNull() ?: return null
        val options = runCatching {
            json.decodeFromString<Map<String, MealOptionChoice>>(selectedOptionsJson)
        }.getOrDefault(emptyMap())
        val extras = runCatching {
            json.decodeFromString<List<ExtraIngredient>>(selectedExtrasJson)
        }.getOrDefault(emptyList())
        return CartItem(
            id = id,
            meal = decodedMeal,
            restaurantId = restaurantId,
            restaurantName = restaurantName,
            quantity = quantity,
            selectedOptions = options,
            selectedExtras = extras,
            specialInstructions = specialInstructions
        )
    }

    fun Address.toEntity() = AddressEntity(
        id = id,
        userId = userId,
        label = label,
        neighborhood = neighborhood,
        avenue = avenue,
        landmark = landmark,
        latitude = latitude,
        longitude = longitude,
        instructions = instructions,
        phoneNumber = phoneNumber,
        isDefault = isDefault
    )

    fun AddressEntity.toDomain() = Address(
        id = id,
        userId = userId,
        label = label,
        neighborhood = neighborhood,
        avenue = avenue,
        landmark = landmark,
        latitude = latitude,
        longitude = longitude,
        instructions = instructions,
        phoneNumber = phoneNumber,
        isDefault = isDefault
    )

    fun AddressDto.toDomain(fallbackUserId: String) = Address(
        id = id ?: "",
        userId = userId ?: fallbackUserId,
        label = label,
        neighborhood = neighborhood,
        avenue = avenue,
        landmark = landmark,
        latitude = latitude,
        longitude = longitude,
        instructions = instructions,
        phoneNumber = phoneNumber,
        isDefault = isDefault
    )

    fun Address.toDto() = AddressDto(
        id = id.takeIf { it.isNotBlank() },
        userId = userId,
        label = label,
        neighborhood = neighborhood,
        avenue = avenue,
        landmark = landmark,
        latitude = latitude,
        longitude = longitude,
        instructions = instructions,
        phoneNumber = phoneNumber,
        isDefault = isDefault
    )

    fun Order.toEntity() = OrderEntity(
        id = id,
        reference = reference,
        restaurantId = restaurantId,
        restaurantName = restaurantName,
        userId = userId,
        itemsJson = json.encodeToString(items),
        subtotalCdf = subtotalCdf,
        deliveryFeeCdf = deliveryFeeCdf,
        serviceFeeCdf = serviceFeeCdf,
        discountCdf = discountCdf,
        promoCode = promoCode,
        totalCdf = totalCdf,
        paymentMethodKey = paymentMethod.apiKey,
        paymentStatusKey = paymentStatus.apiKey,
        orderStatusKey = orderStatus.apiKey,
        deliveryAddressJson = json.encodeToString(deliveryAddress),
        contactPhone = contactPhone,
        createdAtEpochMs = createdAtEpochMs,
        statusHistoryJson = json.encodeToString(statusHistory),
        refundInfo = refundInfo,
        cancellationReason = cancellationReason,
        scheduledSlotLabel = scheduledSlotLabel,
        cashTenderedCdf = cashTenderedCdf,
        reviewJson = review?.let { json.encodeToString(it) }
    )

    fun OrderEntity.toDomain(): Order {
        val decodedItems = runCatching {
            json.decodeFromString<List<OrderItemSnapshot>>(itemsJson)
        }.getOrDefault(emptyList())
        val decodedAddress = runCatching {
            json.decodeFromString<Address>(deliveryAddressJson)
        }.getOrElse {
            Address(id = "", userId = userId, neighborhood = "Likasi", landmark = "")
        }
        val history = runCatching {
            json.decodeFromString<List<OrderStatusEvent>>(statusHistoryJson)
        }.getOrDefault(emptyList())
        val decodedReview = reviewJson?.let { raw ->
            runCatching { json.decodeFromString<OrderReview>(raw) }.getOrNull()
        }
        return Order(
            id = id,
            reference = reference,
            restaurantId = restaurantId,
            userId = userId,
            items = decodedItems,
            subtotal = subtotalCdf,
            deliveryFee = deliveryFeeCdf,
            total = totalCdf,
            paymentMethod = PaymentMethod.fromApiKey(paymentMethodKey),
            paymentStatus = PaymentStatus.fromApiKey(paymentStatusKey),
            orderStatus = OrderStatus.fromApiKey(orderStatusKey),
            deliveryAddress = decodedAddress,
            createdAt = createdAtEpochMs,
            restaurantName = restaurantName,
            serviceFeeCdf = serviceFeeCdf,
            discountCdf = discountCdf,
            promoCode = promoCode,
            contactPhone = contactPhone,
            statusHistory = history,
            refundInfo = refundInfo,
            cancellationReason = cancellationReason,
            scheduledSlotLabel = scheduledSlotLabel,
            cashTenderedCdf = cashTenderedCdf,
            review = decodedReview
        )
    }

    fun OrderDto.toDomain() = Order(
        id = id,
        reference = reference,
        restaurantId = restaurantId,
        userId = userId,
        items = items.map { item ->
            OrderItemSnapshot(
                mealId = item.mealId,
                mealName = item.mealName,
                quantity = item.quantity,
                unitPriceCdf = item.unitPriceCdf,
                optionsSummary = item.optionsSummary,
                specialInstructions = item.specialInstructions,
                selectedOptions = item.selectedOptions.mapValues { (_, c) ->
                    MealOptionChoice(c.id, c.label, c.priceDeltaCdf, c.available)
                },
                selectedExtras = item.selectedExtras.map { ext ->
                    ExtraIngredient(ext.id, ext.name, ext.priceCdf, ext.available)
                }
            )
        },
        subtotal = subtotalCdf,
        deliveryFee = deliveryFeeCdf,
        total = totalCdf,
        paymentMethod = PaymentMethod.fromApiKey(paymentMethod),
        paymentStatus = PaymentStatus.fromApiKey(paymentStatus),
        orderStatus = OrderStatus.fromApiKey(orderStatus),
        deliveryAddress = deliveryAddress.toDomain(userId),
        createdAt = createdAtEpochMs,
        restaurantName = restaurantName,
        serviceFeeCdf = serviceFeeCdf,
        discountCdf = discountCdf,
        promoCode = promoCode,
        contactPhone = contactPhone,
        statusHistory = statusHistory.map {
            OrderStatusEvent(it.status, it.timestampEpochMs, it.note)
        },
        refundInfo = refundInfo,
        cancellationReason = cancellationReason,
        scheduledSlotLabel = scheduledSlotLabel,
        cashTenderedCdf = cashTenderedCdf,
        review = review?.let {
            OrderReview(
                restaurantRating = it.restaurantRating,
                deliveryRating = it.deliveryRating,
                comment = it.comment,
                submittedAtEpochMs = it.submittedAtEpochMs
            )
        }
    )

    fun UserDto.toDomain() = User(
        id = id,
        fullName = fullName,
        phoneNumber = phoneNumber,
        email = email,
        profileImage = profileImage
    )

    fun RestaurantReviewDto.toDomain(fallbackRestaurantId: String) = RestaurantReview(
        id = id,
        orderId = orderId,
        restaurantId = restaurantId.ifBlank { fallbackRestaurantId },
        authorName = authorName.ifBlank { "Client CRYPTY" },
        restaurantRating = restaurantRating.coerceIn(1, 5),
        deliveryRating = deliveryRating.coerceIn(1, 5),
        comment = comment,
        submittedAtEpochMs = submittedAtEpochMs
    )

    fun BackendConfigDto.toDomain() = BackendConfig(
        paymentMethods = paymentMethods.map {
            PaymentMethodConfig(
                method = PaymentMethod.fromApiKey(it.method),
                enabled = it.enabled,
                disabledReason = it.disabledReason
            )
        },
        serviceFeeCdf = serviceFeeCdf,
        support = SupportConfig(
            phoneNumber = support.phoneNumber.ifBlank { BuildConfig.SUPPORT_PHONE },
            whatsappNumber = support.whatsappNumber.ifBlank { BuildConfig.SUPPORT_WHATSAPP },
            supportHours = support.supportHours,
            supportEmail = support.supportEmail
        ),
        activePromoBannerTitle = promoBannerTitle.ifBlank { "Saveurs de Likasi livrées chaudes" },
        activePromoBannerSubtitle = promoBannerSubtitle.ifBlank {
            "Livraison directe et suivie personnellement par l'équipe CRYPTY."
        },
        deliveryZones = if (deliveryZones.isNotEmpty()) {
            deliveryZones.map {
                DeliveryZone(
                    neighborhood = it.neighborhood,
                    feeCdf = it.feeCdf,
                    estimatedMinutes = it.estimatedMinutes,
                    isAvailable = it.isAvailable,
                    closureReason = it.closureReason
                )
            }
        } else {
            LikasiDeliveryZones.defaultZones
        }
    )

    fun NotificationEntity.toDomain() = AppNotification(
        id = id,
        title = title,
        message = message,
        type = type,
        orderId = orderId,
        createdAtEpochMs = createdAtEpochMs,
        isRead = isRead
    )

    fun AppNotification.toEntity() = NotificationEntity(
        id = id,
        title = title,
        message = message,
        type = type,
        orderId = orderId,
        createdAtEpochMs = createdAtEpochMs,
        isRead = isRead
    )

    private fun inferDrawableKey(category: String): String = when {
        category.contains("Burger", ignoreCase = true) ||
            category.contains("Sandwich", ignoreCase = true) ||
            category.contains("Pizza", ignoreCase = true) -> "burger"
        category.contains("Poisson", ignoreCase = true) -> "tilapia"
        else -> "poulet"
    }
}
