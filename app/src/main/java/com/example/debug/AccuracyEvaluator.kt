package com.example.debug

import com.example.domain.model.MealAnalysis
import kotlin.math.abs
import kotlin.math.roundToInt

data class GroundTruthRow(
    val filename: String,
    val expectedCaloriesMin: Int,
    val expectedCaloriesMax: Int,
    val dishLabel: String
) {
    val expectedMidCalories: Double
        get() = (expectedCaloriesMin + expectedCaloriesMax) / 2.0
}

data class AccuracyItemResult(
    val filename: String,
    val dishLabel: String,
    val expectedMinCalories: Int,
    val expectedMaxCalories: Int,
    val expectedMidCalories: Double,
    val predictedMinCalories: Int?,
    val predictedMaxCalories: Int?,
    val predictedMidCalories: Double?,
    val absoluteErrorKcal: Double,
    val isInsidePredictedRange: Boolean,
    val foodScore: Int?,
    val status: String,
    val predictedDishesSummary: String
)

data class AccuracyReportSummary(
    val totalEvaluated: Int,
    val successfulPredictions: Int,
    val failedCount: Int,
    val meanAbsoluteErrorKcal: Double,
    val percentInsideRange: Double,
    val meetsEightyPercentTarget: Boolean,
    val worstTenDishes: List<AccuracyItemResult>,
    val allResults: List<AccuracyItemResult>
)

object AccuracyEvaluator {

    const val TARGET_INSIDE_RANGE_PERCENT = 80.0

    /**
     * Parses CSV rows supporting both:
     * - `filename,calories`
     * - `filename,calories_min,calories_max,dish_label`
     * - `filename,calories,dish_label`
     */
    fun parseGroundTruthCsv(csvText: String): List<GroundTruthRow> {
        val rows = mutableListOf<GroundTruthRow>()
        val lines = csvText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toList()

        for ((index, line) in lines.withIndex()) {
            val cols = parseCsvLine(line)
            if (cols.size < 2) continue

            val firstCol = cols[0].trim()
            val secondNum = cols[1].trim().toDoubleOrNull()
            if (index == 0 && secondNum == null) {
                // Header line like "filename,calories,..."
                continue
            }
            if (firstCol.isBlank() || secondNum == null) continue

            val col2Int = secondNum.roundToInt().coerceAtLeast(0)
            val thirdNum = cols.getOrNull(2)?.trim()?.toDoubleOrNull()

            val (minCal, maxCal, label) = if (thirdNum != null) {
                val maxVal = thirdNum.roundToInt().coerceAtLeast(col2Int)
                val dishCol = cols.getOrNull(3)?.trim().orEmpty().ifBlank { firstCol }
                Triple(col2Int, maxVal, dishCol)
            } else {
                val dishCol = cols.getOrNull(2)?.trim().orEmpty().ifBlank { firstCol }
                Triple(col2Int, col2Int, dishCol)
            }

            rows += GroundTruthRow(
                filename = firstCol,
                expectedCaloriesMin = minCal,
                expectedCaloriesMax = maxCal,
                dishLabel = label
            )
        }
        return rows
    }

