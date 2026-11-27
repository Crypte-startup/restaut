package com.example.data.remote

import com.example.BuildConfig
import com.example.data.local.SessionPreferences
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class AuthInterceptor(
    private val sessionPreferences: SessionPreferences?
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = sessionPreferences?.let { runBlocking { it.getAccessToken() } }
        val requestBuilder = original.newBuilder()
            .header("Accept", "application/json")
            .header("X-Client-Platform", "android")
        if (!token.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $token")
        }
        return chain.proceed(requestBuilder.build())
    }
}

object RetrofitClient {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun createRetrofit(
        baseUrl: String,
        sessionPreferences: SessionPreferences?,
        connectTimeoutSeconds: Long = 12L,
        readTimeoutSeconds: Long = 20L,
        writeTimeoutSeconds: Long = 20L
    ): Retrofit {
        val safeBaseUrl = sanitizeBaseUrl(baseUrl)

        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
        }

        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(sessionPreferences))
            .addInterceptor(logging)
            // Tuned timeouts for Likasi mobile network reliability
            .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(writeTimeoutSeconds, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        return Retrofit.Builder()
            .baseUrl(safeBaseUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
    }

    internal fun sanitizeBaseUrl(baseUrl: String): String {
        val raw = baseUrl.trim()
        val isLocalTestHost = raw.startsWith("http://127.0.0.1") ||
            raw.startsWith("http://localhost")
        val normalized = when {
            raw.startsWith("https://") -> raw
            isLocalTestHost -> raw
            raw.startsWith("http://") -> "https://${raw.removePrefix("http://")}"
            else -> "https://$raw"
        }
        return if (normalized.endsWith("/")) normalized else "$normalized/"
    }

    fun create(
        baseUrl: String,
        sessionPreferences: SessionPreferences?,
        connectTimeoutSeconds: Long = 12L,
        readTimeoutSeconds: Long = 20L,
        writeTimeoutSeconds: Long = 20L
    ): CryptyApiService =
        createRetrofit(
            baseUrl = baseUrl,
            sessionPreferences = sessionPreferences,
            connectTimeoutSeconds = connectTimeoutSeconds,
            readTimeoutSeconds = readTimeoutSeconds,
            writeTimeoutSeconds = writeTimeoutSeconds
        ).create(CryptyApiService::class.java)
}
