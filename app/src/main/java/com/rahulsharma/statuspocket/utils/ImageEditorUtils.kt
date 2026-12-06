package com.rahulsharma.statuspocket.utils

import android.content.Context
import android.graphics.*
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object ImageEditorUtils {

    /**
     * Resizes a bitmap to specific width and height.
     */
    fun resizeBitmap(bitmap: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }

    /**
     * Compresses bitmap to a target file size in KB.
     */
    fun compressToTargetSize(bitmap: Bitmap, targetKB: Int): ByteArray {
        var quality = 100
        var stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        
        while (stream.toByteArray().size > targetKB * 1024 && quality > 5) {
            stream.reset()
            quality -= 5
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        }
        return stream.toByteArray()
    }

    /**
     * Removes background using ML Kit Selfie Segmentation.
     * Note: Works best for portraits.
     */
    suspend fun removeBackground(context: Context, bitmap: Bitmap): Bitmap {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        val segmenter = Segmentation.getClient(options)
        val inputImage = InputImage.fromBitmap(bitmap, 0)

        val mask = segmenter.process(inputImage).await()
        val maskBuffer = mask.buffer
        val maskWidth = mask.width
        val maskHeight = mask.height

        val resultBitmap = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        
        for (y in 0 until maskHeight) {
            for (x in 0 until maskWidth) {
                val backgroundConfidence = maskBuffer.float
                if (backgroundConfidence > 0.5) {
                    resultBitmap.setPixel(x, y, Color.TRANSPARENT)
                } else {
                    resultBitmap.setPixel(x, y, bitmap.getPixel(x, y))
                }
            }
        }
        return resultBitmap
    }
    
    fun saveBitmapToUri(context: Context, byteArray: ByteArray): Uri? {
        val file = File(context.cacheDir, "edited_image_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { it.write(byteArray) }
        return Uri.fromFile(file)
    }
}
