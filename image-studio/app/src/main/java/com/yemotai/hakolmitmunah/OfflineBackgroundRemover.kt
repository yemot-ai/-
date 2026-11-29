package com.yemotai.hakolmitmunah

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Runs the bundled MediaPipe selfie-multiclass model entirely on-device.
 * No network call and no runtime model download are performed.
 */
object OfflineBackgroundRemover {
    suspend fun remove(context: Context, source: Bitmap): Bitmap = withContext(Dispatchers.Default) {
        val options = ImageSegmenter.ImageSegmenterOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath("selfie_multiclass.tflite").build())
            .setRunningMode(RunningMode.IMAGE)
            .setOutputCategoryMask(true)
            .setOutputConfidenceMasks(false)
            .build()

        val segmenter = ImageSegmenter.createFromOptions(context, options)
        try {
            val result = segmenter.segment(BitmapImageBuilder(source).build())
            val maskImage = result.categoryMask().orElseThrow {
                IllegalStateException("מודל ה-AI לא החזיר מסכת הפרדה")
            }
            val mask = ByteBufferExtractor.extract(maskImage)
            val maskWidth = maskImage.width
            val maskHeight = maskImage.height
            val pixels = IntArray(source.width * source.height)
            val original = IntArray(pixels.size)
            source.getPixels(original, 0, source.width, 0, 0, source.width, source.height)

            for (y in 0 until source.height) {
                val my = (y.toLong() * maskHeight / source.height).toInt().coerceIn(0, maskHeight - 1)
                for (x in 0 until source.width) {
                    val mx = (x.toLong() * maskWidth / source.width).toInt().coerceIn(0, maskWidth - 1)
                    val category = mask.get(my * maskWidth + mx).toInt() and 0xFF
                    val index = y * source.width + x
                    val alpha = if (category == 0) 0 else 255
                    pixels[index] = (original[index] and 0x00FFFFFF) or (alpha shl 24)
                }
            }
            Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888).also {
                it.setPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
            }
        } finally {
            segmenter.close()
        }
    }
}
