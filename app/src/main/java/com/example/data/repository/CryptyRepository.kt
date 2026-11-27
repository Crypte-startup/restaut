package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import com.example.data.local.CartDataStore
import com.example.data.local.CryptyDatabase
import com.example.data.local.FavoriteEntity
import com.example.data.local.NotificationSettings
import com.example.data.local.SessionPreferences
import com.example.data.mapper.EntityMappers.toDomain
import com.example.data.mapper.EntityMappers.toDto
import com.example.data.mapper.EntityMappers.toEntity
import com.example.data.network.ApiService
import com.example.data.network.ApiServiceFactory
import com.example.data.remote.CartValidateRequestDto
import com.example.data.remote.CartValidationItemDto
import com.example.data.remote.CreateOrderRequestDto
import com.example.data.remote.CryptyApiService
import com.example.data.remote.FcmTokenDto
import com.example.data.remote.LoyaltyReferralRequestDto
import com.example.data.remote.MobileMoneyInitiateDto
import com.example.data.remote.OrderReviewRequestDto
import com.example.data.remote.OtpRequestDto
import com.example.data.remote.OtpVerifyDto
import com.example.data.remote.RetrofitClient
import com.example.data.remote.SupportTicketDto
import com.example.data.remote.UpdateProfileDto
import com.example.data.seed.LikasiCatalogSeed
import com.example.data.seed.LikasiDeliveryZones
import com.example.domain.model.Address
import com.example.domain.model.AppNotification
import com.example.domain.model.BackendConfig
import com.example.domain.model.BackendMode
import com.example.domain.model.CartItem
import com.example.domain.model.ExtraIngredient
import com.example.domain.model.LoyaltySummary
import com.example.domain.model.Meal
import com.example.domain.model.MealOptionChoice
import com.example.domain.model.Order
import com.example.domain.model.OrderItemSnapshot
import com.example.domain.model.OrderReview
import com.example.domain.model.OrderStatus
import com.example.domain.model.OrderStatusEvent
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PaymentStatus
import com.example.domain.model.Restaurant
import com.example.domain.model.RestaurantReview
import com.example.domain.model.SupportConfig
import com.example.domain.model.User
import com.example.notifications.CryptyFirebaseMessagingService
import com.example.notifications.OrderPushNotificationHelper
import com.example.notifications.ParsedPushPayload
import com.example.util.ImageUploadHelper
import com.example.util.Validators
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import retrofit2.HttpException
import java.io.IOException
import java.util.UUID

sealed interface RepoResult<out T> {
    data class Success<T>(val data: T, val infoMessage: String? = null) : RepoResult<T>
    data class Error(val message: String, val isNetworkError: Boolean = false) : RepoResult<Nothing>
}

data class OtpSession(
    val requestId: String,
    val phoneNumber: String,
    val expiresInSeconds: Int,
    val isDevSandbox: Boolean
)

data class CartValidationSummary(
    val valid: Boolean,
    val subtotalCdf: Long,
    val deliveryFeeCdf: Long,
    val serviceFeeCdf: Long,
    val discountCdf: Long,
    val totalCdf: Long,
    val promoMessage: String? = null,
    val unavailableMealIds: List<String> = emptyList(),
    val deliveryNeighborhood: String? = null,
    val zoneClosedMessage: String? = null,
    val loyaltyDiscountCdf: Long = 0L
)

