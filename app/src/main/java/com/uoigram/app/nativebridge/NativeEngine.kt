package com.uoigram.app.nativebridge

import android.graphics.Bitmap

object NativeEngine {
    val isAvailable: Boolean = try {
        System.loadLibrary("uoigram_native")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    fun getEngineInfo(): String {
        return if (isAvailable) {
            try {
                nativeGetEngineInfo()
            } catch (_: Throwable) {
                "Kotlin Runtime"
            }
        } else {
            "Kotlin Runtime"
        }
    }

    fun rotateBitmapFast(src: Bitmap, degrees: Int): Bitmap? {
        if (!isAvailable) return null
        val norm = ((degrees % 360) + 360) % 360
        if (norm != 90 && norm != 180 && norm != 270) return null
        val argbSrc = if (src.config == Bitmap.Config.ARGB_8888) src
        else src.copy(Bitmap.Config.ARGB_8888, false) ?: return null

        val outW = if (norm == 90 || norm == 270) argbSrc.height else argbSrc.width
        val outH = if (norm == 90 || norm == 270) argbSrc.width else argbSrc.height
        val dst = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val ok = try {
            nativeRotateArgb8888(argbSrc, dst, norm)
        } catch (_: Throwable) {
            false
        }
        if (argbSrc != src) argbSrc.recycle()
        return if (ok) dst else {
            dst.recycle()
            null
        }
    }

    private external fun nativeGetEngineInfo(): String
    private external fun nativeRotateArgb8888(srcBitmap: Bitmap, dstBitmap: Bitmap, degrees: Int): Boolean
}
