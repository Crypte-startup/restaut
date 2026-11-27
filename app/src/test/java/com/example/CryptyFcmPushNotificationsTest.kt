package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CartDataStore
import com.example.data.local.CryptyDatabase
import com.example.data.local.NotificationSettings
import com.example.data.local.SessionPreferences
import com.example.data.mapper.EntityMappers.toEntity
import com.example.data.model.Address
import com.example.data.model.Order
import com.example.data.model.OrderItemSnapshot
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.User
import com.example.data.network.ApiServiceFactory
import com.example.data.repository.CryptyRepository
import com.example.data.repository.RepoResult
import com.example.domain.model.BackendMode
import com.example.notifications.CryptyFirebaseMessagingService
import com.example.notifications.OrderPushNotificationHelper
import com.example.ui.screens.profile.NotificationsScreen
import com.example.ui.theme.CryptyTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class CryptyFcmPushNotificationsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Application
    private lateinit var db: CryptyDatabase
    private lateinit var prefs: SessionPreferences
    private lateinit var repository: CryptyRepository
    private lateinit var server: MockWebServer

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, CryptyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = SessionPreferences(context)
        runBlocking {
            prefs.setBackendMode(BackendMode.DEVELOPMENT_SANDBOX)
            prefs.updateNotificationSettings(orderUpdates = true, promotions = true, cartReminders = true)
            CartDataStore(context).clearCart()
        }
        repository = CryptyRepository(db = db, prefs = prefs)
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        runBlocking {
            prefs.setBackendMode(BackendMode.DEVELOPMENT_SANDBOX)
            prefs.setApiBaseUrl(BuildConfig.CRYPTY_API_BASE_URL)
            prefs.updateNotificationSettings(orderUpdates = true, promotions = true, cartReminders = true)
            prefs.clearSession()
            CartDataStore(context).clearCart()
        }
        db.close()
        server.shutdown()
    }

    @Test
    fun `OrderPushNotificationHelper parses order statuses and builds French Likasi copy`() {
        assertEquals(OrderStatus.EN_PREPARATION, OrderPushNotificationHelper.parseOrderStatus("en_preparation"))
        assertEquals(OrderStatus.EN_PREPARATION, OrderPushNotificationHelper.parseOrderStatus("preparation_en_cours"))
        assertEquals(OrderStatus.EN_COURS_DE_LIVRAISON, OrderPushNotificationHelper.parseOrderStatus("en-route"))
        assertEquals(OrderStatus.EN_COURS_DE_LIVRAISON, OrderPushNotificationHelper.parseOrderStatus("en_cours_de_livraison"))
        assertEquals(OrderStatus.LIVREE, OrderPushNotificationHelper.parseOrderStatus("delivered"))

        val prepPayload = OrderPushNotificationHelper.parsePushMessage(
            data = mapOf(
                "order_id" to "ord_101",
                "order_reference" to "CRY-101202",
                "restaurant_name" to "Le Brasero de Panda",
                "order_status" to "en_preparation"
            )
        )
        assertNotNull(prepPayload)
        assertEquals("ord_101", prepPayload?.orderId)
        assertEquals(OrderStatus.EN_PREPARATION, prepPayload?.orderStatus)
        assertEquals("order_update", prepPayload?.type)
        assertTrue(prepPayload?.title?.contains("Préparation en cours") == true)
        assertTrue(prepPayload?.title?.contains("CRY-101202") == true)
        assertTrue(prepPayload?.body?.contains("Le Brasero de Panda") == true)

        val enRoutePayload = OrderPushNotificationHelper.parsePushMessage(
            data = mapOf(
                "order_id" to "ord_101",
                "order_reference" to "CRY-101202",
                "status" to "en_route"
            )
        )
        assertNotNull(enRoutePayload)
        assertEquals(OrderStatus.EN_COURS_DE_LIVRAISON, enRoutePayload?.orderStatus)
        assertTrue(enRoutePayload?.title?.contains("Livreur en route") == true)
        assertTrue(enRoutePayload?.body?.contains("Likasi") == true)
    }

    @Test
    fun `handleIncomingFcmPush updates Room order status, inserts inbox item, and respects NotificationSettings`() = runTest {
        val user = User("u1", "Client Likasi", "+243810000111")
        prefs.saveSession("jwt_local", null, user)

        val initialOrder = sampleOrder(id = "ord_fcm_1", reference = "CRY-884422", status = OrderStatus.CONFIRMEE)
        db.orderDao().upsertOrder(initialOrder.toEntity())

        val pushEnPrep = OrderPushNotificationHelper.parsePushMessage(
            data = mapOf(
                "order_id" to "ord_fcm_1",
                "order_reference" to "CRY-884422",
                "restaurant_name" to "Saveurs de Kikula",
                "order_status" to "en_preparation"
            )
        )!!

        val shouldShowWhenEnabled = repository.handleIncomingFcmPush(pushEnPrep)
        assertTrue(shouldShowWhenEnabled)

        val updatedOrder = db.orderDao().getOrderByIdOnce("ord_fcm_1")?.let {
            com.example.data.mapper.EntityMappers.run { it.toDomain() }
        }
        assertEquals(OrderStatus.EN_PREPARATION, updatedOrder?.orderStatus)
        assertTrue(updatedOrder?.statusHistory?.any { it.statusKey == "en_preparation" } == true)

        val notifs = repository.notifications.first()
        assertEquals(1, notifs.size)
        assertEquals("ord_fcm_1", notifs.first().orderId)
        assertTrue(notifs.first().title.contains("Préparation en cours"))

        // Disable order update push notifications -> handleIncomingFcmPush still updates Room, returns false for system tray
        repository.updateNotificationSettings(orderUpdates = false, promotions = true, cartReminders = true)
        val pushEnRoute = OrderPushNotificationHelper.parsePushMessage(
            data = mapOf(
                "order_id" to "ord_fcm_1",
                "order_reference" to "CRY-884422",
                "order_status" to "en_cours_de_livraison"
            )
        )!!
        val shouldShowWhenDisabled = repository.handleIncomingFcmPush(pushEnRoute)
        assertFalse(shouldShowWhenDisabled)

        val deliveredStepOrder = db.orderDao().getOrderByIdOnce("ord_fcm_1")?.let {
            com.example.data.mapper.EntityMappers.run { it.toDomain() }
        }
        assertEquals(OrderStatus.EN_COURS_DE_LIVRAISON, deliveredStepOrder?.orderStatus)
    }

    @Test
    fun `saveFcmToken persists token and registers with backend in PRODUCTION_API mode`() = runTest {
        val user = User("u1", "Client Likasi", "+243810000111")
        prefs.saveSession("jwt_prod_fcm", null, user)
        prefs.setBackendMode(BackendMode.PRODUCTION_API)
        prefs.setApiBaseUrl(server.url("/").toString())

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"status":"ok"}"""))

        val res = repository.saveFcmToken("fcm_token_likasi_9988776655")
        assertTrue(res is RepoResult.Success && res.data)
        assertEquals("fcm_token_likasi_9988776655", prefs.getFcmToken())

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/notifications/fcm-token", recorded.path)
        assertEquals("Bearer jwt_prod_fcm", recorded.getHeader("Authorization"))
        val body = recorded.body.readUtf8()
        assertTrue(body.contains("fcm_token_likasi_9988776655"))
        assertTrue(body.contains("android"))
    }

    @Test
    fun `refreshOrder emits local and system notification when backend transitions order status`() = runTest {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val user = User("u1", "Client Likasi", "+243810000111")
        prefs.saveSession("jwt_prod_sync", null, user)
        prefs.setBackendMode(BackendMode.PRODUCTION_API)
        prefs.setApiBaseUrl(server.url("/").toString())

        val initialOrder = sampleOrder(id = "ord_sync_1", reference = "CRY-332211", status = OrderStatus.EN_PREPARATION)
        db.orderDao().upsertOrder(initialOrder.toEntity())

        val updatedOrder = initialOrder.copy(orderStatus = OrderStatus.EN_COURS_DE_LIVRAISON)
        val payloadJson = ApiServiceFactory.defaultJson.encodeToString(Order.serializer(), updatedOrder)
        server.enqueue(MockResponse().setResponseCode(200).setBody(payloadJson))

        val res = repository.refreshOrder("ord_sync_1")
        assertTrue(res is RepoResult.Success)
        assertEquals(OrderStatus.EN_COURS_DE_LIVRAISON, (res as RepoResult.Success).data.orderStatus)

        val notifs = repository.notifications.first()
        assertTrue(notifs.any { it.orderId == "ord_sync_1" && it.title.contains("Livreur en route") })

        val notifManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val posted = shadowOf(notifManager).allNotifications
        assertTrue(posted.isNotEmpty())
        val last = posted.last()
        val shadowPendingIntent = shadowOf(last.contentIntent)
        val targetIntent: Intent = shadowPendingIntent.savedIntent
        assertEquals("ord_sync_1", targetIntent.getStringExtra(OrderPushNotificationHelper.EXTRA_ORDER_ID))
        assertEquals(OrderPushNotificationHelper.ACTION_OPEN_ORDER_TRACKING, targetIntent.action)
    }

    @Test
    fun `CryptyFirebaseMessagingService posts deep-link notification when permission granted and skips when denied`() {
        val notifManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Permission denied -> does not post
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        CryptyFirebaseMessagingService.showOrderStatusNotification(
            context = context,
            orderId = "ord_perm_test",
            orderReference = "CRY-776655",
            restaurantName = "Chez Maman Likasi",
            status = OrderStatus.EN_PREPARATION
        )
        assertEquals(0, shadowOf(notifManager).allNotifications.size)

        // Permission granted -> posts notification with OrderTracking PendingIntent
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        CryptyFirebaseMessagingService.showOrderStatusNotification(
            context = context,
            orderId = "ord_perm_test",
            orderReference = "CRY-776655",
            restaurantName = "Chez Maman Likasi",
            status = OrderStatus.EN_COURS_DE_LIVRAISON
        )
        val notifications = shadowOf(notifManager).allNotifications
        assertEquals(1, notifications.size)
        val posted = notifications.first()
        val intent = shadowOf(posted.contentIntent).savedIntent
        assertEquals("ord_perm_test", intent.getStringExtra(OrderPushNotificationHelper.EXTRA_ORDER_ID))
        assertEquals(OrderPushNotificationHelper.ACTION_OPEN_ORDER_TRACKING, intent.action)
    }

    @Test
    fun `NotificationsScreen shows FCM status card, permission button when denied, and triggers token sync`() {
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        var syncClicked = false

        composeRule.setContent {
            CryptyTheme {
                NotificationsScreen(
                    notifications = emptyList(),
                    settings = NotificationSettings(),
                    onBack = {},
                    onMarkRead = {},
                    onMarkAllRead = {},
                    onUpdateSettings = { _, _, _ -> },
                    fcmToken = "fcm_abc123456789xyz",
                    isFirebaseConfigured = true,
                    onRefreshFcmToken = { syncClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("notifications_lazy_column")
            .performScrollToNode(hasTestTag("notif_fcm_status_subtitle"))
        composeRule.onNodeWithTag("notif_fcm_status_subtitle")
            .assertIsDisplayed()
            .assertTextContains("fcm_abc1", substring = true)
        composeRule.onNodeWithTag("notifications_lazy_column")
            .performScrollToNode(hasTestTag("notif_grant_permission_button"))
        composeRule.onNodeWithTag("notif_grant_permission_button").assertIsDisplayed()
        composeRule.onNodeWithTag("notifications_lazy_column")
            .performScrollToNode(hasTestTag("notif_sync_fcm_button"))
        composeRule.onNodeWithTag("notif_sync_fcm_button").performClick()
        assertTrue(syncClicked)
    }

    @Test
    fun `NotificationsScreen displays google-services hint when Firebase is not yet configured`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        composeRule.setContent {
            CryptyTheme {
                NotificationsScreen(
                    notifications = emptyList(),
                    settings = NotificationSettings(),
                    onBack = {},
                    onMarkRead = {},
                    onMarkAllRead = {},
                    onUpdateSettings = { _, _, _ -> },
                    fcmToken = null,
                    isFirebaseConfigured = false,
                    onRefreshFcmToken = {}
                )
            }
        }

        composeRule.onNodeWithTag("notifications_lazy_column")
            .performScrollToNode(hasTestTag("notif_fcm_status_subtitle"))
        composeRule.onNodeWithText("En attente de google-services.json dans app/ (console Firebase)")
            .assertIsDisplayed()
    }

    private fun sampleOrder(
        id: String,
        reference: String,
        status: OrderStatus
    ): Order = Order(
        id = id,
        reference = reference,
        restaurantId = "rest_panda_grill",
        userId = "u1",
        items = listOf(OrderItemSnapshot("m1", "Poulet Mayo", 1, 18500L)),
        subtotal = 18500L,
        deliveryFee = 3000L,
        total = 22000L,
        paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
        paymentStatus = PaymentStatus.CASH_DUE,
        orderStatus = status,
        deliveryAddress = Address(
            id = "a1",
            userId = "u1",
            label = "Maison",
            neighborhood = "Centre-Ville",
            avenue = "Av. Kamanyola",
            landmark = "Poste Centrale",
            phoneNumber = "+243810000111"
        ),
        createdAt = 1763640000000L,
        restaurantName = "Le Brasero de Panda"
    )
}
