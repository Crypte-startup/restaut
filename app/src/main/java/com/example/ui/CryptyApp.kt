package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.adaptive.ProvideCryptyWidthClass
import com.example.ui.components.CartReplacementDialog
import com.example.ui.components.FloatingCartSummaryBar
import com.example.ui.navigation.CryptyRoute
import com.example.ui.screens.address.AddressManagementScreen
import com.example.ui.screens.auth.OtpVerificationScreen
import com.example.ui.screens.auth.PhoneAuthScreen
import com.example.ui.screens.auth.ProfileCreationScreen
import com.example.ui.screens.auth.WelcomeScreen
import com.example.ui.screens.cart.CartScreen
import com.example.ui.screens.cart.CheckoutScreen
import com.example.ui.screens.explore.ExploreScreen
import com.example.ui.screens.favorites.FavoritesScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.orders.OrderTrackingScreen
import com.example.ui.screens.orders.OrdersScreen
import com.example.ui.screens.profile.LegalScreen
import com.example.ui.screens.profile.NotificationsScreen
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.screens.profile.SupportScreen
import com.example.ui.screens.restaurant.MealDetailScreen
import com.example.ui.screens.restaurant.RestaurantDetailScreen
import com.example.ui.theme.CryptyCharcoalMuted
import com.example.ui.theme.CryptyOrange
import com.example.ui.theme.CryptyOrangeContainer
import com.example.ui.viewmodel.CachedRestaurantMenu
import com.example.ui.viewmodel.CryptyViewModel
import com.example.ui.viewmodel.UiEvent

