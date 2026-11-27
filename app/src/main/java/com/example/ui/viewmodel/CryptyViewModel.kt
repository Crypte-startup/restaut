package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.CryptyApplication
import com.example.data.local.NotificationSettings
import com.example.data.repository.CartValidationSummary
import com.example.data.repository.CryptyRepository
import com.example.data.repository.OtpSession
import com.example.data.repository.RepoResult
import com.example.domain.model.Address
import com.example.domain.model.AppNotification
import com.example.domain.model.BackendConfig
import com.example.domain.model.BackendMode
import com.example.domain.model.CartItem
import com.example.domain.model.ExtraIngredient
import com.example.domain.model.FoodCategory
import com.example.domain.model.Meal
import com.example.domain.model.MealOptionChoice
import com.example.domain.model.Order
import com.example.domain.model.PaymentMethod
import com.example.domain.model.Restaurant
import com.example.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

import android.content.Context
import android.content.Intent
import com.example.domain.model.ExploreSortOption
import com.example.domain.model.LoyaltySummary
import com.example.domain.model.RestaurantReview
import com.example.notifications.CartReminderScheduler
import com.example.notifications.OrderPushNotificationHelper
import com.example.util.NetworkConnectivityHelper
import com.example.util.OrderReceiptExporter
import com.example.util.SupportWhatsAppHelper

data class PendingCartReplacement(
    val existingRestaurantName: String,
    val meal: Meal,
    val restaurant: Restaurant,
    val quantity: Int,
    val selectedOptions: Map<String, MealOptionChoice>,
    val selectedExtras: List<ExtraIngredient>,
    val specialInstructions: String
)

