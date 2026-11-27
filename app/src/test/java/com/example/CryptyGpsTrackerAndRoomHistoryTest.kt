package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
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
import com.example.domain.model.BackendMode
import com.example.domain.model.Order
import com.example.domain.model.OrderItemSnapshot
import com.example.domain.model.OrderReview
import com.example.domain.model.OrderStatus
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PaymentStatus
import com.example.domain.model.User
import com.example.ui.screens.orders.OrderTrackingScreen
import com.example.ui.screens.orders.OrdersScreen
import com.example.ui.theme.CryptyTheme
import com.example.util.LikasiCourierSimulator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class CryptyGpsTrackerAndRoomHistoryTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: CryptyDatabase
    private lateinit var prefs: SessionPreferences
    private lateinit var cartDataStore: CartDataStore
    private lateinit var repo: CryptyRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, CryptyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = SessionPreferences(context)
        cartDataStore = CartDataStore(context)
        kotlinx.coroutines.runBlocking {
            prefs.setBackendMode(BackendMode.DEVELOPMENT_SANDBOX)
            prefs.setApiBaseUrl(BuildConfig.CRYPTY_API_BASE_URL)
            prefs.clearSession()
            cartDataStore.clearCart()
        }
        repo = CryptyRepository(db, prefs, cartDataStore = cartDataStore)
    }

    @After
    fun tearDown() {
        kotlinx.coroutines.runBlocking {
            prefs.setBackendMode(BackendMode.DEVELOPMENT_SANDBOX)
            prefs.setApiBaseUrl(BuildConfig.CRYPTY_API_BASE_URL)
            prefs.clearSession()
            cartDataStore.clearCart()
        }
        db.close()
    }

    // 1. Live GPS courier simulation unit + Compose UI tests

    @Test
    fun `LikasiCourierSimulator interpolates GPS coordinates and reduces remaining distance toward client`() {
        val activeOrder = sampleOrder(
            id = "ord_sim_1",
            ref = "CRY-601001",
            userId = "u1",
            status = OrderStatus.EN_COURS_DE_LIVRAISON,
            neighborhood = "Kikula"
        )

        val startSnap = LikasiCourierSimulator.computeTelemetry(activeOrder, 0.0f)
        val midSnap = LikasiCourierSimulator.computeTelemetry(activeOrder, 0.5f)
        val endSnap = LikasiCourierSimulator.computeTelemetry(activeOrder, 1.0f)

        assertTrue(startSnap.totalDistanceMeters > 500)
        assertEquals(startSnap.totalDistanceMeters, startSnap.remainingDistanceMeters)
        assertTrue(midSnap.remainingDistanceMeters in 1 until startSnap.remainingDistanceMeters)
        assertEquals(0, endSnap.remainingDistanceMeters)
        assertEquals(0, endSnap.estimatedRemainingMinutes)
        assertEquals(endSnap.clientCoord, endSnap.courierCoord)

        // Delivered order snaps automatically to client coordinates
        val deliveredSnap = LikasiCourierSimulator.computeTelemetry(
            activeOrder.copy(orderStatus = OrderStatus.LIVREE),
            simulationProgress = 0.2f
        )
        assertEquals(1.0f, deliveredSnap.progress, 0.001f)
        assertEquals(0, deliveredSnap.remainingDistanceMeters)
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun `OrderTrackingScreen displays live GPS map simulation and steps courier progress`() {
        val order = sampleOrder(
            id = "ord_map_ui",
            ref = "CRY-602002",
            userId = "u1",
            status = OrderStatus.EN_COURS_DE_LIVRAISON,
            neighborhood = "Shituru"
        )

        composeRule.setContent {
            CryptyTheme {
                OrderTrackingScreen(
                    order = order,
                    onBack = {},
                    onRefresh = {},
                    onCancelOrder = {},
                    onReorder = {},
                    onContactSupportForOrder = {}
                )
            }
        }

        composeRule.onNodeWithTag("tracking_lazy_column")
            .performScrollToNode(hasTestTag("tracking_likasi_route_card"))
        composeRule.onNodeWithTag("tracking_likasi_route_card").assertIsDisplayed()
        composeRule.onNodeWithTag("courier_live_map").assertIsDisplayed()
        composeRule.onNodeWithTag("tracking_gps_simulation_badge")
            .assertIsDisplayed()
            .assertTextContains("Simulation GPS", substring = true)

        composeRule.onNodeWithTag("tracking_courier_distance_label").assertIsDisplayed()
        composeRule.onNodeWithTag("tracking_courier_coords_label").assertIsDisplayed()
        composeRule.onNodeWithTag("tracking_client_gps_button").assertIsDisplayed()

        // Step courier simulation forward by +25% (from initial 25% -> 50%)
        composeRule.onNodeWithTag("tracking_sim_step_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tracking_gps_simulation_badge")
            .assertTextContains("50%", substring = true)
    }

    // 2. Room local order history, detailed inspection, and one-click reorder

    @Test
    fun `Room OrderDao and CryptyRepository persist past orders and support one-click reorder and deletion`() = runTest {
        repo.initializeOfflineCacheIfNeeded()
        val user = User("u_hist", "Jean-Luc Kabeya", "+243819001122")
        prefs.saveSession("tok_hist", null, user)

        val restaurant = LikasiCatalogSeed.restaurants.first { it.isOpen }
        val meal = LikasiCatalogSeed.meals.first { it.restaurantId == restaurant.id && it.available }
        val firstGroup = meal.options.firstOrNull()
        val firstChoice = firstGroup?.choices?.firstOrNull { it.available }
        val chosenOptions = if (firstGroup != null && firstChoice != null) {
            mapOf(firstGroup.id to firstChoice)
        } else {
            emptyMap()
        }

        val activeOrder = sampleOrder(
            id = "ord_act_1",
            ref = "CRY-700001",
            userId = user.id,
            status = OrderStatus.EN_PREPARATION,
            restaurantId = restaurant.id,
            restaurantName = restaurant.name,
            mealId = meal.id,
            mealName = meal.name,
            selectedOptions = chosenOptions,
            createdAtEpochMs = 1_730_001_000_000L
        )
        val deliveredOld = sampleOrder(
            id = "ord_past_1",
            ref = "CRY-700002",
            userId = user.id,
            status = OrderStatus.LIVREE,
            restaurantId = restaurant.id,
            restaurantName = restaurant.name,
            mealId = meal.id,
            mealName = meal.name,
            selectedOptions = chosenOptions,
            createdAtEpochMs = 1_730_000_000_000L
        )
        val cancelledNew = sampleOrder(
            id = "ord_past_2",
            ref = "CRY-700003",
            userId = user.id,
            status = OrderStatus.ANNULEE,
            restaurantId = restaurant.id,
            restaurantName = restaurant.name,
            mealId = meal.id,
            mealName = meal.name,
            createdAtEpochMs = 1_730_002_000_000L
        )

        db.orderDao().upsertOrders(listOf(activeOrder.toEntity(), deliveredOld.toEntity(), cancelledNew.toEntity()))

        // Room pastOrders Flow only includes terminal orders ordered newest-first
        val pastList = repo.pastOrders.first()
        assertEquals(listOf("ord_past_2", "ord_past_1"), pastList.map { it.id })
        assertEquals(3, db.orderDao().countOrdersForUser(user.id))

        // One-click reorder restores the meal + original options into DataStore cart
        val reorderRes = repo.reorderFromOrder(deliveredOld, replaceExistingCart = false)
        assertTrue(reorderRes is RepoResult.Success)
        val cart = repo.cartItems.first()
        assertEquals(1, cart.size)
        assertEquals(meal.id, cart.first().meal.id)
        if (firstGroup != null && firstChoice != null) {
            assertEquals(firstChoice.id, cart.first().selectedOptions[firstGroup.id]?.id)
        }

        // Delete an entry from local Room history
        repo.deleteOrderFromHistory("ord_past_2")
        val afterDelete = repo.pastOrders.first()
        assertEquals(listOf("ord_past_1"), afterDelete.map { it.id })
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun `OrdersScreen shows Room history badge, opens past order details dialog, and reorders in one click`() {
        val pastDelivered = sampleOrder(
            id = "ord_ui_past",
            ref = "CRY-809010",
            userId = "u1",
            status = OrderStatus.LIVREE,
            neighborhood = "Centre-Ville",
            optionsSummary = "Bananes plantains (Makemba)",
            specialInstructions = "Bien chaud svp",
            review = OrderReview(5, 5, "Excellent service à Likasi", 1_730_005_000_000L)
        )
        var reorderedOrderId: String? = null
        var deletedOrderId: String? = null

        composeRule.setContent {
            CryptyTheme {
                OrdersScreen(
                    orders = listOf(pastDelivered),
                    onOpenOrderTracking = {},
                    onReorder = { reorderedOrderId = it.id },
                    onBrowseRestaurants = {},
                    onDeleteHistoryOrder = { deletedOrderId = it }
                )
            }
        }

        // Switch to Historique tab -> shows Room persistence badge & past order card
        composeRule.onNodeWithTag("orders_history_tab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("orders_room_history_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("order_card_ord_ui_past").assertIsDisplayed()

        // Open past order details dialog
        composeRule.onNodeWithTag("order_details_button_ord_ui_past").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("past_order_details_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Commande archivée localement (Room)").assertIsDisplayed()
        composeRule.onNodeWithText("Bananes plantains (Makemba)").assertIsDisplayed()

        // One-click reorder right from the past order details dialog
        composeRule.onNodeWithTag("past_order_detail_reorder_button").performClick()
        composeRule.waitForIdle()
        assertEquals("ord_ui_past", reorderedOrderId)

        // Re-open and test delete from local Room history
        composeRule.onNodeWithTag("order_details_button_ord_ui_past").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("past_order_detail_delete_button").performClick()
        composeRule.waitForIdle()
        assertEquals("ord_ui_past", deletedOrderId)
    }

    private fun sampleOrder(
        id: String,
        ref: String,
        userId: String,
        status: OrderStatus,
        restaurantId: String = "rest_panda_grill",
        restaurantName: String = "Le Brasero de Panda",
        mealId: String = "meal_poulet_braise",
        mealName: String = "Poulet Braisé",
        neighborhood: String = "Panda",
        optionsSummary: String = "",
        specialInstructions: String = "",
        selectedOptions: Map<String, com.example.domain.model.MealOptionChoice> = emptyMap(),
        createdAtEpochMs: Long = 1_730_000_000_000L,
        review: OrderReview? = null
    ): Order = Order(
        id = id,
        reference = ref,
        restaurantId = restaurantId,
        userId = userId,
        items = listOf(
            OrderItemSnapshot(
                mealId = mealId,
                mealName = mealName,
                quantity = 2,
                unitPriceCdf = 14000L,
                optionsSummary = optionsSummary,
                selectedOptions = selectedOptions,
                specialInstructions = specialInstructions
            )
        ),
        subtotal = 28000L,
        deliveryFee = 3000L,
        serviceFeeCdf = 500L,
        total = 31500L,
        paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
        paymentStatus = if (status == OrderStatus.LIVREE) PaymentStatus.PAID else PaymentStatus.CASH_DUE,
        orderStatus = status,
        deliveryAddress = Address(
            id = "a1",
            userId = userId,
            label = "Domicile",
            neighborhood = neighborhood,
            avenue = "Av. du Stade",
            landmark = "En face de la station",
            phoneNumber = "+243812345678",
            instructions = "Appeler à l'arrivée"
        ),
        createdAt = createdAtEpochMs,
        restaurantName = restaurantName,
        review = review
    )
}
