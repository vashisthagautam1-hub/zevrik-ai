package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class CompressedMealImage(
    val bitmap: Bitmap,
    val tempFile: File,
    val byteSize: Int
)

object ImageCompressor {
    private const val MAX_DIMENSION_PX = 1024
    private const val JPEG_QUALITY = 84

    suspend fun compressUri(context: Context, uri: Uri): CompressedMealImage =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver

            // 1. Read bounds only to compute safe inSampleSize (prevents OOM on low-end phones)
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOptions)
            } ?: throw IllegalStateException("Could not open image stream")

            val rawWidth = boundsOptions.outWidth
            val rawHeight = boundsOptions.outHeight
            if (rawWidth <= 0 || rawHeight <= 0) {
                throw IllegalStateException("Invalid image dimensions")
            }

            var sampleSize = 1
            while (max(rawWidth / sampleSize, rawHeight / sampleSize) > MAX_DIMENSION_PX * 2) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val decoded = resolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOptions)
            } ?: throw IllegalStateException("Failed to decode image")

            // 2. Apply EXIF rotation if present
            val orientation = try {
                resolver.openInputStream(uri)?.use { input ->
                    ExifInterface(input).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }

            val rotated = rotateBitmapIfRequired(decoded, orientation)
            if (rotated !== decoded) {
                decoded.recycle()
            }

            // 3. Scale down so longest side <= 1024px
            val scaled = scaleDownToMax(rotated, MAX_DIMENSION_PX)
            if (scaled !== rotated) {
                rotated.recycle()
            }

            // 4. Write compressed JPEG to temp cache file
            val tempDir = File(context.cacheDir, "meal_temp").apply { mkdirs() }
            val tempFile = File(tempDir, "scan_${System.currentTimeMillis()}.jpg")
            val byteStream = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, byteStream)
            val bytes = byteStream.toByteArray()
            FileOutputStream(tempFile).use { out ->
                out.write(bytes)
            }

            CompressedMealImage(
                bitmap = scaled,
                tempFile = tempFile,
                byteSize = bytes.size
            )
        }

    fun deleteTempFile(file: File?) {
        try {
            if (file != null && file.exists()) {
                file.delete()
            }
        } catch (_: Exception) {
        }
    }

    suspend fun saveToPermanentMealFile(context: Context, sourceFile: File): String? =
        withContext(Dispatchers.IO) {
            if (!sourceFile.exists()) return@withContext null
            val mealsDir = File(context.filesDir, "meals").apply { mkdirs() }
            val dest = File(mealsDir, "meal_${System.currentTimeMillis()}.jpg")
            sourceFile.copyTo(dest, overwrite = true)
            dest.absolutePath
        }

    private fun scaleDownToMax(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val longest = max(width, height)
        if (longest <= maxDim) return bitmap

        val ratio = maxDim.toFloat() / longest.toFloat()
        val targetW = (width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun rotateBitmapIfRequired(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
