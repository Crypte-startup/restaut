package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.network.ApiServiceFactory
import com.example.data.seed.LikasiCatalogSeed
import com.example.domain.model.BackendMode
import com.example.domain.model.Meal
import com.example.ui.screens.restaurant.RestaurantDetailScreen
import com.example.ui.theme.CryptyTheme
import com.example.ui.viewmodel.CachedRestaurantMenu
import com.example.ui.viewmodel.CryptyViewModel
import com.example.ui.viewmodel.MenuCacheSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.ListSerializer
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CryptyOfflineMenuCacheViewModelTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: CryptyApplication
    private lateinit var server: MockWebServer

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        server = MockWebServer()
        server.start()
        runBlocking {
            app.sessionPreferences.setBackendMode(BackendMode.DEVELOPMENT_SANDBOX)
            app.sessionPreferences.setApiBaseUrl(BuildConfig.CRYPTY_API_BASE_URL)
            app.repository.initializeOfflineCacheIfNeeded()
        }
    }

    @After
    fun tearDown() {
        runBlocking {
            app.sessionPreferences.setBackendMode(BackendMode.DEVELOPMENT_SANDBOX)
            app.sessionPreferences.setApiBaseUrl(BuildConfig.CRYPTY_API_BASE_URL)
        }
        server.shutdown()
    }

    @Test
    fun `ViewModel caches remote menu in memory and skips redundant network requests within TTL`() = runTest {
        app.sessionPreferences.setBackendMode(BackendMode.PRODUCTION_API)
        app.sessionPreferences.setApiBaseUrl(server.url("/").toString())

        val targetRestId = "rest_panda_grill"
        val remoteMeals = listOf(
            Meal(
                id = "meal_remote_1",
                restaurantId = targetRestId,
                name = "Brochettes Spéciales Panda",
                description = "Servies avec chikwangue chaude",
                image = "",
                price = 19500L,
                category = "Grillades",
                available = true,
                isPopular = true
            )
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(ApiServiceFactory.defaultJson.encodeToString(ListSerializer(Meal.serializer()), remoteMeals))
        )

        val vm = CryptyViewModel(app)
        vm.connectivityCheckOverride = { true }

        // 1. First load hits backend and caches menu
        val fresh = vm.loadRestaurantMenuSuspend(targetRestId, nowEpochMs = 1_000_000L)
        assertEquals(MenuCacheSource.REMOTE_FRESH, fresh.cacheSource)
        assertFalse(fresh.isFromCache)
        assertFalse(fresh.isOffline)
        assertEquals(1, server.requestCount)
        assertTrue(fresh.meals.any { it.id == "meal_remote_1" })

        // 2. Second load within 5-minute TTL serves directly from ViewModel memory cache (no extra HTTP call)
        val cachedHit = vm.loadRestaurantMenuSuspend(targetRestId, nowEpochMs = 1_060_000L)
        assertEquals(MenuCacheSource.VIEWMODEL_CACHE, cachedHit.cacheSource)
        assertTrue(cachedHit.isFromCache)
        assertFalse(cachedHit.isOffline)
        assertEquals(1, server.requestCount)
        assertTrue(cachedHit.meals.any { it.id == "meal_remote_1" })
    }

    @Test
    fun `ViewModel serves cached menu offline without network requests and falls back cleanly on connection loss`() = runTest {
        app.sessionPreferences.setBackendMode(BackendMode.PRODUCTION_API)
        app.sessionPreferences.setApiBaseUrl(server.url("/").toString())

        val targetRestId = "rest_panda_grill"
        val seededMeals = LikasiCatalogSeed.meals.filter { it.restaurantId == targetRestId }
        assertTrue(seededMeals.isNotEmpty())

        val vm = CryptyViewModel(app)

        // 1. Device is offline -> ViewModel serves local Room/memory cache without hitting network
        vm.connectivityCheckOverride = { false }
        val offlineMenu = vm.loadRestaurantMenuSuspend(targetRestId, nowEpochMs = 2_000_000L)
        assertTrue(offlineMenu.isOffline)
        assertTrue(offlineMenu.isFromCache)
        assertEquals(MenuCacheSource.LOCAL_CACHE_OFFLINE, offlineMenu.cacheSource)
        assertEquals(0, server.requestCount)
        assertEquals(seededMeals.size, offlineMenu.meals.size)

        val observedOffline = vm.observeCachedMenu(targetRestId).first()
        assertTrue(observedOffline.isOffline)
        assertTrue(observedOffline.meals.isNotEmpty())

        // 2. Connectivity flickers online, but server drops connection -> ViewModel preserves cached meals
        vm.connectivityCheckOverride = { true }
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        val errorFallback = vm.loadRestaurantMenuSuspend(targetRestId, forceRefresh = true, nowEpochMs = 2_500_000L)
        assertTrue(errorFallback.isFromCache)
        assertTrue(errorFallback.isOffline)
        assertEquals(MenuCacheSource.LOCAL_CACHE_OFFLINE, errorFallback.cacheSource)
        assertEquals(seededMeals.size, errorFallback.meals.size)
        assertTrue(errorFallback.statusMessage?.contains("cache", ignoreCase = true) == true)
    }

    @Test
    fun `RestaurantDetailScreen displays offline cache banner and cached dishes when disconnected`() {
        val restaurant = LikasiCatalogSeed.restaurants.first()
        val cachedMeals = LikasiCatalogSeed.meals.filter { it.restaurantId == restaurant.id }
        var retryClicks = 0

        composeRule.setContent {
            CryptyTheme {
                RestaurantDetailScreen(
                    restaurant = restaurant,
                    meals = cachedMeals,
                    cartItems = emptyList(),
                    isFavorite = false,
                    favoriteMealIds = emptySet(),
                    onBack = {},
                    onToggleFavoriteRestaurant = {},
                    onToggleFavoriteMeal = {},
                    onOpenMeal = {},
                    onQuickAddMeal = {},
                    onOpenCart = {},
                    menuCacheState = CachedRestaurantMenu(
                        restaurantId = restaurant.id,
                        meals = cachedMeals,
                        lastSyncedEpochMs = 1763640000000L,
                        isRefreshing = false,
                        isFromCache = true,
                        isOffline = true,
                        cacheSource = MenuCacheSource.LOCAL_CACHE_OFFLINE,
                        statusMessage = "Hors ligne : menu disponible depuis le cache local."
                    ),
                    onRefreshMenu = { retryClicks++ }
                )
            }
        }

        composeRule.onNodeWithTag("restaurant_detail_lazy_column")
            .performScrollToNode(hasTestTag("menu_cache_status_banner"))
        composeRule.onNodeWithTag("menu_cache_status_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Hors ligne • Menu en cache").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_cache_retry_button").performClick()
        assertEquals(1, retryClicks)

        composeRule.onNodeWithTag("restaurant_detail_lazy_column")
            .performScrollToNode(hasTestTag("meal_row_${cachedMeals.first().id}"))
        composeRule.onNodeWithText(cachedMeals.first().name).assertIsDisplayed()
    }
}
