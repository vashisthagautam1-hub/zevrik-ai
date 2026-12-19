package com.example.core

import com.example.domain.model.DishItem
import com.example.domain.model.MealAnalysis
import kotlin.math.roundToInt

object FoodScoreCalculator {

    private val friedOrHeavyKeywords = listOf(
        "samosa", "pakora", "bhajiya", "puri", "poori", "bhatura", "kachori",
        "vada", "jalebi", "gulab jamun", "rasgulla", "ladoo", "barfi", "halwa",
        "fried", "butter", "ghee", "cream", "malai", "biryani", "pav bhaji", "pizza", "burger"
    )

    private val proteinRichKeywords = listOf(
        "dal", "rajma", "chole", "paneer", "curd", "dahi", "raita", "egg",
        "chicken", "fish", "mutton", "soya", "sprout", "besan", "chana", "tofu", "lassi"
    )

    private val fibreVeggieKeywords = listOf(
        "sabzi", "salad", "bhindi", "palak", "gobi", "matar", "beans", "poha",
        "idli", "sambar", "roti", "chapati", "phulka", "sprout", "oats", "daliya", "bharta"
    )

    private val sugaryKeywords = listOf(
        "gulab jamun", "jalebi", "rasgulla", "kheer", "ladoo", "barfi", "halwa",
        "ice cream", "cake", "mithai", "sweet", "chai", "cola", "juice", "lassi"
    )

    fun calculateScore(
        dishes: List<DishItem>,
        totalCaloriesMax: Int,
        totalProteinG: Int,
        totalFibreG: Int
    ): Int {
        if (dishes.isEmpty()) return 50
        var score = 50

        // Protein bonus
        score += when {
            totalProteinG >= 28 -> 18
            totalProteinG >= 18 -> 12
            totalProteinG >= 10 -> 6
            totalProteinG <= 4 -> -10
            else -> 0
        }

        // Fibre bonus
        score += when {
            totalFibreG >= 10 -> 14
            totalFibreG >= 6 -> 9
            totalFibreG >= 3 -> 4
            else -> -4
        }

        val joinedNames = dishes.joinToString(" ") { it.name.lowercase() }

        // Balance / Indian whole-food bonus
        if (proteinRichKeywords.any { it in joinedNames }) score += 6
        if (fibreVeggieKeywords.any { it in joinedNames }) score += 6
        if (dishes.size >= 3 && totalCaloriesMax <= 850) score += 4

        // Heavy calories in one meal penalty
        if (totalCaloriesMax > 1100) score -= 14
        else if (totalCaloriesMax > 850) score -= 7

        // Fried / sugary items penalty
        val friedHits = dishes.count { d -> friedOrHeavyKeywords.any { it in d.name.lowercase() } }
        val sweetHits = dishes.count { d -> sugaryKeywords.any { it in d.name.lowercase() } }
        score -= (friedHits * 6).coerceAtMost(18)
        score -= (sweetHits * 7).coerceAtMost(14)

        return score.coerceIn(5, 100)
    }

    /**
     * Recalculates meal totals and Food Score after the user edits a dish name or portion multiplier.
     */
    fun recalculateMeal(
        original: MealAnalysis,
        updatedDishes: List<DishItem>
    ): MealAnalysis {
        val totalMin = updatedDishes.sumOf { it.caloriesMin }.coerceAtLeast(0)
        val totalMax = updatedDishes.sumOf { it.caloriesMax }.coerceAtLeast(totalMin)
        val totalProtein = updatedDishes.sumOf { it.proteinG }.coerceAtLeast(0)
        val totalFibre = updatedDishes.sumOf { it.fibreG }.coerceAtLeast(0)

        val newScore = calculateScore(
            dishes = updatedDishes,
            totalCaloriesMax = totalMax,
            totalProteinG = totalProtein,
            totalFibreG = totalFibre
        )

        return original.copy(
            dishes = updatedDishes,
            totalCaloriesMin = totalMin,
            totalCaloriesMax = totalMax,
            totalProteinG = totalProtein,
            totalFibreG = totalFibre,
            foodScore = newScore
        )
    }

    fun scaleDishByFactor(dish: DishItem, newPortionText: String, factor: Double): DishItem {
        val safeFactor = factor.coerceIn(0.25, 4.0)
        val calMin = (dish.caloriesMin * safeFactor).roundToInt().coerceAtLeast(0)
        val calMax = (dish.caloriesMax * safeFactor).roundToInt().coerceAtLeast(calMin)
        return dish.copy(
            portion = newPortionText.ifBlank { dish.portion },
            caloriesMin = calMin,
            caloriesMax = calMax,
            proteinG = (dish.proteinG * safeFactor).roundToInt().coerceAtLeast(0),
            fibreG = (dish.fibreG * safeFactor).roundToInt().coerceAtLeast(0),
            carbsG = (dish.carbsG * safeFactor).roundToInt().coerceAtLeast(0),
            fatG = (dish.fatG * safeFactor).roundToInt().coerceAtLeast(0)
        )
    }
}
