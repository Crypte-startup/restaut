package com.example.data.network

import com.example.BuildConfig
import com.example.data.local.SessionPreferences
import com.example.data.model.Meal
import com.example.data.model.Order
import com.example.data.model.Restaurant
import com.example.data.remote.AuthInterceptor
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Converter
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import java.lang.reflect.Type
import java.util.concurrent.TimeUnit

/**
 * Interface réseau Retrofit pour CRYPTY (Likasi, RDC).
 * Utilise exclusivement les types de retour sécurisés `Response<T>` et la sérialisation Kotlin (`kotlinx.serialization`).
 */
interface ApiService {

    @GET("restaurants")
    suspend fun getRestaurants(): Response<List<Restaurant>>

    @GET("restaurants/{restaurantId}/menu")
    suspend fun getMenu(
        @Path("restaurantId") restaurantId: String
    ): Response<List<Meal>>

    @POST("orders")
    suspend fun placeOrder(
        @Body order: Order
    ): Response<Order>

    @GET("orders/{orderId}/tracking")
    suspend fun getOrderTracking(
        @Path("orderId") orderId: String
    ): Response<Order>
}

class KotlinxSerializationConverterFactory(
    private val json: Json
) : Converter.Factory() {

    override fun responseBodyConverter(
        type: Type,
        annotations: Array<out Annotation>,
        retrofit: Retrofit
    ): Converter<ResponseBody, *> {
        val kSerializer = serializer(type)
        return Converter<ResponseBody, Any> { body ->
            body.use { json.decodeFromString(kSerializer, it.string())!! }
        }
    }

    override fun requestBodyConverter(
        type: Type,
        parameterAnnotations: Array<out Annotation>,
        methodAnnotations: Array<out Annotation>,
        retrofit: Retrofit
    ): Converter<*, RequestBody> {
        val kSerializer = serializer(type)
        val contentType = "application/json; charset=utf-8".toMediaType()
        return Converter<Any, RequestBody> { value ->
            json.encodeToString(kSerializer, value).toRequestBody(contentType)
        }
    }
}

object ApiServiceFactory {
    val defaultJson: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    fun create(
        baseUrl: String,
        sessionPreferences: SessionPreferences? = null,
        connectTimeoutSeconds: Long = 12L,
        readTimeoutSeconds: Long = 20L,
        writeTimeoutSeconds: Long = 20L
    ): ApiService {
        val safeBaseUrl = com.example.data.remote.RetrofitClient.sanitizeBaseUrl(baseUrl)

        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
        }

        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(sessionPreferences))
            .addInterceptor(logging)
            .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(writeTimeoutSeconds, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        return Retrofit.Builder()
            .baseUrl(safeBaseUrl)
            .client(okHttpClient)
            .addConverterFactory(KotlinxSerializationConverterFactory(defaultJson))
            .build()
            .create(ApiService::class.java)
    }
}
