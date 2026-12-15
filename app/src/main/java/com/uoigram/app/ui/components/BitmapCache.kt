package com.uoigram.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object BitmapCache {
    private val maxKb = (Runtime.getRuntime().maxMemory() / 1024L / 6L).toInt().coerceIn(16 * 1024, 96 * 1024)

    private val cache = object : LruCache<String, ImageBitmap>(maxKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return (value.width * value.height * 4) / 1024
        }
    }

    fun get(path: String, sampleSize: Int = 1): ImageBitmap? {
        return cache.get("$path#$sampleSize")
    }

    suspend fun load(path: String, sampleSize: Int = 1): ImageBitmap? {
        val key = "$path#$sampleSize"
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            cache.get(key)?.let { return@withContext it }
            try {
                val f = File(path)
                if (!f.exists()) return@withContext null
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val bmp = BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()
                if (bmp != null) {
                    cache.put(key, bmp)
                }
                bmp
            } catch (_: Exception) {
                null
            }
        }
    }

    fun rotateAndSaveToCache(sourcePath: String, degrees: Float, cacheDir: File): String? {
        return try {
            val bmp = BitmapFactory.decodeFile(sourcePath) ?: return null
            val matrix = Matrix().apply { postRotate(degrees) }
            val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
            val outFile = File(cacheDir, "edited_${System.currentTimeMillis()}.jpg")
            outFile.outputStream().use { out ->
                rotated.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            if (rotated != bmp) bmp.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }
}
