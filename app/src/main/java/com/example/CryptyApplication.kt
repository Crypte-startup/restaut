package com.example

import android.app.Application
import com.example.data.local.CartDataStore
import com.example.data.local.CryptyDatabase
import com.example.data.local.SessionPreferences
import com.example.data.repository.CryptyRepository
import com.example.notifications.CryptyFirebaseMessagingService
import com.example.notifications.OrderPushNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class CryptyApplication : Application() {
    val database: CryptyDatabase by lazy { CryptyDatabase.getInstance(this) }
    val sessionPreferences: SessionPreferences by lazy { SessionPreferences(this) }
    val cartDataStore: CartDataStore by lazy { CartDataStore(this) }
    val repository: CryptyRepository by lazy {
        CryptyRepository(
            db = database,
            prefs = sessionPreferences,
            cartDataStore = cartDataStore
        )
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        CryptyFirebaseMessagingService.ensureChannel(this)

        appScope.launch {
            repository.refreshPublicConfigAndCatalog()
            val settings = sessionPreferences.notificationSettingsFlow.first()
            OrderPushNotificationHelper.syncTopicSubscriptions(this@CryptyApplication, settings)
            repository.syncStoredFcmTokenIfAvailable()
        }

        // Safely register FCM token only when Firebase (google-services.json) is configured
        OrderPushNotificationHelper.fetchFcmToken(this) { token ->
            if (!token.isNullOrBlank()) {
                appScope.launch { repository.saveFcmToken(token) }
            }
        }
    }
}

