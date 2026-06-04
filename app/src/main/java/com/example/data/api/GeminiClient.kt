package com.example.data.api

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

// --- Gemini REST API Request/Response Data Classes ---

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<Content>,
    val generationConfig: GenerationConfig? = null,
    val systemInstruction: Content? = null
)

@JsonClass(generateAdapter = true)
data class Content(
    val parts: List<Part>
)

@JsonClass(generateAdapter = true)
data class Part(
    val text: String? = null,
    val inlineData: InlineData? = null
)

@JsonClass(generateAdapter = true)
data class InlineData(
    val mimeType: String,
    val data: String // Base64 representation
)

@JsonClass(generateAdapter = true)
data class GenerationConfig(
    val responseMimeType: String? = null,
    val temperature: Double? = null
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<Candidate>?
)

@JsonClass(generateAdapter = true)
data class Candidate(
    val content: Content?
)

// --- Domain / Parse-Target Data Classes ---

@JsonClass(generateAdapter = true)
data class FoodAnalysisResult(
    val foodName: String,
    val portionSize: String,
    val calories: Int,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val additionalInsights: String? = "Healthy option."
)

@JsonClass(generateAdapter = true)
data class MealRecommendationList(
    val meals: List<MealRecommendationItem>
)

@JsonClass(generateAdapter = true)
data class MealRecommendationItem(
    val mealName: String,
    val mealType: String, // Breakfast, Lunch, Dinner, Snack
    val calories: Int,
    val protein: Int,
    val carbs: Int,
    val fat: Int,
    val instructions: String
)

interface GeminiApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

object GeminiClient {
    private const val TAG = "GeminiClient"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    private val apiService = retrofit.create(GeminiApiService::class.java)

    /**
     * Sanitizes response text to extract valid JSON even if wrapped in markdown blocks.
     */
    private fun sanitizeJson(text: String): String {
        var clean = text.trim()
        if (clean.startsWith("```json")) {
            clean = clean.substringAfter("```json")
        } else if (clean.startsWith("```")) {
            clean = clean.substringAfter("```")
        }
        if (clean.endsWith("```")) {
            clean = clean.substringBeforeLast("```")
        }
        return clean.trim()
    }

    /**
     * Call Gemini to analyze the food image.
     */
    suspend fun analyzeFoodImage(base64Image: String): FoodAnalysisResult? {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.e(TAG, "Gemini API Key is not set or placeholder!")
            return null
        }

        val prompt = """
            Analyze this image of food and calculate the total calories and nutritional values (Protein in grams, Carbs in grams, Fats in grams). 
            Also suggest a standard portion size based on visual parsing.
            Return a JSON object matching this structure EXACTLY:
            {
              "foodName": "Name of the food",
              "portionSize": "1 bowl/plate, etc.",
              "calories": 450,
              "protein": 15.5,
              "carbs": 50.0,
              "fat": 12.0,
              "additionalInsights": "Nutritional quick insight here."
            }
            Do not include any greeting, markdown wrapper, or formatting other than raw JSON.
        """.trimIndent()

        val request = GeminiRequest(
            contents = listOf(
                Content(
                    parts = listOf(
                        Part(text = prompt),
                        Part(inlineData = InlineData(mimeType = "image/jpeg", data = base64Image))
                    )
                )
            ),
            generationConfig = GenerationConfig(
                responseMimeType = "application/json",
                temperature = 0.2
            )
        )

        return try {
            val response = apiService.generateContent(apiKey, request)
            val candidateText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            if (candidateText != null) {
                val cleanJson = sanitizeJson(candidateText)
                Log.d(TAG, "Analyzed food result. Response: $cleanJson")
                val adapter = moshi.adapter(FoodAnalysisResult::class.java)
                adapter.fromJson(cleanJson)
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error analyzing food image: ${e.message}", e)
            null
        }
    }

    /**
     * Call Gemini to generate dynamic meal recommendation plans based on goals
     */
    suspend fun getMealRecommendations(userGoal: String, logsSummary: String): List<MealRecommendationItem>? {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return null
        }

        val prompt = """
            The user is a fitness tracker user whose dynamic goal is "$userGoal". 
            Today's logged foods so far are: $logsSummary.
            Prepare a set of 3 healthy meal recommendations tailored for this user (e.g. 1 Breakfast, 1 Lunch, 1 Dinner or Snack) that balance their goals.
            
            Return a JSON object containing a "meals" array matching this structure EXACTLY:
            {
              "meals": [
                {
                  "mealName": "Name",
                  "mealType": "Breakfast",
                  "calories": 350,
                  "protein": 18,
                  "carbs": 40,
                  "fat": 8,
                  "instructions": "Brief preparation instructions."
                }
              ]
            }
            Ensure the response is raw JSON only.
        """.trimIndent()

        val request = GeminiRequest(
            contents = listOf(
                Content(parts = listOf(Part(text = prompt)))
            ),
            generationConfig = GenerationConfig(
                responseMimeType = "application/json",
                temperature = 0.5
            )
        )

        return try {
            val response = apiService.generateContent(apiKey, request)
            val text = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            if (text != null) {
                val cleanJson = sanitizeJson(text)
                Log.d(TAG, "Recommendations parsed: $cleanJson")
                val adapter = moshi.adapter(MealRecommendationList::class.java)
                adapter.fromJson(cleanJson)?.meals
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting meal planning: ${e.message}", e)
            null
        }
    }

    /**
     * Create personalized dynamic health insights
     */
    suspend fun generateHealthInsights(userGoal: String, nutritionTodayStr: String, waterLogStr: String, activityStr: String): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return "💡 Set your actual Gemini API Key in the Secrets panel to activate automated personalized daily insights!\n\nFor now: Keep staying hydrated. Ensure you aim for balanced macronutrients with lean proteins, complex carbs, and healthy fats."
        }

        val prompt = """
            Synthesize a brief, highly personalized health insight (2-3 sentences max) for a health tracker app.
            
            User context:
            Goal: $userGoal
            Nutrition: $nutritionTodayStr
            Water Log: $waterLogStr
            Wearable Activity Sync: $activityStr
            
            Provide actionable, encouraging, professional feedback. Be direct. Address the user directly ("You"). Start with a suitable emoji.
        """.trimIndent()

        val request = GeminiRequest(
            contents = listOf(
                Content(parts = listOf(Part(text = prompt)))
            ),
            generationConfig = GenerationConfig(
                temperature = 0.7
            )
        )

        return try {
            val response = apiService.generateContent(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: "Stay consistent! Keep tracking water and workouts to hit your goals."
        } catch (e: Exception) {
            "💡 Tip: Ensure you coordinate your macronutrients and stay active to meet your $userGoal goals."
        }
    }
}
