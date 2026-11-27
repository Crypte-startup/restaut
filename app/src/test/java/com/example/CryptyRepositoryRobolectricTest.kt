package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CartDataStore
import com.example.data.local.CryptyDatabase
import com.example.data.local.SessionPreferences
import com.example.data.repository.CryptyRepository
import com.example.data.repository.RepoResult
import com.example.data.seed.LikasiCatalogSeed
import com.example.domain.model.Address
import com.example.domain.model.BackendMode
import com.example.domain.model.OrderStatus
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PaymentStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CryptyRepositoryRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: CryptyDatabase
    private lateinit var prefs: SessionPreferences
    private lateinit var repo: CryptyRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext<Context>()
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
        repo = CryptyRepository(db, prefs)
    }

    @After
    fun tearDown() {
        kotlinx.coroutines.runBlocking {
            CartDataStore(context).clearCart()
        }
        db.close()
    }

    @Test
    fun `full CUJ registration otp cart replacement checkout tracking cancel and logout`() = runTest {
        repo.initializeOfflineCacheIfNeeded()

        // 1. Auth: +243 OTP request & verification
        val otpReq = repo.requestOtp("+243 81 555 44 33", "register")
        assertTrue(otpReq is RepoResult.Success)
        val session = (otpReq as RepoResult.Success).data
        val authRes = repo.verifyOtpAndAuthenticate(session, "123456", "Aline Mwamba", "aline@likasi.cd")
        assertTrue(authRes is RepoResult.Success)
        val user = (authRes as RepoResult.Success).data.first
        assertEquals("+243815554433", user.phoneNumber)

        // 2. Address creation in Likasi without street number
        val addrRes = repo.saveAddress(
            Address(
                id = "",
                userId = user.id,
                label = "Bureau",
                neighborhood = "Shituru",
                avenue = "",
                landmark = "En face de la station",
                instructions = "Sonner deux fois",
                phoneNumber = user.phoneNumber,
                isDefault = true
            )
        )
        assertTrue(addrRes is RepoResult.Success)
        val savedAddr = (addrRes as RepoResult.Success).data

        // 3. Add meal from Restaurant 1, then enforce single-restaurant conflict from Restaurant 2
        val rest1 = LikasiCatalogSeed.restaurants[0]
        val meal1 = LikasiCatalogSeed.meals.first { it.restaurantId == rest1.id }
        val rest2 = LikasiCatalogSeed.restaurants[1]
        val meal2 = LikasiCatalogSeed.meals.first { it.restaurantId == rest2.id }

        val add1 = repo.addToCart(meal1, rest1, 2, emptyMap(), emptyList(), "Bien chaud", false)
        assertTrue(add1 is RepoResult.Success)

        val conflictAdd = repo.addToCart(meal2, rest2, 1, emptyMap(), emptyList(), "", false)
        assertTrue(conflictAdd is RepoResult.Error && conflictAdd.message.startsWith("CONFLICT:"))

        val replaceAdd = repo.addToCart(meal2, rest2, 1, emptyMap(), emptyList(), "", true)
        assertTrue(replaceAdd is RepoResult.Success)
        val cart = repo.cartItems.first()
        assertEquals(1, cart.size)
        assertEquals(rest2.id, cart.first().restaurantId)

        // 4. Revalidate cart with promo LIKASI10
        val validation = repo.validateCartForCheckout(cart, rest2, "LIKASI10")
        assertTrue(validation is RepoResult.Success)
        val summary = (validation as RepoResult.Success).data
        assertTrue(summary.valid)
        assertTrue(summary.discountCdf > 0)

        // 5. Submit Mobile Money order -> must remain AWAITING_VERIFICATION (never fake paid!)
        val orderRes = repo.submitOrder(
            idempotencyKey = "idem-test-001",
            items = cart,
            restaurant = rest2,
            address = savedAddr,
            contactPhone = user.phoneNumber,
            paymentMethod = PaymentMethod.MPESA,
            promoCode = "LIKASI10",
            validationSummary = summary
        )
        assertTrue(orderRes is RepoResult.Success)
        val order = (orderRes as RepoResult.Success).data
        assertEquals(PaymentStatus.AWAITING_VERIFICATION, order.paymentStatus)
        assertEquals(OrderStatus.EN_ATTENTE_CONFIRMATION, order.orderStatus)
        assertTrue(repo.cartItems.first().isEmpty())

        // 6. Duplicate idempotency key returns same order without creating a second one
        val dupRes = repo.submitOrder(
            idempotencyKey = "idem-test-001",
            items = cart,
            restaurant = rest2,
            address = savedAddr,
            contactPhone = user.phoneNumber,
            paymentMethod = PaymentMethod.MPESA,
            promoCode = "LIKASI10",
            validationSummary = summary
        )
        assertTrue(dupRes is RepoResult.Success)
        assertEquals(1, repo.orders.first().size)

        // 7. Notifications recorded & cancellation works while pending
        assertTrue(repo.notifications.first().isNotEmpty())
        val cancelRes = repo.cancelOrder(order.id, "Changement de programme")
        assertTrue(cancelRes is RepoResult.Success)
        assertEquals(OrderStatus.ANNULEE, (cancelRes as RepoResult.Success).data.orderStatus)

        // 8. Production mode network error handling on unreachable host
        prefs.setBackendMode(BackendMode.PRODUCTION_API)
        prefs.setApiBaseUrl("https://127.0.0.1:59999/v1/")
        val netErr = repo.requestOtp("+243815554433", "login")
        assertTrue(netErr is RepoResult.Error && netErr.isNetworkError)
    }
}