class CryptyRepository(
    private val db: CryptyDatabase,
    private val prefs: SessionPreferences,
    private val connectTimeoutSeconds: Long = 12L,
    private val readTimeoutSeconds: Long = 20L,
    private val writeTimeoutSeconds: Long = 20L,
    private val cartDataStore: CartDataStore = CartDataStore(prefs.appContext)
) {
    private val _backendConfig = MutableStateFlow(
        BackendConfig(
            support = SupportConfig(
                phoneNumber = BuildConfig.SUPPORT_PHONE,
                whatsappNumber = BuildConfig.SUPPORT_WHATSAPP
            )
        )
    )
    val backendConfig: StateFlow<BackendConfig> = _backendConfig.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _remoteRestaurantReviews = MutableStateFlow<Map<String, List<RestaurantReview>>>(emptyMap())

    val currentUser: Flow<User?> = prefs.currentUserFlow
    val backendMode: Flow<BackendMode> = prefs.backendModeFlow
    val apiBaseUrl: Flow<String> = prefs.apiBaseUrlFlow
    val selectedAddressId: Flow<String?> = prefs.selectedAddressIdFlow
    val notificationSettings: Flow<NotificationSettings> = prefs.notificationSettingsFlow
    val fcmToken: Flow<String?> = prefs.fcmTokenFlow

    val restaurants: Flow<List<Restaurant>> = db.catalogDao().observeRestaurants()
        .map { list -> list.map { it.toDomain() } }

    val allMeals: Flow<List<Meal>> = db.catalogDao().observeAllMeals()
        .map { list -> list.map { it.toDomain() } }

    val cartItems: Flow<List<CartItem>> = cartDataStore.cartItemsFlow

    val favorites: Flow<List<FavoriteEntity>> = db.favoriteDao().observeFavorites()

    val notifications: Flow<List<AppNotification>> = db.notificationDao().observeNotifications()
        .map { list -> list.map { it.toDomain() } }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val addresses: Flow<List<Address>> = currentUser.flatMapLatest { user ->
        if (user == null) flowOf(emptyList())
        else db.addressDao().observeAddresses(user.id).map { list -> list.map { it.toDomain() } }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val orders: Flow<List<Order>> = currentUser.flatMapLatest { user ->
        if (user == null) flowOf(emptyList())
        else db.orderDao().observeOrdersForUser(user.id).map { list -> list.map { it.toDomain() } }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val pastOrders: Flow<List<Order>> = currentUser.flatMapLatest { user ->
        if (user == null) flowOf(emptyList())
        else db.orderDao().observePastOrdersForUser(user.id).map { list -> list.map { it.toDomain() } }
    }

    val loyaltySummary: Flow<LoyaltySummary> = combine(
        currentUser,
        orders,
        prefs.loyaltyStateFlow
    ) { user, userOrders, loyaltyPrefs ->
        val deliveredOrders = userOrders.filter { it.orderStatus == OrderStatus.LIVREE }
        val earnedFromOrders = deliveredOrders.sumOf { order ->
            maxOf(10, (order.subtotalCdf / 1000L).toInt())
        }
        val balance = (earnedFromOrders + loyaltyPrefs.bonusPoints - loyaltyPrefs.redeemedPoints).coerceAtLeast(0)
        val ownCode = buildUserReferralCode(user)
        val referralDiscount = if (!loyaltyPrefs.appliedReferralCode.isNullOrBlank() && !loyaltyPrefs.referralRewardUsed) {
            1500L
        } else {
            0L
        }
        LoyaltySummary(
            pointsBalance = balance,
            deliveredOrdersCount = deliveredOrders.size,
            referralCode = ownCode,
            appliedReferralCode = loyaltyPrefs.appliedReferralCode,
            referralDiscountAvailableCdf = referralDiscount,
            pointsRewardDiscountCdf = 1500L,
            pointsCostForReward = 100
        )
    }

    private fun buildUserReferralCode(user: User?): String {
        if (user == null) return "CRYPTY-LIKASI"
        val digits = user.phoneNumber.filter { it.isDigit() }
        val suffix = digits.takeLast(4).ifBlank { user.id.takeLast(4).uppercase() }
        return "CRYPTY-$suffix"
    }

    private suspend fun api(): CryptyApiService {
        val baseUrl = prefs.getApiBaseUrl()
        return RetrofitClient.create(
            baseUrl = baseUrl,
            sessionPreferences = prefs,
            connectTimeoutSeconds = connectTimeoutSeconds,
            readTimeoutSeconds = readTimeoutSeconds,
            writeTimeoutSeconds = writeTimeoutSeconds
        )
    }

    private suspend fun networkApi(): ApiService {
        val baseUrl = prefs.getApiBaseUrl()
        return ApiServiceFactory.create(
            baseUrl = baseUrl,
            sessionPreferences = prefs,
            connectTimeoutSeconds = connectTimeoutSeconds,
            readTimeoutSeconds = readTimeoutSeconds,
            writeTimeoutSeconds = writeTimeoutSeconds
        )
    }

    suspend fun initializeOfflineCacheIfNeeded() {
        if (db.catalogDao().countRestaurants() == 0) {
            db.catalogDao().upsertRestaurants(LikasiCatalogSeed.restaurants.map { it.toEntity() })
            db.catalogDao().upsertMeals(LikasiCatalogSeed.meals.map { it.toEntity() })
        }
        migrateLegacyRoomCartIfNeeded()
    }

    private suspend fun migrateLegacyRoomCartIfNeeded() {
        if (cartDataStore.getCartItemsOnce().isEmpty()) {
            val legacyItems = db.cartDao().getCartItemsOnce().mapNotNull { it.toDomain() }
            if (legacyItems.isNotEmpty()) {
                cartDataStore.saveCartItems(legacyItems)
                db.cartDao().clearCart()
            }
        }
    }

    suspend fun refreshPublicConfigAndCatalog(): RepoResult<Unit> {
        initializeOfflineCacheIfNeeded()
        val mode = prefs.getBackendMode()
        if (mode == BackendMode.DEVELOPMENT_SANDBOX) {
            return RepoResult.Success(Unit)
        }
        _isSyncing.value = true
        return try {
            val service = api()
            val catalogService = networkApi()
            val configDto = service.getPublicConfig()
            _backendConfig.value = configDto.toDomain()
            val restaurantsResponse = catalogService.getRestaurants()
            val remoteRestaurants = if (restaurantsResponse.isSuccessful) {
                restaurantsResponse.body().orEmpty()
            } else {
                emptyList()
            }
            val remotePopular = service.getPopularMeals().map { it.toDomain() }
            if (remoteRestaurants.isNotEmpty()) {
                db.catalogDao().upsertRestaurants(remoteRestaurants.map { it.toEntity() })
            }
            if (remotePopular.isNotEmpty()) {
                db.catalogDao().upsertMeals(remotePopular.map { it.toEntity() })
            }
            RepoResult.Success(Unit)
        } catch (e: IOException) {
            RepoResult.Error(
                "Connexion au serveur CRYPTY impossible. Affichage des données enregistrées localement.",
                isNetworkError = true
            )
        } catch (e: HttpException) {
            RepoResult.Error("Erreur serveur (${e.code()}) lors de la synchronisation du catalogue.")
        } finally {
            _isSyncing.value = false
        }
    }

    fun observeRestaurant(id: String): Flow<Restaurant?> =
        db.catalogDao().observeRestaurantById(id).map { it?.toDomain() }

    fun observeMealsForRestaurant(restaurantId: String): Flow<List<Meal>> =
        db.catalogDao().observeMealsForRestaurant(restaurantId).map { list -> list.map { it.toDomain() } }

    suspend fun getCachedMealsForRestaurantOnce(restaurantId: String): List<Meal> {
        initializeOfflineCacheIfNeeded()
        return db.catalogDao().observeMealsForRestaurant(restaurantId).first().map { it.toDomain() }
    }

    suspend fun syncRestaurantMeals(restaurantId: String): RepoResult<List<Meal>> {
        initializeOfflineCacheIfNeeded()
        if (prefs.getBackendMode() == BackendMode.DEVELOPMENT_SANDBOX) {
            return RepoResult.Success(getCachedMealsForRestaurantOnce(restaurantId))
        }
        return try {
            val response = networkApi().getMenu(restaurantId)
            if (response.isSuccessful) {
                val meals = response.body().orEmpty()
                if (meals.isNotEmpty()) {
                    db.catalogDao().upsertMeals(meals.map { it.toEntity() })
                }
                val resolved = if (meals.isNotEmpty()) meals else getCachedMealsForRestaurantOnce(restaurantId)
                RepoResult.Success(resolved)
            } else {
                RepoResult.Error("Impossible d'actualiser le menu (${response.code()}). Affichage du cache local.")
            }
        } catch (e: IOException) {
            RepoResult.Error(
                "Connexion internet indisponible. Affichage du menu en cache.",
                isNetworkError = true
            )
        } catch (e: HttpException) {
            RepoResult.Error("Erreur serveur (${e.code()}) lors de la récupération du menu.")
        }
    }

    fun observeRestaurantReviews(restaurantId: String): Flow<List<RestaurantReview>> =
        combine(
            _remoteRestaurantReviews.map { it[restaurantId].orEmpty() },
            db.orderDao().observeReviewedOrdersForRestaurant(restaurantId),
            currentUser
        ) { remoteReviews, reviewedEntities, user ->
            val localReviews = reviewedEntities.mapNotNull { entity ->
                val order = entity.toDomain()
                val rev = order.review ?: return@mapNotNull null
                RestaurantReview(
                    id = "local_${order.id}",
                    orderId = order.id,
                    restaurantId = order.restaurantId,
                    authorName = user?.takeIf { it.id == order.userId }?.fullName ?: "Client Likasi",
                    restaurantRating = rev.restaurantRating,
                    deliveryRating = rev.deliveryRating,
                    comment = rev.comment,
                    submittedAtEpochMs = rev.submittedAtEpochMs
                )
            }
            val combinedByOrderId = linkedMapOf<String, RestaurantReview>()
            (localReviews + remoteReviews).forEach { review ->
                val key = review.orderId.ifBlank { review.id }
                if (key !in combinedByOrderId) {
                    combinedByOrderId[key] = review
                }
            }
            combinedByOrderId.values.sortedByDescending { it.submittedAtEpochMs }
        }

    suspend fun refreshRestaurantReviews(restaurantId: String) {
        if (prefs.getBackendMode() == BackendMode.DEVELOPMENT_SANDBOX) return
        runCatching {
            val reviews = api().getRestaurantReviews(restaurantId).map { it.toDomain(restaurantId) }
            _remoteRestaurantReviews.value = _remoteRestaurantReviews.value + (restaurantId to reviews)
        }
    }

    // --- Authentication (+243 Phone + OTP + JWT) ---

    suspend fun requestOtp(rawPhone: String, purpose: String): RepoResult<OtpSession> {
        val phoneError = Validators.validateCongoPhoneError(rawPhone)
        if (phoneError != null) return RepoResult.Error(phoneError)
        val normalized = Validators.normalizeCongoPhone(rawPhone)

        return if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            try {
                val res = api().requestOtp(OtpRequestDto(phoneNumber = normalized, purpose = purpose))
                RepoResult.Success(
                    OtpSession(
                        requestId = res.requestId,
                        phoneNumber = normalized,
                        expiresInSeconds = res.expiresInSeconds,
                        isDevSandbox = false
                    )
                )
            } catch (e: IOException) {
                RepoResult.Error(
                    "Réseau indisponible. Vérifiez votre connexion ou activez le mode développement.",
                    isNetworkError = true
                )
            } catch (e: HttpException) {
                RepoResult.Error("Échec d'envoi du code OTP (${e.code()}). Vérifiez le numéro ou le serveur.")
            }
        } else {
            // Development sandbox: never pretends SMS was delivered; explicitly flagged as local test session
            RepoResult.Success(
                data = OtpSession(
                    requestId = "dev_req_${UUID.randomUUID()}",
                    phoneNumber = normalized,
                    expiresInSeconds = 300,
                    isDevSandbox = true
                ),
                infoMessage = "Mode Développement : aucun SMS réel envoyé. Saisissez n'importe quel code à 6 chiffres pour tester."
            )
        }
    }

    suspend fun verifyOtpAndAuthenticate(
        session: OtpSession,
        otpCode: String,
        fullName: String?,
        email: String?
    ): RepoResult<Pair<User, Boolean>> {
        val otpError = Validators.validateOtpError(otpCode)
        if (otpError != null) return RepoResult.Error(otpError)

        return if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            try {
                val res = api().verifyOtp(
                    OtpVerifyDto(
                        phoneNumber = session.phoneNumber,
                        otpCode = otpCode.trim(),
                        requestId = session.requestId,
                        fullName = fullName?.trim()?.takeIf { it.isNotEmpty() },
                        email = email?.trim()?.takeIf { it.isNotEmpty() }
                    )
                )
                val user = res.user.toDomain()
                prefs.saveSession(res.accessToken, res.refreshToken, user)
                syncAddressesAndOrdersQuietly(user.id)
                syncStoredFcmTokenIfAvailable()
                RepoResult.Success(user to res.isNewUser)
            } catch (e: IOException) {
                RepoResult.Error("Impossible de joindre le serveur d'authentification.", isNetworkError = true)
            } catch (e: HttpException) {
                val msg = if (e.code() == 400 || e.code() == 401) {
                    "Code OTP invalide ou expiré."
                } else {
                    "Erreur d'authentification (${e.code()})."
                }
                RepoResult.Error(msg)
            }
        } else {
            val cleanName = fullName?.trim().orEmpty()
            val userId = "usr_${session.phoneNumber.removePrefix("+")}"
            val existingUser = prefs.currentUserFlow.first()?.takeIf { it.phoneNumber == session.phoneNumber }
            val resolvedName = cleanName.ifBlank { existingUser?.fullName ?: "Client CRYPTY" }
            val isNewProfileNeeded = cleanName.isBlank() && existingUser == null
            val user = User(
                id = userId,
                fullName = resolvedName,
                phoneNumber = session.phoneNumber,
                email = email?.trim().orEmpty(),
                profileImage = existingUser?.profileImage
            )
            prefs.saveSession(
                accessToken = "dev_jwt_${UUID.randomUUID()}",
                refreshToken = null,
                user = user
            )
            ensureDefaultLikasiAddressInSandbox(user)
            RepoResult.Success(user to isNewProfileNeeded)
        }
    }

    suspend fun enterDevelopmentPreviewSession(): RepoResult<User> {
        prefs.setBackendMode(BackendMode.DEVELOPMENT_SANDBOX)
        initializeOfflineCacheIfNeeded()
        val user = User(
            id = "usr_243810000001",
            fullName = "Client Likasi (Aperçu)",
            phoneNumber = "+243810000001",
            email = "client.likasi@crypty.cd"
        )
        prefs.saveSession("dev_preview_jwt", null, user)
        ensureDefaultLikasiAddressInSandbox(user)
        return RepoResult.Success(user)
    }

    private suspend fun ensureDefaultLikasiAddressInSandbox(user: User) {
        val existing = db.addressDao().getAddressesOnce(user.id)
        if (existing.isEmpty()) {
            val defaultAddress = Address(
                id = "addr_likasi_default",
                userId = user.id,
                label = "Domicile",
                neighborhood = "Centre-Ville",
                avenue = "Boulevard de l'Indépendance",
                landmark = "Près de la Poste Centrale de Likasi",
                latitude = -10.9886,
                longitude = 26.7333,
                instructions = "Appeler à l'arrivée devant le portail gris.",
                phoneNumber = user.phoneNumber,
                isDefault = true
            )
            db.addressDao().upsertAddress(defaultAddress.toEntity())
            prefs.setSelectedAddressId(defaultAddress.id)
        }
    }

    suspend fun updateProfile(fullName: String, email: String, profileImage: String?): RepoResult<User> {
        val nameErr = Validators.validateFullNameError(fullName)
        if (nameErr != null) return RepoResult.Error(nameErr)
        val emailErr = Validators.validateEmailError(email)
        if (emailErr != null) return RepoResult.Error(emailErr)

        val current = prefs.currentUserFlow.first()
            ?: return RepoResult.Error("Session expirée. Veuillez vous reconnecter.")

        return if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            try {
                val updated = api().updateProfile(
                    UpdateProfileDto(fullName.trim(), email.trim(), profileImage)
                ).toDomain()
                prefs.updateUser(updated)
                RepoResult.Success(updated, "Profil mis à jour.")
            } catch (e: IOException) {
                RepoResult.Error("Pas de connexion internet pour enregistrer le profil.", isNetworkError = true)
            } catch (e: HttpException) {
                RepoResult.Error("Échec de mise à jour du profil (${e.code()}).")
            }
        } else {
            val updated = current.copy(
                fullName = fullName.trim(),
                email = email.trim(),
                profileImage = profileImage ?: current.profileImage
            )
            prefs.updateUser(updated)
            RepoResult.Success(updated, "Profil enregistré localement (Mode Développement).")
        }
    }

    suspend fun uploadProfilePhoto(context: Context, imageUri: Uri): RepoResult<User> {
        val current = prefs.currentUserFlow.first()
            ?: return RepoResult.Error("Session expirée. Veuillez vous reconnecter.")

        val payloadResult = ImageUploadHelper.prepareAvatarPayload(context, imageUri, current.id)
        val payload = payloadResult.getOrElse { err ->
            return RepoResult.Error(err.message ?: "Impossible de préparer la photo sélectionnée.")
        }

        return if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            try {
                val part = ImageUploadHelper.buildMultipartPart(payload)
                val response = api().uploadProfileAvatar(part)
                val updated = response.user?.toDomain() ?: current.copy(profileImage = response.profileImage)
                prefs.updateUser(updated)
                RepoResult.Success(updated, "Photo de profil mise à jour sur le serveur.")
            } catch (e: IOException) {
                RepoResult.Error(
                    "Connexion impossible pour téléverser votre photo. Réessayez avec une meilleure connexion.",
                    isNetworkError = true
                )
            } catch (e: HttpException) {
                val msg = when (e.code()) {
                    401 -> "Session expirée. Veuillez vous reconnecter pour changer votre photo."
                    413 -> "L'image dépasse la taille maximale autorisée par le serveur."
                    415 -> "Format d'image non supporté. Utilisez JPEG, PNG ou WebP."
                    else -> "Échec du téléversement de la photo (${e.code()})."
                }
                RepoResult.Error(msg)
            }
        } else {
            val savedUri = ImageUploadHelper.saveSandboxAvatarLocally(context, payload)
            val updated = current.copy(profileImage = savedUri.toString())
            prefs.updateUser(updated)
            RepoResult.Success(
                updated,
                "Photo enregistrée localement (Mode Développement — aucun envoi serveur)."
            )
        }
    }

    suspend fun logout() {
        if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            runCatching { api().logout() }
        }
        prefs.clearSession()
    }

    suspend fun deleteAccount(): RepoResult<Unit> {
        val current = prefs.currentUserFlow.first()
        if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            try {
                api().deleteAccount()
            } catch (e: IOException) {
                return RepoResult.Error("Connexion requise pour supprimer votre compte.", isNetworkError = true)
            } catch (e: HttpException) {
                return RepoResult.Error("Impossible de supprimer le compte (${e.code()}).")
            }
        }
        if (current != null) {
            db.addressDao().deleteAllForUser(current.id)
        }
        cartDataStore.clearCart()
        db.cartDao().clearCart()
        db.favoriteDao().clearFavorites()
        prefs.clearSession()
        return RepoResult.Success(Unit)
    }

    // --- Cart Management (Single-Restaurant Enforcement + DataStore Persistent Storage) ---

    suspend fun hasRestaurantConflict(newRestaurantId: String): String? {
        val currentItems = cartDataStore.getCartItemsOnce()
        val existingRestaurant = currentItems.firstOrNull() ?: return null
        return if (existingRestaurant.restaurantId != newRestaurantId) {
            existingRestaurant.restaurantName
        } else {
            null
        }
    }

    suspend fun addToCart(
        meal: Meal,
        restaurant: Restaurant,
        quantity: Int,
        selectedOptions: Map<String, MealOptionChoice>,
        selectedExtras: List<ExtraIngredient>,
        specialInstructions: String,
        replaceExistingCart: Boolean
    ): RepoResult<Unit> {
        if (!meal.available) {
            return RepoResult.Error("Ce plat est temporairement en rupture de stock.")
        }
        if (!restaurant.isOpen) {
            return RepoResult.Error("${restaurant.name} est actuellement fermé (${restaurant.openingHours}).")
        }
        val unavailableChoice = selectedOptions.values.firstOrNull { !it.available }
        if (unavailableChoice != null) {
            return RepoResult.Error("L'option « ${unavailableChoice.label} » est en rupture de stock.")
        }
        val unavailableExtra = selectedExtras.firstOrNull { !it.available }
        if (unavailableExtra != null) {
            return RepoResult.Error("Le supplément « ${unavailableExtra.name} » est en rupture de stock.")
        }
        val currentItems = if (replaceExistingCart) {
            emptyList()
        } else {
            val conflictName = hasRestaurantConflict(restaurant.id)
            if (conflictName != null) {
                return RepoResult.Error("CONFLICT:$conflictName")
            }
            cartDataStore.getCartItemsOnce()
        }

        val signature = buildString {
            append(meal.id)
            append("|")
            append(selectedOptions.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value.id}" })
            append("|")
            append(selectedExtras.sortedBy { it.id }.joinToString(",") { it.id })
            append("|")
            append(specialInstructions.trim())
        }

        val matchingIndex = currentItems.indexOfFirst { item ->
            val itemSig = buildString {
                append(item.meal.id)
                append("|")
                append(item.selectedOptions.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value.id}" })
                append("|")
                append(item.selectedExtras.sortedBy { it.id }.joinToString(",") { it.id })
                append("|")
                append(item.specialInstructions.trim())
            }
            itemSig == signature
        }

        val updatedItems = if (matchingIndex >= 0) {
            currentItems.mapIndexed { index, existing ->
                if (index == matchingIndex) existing.copy(quantity = existing.quantity + quantity) else existing
            }
        } else {
            val newItem = CartItem(
                id = UUID.randomUUID().toString(),
                meal = meal,
                restaurantId = restaurant.id,
                restaurantName = restaurant.name,
                quantity = quantity,
                selectedOptions = selectedOptions,
                selectedExtras = selectedExtras,
                specialInstructions = specialInstructions.trim()
            )
            currentItems + newItem
        }
        cartDataStore.saveCartItems(updatedItems)
        return RepoResult.Success(Unit, "Ajouté au panier")
    }

    suspend fun updateCartItemQuantity(itemId: String, newQuantity: Int) {
        val currentItems = cartDataStore.getCartItemsOnce()
        val updatedItems = if (newQuantity <= 0) {
            currentItems.filterNot { it.id == itemId }
        } else {
            currentItems.map { item ->
                if (item.id == itemId) item.copy(quantity = newQuantity) else item
            }
        }
        cartDataStore.saveCartItems(updatedItems)
    }

    suspend fun updateCartItemOptions(
        itemId: String,
        selectedOptions: Map<String, MealOptionChoice>,
        selectedExtras: List<ExtraIngredient>,
        specialInstructions: String
    ) {
        val currentItems = cartDataStore.getCartItemsOnce()
        if (currentItems.none { it.id == itemId }) return
        val updatedItems = currentItems.map { item ->
            if (item.id == itemId) {
                item.copy(
                    selectedOptions = selectedOptions,
                    selectedExtras = selectedExtras,
                    specialInstructions = specialInstructions.trim()
                )
            } else {
                item
            }
        }
        cartDataStore.saveCartItems(updatedItems)
    }

    suspend fun removeCartItem(itemId: String) {
        val updatedItems = cartDataStore.getCartItemsOnce().filterNot { it.id == itemId }
        cartDataStore.saveCartItems(updatedItems)
    }

    suspend fun clearCart() {
        cartDataStore.clearCart()
    }

    /**
     * Revalidates cart prices, product availability, neighborhood delivery fee, closed-zone status,
     * and promo code against the FastAPI backend (or deterministic local calculation in dev mode).
     */
    suspend fun validateCartForCheckout(
        items: List<CartItem>,
        restaurant: Restaurant?,
        promoCode: String?,
        deliveryNeighborhood: String? = null,
        redeemLoyaltyPoints: Boolean = false
    ): RepoResult<CartValidationSummary> {
        if (items.isEmpty()) return RepoResult.Error("Votre panier est vide.")
        val restId = items.first().restaurantId
        val cleanPromo = promoCode?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        val cleanNeighborhood = deliveryNeighborhood?.trim()?.takeIf { it.isNotEmpty() }
        val zone = cleanNeighborhood?.let {
            LikasiDeliveryZones.resolveZone(
                neighborhood = it,
                zones = _backendConfig.value.deliveryZones,
                fallbackFeeCdf = restaurant?.deliveryFeeCdf ?: 3500L
            )
        }
        val currentLoyalty = loyaltySummary.first()
        val referralRewardActive = currentLoyalty.referralDiscountAvailableCdf > 0L
        val usePoints = redeemLoyaltyPoints && currentLoyalty.canRedeemPoints

        if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            return try {
                val res = api().validateCart(
                    CartValidateRequestDto(
                        restaurantId = restId,
                        promoCode = cleanPromo,
                        deliveryNeighborhood = cleanNeighborhood,
                        redeemLoyaltyPoints = usePoints,
                        referralCode = if (referralRewardActive) currentLoyalty.appliedReferralCode else null,
                        items = items.map { item ->
                            CartValidationItemDto(
                                mealId = item.meal.id,
                                quantity = item.quantity,
                                optionChoiceIds = item.selectedOptions.values.map { it.id },
                                extraIds = item.selectedExtras.map { it.id },
                                specialInstructions = item.specialInstructions
                            )
                        }
                    )
                )
                RepoResult.Success(
                    CartValidationSummary(
                        valid = res.valid && !res.zoneClosed,
                        subtotalCdf = res.subtotalCdf,
                        deliveryFeeCdf = res.deliveryFeeCdf,
                        serviceFeeCdf = res.serviceFeeCdf,
                        discountCdf = res.discountCdf,
                        totalCdf = res.totalCdf,
                        promoMessage = res.promoMessage,
                        unavailableMealIds = res.unavailableMealIds,
                        deliveryNeighborhood = cleanNeighborhood,
                        zoneClosedMessage = if (res.zoneClosed) {
                            res.zoneMessage ?: "Zone temporairement fermée à la livraison."
                        } else null,
                        loyaltyDiscountCdf = res.loyaltyDiscountCdf
                    )
                )
            } catch (e: IOException) {
                RepoResult.Error(
                    "Impossible de revérifier les prix auprès du serveur. Vérifiez votre connexion.",
                    isNetworkError = true
                )
            } catch (e: HttpException) {
                RepoResult.Error("Erreur de validation du panier (${e.code()}).")
            }
        }

        // Local validation against latest cached Room catalog prices, stock availability & Likasi delivery zone tariffs
        val unavailable = mutableListOf<String>()
        var subtotal = 0L
        for (item in items) {
            val latestMeal = db.catalogDao().getMealById(item.meal.id)?.toDomain()
            val optionUnavailable = latestMeal != null && item.selectedOptions.any { (groupId, chosen) ->
                val liveChoice = latestMeal.options.firstOrNull { it.id == groupId }
                    ?.choices?.firstOrNull { it.id == chosen.id }
                liveChoice != null && !liveChoice.available
            }
            val extraUnavailable = latestMeal != null && item.selectedExtras.any { chosenExtra ->
                val liveExtra = latestMeal.extras.firstOrNull { it.id == chosenExtra.id }
                liveExtra != null && !liveExtra.available
            }
            if (latestMeal == null || !latestMeal.available || optionUnavailable || extraUnavailable) {
                unavailable += item.meal.id
            } else {
                val optionsDelta = item.selectedOptions.values.sumOf { it.priceDeltaCdf }
                val extrasDelta = item.selectedExtras.sumOf { it.priceCdf }
                subtotal += (latestMeal.priceCdf + optionsDelta + extrasDelta) * item.quantity
            }
        }
        val deliveryFee = zone?.feeCdf ?: (restaurant?.deliveryFeeCdf ?: 3500L)
        val serviceFee = _backendConfig.value.serviceFeeCdf
        val (promoDiscount, promoMsg) = when (cleanPromo) {
            "LIKASI10" -> ((subtotal * 10L) / 100L) to "Code LIKASI10 appliqué (-10% sur les plats)"
            "BIENVENUE" -> minOf(3000L, subtotal) to "Code BIENVENUE appliqué (-3 000 CDF)"
            null -> 0L to null
            else -> 0L to "Code promo non reconnu"
        }
        var loyaltyBenefit = 0L
        if (referralRewardActive) {
            loyaltyBenefit += minOf(currentLoyalty.referralDiscountAvailableCdf, (deliveryFee - loyaltyBenefit).coerceAtLeast(0L))
        }
        if (usePoints) {
            loyaltyBenefit += minOf(currentLoyalty.pointsRewardDiscountCdf, (deliveryFee - loyaltyBenefit).coerceAtLeast(0L))
        }
        val totalDiscount = promoDiscount + loyaltyBenefit
        val zoneClosedMsg = if (zone != null && !zone.isAvailable) {
            zone.closureReason ?: "Le quartier ${zone.neighborhood} est temporairement fermé à la livraison."
        } else null
        val total = (subtotal + deliveryFee + serviceFee - totalDiscount).coerceAtLeast(0L)
        return RepoResult.Success(
            CartValidationSummary(
                valid = unavailable.isEmpty() && zoneClosedMsg == null,
                subtotalCdf = subtotal,
                deliveryFeeCdf = deliveryFee,
                serviceFeeCdf = serviceFee,
                discountCdf = totalDiscount,
                totalCdf = total,
                promoMessage = promoMsg,
                unavailableMealIds = unavailable.distinct(),
                deliveryNeighborhood = zone?.neighborhood ?: cleanNeighborhood,
                zoneClosedMessage = zoneClosedMsg,
                loyaltyDiscountCdf = loyaltyBenefit
            )
        )
    }

    // --- Delivery Addresses (Likasi) ---

    suspend fun saveAddress(address: Address): RepoResult<Address> {
        val currentUser = prefs.currentUserFlow.first()
            ?: return RepoResult.Error("Connectez-vous pour enregistrer une adresse.")
        val validationErr = Validators.validateLikasiAddressError(
            neighborhood = address.neighborhood,
            avenue = address.avenue,
            landmark = address.landmark,
            phone = address.phoneNumber
        )
        if (validationErr != null) return RepoResult.Error(validationErr)

        val normalizedPhone = if (address.phoneNumber.isBlank()) currentUser.phoneNumber
        else Validators.normalizeCongoPhone(address.phoneNumber)

        val prepared = address.copy(
            userId = currentUser.id,
            phoneNumber = normalizedPhone
        )

        return if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            try {
                val saved = if (prepared.id.isBlank()) {
                    api().createAddress(prepared.toDto()).toDomain(currentUser.id)
                } else {
                    api().updateAddress(prepared.id, prepared.toDto()).toDomain(currentUser.id)
                }
                if (saved.isDefault) db.addressDao().clearDefaultForUser(currentUser.id)
                db.addressDao().upsertAddress(saved.toEntity())
                prefs.setSelectedAddressId(saved.id)
                RepoResult.Success(saved, "Adresse enregistrée.")
            } catch (e: IOException) {
                RepoResult.Error("Connexion requise pour synchroniser l'adresse.", isNetworkError = true)
            } catch (e: HttpException) {
                RepoResult.Error("Erreur serveur lors de l'enregistrement de l'adresse.")
            }
        } else {
            val id = prepared.id.ifBlank { "addr_${UUID.randomUUID()}" }
            val saved = prepared.copy(id = id)
            if (saved.isDefault) db.addressDao().clearDefaultForUser(currentUser.id)
            db.addressDao().upsertAddress(saved.toEntity())
            prefs.setSelectedAddressId(saved.id)
            RepoResult.Success(saved, "Adresse enregistrée à Likasi.")
        }
    }

    suspend fun selectDefaultAddress(addressId: String) {
        val user = prefs.currentUserFlow.first() ?: return
        db.addressDao().clearDefaultForUser(user.id)
        val existing = db.addressDao().getAddressesOnce(user.id).firstOrNull { it.id == addressId }
        if (existing != null) {
            db.addressDao().upsertAddress(existing.copy(isDefault = true))
        }
        prefs.setSelectedAddressId(addressId)
    }

    suspend fun deleteAddress(addressId: String) {
        if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            runCatching { api().deleteAddress(addressId) }
        }
        db.addressDao().deleteAddress(addressId)
    }

    // --- Checkout & Orders ---

    suspend fun submitOrder(
        idempotencyKey: String,
        items: List<CartItem>,
        restaurant: Restaurant,
        address: Address,
        contactPhone: String,
        paymentMethod: PaymentMethod,
        promoCode: String?,
        validationSummary: CartValidationSummary,
        scheduledSlotLabel: String? = null,
        cashTenderedCdf: Long? = null,
        deliveryInstructions: String? = null,
        redeemLoyaltyPoints: Boolean = false
    ): RepoResult<Order> {
        val user = prefs.currentUserFlow.first()
            ?: return RepoResult.Error("Veuillez vous connecter pour commander.")
        val phoneErr = Validators.validateCongoPhoneError(contactPhone)
        if (phoneErr != null) return RepoResult.Error(phoneErr)

        val zone = LikasiDeliveryZones.resolveZone(
            neighborhood = address.neighborhood,
            zones = _backendConfig.value.deliveryZones,
            fallbackFeeCdf = restaurant.deliveryFeeCdf
        )
        if (!zone.isAvailable) {
            return RepoResult.Error(
                zone.closureReason ?: "Le quartier ${zone.neighborhood} est temporairement fermé à la livraison."
            )
        }

        if (paymentMethod == PaymentMethod.CASH_ON_DELIVERY && cashTenderedCdf != null && cashTenderedCdf < validationSummary.totalCdf) {
            return RepoResult.Error("Le billet indiqué est inférieur au montant total de la commande.")
        }

        val paymentConfig = _backendConfig.value.paymentMethods.firstOrNull { it.method == paymentMethod }
        if (paymentConfig != null && !paymentConfig.enabled) {
            return RepoResult.Error(
                paymentConfig.disabledReason ?: "Ce mode de paiement est temporairement désactivé par l'administrateur."
            )
        }

        val currentLoyalty = loyaltySummary.first()
        val usePoints = redeemLoyaltyPoints && currentLoyalty.canRedeemPoints
        val referralCodeUsed = currentLoyalty.appliedReferralCode?.takeIf { currentLoyalty.referralDiscountAvailableCdf > 0L }

        val normalizedPhone = Validators.normalizeCongoPhone(contactPhone)
        val cleanSlot = scheduledSlotLabel?.trim()?.takeIf { it.isNotEmpty() }
        val sanitizedCashBill = if (paymentMethod == PaymentMethod.CASH_ON_DELIVERY) cashTenderedCdf else null
        val effectiveInstructions = (deliveryInstructions ?: address.instructions).trim()
        val orderAddress = address.copy(instructions = effectiveInstructions)

        if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            return try {
                val orderService = api()
                val created = orderService.createOrder(
                    idempotencyKey = idempotencyKey,
                    request = CreateOrderRequestDto(
                        restaurantId = restaurant.id,
                        addressId = address.id,
                        contactPhone = normalizedPhone,
                        paymentMethod = paymentMethod.apiKey,
                        promoCode = promoCode?.trim()?.takeIf { it.isNotEmpty() },
                        scheduledSlotLabel = cleanSlot,
                        cashTenderedCdf = sanitizedCashBill,
                        deliveryInstructions = effectiveInstructions.takeIf { it.isNotEmpty() },
                        redeemLoyaltyPoints = usePoints,
                        referralCode = referralCodeUsed,
                        items = items.map { item ->
                            CartValidationItemDto(
                                mealId = item.meal.id,
                                quantity = item.quantity,
                                optionChoiceIds = item.selectedOptions.values.map { it.id },
                                extraIds = item.selectedExtras.map { it.id },
                                specialInstructions = item.specialInstructions
                            )
                        }
                    )
                ).toDomain()

                if (paymentMethod.isMobileMoney) {
                    val paymentRes = orderService.initiateMobileMoneyPayment(
                        MobileMoneyInitiateDto(
                            orderId = created.id,
                            provider = paymentMethod.apiKey,
                            payerPhone = normalizedPhone
                        )
                    )
                    // Never mark PAID client-side; persist server-returned status only
                    val updated = created.copy(
                        paymentStatus = PaymentStatus.fromApiKey(paymentRes.paymentStatus)
                    )
                    db.orderDao().upsertOrder(updated.toEntity())
                    cartDataStore.clearCart()
                    consumeLoyaltyBenefitsAfterOrder(usePoints, currentLoyalty.pointsCostForReward, referralCodeUsed != null)
                    insertLocalNotification(
                        title = "Commande ${updated.reference} enregistrée",
                        message = paymentRes.message,
                        type = "order_created",
                        orderId = updated.id
                    )
                    RepoResult.Success(updated, paymentRes.message)
                } else {
                    db.orderDao().upsertOrder(created.toEntity())
                    cartDataStore.clearCart()
                    consumeLoyaltyBenefitsAfterOrder(usePoints, currentLoyalty.pointsCostForReward, referralCodeUsed != null)
                    insertLocalNotification(
                        title = "Commande ${created.reference} envoyée",
                        message = "En attente de confirmation par l'équipe CRYPTY.",
                        type = "order_created",
                        orderId = created.id
                    )
                    RepoResult.Success(created)
                }
            } catch (e: IOException) {
                RepoResult.Error(
                    "Réseau indisponible. Votre panier a été conservé afin d'éviter toute perte ou double commande.",
                    isNetworkError = true
                )
            } catch (e: HttpException) {
                RepoResult.Error("Impossible de valider la commande (${e.code()}). Votre panier est intact.")
            }
        }

        // Development Sandbox Mode:
        // Mobile Money never invents a fake paid confirmation — it honestly records AWAITING_VERIFICATION.
        val existingByKey = db.orderDao().getOrderByIdOnce(idempotencyKey)
        if (existingByKey != null) {
            return RepoResult.Success(existingByKey.toDomain())
        }

        val now = System.currentTimeMillis()
        val refCode = "CRY-${(now % 1_000_000).toString().padStart(6, '0')}"
        val initialOrderStatus = if (paymentMethod.isMobileMoney) {
            OrderStatus.EN_ATTENTE_CONFIRMATION
        } else {
            OrderStatus.COMMANDE_ENVOYEE
        }
        val initialPaymentStatus = if (paymentMethod.isMobileMoney) {
            PaymentStatus.AWAITING_VERIFICATION
        } else {
            PaymentStatus.CASH_DUE
        }

        val order = Order(
            id = idempotencyKey,
            reference = refCode,
            restaurantId = restaurant.id,
            userId = user.id,
            items = items.map { item ->
                val opts = buildList {
                    addAll(item.selectedOptions.values.map { it.label })
                    addAll(item.selectedExtras.map { "+ ${it.name}" })
                }.joinToString(", ")
                OrderItemSnapshot(
                    mealId = item.meal.id,
                    mealName = item.meal.name,
                    quantity = item.quantity,
                    unitPriceCdf = item.unitPriceCdf,
                    optionsSummary = opts,
                    specialInstructions = item.specialInstructions,
                    selectedOptions = item.selectedOptions,
                    selectedExtras = item.selectedExtras
                )
            },
            subtotal = validationSummary.subtotalCdf,
            deliveryFee = validationSummary.deliveryFeeCdf,
            total = validationSummary.totalCdf,
            paymentMethod = paymentMethod,
            paymentStatus = initialPaymentStatus,
            orderStatus = initialOrderStatus,
            deliveryAddress = orderAddress,
            createdAt = now,
            restaurantName = restaurant.name,
            serviceFeeCdf = validationSummary.serviceFeeCdf,
            discountCdf = validationSummary.discountCdf,
            promoCode = promoCode?.trim()?.uppercase()?.takeIf { it.isNotEmpty() },
            contactPhone = normalizedPhone,
            statusHistory = listOf(
                OrderStatusEvent(
                    statusKey = initialOrderStatus.apiKey,
                    timestampEpochMs = now,
                    note = buildString {
                        append(
                            if (paymentMethod.isMobileMoney) {
                                "Mode Développement : vérification serveur ${paymentMethod.labelFr} requise avant confirmation."
                            } else {
                                "Commande transmise au tableau de bord du fondateur CRYPTY."
                            }
                        )
                        if (cleanSlot != null) {
                            append(" Créneau : $cleanSlot.")
                        }
                    }
                )
            ),
            scheduledSlotLabel = cleanSlot,
            cashTenderedCdf = sanitizedCashBill
        )
        db.orderDao().upsertOrder(order.toEntity())
        cartDataStore.clearCart()
        consumeLoyaltyBenefitsAfterOrder(usePoints, currentLoyalty.pointsCostForReward, referralCodeUsed != null)
        insertLocalNotification(
            title = "Commande ${order.reference} transmise",
            message = if (paymentMethod.isMobileMoney) {
                "En attente de vérification serveur ${paymentMethod.labelFr}."
            } else {
                "Votre commande chez ${restaurant.name} est envoyée."
            },
            type = "order_created",
            orderId = order.id
        )
        return RepoResult.Success(order)
    }

    private suspend fun consumeLoyaltyBenefitsAfterOrder(
        usedPoints: Boolean,
        pointsCost: Int,
        usedReferralReward: Boolean
    ) {
        if (usedPoints) {
            prefs.addRedeemedPoints(pointsCost)
        }
        if (usedReferralReward) {
            prefs.markReferralRewardUsed()
        }
    }

    suspend fun applyReferralCode(rawCode: String): RepoResult<String> {
        val user = prefs.currentUserFlow.first()
            ?: return RepoResult.Error("Connectez-vous pour appliquer un code de parrainage.")
        val clean = rawCode.trim().uppercase()
        if (clean.length < 5 || !clean.all { it.isLetterOrDigit() || it == '-' }) {
            return RepoResult.Error("Code de parrainage invalide (ex. CRYPTY-1234 ou LIKASI-AMI).")
        }
        if (clean == buildUserReferralCode(user)) {
            return RepoResult.Error("Vous ne pouvez pas utiliser votre propre code de parrainage.")
        }
        val existingState = prefs.getLoyaltyStateOnce()
        if (!existingState.appliedReferralCode.isNullOrBlank()) {
            return RepoResult.Error("Un code de parrainage (${existingState.appliedReferralCode}) a déjà été activé sur ce compte.")
        }
        if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            return try {
                api().applyReferralCode(LoyaltyReferralRequestDto(clean))
                prefs.saveAppliedReferralCode(clean)
                RepoResult.Success(clean, "Parrainage activé : -1 500 CDF sur la prochaine livraison et +20 pts bonus !")
            } catch (e: IOException) {
                RepoResult.Error("Connexion requise pour valider ce parrainage.", isNetworkError = true)
            } catch (e: HttpException) {
                val msg = if (e.code() == 404 || e.code() == 400) "Code de parrainage introuvable ou déjà utilisé."
                else "Erreur serveur (${e.code()}) lors de l'activation du parrainage."
                RepoResult.Error(msg)
            }
        }
        prefs.saveAppliedReferralCode(clean)
        insertLocalNotification(
            title = "Parrainage Likasi activé !",
            message = "Le code $clean vous offre -1 500 CDF sur les frais de livraison et +20 pts fidélité.",
            type = "loyalty_referral",
            orderId = null
        )
        return RepoResult.Success(clean, "Parrainage activé : -1 500 CDF sur votre prochaine livraison et +20 pts bonus !")
    }

    fun observeOrder(orderId: String): Flow<Order?> =
        db.orderDao().observeOrderById(orderId).map { it?.toDomain() }

    suspend fun refreshOrder(
        orderId: String,
        notifyOnStatusChange: Boolean = true
    ): RepoResult<Order> {
        if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            return try {
                val previous = db.orderDao().getOrderByIdOnce(orderId)?.toDomain()
                val response = networkApi().getOrderTracking(orderId)
                if (response.isSuccessful && response.body() != null) {
                    val remote = response.body()!!
                    db.orderDao().upsertOrder(remote.toEntity())
                    if (notifyOnStatusChange && previous != null && previous.orderStatus != remote.orderStatus) {
                        notifyLocalAndSystemOrderStatus(remote)
                    }
                    RepoResult.Success(remote)
                } else {
                    RepoResult.Error("Erreur d'actualisation (${response.code()}).")
                }
            } catch (e: IOException) {
                RepoResult.Error("Impossible d'actualiser le statut (hors ligne).", isNetworkError = true)
            }
        }
        val local = db.orderDao().getOrderByIdOnce(orderId)?.toDomain()
            ?: return RepoResult.Error("Commande introuvable.")
        return RepoResult.Success(local)
    }

    private suspend fun notifyLocalAndSystemOrderStatus(order: Order) {
        val (title, body) = OrderPushNotificationHelper.buildOrderStatusCopy(
            status = order.orderStatus,
            orderReference = order.reference,
            restaurantName = order.restaurantName
        )
        insertLocalNotification(
            title = title,
            message = body,
            type = "order_update",
            orderId = order.id
        )
        val settings = prefs.notificationSettingsFlow.first()
        if (OrderPushNotificationHelper.shouldShowSystemNotification("order_update", settings)) {
            CryptyFirebaseMessagingService.showOrderStatusNotification(
                context = prefs.appContext,
                orderId = order.id,
                orderReference = order.reference,
                restaurantName = order.restaurantName,
                status = order.orderStatus
            )
        }
    }

    suspend fun refreshActiveOrders(): RepoResult<List<Order>> {
        val currentUser = prefs.currentUserFlow.first()
            ?: return RepoResult.Success(emptyList())
        if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            return try {
                val remoteOrders = api().getOrders().map { it.toDomain() }
                if (remoteOrders.isNotEmpty()) {
                    db.orderDao().upsertOrders(remoteOrders.map { it.toEntity() })
                }
                RepoResult.Success(remoteOrders)
            } catch (e: IOException) {
                RepoResult.Error("Impossible d'actualiser les commandes en cours.", isNetworkError = true)
            } catch (e: HttpException) {
                RepoResult.Error("Erreur serveur (${e.code()}) lors de l'actualisation.")
            }
        }
        val localActive = db.orderDao().observeOrdersForUser(currentUser.id)
            .first()
            .map { it.toDomain() }
        return RepoResult.Success(localActive)
    }

    suspend fun cancelOrder(orderId: String, reason: String): RepoResult<Order> {
        val current = db.orderDao().getOrderByIdOnce(orderId)?.toDomain()
            ?: return RepoResult.Error("Commande introuvable.")
        if (!current.orderStatus.isCancellable) {
            return RepoResult.Error("Cette commande est déjà confirmée ou en préparation et ne peut plus être annulée ici.")
        }
        if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            return try {
                val updated = api().cancelOrder(orderId, mapOf("reason" to reason)).toDomain()
                db.orderDao().upsertOrder(updated.toEntity())
                insertLocalNotification(
                    title = "Commande ${updated.reference} annulée",
                    message = updated.refundInfo ?: "Votre demande d'annulation a été enregistrée.",
                    type = "order_cancelled",
                    orderId = updated.id
                )
                RepoResult.Success(updated)
            } catch (e: IOException) {
                RepoResult.Error("Connexion requise pour annuler la commande.", isNetworkError = true)
            } catch (e: HttpException) {
                RepoResult.Error("Annulation refusée par le serveur (${e.code()}).")
            }
        }

        val now = System.currentTimeMillis()
        val isRefund = current.paymentStatus == PaymentStatus.PAID
        val newStatus = if (isRefund) OrderStatus.REMBOURSEE else OrderStatus.ANNULEE
        val updated = current.copy(
            orderStatus = newStatus,
            paymentStatus = if (isRefund) PaymentStatus.REFUNDED else current.paymentStatus,
            cancellationReason = reason.ifBlank { "Annulée par le client" },
            refundInfo = if (isRefund) "Remboursement déclenché vers ${current.contactPhone}" else null,
            statusHistory = current.statusHistory + OrderStatusEvent(
                statusKey = newStatus.apiKey,
                timestampEpochMs = now,
                note = reason.ifBlank { "Annulée par le client" }
            )
        )
        db.orderDao().upsertOrder(updated.toEntity())
        insertLocalNotification(
            title = "Commande ${updated.reference} ${newStatus.labelFr.lowercase()}",
            message = updated.cancellationReason ?: "",
            type = "order_cancelled",
            orderId = updated.id
        )
        return RepoResult.Success(updated)
    }

    suspend fun submitOrderReview(
        orderId: String,
        restaurantRating: Int,
        deliveryRating: Int,
        comment: String
    ): RepoResult<Order> {
        val current = db.orderDao().getOrderByIdOnce(orderId)?.toDomain()
            ?: return RepoResult.Error("Commande introuvable.")
        if (current.orderStatus != OrderStatus.LIVREE) {
            return RepoResult.Error("Vous pourrez évaluer cette commande dès qu'elle sera livrée.")
        }
        val restScore = restaurantRating.coerceIn(1, 5)
        val deliveryScore = deliveryRating.coerceIn(1, 5)
        val cleanComment = comment.trim()

        if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            return try {
                val updated = api().submitOrderReview(
                    orderId = orderId,
                    review = OrderReviewRequestDto(
                        restaurantRating = restScore,
                        deliveryRating = deliveryScore,
                        comment = cleanComment
                    )
                ).toDomain()
                db.orderDao().upsertOrder(updated.toEntity())
                RepoResult.Success(updated, "Merci ! Votre avis a bien été enregistré.")
            } catch (e: IOException) {
                RepoResult.Error("Connexion requise pour publier votre avis.", isNetworkError = true)
            } catch (e: HttpException) {
                RepoResult.Error("Impossible d'enregistrer votre avis (${e.code()}).")
            }
        }

        val review = OrderReview(
            restaurantRating = restScore,
            deliveryRating = deliveryScore,
            comment = cleanComment,
            submittedAtEpochMs = System.currentTimeMillis()
        )
        val updated = current.copy(review = review)
        db.orderDao().upsertOrder(updated.toEntity())
        insertLocalNotification(
            title = "Avis enregistré pour ${updated.reference}",
            message = "Note restaurant : $restScore/5 • Livraison : $deliveryScore/5. Merci pour votre retour !",
            type = "order_review",
            orderId = updated.id
        )
        return RepoResult.Success(updated, "Merci ! Votre avis a bien été enregistré.")
    }

    suspend fun reorderFromOrder(order: Order, replaceExistingCart: Boolean): RepoResult<Unit> {
        val restaurant = db.catalogDao().observeRestaurantById(order.restaurantId).first()?.toDomain()
            ?: return RepoResult.Error("Ce restaurant n'est plus disponible.")
        if (!restaurant.isOpen) {
            return RepoResult.Error("${restaurant.name} est actuellement fermé (${restaurant.openingHours}).")
        }
        if (!replaceExistingCart) {
            val conflict = hasRestaurantConflict(restaurant.id)
            if (conflict != null) return RepoResult.Error("CONFLICT:$conflict")
        } else {
            cartDataStore.clearCart()
        }

        var addedCount = 0
        for (snapshot in order.items) {
            val meal = db.catalogDao().getMealById(snapshot.mealId)?.toDomain()
            if (meal != null && meal.available) {
                val restoredOptions = resolveRestoredOptions(meal, snapshot)
                val restoredExtras = resolveRestoredExtras(meal, snapshot)
                val addResult = addToCart(
                    meal = meal,
                    restaurant = restaurant,
                    quantity = snapshot.quantity,
                    selectedOptions = restoredOptions,
                    selectedExtras = restoredExtras,
                    specialInstructions = snapshot.specialInstructions,
                    replaceExistingCart = false
                )
                if (addResult is RepoResult.Success) {
                    addedCount++
                }
            }
        }
        return if (addedCount > 0) {
            RepoResult.Success(Unit, "$addedCount article(s) ajouté(s) au panier avec vos options d'origine.")
        } else {
            RepoResult.Error("Les plats de cette commande sont actuellement indisponibles.")
        }
    }

    suspend fun deleteOrderFromHistory(orderId: String) {
        db.orderDao().deleteOrderById(orderId)
    }

    private fun resolveRestoredOptions(meal: Meal, snapshot: OrderItemSnapshot): Map<String, MealOptionChoice> {
        val resolved = mutableMapOf<String, MealOptionChoice>()
        for (group in meal.options) {
            val savedChoice = snapshot.selectedOptions[group.id]
            if (savedChoice != null) {
                val matchingCurrent = group.choices.firstOrNull { it.id == savedChoice.id }
                if (matchingCurrent != null) {
                    resolved[group.id] = matchingCurrent
                    continue
                }
            }
            // Fallback for older orders containing only optionsSummary text
            if (snapshot.optionsSummary.isNotBlank()) {
                val byLabel = group.choices.firstOrNull { ch ->
                    snapshot.optionsSummary.contains(ch.label, ignoreCase = true)
                }
                if (byLabel != null) {
                    resolved[group.id] = byLabel
                }
            }
        }
        return resolved
    }

    private fun resolveRestoredExtras(meal: Meal, snapshot: OrderItemSnapshot): List<ExtraIngredient> {
        if (meal.extras.isEmpty()) return emptyList()
        val savedIds = snapshot.selectedExtras.map { it.id }.toSet()
        val byId = if (savedIds.isNotEmpty()) {
            meal.extras.filter { it.id in savedIds }
        } else {
            emptyList()
        }
        if (byId.isNotEmpty() || snapshot.optionsSummary.isBlank()) return byId
        return meal.extras.filter { ext ->
            snapshot.optionsSummary.contains(ext.name, ignoreCase = true)
        }
    }

    // --- Favorites ---

    suspend fun toggleFavoriteRestaurant(restaurantId: String, currentlyFavorite: Boolean) {
        val key = "restaurant:$restaurantId"
        if (currentlyFavorite) db.favoriteDao().removeFavorite(key)
        else db.favoriteDao().addFavorite(FavoriteEntity(key, restaurantId, "restaurant", System.currentTimeMillis()))
    }

    suspend fun toggleFavoriteMeal(mealId: String, currentlyFavorite: Boolean) {
        val key = "meal:$mealId"
        if (currentlyFavorite) db.favoriteDao().removeFavorite(key)
        else db.favoriteDao().addFavorite(FavoriteEntity(key, mealId, "meal", System.currentTimeMillis()))
    }

    // --- Notifications & Support ---

    suspend fun markNotificationRead(id: String) = db.notificationDao().markRead(id)

    suspend fun markAllNotificationsRead() = db.notificationDao().markAllRead()

    suspend fun updateNotificationSettings(
        orderUpdates: Boolean,
        promotions: Boolean,
        cartReminders: Boolean = true
    ) {
        prefs.updateNotificationSettings(orderUpdates, promotions, cartReminders)
    }

    suspend fun checkAndTriggerAbandonedCartReminder(
        idleThresholdMs: Long = 30 * 60 * 1000L,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Pair<Int, String>? {
        val settings = prefs.notificationSettingsFlow.first()
        if (!settings.cartRemindersEnabled) return null
        val items = cartDataStore.getCartItemsOnce()
        if (items.isEmpty()) return null
        val lastUpdated = cartDataStore.getLastUpdatedEpochMs() ?: return null
        val lastReminded = cartDataStore.getLastRemindedEpochMs()
        if (lastReminded != null && lastReminded >= lastUpdated) return null
        if ((nowEpochMs - lastUpdated) < idleThresholdMs) return null

        val totalQty = items.sumOf { it.quantity }
        val restaurantName = items.first().restaurantName
        val itemLabel = if (totalQty > 1) "$totalQty plats" else "1 plat"
        insertLocalNotification(
            title = "Votre panier vous attend",
            message = "Vous avez $itemLabel chez $restaurantName à Likasi. Finalisez votre commande dès que vous êtes prêt.",
            type = "cart_reminder",
            orderId = null
        )
        cartDataStore.markRemindedForTimestamp(lastUpdated)
        return totalQty to restaurantName
    }

    suspend fun updateBackendSettings(mode: BackendMode, apiBaseUrl: String) {
        prefs.setBackendMode(mode)
        if (apiBaseUrl.isNotBlank()) {
            prefs.setApiBaseUrl(apiBaseUrl)
        }
    }

    suspend fun saveFcmToken(token: String): RepoResult<Boolean> {
        val clean = token.trim()
        if (clean.isEmpty()) return RepoResult.Error("Token FCM vide.")
        prefs.saveFcmToken(clean)
        return syncFcmTokenWithBackend(clean)
    }

    suspend fun syncStoredFcmTokenIfAvailable(): RepoResult<Boolean> {
        val stored = prefs.getFcmToken()
            ?: return RepoResult.Success(false, "Aucun token FCM enregistré localement.")
        return syncFcmTokenWithBackend(stored)
    }

    private suspend fun syncFcmTokenWithBackend(token: String): RepoResult<Boolean> {
        if (prefs.getBackendMode() != BackendMode.PRODUCTION_API || prefs.getAccessToken().isNullOrBlank()) {
            return RepoResult.Success(false, "Token FCM conservé localement.")
        }
        return try {
            api().registerFcmToken(FcmTokenDto(token = token, platform = "android"))
            RepoResult.Success(true, "Token FCM synchronisé avec le serveur CRYPTY.")
        } catch (e: IOException) {
            RepoResult.Error("Token enregistré localement ; synchronisation serveur en attente de connexion.", isNetworkError = true)
        } catch (e: HttpException) {
            RepoResult.Error("Impossible d'enregistrer le token FCM sur le serveur (${e.code()}).")
        }
    }

    /**
     * Processes an incoming FCM push notification:
     * 1) Immediately updates the matching local order status in Room (if status is present),
     * 2) Saves the notification to the local inbox,
     * 3) Refreshes the full order state from the backend without emitting duplicate alerts,
     * 4) Returns whether the system tray notification should be displayed according to NotificationSettings.
     */
    suspend fun handleIncomingFcmPush(payload: ParsedPushPayload): Boolean {
        val settings = prefs.notificationSettingsFlow.first()

        if (!payload.orderId.isNullOrBlank() && payload.orderStatus != null) {
            val existing = db.orderDao().getOrderByIdOnce(payload.orderId)?.toDomain()
            if (existing != null && existing.orderStatus != payload.orderStatus) {
                val updatedHistory = existing.statusHistory + OrderStatusEvent(
                    statusKey = payload.orderStatus.apiKey,
                    timestampEpochMs = System.currentTimeMillis(),
                    note = payload.statusNote ?: payload.body
                )
                val updated = existing.copy(
                    orderStatus = payload.orderStatus,
                    statusHistory = updatedHistory
                )
                db.orderDao().upsertOrder(updated.toEntity())
            }
        }

        insertLocalNotification(
            title = payload.title,
            message = payload.body,
            type = payload.type,
            orderId = payload.orderId
        )

        if (!payload.orderId.isNullOrBlank()) {
            refreshOrder(payload.orderId, notifyOnStatusChange = false)
        }

        return OrderPushNotificationHelper.shouldShowSystemNotification(payload.type, settings)
    }

    suspend fun submitSupportTicket(orderId: String?, subject: String, description: String): RepoResult<Unit> {
        if (subject.isBlank() || description.isBlank()) {
            return RepoResult.Error("Veuillez renseigner un sujet et décrire votre problème.")
        }
        return if (prefs.getBackendMode() == BackendMode.PRODUCTION_API) {
            try {
                api().submitSupportTicket(SupportTicketDto(orderId, subject.trim(), description.trim()))
                RepoResult.Success(Unit, "Votre message a été envoyé au support CRYPTY.")
            } catch (e: IOException) {
                RepoResult.Error("Impossible d'envoyer le ticket hors ligne.", isNetworkError = true)
            } catch (e: HttpException) {
                RepoResult.Error("Erreur lors de l'envoi (${e.code()}).")
            }
        } else {
            insertLocalNotification(
                title = "Ticket support enregistré",
                message = "Sujet : ${subject.trim()} — L'équipe CRYPTY vous répondra bientôt.",
                type = "support",
                orderId = orderId
            )
            RepoResult.Success(Unit, "Demande enregistrée (Mode Développement).")
        }
    }

    suspend fun insertLocalNotification(title: String, message: String, type: String, orderId: String?) {
        db.notificationDao().upsertNotification(
            AppNotification(
                id = UUID.randomUUID().toString(),
                title = title,
                message = message,
                type = type,
                orderId = orderId,
                createdAtEpochMs = System.currentTimeMillis(),
                isRead = false
            ).toEntity()
        )
    }

    private suspend fun syncAddressesAndOrdersQuietly(userId: String) {
        runCatching {
            val remoteAddresses = api().getAddresses().map { it.toDomain(userId) }
            db.addressDao().upsertAddresses(remoteAddresses.map { it.toEntity() })
            remoteAddresses.firstOrNull { it.isDefault }?.let { prefs.setSelectedAddressId(it.id) }
        }
        runCatching {
            val remoteOrders = api().getOrders().map { it.toDomain() }
            db.orderDao().upsertOrders(remoteOrders.map { it.toEntity() })
        }
    }
}
