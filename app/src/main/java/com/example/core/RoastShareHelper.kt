package com.example.core

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.domain.model.MealAnalysis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class ShareTarget {
    SHARESHEET,
    INSTAGRAM_STORY,
    WHATSAPP_STATUS
}

enum class ShareOutcome {
    LAUNCHED,
    FALLBACK_TO_SHARESHEET
}

object RoastShareHelper {

    private const val INSTAGRAM_PACKAGE = "com.instagram.android"
    private const val WHATSAPP_PACKAGE = "com.whatsapp"
    private const val WHATSAPP_BUSINESS_PACKAGE = "com.whatsapp.w4b"

    /**
     * Shares a Compose-captured Bitmap (or falls back to Canvas-rendered Bitmap) to the requested target.
     */
    suspend fun shareRoastBitmap(
        context: Context,
        bitmap: Bitmap,
        analysis: MealAnalysis,
        inviteLink: String,
        target: ShareTarget
    ): ShareOutcome {
        val file = saveBitmapToShareCache(context, "zevrik_roast", bitmap)
        val uri = uriForFile(context, file)
        val caption = buildRoastShareText(analysis, inviteLink)

        return when (target) {
            ShareTarget.SHARESHEET -> {
                launchSharesheet(context, uri, caption, "Share Roast Card")
                ShareOutcome.LAUNCHED
            }
            ShareTarget.INSTAGRAM_STORY -> launchInstagramStory(context, uri, caption)
            ShareTarget.WHATSAPP_STATUS -> launchWhatsApp(context, uri, caption)
        }
    }

    suspend fun shareRoastCard(
        context: Context,
        analysis: MealAnalysis,
        inviteLink: String = "https://zevrik.app"
    ) {
        val bitmap = withContext(Dispatchers.IO) {
            renderRoastBitmap(analysis, inviteLink)
        }
        try {
            shareRoastBitmap(context, bitmap, analysis, inviteLink, ShareTarget.SHARESHEET)
        } finally {
            bitmap.recycle()
        }
    }

    suspend fun shareStreakBadgeCard(
        context: Context,
        badge: StreakBadge,
        currentStreak: Int,
        isHinglish: Boolean
    ) {
        val title = if (isHinglish) badge.titleHi else badge.titleEn
        val roast = if (isHinglish) badge.specialRoastHi else badge.specialRoastEn

        val cardFile = renderAndSaveToShareCache(context, "zevrik_badge_${badge.days}") {
            renderBadgeBitmap(badge.days, title, roast, currentStreak)
        }
        val shareText = buildString {
            append("Unlocked $title (${badge.days}-day streak) on Zevrik AI! 🔥\n\n")
            append("\"$roast\"\n\n")
            append("Estimates only, not medical advice.")
        }
        launchSharesheet(context, uriForFile(context, cardFile), shareText, "Share Streak Badge")
    }

    suspend fun shareWeeklyReportCard(
        context: Context,
        report: WeeklyReport,
        isHinglish: Boolean
    ) {
        val cardFile = renderAndSaveToShareCache(context, "zevrik_weekly") {
            renderWeeklyBitmap(report, isHinglish)
        }
        val shareText = buildString {
            append("My Zevrik AI Weekly Report 🔥\n")
            append("Avg Food Score: ${report.averageFoodScore}/100 • ${report.mealCount} meals\n")
            append("Avg Protein: ${report.averageProteinG}g/day • Avg Fibre: ${report.averageFibreG}g/day\n")
            report.worstMealKindRoast?.let { append("\n\"$it\"\n") }
            append("\nEstimates only, not medical advice.")
        }
        launchSharesheet(context, uriForFile(context, cardFile), shareText, "Share Weekly Report")
    }