private data class BottomTabItem(
    val route: CryptyRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val bottomTabs = listOf(
    BottomTabItem(CryptyRoute.Home, "Accueil", Icons.Filled.Home, Icons.Outlined.Home, "tab_accueil"),
    BottomTabItem(CryptyRoute.Explore, "Explorer", Icons.Filled.Explore, Icons.Outlined.Explore, "tab_explorer"),
    BottomTabItem(CryptyRoute.Favorites, "Favoris", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder, "tab_favoris"),
    BottomTabItem(CryptyRoute.Orders, "Commandes", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong, "tab_commandes"),
    BottomTabItem(CryptyRoute.Profile, "Profil", Icons.Filled.Person, Icons.Outlined.Person, "tab_profil")
)

@Composable
fun CryptyApp(
    viewModel: CryptyViewModel,
    pendingNotificationOrderId: String? = null,
    onConsumeNotificationOrderId: () -> Unit = {}
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val backendMode by viewModel.backendMode.collectAsStateWithLifecycle()
    val apiBaseUrl by viewModel.apiBaseUrl.collectAsStateWithLifecycle()
    val backendConfig by viewModel.backendConfig.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val restaurants by viewModel.restaurants.collectAsStateWithLifecycle()
    val allMeals by viewModel.allMeals.collectAsStateWithLifecycle()
    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val addresses by viewModel.addresses.collectAsStateWithLifecycle()
    val selectedAddress by viewModel.selectedAddress.collectAsStateWithLifecycle()
    val selectedAddressId by viewModel.selectedAddressId.collectAsStateWithLifecycle()
    val orders by viewModel.orders.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val notificationSettings by viewModel.notificationSettings.collectAsStateWithLifecycle()
    val fcmToken by viewModel.fcmToken.collectAsStateWithLifecycle()
    val favoriteRestaurantIds by viewModel.favoriteRestaurantIds.collectAsStateWithLifecycle()
    val favoriteMealIds by viewModel.favoriteMealIds.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val onlyOpen by viewModel.onlyOpenRestaurants.collectAsStateWithLifecycle()
    val exploreSortOption by viewModel.exploreSortOption.collectAsStateWithLifecycle()
    val loyaltySummary by viewModel.loyaltySummary.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val pendingReplacement by viewModel.pendingReplacement.collectAsStateWithLifecycle()
    val checkoutState by viewModel.checkoutState.collectAsStateWithLifecycle()
    val isUploadingAvatar by viewModel.isUploadingAvatar.collectAsStateWithLifecycle()
    val trackingSyncState by viewModel.trackingSyncState.collectAsStateWithLifecycle()
    val activeOrders = remember(orders) { orders.filter { !it.orderStatus.isTerminal } }

    val startDestination: CryptyRoute = remember {
        if (currentUser != null) CryptyRoute.Home else CryptyRoute.Welcome
    }

    val appLifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(appLifecycleOwner) {
        appLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.checkAbandonedCartReminder()
        }
    }

    LaunchedEffect(pendingNotificationOrderId, currentUser?.id) {
        val targetOrderId = pendingNotificationOrderId
        if (!targetOrderId.isNullOrBlank() && currentUser != null) {
            navController.navigate(CryptyRoute.OrderTracking(targetOrderId)) {
                launchSingleTop = true
            }
            onConsumeNotificationOrderId()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.text)
                is UiEvent.NavigateToMainHome -> {
                    navController.navigate(CryptyRoute.Home) {
                        popUpTo(0) { inclusive = true }
                    }
                }
                is UiEvent.NavigateToProfileCreation -> {
                    navController.navigate(CryptyRoute.ProfileSetup)
                }
                is UiEvent.NavigateToWelcome -> {
                    navController.navigate(CryptyRoute.Welcome) {
                        popUpTo(0) { inclusive = true }
                    }
                }
                is UiEvent.NavigateToOrderTracking -> {
                    navController.navigate(CryptyRoute.OrderTracking(event.orderId)) {
                        popUpTo(CryptyRoute.Home) { inclusive = false }
                    }
                }
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isMainTab = currentDestination != null && (
        currentDestination.hasRoute<CryptyRoute.Home>() ||
            currentDestination.hasRoute<CryptyRoute.Explore>() ||
            currentDestination.hasRoute<CryptyRoute.Favorites>() ||
            currentDestination.hasRoute<CryptyRoute.Orders>() ||
            currentDestination.hasRoute<CryptyRoute.Profile>()
        )

    fun switchTab(route: CryptyRoute) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    ProvideCryptyWidthClass(modifier = Modifier.fillMaxSize()) { widthClass ->
        val showRail = isMainTab && widthClass.isTabletOrWide
        val showBottomNav = isMainTab && !widthClass.isTabletOrWide

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showBottomNav) {
                    Column {
                        if (cartItems.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                FloatingCartSummaryBar(
                                    cartItems = cartItems,
                                    onClick = { navController.navigate(CryptyRoute.Cart) }
                                )
                            }
                        }
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            bottomTabs.forEach { tab ->
                                val selected = when (tab.route) {
                                    CryptyRoute.Home -> currentDestination?.hasRoute<CryptyRoute.Home>() == true
                                    CryptyRoute.Explore -> currentDestination?.hasRoute<CryptyRoute.Explore>() == true
                                    CryptyRoute.Favorites -> currentDestination?.hasRoute<CryptyRoute.Favorites>() == true
                                    CryptyRoute.Orders -> currentDestination?.hasRoute<CryptyRoute.Orders>() == true
                                    CryptyRoute.Profile -> currentDestination?.hasRoute<CryptyRoute.Profile>() == true
                                    else -> false
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { switchTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = CryptyOrange,
                                        selectedTextColor = CryptyOrange,
                                        indicatorColor = CryptyOrangeContainer,
                                        unselectedIconColor = CryptyCharcoalMuted,
                                        unselectedTextColor = CryptyCharcoalMuted
                                    ),
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize()) {
                if (showRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(top = innerPadding.calculateTopPadding())
                            .testTag("crypty_navigation_rail"),
                        header = {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Surface(
                                    color = CryptyOrange,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "C",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                                if (cartItems.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    val totalQty = cartItems.sumOf { it.quantity }
                                    FloatingActionButton(
                                        onClick = { navController.navigate(CryptyRoute.Cart) },
                                        containerColor = CryptyOrange,
                                        contentColor = Color.White,
                                        modifier = Modifier.testTag("rail_cart_fab")
                                    ) {
                                        BadgedBox(
                                            badge = {
                                                Badge { Text("$totalQty") }
                                            }
                                        ) {
                                            Icon(Icons.Filled.ShoppingBag, contentDescription = "Ouvrir le panier")
                                        }
                                    }
                                }
                            }
                        }
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = when (tab.route) {
                                CryptyRoute.Home -> currentDestination?.hasRoute<CryptyRoute.Home>() == true
                                CryptyRoute.Explore -> currentDestination?.hasRoute<CryptyRoute.Explore>() == true
                                CryptyRoute.Favorites -> currentDestination?.hasRoute<CryptyRoute.Favorites>() == true
                                CryptyRoute.Orders -> currentDestination?.hasRoute<CryptyRoute.Orders>() == true
                                CryptyRoute.Profile -> currentDestination?.hasRoute<CryptyRoute.Profile>() == true
                                else -> false
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { switchTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CryptyOrange,
                                    selectedTextColor = CryptyOrange,
                                    indicatorColor = CryptyOrangeContainer,
                                    unselectedIconColor = CryptyCharcoalMuted,
                                    unselectedTextColor = CryptyCharcoalMuted
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                    VerticalDivider(modifier = Modifier.width(1.dp))
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = startDestination,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = if (showBottomNav) innerPadding.calculateBottomPadding() else 0.dp)
                    ) {
            // --- Auth Flow ---
            composable<CryptyRoute.Welcome> {
                WelcomeScreen(
                    onLoginClick = { navController.navigate(CryptyRoute.PhoneAuth(isRegister = false)) },
                    onRegisterClick = { navController.navigate(CryptyRoute.PhoneAuth(isRegister = true)) },
                    onDevPreviewClick = { viewModel.enterDevelopmentPreview() }
                )
            }

            composable<CryptyRoute.PhoneAuth> { entry ->
                val args = entry.toRoute<CryptyRoute.PhoneAuth>()
                PhoneAuthScreen(
                    isRegister = args.isRegister,
                    authState = authState,
                    onBack = { navController.popBackStack() },
                    onSubmitPhone = { phone, fullName, email ->
                        viewModel.requestOtp(
                            rawPhone = phone,
                            purpose = if (args.isRegister) "register" else "login",
                            fullName = fullName,
                            email = email
                        ) {
                            navController.navigate(CryptyRoute.OtpVerify)
                        }
                    },
                    onClearError = { viewModel.clearAuthError() }
                )
            }

            composable<CryptyRoute.OtpVerify> {
                OtpVerificationScreen(
                    authState = authState,
                    onBack = { navController.popBackStack() },
                    onVerifyOtp = { code -> viewModel.verifyOtp(code) },
                    onResendOtp = {
                        val sess = authState.otpSession
                        if (sess != null) {
                            viewModel.requestOtp(
                                rawPhone = sess.phoneNumber,
                                purpose = "login",
                                fullName = authState.pendingFullName,
                                email = authState.pendingEmail
                            ) {}
                        }
                    }
                )
            }

            composable<CryptyRoute.ProfileSetup> {
                ProfileCreationScreen(
                    currentPhone = currentUser?.phoneNumber ?: "+243",
                    onSaveProfile = { name, email ->
                        viewModel.updateProfile(name, email, currentUser?.profileImage) {
                            navController.navigate(CryptyRoute.Home) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    }
                )
            }

            // --- Main 5 Tabs ---
            composable<CryptyRoute.Home> {
                LaunchedEffect(activeOrders.isNotEmpty()) {
                    if (activeOrders.isNotEmpty()) {
                        viewModel.refreshActiveOrdersQuietly()
                    }
                }
                HomeScreen(
                    user = currentUser,
                    selectedAddress = selectedAddress,
                    restaurants = restaurants,
                    meals = allMeals,
                    selectedCategory = selectedCategory,
                    favoriteRestaurantIds = favoriteRestaurantIds,
                    unreadNotificationCount = unreadCount,
                    backendConfig = backendConfig,
                    backendMode = backendMode,
                    isSyncing = isSyncing,
                    onSelectCategory = viewModel::selectCategory,
                    onOpenAddressSelector = { navController.navigate(CryptyRoute.AddressManagement) },
                    onOpenNotifications = { navController.navigate(CryptyRoute.Notifications) },
                    onOpenProfile = { switchTab(CryptyRoute.Profile) },
                    onOpenSearch = { switchTab(CryptyRoute.Explore) },
                    onOpenRestaurant = { restId -> navController.navigate(CryptyRoute.RestaurantDetail(restId)) },
                    onOpenMeal = { mealId, restId -> navController.navigate(CryptyRoute.MealDetail(mealId, restId)) },
                    onQuickAddMeal = { meal, rest -> viewModel.addToCart(meal, rest, 1) },
                    onToggleFavoriteRestaurant = viewModel::toggleFavoriteRestaurant,
                    activeOrders = activeOrders,
                    onOpenOrderTracking = { orderId -> navController.navigate(CryptyRoute.OrderTracking(orderId)) },
                    modifier = Modifier.padding(top = innerPadding.calculateTopPadding())
                )
            }

            composable<CryptyRoute.Explore> {
                ExploreScreen(
                    searchQuery = searchQuery,
                    selectedCategory = selectedCategory,
                    onlyOpen = onlyOpen,
                    restaurants = restaurants,
                    meals = allMeals,
                    favoriteRestaurantIds = favoriteRestaurantIds,
                    favoriteMealIds = favoriteMealIds,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onSelectCategory = viewModel::selectCategory,
                    onToggleOnlyOpen = viewModel::toggleOnlyOpenRestaurants,
                    onOpenRestaurant = { restId -> navController.navigate(CryptyRoute.RestaurantDetail(restId)) },
                    onOpenMeal = { mealId, restId -> navController.navigate(CryptyRoute.MealDetail(mealId, restId)) },
                    onQuickAddMeal = { meal, rest -> viewModel.addToCart(meal, rest, 1) },
                    onToggleFavoriteRestaurant = viewModel::toggleFavoriteRestaurant,
                    onToggleFavoriteMeal = viewModel::toggleFavoriteMeal,
                    modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                    selectedNeighborhood = selectedAddress?.neighborhood,
                    deliveryZones = backendConfig.deliveryZones,
                    sortOption = exploreSortOption,
                    onSelectSortOption = viewModel::updateExploreSortOption
                )
            }

            composable<CryptyRoute.Favorites> {
                FavoritesScreen(
                    restaurants = restaurants,
                    meals = allMeals,
                    favoriteRestaurantIds = favoriteRestaurantIds,
                    favoriteMealIds = favoriteMealIds,
                    onToggleFavoriteRestaurant = viewModel::toggleFavoriteRestaurant,
                    onToggleFavoriteMeal = viewModel::toggleFavoriteMeal,
                    onOpenRestaurant = { restId -> navController.navigate(CryptyRoute.RestaurantDetail(restId)) },
                    onOpenMeal = { mealId, restId -> navController.navigate(CryptyRoute.MealDetail(mealId, restId)) },
                    onQuickAddMeal = { meal, rest -> viewModel.addToCart(meal, rest, 1) },
                    onExploreClick = { switchTab(CryptyRoute.Explore) },
                    modifier = Modifier.padding(top = innerPadding.calculateTopPadding())
                )
            }

            composable<CryptyRoute.Orders> {
                OrdersScreen(
                    orders = orders,
                    onOpenOrderTracking = { orderId -> navController.navigate(CryptyRoute.OrderTracking(orderId)) },
                    onReorder = { order ->
                        viewModel.reorder(order)
                        navController.navigate(CryptyRoute.Cart)
                    },
                    onBrowseRestaurants = { switchTab(CryptyRoute.Home) },
                    modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                    onRefreshOrder = { oid -> viewModel.refreshOrder(oid) },
                    onCancelOrder = viewModel::cancelOrder,
                    onContactSupportForOrder = { oid -> navController.navigate(CryptyRoute.Support(oid)) },
                    onSubmitReview = viewModel::submitOrderReview,
                    onShareReceiptText = { viewModel.shareReceiptText(context, it) },
                    onExportReceiptPdf = { viewModel.exportReceiptPdf(context, it) },
                    lastSyncedEpochMs = trackingSyncState.lastSyncedEpochMs,
                    isRefreshing = trackingSyncState.isRefreshing,
                    onContactWhatsAppSupport = { ord -> viewModel.openWhatsAppSupport(context, ord) },
                    onDeleteHistoryOrder = viewModel::deleteOrderHistoryEntry
                )
            }

            composable<CryptyRoute.Profile> {
                ProfileScreen(
                    user = currentUser,
                    backendMode = backendMode,
                    apiBaseUrl = apiBaseUrl,
                    isUploadingAvatar = isUploadingAvatar,
                    onUpdateProfile = { name, email, img -> viewModel.updateProfile(name, email, img) },
                    onUploadProfilePhoto = viewModel::uploadProfilePhoto,
                    onOpenAddresses = { navController.navigate(CryptyRoute.AddressManagement) },
                    onOpenOrders = { switchTab(CryptyRoute.Orders) },
                    onOpenFavorites = { switchTab(CryptyRoute.Favorites) },
                    onOpenNotifications = { navController.navigate(CryptyRoute.Notifications) },
                    onOpenSupport = { navController.navigate(CryptyRoute.Support(null)) },
                    onOpenPrivacy = { navController.navigate(CryptyRoute.Legal("privacy")) },
                    onOpenTerms = { navController.navigate(CryptyRoute.Legal("terms")) },
                    onUpdateBackendConfig = viewModel::updateBackendSettings,
                    onLogout = viewModel::logout,
                    onDeleteAccount = viewModel::deleteAccount,
                    modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                    loyaltySummary = loyaltySummary,
                    onApplyReferralCode = viewModel::applyReferralCode,
                    onShareReferralCode = { code -> viewModel.shareReferralCode(context, code) },
                    onContactSupportWhatsApp = { viewModel.openWhatsAppSupport(context) }
                )
            }

            // --- Detail & Transactional Screens ---
            composable<CryptyRoute.RestaurantDetail> { entry ->
                val args = entry.toRoute<CryptyRoute.RestaurantDetail>()
                val restaurant by viewModel.observeRestaurant(args.restaurantId).collectAsStateWithLifecycle(initialValue = null)
                val initialCached = remember(args.restaurantId) {
                    viewModel.menuCache.value[args.restaurantId] ?: CachedRestaurantMenu(args.restaurantId)
                }
                val cachedMenu by viewModel.observeCachedMenu(args.restaurantId).collectAsStateWithLifecycle(
                    initialValue = initialCached
                )
                val reviews by viewModel.observeRestaurantReviews(args.restaurantId).collectAsStateWithLifecycle(initialValue = emptyList())
                LaunchedEffect(args.restaurantId) {
                    viewModel.loadRestaurantMenu(args.restaurantId)
                    viewModel.refreshRestaurantReviews(args.restaurantId)
                }
                RestaurantDetailScreen(
                    restaurant = restaurant,
                    meals = cachedMenu.meals,
                    cartItems = cartItems,
                    isFavorite = args.restaurantId in favoriteRestaurantIds,
                    favoriteMealIds = favoriteMealIds,
                    onBack = { navController.popBackStack() },
                    onToggleFavoriteRestaurant = { viewModel.toggleFavoriteRestaurant(args.restaurantId) },
                    onToggleFavoriteMeal = viewModel::toggleFavoriteMeal,
                    onOpenMeal = { mealId -> navController.navigate(CryptyRoute.MealDetail(mealId, args.restaurantId)) },
                    onQuickAddMeal = { meal ->
                        if (restaurant != null) viewModel.addToCart(meal, restaurant!!, 1)
                    },
                    onOpenCart = { navController.navigate(CryptyRoute.Cart) },
                    reviews = reviews,
                    menuCacheState = cachedMenu,
                    onRefreshMenu = { viewModel.loadRestaurantMenu(args.restaurantId, forceRefresh = true) }
                )
            }

            composable<CryptyRoute.MealDetail> { entry ->
                val args = entry.toRoute<CryptyRoute.MealDetail>()
                val restaurant = restaurants.firstOrNull { it.id == args.restaurantId }
                val meal = allMeals.firstOrNull { it.id == args.mealId }
                MealDetailScreen(
                    meal = meal,
                    restaurant = restaurant,
                    isFavorite = args.mealId in favoriteMealIds,
                    onBack = { navController.popBackStack() },
                    onToggleFavorite = { viewModel.toggleFavoriteMeal(args.mealId) },
                    onAddToCart = { qty, opts, extras, instr ->
                        if (meal != null && restaurant != null) {
                            viewModel.addToCart(meal, restaurant, qty, opts, extras, instr)
                            navController.popBackStack()
                        }
                    }
                )
            }

            composable<CryptyRoute.Cart> {
                val restId = cartItems.firstOrNull()?.restaurantId
                val restaurant = restaurants.firstOrNull { it.id == restId }
                CartScreen(
                    cartItems = cartItems,
                    restaurant = restaurant,
                    selectedAddress = selectedAddress,
                    checkoutState = checkoutState,
                    onBack = { navController.popBackStack() },
                    onUpdateQuantity = viewModel::updateCartQuantity,
                    onRemoveItem = viewModel::removeCartItem,
                    onUpdateOptions = viewModel::updateCartItemOptions,
                    onApplyPromo = { code -> viewModel.prepareCheckout(code) },
                    onClearCart = viewModel::clearCart,
                    onProceedToCheckout = { navController.navigate(CryptyRoute.Checkout) },
                    onBrowseRestaurants = { switchTab(CryptyRoute.Home) },
                    allMeals = allMeals,
                    onAddSuggestion = { meal, rest -> viewModel.addToCart(meal, rest, 1) }
                )
            }

            composable<CryptyRoute.Checkout> {
                val restId = cartItems.firstOrNull()?.restaurantId
                val restaurant = restaurants.firstOrNull { it.id == restId }
                CheckoutScreen(
                    cartItems = cartItems,
                    restaurant = restaurant,
                    selectedAddress = selectedAddress,
                    userPhone = currentUser?.phoneNumber ?: "+243",
                    backendConfig = backendConfig,
                    checkoutState = checkoutState,
                    onBack = { navController.popBackStack() },
                    onChangeAddress = { navController.navigate(CryptyRoute.AddressManagement) },
                    onSelectPaymentMethod = viewModel::selectPaymentMethod,
                    onRevalidateCart = { viewModel.prepareCheckout() },
                    onConfirmOrder = viewModel::submitOrder,
                    onSelectSlot = viewModel::selectDeliverySlot,
                    onCashBillChange = viewModel::updateCashBillInput,
                    onDeliveryInstructionsChange = viewModel::updateDeliveryInstructions,
                    loyaltySummary = loyaltySummary,
                    onToggleRedeemLoyalty = viewModel::toggleRedeemLoyaltyPoints
                )
            }

            composable<CryptyRoute.AddressManagement> {
                AddressManagementScreen(
                    userId = currentUser?.id ?: "guest",
                    userPhone = currentUser?.phoneNumber ?: "+243",
                    addresses = addresses,
                    selectedAddressId = selectedAddressId,
                    deliveryZones = backendConfig.deliveryZones,
                    onBack = { navController.popBackStack() },
                    onSelectAddress = viewModel::selectDefaultAddress,
                    onDeleteAddress = viewModel::deleteAddress,
                    onSaveAddress = { addr ->
                        viewModel.saveAddress(addr) {
                            navController.popBackStack()
                        }
                    }
                )
            }

            composable<CryptyRoute.OrderTracking> { entry ->
                val args = entry.toRoute<CryptyRoute.OrderTracking>()
                val order by viewModel.observeOrder(args.orderId).collectAsStateWithLifecycle(initialValue = null)
                val lifecycleOwner = LocalLifecycleOwner.current
                LaunchedEffect(args.orderId, lifecycleOwner) {
                    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        viewModel.pollOrderWhileActive(args.orderId)
                    }
                }
                OrderTrackingScreen(
                    order = order,
                    onBack = { navController.popBackStack() },
                    onRefresh = { viewModel.refreshOrder(args.orderId) },
                    onCancelOrder = { reason -> viewModel.cancelOrder(args.orderId, reason) },
                    onReorder = { ord ->
                        viewModel.reorder(ord)
                        navController.navigate(CryptyRoute.Cart)
                    },
                    onContactSupportForOrder = { oid -> navController.navigate(CryptyRoute.Support(oid)) },
                    onSubmitReview = { restRating, delivRating, comment ->
                        viewModel.submitOrderReview(args.orderId, restRating, delivRating, comment)
                    },
                    onShareReceiptText = { viewModel.shareReceiptText(context, it) },
                    onExportReceiptPdf = { viewModel.exportReceiptPdf(context, it) },
                    lastSyncedEpochMs = trackingSyncState.lastSyncedEpochMs,
                    isRefreshing = trackingSyncState.isRefreshing,
                    onContactWhatsAppSupport = { ord -> viewModel.openWhatsAppSupport(context, ord) }
                )
            }

            composable<CryptyRoute.Notifications> {
                NotificationsScreen(
                    notifications = notifications,
                    settings = notificationSettings,
                    onBack = { navController.popBackStack() },
                    onMarkRead = viewModel::markNotificationRead,
                    onMarkAllRead = viewModel::markAllNotificationsRead,
                    onUpdateSettings = viewModel::updateNotificationSettings,
                    fcmToken = fcmToken,
                    onRefreshFcmToken = { viewModel.refreshFcmTokenSync(context) },
                    onOpenOrderTracking = { oid -> navController.navigate(CryptyRoute.OrderTracking(oid)) }
                )
            }

            composable<CryptyRoute.Support> { entry ->
                val args = entry.toRoute<CryptyRoute.Support>()
                val resolvedOrder = args.orderId?.let { oid -> orders.firstOrNull { it.id == oid } }
                    ?: orders.firstOrNull { !it.orderStatus.isTerminal }
                SupportScreen(
                    orderId = args.orderId,
                    supportConfig = backendConfig.support,
                    onBack = { navController.popBackStack() },
                    onSubmitTicket = viewModel::submitSupportTicket,
                    activeOrder = resolvedOrder,
                    onContactWhatsAppSupport = { ord -> viewModel.openWhatsAppSupport(context, ord) }
                )
            }

            composable<CryptyRoute.Legal> { entry ->
                val args = entry.toRoute<CryptyRoute.Legal>()
                LegalScreen(
                    docType = args.docType,
                    onBack = { navController.popBackStack() }
                )
            }
                    }
                    if (showRail && cartItems.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .widthIn(max = 420.dp)
                                .padding(16.dp)
                        ) {
                            FloatingCartSummaryBar(
                                cartItems = cartItems,
                                onClick = { navController.navigate(CryptyRoute.Cart) }
                            )
                        }
                    }
                }
            }
        }
    }

    pendingReplacement?.let { pending ->
        CartReplacementDialog(
            existingRestaurantName = pending.existingRestaurantName,
            newRestaurantName = pending.restaurant.name,
            onConfirmReplace = viewModel::confirmReplaceCart,
            onDismiss = viewModel::dismissReplaceCart
        )
    }
}
