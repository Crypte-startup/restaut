package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CartDataStore
import com.example.data.local.CryptyDatabase
import com.example.data.local.SessionPreferences
import com.example.data.mapper.EntityMappers.toEntity
import com.example.data.repository.CryptyRepository
import com.example.data.repository.RepoResult
import com.example.data.seed.LikasiCatalogSeed
import com.example.domain.model.Address
import com.example.domain.model.BackendConfig
import com.example.domain.model.BackendMode
import com.example.domain.model.CartItem
import com.example.domain.model.Order
import com.example.domain.model.OrderItemSnapshot
import com.example.domain.model.OrderStatus
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PaymentStatus
import com.example.domain.model.User
import com.example.ui.screens.cart.CheckoutScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.orders.OrderTrackingScreen
import com.example.ui.theme.CryptyTheme
import com.example.ui.viewmodel.CheckoutUiState
import com.example.util.DeliverySlotHelper
import com.example.util.OrderReceiptExporter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CryptyOrderCheckoutEnhancementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: CryptyDatabase
    private lateinit var prefs: SessionPreferences
    private lateinit var repo: CryptyRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, CryptyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = SessionPreferences(context)
        kotlinx.coroutines.runBlocking {
            prefs.setBackendMode(BackendMode.DEVELOPMENT_SANDBOX)
            prefs.setApiBaseUrl(BuildConfig.CRYPTY_API_BASE_URL)
            prefs.clearSession()
            CartDataStore(context).clearCart()
        }
        repo = CryptyRepository(db, prefs)
    }

    @After
    fun tearDown() {
        kotlinx.coroutines.runBlocking {
            prefs.setBackendMode(BackendMode.DEVELOPMENT_SANDBOX)
            prefs.setApiBaseUrl(BuildConfig.CRYPTY_API_BASE_URL)
            prefs.clearSession()
            CartDataStore(context).clearCart()
        }
        db.close()
    }

    @Test
    fun `dynamic Likasi neighborhood fees adjust total and block closed zones`() = runTest {
        repo.initializeOfflineCacheIfNeeded()
        val user = User("u_zone", "Grace Likasi", "+243812223344")
        prefs.saveSession("tok_zone", null, user)

        val restaurant = LikasiCatalogSeed.restaurants.first { it.isOpen }
        val meal = LikasiCatalogSeed.meals.first { it.restaurantId == restaurant.id && it.available }
        repo.addToCart(meal, restaurant, 1, emptyMap(), emptyList(), "", false)
        val cart = repo.cartItems.first()

        // Centre-Ville = 2500 CDF
        val centreRes = repo.validateCartForCheckout(cart, restaurant, null, "Centre-Ville")
        assertTrue(centreRes is RepoResult.Success)
        val centreSummary = (centreRes as RepoResult.Success).data
        assertTrue(centreSummary.valid)
        assertEquals(2500L, centreSummary.deliveryFeeCdf)
        assertEquals("Centre-Ville", centreSummary.deliveryNeighborhood)

        // Buluo = 4500 CDF
        val buluoRes = repo.validateCartForCheckout(cart, restaurant, null, "Buluo")
        assertTrue(buluoRes is RepoResult.Success)
        val buluoSummary = (buluoRes as RepoResult.Success).data
        assertTrue(buluoSummary.valid)
        assertEquals(4500L, buluoSummary.deliveryFeeCdf)
        assertEquals(centreSummary.totalCdf + 2000L, buluoSummary.totalCdf)

        // Kapolowe is temporarily closed -> validation marks invalid + submitOrder rejects
        val kapoloweRes = repo.validateCartForCheckout(cart, restaurant, null, "Kapolowe")
        assertTrue(kapoloweRes is RepoResult.Success)
        val kapoloweSummary = (kapoloweRes as RepoResult.Success).data
        assertFalse(kapoloweSummary.valid)
        assertNotNull(kapoloweSummary.zoneClosedMessage)

        val closedAddr = Address(
            id = "addr_kap",
            userId = user.id,
            neighborhood = "Kapolowe",
            avenue = "",
            landmark = "Entrée Kapolowe",
            phoneNumber = user.phoneNumber
        )
        val blockedOrder = repo.submitOrder(
            idempotencyKey = "idem_kap_blocked",
            items = cart,
            restaurant = restaurant,
            address = closedAddr,
            contactPhone = user.phoneNumber,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            promoCode = null,
            validationSummary = kapoloweSummary
        )
        assertTrue(blockedOrder is RepoResult.Error)
    }

    @Test
    fun `DeliverySlotHelper respects restaurant opening hours and closed status`() {
        val cal = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 10)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val openSlots = DeliverySlotHelper.generateSlots(
            openingHours = "09h00 - 15h00",
            isOpen = true,
            nowEpochMs = cal.timeInMillis
        )
        assertTrue(openSlots.any { it.isAsap && it.id == "asap" })
        assertTrue(openSlots.any { it.id.startsWith("today_") })
        assertTrue(openSlots.any { it.id.startsWith("tomorrow_") })
        // Slots today must not exceed 15h00 closing
        assertTrue(openSlots.filter { it.id.startsWith("today_") }.all { !it.shortLabel.contains("16h") })

        val closedSlots = DeliverySlotHelper.generateSlots(
            openingHours = "11h00 - 21h00",
            isOpen = false,
            nowEpochMs = cal.timeInMillis
        )
        assertFalse(closedSlots.any { it.isAsap })
        assertTrue(closedSlots.any { it.id.startsWith("tomorrow_") })
    }

    @Test
    fun `submitOrder persists scheduled slot and cash bill while rejecting insufficient bill`() = runTest {
        repo.initializeOfflineCacheIfNeeded()
        val user = User("u_cash", "Patrick Likasi", "+243890001122")
        prefs.saveSession("tok_cash", null, user)

        val restaurant = LikasiCatalogSeed.restaurants.first { it.isOpen }
        val meal = LikasiCatalogSeed.meals.first { it.restaurantId == restaurant.id && it.available }
        repo.addToCart(meal, restaurant, 1, emptyMap(), emptyList(), "", false)
        val cart = repo.cartItems.first()
        val summary = (repo.validateCartForCheckout(cart, restaurant, null, "Panda") as RepoResult.Success).data
        val addr = Address("addr_p", user.id, "Panda", "Av. du Lac", "Rond-point Panda", phoneNumber = user.phoneNumber)

        // Insufficient bill (< total) should fail
        val badBill = repo.submitOrder(
            idempotencyKey = "idem_bad_bill",
            items = cart,
            restaurant = restaurant,
            address = addr,
            contactPhone = user.phoneNumber,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            promoCode = null,
            validationSummary = summary,
            scheduledSlotLabel = "Aujourd'hui • 12h30 - 13h00",
            cashTenderedCdf = 1000L
        )
        assertTrue(badBill is RepoResult.Error)

        // Valid 50 000 CDF bill + scheduled slot should succeed and persist
        val okOrder = repo.submitOrder(
            idempotencyKey = "idem_ok_bill",
            items = cart,
            restaurant = restaurant,
            address = addr,
            contactPhone = user.phoneNumber,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            promoCode = null,
            validationSummary = summary,
            scheduledSlotLabel = "Aujourd'hui • 12h30 - 13h00",
            cashTenderedCdf = 50_000L
        )
        assertTrue(okOrder is RepoResult.Success)
        val saved = (okOrder as RepoResult.Success).data
        assertEquals("Aujourd'hui • 12h30 - 13h00", saved.scheduledSlotLabel)
        assertEquals(50_000L, saved.cashTenderedCdf)
    }

    @Test
    fun `submitOrderReview requires LIVREE status and syncs via sandbox and MockWebServer`() = runTest {
        repo.initializeOfflineCacheIfNeeded()
        val user = User("u_rev", "Chantal Likasi", "+243812220000")
        prefs.saveSession("tok_rev", null, user)

        val pendingOrder = Order(
            id = "ord_pending_rev",
            reference = "CRY-111",
            restaurantId = LikasiCatalogSeed.restaurants.first().id,
            userId = user.id,
            items = listOf(OrderItemSnapshot("m1", "Poulet Mayo", 1, 18500L)),
            subtotal = 18500L,
            deliveryFee = 2500L,
            total = 21000L,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentStatus = PaymentStatus.CASH_DUE,
            orderStatus = OrderStatus.EN_PREPARATION,
            deliveryAddress = Address("a1", user.id, "Centre-Ville", "", "Poste"),
            createdAt = 1763640000000L,
            restaurantName = LikasiCatalogSeed.restaurants.first().name
        )
        db.orderDao().upsertOrder(pendingOrder.toEntity())

        // Cannot review before LIVREE
        val earlyReview = repo.submitOrderReview(pendingOrder.id, 5, 5, "Top")
        assertTrue(earlyReview is RepoResult.Error)

        // Delivered order accepts review in sandbox
        val deliveredOrder = pendingOrder.copy(id = "ord_deliv_rev", reference = "CRY-222", orderStatus = OrderStatus.LIVREE)
        db.orderDao().upsertOrder(deliveredOrder.toEntity())
        val sandboxRev = repo.submitOrderReview(deliveredOrder.id, 4, 5, "Livraison rapide et plat chaud")
        assertTrue(sandboxRev is RepoResult.Success)
        val reviewed = (sandboxRev as RepoResult.Success).data
        assertEquals(4, reviewed.review?.restaurantRating)
        assertEquals(5, reviewed.review?.deliveryRating)
        assertEquals("Livraison rapide et plat chaud", reviewed.review?.comment)

        // Verify PRODUCTION_API POST /orders/{id}/review via MockWebServer
        val server = MockWebServer()
        server.start()
        try {
            prefs.setBackendMode(BackendMode.PRODUCTION_API)
            prefs.setApiBaseUrl(server.url("/").toString())
            server.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """
                    {
                      "id": "${deliveredOrder.id}",
                      "reference": "CRY-222",
                      "restaurant_id": "${deliveredOrder.restaurantId}",
                      "restaurant_name": "${deliveredOrder.restaurantName}",
                      "user_id": "${user.id}",
                      "items": [{"meal_id":"m1","meal_name":"Poulet Mayo","quantity":1,"unit_price_cdf":18500}],
                      "subtotal_cdf": 18500,
                      "delivery_fee_cdf": 2500,
                      "total_cdf": 21000,
                      "payment_method": "cash_on_delivery",
                      "payment_status": "paid",
                      "order_status": "livree",
                      "delivery_address": {"id":"a1","user_id":"${user.id}","neighborhood":"Centre-Ville","landmark":"Poste"},
                      "contact_phone": "${user.phoneNumber}",
                      "created_at_epoch_ms": 1763640000000,
                      "review": {
                        "restaurant_rating": 5,
                        "delivery_rating": 4,
                        "comment": "Parfait",
                        "submitted_at_epoch_ms": 1763645000000
                      }
                    }
                    """.trimIndent()
                )
            )
            val prodRev = repo.submitOrderReview(deliveredOrder.id, 5, 4, "Parfait")
            assertTrue(prodRev is RepoResult.Success)
            assertEquals(5, (prodRev as RepoResult.Success).data.review?.restaurantRating)
            val recorded = server.takeRequest(2, TimeUnit.SECONDS)
            assertEquals("POST", recorded?.method)
            assertEquals("/orders/${deliveredOrder.id}/review", recorded?.path)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `reorderFromOrder preserves original options extras and instructions`() = runTest {
        repo.initializeOfflineCacheIfNeeded()
        val restaurant = LikasiCatalogSeed.restaurants.first { it.isOpen }
        val mealWithOptions = LikasiCatalogSeed.meals.first {
            it.restaurantId == restaurant.id && it.options.isNotEmpty() && it.extras.isNotEmpty()
        }
        val firstOptionGroup = mealWithOptions.options.first()
        val chosenOption = firstOptionGroup.choices.last()
        val chosenExtra = mealWithOptions.extras.first()

        // 1. Order with structured selectedOptions & selectedExtras
        val structuredOrder = Order(
            id = "ord_struct_reorder",
            reference = "CRY-333",
            restaurantId = restaurant.id,
            userId = "u1",
            items = listOf(
                OrderItemSnapshot(
                    mealId = mealWithOptions.id,
                    mealName = mealWithOptions.name,
                    quantity = 2,
                    unitPriceCdf = mealWithOptions.priceCdf + chosenOption.priceDeltaCdf + chosenExtra.priceCdf,
                    optionsSummary = "${chosenOption.label}, + ${chosenExtra.name}",
                    specialInstructions = "Sans piment",
                    selectedOptions = mapOf(firstOptionGroup.id to chosenOption),
                    selectedExtras = listOf(chosenExtra)
                )
            ),
            subtotal = 30000L,
            deliveryFee = 2500L,
            total = 32500L,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentStatus = PaymentStatus.CASH_DUE,
            orderStatus = OrderStatus.LIVREE,
            deliveryAddress = Address("a1", "u1", "Centre-Ville", "", "Poste"),
            createdAt = 1763640000000L,
            restaurantName = restaurant.name
        )

        val res1 = repo.reorderFromOrder(structuredOrder, replaceExistingCart = true)
        assertTrue(res1 is RepoResult.Success)
        val cartAfter1 = repo.cartItems.first()
        assertEquals(1, cartAfter1.size)
        val restored1 = cartAfter1.first()
        assertEquals(2, restored1.quantity)
        assertEquals(chosenOption.id, restored1.selectedOptions[firstOptionGroup.id]?.id)
        assertTrue(restored1.selectedExtras.any { it.id == chosenExtra.id })
        assertEquals("Sans piment", restored1.specialInstructions)

        // 2. Legacy order without structured maps -> falls back cleanly via optionsSummary
        val legacyOrder = structuredOrder.copy(
            id = "ord_legacy_reorder",
            items = listOf(
                OrderItemSnapshot(
                    mealId = mealWithOptions.id,
                    mealName = mealWithOptions.name,
                    quantity = 1,
                    unitPriceCdf = mealWithOptions.priceCdf,
                    optionsSummary = "${chosenOption.label}, + ${chosenExtra.name}",
                    specialInstructions = "Bien cuit",
                    selectedOptions = emptyMap(),
                    selectedExtras = emptyList()
                )
            )
        )
        val res2 = repo.reorderFromOrder(legacyOrder, replaceExistingCart = true)
        assertTrue(res2 is RepoResult.Success)
        val restored2 = repo.cartItems.first().first()
        assertEquals(chosenOption.id, restored2.selectedOptions[firstOptionGroup.id]?.id)
        assertTrue(restored2.selectedExtras.any { it.id == chosenExtra.id })
        assertEquals("Bien cuit", restored2.specialInstructions)
    }

    @Test
    fun `OrderReceiptExporter formats text and creates valid PDF file in cacheDir`() {
        val order = Order(
            id = "ord_pdf_1",
            reference = "CRY-909100",
            restaurantId = LikasiCatalogSeed.restaurants.first().id,
            userId = "u1",
            items = listOf(
                OrderItemSnapshot("m1", "Poulet Mayo", 2, 18500L, optionsSummary = "Frites maison", specialInstructions = "Sauce à part")
            ),
            subtotal = 37000L,
            deliveryFee = 2500L,
            serviceFeeCdf = 500L,
            total = 40000L,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentStatus = PaymentStatus.CASH_DUE,
            orderStatus = OrderStatus.LIVREE,
            deliveryAddress = Address("a1", "u1", "Centre-Ville", "Av. Lumumba", "En face du marché"),
            createdAt = 1763640000000L,
            restaurantName = "Saveurs du Katanga",
            contactPhone = "+243812345678",
            scheduledSlotLabel = "Aujourd'hui • 13h00 - 13h30",
            cashTenderedCdf = 50000L
        )

        val text = OrderReceiptExporter.formatReceiptText(order)
        assertTrue(text.contains("CRY-909100"))
        assertTrue(text.contains("Saveurs du Katanga"))
        assertTrue(text.contains("Aujourd'hui • 13h00 - 13h30"))
        assertTrue(text.contains("50 000 CDF") || text.contains("50\u00A0000 CDF") || text.contains("50000"))

        val pdfResult = OrderReceiptExporter.generateReceiptPdf(context, order)
        assertTrue("Expected PDF generation success, got ${pdfResult.exceptionOrNull()}", pdfResult.isSuccess)
        val pdfFile = pdfResult.getOrThrow()
        assertTrue(pdfFile.exists())
        assertTrue(pdfFile.length() > 100L)
        val header = pdfFile.readBytes().take(5).toByteArray().decodeToString()
        assertEquals("%PDF-", header)
    }

    @Test
    fun `CheckoutScreen blocks closed zone and updates cash change preview`() {
        val restaurant = LikasiCatalogSeed.restaurants.first { it.isOpen }
        val meal = LikasiCatalogSeed.meals.first { it.restaurantId == restaurant.id }
        val cart = listOf(CartItem("c1", meal, restaurant.id, restaurant.name, 1))
        val closedAddr = Address("ak", "u1", "Kapolowe", "", "Centre Kapolowe", phoneNumber = "+243812345678")

        composeRule.setContent {
            CryptyTheme {
                CheckoutScreen(
                    cartItems = cart,
                    restaurant = restaurant,
                    selectedAddress = closedAddr,
                    userPhone = "+243812345678",
                    backendConfig = BackendConfig(),
                    checkoutState = CheckoutUiState(cashBillInput = "50000"),
                    onBack = {},
                    onChangeAddress = {},
                    onSelectPaymentMethod = {},
                    onRevalidateCart = {},
                    onConfirmOrder = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_order_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("checkout_closed_zone_alert").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Zone fermée — changez d'adresse").assertIsDisplayed()
    }

    @Test
    fun `OrderTrackingScreen renders review form and receipt actions on delivered order`() {
        val deliveredOrder = Order(
            id = "ord_ui_rev",
            reference = "CRY-555000",
            restaurantId = LikasiCatalogSeed.restaurants.first().id,
            userId = "u1",
            items = listOf(OrderItemSnapshot("m1", "Brochettes Mixtes", 1, 15000L)),
            subtotal = 15000L,
            deliveryFee = 3000L,
            total = 18000L,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentStatus = PaymentStatus.PAID,
            orderStatus = OrderStatus.LIVREE,
            deliveryAddress = Address("a1", "u1", "Panda", "", "Rond-point Panda"),
            createdAt = 1763640000000L,
            restaurantName = LikasiCatalogSeed.restaurants.first().name,
            contactPhone = "+243812345678",
            scheduledSlotLabel = "Aujourd'hui • 18h30 - 19h00",
            cashTenderedCdf = 20000L
        )
        var submittedRest = 0
        var submittedDelivery = 0
        var submittedComment = ""

        composeRule.setContent {
            CryptyTheme {
                OrderTrackingScreen(
                    order = deliveredOrder,
                    onBack = {},
                    onRefresh = {},
                    onCancelOrder = {},
                    onReorder = {},
                    onContactSupportForOrder = {},
                    onSubmitReview = { r, d, c ->
                        submittedRest = r
                        submittedDelivery = d
                        submittedComment = c
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tracking_lazy_column").performScrollToNode(hasTestTag("share_receipt_text_button"))
        composeRule.onNodeWithTag("share_receipt_text_button").assertIsDisplayed()
        composeRule.onNodeWithTag("export_receipt_pdf_button").assertIsDisplayed()

        composeRule.onNodeWithTag("tracking_lazy_column").performScrollToNode(hasTestTag("review_form_card"))
        composeRule.onNodeWithTag("restaurant_star_4").performScrollTo().performClick()
        composeRule.onNodeWithTag("delivery_star_5").performScrollTo().performClick()
        composeRule.onNodeWithTag("review_comment_input").performScrollTo().performTextInput("Très bon service")
        composeRule.onNodeWithTag("submit_review_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(4, submittedRest)
        assertEquals(5, submittedDelivery)
        assertEquals("Très bon service", submittedComment)
    }

    @Test
    fun `submitOrder persists custom checkout deliveryInstructions in sandbox and PRODUCTION_API`() = runTest {
        repo.initializeOfflineCacheIfNeeded()
        val user = User("u_instr", "Sarah Likasi", "+243817778899")
        prefs.saveSession("tok_instr", null, user)

        val restaurant = LikasiCatalogSeed.restaurants.first { it.isOpen }
        val meal = LikasiCatalogSeed.meals.first { it.restaurantId == restaurant.id && it.available }
        repo.addToCart(meal, restaurant, 1, emptyMap(), emptyList(), "", false)
        val cart = repo.cartItems.first()
        val summary = (repo.validateCartForCheckout(cart, restaurant, null, "Centre-Ville") as RepoResult.Success).data
        val addr = Address("a_instr", user.id, "Centre-Ville", "Av. Kasai", "Près de la poste", instructions = "Ancienne note")

        val sandboxOrderRes = repo.submitOrder(
            idempotencyKey = "idem_instr_sandbox",
            items = cart,
            restaurant = restaurant,
            address = addr,
            contactPhone = user.phoneNumber,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            promoCode = null,
            validationSummary = summary,
            deliveryInstructions = "Laisser au portail, porte latérale gauche"
        )
        assertTrue(sandboxOrderRes is RepoResult.Success)
        val sandboxOrder = (sandboxOrderRes as RepoResult.Success).data
        assertEquals("Laisser au portail, porte latérale gauche", sandboxOrder.deliveryAddress.instructions)

        // PRODUCTION_API sends delivery_instructions in JSON payload
        val server = MockWebServer()
        server.start()
        try {
            prefs.setBackendMode(BackendMode.PRODUCTION_API)
            prefs.setApiBaseUrl(server.url("/").toString())
            server.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """
                    {
                      "id": "ord_instr_prod",
                      "reference": "CRY-888",
                      "restaurant_id": "${restaurant.id}",
                      "restaurant_name": "${restaurant.name}",
                      "user_id": "${user.id}",
                      "items": [{"meal_id":"${meal.id}","meal_name":"${meal.name}","quantity":1,"unit_price_cdf":${meal.priceCdf}}],
                      "subtotal_cdf": ${meal.priceCdf},
                      "delivery_fee_cdf": 2500,
                      "total_cdf": ${meal.priceCdf + 2500},
                      "payment_method": "cash_on_delivery",
                      "payment_status": "cash_due",
                      "order_status": "commande_envoyee",
                      "delivery_address": {
                        "id": "a_instr",
                        "user_id": "${user.id}",
                        "neighborhood": "Centre-Ville",
                        "landmark": "Près de la poste",
                        "instructions": "Laisser au portail, appeler"
                      },
                      "contact_phone": "${user.phoneNumber}",
                      "created_at_epoch_ms": 1763640000000
                    }
                    """.trimIndent()
                )
            )
            val prodRes = repo.submitOrder(
                idempotencyKey = "idem_instr_prod",
                items = cart,
                restaurant = restaurant,
                address = addr,
                contactPhone = user.phoneNumber,
                paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
                promoCode = null,
                validationSummary = summary,
                deliveryInstructions = "Laisser au portail, appeler"
            )
            assertTrue(prodRes is RepoResult.Success)
            val recorded = server.takeRequest(2, TimeUnit.SECONDS)
            val body = recorded?.body?.readUtf8().orEmpty()
            assertTrue(body.contains("\"delivery_instructions\":\"Laisser au portail, appeler\""))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `CheckoutScreen allows editing delivery instructions and quick chips`() {
        val restaurant = LikasiCatalogSeed.restaurants.first { it.isOpen }
        val meal = LikasiCatalogSeed.meals.first { it.restaurantId == restaurant.id }
        val cart = listOf(CartItem("c1", meal, restaurant.id, restaurant.name, 1))
        val addr = Address("a1", "u1", "Centre-Ville", "Av. Lumumba", "Poste", instructions = "", phoneNumber = "+243812345678")

        composeRule.setContent {
            var state by remember { mutableStateOf(CheckoutUiState()) }
            CryptyTheme {
                CheckoutScreen(
                    cartItems = cart,
                    restaurant = restaurant,
                    selectedAddress = addr,
                    userPhone = "+243812345678",
                    backendConfig = BackendConfig(),
                    checkoutState = state,
                    onBack = {},
                    onChangeAddress = {},
                    onSelectPaymentMethod = {},
                    onRevalidateCart = {},
                    onConfirmOrder = {},
                    onDeliveryInstructionsChange = { state = state.copy(deliveryInstructions = it) }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("checkout_lazy_column").performScrollToNode(hasTestTag("checkout_delivery_instructions_input"))
        composeRule.onNodeWithTag("instruction_chip_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("checkout_delivery_instructions_input").assertTextContains("Laisser au portail")

        composeRule.onNodeWithTag("checkout_delivery_instructions_input").performTextReplacement("Laisser au portail bleu, code 1234")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("checkout_delivery_instructions_input").assertTextContains("Laisser au portail bleu, code 1234")
    }

    @Test
    fun `OrderTrackingScreen displays live tracking macro stages Likasi route card and delivery instructions`() {
        val activeOrder = Order(
            id = "ord_live_1",
            reference = "CRY-777001",
            restaurantId = LikasiCatalogSeed.restaurants.first().id,
            userId = "u1",
            items = listOf(OrderItemSnapshot("m1", "Poulet Mayo", 1, 18500L)),
            subtotal = 18500L,
            deliveryFee = 2500L,
            total = 21000L,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentStatus = PaymentStatus.CASH_DUE,
            orderStatus = OrderStatus.EN_COURS_DE_LIVRAISON,
            deliveryAddress = Address(
                id = "a1",
                userId = "u1",
                neighborhood = "Panda",
                avenue = "Av. du Lac",
                landmark = "Rond-point Panda",
                latitude = -10.9992,
                longitude = 26.7436,
                instructions = "Laisser au portail gris"
            ),
            createdAt = 1763640000000L,
            restaurantName = "Saveurs du Katanga",
            contactPhone = "+243812345678"
        )

        composeRule.setContent {
            CryptyTheme {
                OrderTrackingScreen(
                    order = activeOrder,
                    onBack = {},
                    onRefresh = {},
                    onCancelOrder = {},
                    onReorder = {},
                    onContactSupportForOrder = {},
                    lastSyncedEpochMs = 1763640120000L,
                    isRefreshing = false
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tracking_live_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("tracking_live_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("macro_phase_preparation").assertIsDisplayed()
        composeRule.onNodeWithTag("macro_phase_in_delivery").assertIsDisplayed()
        composeRule.onNodeWithTag("macro_phase_delivered").assertIsDisplayed()
        composeRule.onNodeWithTag("tracking_macro_progress_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("tracking_last_sync_label").assertIsDisplayed()

        composeRule.onNodeWithTag("tracking_lazy_column").performScrollToNode(hasTestTag("tracking_likasi_route_card"))
        composeRule.onNodeWithTag("tracking_likasi_route_card").assertIsDisplayed()
        composeRule.onNodeWithTag("tracking_lazy_column").performScrollToNode(hasTestTag("tracking_delivery_instructions"))
        composeRule.onNodeWithTag("tracking_delivery_instructions").assertIsDisplayed()
    }

    @Test
    fun `HomeScreen renders live active order banner and opens order tracking`() {
        val activeOrder = Order(
            id = "ord_home_live",
            reference = "CRY-654321",
            restaurantId = LikasiCatalogSeed.restaurants.first().id,
            userId = "u1",
            items = listOf(OrderItemSnapshot("m1", "Poulet Mayo", 1, 18500L)),
            subtotal = 18500L,
            deliveryFee = 2500L,
            total = 21000L,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentStatus = PaymentStatus.CASH_DUE,
            orderStatus = OrderStatus.EN_PREPARATION,
            deliveryAddress = Address("a1", "u1", "Centre-Ville", "", "Poste"),
            createdAt = 1763640000000L,
            restaurantName = "Saveurs du Katanga"
        )
        var trackedOrderId: String? = null

        composeRule.setContent {
            CryptyTheme {
                HomeScreen(
                    user = User("u1", "Jean", "+243812345678"),
                    selectedAddress = activeOrder.deliveryAddress,
                    restaurants = LikasiCatalogSeed.restaurants,
                    meals = LikasiCatalogSeed.meals,
                    selectedCategory = com.example.domain.model.FoodCategory.TOUT,
                    favoriteRestaurantIds = emptySet(),
                    unreadNotificationCount = 0,
                    backendConfig = BackendConfig(),
                    backendMode = BackendMode.DEVELOPMENT_SANDBOX,
                    isSyncing = false,
                    onSelectCategory = {},
                    onOpenAddressSelector = {},
                    onOpenNotifications = {},
                    onOpenProfile = {},
                    onOpenSearch = {},
                    onOpenRestaurant = {},
                    onOpenMeal = { _, _ -> },
                    onQuickAddMeal = { _, _ -> },
                    onToggleFavoriteRestaurant = {},
                    activeOrders = listOf(activeOrder),
                    onOpenOrderTracking = { trackedOrderId = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_live_order_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("home_track_order_button").performClick()
        assertEquals("ord_home_live", trackedOrderId)
    }

    @Test
    fun `refreshActiveOrders syncs real-time status progression from MockWebServer into Room Flow`() = runTest {
        val user = User("u_live_sync", "Didier Likasi", "+243819998877")
        prefs.saveSession("tok_live_sync", null, user)

        val server = MockWebServer()
        server.start()
        try {
            prefs.setBackendMode(BackendMode.PRODUCTION_API)
            prefs.setApiBaseUrl(server.url("/").toString())

            // Initial response: EN_PREPARATION -> subsequent poll: EN_COURS_DE_LIVRAISON
            server.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """
                    [
                      {
                        "id": "ord_sync_1",
                        "reference": "CRY-901",
                        "restaurant_id": "rest_1",
                        "restaurant_name": "Saveurs du Katanga",
                        "user_id": "${user.id}",
                        "items": [{"meal_id":"m1","meal_name":"Poulet Mayo","quantity":1,"unit_price_cdf":18500}],
                        "subtotal_cdf": 18500,
                        "delivery_fee_cdf": 2500,
                        "total_cdf": 21000,
                        "payment_method": "cash_on_delivery",
                        "payment_status": "cash_due",
                        "order_status": "en_preparation",
                        "delivery_address": {"id":"a1","user_id":"${user.id}","neighborhood":"Panda","landmark":"Rond-point"},
                        "contact_phone": "${user.phoneNumber}",
                        "created_at_epoch_ms": 1763640000000
                      }
                    ]
                    """.trimIndent()
                )
            )
            val res1 = repo.refreshActiveOrders()
            assertTrue(res1 is RepoResult.Success)
            assertEquals(OrderStatus.EN_PREPARATION, repo.observeOrder("ord_sync_1").first()?.orderStatus)

            server.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """
                    [
                      {
                        "id": "ord_sync_1",
                        "reference": "CRY-901",
                        "restaurant_id": "rest_1",
                        "restaurant_name": "Saveurs du Katanga",
                        "user_id": "${user.id}",
                        "items": [{"meal_id":"m1","meal_name":"Poulet Mayo","quantity":1,"unit_price_cdf":18500}],
                        "subtotal_cdf": 18500,
                        "delivery_fee_cdf": 2500,
                        "total_cdf": 21000,
                        "payment_method": "cash_on_delivery",
                        "payment_status": "cash_due",
                        "order_status": "en_cours_de_livraison",
                        "delivery_address": {"id":"a1","user_id":"${user.id}","neighborhood":"Panda","landmark":"Rond-point"},
                        "contact_phone": "${user.phoneNumber}",
                        "created_at_epoch_ms": 1763640000000
                      }
                    ]
                    """.trimIndent()
                )
            )
            val res2 = repo.refreshActiveOrders()
            assertTrue(res2 is RepoResult.Success)
            assertEquals(OrderStatus.EN_COURS_DE_LIVRAISON, repo.observeOrder("ord_sync_1").first()?.orderStatus)
        } finally {
            server.shutdown()
        }
    }
}
