package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.CartItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.cryptyCartDataStore: DataStore<Preferences> by preferencesDataStore(name = "crypty_cart_prefs")

/**
 * Persists the shopping cart items in Preferences DataStore so the cart survives
 * process termination and app restarts, along with timestamps for abandoned-cart reminders.
 */
class CartDataStore(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.cryptyCartDataStore)

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val CART_ITEMS_JSON = stringPreferencesKey("cart_items_json")
        val LAST_UPDATED_EPOCH_MS = longPreferencesKey("cart_last_updated_epoch_ms")
        val LAST_REMINDED_EPOCH_MS = longPreferencesKey("cart_last_reminded_epoch_ms")
    }

    val cartItemsFlow: Flow<List<CartItem>> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            decodeCartItems(prefs[Keys.CART_ITEMS_JSON])
        }

    suspend fun getCartItemsOnce(): List<CartItem> = cartItemsFlow.first()

    suspend fun getLastUpdatedEpochMs(): Long? = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[Keys.LAST_UPDATED_EPOCH_MS] }
        .first()

    suspend fun getLastRemindedEpochMs(): Long? = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[Keys.LAST_REMINDED_EPOCH_MS] }
        .first()

    suspend fun saveCartItems(items: List<CartItem>, updatedAtEpochMs: Long = System.currentTimeMillis()) {
        dataStore.edit { prefs ->
            if (items.isEmpty()) {
                prefs.remove(Keys.CART_ITEMS_JSON)
                prefs.remove(Keys.LAST_UPDATED_EPOCH_MS)
                prefs.remove(Keys.LAST_REMINDED_EPOCH_MS)
            } else {
                prefs[Keys.CART_ITEMS_JSON] = json.encodeToString(items)
                prefs[Keys.LAST_UPDATED_EPOCH_MS] = updatedAtEpochMs
            }
        }
    }

    suspend fun markRemindedForTimestamp(cartUpdatedEpochMs: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_REMINDED_EPOCH_MS] = cartUpdatedEpochMs
        }
    }

    suspend fun clearCart() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.CART_ITEMS_JSON)
            prefs.remove(Keys.LAST_UPDATED_EPOCH_MS)
            prefs.remove(Keys.LAST_REMINDED_EPOCH_MS)
        }
    }

    private fun decodeCartItems(raw: String?): List<CartItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<CartItem>>(raw) }
            .getOrDefault(emptyList())
    }
}
