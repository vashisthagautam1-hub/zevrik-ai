package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.domain.model.DietType
import com.example.domain.model.MealAnalysis
import com.example.domain.model.RoastIntensity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

enum class ScanFailureType {
    OFFLINE,
    TIMEOUT,
    BAD_JSON,
    NOT_FOOD,
    AI_ERROR
}

sealed interface FoodScanResult {
    data class Success(val analysis: MealAnalysis) : FoodScanResult
    data class Failure(
        val type: ScanFailureType,
        val debugDetail: String? = null
    ) : FoodScanResult
}

interface FoodAnalyzer {
    suspend fun analyzeMeal(
        bitmap: Bitmap,
        roastIntensity: RoastIntensity,
        dietType: DietType,
        softenRoast: Boolean = false
    ): FoodScanResult
}

@Singleton
class FirebaseFoodAnalyzer @Inject constructor(
    @ApplicationContext private val context: Context
) : FoodAnalyzer {

    companion object {
        private const val TAG = "FirebaseFoodAnalyzer"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )

        const val ZEVRIK_SYSTEM_PROMPT =
            "You are Zevrik, an Indian food analyst with a witty Hinglish personality. Analyse the meal photo and return ONLY valid JSON matching the schema. No markdown.\n" +
                "Recognise common Indian foods: roti, chapati, paratha, naan, dal, rajma, chole, rice, biryani, pulao, sabzi, paneer dishes, curd, dosa, idli, vada, sambar, poha, upma, samosa, pav bhaji, chaat, thali items, sweets.\n" +
                "Estimate portions in Indian units (katori, piece, plate, spoon) and account for hidden oil, ghee and butter. Always give calorie RANGES (min and max). If unsure about a dish, lower confidence and say so; never invent precision.\n" +
                "If the image has no food, return isFood=false.\n" +
                "Food Score 0-100: start at 50. Add for protein, fibre, vegetables, dal, curd and balance. Subtract for very high calories in one meal, heavy fried or oily items, sugary items and very low protein. Include a one-line scoreReason.\n" +
                "Roast: one line, max 18 words, Hinglish, friendly. Roast the FOOD, never the person. Never mention body, weight, gender, caste, religion or region. Never use words like fat, lazy or greedy. Order: score first, roast second, tip third. Respect the requested intensity: mild, medium, desi_aunty, savage (default mild). If the meal scores very low or intake looks extremely low, soften the roast and add a supportive line.\n" +
                "Tip: one short, kind Hinglish suggestion.\n" +
                "Schema: {isFood, confidence, dishes:[{name, portion, caloriesMin, caloriesMax, proteinG, fibreG, carbsG, fatG}], totalCaloriesMin, totalCaloriesMax, totalProteinG, totalFibreG, foodScore, scoreReason, roast, tip}"
    }

    private val dishSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Dish name in common Indian terms"),
            "portion" to Schema.string(description = "Estimated portion in Indian units like katori, piece, plate, spoon"),
            "caloriesMin" to Schema.integer(description = "Minimum estimated calories"),
            "caloriesMax" to Schema.integer(description = "Maximum estimated calories"),
            "proteinG" to Schema.integer(description = "Estimated protein in grams"),
            "fibreG" to Schema.integer(description = "Estimated fibre in grams"),
            "carbsG" to Schema.integer(description = "Estimated carbs in grams"),
            "fatG" to Schema.integer(description = "Estimated fat in grams")
        )
    )

    private val mealResponseSchema = Schema.obj(
        properties = mapOf(
            "isFood" to Schema.boolean(description = "True if image contains food or drink"),
            "confidence" to Schema.double(description = "Confidence 0.0 to 1.0"),
            "dishes" to Schema.array(items = dishSchema, description = "Recognised dishes"),
            "totalCaloriesMin" to Schema.integer(description = "Total minimum calories"),
            "totalCaloriesMax" to Schema.integer(description = "Total maximum calories"),
            "totalProteinG" to Schema.integer(description = "Total protein in grams"),
            "totalFibreG" to Schema.integer(description = "Total fibre in grams"),
            "foodScore" to Schema.integer(description = "Food Score 0 to 100"),
            "scoreReason" to Schema.string(description = "One-line reason for the Food Score"),
            "roast" to Schema.string(description = "Friendly Hinglish roast of the food, max 18 words"),
            "tip" to Schema.string(description = "Short, kind Hinglish suggestion")
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = mealResponseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildConfig(level),
            systemInstruction = content { text(ZEVRIK_SYSTEM_PROMPT) }
        )

    private val primaryModel by lazy {
        createModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    override suspend fun analyzeMeal(
        bitmap: Bitmap,
        roastIntensity: RoastIntensity,
        dietType: DietType,
        softenRoast: Boolean
    ): FoodScanResult {
        if (!isNetworkAvailable()) {
            return FoodScanResult.Failure(ScanFailureType.OFFLINE, "No active internet connection")
        }

        val softenNote = if (softenRoast) {
            " Recent logged intake looks very low: use a very gentle, supportive roast and encourage nourishing food."
        } else {
            ""
        }

        val prompt = content {
            image(bitmap)
            text(
                "Analyse this Indian meal photo. Requested roast intensity: ${roastIntensity.promptValue}. " +
                    "User diet preference: ${dietType.key}.$softenNote Return strict JSON matching the schema."
            )
        }

        return try {
            val rawJson = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                return FoodScanResult.Failure(
                    ScanFailureType.BAD_JSON,
                    "Model returned an empty response"
                )
            }

            val parsed = MealAnalysisJsonParser.parse(rawJson)
            if (!parsed.isFood || parsed.dishes.isEmpty()) {
                FoodScanResult.Failure(ScanFailureType.NOT_FOOD)
            } else {
                FoodScanResult.Success(parsed)
            }
        } catch (e: InvalidMealJsonException) {
            Log.e(TAG, "Bad JSON from Gemini", e)
            FoodScanResult.Failure(ScanFailureType.BAD_JSON, e.message)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Meal analysis timed out", e)
            FoodScanResult.Failure(ScanFailureType.TIMEOUT, e.message)
        } catch (e: RequestTimeoutException) {
            Log.e(TAG, "Request timeout", e)
            FoodScanResult.Failure(ScanFailureType.TIMEOUT, e.message)
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnknownHostException) {
            Log.e(TAG, "Network unavailable", e)
            FoodScanResult.Failure(ScanFailureType.OFFLINE, e.message)
        } catch (e: IOException) {
            Log.e(TAG, "I/O error during meal analysis", e)
            FoodScanResult.Failure(ScanFailureType.OFFLINE, e.message)
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI error during meal analysis", e)
            val msg = e.localizedMessage.orEmpty()
            if ("network" in msg.lowercase() || "unable to resolve host" in msg.lowercase()) {
                FoodScanResult.Failure(ScanFailureType.OFFLINE, msg)
            } else {
                FoodScanResult.Failure(ScanFailureType.AI_ERROR, msg.ifBlank { "AI service error" })
            }
        }
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
