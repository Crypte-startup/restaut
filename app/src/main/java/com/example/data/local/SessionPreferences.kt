package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.domain.model.BackendMode
import com.example.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.cryptyDataStore: DataStore<Preferences> by preferencesDataStore(name = "crypty_session_prefs")

data class NotificationSettings(
    val orderUpdatesEnabled: Boolean = true,
    val promotionsEnabled: Boolean = true,
    val cartRemindersEnabled: Boolean = true
)

data class LoyaltyPreferencesState(
    val redeemedPoints: Int = 0,
    val bonusPoints: Int = 0,
    val appliedReferralCode: String? = null,
    val referralRewardUsed: Boolean = false
)

class SessionPreferences(private val context: Context) {
    internal val appContext: Context get() = context
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("jwt_access_token")
        val REFRESH_TOKEN = stringPreferencesKey("jwt_refresh_token")
        val CURRENT_USER_JSON = stringPreferencesKey("current_user_json")
        val SELECTED_ADDRESS_ID = stringPreferencesKey("selected_address_id")
        val ORDER_NOTIFS = booleanPreferencesKey("notif_order_updates")
        val PROMO_NOTIFS = booleanPreferencesKey("notif_promotions")
        val CART_REMINDER_NOTIFS = booleanPreferencesKey("notif_cart_reminders")
        val BACKEND_MODE = stringPreferencesKey("backend_mode")
        val API_BASE_URL = stringPreferencesKey("api_base_url")
        val FCM_TOKEN = stringPreferencesKey("fcm_token")
        val REDEEMED_LOYALTY_POINTS = intPreferencesKey("loyalty_redeemed_points")
        val BONUS_LOYALTY_POINTS = intPreferencesKey("loyalty_bonus_points")
        val APPLIED_REFERRAL_CODE = stringPreferencesKey("loyalty_applied_referral_code")
        val REFERRAL_REWARD_USED = booleanPreferencesKey("loyalty_referral_reward_used")
    }

    val accessTokenFlow: Flow<String?> = context.cryptyDataStore.data.map { it[Keys.ACCESS_TOKEN] }

    val currentUserFlow: Flow<User?> = context.cryptyDataStore.data.map { prefs ->
        prefs[Keys.CURRENT_USER_JSON]?.let { raw ->
            runCatching { json.decodeFromString<User>(raw) }.getOrNull()
        }
    }

    val selectedAddressIdFlow: Flow<String?> = context.cryptyDataStore.data.map { it[Keys.SELECTED_ADDRESS_ID] }

    val notificationSettingsFlow: Flow<NotificationSettings> = context.cryptyDataStore.data.map { prefs ->
        NotificationSettings(
            orderUpdatesEnabled = prefs[Keys.ORDER_NOTIFS] ?: true,
            promotionsEnabled = prefs[Keys.PROMO_NOTIFS] ?: true,
            cartRemindersEnabled = prefs[Keys.CART_REMINDER_NOTIFS] ?: true
        )
    }

    val loyaltyStateFlow: Flow<LoyaltyPreferencesState> = context.cryptyDataStore.data.map { prefs ->
        LoyaltyPreferencesState(
            redeemedPoints = prefs[Keys.REDEEMED_LOYALTY_POINTS] ?: 0,
            bonusPoints = prefs[Keys.BONUS_LOYALTY_POINTS] ?: 0,
            appliedReferralCode = prefs[Keys.APPLIED_REFERRAL_CODE],
            referralRewardUsed = prefs[Keys.REFERRAL_REWARD_USED] ?: false
        )
    }

    val backendModeFlow: Flow<BackendMode> = context.cryptyDataStore.data.map { prefs ->
        when (prefs[Keys.BACKEND_MODE]) {
            BackendMode.PRODUCTION_API.name -> BackendMode.PRODUCTION_API
            else -> BackendMode.DEVELOPMENT_SANDBOX
        }
    }

    val apiBaseUrlFlow: Flow<String> = context.cryptyDataStore.data.map { prefs ->
        prefs[Keys.API_BASE_URL]?.takeIf { it.isNotBlank() } ?: BuildConfig.CRYPTY_API_BASE_URL
    }

    val fcmTokenFlow: Flow<String?> = context.cryptyDataStore.data.map { prefs ->
        prefs[Keys.FCM_TOKEN]?.takeIf { it.isNotBlank() }
    }

    suspend fun getAccessToken(): String? = accessTokenFlow.first()

    suspend fun getRefreshToken(): String? =
        context.cryptyDataStore.data.map { it[Keys.REFRESH_TOKEN] }.first()

    suspend fun getBackendMode(): BackendMode = backendModeFlow.first()

    suspend fun getApiBaseUrl(): String = apiBaseUrlFlow.first()

    suspend fun getFcmToken(): String? = fcmTokenFlow.first()

    suspend fun saveSession(accessToken: String, refreshToken: String?, user: User) {
        context.cryptyDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessToken
            if (refreshToken != null) prefs[Keys.REFRESH_TOKEN] = refreshToken
            prefs[Keys.CURRENT_USER_JSON] = json.encodeToString(user)
        }
    }

    suspend fun updateUser(user: User) {
        context.cryptyDataStore.edit { prefs ->
            prefs[Keys.CURRENT_USER_JSON] = json.encodeToString(user)
        }
    }

    suspend fun setSelectedAddressId(addressId: String?) {
        context.cryptyDataStore.edit { prefs ->
            if (addressId == null) prefs.remove(Keys.SELECTED_ADDRESS_ID)
            else prefs[Keys.SELECTED_ADDRESS_ID] = addressId
        }
    }

    suspend fun updateNotificationSettings(
        orderUpdates: Boolean,
        promotions: Boolean,
        cartReminders: Boolean = true
    ) {
        context.cryptyDataStore.edit { prefs ->
            prefs[Keys.ORDER_NOTIFS] = orderUpdates
            prefs[Keys.PROMO_NOTIFS] = promotions
            prefs[Keys.CART_REMINDER_NOTIFS] = cartReminders
        }
    }

    suspend fun getLoyaltyStateOnce(): LoyaltyPreferencesState = loyaltyStateFlow.first()

    suspend fun saveAppliedReferralCode(code: String) {
        context.cryptyDataStore.edit { prefs ->
            prefs[Keys.APPLIED_REFERRAL_CODE] = code
            prefs[Keys.REFERRAL_REWARD_USED] = false
            prefs[Keys.BONUS_LOYALTY_POINTS] = (prefs[Keys.BONUS_LOYALTY_POINTS] ?: 0) + 20
        }
    }

    suspend fun markReferralRewardUsed() {
        context.cryptyDataStore.edit { prefs ->
            prefs[Keys.REFERRAL_REWARD_USED] = true
        }
    }

    suspend fun addRedeemedPoints(points: Int) {
        context.cryptyDataStore.edit { prefs ->
            prefs[Keys.REDEEMED_LOYALTY_POINTS] = (prefs[Keys.REDEEMED_LOYALTY_POINTS] ?: 0) + points
        }
    }

    suspend fun setBackendMode(mode: BackendMode) {
        context.cryptyDataStore.edit { prefs ->
            prefs[Keys.BACKEND_MODE] = mode.name
        }
    }

    suspend fun setApiBaseUrl(url: String) {
        context.cryptyDataStore.edit { prefs ->
            val sanitized = url.trim().let { if (it.endsWith("/")) it else "$it/" }
            prefs[Keys.API_BASE_URL] = sanitized
        }
    }

    suspend fun saveFcmToken(token: String) {
        val clean = token.trim()
        if (clean.isEmpty()) return
        context.cryptyDataStore.edit { prefs ->
            prefs[Keys.FCM_TOKEN] = clean
        }
    }

    suspend fun clearSession() {
        context.cryptyDataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs.remove(Keys.CURRENT_USER_JSON)
            prefs.remove(Keys.SELECTED_ADDRESS_ID)
            prefs.remove(Keys.REDEEMED_LOYALTY_POINTS)
            prefs.remove(Keys.BONUS_LOYALTY_POINTS)
            prefs.remove(Keys.APPLIED_REFERRAL_CODE)
            prefs.remove(Keys.REFERRAL_REWARD_USED)
        }
    }
}