    fun shareInviteLink(context: Context, inviteCode: String, inviteLink: String, isHinglish: Boolean) {
        val text = if (isHinglish) {
            "Apne Indian khane ko scan kar aur Zevrik AI se funny Hinglish roast le! " +
                "Mera invite code '$inviteCode' use kar aur 3 scans complete karne par dono ko 7 days Premium milega: $inviteLink"
        } else {
            "Scan your Indian meals & get witty Hinglish roasts on Zevrik AI! " +
                "Use my invite code '$inviteCode' and we both get 7 days Premium once you complete 3 scans: $inviteLink"
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, "Invite Friends to Zevrik AI")
        if (context !is Activity) {
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun buildRoastShareText(analysis: MealAnalysis, inviteLink: String): String =
        buildString {
            append("Zevrik AI Food Score: ${analysis.foodScore}/100 🔥\n")
            append("${analysis.totalCaloriesMin}–${analysis.totalCaloriesMax} kcal | ")
            append("Protein ${analysis.totalProteinG}g • Fibre ${analysis.totalFibreG}g\n\n")
            append("\"${analysis.roast}\"\n\n")
            append("Try Zevrik AI: $inviteLink\n")
            append("Estimates only, not medical advice.")
        }

    private fun launchInstagramStory(
        context: Context,
        imageUri: Uri,
        fallbackCaption: String
    ): ShareOutcome {
        val storyIntent = Intent("com.instagram.share.ADD_TO_STORY").apply {
            setDataAndType(imageUri, "image/png")
            putExtra("interactive_asset_uri", imageUri)
            putExtra("top_background_color", "#141210")
            putExtra("bottom_background_color", "#2B150A")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (context !is Activity) {
            storyIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val resolved = context.packageManager.queryIntentActivities(
            storyIntent,
            PackageManager.MATCH_DEFAULT_ONLY
        )
        if (resolved.isNotEmpty()) {
            resolved.forEach { info ->
                context.grantUriPermission(
                    info.activityInfo.packageName,
                    imageUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            return try {
                context.startActivity(storyIntent)
                ShareOutcome.LAUNCHED
            } catch (_: ActivityNotFoundException) {
                launchSharesheet(context, imageUri, fallbackCaption, "Share to Story")
                ShareOutcome.FALLBACK_TO_SHARESHEET
            }
        }

        launchSharesheet(context, imageUri, fallbackCaption, "Share Roast Card")
        return ShareOutcome.FALLBACK_TO_SHARESHEET
    }

    private fun launchWhatsApp(
        context: Context,
        imageUri: Uri,
        caption: String
    ): ShareOutcome {
        val targetPackage = listOf(WHATSAPP_PACKAGE, WHATSAPP_BUSINESS_PACKAGE).firstOrNull { pkg ->
            isPackageInstalled(context, pkg)
        }
        if (targetPackage != null) {
            val waIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                setPackage(targetPackage)
                putExtra(Intent.EXTRA_STREAM, imageUri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (context !is Activity) {
                waIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(waIntent)
                ShareOutcome.LAUNCHED
            } catch (_: ActivityNotFoundException) {
                launchSharesheet(context, imageUri, caption, "Share to WhatsApp")
                ShareOutcome.FALLBACK_TO_SHARESHEET
            }
        }

        launchSharesheet(context, imageUri, caption, "Share Roast Card")
        return ShareOutcome.FALLBACK_TO_SHARESHEET
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean =
        runCatching {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)

    private suspend fun saveBitmapToShareCache(
        context: Context,
        prefix: String,
        bitmap: Bitmap
    ): File = withContext(Dispatchers.IO) {
        val shareDir = File(context.cacheDir, "shared_roasts").apply { mkdirs() }
        val outFile = File(shareDir, "${prefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
        }
        outFile
    }

    private suspend fun renderAndSaveToShareCache(
        context: Context,
        prefix: String,
        renderer: () -> Bitmap
    ): File = withContext(Dispatchers.IO) {
        val bitmap = renderer()
        try {
            val shareDir = File(context.cacheDir, "shared_roasts").apply { mkdirs() }
            val outFile = File(shareDir, "${prefix}_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
            }
            outFile
        } finally {
            bitmap.recycle()
        }
    }

    private fun uriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

    private fun launchSharesheet(
        context: Context,
        uri: Uri,
        shareText: String,
        chooserTitle: String
    ) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle)
        if (context !is Activity) {
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun createCardCanvas(width: Int, height: Int, borderHex: String): Pair<Bitmap, Canvas> {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(
                    Color.parseColor("#141210"),
                    Color.parseColor("#1F1712"),
                    Color.parseColor("#11100F")
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val cardRect = RectF(56f, 56f, width - 56f, height - 56f)
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1815")
        }
        canvas.drawRoundRect(cardRect, 56f, 56f, cardFillPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.parseColor(borderHex)
        }
        canvas.drawRoundRect(cardRect, 56f, 56f, borderPaint)
        return bitmap to canvas
    }

    private fun renderRoastBitmap(analysis: MealAnalysis, inviteLink: String): Bitmap {
        val width = 1080
        val height = 1350
        val (bitmap, canvas) = createCardCanvas(width, height, "#FF6B1A")

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF6B1A")
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("ZEVRIK AI • ROAST CARD", 112f, 152f, brandPaint)

        val cx = width / 2f
        val cy = 360f
        val radius = 128f
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 26f
            color = Color.parseColor("#2F2A25")
        }
        canvas.drawCircle(cx, cy, radius, trackPaint)

        val scoreColor = when {
            analysis.foodScore >= 75 -> Color.parseColor("#34D399")
            analysis.foodScore >= 50 -> Color.parseColor("#FFB830")
            else -> Color.parseColor("#FF6B1A")
        }
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 26f
            strokeCap = Paint.Cap.ROUND
            color = scoreColor
        }
        val sweep = (analysis.foodScore.coerceIn(0, 100) / 100f) * 360f
        canvas.drawArc(
            RectF(cx - radius, cy - radius, cx + radius, cy + radius),
            -90f,
            sweep,
            false,
            arcPaint
        )

        val scoreTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 96f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("${analysis.foodScore}", cx, cy + 28f, scoreTextPaint)

        val scoreSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B5ACA4")
            textSize = 30f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("FOOD SCORE", cx, cy + 70f, scoreSubPaint)

        val macroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFB830")
            textSize = 40f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            "${analysis.totalCaloriesMin}–${analysis.totalCaloriesMax} kcal  •  ${analysis.totalProteinG}g P  •  ${analysis.totalFibreG}g F",
            cx,
            560f,
            macroPaint
        )

        val dishesSummary = analysis.dishes.take(4).joinToString(" • ") { it.name }
        val dishesPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6CFC8")
            textSize = 34f
        }
        drawWrappedText(canvas, dishesSummary, dishesPaint, 112f, 615f, width - 224)

        val roastBox = RectF(100f, 740f, width - 100f, 1080f)
        val roastBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#281D17")
        }
        canvas.drawRoundRect(roastBox, 36f, 36f, roastBg)

        val roastTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 50f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawWrappedText(canvas, "\"${analysis.roast}\"", roastTextPaint, 140f, 790f, width - 280)

        drawFooter(canvas, width, watermark = "Zevrik AI • $inviteLink")
        return bitmap
    }

    private fun renderBadgeBitmap(
        days: Int,
        title: String,
        roast: String,
        currentStreak: Int
    ): Bitmap {
        val width = 1080
        val height = 1280
        val (bitmap, canvas) = createCardCanvas(width, height, "#FFB830")

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFB830")
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("ZEVRIK AI • STREAK BADGE", 112f, 152f, brandPaint)

        val cx = width / 2f
        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3D1D0B")
        }
        canvas.drawCircle(cx, 380f, 150f, circlePaint)

        val circleStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 14f
            color = Color.parseColor("#FF6B1A")
        }
        canvas.drawCircle(cx, 380f, 150f, circleStroke)

        val daysPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 112f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("$days", cx, 405f, daysPaint)

        val daysLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFB830")
            textSize = 32f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("DAYS", cx, 455f, daysLabelPaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 56f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(title, cx, 620f, titlePaint)

        val streakSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#34D399")
            textSize = 34f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Current Streak: $currentStreak days", cx, 675f, streakSubPaint)

        val roastBox = RectF(100f, 740f, width - 100f, 1060f)
        val roastBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#281D17")
        }
        canvas.drawRoundRect(roastBox, 36f, 36f, roastBg)

        val roastTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawWrappedText(canvas, "\"$roast\"", roastTextPaint, 140f, 800f, width - 280)

        drawFooter(canvas, width, yBase = 1140f)
        return bitmap
    }

    private fun renderWeeklyBitmap(report: WeeklyReport, isHinglish: Boolean): Bitmap {
        val width = 1080
        val height = 1350
        val (bitmap, canvas) = createCardCanvas(width, height, "#34D399")

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF6B1A")
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("ZEVRIK AI • WEEKLY REPORT", 112f, 152f, brandPaint)

        val cx = width / 2f
        val scorePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#34D399")
            textSize = 118f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("${report.averageFoodScore}", cx, 320f, scorePaint)

        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6CFC8")
            textSize = 36f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Average Food Score • ${report.mealCount} meals logged", cx, 380f, subPaint)

        val macroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFB830")
            textSize = 38f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            "Avg Protein: ${report.averageProteinG}g/day  •  Avg Fibre: ${report.averageFibreG}g/day",
            cx,
            465f,
            macroPaint
        )

        val bestText = report.bestMeal?.let {
            "Best Meal (${it.score}/100): ${it.caloriesMin}–${it.caloriesMax} kcal"
        } ?: "Scan more meals to unlock your weekly highlights!"
        val bestPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 38f
        }
        drawWrappedText(canvas, bestText, bestPaint, 112f, 560f, width - 224)

        val roastBox = RectF(100f, 710f, width - 100f, 1080f)
        val roastBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#281D17")
        }
        canvas.drawRoundRect(roastBox, 36f, 36f, roastBg)

        val kindRoast = report.worstMealKindRoast
            ?: if (isHinglish) "Har plate ka apna mood hota hai — steady raho!" else "Every plate has its vibe — stay consistent!"
        val roastTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawWrappedText(canvas, "\"$kindRoast\"", roastTextPaint, 140f, 770f, width - 280)

        drawFooter(canvas, width)
        return bitmap
    }

    private fun drawFooter(
        canvas: Canvas,
        width: Int,
        yBase: Float = 1185f,
        watermark: String = "Zevrik AI • Snap your Indian thali"
    ) {
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9E958D")
            textSize = 28f
        }
        canvas.drawText(watermark, 112f, yBase, footerPaint)
        canvas.drawText("Estimates only, not medical advice.", 112f, yBase + 50f, footerPaint)
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        left: Float,
        top: Float,
        maxWidth: Int
    ) {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(6f, 1.15f)
            .build()
        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
    }
}
