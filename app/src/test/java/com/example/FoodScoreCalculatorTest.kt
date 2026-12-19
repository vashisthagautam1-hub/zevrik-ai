package com.example

import com.example.core.FoodScoreCalculator
import com.example.domain.model.DishItem
import com.example.domain.model.MealAnalysis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodScoreCalculatorTest {

    @Test
    fun `balanced dal roti sabzi curd scores high`() {
        val dishes = listOf(
            DishItem("Moong Dal", "1 katori", 130, 170, 9, 4, 22, 3),
            DishItem("Phulka Roti", "2 piece", 160, 200, 6, 4, 34, 2),
            DishItem("Bhindi Sabzi", "1 katori", 90, 130, 2, 4, 10, 5),
            DishItem("Fresh Curd", "1 katori", 70, 100, 5, 0, 6, 4)
        )

        val score = FoodScoreCalculator.calculateScore(
            dishes = dishes,
            totalCaloriesMax = 600,
            totalProteinG = 22,
            totalFibreG = 12
        )

        assertTrue("Expected balanced thali score >= 75, got $score", score >= 75)
    }

    @Test
    fun `heavy fried and sugary meal scores lower than balanced meal`() {
        val balanced = listOf(
            DishItem("Dal Tadka", "1 katori", 150, 190, 9, 4, 20, 5),
            DishItem("Roti", "2 piece", 170, 210, 6, 4, 34, 2)
        )
        val heavy = listOf(
            DishItem("Samosa", "2 piece", 450, 560, 6, 2, 55, 28),
            DishItem("Jalebi", "2 piece", 320, 420, 1, 0, 65, 14),
            DishItem("Chole Bhature", "1 plate", 520, 680, 12, 3, 70, 28)
        )

        val balancedScore = FoodScoreCalculator.calculateScore(balanced, 400, 15, 8)
        val heavyScore = FoodScoreCalculator.calculateScore(heavy, 1660, 19, 5)

        assertTrue("Balanced ($balancedScore) should exceed heavy ($heavyScore)", balancedScore > heavyScore)
        assertTrue("Score must be clamped >= 5", heavyScore in 5..100)
    }

    @Test
    fun `scaleDishByFactor and recalculateMeal update totals accurately`() {
        val originalDishes = listOf(
            DishItem("Paneer Bhurji", "1 katori", 200, 260, 14, 2, 8, 16),
            DishItem("Roti", "2 piece", 160, 200, 6, 4, 34, 2)
        )
        val original = MealAnalysis(
            isFood = true,
            confidence = 0.9,
            dishes = originalDishes,
            totalCaloriesMin = 360,
            totalCaloriesMax = 460,
            totalProteinG = 20,
            totalFibreG = 6,
            foodScore = 72,
            scoreReason = "Good protein",
            roast = "Test roast",
            tip = "Test tip"
        )

        val doubledRoti = FoodScoreCalculator.scaleDishByFactor(
            dish = originalDishes[1],
            newPortionText = "4 piece",
            factor = 2.0
        )
        val updated = FoodScoreCalculator.recalculateMeal(
            original = original,
            updatedDishes = listOf(originalDishes[0], doubledRoti)
        )

        assertEquals(520, updated.totalCaloriesMin)
        assertEquals(660, updated.totalCaloriesMax)
        assertEquals(26, updated.totalProteinG)
        assertEquals(10, updated.totalFibreG)
        assertEquals("4 piece", updated.dishes[1].portion)
    }
}
