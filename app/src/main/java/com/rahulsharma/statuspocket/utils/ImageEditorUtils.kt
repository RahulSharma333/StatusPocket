package com.rahulsharma.statuspocket.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object ImageEditorUtils {

    /** Longest side a photo is loaded at. Big enough for a status, small enough to avoid running out of memory. */
    const val MAX_EDIT_SIZE = 2048

    /** Largest width or height the Resize tool accepts. */
    const val MAX_RESIZE = 4096

    /** Loads a photo scaled down so its longest side is at most [maxSize]. Returns null if it can't be read. */
    fun loadScaledBitmap(context: Context, uri: Uri, maxSize: Int = MAX_EDIT_SIZE): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val (w, h) = fitWithin(info.size.width, info.size.height, maxSize)
                decoder.setTargetSize(w, h)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = true
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSize) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample; inMutable = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        }
    } catch (e: Exception) {
        null
    }

    /** Scales (width, height) down, keeping the aspect ratio, so neither side is bigger than [maxSize]. */
    fun fitWithin(width: Int, height: Int, maxSize: Int): Pair<Int, Int> {
        val longest = max(width, height)
        if (longest <= maxSize || longest <= 0) return width to height
        val scale = maxSize.toFloat() / longest
        return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
    }

    fun resizeBitmap(bitmap: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap =
        Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)

    fun rotate90(bitmap: Bitmap): Bitmap {
        val matrix = Matrix().apply { postRotate(90f) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /** The centered crop rectangle (x, y, width, height) that gives a 9:16 portrait image. */
    fun statusCropRect(width: Int, height: Int): IntArray {
        val targetRatio = 9f / 16f
        val currentRatio = width.toFloat() / height.toFloat()
        return if (currentRatio > targetRatio) {
            val newWidth = (height * targetRatio).toInt().coerceAtLeast(1)
            intArrayOf((width - newWidth) / 2, 0, newWidth, height)
        } else {
            val newHeight = (width / targetRatio).toInt().coerceAtLeast(1)
            intArrayOf(0, (height - newHeight) / 2, width, newHeight)
        }
    }

    fun cropToStatusRatio(bitmap: Bitmap): Bitmap {
        val (x, y, w, h) = statusCropRect(bitmap.width, bitmap.height)
        return Bitmap.createBitmap(bitmap, x, y, w, h)
    }

    /** JPEG bytes no bigger than [targetKB] when possible, lowering quality step by step (never below 5). */
    fun compressToTargetSize(bitmap: Bitmap, targetKB: Int): ByteArray {
        val limit = targetKB * 1024
        var quality = 95
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        while (stream.size() > limit && quality > 5) {
            stream.reset()
            quality -= 5
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        }
        return stream.toByteArray()
    }

    fun encode(bitmap: Bitmap, png: Boolean): ByteArray {
        val stream = ByteArrayOutputStream()
        if (png) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        } else {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)
        }
        return stream.toByteArray()
    }

    /**
     * Makes everything except the person transparent, using ML Kit selfie segmentation on the device.
     * Works best on portraits. Call from a background dispatcher.
     */
    suspend fun removeBackground(bitmap: Bitmap): Bitmap {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        val segmenter = Segmentation.getClient(options)
        try {
            val mask = segmenter.process(InputImage.fromBitmap(bitmap, 0)).await()
            val w = mask.width
            val h = mask.height
            val source = if (bitmap.width == w && bitmap.height == h) bitmap
            else Bitmap.createScaledBitmap(bitmap, w, h, true)

            val pixels = IntArray(w * h)
            source.getPixels(pixels, 0, w, 0, 0, w, h)
            val buffer = mask.buffer
            buffer.rewind()
            for (i in pixels.indices) {
                // Each value is the confidence that the pixel belongs to the person.
                if (buffer.float < 0.5f) pixels[i] = 0
            }
            return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        } finally {
            segmenter.close()
        }
    }
}
