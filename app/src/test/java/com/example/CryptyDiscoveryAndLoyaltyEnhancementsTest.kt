package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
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
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CartDataStore
import com.example.data.local.CryptyDatabase
import com.example.data.local.NotificationSettings
import com.example.data.local.SessionPreferences
import com.example.data.mapper.EntityMappers.toEntity
import com.example.data.repository.CryptyRepository
import com.example.data.repository.RepoResult
import com.example.data.seed.LikasiCatalogSeed
import com.example.domain.model.Address
import com.example.domain.model.BackendConfig
import com.example.domain.model.BackendMode
import com.example.domain.model.CartItem
import com.example.domain.model.DeliveryZone
import com.example.domain.model.ExploreSortOption
import com.example.domain.model.ExtraIngredient
import com.example.domain.model.FoodCategory
import com.example.domain.model.LoyaltySummary
import com.example.domain.model.Meal
import com.example.domain.model.MealOptionChoice
import com.example.domain.model.MealOptionGroup
import com.example.domain.model.Order
import com.example.domain.model.OrderItemSnapshot
import com.example.domain.model.OrderReview
import com.example.domain.model.OrderStatus
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PaymentStatus
import com.example.domain.model.RestaurantReview
import com.example.domain.model.User
import com.example.ui.screens.cart.CartScreen
import com.example.ui.screens.cart.CheckoutScreen
import com.example.ui.screens.explore.ExploreScreen
import com.example.ui.screens.orders.OrdersScreen
import com.example.ui.screens.profile.NotificationsScreen
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.screens.restaurant.MealDetailScreen
import com.example.ui.screens.restaurant.RestaurantDetailScreen
import com.example.ui.theme.CryptyTheme
import com.example.ui.viewmodel.CheckoutUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class CryptyDiscoveryAndLoyaltyEnhancementsTest {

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

    // 1. Restaurant reviews (repository + remote sync + UI)

    @Test
    fun `observeRestaurantReviews surfaces submitted local order review and remote reviews`() = runTest {
        repo.initializeOfflineCacheIfNeeded()
        val user = User("u_rev", "Chantal Kasongo", "+243819988776")
        prefs.saveSession("tok_rev", null, user)

        val restaurant = LikasiCatalogSeed.restaurants.first()
        val delivered = sampleOrder(
            id = "ord_rev_1",
            ref = "CRY-770011",
            userId = user.id,
            restaurantId = restaurant.id,
            restaurantName = restaurant.name,
            status = OrderStatus.LIVREE
        )
        db.orderDao().upsertOrder(delivered.toEntity())

        val revRes = repo.submitOrderReview(delivered.id, 5, 4, "Tilapia très frais à Panda !")
        assertTrue(revRes is RepoResult.Success)

        val localReviews = repo.observeRestaurantReviews(restaurant.id).first()
        assertEquals(1, localReviews.size)
        assertEquals("Chantal Kasongo", localReviews.first().authorName)
        assertEquals(5, localReviews.first().restaurantRating)
        assertEquals("Tilapia très frais à Panda !", localReviews.first().comment)

        // Verify remote review sync via MockWebServer
        val server = MockWebServer()
        server.start()
        try {
            prefs.setBackendMode(BackendMode.PRODUCTION_API)
            prefs.setApiBaseUrl(server.url("/").toString())
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(
                        """
                        [
                          {
                            "id": "rev_remote_1",
                            "order_id": "ord_remote_99",
                            "restaurant_id": "${restaurant.id}",
                            "author_name": "Benoît M.",
                            "restaurant_rating": 4,
                            "delivery_rating": 5,
                            "comment": "Livraison rapide au Centre-Ville",
                            "submitted_at_epoch_ms": 1730000000000
                          }
                        ]
                        """.trimIndent()
                    )
            )
            repo.refreshRestaurantReviews(restaurant.id)
            val combined = repo.observeRestaurantReviews(restaurant.id).first()
            assertEquals(2, combined.size)
            assertTrue(combined.any { it.authorName == "Benoît M." })
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `RestaurantDetailScreen displays reviews cards and empty state`() {
        val restaurant = LikasiCatalogSeed.restaurants.first()
        val meals = LikasiCatalogSeed.meals.filter { it.restaurantId == restaurant.id }
        val reviews = listOf(
            RestaurantReview(
                id = "rev_ui_1",
                orderId = "ord_ui_1",
                restaurantId = restaurant.id,
                authorName = "Patrick Mwamba",
                restaurantRating = 5,
                deliveryRating = 5,
                comment = "Poulet braisé excellent à Likasi !",
                submittedAtEpochMs = 1730000000000L
            )
        )

        composeRule.setContent {
            CryptyTheme {
                RestaurantDetailScreen(
                    restaurant = restaurant,
                    meals = meals,
                    cartItems = emptyList(),
                    isFavorite = false,
                    favoriteMealIds = emptySet(),
                    onBack = {},
                    onToggleFavoriteRestaurant = {},
                    onToggleFavoriteMeal = {},
                    onOpenMeal = {},
                    onQuickAddMeal = {},
                    onOpenCart = {},
                    reviews = reviews
                )
            }
        }

        composeRule.onNodeWithTag("restaurant_detail_lazy_column")
            .performScrollToNode(hasTestTag("restaurant_reviews_section"))
        composeRule.onNodeWithText("Avis des clients (1)").assertIsDisplayed()
        composeRule.onNodeWithTag("restaurant_review_card_rev_ui_1").assertIsDisplayed()
        composeRule.onNodeWithText("Poulet braisé excellent à Likasi !").assertIsDisplayed()
    }

    // 2. Explore sorting (rating, delivery time, lowest fee for neighborhood)

    @Test
    fun `ExploreScreen sorts by rating, shortest time, and neighborhood delivery fee`() {
        val rFast = LikasiCatalogSeed.restaurants[0].copy(
            id = "r_fast",
            name = "Express Kikula",
            rating = 4.2,
            estimatedDeliveryMinutes = "15 - 20 min",
            deliveryFeeCdf = 4500L
        )
        val rTop = LikasiCatalogSeed.restaurants[1].copy(
            id = "r_top",
            name = "Étoile Panda",
            rating = 4.9,
            estimatedDeliveryMinutes = "35 - 45 min",
            deliveryFeeCdf = 5000L
        )
        val rCheap = LikasiCatalogSeed.restaurants[2].copy(
            id = "r_cheap",
            name = "Cantine Centre",
            rating = 4.5,
            estimatedDeliveryMinutes = "25 - 30 min",
            deliveryFeeCdf = 2000L
        )

        val neighborhoodZones = listOf(
            DeliveryZone("Panda", 1500L, "20 - 30 min", isAvailable = true),
            DeliveryZone("Centre-Ville", 2500L, "15 - 25 min", isAvailable = true)
        )

        composeRule.setContent {
            CryptyTheme {
                var sortOpt by remember { mutableStateOf(ExploreSortOption.MEILLEURE_NOTE) }
                ExploreScreen(
                    searchQuery = "",
                    selectedCategory = FoodCategory.TOUT,
                    onlyOpen = false,
                    restaurants = listOf(rFast, rTop, rCheap),
                    meals = emptyList(),
                    favoriteRestaurantIds = emptySet(),
                    favoriteMealIds = emptySet(),
                    onSearchQueryChange = {},
                    onSelectCategory = {},
                    onToggleOnlyOpen = {},
                    onOpenRestaurant = {},
                    onOpenMeal = { _, _ -> },
                    onQuickAddMeal = { _, _ -> },
                    onToggleFavoriteRestaurant = {},
                    onToggleFavoriteMeal = {},
                    selectedNeighborhood = "Panda",
                    deliveryZones = neighborhoodZones,
                    sortOption = sortOpt,
                    onSelectSortOption = { sortOpt = it }
                )
            }
        }

        // MEILLEURE_NOTE puts Étoile Panda first
        composeRule.onNodeWithTag("explore_neighborhood_caption").assertIsDisplayed()
        composeRule.onNodeWithTag("explore_sort_DELAI_COURT").performClick()
        composeRule.onNodeWithText("Express Kikula").assertIsDisplayed()
        composeRule.onNodeWithTag("explore_sort_FRAIS_BAS").performClick()
        composeRule.onNodeWithTag("explore_lazy_column")
            .performScrollToNode(hasTestTag("restaurant_card_r_cheap"))
        composeRule.onNodeWithTag("restaurant_card_r_cheap").assertIsDisplayed()
    }

    // 3. Out-of-stock options/extras & 4. Complementary cart suggestions

    @Test
    fun `addToCart and validateCartForCheckout block out-of-stock options and extras`() = runTest {
        val restaurant = LikasiCatalogSeed.restaurants.first { it.isOpen }
        val oosChoice = MealOptionChoice("ch_oos", "Sauce Pondu", 0L, available = false)
        val okChoice = MealOptionChoice("ch_ok", "Sauce Tomate", 0L, available = true)
        val oosExtra = ExtraIngredient("ext_oos", "Frites maison", 1500L, available = false)
        val okExtra = ExtraIngredient("ext_ok", "Piment", 500L, available = true)
        val meal = Meal(
            id = "meal_stock_test",
            restaurantId = restaurant.id,
            name = "Tilapia Test",
            description = "Test gestion rupture",
            price = 12000L,
            image = "",
            drawableKey = "tilapia",
            category = "Poisson",
            available = true,
            options = listOf(MealOptionGroup("grp_sauce", "Sauce", required = true, choices = listOf(oosChoice, okChoice))),
            extras = listOf(oosExtra, okExtra)
        )
        db.catalogDao().upsertRestaurants(listOf(restaurant.toEntity()))
        db.catalogDao().upsertMeals(listOf(meal.toEntity()))

        // Direct attempt with unavailable option must fail
        val badOptionRes = repo.addToCart(
            meal = meal,
            restaurant = restaurant,
            quantity = 1,
            selectedOptions = mapOf("grp_sauce" to oosChoice),
            selectedExtras = emptyList(),
            specialInstructions = "",
            replaceExistingCart = false
        )
        assertTrue(badOptionRes is RepoResult.Error)

        // Direct attempt with unavailable extra must fail
        val badExtraRes = repo.addToCart(
            meal = meal,
            restaurant = restaurant,
            quantity = 1,
            selectedOptions = mapOf("grp_sauce" to okChoice),
            selectedExtras = listOf(oosExtra),
            specialInstructions = "",
            replaceExistingCart = false
        )
        assertTrue(badExtraRes is RepoResult.Error)

        // Add while available, then option goes out of stock in Room catalog
        val goodExtraMeal = meal.copy(
            extras = listOf(okExtra.copy(available = true))
        )
        db.catalogDao().upsertMeals(listOf(goodExtraMeal.toEntity()))
        val addRes = repo.addToCart(
            meal = goodExtraMeal,
            restaurant = restaurant,
            quantity = 1,
            selectedOptions = mapOf("grp_sauce" to okChoice),
            selectedExtras = listOf(okExtra),
            specialInstructions = "",
            replaceExistingCart = false
        )
        assertTrue(addRes is RepoResult.Success)

        // Simulate restaurant marking okExtra out of stock
        val updatedMeal = goodExtraMeal.copy(
            extras = listOf(okExtra.copy(available = false))
        )
        db.catalogDao().upsertMeals(listOf(updatedMeal.toEntity()))

        val cart = repo.cartItems.first()
        val valRes = repo.validateCartForCheckout(cart, restaurant, null, "Centre-Ville")
        assertTrue(valRes is RepoResult.Success)
        val summary = (valRes as RepoResult.Success).data
        assertFalse(summary.valid)
        assertTrue(meal.id in summary.unavailableMealIds)
    }

    @Test
    fun `MealDetailScreen disables unavailable choices and extras`() {
        val restaurant = LikasiCatalogSeed.restaurants.first { it.isOpen }
        val oosChoice = MealOptionChoice("ch_oos_ui", "Accompagnement Fufu", 0L, available = false)
        val okChoice = MealOptionChoice("ch_ok_ui", "Accompagnement Riz", 0L, available = true)
        val oosExtra = ExtraIngredient("ext_oos_ui", "Avocat frais", 2000L, available = false)
        val meal = Meal(
            id = "meal_ui_stock",
            restaurantId = restaurant.id,
            name = "Brochettes Mixtes",
            description = "Avec choix et suppléments",
            price = 14000L,
            image = "",
            drawableKey = "poulet",
            category = "Viande",
            available = true,
            options = listOf(MealOptionGroup("grp_acc", "Accompagnement", required = true, choices = listOf(oosChoice, okChoice))),
            extras = listOf(oosExtra)
        )

        composeRule.setContent {
            CryptyTheme {
                MealDetailScreen(
                    meal = meal,
                    restaurant = restaurant,
                    isFavorite = false,
                    onBack = {},
                    onToggleFavorite = {},
                    onAddToCart = { _, _, _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("option_choice_unavailable_ch_oos_ui", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("option_choice_ch_oos_ui").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("option_choice_ch_ok_ui").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithTag("extra_unavailable_ext_oos_ui", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("extra_checkbox_ext_oos_ui").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `CartScreen flags stock conflict and renders complementary suggestions with quick add`() {
        val restaurant = LikasiCatalogSeed.restaurants.first { it.isOpen }
        val mainMeal = LikasiCatalogSeed.meals.first { it.restaurantId == restaurant.id && it.available }
        val drinkSuggestion = Meal(
            id = "meal_sugg_drink",
            restaurantId = restaurant.id,
            name = "Jus de Mangue Frais",
            description = "Pressé le matin à Likasi",
            price = 2500L,
            image = "",
            drawableKey = "hero_promo",
            category = "Boissons",
            available = true
        )
        val liveOutOfStock = mainMeal.copy(available = false)
        val cartItem = CartItem(
            id = "ci_1",
            meal = mainMeal,
            restaurantId = restaurant.id,
            restaurantName = restaurant.name,
            quantity = 1
        )
        var addedSuggestionId: String? = null

        composeRule.setContent {
            CryptyTheme {
                CartScreen(
                    cartItems = listOf(cartItem),
                    restaurant = restaurant,
                    checkoutState = CheckoutUiState(),
                    onBack = {},
                    onUpdateQuantity = { _, _ -> },
                    onRemoveItem = {},
                    onUpdateOptions = { _, _, _, _ -> },
                    onApplyPromo = {},
                    onClearCart = {},
                    onProceedToCheckout = {},
                    onBrowseRestaurants = {},
                    allMeals = listOf(liveOutOfStock, drinkSuggestion),
                    onAddSuggestion = { meal, _ -> addedSuggestionId = meal.id }
                )
            }
        }

        composeRule.onNodeWithTag("cart_stock_alert_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("cart_item_stock_warning_ci_1").assertIsDisplayed()
        composeRule.onNodeWithTag("proceed_to_checkout_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("cart_lazy_column").performScrollToNode(hasTestTag("cart_complementary_suggestions"))
        composeRule.onNodeWithTag("cart_complementary_suggestions").assertIsDisplayed()
        composeRule.onNodeWithTag("cart_suggestion_add_meal_sugg_drink").performClick()
        assertEquals("meal_sugg_drink", addedSuggestionId)
    }

    // 5. Orders search & status filter chips

    @Test
    fun `OrdersScreen filters orders by CRY reference, restaurant name, and status chip`() {
        val oActive = sampleOrder(
            id = "o_act",
            ref = "CRY-111222",
            userId = "u1",
            restaurantId = "r1",
            restaurantName = "Le Brasero de Panda",
            status = OrderStatus.EN_PREPARATION
        )
        val oDelivered = sampleOrder(
            id = "o_deliv",
            ref = "CRY-888999",
            userId = "u1",
            restaurantId = "r2",
            restaurantName = "Likasi Smash & Pizza",
            status = OrderStatus.LIVREE
        )
        val oCancelled = sampleOrder(
            id = "o_canc",
            ref = "CRY-333444",
            userId = "u1",
            restaurantId = "r3",
            restaurantName = "Chez Maman Kankolongo",
            status = OrderStatus.ANNULEE
        )

        composeRule.setContent {
            CryptyTheme {
                OrdersScreen(
                    orders = listOf(oActive, oDelivered, oCancelled),
                    onOpenOrderTracking = {},
                    onReorder = {},
                    onBrowseRestaurants = {}
                )
            }
        }

        // Filter by Livrées chip directly
        composeRule.onNodeWithTag("orders_status_filter_LIVREES").performClick()
        composeRule.onNodeWithTag("order_card_o_deliv").assertIsDisplayed()

        // Switch back to Tous & search by CRY- reference
        composeRule.onNodeWithTag("orders_status_filter_TOUTES").performClick()
        composeRule.onNodeWithTag("orders_search_input").performTextInput("CRY-333")
        composeRule.onNodeWithTag("order_card_o_canc").assertIsDisplayed()
    }

    // 6. Loyalty & Likasi referral program

    @Test
    fun `loyalty points earned on delivered orders, referral code and point redemption apply delivery discount`() = runTest {
        repo.initializeOfflineCacheIfNeeded()
        val user = User("u_loyal", "Mireille Katanga", "+243817654321")
        prefs.saveSession("tok_loyal", null, user)

        val restaurant = LikasiCatalogSeed.restaurants.first { it.isOpen }
        val meal = LikasiCatalogSeed.meals.first { it.restaurantId == restaurant.id && it.available }
        val address = Address(
            id = "addr_loyal",
            userId = user.id,
            label = "Bureau",
            neighborhood = "Centre-Ville", // fee = 2500 CDF
            avenue = "Av. Kamanyola",
            landmark = "En face de la mairie",
            phoneNumber = user.phoneNumber,
            isDefault = true
        )

        // Seed two delivered orders totaling 90 000 CDF subtotal -> 90 pts
        val d1 = sampleOrder("ord_d1", "CRY-100001", user.id, restaurant.id, restaurant.name, OrderStatus.LIVREE, subtotalCdf = 45_000L)
        val d2 = sampleOrder("ord_d2", "CRY-100002", user.id, restaurant.id, restaurant.name, OrderStatus.LIVREE, subtotalCdf = 45_000L)
        db.orderDao().upsertOrders(listOf(d1.toEntity(), d2.toEntity()))

        val initialLoyalty = repo.loyaltySummary.first()
        assertEquals(90, initialLoyalty.pointsBalance)
        assertEquals("CRYPTY-4321", initialLoyalty.referralCode)
        assertFalse(initialLoyalty.canRedeemPoints)

        // Reject self-referral
        val selfErr = repo.applyReferralCode("CRYPTY-4321")
        assertTrue(selfErr is RepoResult.Error)

        // Apply friend's code -> +20 bonus pts (total 110 -> canRedeemPoints) & -1500 CDF referral delivery reward
        val refOk = repo.applyReferralCode("CRYPTY-9999")
        assertTrue(refOk is RepoResult.Success)
        val afterReferral = repo.loyaltySummary.first()
        assertEquals(110, afterReferral.pointsBalance)
        assertEquals(1500L, afterReferral.referralDiscountAvailableCdf)
        assertTrue(afterReferral.canRedeemPoints)

        // Add meal to cart and validate with both referral + 100 pts redemption capped at delivery fee (2500 CDF)
        repo.addToCart(meal, restaurant, 1, emptyMap(), emptyList(), "", false)
        val cart = repo.cartItems.first()
        val valRes = repo.validateCartForCheckout(
            items = cart,
            restaurant = restaurant,
            promoCode = null,
            deliveryNeighborhood = "Centre-Ville",
            redeemLoyaltyPoints = true
        )
        assertTrue(valRes is RepoResult.Success)
        val summary = (valRes as RepoResult.Success).data
        assertEquals(2500L, summary.deliveryFeeCdf)
        assertEquals(2500L, summary.loyaltyDiscountCdf) // 1500 referral + 1000 remaining of delivery fee

        // Submit order consumes referral reward & deducts 100 pts
        val orderRes = repo.submitOrder(
            idempotencyKey = "idem_loyal_1",
            items = cart,
            restaurant = restaurant,
            address = address,
            contactPhone = user.phoneNumber,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            promoCode = null,
            validationSummary = summary,
            redeemLoyaltyPoints = true
        )
        assertTrue(orderRes is RepoResult.Success)

        val postOrderLoyalty = repo.loyaltySummary.first()
        assertEquals(10, postOrderLoyalty.pointsBalance)
        assertEquals(0L, postOrderLoyalty.referralDiscountAvailableCdf)
    }

    @Test
    fun `ProfileScreen and CheckoutScreen display loyalty balance, referral activation and points switch`() {
        val user = User("u_ui", "David Kabamba", "+243811112233")
        val summary = LoyaltySummary(
            pointsBalance = 120,
            deliveredOrdersCount = 3,
            referralCode = "CRYPTY-2233",
            appliedReferralCode = null,
            referralDiscountAvailableCdf = 0L
        )
        var appliedCode: String? = null

        composeRule.setContent {
            CryptyTheme {
                ProfileScreen(
                    user = user,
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
                    loyaltySummary = summary,
                    onApplyReferralCode = { appliedCode = it }
                )
            }
        }

        composeRule.onNodeWithTag("profile_loyalty_card").assertIsDisplayed()
        composeRule.onNodeWithTag("loyalty_points_balance").assertTextContains("120 pts")
        composeRule.onNodeWithTag("referral_code_input").performTextInput("CRYPTY-8888")
        composeRule.onNodeWithTag("apply_referral_button").performClick()
        assertEquals("CRYPTY-8888", appliedCode)
    }

    @Test
    fun `CheckoutScreen toggles loyalty points switch`() {
        val restaurant = LikasiCatalogSeed.restaurants.first { it.isOpen }
        val meal = LikasiCatalogSeed.meals.first { it.restaurantId == restaurant.id && it.available }
        val cartItem = CartItem("ci_loy", meal, restaurant.id, restaurant.name, 1)
        val summary = LoyaltySummary(
            pointsBalance = 120,
            deliveredOrdersCount = 3,
            referralCode = "CRYPTY-2233",
            appliedReferralCode = "CRYPTY-8888",
            referralDiscountAvailableCdf = 1500L
        )
        var redeemedToggled: Boolean? = null

        composeRule.setContent {
            CryptyTheme {
                CheckoutScreen(
                    cartItems = listOf(cartItem),
                    restaurant = restaurant,
                    selectedAddress = Address(
                        id = "a1",
                        userId = "u1",
                        label = "Maison",
                        neighborhood = "Centre-Ville",
                        avenue = "Av. 1",
                        landmark = "Repère",
                        phoneNumber = "+243811112233",
                        isDefault = true
                    ),
                    userPhone = "+243811112233",
                    backendConfig = BackendConfig(),
                    checkoutState = CheckoutUiState(),
                    onBack = {},
                    onChangeAddress = {},
                    onSelectPaymentMethod = {},
                    onRevalidateCart = {},
                    onConfirmOrder = {},
                    loyaltySummary = summary,
                    onToggleRedeemLoyalty = { redeemedToggled = it }
                )
            }
        }

        composeRule.onNodeWithTag("checkout_lazy_column").performScrollToNode(hasTestTag("checkout_loyalty_card"))
        composeRule.onNodeWithTag("checkout_loyalty_card").assertIsDisplayed()
        composeRule.onNodeWithTag("checkout_redeem_points_switch").performClick()
        assertEquals(true, redeemedToggled)
    }

    // 7. Abandoned cart reminder (DataStore timestamps + NotificationsScreen switch)

    @Test
    fun `checkAndTriggerAbandonedCartReminder triggers once per idle cart update and respects settings`() = runTest {
        val restaurant = LikasiCatalogSeed.restaurants.first { it.isOpen }
        val meal = LikasiCatalogSeed.meals.first { it.restaurantId == restaurant.id && it.available }
        val item = CartItem("ci_rem", meal, restaurant.id, restaurant.name, 2)

        val updatedAt = 1_730_000_000_000L
        cartDataStore.saveCartItems(listOf(item), updatedAtEpochMs = updatedAt)

        // Too soon (only 5 minutes elapsed < 30 min threshold)
        val tooSoon = repo.checkAndTriggerAbandonedCartReminder(
            idleThresholdMs = 30 * 60 * 1000L,
            nowEpochMs = updatedAt + 5 * 60 * 1000L
        )
        assertNull(tooSoon)

        // After 35 minutes -> triggers discreet notification + AppNotification record
        val triggered = repo.checkAndTriggerAbandonedCartReminder(
            idleThresholdMs = 30 * 60 * 1000L,
            nowEpochMs = updatedAt + 35 * 60 * 1000L
        )
        assertNotNull(triggered)
        assertEquals(2, triggered!!.first)
        assertEquals(restaurant.name, triggered.second)

        val notifs = repo.notifications.first()
        assertTrue(notifs.any { it.type == "cart_reminder" })

        // Does not duplicate for the same cart update timestamp
        val duplicate = repo.checkAndTriggerAbandonedCartReminder(
            idleThresholdMs = 30 * 60 * 1000L,
            nowEpochMs = updatedAt + 60 * 60 * 1000L
        )
        assertNull(duplicate)

        // Respects disabled setting even on new cart activity
        repo.updateNotificationSettings(orderUpdates = true, promotions = true, cartReminders = false)
        cartDataStore.saveCartItems(listOf(item), updatedAtEpochMs = updatedAt + 90 * 60 * 1000L)
        val disabledRes = repo.checkAndTriggerAbandonedCartReminder(
            idleThresholdMs = 30 * 60 * 1000L,
            nowEpochMs = updatedAt + 130 * 60 * 1000L
        )
        assertNull(disabledRes)
    }

    @Test
    fun `NotificationsScreen toggles cart reminder preference`() {
        var lastCartReminderValue: Boolean? = null

        composeRule.setContent {
            CryptyTheme {
                var settings by remember { mutableStateOf(NotificationSettings(cartRemindersEnabled = true)) }
                NotificationsScreen(
                    notifications = emptyList(),
                    settings = settings,
                    onBack = {},
                    onMarkRead = {},
                    onMarkAllRead = {},
                    onUpdateSettings = { ord, promo, cart ->
                        lastCartReminderValue = cart
                        settings = NotificationSettings(ord, promo, cart)
                    }
                )
            }
        }

        composeRule.onNodeWithTag("notif_cart_reminder_switch").performClick()
        assertEquals(false, lastCartReminderValue)
    }

    private fun sampleOrder(
        id: String,
        ref: String,
        userId: String,
        restaurantId: String,
        restaurantName: String,
        status: OrderStatus,
        subtotalCdf: Long = 15000L,
        review: OrderReview? = null
    ): Order = Order(
        id = id,
        reference = ref,
        restaurantId = restaurantId,
        userId = userId,
        items = listOf(OrderItemSnapshot("m1", "Poulet Braisé", 1, subtotalCdf)),
        subtotal = subtotalCdf,
        deliveryFee = 2500L,
        total = subtotalCdf + 2500L + 500L,
        paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
        paymentStatus = if (status == OrderStatus.LIVREE) PaymentStatus.PAID else PaymentStatus.CASH_DUE,
        orderStatus = status,
        deliveryAddress = Address(
            id = "a1",
            userId = userId,
            label = "Domicile",
            neighborhood = "Centre-Ville",
            avenue = "Av. du Marché",
            landmark = "En face de la pharmacie",
            phoneNumber = "+243810000000"
        ),
        createdAt = 1730000000000L,
        restaurantName = restaurantName,
        review = review
    )
}
