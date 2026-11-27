package io.initialcode.logdropandroiddemoapp.utils

//
//  DemoImageCache.kt
//  LogDropAndroidDemoApp
//
//  Copyright (c) 2025 LogDrop.
//  @author Initial Code Software Solutions
//

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import java.util.concurrent.Executors

/**
 * Problems mode: an oversized in-memory "card artwork" cache. It renders [IMAGE_COUNT] ARGB_8888 bitmaps of
 * [IMAGE_SIDE]×[IMAGE_SIDE] px (16 MB each, about [TOTAL_MB] MB in all) on a background thread and keeps them
 * all, so the app's memory footprint grows clearly without risking an out-of-memory crash on a mid-range phone
 * (bitmap pixels live in the native heap on Android 8+).
 */
object DemoImageCache {
    const val IMAGE_COUNT = 11
    const val IMAGE_SIDE = 2048
    const val TOTAL_MB = IMAGE_COUNT * IMAGE_SIDE * IMAGE_SIDE * 4 / (1024 * 1024)

    private const val TAG = "DemoImageCache"

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "demo-image-cache").apply { priority = Thread.MIN_PRIORITY }
    }
    private val lock = Any()
    private val images = ArrayList<Bitmap>()
    private var generation = 0
    private var warming = false
    private var callbacksRegistered = false

    val count: Int get() = synchronized(lock) { images.size }

    /** Logs a warning when the system asks the app to trim memory while the cache is full. */
    fun registerMemoryCallbacks(context: Context) {
        if (callbacksRegistered) return
        callbacksRegistered = true
        context.applicationContext.registerComponentCallbacks(object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                val cached = count
                if (cached > 0) {
                    LogDropLogger.logWarning(
                        TAG,
                        "Memory trim (level $level) received while card artwork cache holds $cached images"
                    )
                }
            }

            override fun onConfigurationChanged(newConfig: Configuration) = Unit

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() {
                val cached = count
                if (cached > 0) {
                    LogDropLogger.logWarning(TAG, "Memory warning received while card artwork cache holds $cached images")
                }
            }
        })
    }

    /** Fills the cache in the background. Safe to call repeatedly. */
    fun warmUp() {
        val currentGeneration: Int
        synchronized(lock) {
            if (warming || images.size >= IMAGE_COUNT) return
            warming = true
            currentGeneration = generation
        }
        LogDropLogger.logInfo(TAG, "Card artwork cache warming up")
        executor.execute { fill(currentGeneration) }
    }

    fun clear() {
        synchronized(lock) {
            generation += 1
            warming = false
            images.clear()
        }
    }

    private fun fill(expected: Int) {
        val stripePaint = Paint().apply { color = Color.argb(64, 255, 255, 255) }
        while (true) {
            val index = synchronized(lock) {
                if (generation != expected || images.size >= IMAGE_COUNT) null else images.size
            } ?: break

            val bitmap = try {
                Bitmap.createBitmap(IMAGE_SIDE, IMAGE_SIDE, Bitmap.Config.ARGB_8888)
            } catch (error: OutOfMemoryError) {
                LogDropLogger.logWarning(TAG, "Card artwork cache stopped at $index images: ${error.message}")
                break
            }
            val canvas = Canvas(bitmap)
            val hue = index.toFloat() / IMAGE_COUNT * 360f
            canvas.drawColor(Color.HSVToColor(floatArrayOf(hue, 0.6f, 0.8f)))
            var stripe = 0f
            while (stripe < IMAGE_SIDE) {
                canvas.drawRect(stripe, 0f, stripe + 24f, IMAGE_SIDE.toFloat(), stripePaint)
                stripe += 64f
            }

            synchronized(lock) {
                if (generation == expected) images.add(bitmap) else bitmap.recycle()
            }
        }
        synchronized(lock) {
            if (generation == expected) warming = false
        }
    }
}
