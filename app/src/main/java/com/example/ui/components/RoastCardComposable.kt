package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.domain.model.DishItem
import com.example.domain.model.MealAnalysis
import com.example.domain.model.RoastIntensity
import com.example.ui.theme.ZevrikCard
import com.example.ui.theme.ZevrikLimeVibrant
import com.example.ui.theme.ZevrikObsidian
import com.example.ui.theme.ZevrikTheme

/**
 * Editorial Compose-drawn Roast Card designed for both on-screen display and GraphicsLayer Bitmap capture.
 * Uses deep slate-navy contrast with subtle lime-green accents echoing the Zevrik logo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComposeRoastCard(
    analysis: MealAnalysis,
    roastIntensity: RoastIntensity,
    inviteLink: String,
    disclaimer: String,
    graphicsLayer: GraphicsLayer? = null,
    modifier: Modifier = Modifier
) {
    val captureModifier = if (graphicsLayer != null) {
        Modifier.drawWithContent {
            graphicsLayer.record {
                this@drawWithContent.drawContent()
            }
            drawLayer(graphicsLayer)
        }
    } else {
        Modifier
    }

    val intensityLabel = when (roastIntensity) {
        RoastIntensity.MILD -> "Mild"
        RoastIntensity.MEDIUM -> "Medium"
        RoastIntensity.DESI_AUNTY -> "Desi Aunty"
        RoastIntensity.SAVAGE -> "Savage"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(captureModifier),
        shape = RoundedCornerShape(28.dp),
        color = ZevrikObsidian,
        border = BorderStroke(1.25.dp, ZevrikLimeVibrant.copy(alpha = 0.45f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ZevrikCard,
                            ZevrikObsidian
                        )
                    )
                )
                .padding(22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ZevrikLimeVibrant)
                        )
                        Text(
                            text = "ZEVRIK ROAST",
                            style = MaterialTheme.typography.labelLarge,
                            color = ZevrikLimeVibrant,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.10f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = ZevrikLimeVibrant,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = intensityLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                }

                // Score ring + Calorie & Macro Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CompactScoreRing(score = analysis.foodScore)

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${analysis.totalCaloriesMin}–${analysis.totalCaloriesMax} kcal",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${analysis.totalProteinG}g protein  •  ${analysis.totalFibreG}g fibre",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZevrikLimeVibrant
                        )
                    }
                }

                // Dishes pills
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    analysis.dishes.take(5).forEach { dish ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                        ) {
                            Text(
                                text = "${dish.name} • ${dish.portion}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Editorial Roast Quote Box
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.07f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
                ) {
                    Text(
                        text = "\"${analysis.roast}\"",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp)
                    )
                }

                // Watermark + invite link + disclaimer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Zevrik AI • $inviteLink",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Text(
                        text = disclaimer,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.50f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactScoreRing(score: Int) {
    val clamped = score.coerceIn(0, 100)
    val ringColor = when {
        clamped >= 75 -> ZevrikLimeVibrant
        clamped >= 50 -> Color(0xFFF59E0B)
        else -> Color(0xFFFB7185)
    }

    Box(
        modifier = Modifier.size(74.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 7.dp.toPx()
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = (clamped / 100f) * 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$clamped",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = "SCORE",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ComposeRoastCardPreview() {
    ZevrikTheme {
        ComposeRoastCard(
            analysis = MealAnalysis(
                isFood = true,
                confidence = 0.9,
                dishes = listOf(
                    DishItem("Dal Tadka", "1 katori", 190, 240, 10, 5, 22, 7),
                    DishItem("Tandoori Roti", "2 piece", 210, 250, 7, 4, 40, 3)
                ),
                totalCaloriesMin = 400,
                totalCaloriesMax = 490,
                totalProteinG = 17,
                totalFibreG = 9,
                foodScore = 82,
                scoreReason = "Clean dal-roti balance with strong fibre and smart portions.",
                roast = "Dal-roti solid hai, bas tadke mein ghee thoda gentle rakhna!",
                tip = "Add a small katori of curd or cucumber kachumber."
            ),
            roastIntensity = RoastIntensity.MEDIUM,
            inviteLink = "zevrik.app/i/ZEV-7K4M9P",
            disclaimer = "Estimates only.",
            modifier = Modifier.padding(16.dp)
        )
    }
}
