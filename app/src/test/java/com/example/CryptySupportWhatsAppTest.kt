package com.example

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.Address
import com.example.domain.model.BackendMode
import com.example.domain.model.Order
import com.example.domain.model.OrderItemSnapshot
import com.example.domain.model.OrderStatus
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PaymentStatus
import com.example.domain.model.SupportConfig
import com.example.domain.model.User
import com.example.ui.screens.orders.OrderTrackingScreen
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.screens.profile.SupportScreen
import com.example.ui.theme.CryptyTheme
import com.example.util.SupportWhatsAppHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class CryptySupportWhatsAppTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `SupportWhatsAppHelper builds Likasi SAV message with order reference and launches WhatsApp intents`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val order = sampleActiveOrder(reference = "CRY-908172", neighborhood = "Kikula")
        val user = User("u1", "Aline Mwamba", "+243812345678")

        val message = SupportWhatsAppHelper.buildSupportMessage(order, user)
        assertTrue(message.contains("CRY-908172"))
        assertTrue(message.contains("Le Brasero de Panda"))
        assertTrue(message.contains("Kikula"))
        assertTrue(message.contains("Likasi"))

        // With configured WhatsApp SAV number -> ACTION_VIEW https://wa.me/...
        val resWithNumber = SupportWhatsAppHelper.openWhatsAppSupport(
            context = app,
            supportConfig = SupportConfig(whatsappNumber = "+243 81 999 88 77"),
            order = order,
            user = user
        )
        assertTrue(resWithNumber.isSuccess)
        val viewIntent = shadowOf(app).nextStartedActivity
        assertNotNull(viewIntent)
        assertEquals(Intent.ACTION_VIEW, viewIntent.action)
        assertEquals("com.whatsapp", viewIntent.`package`)
        val data: Uri? = viewIntent.data
        assertNotNull(data)
        assertEquals("wa.me", data?.host)
        assertEquals("/243819998877", data?.path)
        assertTrue(data?.getQueryParameter("text")?.contains("CRY-908172") == true)

        // Without configured WhatsApp number -> ACTION_SEND targeting com.whatsapp with EXTRA_TEXT
        val resWithoutNumber = SupportWhatsAppHelper.openWhatsAppSupport(
            context = app,
            supportConfig = SupportConfig(whatsappNumber = ""),
            order = order,
            user = user
        )
        assertTrue(resWithoutNumber.isSuccess)
        val sendIntent = shadowOf(app).nextStartedActivity
        assertNotNull(sendIntent)
        assertEquals(Intent.ACTION_SEND, sendIntent.action)
        assertEquals("com.whatsapp", sendIntent.`package`)
        assertTrue(sendIntent.getStringExtra(Intent.EXTRA_TEXT)?.contains("CRY-908172") == true)
    }

    @Test
    fun `OrderTrackingScreen Contact Support button opens WhatsApp with current order number`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val order = sampleActiveOrder(reference = "CRY-771234", neighborhood = "Panda")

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
            .performScrollToNode(hasTestTag("tracking_whatsapp_support_button"))
        composeRule.onNodeWithTag("tracking_whatsapp_support_button").assertIsDisplayed()
        composeRule.onNodeWithTag("tracking_whatsapp_support_button").performClick()
        composeRule.waitForIdle()

        val launched = shadowOf(app).nextStartedActivity
        assertNotNull(launched)
        assertEquals(Intent.ACTION_VIEW, launched.action)
        assertEquals("com.whatsapp", launched.`package`)
        assertEquals("/24385888880", launched.data?.path)
        val body = launched.getStringExtra(Intent.EXTRA_TEXT)
            ?: launched.data?.getQueryParameter("text").orEmpty()
        assertTrue(body.contains("CRY-771234"))
        assertTrue(body.contains("Panda"))
    }

    @Test
    fun `BuildConfig SUPPORT_WHATSAPP is 085888880 and normalizes to DRC wa_me URI`() {
        assertEquals("085888880", BuildConfig.SUPPORT_WHATSAPP)
        assertEquals("24385888880", SupportWhatsAppHelper.normalizeWhatsAppDigits(BuildConfig.SUPPORT_WHATSAPP))
        assertEquals("243819998877", SupportWhatsAppHelper.normalizeWhatsAppDigits("+243 81 999 88 77"))

        val uri = SupportWhatsAppHelper.buildWhatsAppUri(BuildConfig.SUPPORT_WHATSAPP, "Test SAV Likasi")
        assertEquals("https", uri.scheme)
        assertEquals("wa.me", uri.host)
        assertEquals("/24385888880", uri.path)
        assertEquals("Test SAV Likasi", uri.getQueryParameter("text"))
    }

    @Test
    fun `SupportScreen uses BuildConfig SUPPORT_WHATSAPP by default and displays number`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val activeOrder = sampleActiveOrder(reference = "CRY-112233", neighborhood = "Shituru")

        composeRule.setContent {
            CryptyTheme {
                SupportScreen(
                    orderId = activeOrder.id,
                    supportConfig = SupportConfig(),
                    onBack = {},
                    onSubmitTicket = { _, _, _, _ -> },
                    activeOrder = activeOrder
                )
            }
        }

        composeRule.onNodeWithTag("support_whatsapp_number_text")
            .assertIsDisplayed()
            .assertTextContains("085888880", substring = true)

        composeRule.onNodeWithTag("support_whatsapp_button").performClick()
        composeRule.waitForIdle()

        val launched = shadowOf(app).nextStartedActivity
        assertNotNull(launched)
        assertEquals(Intent.ACTION_VIEW, launched.action)
        assertEquals("com.whatsapp", launched.`package`)
        assertEquals("/24385888880", launched.data?.path)
        assertTrue(launched.data?.getQueryParameter("text")?.contains("CRY-112233") == true)
    }

    @Test
    fun `SupportScreen displays active order badge and launches pre-filled WhatsApp intent`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val activeOrder = sampleActiveOrder(reference = "CRY-554433", neighborhood = "Centre-Ville")

        composeRule.setContent {
            CryptyTheme {
                SupportScreen(
                    orderId = activeOrder.id,
                    supportConfig = SupportConfig(whatsappNumber = "+243819998877"),
                    onBack = {},
                    onSubmitTicket = { _, _, _, _ -> },
                    activeOrder = activeOrder
                )
            }
        }

        composeRule.onNodeWithTag("support_active_order_badge")
            .assertIsDisplayed()
            .assertTextContains("CRY-554433", substring = true)
        composeRule.onNodeWithTag("support_whatsapp_button").performClick()
        composeRule.waitForIdle()

        val launched = shadowOf(app).nextStartedActivity
        assertNotNull(launched)
        assertEquals(Intent.ACTION_VIEW, launched.action)
        assertEquals("com.whatsapp", launched.`package`)
        assertTrue(launched.data?.toString()?.startsWith("https://wa.me/243819998877") == true)
        assertTrue(launched.data?.getQueryParameter("text")?.contains("CRY-554433") == true)
    }

    @Test
    fun `ProfileScreen displays SUPPORT_WHATSAPP and invokes WhatsApp Contact Support action`() {
        var supportClicked = false

        composeRule.setContent {
            CryptyTheme {
                ProfileScreen(
                    user = User("u1", "Sarah Likasi", "+243812345678"),
                    backendMode = BackendMode.DEVELOPMENT_SANDBOX,
                    apiBaseUrl = BuildConfig.CRYPTY_API_BASE_URL,
                    onUpdateProfile = { _, _, _ -> },
                    onOpenAddresses = {},
                    onOpenOrders = {},
                    onOpenFavorites = {},
                    onOpenNotifications = {},
                    onOpenSupport = {},
                    onOpenPrivacy = {},
                    onOpenTerms = {},
                    onUpdateBackendConfig = { _, _ -> },
                    onLogout = {},
                    onDeleteAccount = {},
                    onContactSupportWhatsApp = { supportClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("profile_lazy_column")
            .performScrollToNode(hasTestTag("profile_whatsapp_support"))
        composeRule.onNodeWithTag("profile_whatsapp_support")
            .assertTextContains("085888880", substring = true)
        composeRule.onNodeWithTag("profile_whatsapp_support").performClick()
        assertTrue(supportClicked)
    }

    private fun sampleActiveOrder(
        reference: String,
        neighborhood: String
    ): Order = Order(
        id = "ord_sav_1",
        reference = reference,
        restaurantId = "rest_panda_grill",
        userId = "u1",
        items = listOf(OrderItemSnapshot("m1", "Poulet Mayo", 1, 18500L)),
        subtotal = 18500L,
        deliveryFee = 3000L,
        total = 22000L,
        paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
        paymentStatus = PaymentStatus.CASH_DUE,
        orderStatus = OrderStatus.EN_COURS_DE_LIVRAISON,
        deliveryAddress = Address(
            id = "a1",
            userId = "u1",
            label = "Maison",
            neighborhood = neighborhood,
            avenue = "Av. Kamanyola",
            landmark = "En face de la station",
            phoneNumber = "+243812345678"
        ),
        createdAt = 1763640000000L,
        restaurantName = "Le Brasero de Panda"
    )
}
