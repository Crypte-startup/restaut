package com.example

import com.example.data.seed.LikasiCatalogSeed
import com.example.domain.model.OrderStatus
import com.example.util.Formatters
import com.example.util.Validators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CryptyUnitTests {

    @Test
    fun `congo phone normalization and validation supports +243 formats`() {
        assertEquals("+243812345678", Validators.normalizeCongoPhone("+243 81 234 56 78"))
        assertEquals("+243991122334", Validators.normalizeCongoPhone("0991122334"))
        assertEquals("+243850001122", Validators.normalizeCongoPhone("850001122"))

        assertTrue(Validators.isValidCongoPhone("+243812345678"))
        assertFalse(Validators.isValidCongoPhone("+33612345678"))
        assertNotNull(Validators.validateCongoPhoneError("12345"))
        assertNull(Validators.validateCongoPhoneError("+243998877665"))
    }

    @Test
    fun `otp validation requires exactly 6 digits`() {
        assertNull(Validators.validateOtpError("123456"))
        assertNotNull(Validators.validateOtpError("12345"))
        assertNotNull(Validators.validateOtpError("12ab56"))
        assertNotNull(Validators.validateOtpError(""))
    }

    @Test
    fun `likasi address validation works without street numbers`() {
        assertNull(
            Validators.validateLikasiAddressError(
                neighborhood = "Panda",
                avenue = "",
                landmark = "Près du rond-point Panda",
                phone = "+243812345678"
            )
        )
        assertNotNull(
            Validators.validateLikasiAddressError(
                neighborhood = "",
                avenue = "Av. du Stade",
                landmark = "Près du stade",
                phone = "+243812345678"
            )
        )
        assertNotNull(
            Validators.validateLikasiAddressError(
                neighborhood = "Kikula",
                avenue = "",
                landmark = "",
                phone = "+243812345678"
            )
        )
    }

    @Test
    fun `cdf formatting renders clean Congolese Franc amounts`() {
        val formatted = Formatters.formatCdf(18500L)
        assertTrue(formatted.endsWith("CDF"))
        assertTrue(formatted.contains("18") && formatted.contains("500"))
    }

    @Test
    fun `order timeline contains all 8 founder-managed statuses in French`() {
        assertEquals(8, OrderStatus.timelineSteps.size)
        assertEquals("Commande envoyée", OrderStatus.timelineSteps.first().labelFr)
        assertEquals("Livrée", OrderStatus.timelineSteps.last().labelFr)
        assertTrue(OrderStatus.COMMANDE_ENVOYEE.isCancellable)
        assertFalse(OrderStatus.EN_PREPARATION.isCancellable)
    }

    @Test
    fun `likasi catalog seed includes restaurants and meals across categories`() {
        assertTrue(LikasiCatalogSeed.restaurants.size >= 4)
        assertTrue(LikasiCatalogSeed.meals.size >= 10)
        assertTrue(LikasiCatalogSeed.likasiNeighborhoods.contains("Panda"))
        assertTrue(LikasiCatalogSeed.likasiNeighborhoods.contains("Centre-Ville"))
    }

    @Test
    fun `kotlinx serialization matches API snake_case contract for User Restaurant Meal Address and Order`() {
        val json = kotlinx.serialization.json.Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val user = com.example.domain.model.User(
            id = "u1",
            fullName = "Jean-Marc Kabongo",
            phoneNumber = "+243812345678",
            email = "jm@likasi.cd",
            profileImage = null
        )
        val userJson = json.encodeToString(com.example.domain.model.User.serializer(), user)
        assertTrue(userJson.contains("\"full_name\""))
        assertTrue(userJson.contains("\"phone_number\""))
        assertTrue(userJson.contains("\"profile_image\""))
        assertEquals(user, json.decodeFromString(com.example.domain.model.User.serializer(), userJson))

        val restaurant = LikasiCatalogSeed.restaurants.first()
        val restJson = json.encodeToString(com.example.domain.model.Restaurant.serializer(), restaurant)
        assertTrue(restJson.contains("\"opening_hours\""))
        assertTrue(restJson.contains("\"is_open\""))
        assertEquals(restaurant, json.decodeFromString(com.example.domain.model.Restaurant.serializer(), restJson))

        val meal = LikasiCatalogSeed.meals.first()
        val mealJson = json.encodeToString(com.example.domain.model.Meal.serializer(), meal)
        assertTrue(mealJson.contains("\"restaurant_id\""))
        assertTrue(mealJson.contains("\"price\""))
        assertEquals(meal, json.decodeFromString(com.example.domain.model.Meal.serializer(), mealJson))

        val address = com.example.domain.model.Address(
            id = "a1",
            userId = "u1",
            neighborhood = "Panda",
            avenue = "Av. du Stade",
            landmark = "Près du rond-point",
            latitude = -10.9886,
            longitude = 26.7333,
            instructions = "Portail bleu"
        )
        val addrJson = json.encodeToString(com.example.domain.model.Address.serializer(), address)
        assertTrue(addrJson.contains("\"user_id\""))
        assertEquals(address, json.decodeFromString(com.example.domain.model.Address.serializer(), addrJson))

        val order = com.example.domain.model.Order(
            id = "o1",
            reference = "CRY-000001",
            restaurantId = restaurant.id,
            userId = "u1",
            items = listOf(
                com.example.domain.model.OrderItemSnapshot(
                    mealId = meal.id,
                    mealName = meal.name,
                    quantity = 1,
                    unitPriceCdf = meal.price
                )
            ),
            subtotal = 18500L,
            deliveryFee = 3500L,
            total = 22000L,
            paymentMethod = com.example.domain.model.PaymentMethod.MPESA,
            paymentStatus = com.example.domain.model.PaymentStatus.AWAITING_VERIFICATION,
            orderStatus = OrderStatus.EN_ATTENTE_CONFIRMATION,
            deliveryAddress = address,
            createdAt = 1763640000000L
        )
        val orderJson = json.encodeToString(com.example.domain.model.Order.serializer(), order)
        assertTrue(orderJson.contains("\"delivery_fee\""))
        assertTrue(orderJson.contains("\"payment_method\":\"mpesa\""))
        assertTrue(orderJson.contains("\"payment_status\":\"awaiting_verification\""))
        assertTrue(orderJson.contains("\"order_status\":\"en_attente_confirmation\""))
        assertTrue(orderJson.contains("\"delivery_address\""))
        assertTrue(orderJson.contains("\"created_at\""))
        assertEquals(order, json.decodeFromString(com.example.domain.model.Order.serializer(), orderJson))
    }

    @Test
    fun `retrofit instantiates ApiService with KotlinxSerializationConverterFactory`() {
        val service = com.example.data.network.ApiServiceFactory.create("https://api.crypty.cd/v1/")
        assertNotNull(service)
        val factory = com.example.data.network.KotlinxSerializationConverterFactory(
            com.example.data.network.ApiServiceFactory.defaultJson
        )
        assertNotNull(factory)
    }
}
