package com.example

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Address
import com.example.data.model.Order
import com.example.data.model.OrderItemSnapshot
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.seed.LikasiCatalogSeed
import com.example.domain.model.FoodCategory
import com.example.ui.CryptyApp
import com.example.ui.adaptive.CryptyWidthClass
import com.example.ui.adaptive.LocalCryptyWidthClass
import com.example.ui.adaptive.ProvideCryptyWidthClass
import com.example.ui.adaptive.widthClassFromDp
import com.example.ui.screens.explore.ExploreScreen
import com.example.ui.screens.orders.OrdersScreen
import com.example.ui.theme.CryptyTheme
import com.example.ui.viewmodel.CryptyViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CryptyAdaptiveLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `widthClassFromDp classifies Compact Medium and Expanded accurately`() {
        assertEquals(CryptyWidthClass.Compact, widthClassFromDp(411.dp))
        assertEquals(CryptyWidthClass.Medium, widthClassFromDp(700.dp))
        assertEquals(CryptyWidthClass.Expanded, widthClassFromDp(1024.dp))
    }

    @Test
    @Config(qualifiers = "w1024dp-h800dp")
    fun `ProvideCryptyWidthClass resolves Medium for 720dp container and renders Explore List-Detail`() {
        composeRule.setContent {
            CryptyTheme {
                Box(modifier = Modifier.size(width = 720.dp, height = 900.dp)) {
                    ProvideCryptyWidthClass {
                        ExploreScreen(
                            searchQuery = "",
                            selectedCategory = FoodCategory.TOUT,
                            onlyOpen = false,
                            restaurants = LikasiCatalogSeed.restaurants,
                            meals = LikasiCatalogSeed.meals,
                            favoriteRestaurantIds = emptySet(),
                            favoriteMealIds = emptySet(),
                            onSearchQueryChange = {},
                            onSelectCategory = {},
                            onToggleOnlyOpen = {},
                            onOpenRestaurant = {},
                            onOpenMeal = { _, _ -> },
                            onQuickAddMeal = { _, _ -> },
                            onToggleFavoriteRestaurant = {},
                            onToggleFavoriteMeal = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("explore_list_detail_layout").assertIsDisplayed()
        composeRule.onNodeWithText("Ouvrir la fiche").assertIsDisplayed()
    }

    @Test
    fun `OrdersScreen renders two-pane List-Detail with timeline on Expanded width`() {
        val sampleOrder = Order(
            id = "ord_tab_1",
            reference = "CRY-888123",
            restaurantId = LikasiCatalogSeed.restaurants.first().id,
            userId = "u1",
            items = listOf(OrderItemSnapshot("m1", "Poulet Mayo", 1, 18500L)),
            subtotal = 18500L,
            deliveryFee = 3500L,
            total = 22000L,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentStatus = PaymentStatus.CASH_DUE,
            orderStatus = OrderStatus.EN_COURS_DE_LIVRAISON,
            deliveryAddress = Address("a1", "u1", "Panda", "", "Rond-point Panda"),
            createdAt = 1763640000000L,
            restaurantName = LikasiCatalogSeed.restaurants.first().name
        )

        composeRule.setContent {
            CryptyTheme {
                CompositionLocalProvider(LocalCryptyWidthClass provides CryptyWidthClass.Expanded) {
                    OrdersScreen(
                        orders = listOf(sampleOrder),
                        onOpenOrderTracking = {},
                        onReorder = {},
                        onBrowseRestaurants = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("orders_list_detail_layout").assertIsDisplayed()
        composeRule.onNodeWithText("Suivi • CRY-888123").assertIsDisplayed()
        composeRule.onNodeWithText("Progression de la commande").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1024dp-h800dp")
    fun `CryptyApp displays NavigationRail on 900dp wide tablet container`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val cryptyApp = app as CryptyApplication
        kotlinx.coroutines.runBlocking {
            cryptyApp.sessionPreferences.setBackendMode(com.example.domain.model.BackendMode.DEVELOPMENT_SANDBOX)
            cryptyApp.sessionPreferences.clearSession()
        }
        val vm = CryptyViewModel(app)

        composeRule.setContent {
            CryptyTheme {
                Box(modifier = Modifier.size(width = 900.dp, height = 700.dp)) {
                    CryptyApp(viewModel = vm)
                }
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("welcome_dev_preview_button"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("welcome_dev_preview_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("crypty_navigation_rail"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("crypty_navigation_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_explorer").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_commandes").assertIsDisplayed()
    }
}
