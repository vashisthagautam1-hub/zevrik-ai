package com.example

import com.example.data.ai.InvalidMealJsonException
import com.example.data.ai.MealAnalysisJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MealAnalysisJsonParserTest {

    @Test
    fun `parses valid Indian thali JSON accurately`() {
        val raw = """
            {
              "isFood": true,
              "confidence": 0.91,
              "dishes": [
                {
                  "name": "Rajma",
                  "portion": "1 katori",
                  "caloriesMin": 180,
                  "caloriesMax": 240,
                  "proteinG": 9,
                  "fibreG": 6,
                  "carbsG": 28,
                  "fatG": 5
                },
                {
                  "name": "Steamed Rice",
                  "portion": "1 katori",
                  "caloriesMin": 160,
                  "caloriesMax": 210,
                  "proteinG": 3,
                  "fibreG": 1,
                  "carbsG": 38,
                  "fatG": 1
                }
              ],
              "totalCaloriesMin": 340,
              "totalCaloriesMax": 450,
              "totalProteinG": 12,
              "totalFibreG": 7,
              "foodScore": 74,
              "scoreReason": "Solid rajma chawal combo with decent fibre.",
              "roast": "Rajma chawal dekh ke neend toh pakka aa rahi hogi!",
              "tip": "Side mein thoda kheera aur dahi le lo."
            }
        """.trimIndent()

        val result = MealAnalysisJsonParser.parse(raw)
        assertTrue(result.isFood)
        assertEquals(2, result.dishes.size)
        assertEquals("Rajma", result.dishes[0].name)
        assertEquals(340, result.totalCaloriesMin)
        assertEquals(450, result.totalCaloriesMax)
        assertEquals(74, result.foodScore)
    }

    @Test
    fun `parses non food JSON with isFood false`() {
        val raw = """
            {
              "isFood": false,
              "confidence": 0.95,
              "dishes": [],
              "totalCaloriesMin": 0,
              "totalCaloriesMax": 0,
              "totalProteinG": 0,
              "totalFibreG": 0,
              "foodScore": 0,
              "scoreReason": "No food visible.",
              "roast": "Yeh laptop hai bhai, khana nahi!",
              "tip": "Plate ki photo bhejo."
            }
        """.trimIndent()

        val result = MealAnalysisJsonParser.parse(raw)
        assertFalse(result.isFood)
        assertTrue(result.dishes.isEmpty())
    }

    @Test(expected = InvalidMealJsonException::class)
    fun `throws InvalidMealJsonException on malformed JSON`() {
        MealAnalysisJsonParser.parse("{ not valid json !!!")
    }

    @Test(expected = InvalidMealJsonException::class)
    fun `throws InvalidMealJsonException on blank string`() {
        MealAnalysisJsonParser.parse("   ")
    }

    @Test
    fun `normalizes inverted min max calories and out-of-bounds score`() {
        val raw = """
            {
              "isFood": true,
              "confidence": 1.4,
              "dishes": [
                {
                  "name": "Poha",
                  "portion": "1 plate",
                  "caloriesMin": 300,
                  "caloriesMax": 200,
                  "proteinG": 5,
                  "fibreG": 3,
                  "carbsG": 45,
                  "fatG": 8
                }
              ],
              "totalCaloriesMin": 300,
              "totalCaloriesMax": 200,
              "totalProteinG": 5,
              "totalFibreG": 3,
              "foodScore": 140,
              "scoreReason": "Light breakfast",
              "roast": "Poha pe sev thoda zyada lag raha hai.",
              "tip": "Peanuts aur lemon mast hai."
            }
        """.trimIndent()

        val result = MealAnalysisJsonParser.parse(raw)
        assertEquals(1.0, result.confidence, 0.001)
        assertEquals(100, result.foodScore)
        assertTrue(result.dishes[0].caloriesMax >= result.dishes[0].caloriesMin)
        assertTrue(result.totalCaloriesMax >= result.totalCaloriesMin)
    }
}
