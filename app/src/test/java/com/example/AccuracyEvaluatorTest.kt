package com.example

import com.example.debug.AccuracyEvaluator
import com.example.debug.GroundTruthRow
import com.example.domain.model.DishItem
import com.example.domain.model.MealAnalysis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccuracyEvaluatorTest {

    private fun sampleAnalysis(
        minCal: Int,
        maxCal: Int,
        score: Int = 72
    ): MealAnalysis = MealAnalysis(
        isFood = true,
        confidence = 0.88,
        dishes = listOf(
            DishItem(
                name = "Dal Tadka",
                portion = "1 katori",
                caloriesMin = minCal,
                caloriesMax = maxCal,
                proteinG = 14,
                fibreG = 6,
                carbsG = 38,
                fatG = 10
            )
        ),
        totalCaloriesMin = minCal,
        totalCaloriesMax = maxCal,
        totalProteinG = 14,
        totalFibreG = 6,
        foodScore = score,
        scoreReason = "Balanced protein and fibre.",
        roast = "Dal achhi hai, ghee thoda kam rakho.",
        tip = "Add cucumber salad on the side."
    )

    @Test
    fun `parseGroundTruthCsv parses single value, range, and quoted dish labels while skipping header`() {
        val csv = """
            filename,calories_min,calories_max,dish_label
            thali_01.jpg,550,650,"Dal, Roti & Sabzi"
            poha_02.jpg,320,Poha 1 plate
            biryani_03.png,700
        """.trimIndent()

        val rows = AccuracyEvaluator.parseGroundTruthCsv(csv)
        assertEquals(3, rows.size)

        assertEquals("thali_01.jpg", rows[0].filename)
        assertEquals(550, rows[0].expectedCaloriesMin)
        assertEquals(650, rows[0].expectedCaloriesMax)
        assertEquals("Dal, Roti & Sabzi", rows[0].dishLabel)
        assertEquals(600.0, rows[0].expectedMidCalories, 0.01)

        assertEquals("poha_02.jpg", rows[1].filename)
        assertEquals(320, rows[1].expectedCaloriesMin)
        assertEquals(320, rows[1].expectedCaloriesMax)
        assertEquals("Poha 1 plate", rows[1].dishLabel)

        assertEquals("biryani_03.png", rows[2].filename)
        assertEquals(700, rows[2].expectedCaloriesMin)
        assertEquals(700, rows[2].expectedCaloriesMax)
        assertEquals("biryani_03.png", rows[2].dishLabel)
    }

    @Test
    fun `scoreSingleItem computes inside-range, absolute error, and failed state`() {
        val truth = GroundTruthRow("dosa.jpg", 400, 460, "Masala Dosa")

        val inside = AccuracyEvaluator.scoreSingleItem(truth, sampleAnalysis(390, 480, score = 68))
        assertTrue(inside.isInsidePredictedRange)
        assertEquals(5.0, inside.absoluteErrorKcal, 0.01)
        assertEquals("OK", inside.status)
        assertEquals(68, inside.foodScore)

        val outside = AccuracyEvaluator.scoreSingleItem(truth, sampleAnalysis(500, 600, score = 55))
        assertFalse(outside.isInsidePredictedRange)
        assertEquals(120.0, outside.absoluteErrorKcal, 0.01)

        val failed = AccuracyEvaluator.scoreSingleItem(truth, analysis = null, failureStatus = "TIMEOUT")
        assertFalse(failed.isInsidePredictedRange)
        assertNull(failed.predictedMidCalories)
        assertEquals("TIMEOUT", failed.status)
        assertEquals(430.0, failed.absoluteErrorKcal, 0.01)
    }

    @Test
    fun `summarize computes MAE, 80 percent target flag, and top 10 worst dishes`() {
        val items = (1..12).map { index ->
            val truth = GroundTruthRow("meal_$index.jpg", 500, 500, "Dish $index")
            val analysis = if (index <= 10) {
                // Within range, small error = index * 2 kcal
                sampleAnalysis(480 + index, 520 + index * 3)
            } else {
                // Outside range, large error
                sampleAnalysis(700 + index * 10, 760 + index * 10)
            }
            AccuracyEvaluator.scoreSingleItem(truth, analysis)
        }

        val summary = AccuracyEvaluator.summarize(items)
        assertEquals(12, summary.totalEvaluated)
        assertEquals(12, summary.successfulPredictions)
        assertEquals(0, summary.failedCount)
        assertEquals(10, summary.worstTenDishes.size)
        // 10 out of 12 = 83.33% >= 80%
        assertTrue(summary.percentInsideRange >= 80.0)
        assertTrue(summary.meetsEightyPercentTarget)
        // Worst dish should be Dish 12 (highest absolute error)
        assertEquals("Dish 12", summary.worstTenDishes.first().dishLabel)
        assertTrue(summary.meanAbsoluteErrorKcal > 0.0)
    }

    @Test
    fun `toCsvReport includes summary header and per-dish rows`() {
        val truth = GroundTruthRow("idli.jpg", 250, 300, "Idli \"Sambar\"")
        val item = AccuracyEvaluator.scoreSingleItem(truth, sampleAnalysis(240, 310, score = 84))
        val summary = AccuracyEvaluator.summarize(listOf(item))

        val report = AccuracyEvaluator.toCsvReport(summary)
        assertTrue(report.contains("# Zevrik AI Accuracy Benchmark Report"))
        assertTrue(report.contains("InsideRangePct=100.0%"))
        assertTrue(report.contains("\"idli.jpg\""))
        assertTrue(report.contains("\"Idli \"\"Sambar\"\"\""))
        assertTrue(report.contains("Dal Tadka (1 katori)"))
    }
}
