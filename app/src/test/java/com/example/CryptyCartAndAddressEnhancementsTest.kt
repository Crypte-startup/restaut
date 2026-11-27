package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CartDataStore
import com.example.data.local.CryptyDatabase
import com.example.data.local.SessionPreferences
import com.example.data.mapper.EntityMappers.toEntity
import com.example.data.repository.CryptyRepository
import com.example.data.repository.RepoResult
import com.example.data.seed.LikasiCatalogSeed
import com.example.data.seed.LikasiDeliveryZones
import com.example.domain.model.Address
import com.example.domain.model.BackendMode
import com.example.domain.model.CartItem
import com.example.domain.model.User
import com.example.ui.screens.address.AddressManagementScreen
import com.example.ui.theme.CryptyTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CryptyCartAndAddressEnhancementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: CryptyDatabase
    private lateinit var prefs: SessionPreferences

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, CryptyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = SessionPreferences(context)
        kotlinx.coroutines.runBlocking {
            prefs.setBackendMode(BackendMode.DEVELOPMENT_SANDBOX)
            prefs.setApiBaseUrl(BuildConfig.CRYPTY_API_BASE_URL)
            prefs.clearSession()
            CartDataStore(context).clearCart()
        }
    }

    @After
    fun tearDown() {
        kotlinx.coroutines.runBlocking {
            prefs.setBackendMode(BackendMode.DEVELOPMENT_SANDBOX)
            prefs.setApiBaseUrl(BuildConfig.CRYPTY_API_BASE_URL)
            prefs.clearSession()
            CartDataStore(context).clearCart()
        }
        db.close()
    }

    @Test
    fun `DataStore cart persists items options extras and instructions across app restarts`() = runTest {
        val backingFile = File(context.cacheDir, "test_cart_${UUID.randomUUID()}.preferences_pb")
        try {
            val rest = LikasiCatalogSeed.restaurants.first { it.isOpen }
            val meal = LikasiCatalogSeed.meals.first {
                it.restaurantId == rest.id && it.options.isNotEmpty() && it.extras.isNotEmpty()
            }
            val optionGroup = meal.options.first()
            val chosenOption = optionGroup.choices.last()
            val chosenExtra = meal.extras.first()

            // Session 1: Add customized item to cart and close the DataStore scope (simulating app kill)
            val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val dataStore1 = PreferenceDataStoreFactory.create(scope = scope1) { backingFile }
            val repo1 = CryptyRepository(db, prefs, cartDataStore = CartDataStore(dataStore1))
            repo1.initializeOfflineCacheIfNeeded()

            val addRes = repo1.addToCart(
                meal = meal,
                restaurant = rest,
                quantity = 2,
                selectedOptions = mapOf(optionGroup.id to chosenOption),
                selectedExtras = listOf(chosenExtra),
                specialInstructions = "Bien pimenté svp",
                replaceExistingCart = false
            )
            assertTrue(addRes is RepoResult.Success)
            val savedItems = repo1.cartItems.first()
            assertEquals(1, savedItems.size)
            scope1.cancel()

            // Session 2: Fresh DataStore & repository instance reading the exact same file after restart
            val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val dataStore2 = PreferenceDataStoreFactory.create(scope = scope2) { backingFile }
                val repo2 = CryptyRepository(db, prefs, cartDataStore = CartDataStore(dataStore2))
                val restored = repo2.cartItems.first()
                assertEquals(1, restored.size)
                val restoredItem = restored.first()
                assertEquals(meal.id, restoredItem.meal.id)
                assertEquals(rest.id, restoredItem.restaurantId)
                assertEquals(2, restoredItem.quantity)
                assertEquals(chosenOption.id, restoredItem.selectedOptions[optionGroup.id]?.id)
                assertTrue(restoredItem.selectedExtras.any { it.id == chosenExtra.id })
                assertEquals("Bien pimenté svp", restoredItem.specialInstructions)

                // Quantity update in Session 2 also persists
                repo2.updateCartItemQuantity(restoredItem.id, 3)
                assertEquals(3, repo2.cartItems.first().first().quantity)
            } finally {
                scope2.cancel()
            }
        } finally {
            backingFile.delete()
        }
    }

    @Test
    fun `legacy Room cart items migrate once into CartDataStore on initialization`() = runTest {
        val backingFile = File(context.cacheDir, "test_migrate_${UUID.randomUUID()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val rest = LikasiCatalogSeed.restaurants.first { it.isOpen }
            val meal = LikasiCatalogSeed.meals.first { it.restaurantId == rest.id }
            val legacyItem = CartItem(
                id = "legacy_cart_1",
                meal = meal,
                restaurantId = rest.id,
                restaurantName = rest.name,
                quantity = 2,
                specialInstructions = "Migration Room"
            )
            db.cartDao().upsertCartItem(legacyItem.toEntity())

            val ds = PreferenceDataStoreFactory.create(scope = scope) { backingFile }
            val cartDs = CartDataStore(ds)
            val repo = CryptyRepository(db, prefs, cartDataStore = cartDs)

            repo.initializeOfflineCacheIfNeeded()

            val migrated = repo.cartItems.first()
            assertEquals(1, migrated.size)
            assertEquals("legacy_cart_1", migrated.first().id)
            assertEquals(2, migrated.first().quantity)
            assertEquals("Migration Room", migrated.first().specialInstructions)
            assertTrue(db.cartDao().getCartItemsOnce().isEmpty())
        } finally {
            scope.cancel()
            backingFile.delete()
        }
    }

    @Test
    fun `saveAddress updates existing address in sandbox and via PUT in PRODUCTION_API`() = runTest {
        val user = User("u_addr_edit", "Béatrice Likasi", "+243814445566")
        prefs.saveSession("tok_addr", null, user)

        val dsFile = File(context.cacheDir, "test_addr_cart_${UUID.randomUUID()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val ds = PreferenceDataStoreFactory.create(scope = scope) { dsFile }
            val repo = CryptyRepository(db, prefs, cartDataStore = CartDataStore(ds))

            // Create initial address
            val createdRes = repo.saveAddress(
                Address(
                    id = "",
                    userId = user.id,
                    label = "Maison",
                    neighborhood = "Panda",
                    avenue = "Av. du Lac",
                    landmark = "Ancien repère",
                    latitude = -10.9992,
                    longitude = 26.7436,
                    instructions = "Portail vert",
                    phoneNumber = user.phoneNumber,
                    isDefault = true
                )
            )
            assertTrue(createdRes is RepoResult.Success)
            val initial = (createdRes as RepoResult.Success).data

            // Edit the existing address (same ID)
            val editedRes = repo.saveAddress(
                initial.copy(
                    label = "Maison Principale",
                    landmark = "Nouveau repère près du stade",
                    instructions = "Sonner au grand portail",
                    latitude = -10.9985,
                    longitude = 26.7445
                )
            )
            assertTrue(editedRes is RepoResult.Success)
            val allInRoom = repo.addresses.first()
            assertEquals(1, allInRoom.size)
            assertEquals(initial.id, allInRoom.first().id)
            assertEquals("Maison Principale", allInRoom.first().label)
            assertEquals("Nouveau repère près du stade", allInRoom.first().landmark)

            // Verify PRODUCTION_API triggers PUT /addresses/{id}
            val server = MockWebServer()
            server.start()
            try {
                prefs.setBackendMode(BackendMode.PRODUCTION_API)
                prefs.setApiBaseUrl(server.url("/").toString())
                server.enqueue(
                    MockResponse().setResponseCode(200).setBody(
                        """
                        {
                          "id": "${initial.id}",
                          "user_id": "${user.id}",
                          "label": "Maison Principale",
                          "neighborhood": "Panda",
                          "avenue": "Av. du Stade",
                          "landmark": "Nouveau repère serveur",
                          "latitude": -10.9980,
                          "longitude": 26.7450,
                          "instructions": "Appeler",
                          "phone_number": "${user.phoneNumber}",
                          "is_default": true
                        }
                        """.trimIndent()
                    )
                )
                val prodEdit = repo.saveAddress(
                    allInRoom.first().copy(avenue = "Av. du Stade", landmark = "Nouveau repère serveur")
                )
                assertTrue(prodEdit is RepoResult.Success)
                val recorded = server.takeRequest(2, TimeUnit.SECONDS)
                assertNotNull(recorded)
                assertEquals("PUT", recorded?.method)
                assertEquals("/addresses/${initial.id}", recorded?.path)
            } finally {
                server.shutdown()
            }
        } finally {
            scope.cancel()
            dsFile.delete()
        }
    }

    @Test
    fun `AddressManagementScreen supports interactive map coordinates and editing an existing address`() {
        val existing = Address(
            id = "addr_edit_ui",
            userId = "u_ui",
            label = "Domicile",
            neighborhood = "Kikula",
            avenue = "Av. Mobutu",
            landmark = "En face de l'école",
            latitude = -10.9718,
            longitude = 26.7275,
            instructions = "Portail blanc",
            phoneNumber = "+243812223344",
            isDefault = true
        )
        var savedAddress: Address? = null

        composeRule.setContent {
            CryptyTheme {
                AddressManagementScreen(
                    userId = "u_ui",
                    userPhone = "+243812223344",
                    addresses = listOf(existing),
                    selectedAddressId = existing.id,
                    onBack = {},
                    onSelectAddress = {},
                    onDeleteAddress = {},
                    onSaveAddress = { savedAddress = it },
                    deliveryZones = LikasiDeliveryZones.defaultZones
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Click Edit on saved address card
        composeRule.onNodeWithTag("edit_address_${existing.id}").performClick()
        composeRule.waitForIdle()

        // 2. Verify edit mode header & cancel button appear and fields are populated
        composeRule.onNodeWithTag("address_lazy_column").performScrollToNode(hasTestTag("cancel_edit_address_button"))
        composeRule.onNodeWithTag("cancel_edit_address_button").assertIsDisplayed()

        composeRule.onNodeWithTag("address_lazy_column").performScrollToNode(hasTestTag("address_landmark_input"))
        composeRule.onNodeWithTag("address_landmark_input").assertTextContains("En face de l'école")

        // 3. Interact with the OpenStreetMap Likasi widget and verify coordinates update
        composeRule.onNodeWithTag("address_lazy_column").performScrollToNode(hasTestTag("likasi_osm_map"))
        composeRule.onNodeWithTag("likasi_osm_map").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("address_lazy_column").performScrollToNode(hasTestTag("map_coordinates_label"))
        composeRule.onNodeWithTag("map_coordinates_label").assertTextContains("-10.9706", substring = true)

        // 4. Modify landmark and instructions, then submit
        composeRule.onNodeWithTag("address_lazy_column").performScrollToNode(hasTestTag("address_landmark_input"))
        composeRule.onNodeWithTag("address_landmark_input").performTextReplacement("Près du marché Kikula")
        composeRule.onNodeWithTag("address_lazy_column").performScrollToNode(hasTestTag("address_instructions_input"))
        composeRule.onNodeWithTag("address_instructions_input").performTextReplacement("Sonner 2 fois")
        composeRule.onNodeWithTag("address_lazy_column").performScrollToNode(hasTestTag("save_address_button"))
        composeRule.onNodeWithTag("save_address_button").performClick()
        composeRule.waitForIdle()

        assertNotNull(savedAddress)
        assertEquals(existing.id, savedAddress?.id)
        assertEquals("Près du marché Kikula", savedAddress?.landmark)
        assertEquals("Sonner 2 fois", savedAddress?.instructions)
        assertEquals("Kikula", savedAddress?.neighborhood)
        assertTrue((savedAddress?.latitude ?: 0.0) > -10.9718)
    }
}
