package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CartDataStore
import com.example.data.local.CryptyDatabase
import com.example.data.local.SessionPreferences
import com.example.data.model.Address
import com.example.data.model.Order
import com.example.domain.model.BackendMode
import com.example.data.model.OrderItemSnapshot
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.User
import com.example.data.network.ApiServiceFactory
import com.example.data.remote.OtpRequestDto
import com.example.data.remote.RetrofitClient
import com.example.data.repository.CryptyRepository
import com.example.data.repository.RepoResult
import com.example.data.seed.LikasiCatalogSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.os.ParcelFileDescriptor
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.HttpException
import java.io.File
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class CryptyNetworkMockWebServerTest {

    private lateinit var server: MockWebServer
    private lateinit var context: Context
    private lateinit var db: CryptyDatabase
    private lateinit var prefs: SessionPreferences

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, CryptyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = SessionPreferences(context)
        kotlinx.coroutines.runBlocking {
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
        server.shutdown()
    }

    @Test
    fun `ApiService deserializes 200 restaurants and sends bearer token`() = runTest {
        val testUser = User("u1", "Client Likasi", "+243812345678")
        prefs.saveSession("jwt_secret_test", null, testUser)

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    [
                      {
                        "id": "rest_1",
                        "name": "Saveurs de Likasi",
                        "description": "Grillades locales",
                        "image": "https://cdn.crypty.cd/r1.jpg",
                        "address": "Centre-Ville, Likasi",
                        "opening_hours": "09:00 - 22:00",
                        "is_open": true,
                        "delivery_fee_cdf": 3500
                      }
                    ]
                    """.trimIndent()
                )
        )

        val apiService = ApiServiceFactory.create(
            baseUrl = server.url("/").toString(),
            sessionPreferences = prefs
        )
        val response = apiService.getRestaurants()

        assertTrue(response.isSuccessful)
        assertEquals(1, response.body()?.size)
        assertEquals("Saveurs de Likasi", response.body()?.first()?.name)

        val recorded = server.takeRequest(2, TimeUnit.SECONDS)
        assertNotNull(recorded)
        assertEquals("GET", recorded?.method)
        assertEquals("/restaurants", recorded?.path)
        assertEquals("Bearer jwt_secret_test", recorded?.getHeader("Authorization"))
    }

    @Test
    fun `ApiService handles HTTP 401 409 and 500 error responses safely`() = runTest {
        val apiService = ApiServiceFactory.create(
            baseUrl = server.url("/").toString(),
            sessionPreferences = prefs
        )

        // 401 Unauthorized on order tracking
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"detail":"Token expiré"}"""))
        val tracking401 = apiService.getOrderTracking("ord_401")
        assertEquals(401, tracking401.code())
        assertTrue(!tracking401.isSuccessful)

        // 409 Conflict on placeOrder
        server.enqueue(MockResponse().setResponseCode(409).setBody("""{"detail":"Conflit de panier ou prix modifié"}"""))
        val sampleOrder = Order(
            id = "ord_409",
            reference = "CRY-409",
            restaurantId = "rest_1",
            userId = "u1",
            items = listOf(OrderItemSnapshot("m1", "Poulet Mayo", 1, 18500L)),
            subtotal = 18500L,
            deliveryFee = 3500L,
            total = 22000L,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY,
            paymentStatus = PaymentStatus.CASH_DUE,
            orderStatus = OrderStatus.COMMANDE_ENVOYEE,
            deliveryAddress = Address("a1", "u1", "Panda", "", "Rond-point"),
            createdAt = 1763640000000L
        )
        val order409 = apiService.placeOrder(sampleOrder)
        assertEquals(409, order409.code())

        // 500 Internal Server Error on getMenu
        server.enqueue(MockResponse().setResponseCode(500).setBody("""{"detail":"Erreur interne"}"""))
        val menu500 = apiService.getMenu("rest_1")
        assertEquals(500, menu500.code())
    }

    @Test
    fun `ApiService throws SocketTimeoutException on timeout then succeeds on reconnection`() = runTest {
        val apiService = ApiServiceFactory.create(
            baseUrl = server.url("/").toString(),
            sessionPreferences = prefs,
            connectTimeoutSeconds = 1L,
            readTimeoutSeconds = 1L,
            writeTimeoutSeconds = 1L
        )

        // 1. Timeout simulation
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        var timedOut = false
        try {
            apiService.getRestaurants()
        } catch (e: SocketTimeoutException) {
            timedOut = true
        }
        assertTrue("Expected SocketTimeoutException on unresponsive server", timedOut)

        // 2. Reconnection attempt succeeds
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("[]")
        )
        val recovery = apiService.getRestaurants()
        assertTrue(recovery.isSuccessful)
        assertEquals(0, recovery.body()?.size)
    }

    @Test
    fun `CryptyApiService and CryptyRepository handle 401 409 500 timeouts and reconnection`() = runTest {
        val user = User("u1", "Client Likasi", "+243812345678")
        prefs.setBackendMode(BackendMode.PRODUCTION_API)
        prefs.setApiBaseUrl(server.url("/").toString())
        prefs.saveSession("jwt_valid", null, user)

        val repo = CryptyRepository(
            db = db,
            prefs = prefs,
            connectTimeoutSeconds = 1L,
            readTimeoutSeconds = 1L,
            writeTimeoutSeconds = 1L
        )

        // Seed catalog + add item to cart before testing 409/timeout order errors
        repo.initializeOfflineCacheIfNeeded()
        val rest = LikasiCatalogSeed.restaurants.first()
        val meal = LikasiCatalogSeed.meals.first { it.restaurantId == rest.id }
        repo.addToCart(meal, rest, 1, emptyMap(), emptyList(), "", false)
        assertEquals(1, repo.cartItems.first().size)

        val address = Address("a1", user.id, "Panda", "", "Près du rond-point", phoneNumber = user.phoneNumber)

        // HTTP 500 on catalog sync preserves local cache and reports server error
        server.enqueue(MockResponse().setResponseCode(500).setBody("""{"detail":"Server down"}"""))
        val sync500 = repo.refreshPublicConfigAndCatalog()
        assertTrue(sync500 is RepoResult.Error && sync500.message.contains("500"))
        assertTrue(repo.restaurants.first().isNotEmpty())

        // HTTP 409 on createOrder preserves local cart
        server.enqueue(MockResponse().setResponseCode(409).setBody("""{"detail":"Price changed"}"""))
        val cart = repo.cartItems.first()
        val summary = com.example.data.repository.CartValidationSummary(
            valid = true,
            subtotalCdf = meal.priceCdf,
            deliveryFeeCdf = rest.deliveryFeeCdf,
            serviceFeeCdf = 500L,
            discountCdf = 0L,
            totalCdf = meal.priceCdf + rest.deliveryFeeCdf + 500L
        )
        val order409 = repo.submitOrder("idem_409", cart, rest, address, user.phoneNumber, PaymentMethod.CASH_ON_DELIVERY, null, summary)
        assertTrue(order409 is RepoResult.Error && order409.message.contains("409"))
        assertEquals(1, repo.cartItems.first().size)

        // Timeout on createOrder -> isNetworkError = true, cart preserved
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val orderTimeout = repo.submitOrder("idem_timeout", cart, rest, address, user.phoneNumber, PaymentMethod.CASH_ON_DELIVERY, null, summary)
        assertTrue(orderTimeout is RepoResult.Error && orderTimeout.isNetworkError)
        assertEquals(1, repo.cartItems.first().size)

        // HTTP 401 directly via CryptyApiService
        val cryptyApi = RetrofitClient.create(
            baseUrl = server.url("/").toString(),
            sessionPreferences = prefs,
            connectTimeoutSeconds = 1L,
            readTimeoutSeconds = 1L,
            writeTimeoutSeconds = 1L
        )
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"detail":"Unauthorized"}"""))
        var got401 = false
        try {
            cryptyApi.requestOtp(OtpRequestDto("+243812345678", "login"))
        } catch (e: HttpException) {
            got401 = (e.code() == 401)
        }
        assertTrue(got401)

        // Reconnection: timeout then 200 on refreshOrder
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val refreshTimeout = repo.refreshOrder("ord_recon")
        assertTrue(refreshTimeout is RepoResult.Error && refreshTimeout.isNetworkError)

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "id": "ord_recon",
                      "reference": "CRY-777",
                      "restaurant_id": "${rest.id}",
                      "user_id": "${user.id}",
                      "items": [{"meal_id":"${meal.id}","meal_name":"${meal.name}","quantity":1,"unit_price_cdf":${meal.price}}],
                      "subtotal": ${meal.price},
                      "delivery_fee": ${rest.deliveryFeeCdf},
                      "total": ${meal.price + rest.deliveryFeeCdf},
                      "payment_method": "cash_on_delivery",
                      "payment_status": "cash_due",
                      "order_status": "en_cours_de_livraison",
                      "delivery_address": {"id":"a1","user_id":"${user.id}","neighborhood":"Panda","landmark":"Rond-point"},
                      "created_at": 1763640000000,
                      "restaurant_name": "${rest.name}"
                    }
                    """.trimIndent()
                )
        )
        val refreshOk = repo.refreshOrder("ord_recon")
        assertTrue(refreshOk is RepoResult.Success)
        assertEquals(OrderStatus.EN_COURS_DE_LIVRAISON, (refreshOk as RepoResult.Success).data.orderStatus)
    }

    @Test
    fun `uploadProfilePhoto sends real multipart request in PRODUCTION_API and handles 401`() = runTest {
        val user = User("u_avatar", "Jean Likasi", "+243812345678")
        prefs.setBackendMode(BackendMode.PRODUCTION_API)
        prefs.setApiBaseUrl(server.url("/").toString())
        prefs.saveSession("jwt_avatar_token", null, user)

        val repo = CryptyRepository(
            db = db,
            prefs = prefs,
            connectTimeoutSeconds = 1L,
            readTimeoutSeconds = 1L,
            writeTimeoutSeconds = 1L
        )

        val sampleBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 4)
        val tempImg = File(context.cacheDir, "test_avatar.jpg").apply {
            writeBytes(sampleBytes)
        }
        val imageUri = Uri.fromFile(tempImg)

        // Register a real Robolectric ContentProvider serving a content:// Photo Picker style URI
        TestAvatarProvider.backingFile = tempImg
        Robolectric.buildContentProvider(TestAvatarProvider::class.java).create("com.example.testpicker")
        val pickerUri = Uri.parse("content://com.example.testpicker/avatar.jpg")

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"profile_image":"https://cdn.crypty.cd/avatars/u_avatar.jpg"}""")
        )
        val prodResult = repo.uploadProfilePhoto(context, pickerUri)
        assertTrue(
            "Expected RepoResult.Success, got ${(prodResult as? RepoResult.Error)?.message}",
            prodResult is RepoResult.Success
        )
        assertEquals("https://cdn.crypty.cd/avatars/u_avatar.jpg", (prodResult as RepoResult.Success).data.profileImage)

        val recorded = server.takeRequest(2, TimeUnit.SECONDS)
        assertNotNull(recorded)
        assertEquals("POST", recorded?.method)
        assertEquals("/users/me/avatar", recorded?.path)
        assertTrue(recorded?.getHeader("Content-Type")?.startsWith("multipart/form-data") == true)
        assertEquals("Bearer jwt_avatar_token", recorded?.getHeader("Authorization"))

        // 401 on avatar upload via repository
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"detail":"Unauthorized"}"""))
        val prod401 = repo.uploadProfilePhoto(context, pickerUri)
        assertTrue(
            "Expected 401 session expired message, got $prod401",
            prod401 is RepoResult.Error && prod401.message.contains("Session expirée")
        )

        // Sandbox local persistence test via repository
        prefs.setBackendMode(BackendMode.DEVELOPMENT_SANDBOX)
        val sandboxResult = repo.uploadProfilePhoto(context, imageUri)
        assertTrue(
            "Expected sandbox Success, got ${(sandboxResult as? RepoResult.Error)?.message}",
            sandboxResult is RepoResult.Success
        )
        val savedPath = (sandboxResult as RepoResult.Success).data.profileImage
        assertNotNull(savedPath)
        assertTrue(savedPath!!.startsWith("file://"))
    }
}

class TestAvatarProvider : ContentProvider() {
    companion object {
        var backingFile: File? = null
    }

    override fun onCreate(): Boolean = true
    override fun getType(uri: Uri): String = "image/jpeg"
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val file = backingFile ?: return null
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
