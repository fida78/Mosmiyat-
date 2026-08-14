package com.example.data.api

import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    @Json(name = "contents") val contents: List<GeminiContent>,
    @Json(name = "generationConfig") val generationConfig: GeminiGenerationConfig? = null
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    @Json(name = "parts") val parts: List<GeminiPart>
)

@JsonClass(generateAdapter = true)
data class GeminiPart(
    @Json(name = "text") val text: String
)

@JsonClass(generateAdapter = true)
data class GeminiGenerationConfig(
    @Json(name = "temperature") val temperature: Float? = 0.7f,
    @Json(name = "topP") val topP: Float? = 0.95f
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    @Json(name = "candidates") val candidates: List<GeminiCandidate>? = null
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    @Json(name = "content") val content: GeminiContent? = null
)

interface GeminiWeatherApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

object GeminiApiClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    val service: GeminiWeatherApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeminiWeatherApiService::class.java)
    }

    suspend fun fetchWeatherInsight(
        city: String,
        condition: String,
        tempC: Int,
        humidity: Int,
        windKm: Int,
        uvIndex: Int,
        precipChance: Int,
        precipAmountMm: Double,
        forecastSummary: String
    ): String {
        val apiKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (e: Exception) {
            ""
        }
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            return generateLocalInsight(city, condition, tempC, uvIndex, precipChance, precipAmountMm)
        }

        val prompt = """
            You are Mosmiyat Weather AI Assistant.
            Provide a short, crisp, practical weather & rain brief for $city.
            Weather & Precipitation Data:
            - Temperature: ${tempC}°C
            - Condition: $condition
            - Humidity: $humidity%
            - Wind: $windKm km/h
            - UV Index: $uvIndex
            - Rain Probability Today: $precipChance%
            - Expected Rain Volume: ${"%.1f".format(precipAmountMm)} mm
            - 5-Day Trend: $forecastSummary

            Format as 2-3 concise sentences:
            1. Current feel & rain expectation (e.g., dry window, showers expected in afternoon, steady rainfall).
            2. Practical guidance (umbrella needed, best time for outdoor activities, clothing).
            Keep it warm, conversational, and under 60 words total. No markdown headers or asterisk bullet lists.
        """.trimIndent()

        val request = GeminiRequest(
            contents = listOf(
                GeminiContent(parts = listOf(GeminiPart(text = prompt)))
            )
        )

        return try {
            val response = service.generateContent(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text?.trim()
                ?: generateLocalInsight(city, condition, tempC, uvIndex, precipChance, precipAmountMm)
        } catch (e: Exception) {
            generateLocalInsight(city, condition, tempC, uvIndex, precipChance, precipAmountMm)
        }
    }

    private fun generateLocalInsight(
        city: String,
        condition: String,
        tempC: Int,
        uvIndex: Int,
        precipChance: Int,
        precipAmountMm: Double
    ): String {
        val rainTip = when {
            precipChance >= 70 || precipAmountMm > 5.0 -> "High chance of rain (${precipChance}%) today—carry an umbrella and expect wet roads."
            precipChance >= 30 || precipAmountMm > 0.5 -> "Scattered rain showers possible (${precipChance}% chance). Keep a light waterproof jacket handy."
            else -> "Dry conditions expected with minimal rain chance (${precipChance}%)."
        }
        val tempTip = when {
            tempC >= 28 -> "Warm temperatures around ${tempC}°C."
            tempC >= 18 -> "Pleasant conditions around ${tempC}°C."
            tempC >= 10 -> "Cool temperatures around ${tempC}°C."
            else -> "Brisk weather around ${tempC}°C."
        }
        return "Weather brief for $city: $tempTip $rainTip"
    }
}
