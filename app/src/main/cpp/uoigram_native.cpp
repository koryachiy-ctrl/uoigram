#include <jni.h>
#include <android/bitmap.h>
#include <cstdint>
#include <cstring>
#include <algorithm>

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_uoigram_app_nativebridge_NativeEngine_nativeGetEngineInfo(JNIEnv* env, jobject /* thiz */) {
    return env->NewStringUTF("C++17 NDK Native Engine");
}

JNIEXPORT jboolean JNICALL
Java_com_uoigram_app_nativebridge_NativeEngine_nativeRotateArgb8888(
    JNIEnv* env,
    jobject /* thiz */,
    jobject srcBitmap,
    jobject dstBitmap,
    jint degrees
) {
    AndroidBitmapInfo srcInfo{};
    AndroidBitmapInfo dstInfo{};
    if (AndroidBitmap_getInfo(env, srcBitmap, &srcInfo) < 0) return JNI_FALSE;
    if (AndroidBitmap_getInfo(env, dstBitmap, &dstInfo) < 0) return JNI_FALSE;
    if (srcInfo.format != ANDROID_BITMAP_FORMAT_RGBA_8888 ||
        dstInfo.format != ANDROID_BITMAP_FORMAT_RGBA_8888) {
        return JNI_FALSE;
    }

    void* srcPixelsRaw = nullptr;
    void* dstPixelsRaw = nullptr;
    if (AndroidBitmap_lockPixels(env, srcBitmap, &srcPixelsRaw) < 0) return JNI_FALSE;
    if (AndroidBitmap_lockPixels(env, dstBitmap, &dstPixelsRaw) < 0) {
        AndroidBitmap_unlockPixels(env, srcBitmap);
        return JNI_FALSE;
    }

    const auto* src = static_cast<const uint32_t*>(srcPixelsRaw);
    auto* dst = static_cast<uint32_t*>(dstPixelsRaw);
    const uint32_t sw = srcInfo.width;
    const uint32_t sh = srcInfo.height;
    const uint32_t dw = dstInfo.width;
    const uint32_t dh = dstInfo.height;
    const int normDeg = ((degrees % 360) + 360) % 360;

    if (normDeg == 90 && dw == sh && dh == sw) {
        for (uint32_t y = 0; y < sh; ++y) {
            const uint32_t rowOffset = y * sw;
            const uint32_t dstCol = sh - 1 - y;
            for (uint32_t x = 0; x < sw; ++x) {
                dst[x * dw + dstCol] = src[rowOffset + x];
            }
        }
    } else if (normDeg == 270 && dw == sh && dh == sw) {
        for (uint32_t y = 0; y < sh; ++y) {
            const uint32_t rowOffset = y * sw;
            for (uint32_t x = 0; x < sw; ++x) {
                dst[(sw - 1 - x) * dw + y] = src[rowOffset + x];
            }
        }
    } else if (normDeg == 180 && dw == sw && dh == sh) {
        const uint32_t total = sw * sh;
        for (uint32_t i = 0; i < total; ++i) {
            dst[total - 1 - i] = src[i];
        }
    } else if (dw == sw && dh == sh) {
        std::memcpy(dst, src, static_cast<size_t>(sw) * sh * sizeof(uint32_t));
    }

    AndroidBitmap_unlockPixels(env, dstBitmap);
    AndroidBitmap_unlockPixels(env, srcBitmap);
    return JNI_TRUE;
}

} // extern "C"
