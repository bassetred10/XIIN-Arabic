package com.xiin.arabic

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.hardware.HardwareBuffer
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class DiscordTranslationService : AccessibilityService() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private lateinit var translator: Translator
    private lateinit var windowManager: WindowManager
    private val overlays = mutableListOf<TextView>()
    private val cache = ConcurrentHashMap<String, String>()
    private var modelReady = false
    private var scanRunning = false
    @Volatile private var discordForeground = false
    private var lastScanAt = 0L

    private val scanRunnable = Runnable { captureAndTranslate() }

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.ARABIC)
            .build()
        translator = Translation.getClient(options)
        translator.downloadModelIfNeeded(DownloadConditions.Builder().requireWifi().build())
            .addOnSuccessListener {
                modelReady = true
                requestScan()
            }
            .addOnFailureListener {
                modelReady = false
            }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val eventPackage = event?.packageName?.toString() ?: return
        if (eventPackage == packageName) {
            discordForeground = false
            if (overlays.isNotEmpty()) removeOverlays()
            return
        }
        val enabled = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
            .getBoolean(MainActivity.KEY_ENABLED, false)
        if (!enabled || eventPackage != DISCORD_PACKAGE) {
            discordForeground = false
            if (overlays.isNotEmpty()) removeOverlays()
            return
        }
        discordForeground = true
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> requestScan()
        }
    }

    override fun onInterrupt() {
        removeOverlays()
    }

    private fun requestScan() {
        if (!discordForeground || !modelReady || scanRunning) return
        mainHandler.removeCallbacks(scanRunnable)
        mainHandler.postDelayed(scanRunnable, 650L)
    }

    private fun captureAndTranslate() {
        val enabled = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
            .getBoolean(MainActivity.KEY_ENABLED, false)
        if (!enabled || !discordForeground || !modelReady || scanRunning) return
        val now = System.currentTimeMillis()
        if (now - lastScanAt < 700L) return
        lastScanAt = now
        scanRunning = true
        removeOverlays()

        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : AccessibilityService.TakeScreenshotCallback {
            override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                var bitmap: Bitmap? = null
                var buffer: HardwareBuffer? = null
                try {
                    val screenshotBuffer = screenshot.hardwareBuffer
                        ?: throw IllegalStateException("Screenshot buffer unavailable")
                    buffer = screenshotBuffer
                    bitmap = Bitmap.wrapHardwareBuffer(
                        screenshotBuffer, screenshot.colorSpace ?: ColorSpace.get(ColorSpace.Named.SRGB)
                    )
                        ?.copy(Bitmap.Config.ARGB_8888, false)
                } catch (_: Exception) {
                    bitmap = null
                } finally {
                    buffer?.close()
                }
                val recognizedBitmap = bitmap
                if (recognizedBitmap == null) {
                    scanRunning = false
                    return
                }
                recognizer.process(InputImage.fromBitmap(recognizedBitmap, 0))
                    .addOnSuccessListener { result -> translateBlocks(result.textBlocks.mapNotNull { block ->
                        val text = block.text.trim()
                        val rect = block.boundingBox
                        if (rect == null || !looksEnglish(text) || text.length > 260) null
                        else OverlayItem(Rect(rect), text)
                    }) }
                    .addOnFailureListener { scanRunning = false }
                    .addOnCompleteListener { recognizedBitmap.recycle() }
            }

            override fun onFailure(errorCode: Int) {
                scanRunning = false
            }
        })
    }

    private fun translateBlocks(blocks: List<OverlayItem>) {
        if (blocks.isEmpty()) {
            scanRunning = false
            return
        }
        val candidates = blocks.take(MAX_BLOCKS)
        val translated = java.util.Collections.synchronizedList(mutableListOf<TranslatedItem>())
        val pending = AtomicInteger(candidates.size)

        fun finished() {
            if (pending.decrementAndGet() == 0) {
                mainHandler.post {
                    if (discordForeground) showOverlays(translated.toList()) else removeOverlays()
                    scanRunning = false
                }
            }
        }

        candidates.forEach { item ->
            val cached = cache[item.text]
            if (cached != null) {
                translated.add(TranslatedItem(item.bounds, cached))
                finished()
            } else {
                try {
                    translator.translate(item.text)
                        .addOnSuccessListener { arabic ->
                            cache[item.text] = arabic
                            translated.add(TranslatedItem(item.bounds, arabic))
                            finished()
                        }
                        .addOnFailureListener { finished() }
                } catch (_: Exception) {
                    finished()
                }
            }
        }
    }

    private fun showOverlays(items: List<TranslatedItem>) {
        removeOverlays()
        val screenWidth = resources.displayMetrics.widthPixels
        items.forEach { item ->
            val bounds = item.bounds
            if (bounds.width() < dp(18) || bounds.height() < dp(9)) return@forEach
            val label = TextView(this).apply {
                text = item.text
                textSize = 12f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                textAlignment = TextView.TEXT_ALIGNMENT_CENTER
                textDirection = TextView.TEXT_DIRECTION_RTL
                includeFontPadding = true
                setPadding(dp(6), dp(2), dp(6), dp(2))
                background = GradientDrawable().apply {
                    setColor(0xF022242B.toInt())
                    cornerRadius = dp(5).toFloat()
                    setStroke(dp(1), 0xFF6875F5.toInt())
                }
                elevation = dp(3).toFloat()
            }
            val x = bounds.left.coerceAtLeast(0).coerceAtMost(screenWidth - dp(40))
            val y = bounds.top.coerceAtLeast(0)
            val width = (bounds.width() + dp(12)).coerceAtLeast(dp(46))
                .coerceAtMost((screenWidth - x).coerceAtLeast(dp(40)))
            val params = WindowManager.LayoutParams(
                width,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.LEFT
                this.x = x
                this.y = y
            }
            try {
                windowManager.addView(label, params)
                overlays.add(label)
            } catch (_: Exception) {
                // An overlay may be rejected while Android is changing windows.
            }
        }
    }

    private fun removeOverlays() {
        overlays.toList().forEach { view ->
            try { windowManager.removeView(view) } catch (_: Exception) { }
        }
        overlays.clear()
    }

    private fun looksEnglish(text: String): Boolean {
        if (text.length < 2) return false
        val letters = text.count { it.isLetter() }
        if (letters < 2) return false
        val latin = text.count { it in 'A'..'Z' || it in 'a'..'z' }
        return latin.toFloat() / letters.toFloat() >= 0.65f
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        if (::windowManager.isInitialized) removeOverlays()
        if (::translator.isInitialized) translator.close()
        recognizer.close()
        super.onDestroy()
    }

    private data class OverlayItem(val bounds: Rect, val text: String)
    private data class TranslatedItem(val bounds: Rect, val text: String)

    companion object {
        private const val DISCORD_PACKAGE = "com.discord"
        private const val MAX_BLOCKS = 24
    }
}
