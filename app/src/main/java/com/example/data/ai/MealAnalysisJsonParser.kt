package com.example.data.ai

import com.example.domain.model.MealAnalysis
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

class InvalidMealJsonException(message: String, cause: Throwable? = null) :
    Exception(message, cause)

object MealAnalysisJsonParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
        coerceInputValues = true
    }

    fun parse(rawJson: String): MealAnalysis {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            throw InvalidMealJsonException("Empty JSON response from AI")
        }

        val parsed = try {
            json.decodeFromString(MealAnalysis.serializer(), trimmed)
        } catch (e: SerializationException) {
            throw InvalidMealJsonException("Malformed JSON response from AI", e)
        } catch (e: IllegalArgumentException) {
            throw InvalidMealJsonException("Invalid JSON structure from AI", e)
        }

        return normalize(parsed)
    }

    private fun normalize(analysis: MealAnalysis): MealAnalysis {
        val normalizedDishes = analysis.dishes.map { dish ->
            val minCal = dish.caloriesMin.coerceAtLeast(0)
            val maxCal = dish.caloriesMax.coerceAtLeast(minCal)
            dish.copy(
                name = dish.name.ifBlank { "Indian Dish" },
                portion = dish.portion.ifBlank { "1 serving" },
                caloriesMin = minCal,
                caloriesMax = maxCal,
                proteinG = dish.proteinG.coerceAtLeast(0),
                fibreG = dish.fibreG.coerceAtLeast(0),
                carbsG = dish.carbsG.coerceAtLeast(0),
                fatG = dish.fatG.coerceAtLeast(0)
            )
        }

        val totalMin = if (analysis.totalCaloriesMin > 0) {
            analysis.totalCaloriesMin
        } else {
            normalizedDishes.sumOf { it.caloriesMin }
        }.coerceAtLeast(0)

        val totalMax = if (analysis.totalCaloriesMax >= totalMin) {
            analysis.totalCaloriesMax
        } else {
            maxOf(totalMin, normalizedDishes.sumOf { it.caloriesMax })
        }

        return analysis.copy(
            confidence = analysis.confidence.coerceIn(0.0, 1.0),
            dishes = normalizedDishes,
            totalCaloriesMin = totalMin,
            totalCaloriesMax = totalMax,
            totalProteinG = analysis.totalProteinG.coerceAtLeast(0),
            totalFibreG = analysis.totalFibreG.coerceAtLeast(0),
            foodScore = analysis.foodScore.coerceIn(0, 100),
            scoreReason = analysis.scoreReason.ifBlank { "Balanced Indian meal estimate." },
            roast = analysis.roast.ifBlank { "Plate toh solid lag rahi hai, bas portion check rakho!" },
            tip = analysis.tip.ifBlank { "Thoda sa dahi ya salad add karo for extra balance." }
        )
    }
}
