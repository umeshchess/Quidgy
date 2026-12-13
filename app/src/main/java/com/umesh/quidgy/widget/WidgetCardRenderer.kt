package com.umesh.quidgy.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Generates clean, matte editorial card backgrounds, photo-scrim overlays,
 * circular progress gauges, and safe internal 600x600 photo assets for Glance widgets.
 */
object WidgetCardRenderer {

    private const val TAG = "WidgetCardRenderer"
    private const val CARD_WIDTH_PX = 384
    private const val CARD_HEIGHT_PX = 200
    private const val GAUGE_SIZE_PX = 160
    private const val MAX_SAVED_PHOTO_DIM = 600

    fun renderCardBackgroundBitmap(
        context: Context,
        theme: WidgetTheme,
        bgImagePath: String? = null,
        isActive: Boolean = false,
    ): Bitmap {
        val bitmap = createBitmap(CARD_WIDTH_PX, CARD_HEIGHT_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = CARD_WIDTH_PX.toFloat()
        val h = CARD_HEIGHT_PX.toFloat()
        val cornerRadius = 36f

        val density = context.resources.displayMetrics.density.coerceIn(1f, 4f)
        val strokeWidth = 1.25f * density
        val inset = strokeWidth / 2f
        val rect = RectF(inset, inset, w - inset, h - inset)

        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }

        val photoBitmap = if (!bgImagePath.isNullOrBlank()) {
            decodeLocalPhoto(bgImagePath)
        } else {
            null
        }

        if (photoBitmap != null) {
            canvas.withClip(clipPath) {
                drawCenterCroppedPhoto(this, photoBitmap, w, h)
                val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f,
                        h,
                        0f,
                        0f,
                        intArrayOf(
                            Color.argb(220, 12, 11, 10),
                            Color.argb(128, 16, 15, 14),
                            Color.argb(46, 16, 15, 14),
                        ),
                        floatArrayOf(0f, 0.58f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                drawRect(0f, 0f, w, h, scrimPaint)
            }
            photoBitmap.recycle()

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                color = Color.argb(if (isActive) 130 else 65, 255, 255, 255)
            }
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint)
        } else {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = theme.backgroundColorInt
            }
            canvas.drawPath(clipPath, fillPaint)

            val borderColor = if (isActive && theme == WidgetTheme.NOTHING_MONO) {
                ColorUtils.setAlphaComponent(theme.accentColorInt, 165)
            } else {
                theme.borderColorInt
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                color = borderColor
            }
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint)
        }

        return bitmap
    }

    fun renderArcGaugeBitmap(
        progress: Float,
        accentColor: Int,
        trackColor: Int,
        centerText: String,
        subText: String,
        textColor: Int = "#F5F0E6".toColorInt(),
        subTextColor: Int = "#A89F91".toColorInt(),
    ): Bitmap {
        val bitmap = createBitmap(GAUGE_SIZE_PX, GAUGE_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val size = GAUGE_SIZE_PX.toFloat()
        val cx = size / 2f
        val cy = size / 2f
        val strokeWidth = 13f
        val padding = strokeWidth / 2f + 10f
        val arcRect = RectF(padding, padding, size - padding, size - padding)

        val clampedProgress = progress.coerceIn(0f, 1f)
        val startAngle = 135f
        val maxSweep = 270f
        val activeSweep = maxSweep * clampedProgress

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            strokeCap = Paint.Cap.ROUND
            color = trackColor
        }
        canvas.drawArc(arcRect, startAngle, maxSweep, false, trackPaint)

        if (activeSweep > 0.5f) {
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                strokeCap = Paint.Cap.ROUND
                color = accentColor
            }
            canvas.drawArc(arcRect, startAngle, activeSweep, false, arcPaint)
        }

        val centerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = if (subText.isBlank()) 35f else 32f
        }
        val textCenterY = if (subText.isBlank()) {
            cy - (centerTextPaint.descent() + centerTextPaint.ascent()) / 2f
        } else {
            cy + 4f
        }
        canvas.drawText(centerText, cx, textCenterY, centerTextPaint)

        if (subText.isNotBlank()) {
            val subTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = subTextColor
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 16f
            }
            canvas.drawText(subText, cx, cy + 28f, subTextPaint)
        }

        return bitmap
    }

    suspend fun saveWidgetBackgroundPhoto(context: Context, uri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val appContext = context.applicationContext
                val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOptions)
                }
                if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
                    return@withContext null
                }

                val sampleSize = calculateInSampleSize(
                    boundsOptions.outWidth,
                    boundsOptions.outHeight,
                    MAX_SAVED_PHOTO_DIM,
                    MAX_SAVED_PHOTO_DIM,
                )
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                }
                val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOptions)
                } ?: return@withContext null

                val rotationDegrees = readExifRotationDegrees(appContext, uri)
                val oriented = if (rotationDegrees != 0f) {
                    val matrix = Matrix().apply { postRotate(rotationDegrees) }
                    Bitmap.createBitmap(
                        decoded,
                        0,
                        0,
                        decoded.width,
                        decoded.height,
                        matrix,
                        true,
                    ).also {
                        if (it !== decoded) decoded.recycle()
                    }
                } else {
                    decoded
                }

                val finalBitmap = centerCropAndScale(oriented, MAX_SAVED_PHOTO_DIM)
                if (finalBitmap !== oriented) {
                    oriented.recycle()
                }

                val targetFile = File(
                    appContext.filesDir,
                    "widget_bg_${System.currentTimeMillis()}.jpg",
                )
                FileOutputStream(targetFile).use { out ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
                }
                finalBitmap.recycle()
                targetFile.absolutePath
            }.onFailure { throwable ->
                Log.e(TAG, "Failed saving custom widget background photo", throwable)
            }.getOrNull()
        }

    private fun decodeLocalPhoto(path: String): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            BitmapFactory.decodeFile(path)
        }.getOrNull()
    }

    private fun drawCenterCroppedPhoto(
        canvas: Canvas,
        photo: Bitmap,
        targetW: Float,
        targetH: Float,
    ) {
        val scale = max(targetW / photo.width.toFloat(), targetH / photo.height.toFloat())
        val dx = (targetW - photo.width * scale) / 2f
        val dy = (targetH - photo.height * scale) / 2f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(photo, matrix, paint)
    }

    private fun centerCropAndScale(source: Bitmap, maxDim: Int): Bitmap {
        val srcW = source.width
        val srcH = source.height
        val cropSize = min(srcW, srcH)
        val xOffset = (srcW - cropSize) / 2
        val yOffset = (srcH - cropSize) / 2
        val square = if (xOffset != 0 || yOffset != 0 || cropSize != srcW || cropSize != srcH) {
            Bitmap.createBitmap(source, xOffset, yOffset, cropSize, cropSize)
        } else {
            source
        }
        val targetSize = min(cropSize, maxDim)
        return if (cropSize > targetSize) {
            Bitmap.createScaledBitmap(square, targetSize, targetSize, true).also {
                if (it !== square && square !== source) {
                    square.recycle()
                }
            }
        } else {
            square
        }
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Float {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (
                    exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                ) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
    }

    private fun calculateInSampleSize(
        width: Int,
        height: Int,
        reqWidth: Int,
        reqHeight: Int,
    ): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight &&
                (halfWidth / inSampleSize) >= reqWidth
            ) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}