    fun scoreSingleItem(
        truth: GroundTruthRow,
        analysis: MealAnalysis?,
        failureStatus: String? = null
    ): AccuracyItemResult {
        if (analysis == null) {
            return AccuracyItemResult(
                filename = truth.filename,
                dishLabel = truth.dishLabel,
                expectedMinCalories = truth.expectedCaloriesMin,
                expectedMaxCalories = truth.expectedCaloriesMax,
                expectedMidCalories = truth.expectedMidCalories,
                predictedMinCalories = null,
                predictedMaxCalories = null,
                predictedMidCalories = null,
                absoluteErrorKcal = truth.expectedMidCalories,
                isInsidePredictedRange = false,
                foodScore = null,
                status = failureStatus ?: "FAILED",
                predictedDishesSummary = ""
            )
        }

        val predMin = analysis.totalCaloriesMin
        val predMax = analysis.totalCaloriesMax.coerceAtLeast(predMin)
        val predMid = (predMin + predMax) / 2.0
        val absError = abs(predMid - truth.expectedMidCalories)

        // Counts inside range if expected midpoint falls inside [predMin, predMax]
        // OR if expected range overlaps predicted range.
        val insideRange = truth.expectedMidCalories in predMin.toDouble()..predMax.toDouble() ||
            (truth.expectedCaloriesMin <= predMax && truth.expectedCaloriesMax >= predMin)

        val dishesSummary = analysis.dishes.joinToString("; ") { "${it.name} (${it.portion})" }

        return AccuracyItemResult(
            filename = truth.filename,
            dishLabel = truth.dishLabel,
            expectedMinCalories = truth.expectedCaloriesMin,
            expectedMaxCalories = truth.expectedCaloriesMax,
            expectedMidCalories = truth.expectedMidCalories,
            predictedMinCalories = predMin,
            predictedMaxCalories = predMax,
            predictedMidCalories = predMid,
            absoluteErrorKcal = absError,
            isInsidePredictedRange = insideRange,
            foodScore = analysis.foodScore,
            status = "OK",
            predictedDishesSummary = dishesSummary
        )
    }

    fun summarize(results: List<AccuracyItemResult>): AccuracyReportSummary {
        if (results.isEmpty()) {
            return AccuracyReportSummary(
                totalEvaluated = 0,
                successfulPredictions = 0,
                failedCount = 0,
                meanAbsoluteErrorKcal = 0.0,
                percentInsideRange = 0.0,
                meetsEightyPercentTarget = false,
                worstTenDishes = emptyList(),
                allResults = emptyList()
            )
        }

        val okItems = results.filter { it.status == "OK" }
        val failedCount = results.size - okItems.size
        val mae = if (okItems.isNotEmpty()) {
            okItems.sumOf { it.absoluteErrorKcal } / okItems.size
        } else {
            0.0
        }
        val insideCount = results.count { it.isInsidePredictedRange }
        val pctInside = (insideCount.toDouble() / results.size.toDouble()) * 100.0
        val worstTen = results
            .sortedByDescending { it.absoluteErrorKcal }
            .take(10)

        return AccuracyReportSummary(
            totalEvaluated = results.size,
            successfulPredictions = okItems.size,
            failedCount = failedCount,
            meanAbsoluteErrorKcal = mae,
            percentInsideRange = pctInside,
            meetsEightyPercentTarget = pctInside >= TARGET_INSIDE_RANGE_PERCENT,
            worstTenDishes = worstTen,
            allResults = results
        )
    }

    fun toCsvReport(summary: AccuracyReportSummary): String {
        val sb = StringBuilder()
        sb.appendLine("# Zevrik AI Accuracy Benchmark Report")
        sb.appendLine(
            "# Total=${summary.totalEvaluated},Success=${summary.successfulPredictions},Failed=${summary.failedCount}," +
                "MAE_kcal=${"%.1f".format(summary.meanAbsoluteErrorKcal)}," +
                "InsideRangePct=${"%.1f".format(summary.percentInsideRange)}%"
        )
        sb.appendLine(
            "filename,dish_label,expected_min,expected_max,expected_mid,predicted_min,predicted_max,predicted_mid,abs_error_kcal,inside_range,food_score,status,predicted_dishes"
        )
        summary.allResults.forEach { item ->
            val safeLabel = item.dishLabel.replace("\"", "\"\"")
            val safeDishes = item.predictedDishesSummary.replace("\"", "\"\"")
            sb.appendLine(
                listOf(
                    "\"${item.filename}\"",
                    "\"$safeLabel\"",
                    item.expectedMinCalories,
                    item.expectedMaxCalories,
                    "%.1f".format(item.expectedMidCalories),
                    item.predictedMinCalories?.toString().orEmpty(),
                    item.predictedMaxCalories?.toString().orEmpty(),
                    item.predictedMidCalories?.let { "%.1f".format(it) }.orEmpty(),
                    "%.1f".format(item.absoluteErrorKcal),
                    item.isInsidePredictedRange,
                    item.foodScore?.toString().orEmpty(),
                    item.status,
                    "\"$safeDishes\""
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == ',' && !inQuotes -> {
                    result += current.toString()
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        result += current.toString()
        return result
    }
}