data class AuthUiState(
    val isLoading: Boolean = false,
    val otpSession: OtpSession? = null,
    val pendingFullName: String? = null,
    val pendingEmail: String? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

data class CheckoutUiState(
    val isValidating: Boolean = false,
    val isSubmitting: Boolean = false,
    val validation: CartValidationSummary? = null,
    val promoCode: String = "",
    val selectedPaymentMethod: PaymentMethod = PaymentMethod.CASH_ON_DELIVERY,
    val selectedSlotId: String = "asap",
    val selectedSlotLabel: String? = null,
    val cashBillInput: String = "",
    val deliveryInstructions: String = "",
    val redeemLoyaltyPoints: Boolean = false,
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val errorMessage: String? = null
)

data class OrderTrackingSyncState(
    val isRefreshing: Boolean = false,
    val lastSyncedEpochMs: Long? = null,
    val isAutoPollingActive: Boolean = false
)

enum class MenuCacheSource(val labelFr: String) {
    REMOTE_FRESH("Menu à jour"),
    VIEWMODEL_CACHE("Cache mémoire actif"),
    LOCAL_CACHE_OFFLINE("Hors ligne • Menu en cache")
}

data class CachedRestaurantMenu(
    val restaurantId: String,
    val meals: List<Meal> = emptyList(),
    val lastSyncedEpochMs: Long? = null,
    val isRefreshing: Boolean = false,
    val isFromCache: Boolean = true,
    val isOffline: Boolean = false,
    val cacheSource: MenuCacheSource = MenuCacheSource.VIEWMODEL_CACHE,
    val statusMessage: String? = null
)

sealed interface UiEvent {
    data class ShowMessage(val text: String, val isError: Boolean = false) : UiEvent
    data class NavigateToOrderTracking(val orderId: String) : UiEvent
    data object NavigateToMainHome : UiEvent
    data object NavigateToProfileCreation : UiEvent
    data object NavigateToWelcome : UiEvent
}

class CryptyViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: CryptyRepository = (application as CryptyApplication).repository

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val currentUser: StateFlow<User?> = repository.currentUser
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val backendMode: StateFlow<BackendMode> = repository.backendMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, BackendMode.DEVELOPMENT_SANDBOX)

    val apiBaseUrl: StateFlow<String> = repository.apiBaseUrl
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val backendConfig: StateFlow<BackendConfig> = repository.backendConfig

    val isSyncing: StateFlow<Boolean> = repository.isSyncing

    val restaurants: StateFlow<List<Restaurant>> = repository.restaurants
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMeals: StateFlow<List<Meal>> = repository.allMeals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cartItems: StateFlow<List<CartItem>> = repository.cartItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val addresses: StateFlow<List<Address>> = repository.addresses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedAddressId: StateFlow<String?> = repository.selectedAddressId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedAddress: StateFlow<Address?> = combine(addresses, selectedAddressId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.firstOrNull { it.isDefault } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val orders: StateFlow<List<Order>> = repository.orders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pastOrders: StateFlow<List<Order>> = repository.pastOrders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<AppNotification>> = repository.notifications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadNotificationCount: StateFlow<Int> = notifications
        .map { list -> list.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val notificationSettings: StateFlow<NotificationSettings> = repository.notificationSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NotificationSettings())

    val fcmToken: StateFlow<String?> = repository.fcmToken
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val favoriteRestaurantIds: StateFlow<Set<String>> = repository.favorites
        .map { favs -> favs.filter { it.targetType == "restaurant" }.map { it.targetId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val favoriteMealIds: StateFlow<Set<String>> = repository.favorites
        .map { favs -> favs.filter { it.targetType == "meal" }.map { it.targetId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    // Search & filter state
    private val _selectedCategory = MutableStateFlow(FoodCategory.TOUT)
    val selectedCategory: StateFlow<FoodCategory> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _onlyOpenRestaurants = MutableStateFlow(false)
    val onlyOpenRestaurants: StateFlow<Boolean> = _onlyOpenRestaurants.asStateFlow()

    private val _exploreSortOption = MutableStateFlow(ExploreSortOption.PERTINENCE)
    val exploreSortOption: StateFlow<ExploreSortOption> = _exploreSortOption.asStateFlow()

    val loyaltySummary: StateFlow<LoyaltySummary> = repository.loyaltySummary
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LoyaltySummary())

    // Auth state
    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    // Cart replacement dialog state
    private val _pendingReplacement = MutableStateFlow<PendingCartReplacement?>(null)
    val pendingReplacement: StateFlow<PendingCartReplacement?> = _pendingReplacement.asStateFlow()

    // Checkout state
    private val _checkoutState = MutableStateFlow(CheckoutUiState())
    val checkoutState: StateFlow<CheckoutUiState> = _checkoutState.asStateFlow()

    // Profile avatar upload state
    private val _isUploadingAvatar = MutableStateFlow(false)
    val isUploadingAvatar: StateFlow<Boolean> = _isUploadingAvatar.asStateFlow()

    // Real-time order tracking sync state
    private val _trackingSyncState = MutableStateFlow(OrderTrackingSyncState())
    val trackingSyncState: StateFlow<OrderTrackingSyncState> = _trackingSyncState.asStateFlow()

    // Connectivity & in-memory restaurant menu cache
    private val _isOnline = MutableStateFlow(NetworkConnectivityHelper.isNetworkAvailable(application))
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _menuCache = MutableStateFlow<Map<String, CachedRestaurantMenu>>(emptyMap())
    val menuCache: StateFlow<Map<String, CachedRestaurantMenu>> = _menuCache.asStateFlow()

    internal var connectivityCheckOverride: (() -> Boolean)? = null
    internal var menuCacheTtlMs: Long = DEFAULT_MENU_CACHE_TTL_MS

    init {
        viewModelScope.launch {
            repository.initializeOfflineCacheIfNeeded()
        }
        viewModelScope.launch {
            NetworkConnectivityHelper.observeConnectivity(application).collect { online ->
                if (connectivityCheckOverride == null) {
                    _isOnline.value = online
                }
            }
        }
        viewModelScope.launch {
            repository.allMeals.collect { meals ->
                if (meals.isNotEmpty()) {
                    prewarmMenuCacheFromCatalog(meals)
                }
            }
        }
        viewModelScope.launch {
            repository.cartItems.collect { items ->
                CartReminderScheduler.scheduleOrCancel(getApplication(), items)
            }
        }
    }

    private fun checkIsOnline(): Boolean {
        val online = connectivityCheckOverride?.invoke()
            ?: NetworkConnectivityHelper.isNetworkAvailable(getApplication())
        _isOnline.value = online
        return online
    }

    private fun prewarmMenuCacheFromCatalog(meals: List<Meal>) {
        val grouped = meals.groupBy { it.restaurantId }
        val online = _isOnline.value
        val currentMap = _menuCache.value.toMutableMap()
        grouped.forEach { (restId, restMeals) ->
            val existing = currentMap[restId]
            if (existing == null || existing.meals.isEmpty() || !existing.isRefreshing) {
                val keepFreshMeta = existing != null && existing.lastSyncedEpochMs != null
                currentMap[restId] = CachedRestaurantMenu(
                    restaurantId = restId,
                    meals = restMeals,
                    lastSyncedEpochMs = existing?.lastSyncedEpochMs,
                    isRefreshing = false,
                    isFromCache = existing?.isFromCache ?: true,
                    isOffline = !online,
                    cacheSource = when {
                        !online -> MenuCacheSource.LOCAL_CACHE_OFFLINE
                        keepFreshMeta -> existing.cacheSource
                        else -> MenuCacheSource.VIEWMODEL_CACHE
                    },
                    statusMessage = if (!online) {
                        "Hors ligne : menu disponible depuis le cache local."
                    } else {
                        existing?.statusMessage
                    }
                )
            }
        }
        _menuCache.value = currentMap
    }

    fun selectCategory(category: FoodCategory) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleOnlyOpenRestaurants() {
        _onlyOpenRestaurants.value = !_onlyOpenRestaurants.value
    }

    fun updateExploreSortOption(option: ExploreSortOption) {
        _exploreSortOption.value = option
    }

    fun refreshCatalog() {
        viewModelScope.launch {
            if (!checkIsOnline()) {
                _events.emit(
                    UiEvent.ShowMessage(
                        "Hors ligne : affichage du catalogue et des menus en cache.",
                        isError = false
                    )
                )
                return@launch
            }
            val res = repository.refreshPublicConfigAndCatalog()
            if (res is RepoResult.Error) {
                _events.emit(UiEvent.ShowMessage(res.message, isError = true))
            }
        }
    }

    fun observeRestaurant(id: String): Flow<Restaurant?> = repository.observeRestaurant(id)

    fun observeMealsForRestaurant(id: String): Flow<List<Meal>> = repository.observeMealsForRestaurant(id)

    fun observeCachedMenu(restaurantId: String): Flow<CachedRestaurantMenu> = combine(
        _menuCache,
        repository.observeMealsForRestaurant(restaurantId),
        _isOnline
    ) { cacheMap, dbMeals, online ->
        val cached = cacheMap[restaurantId]
        val resolvedMeals = cached?.meals?.takeIf { it.isNotEmpty() } ?: dbMeals
        if (cached != null) {
            cached.copy(
                meals = resolvedMeals,
                isOffline = cached.isOffline || !online,
                cacheSource = when {
                    !online -> MenuCacheSource.LOCAL_CACHE_OFFLINE
                    cached.isRefreshing -> cached.cacheSource
                    cached.isFromCache -> cached.cacheSource
                    else -> MenuCacheSource.REMOTE_FRESH
                },
                statusMessage = cached.statusMessage ?: if (!online && resolvedMeals.isNotEmpty()) {
                    "Hors ligne : menu consulté depuis le cache local."
                } else {
                    null
                }
            )
        } else {
            CachedRestaurantMenu(
                restaurantId = restaurantId,
                meals = dbMeals,
                isFromCache = true,
                isOffline = !online,
                cacheSource = if (online) MenuCacheSource.VIEWMODEL_CACHE else MenuCacheSource.LOCAL_CACHE_OFFLINE,
                statusMessage = if (!online && dbMeals.isNotEmpty()) {
                    "Hors ligne : menu consulté depuis le cache local."
                } else {
                    null
                }
            )
        }
    }

    fun loadRestaurantMenu(restaurantId: String, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            loadRestaurantMenuSuspend(restaurantId = restaurantId, forceRefresh = forceRefresh)
        }
    }

    suspend fun loadRestaurantMenuSuspend(
        restaurantId: String,
        forceRefresh: Boolean = false,
        nowEpochMs: Long = System.currentTimeMillis()
    ): CachedRestaurantMenu {
        val existing = _menuCache.value[restaurantId]
        val fallbackMeals = existing?.meals?.takeIf { it.isNotEmpty() }
            ?: repository.getCachedMealsForRestaurantOnce(restaurantId)

        val online = checkIsOnline()
        if (!online) {
            val offlineEntry = CachedRestaurantMenu(
                restaurantId = restaurantId,
                meals = fallbackMeals,
                lastSyncedEpochMs = existing?.lastSyncedEpochMs,
                isRefreshing = false,
                isFromCache = true,
                isOffline = true,
                cacheSource = MenuCacheSource.LOCAL_CACHE_OFFLINE,
                statusMessage = if (fallbackMeals.isNotEmpty()) {
                    "Hors ligne : menu disponible depuis le cache local."
                } else {
                    "Hors ligne : aucun plat en cache pour ce restaurant."
                }
            )
            _menuCache.value = _menuCache.value + (restaurantId to offlineEntry)
            return offlineEntry
        }

        if (!forceRefresh &&
            existing != null &&
            existing.meals.isNotEmpty() &&
            existing.lastSyncedEpochMs != null &&
            (nowEpochMs - existing.lastSyncedEpochMs) < menuCacheTtlMs
        ) {
            val hitEntry = existing.copy(
                isRefreshing = false,
                isFromCache = true,
                isOffline = false,
                cacheSource = MenuCacheSource.VIEWMODEL_CACHE,
                statusMessage = null
            )
            _menuCache.value = _menuCache.value + (restaurantId to hitEntry)
            return hitEntry
        }

        val loadingEntry = CachedRestaurantMenu(
            restaurantId = restaurantId,
            meals = fallbackMeals,
            lastSyncedEpochMs = existing?.lastSyncedEpochMs,
            isRefreshing = true,
            isFromCache = fallbackMeals.isNotEmpty(),
            isOffline = false,
            cacheSource = existing?.cacheSource ?: MenuCacheSource.VIEWMODEL_CACHE,
            statusMessage = null
        )
        _menuCache.value = _menuCache.value + (restaurantId to loadingEntry)

        return when (val res = repository.syncRestaurantMeals(restaurantId)) {
            is RepoResult.Success -> {
                val syncedMeals = res.data.ifEmpty { fallbackMeals }
                val freshEntry = CachedRestaurantMenu(
                    restaurantId = restaurantId,
                    meals = syncedMeals,
                    lastSyncedEpochMs = nowEpochMs,
                    isRefreshing = false,
                    isFromCache = false,
                    isOffline = false,
                    cacheSource = MenuCacheSource.REMOTE_FRESH,
                    statusMessage = null
                )
                _menuCache.value = _menuCache.value + (restaurantId to freshEntry)
                freshEntry
            }
            is RepoResult.Error -> {
                val cachedFallbackMeals = fallbackMeals.ifEmpty {
                    repository.getCachedMealsForRestaurantOnce(restaurantId)
                }
                val fallbackEntry = CachedRestaurantMenu(
                    restaurantId = restaurantId,
                    meals = cachedFallbackMeals,
                    lastSyncedEpochMs = existing?.lastSyncedEpochMs,
                    isRefreshing = false,
                    isFromCache = true,
                    isOffline = res.isNetworkError,
                    cacheSource = MenuCacheSource.LOCAL_CACHE_OFFLINE,
                    statusMessage = res.message
                )
                _menuCache.value = _menuCache.value + (restaurantId to fallbackEntry)
                fallbackEntry
            }
        }
    }

    fun syncRestaurantMeals(id: String) {
        loadRestaurantMenu(id)
    }

    fun observeRestaurantReviews(restaurantId: String): Flow<List<RestaurantReview>> =
        repository.observeRestaurantReviews(restaurantId)

    fun refreshRestaurantReviews(restaurantId: String) {
        if (!checkIsOnline()) return
        viewModelScope.launch { repository.refreshRestaurantReviews(restaurantId) }
    }

    fun observeOrder(orderId: String): Flow<Order?> = repository.observeOrder(orderId)

    // --- Auth actions ---

    fun requestOtp(rawPhone: String, purpose: String, fullName: String? = null, email: String? = null, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _authState.value = _authState.value.copy(isLoading = true, errorMessage = null, infoMessage = null)
            when (val res = repository.requestOtp(rawPhone, purpose)) {
                is RepoResult.Success -> {
                    _authState.value = AuthUiState(
                        isLoading = false,
                        otpSession = res.data,
                        pendingFullName = fullName,
                        pendingEmail = email,
                        infoMessage = res.infoMessage
                    )
                    onSuccess()
                }
                is RepoResult.Error -> {
                    _authState.value = _authState.value.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun verifyOtp(otpCode: String) {
        val session = _authState.value.otpSession ?: return
        viewModelScope.launch {
            _authState.value = _authState.value.copy(isLoading = true, errorMessage = null)
            val res = repository.verifyOtpAndAuthenticate(
                session = session,
                otpCode = otpCode,
                fullName = _authState.value.pendingFullName,
                email = _authState.value.pendingEmail
            )
            when (res) {
                is RepoResult.Success -> {
                    val (_, needsProfileSetup) = res.data
                    _authState.value = AuthUiState()
                    if (needsProfileSetup) {
                        _events.emit(UiEvent.NavigateToProfileCreation)
                    } else {
                        _events.emit(UiEvent.NavigateToMainHome)
                    }
                }
                is RepoResult.Error -> {
                    _authState.value = _authState.value.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun clearAuthError() {
        _authState.value = _authState.value.copy(errorMessage = null)
    }

    fun enterDevelopmentPreview() {
        viewModelScope.launch {
            repository.enterDevelopmentPreviewSession()
            _events.emit(UiEvent.NavigateToMainHome)
        }
    }

    fun updateProfile(fullName: String, email: String, profileImage: String?, onComplete: (() -> Unit)? = null) {
        viewModelScope.launch {
            when (val res = repository.updateProfile(fullName, email, profileImage)) {
                is RepoResult.Success -> {
                    res.infoMessage?.let { _events.emit(UiEvent.ShowMessage(it)) }
                    onComplete?.invoke()
                }
                is RepoResult.Error -> {
                    _events.emit(UiEvent.ShowMessage(res.message, isError = true))
                }
            }
        }
    }

    fun uploadProfilePhoto(uri: Uri) {
        if (_isUploadingAvatar.value) return
        viewModelScope.launch {
            _isUploadingAvatar.value = true
            try {
                when (val res = repository.uploadProfilePhoto(getApplication(), uri)) {
                    is RepoResult.Success -> {
                        res.infoMessage?.let { _events.emit(UiEvent.ShowMessage(it)) }
                    }
                    is RepoResult.Error -> {
                        _events.emit(UiEvent.ShowMessage(res.message, isError = true))
                    }
                }
            } finally {
                _isUploadingAvatar.value = false
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
            _events.emit(UiEvent.NavigateToWelcome)
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            when (val res = repository.deleteAccount()) {
                is RepoResult.Success -> {
                    _events.emit(UiEvent.ShowMessage("Compte supprimé."))
                    _events.emit(UiEvent.NavigateToWelcome)
                }
                is RepoResult.Error -> {
                    _events.emit(UiEvent.ShowMessage(res.message, isError = true))
                }
            }
        }
    }

    // --- Cart actions ---

    fun addToCart(
        meal: Meal,
        restaurant: Restaurant,
        quantity: Int,
        selectedOptions: Map<String, MealOptionChoice> = emptyMap(),
        selectedExtras: List<ExtraIngredient> = emptyList(),
        specialInstructions: String = ""
    ) {
        viewModelScope.launch {
            val res = repository.addToCart(
                meal = meal,
                restaurant = restaurant,
                quantity = quantity,
                selectedOptions = selectedOptions,
                selectedExtras = selectedExtras,
                specialInstructions = specialInstructions,
                replaceExistingCart = false
            )
            when (res) {
                is RepoResult.Success -> {
                    _events.emit(UiEvent.ShowMessage("${meal.name} ajouté au panier"))
                }
                is RepoResult.Error -> {
                    if (res.message.startsWith("CONFLICT:")) {
                        val existingName = res.message.removePrefix("CONFLICT:")
                        _pendingReplacement.value = PendingCartReplacement(
                            existingRestaurantName = existingName,
                            meal = meal,
                            restaurant = restaurant,
                            quantity = quantity,
                            selectedOptions = selectedOptions,
                            selectedExtras = selectedExtras,
                            specialInstructions = specialInstructions
                        )
                    } else {
                        _events.emit(UiEvent.ShowMessage(res.message, isError = true))
                    }
                }
            }
        }
    }

    fun confirmReplaceCart() {
        val pending = _pendingReplacement.value ?: return
        _pendingReplacement.value = null
        viewModelScope.launch {
            val res = repository.addToCart(
                meal = pending.meal,
                restaurant = pending.restaurant,
                quantity = pending.quantity,
                selectedOptions = pending.selectedOptions,
                selectedExtras = pending.selectedExtras,
                specialInstructions = pending.specialInstructions,
                replaceExistingCart = true
            )
            when (res) {
                is RepoResult.Success -> _events.emit(UiEvent.ShowMessage("Panier mis à jour avec ${pending.restaurant.name}"))
                is RepoResult.Error -> _events.emit(UiEvent.ShowMessage(res.message, isError = true))
            }
        }
    }

    fun dismissReplaceCart() {
        _pendingReplacement.value = null
    }

    fun updateCartQuantity(itemId: String, newQuantity: Int) {
        viewModelScope.launch { repository.updateCartItemQuantity(itemId, newQuantity) }
    }

    fun removeCartItem(itemId: String) {
        viewModelScope.launch { repository.removeCartItem(itemId) }
    }

    fun updateCartItemOptions(
        itemId: String,
        selectedOptions: Map<String, MealOptionChoice>,
        selectedExtras: List<ExtraIngredient>,
        specialInstructions: String
    ) {
        viewModelScope.launch {
            repository.updateCartItemOptions(itemId, selectedOptions, selectedExtras, specialInstructions)
            _events.emit(UiEvent.ShowMessage("Options mises à jour"))
        }
    }

    fun clearCart() {
        viewModelScope.launch { repository.clearCart() }
    }

    // --- Checkout & Validation ---

    fun prepareCheckout(
        promoCode: String = _checkoutState.value.promoCode,
        neighborhood: String? = selectedAddress.value?.neighborhood,
        redeemLoyaltyPoints: Boolean = _checkoutState.value.redeemLoyaltyPoints
    ) {
        viewModelScope.launch {
            val items = cartItems.value
            val restId = items.firstOrNull()?.restaurantId
            val restaurant = restaurants.value.firstOrNull { it.id == restId }
            _checkoutState.value = _checkoutState.value.copy(
                isValidating = true,
                promoCode = promoCode,
                redeemLoyaltyPoints = redeemLoyaltyPoints,
                errorMessage = null
            )
            when (
                val res = repository.validateCartForCheckout(
                    items = items,
                    restaurant = restaurant,
                    promoCode = promoCode,
                    deliveryNeighborhood = neighborhood,
                    redeemLoyaltyPoints = redeemLoyaltyPoints
                )
            ) {
                is RepoResult.Success -> {
                    _checkoutState.value = _checkoutState.value.copy(
                        isValidating = false,
                        validation = res.data,
                        errorMessage = when {
                            res.data.zoneClosedMessage != null -> res.data.zoneClosedMessage
                            !res.data.valid -> "Certains plats ne sont plus disponibles. Veuillez ajuster votre panier."
                            else -> null
                        }
                    )
                }
                is RepoResult.Error -> {
                    _checkoutState.value = _checkoutState.value.copy(
                        isValidating = false,
                        errorMessage = res.message
                    )
                }
            }
        }
    }

    fun toggleRedeemLoyaltyPoints(redeem: Boolean) {
        _checkoutState.value = _checkoutState.value.copy(redeemLoyaltyPoints = redeem)
        prepareCheckout(redeemLoyaltyPoints = redeem)
    }

    fun selectPaymentMethod(method: PaymentMethod) {
        _checkoutState.value = _checkoutState.value.copy(
            selectedPaymentMethod = method,
            cashBillInput = if (method == PaymentMethod.CASH_ON_DELIVERY) _checkoutState.value.cashBillInput else ""
        )
    }

    fun selectDeliverySlot(slotId: String, slotLabel: String?) {
        _checkoutState.value = _checkoutState.value.copy(
            selectedSlotId = slotId,
            selectedSlotLabel = slotLabel
        )
    }

    fun updateCashBillInput(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(8)
        _checkoutState.value = _checkoutState.value.copy(
            cashBillInput = digits,
            errorMessage = null
        )
    }

    fun updateDeliveryInstructions(instructions: String) {
        _checkoutState.value = _checkoutState.value.copy(
            deliveryInstructions = instructions.take(240),
            errorMessage = null
        )
    }

    fun submitOrder(contactPhone: String) {
        val state = _checkoutState.value
        val items = cartItems.value
        val address = selectedAddress.value
        val restId = items.firstOrNull()?.restaurantId
        val restaurant = restaurants.value.firstOrNull { it.id == restId }
        val validation = state.validation

        if (items.isEmpty() || restaurant == null) {
            viewModelScope.launch { _events.emit(UiEvent.ShowMessage("Votre panier est vide.", isError = true)) }
            return
        }
        if (address == null) {
            viewModelScope.launch { _events.emit(UiEvent.ShowMessage("Veuillez sélectionner une adresse à Likasi.", isError = true)) }
            return
        }
        if (validation == null) {
            prepareCheckout(state.promoCode, address.neighborhood)
            return
        }
        if (validation.zoneClosedMessage != null) {
            viewModelScope.launch { _events.emit(UiEvent.ShowMessage(validation.zoneClosedMessage, isError = true)) }
            return
        }
        if (!validation.valid) {
            prepareCheckout(state.promoCode, address.neighborhood)
            return
        }
        val parsedCashBill = state.cashBillInput.trim().toLongOrNull()
        if (state.selectedPaymentMethod == PaymentMethod.CASH_ON_DELIVERY &&
            parsedCashBill != null &&
            parsedCashBill < validation.totalCdf
        ) {
            _checkoutState.value = state.copy(
                errorMessage = "Le billet prévu (${com.example.util.Formatters.formatCdf(parsedCashBill)}) doit être au moins égal au total."
            )
            return
        }
        if (state.isSubmitting) return

        viewModelScope.launch {
            _checkoutState.value = state.copy(isSubmitting = true, errorMessage = null)
            val res = repository.submitOrder(
                idempotencyKey = state.idempotencyKey,
                items = items,
                restaurant = restaurant,
                address = address,
                contactPhone = contactPhone,
                paymentMethod = state.selectedPaymentMethod,
                promoCode = state.promoCode,
                validationSummary = validation,
                scheduledSlotLabel = state.selectedSlotLabel,
                cashTenderedCdf = parsedCashBill,
                deliveryInstructions = state.deliveryInstructions.trim(),
                redeemLoyaltyPoints = state.redeemLoyaltyPoints
            )
            when (res) {
                is RepoResult.Success -> {
                    _checkoutState.value = CheckoutUiState(idempotencyKey = UUID.randomUUID().toString())
                    res.infoMessage?.let { _events.emit(UiEvent.ShowMessage(it)) }
                    _events.emit(UiEvent.NavigateToOrderTracking(res.data.id))
                }
                is RepoResult.Error -> {
                    _checkoutState.value = _checkoutState.value.copy(
                        isSubmitting = false,
                        errorMessage = res.message
                    )
                }
            }
        }
    }

    // --- Addresses ---

    fun saveAddress(address: Address, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = repository.saveAddress(address)) {
                is RepoResult.Success -> {
                    res.infoMessage?.let { _events.emit(UiEvent.ShowMessage(it)) }
                    onSaved()
                }
                is RepoResult.Error -> {
                    _events.emit(UiEvent.ShowMessage(res.message, isError = true))
                }
            }
        }
    }

    fun selectDefaultAddress(addressId: String) {
        viewModelScope.launch { repository.selectDefaultAddress(addressId) }
    }

    fun deleteAddress(addressId: String) {
        viewModelScope.launch { repository.deleteAddress(addressId) }
    }

    // --- Orders ---

    fun refreshOrder(orderId: String, silent: Boolean = false) {
        viewModelScope.launch {
            _trackingSyncState.value = _trackingSyncState.value.copy(isRefreshing = true)
            try {
                when (val res = repository.refreshOrder(orderId)) {
                    is RepoResult.Success -> {
                        _trackingSyncState.value = _trackingSyncState.value.copy(
                            isRefreshing = false,
                            lastSyncedEpochMs = System.currentTimeMillis(),
                            isAutoPollingActive = !res.data.orderStatus.isTerminal
                        )
                    }
                    is RepoResult.Error -> {
                        _trackingSyncState.value = _trackingSyncState.value.copy(isRefreshing = false)
                        if (!silent) {
                            _events.emit(UiEvent.ShowMessage(res.message, isError = true))
                        }
                    }
                }
            } catch (t: Throwable) {
                _trackingSyncState.value = _trackingSyncState.value.copy(isRefreshing = false)
                throw t
            }
        }
    }

    suspend fun pollOrderWhileActive(orderId: String, pollIntervalMs: Long = 10_000L) {
        while (true) {
            _trackingSyncState.value = _trackingSyncState.value.copy(isRefreshing = true)
            val res = repository.refreshOrder(orderId)
            val isTerminal = if (res is RepoResult.Success) {
                _trackingSyncState.value = OrderTrackingSyncState(
                    isRefreshing = false,
                    lastSyncedEpochMs = System.currentTimeMillis(),
                    isAutoPollingActive = !res.data.orderStatus.isTerminal
                )
                res.data.orderStatus.isTerminal
            } else {
                _trackingSyncState.value = _trackingSyncState.value.copy(
                    isRefreshing = false,
                    isAutoPollingActive = true
                )
                false
            }
            if (isTerminal) break
            kotlinx.coroutines.delay(pollIntervalMs)
        }
    }

    fun refreshActiveOrdersQuietly() {
        viewModelScope.launch {
            repository.refreshActiveOrders()
        }
    }

    fun cancelOrder(orderId: String, reason: String) {
        viewModelScope.launch {
            when (val res = repository.cancelOrder(orderId, reason)) {
                is RepoResult.Success -> _events.emit(UiEvent.ShowMessage("Commande mise à jour : ${res.data.orderStatus.labelFr}"))
                is RepoResult.Error -> _events.emit(UiEvent.ShowMessage(res.message, isError = true))
            }
        }
    }

    fun reorder(order: Order) {
        viewModelScope.launch {
            when (val res = repository.reorderFromOrder(order, replaceExistingCart = false)) {
                is RepoResult.Success -> _events.emit(UiEvent.ShowMessage(res.infoMessage ?: "Articles ajoutés au panier"))
                is RepoResult.Error -> {
                    if (res.message.startsWith("CONFLICT:")) {
                        // Fallback: replace cart after conflict prompt or direct user notice
                        val forced = repository.reorderFromOrder(order, replaceExistingCart = true)
                        if (forced is RepoResult.Success) {
                            _events.emit(UiEvent.ShowMessage("Nouveau panier créé depuis la commande ${order.reference}"))
                        } else if (forced is RepoResult.Error) {
                            _events.emit(UiEvent.ShowMessage(forced.message, isError = true))
                        }
                    } else {
                        _events.emit(UiEvent.ShowMessage(res.message, isError = true))
                    }
                }
            }
        }
    }

    fun deleteOrderHistoryEntry(orderId: String) {
        viewModelScope.launch {
            repository.deleteOrderFromHistory(orderId)
            _events.emit(UiEvent.ShowMessage("Commande retirée de l'historique local."))
        }
    }

    fun submitOrderReview(orderId: String, restaurantRating: Int, deliveryRating: Int, comment: String) {
        viewModelScope.launch {
            when (val res = repository.submitOrderReview(orderId, restaurantRating, deliveryRating, comment)) {
                is RepoResult.Success -> _events.emit(UiEvent.ShowMessage(res.infoMessage ?: "Merci pour votre avis !"))
                is RepoResult.Error -> _events.emit(UiEvent.ShowMessage(res.message, isError = true))
            }
        }
    }

    fun shareReceiptText(context: Context, order: Order) {
        viewModelScope.launch {
            val res = OrderReceiptExporter.shareReceiptText(context, order)
            if (res.isFailure) {
                _events.emit(UiEvent.ShowMessage("Aucune application de partage disponible.", isError = true))
            }
        }
    }

    fun exportReceiptPdf(context: Context, order: Order) {
        viewModelScope.launch {
            val res = OrderReceiptExporter.shareOrExportReceiptPdf(context, order)
            if (res.isSuccess) {
                _events.emit(UiEvent.ShowMessage("Reçu PDF généré (${res.getOrNull()?.name ?: "PDF"})."))
            } else {
                _events.emit(
                    UiEvent.ShowMessage(
                        "Impossible de générer le reçu PDF (${res.exceptionOrNull()?.localizedMessage ?: "erreur"}).",
                        isError = true
                    )
                )
            }
        }
    }

    // --- Favorites ---

    fun toggleFavoriteRestaurant(id: String) {
        viewModelScope.launch {
            repository.toggleFavoriteRestaurant(id, id in favoriteRestaurantIds.value)
        }
    }

    fun toggleFavoriteMeal(id: String) {
        viewModelScope.launch {
            repository.toggleFavoriteMeal(id, id in favoriteMealIds.value)
        }
    }

    // --- Notifications & Support & Backend Mode ---

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { repository.markAllNotificationsRead() }
    }

    fun updateNotificationSettings(orderUpdates: Boolean, promotions: Boolean, cartReminders: Boolean = true) {
        viewModelScope.launch {
            repository.updateNotificationSettings(orderUpdates, promotions, cartReminders)
            OrderPushNotificationHelper.syncTopicSubscriptions(
                getApplication(),
                NotificationSettings(
                    orderUpdatesEnabled = orderUpdates,
                    promotionsEnabled = promotions,
                    cartRemindersEnabled = cartReminders
                )
            )
            if (!cartReminders) {
                CartReminderScheduler.cancel(getApplication())
            } else {
                CartReminderScheduler.scheduleOrCancel(getApplication(), cartItems.value)
            }
        }
    }

    fun refreshFcmTokenSync(context: Context = getApplication()) {
        if (!OrderPushNotificationHelper.isFirebaseConfigured(context)) {
            viewModelScope.launch {
                val res = repository.syncStoredFcmTokenIfAvailable()
                val msg = when (res) {
                    is RepoResult.Success -> if (res.data) {
                        res.infoMessage ?: "Token FCM synchronisé."
                    } else {
                        "Ajoutez google-services.json dans app/ depuis Firebase Console pour activer les tokens FCM."
                    }
                    is RepoResult.Error -> res.message
                }
                _events.emit(UiEvent.ShowMessage(msg, isError = res is RepoResult.Error))
            }
            return
        }
        OrderPushNotificationHelper.fetchFcmToken(context) { token ->
            viewModelScope.launch {
                if (token.isNullOrBlank()) {
                    _events.emit(
                        UiEvent.ShowMessage(
                            "Impossible de récupérer le token FCM pour le moment. Vérifiez Google Play Services.",
                            isError = true
                        )
                    )
                } else {
                    when (val res = repository.saveFcmToken(token)) {
                        is RepoResult.Success -> _events.emit(
                            UiEvent.ShowMessage(res.infoMessage ?: "Token FCM enregistré et synchronisé.")
                        )
                        is RepoResult.Error -> _events.emit(
                            UiEvent.ShowMessage(res.message, isError = true)
                        )
                    }
                }
            }
        }
    }

    fun checkAbandonedCartReminder() {
        viewModelScope.launch {
            val reminderInfo = repository.checkAndTriggerAbandonedCartReminder()
            if (reminderInfo != null) {
                CartReminderScheduler.showDiscreetCartNotification(
                    context = getApplication(),
                    totalQuantity = reminderInfo.first,
                    restaurantName = reminderInfo.second
                )
            }
        }
    }

    fun applyReferralCode(rawCode: String) {
        viewModelScope.launch {
            when (val res = repository.applyReferralCode(rawCode)) {
                is RepoResult.Success -> _events.emit(
                    UiEvent.ShowMessage(res.infoMessage ?: "Code de parrainage activé !")
                )
                is RepoResult.Error -> _events.emit(UiEvent.ShowMessage(res.message, isError = true))
            }
        }
    }

    fun shareReferralCode(context: Context, referralCode: String) {
        viewModelScope.launch {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "Code parrainage CRYPTY Likasi"
                )
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Commande tes repas à Likasi avec CRYPTY ! Utilise mon code de parrainage $referralCode pour bénéficier de -1 500 CDF sur ta livraison et +20 pts fidélité."
                )
            }
            val chooser = Intent.createChooser(shareIntent, "Partager mon code parrain")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(chooser) }.onFailure {
                _events.emit(UiEvent.ShowMessage("Aucune application de partage disponible.", isError = true))
            }
        }
    }

    fun updateBackendSettings(mode: BackendMode, baseUrl: String) {
        viewModelScope.launch {
            repository.updateBackendSettings(mode, baseUrl)
            _events.emit(UiEvent.ShowMessage("Configuration enregistrée : ${mode.labelFr}"))
            if (mode == BackendMode.PRODUCTION_API) {
                refreshCatalog()
            }
        }
    }

    fun submitSupportTicket(orderId: String?, subject: String, description: String, onSent: () -> Unit) {
        viewModelScope.launch {
            when (val res = repository.submitSupportTicket(orderId, subject, description)) {
                is RepoResult.Success -> {
                    _events.emit(UiEvent.ShowMessage(res.infoMessage ?: "Message envoyé"))
                    onSent()
                }
                is RepoResult.Error -> {
                    _events.emit(UiEvent.ShowMessage(res.message, isError = true))
                }
            }
        }
    }

    fun openWhatsAppSupport(context: Context, order: Order? = null) {
        viewModelScope.launch {
            val targetOrder = order ?: orders.value.firstOrNull { !it.orderStatus.isTerminal }
            val currentSupport = backendConfig.value.support
            val resolvedSupport = currentSupport.copy(
                whatsappNumber = currentSupport.whatsappNumber.ifBlank { BuildConfig.SUPPORT_WHATSAPP }
            )
            SupportWhatsAppHelper.openWhatsAppSupport(
                context = context,
                supportConfig = resolvedSupport,
                order = targetOrder,
                user = currentUser.value
            ).onFailure {
                _events.emit(
                    UiEvent.ShowMessage(
                        "Impossible d'ouvrir WhatsApp sur cet appareil.",
                        isError = true
                    )
                )
            }
        }
    }

    companion object {
        const val DEFAULT_MENU_CACHE_TTL_MS: Long = 5 * 60 * 1000L
    }
}

