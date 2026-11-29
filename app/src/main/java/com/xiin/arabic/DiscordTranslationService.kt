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
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import android.text.TextUtils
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
    private var modelDownloadInProgress = false
    private var lastModelAttemptAt = 0L
    private var scanRunning = false
    @Volatile private var discordForeground = false
    private var lastScanAt = 0L

    private val scanRunnable = Runnable { captureAndTranslate() }

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
            .edit()
            .putBoolean(MainActivity.KEY_ENABLED, true)
            .apply()

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.ARABIC)
            .build()
        translator = Translation.getClient(options)
        ensureTranslationModel()
    }

    /*
     * Do not require Wi-Fi here. The previous build used requireWifi(), which
     * left the model permanently unavailable for users on mobile data.
     * The UI tells the user that the first download can use mobile data.
     */
    private fun ensureTranslationModel() {
        if (!::translator.isInitialized || modelReady || modelDownloadInProgress) return

        val now = System.currentTimeMillis()
        if (now - lastModelAttemptAt < MODEL_RETRY_DELAY_MS) return
        lastModelAttemptAt = now
        modelDownloadInProgress = true
        updateModelStatus("جارٍ تنزيل نموذج الإنجليزية والعربية. أبقِ الإنترنت متصلاً؛ قد تُستهلك بيانات الهاتف.")

        translator.downloadModelIfNeeded(DownloadConditions.Builder().build())
            .addOnSuccessListener {
                modelDownloadInProgress = false
                modelReady = true
                updateModelStatus("نموذج الترجمة جاهز. افتح Discord لبدء الترجمة.")
                if (discordForeground) requestScan()
            }
            .addOnFailureListener { error ->
                modelDownloadInProgress = false
                modelReady = false
                val reason = error.localizedMessage?.take(110)
                    ?: "تحقق من اتصال الإنترنت ثم أعد فتح Discord."
                updateModelStatus("تعذّر تنزيل نموذج الترجمة: " + reason)
            }
    }

    private fun updateModelStatus(message: String) {
        getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
            .edit()
            .putString(MainActivity.KEY_MODEL_STATUS, message)
            .apply()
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

        if (!enabled) {
            discordForeground = false
            if (overlays.isNotEmpty()) removeOverlays()
            return
        }

        if (eventPackage != DISCORD_PACKAGE) {
            discordForeground = false
            if (overlays.isNotEmpty()) removeOverlays()
            return
        }

        discordForeground = true
        if (!modelReady) {
            ensureTranslationModel()
            return
        }

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> requestScan()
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

        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            mainExecutor,
            object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                    var bitmap: Bitmap? = null
                    var buffer: HardwareBuffer? = null
                    try {
                        val screenshotBuffer = screenshot.hardwareBuffer
                            ?: throw IllegalStateException("Screenshot buffer unavailable")
                        buffer = screenshotBuffer
                        bitmap = Bitmap.wrapHardwareBuffer(
                            screenshotBuffer,
                            screenshot.colorSpace ?: ColorSpace.get(ColorSpace.Named.SRGB)
                        )?.copy(Bitmap.Config.ARGB_8888, false)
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
                        .addOnSuccessListener { result ->
                            translateBlocks(result.textBlocks.mapNotNull { block ->
                                val text = block.text.trim()
                                val rect = block.boundingBox
                                if (rect == null || !looksEnglish(text) || text.length > 260) null
                                else OverlayItem(Rect(rect), text)
                            })
                        }
                        .addOnFailureListener { scanRunning = false }
                        .addOnCompleteListener { recognizedBitmap.recycle() }
                }

                override fun onFailure(errorCode: Int) {
                    scanRunning = false
                }
            }
        )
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

            val maxWidth = (screenWidth * 0.72f).toInt().coerceAtLeast(dp(80))
            val label = TextView(this).apply {
                text = item.text
                textSize = 13f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                textAlignment = TextView.TEXT_ALIGNMENT_CENTER
                textDirection = TextView.TEXT_DIRECTION_RTL
                includeFontPadding = true
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(7), dp(3), dp(7), dp(3))
                this.maxWidth = maxWidth
                background = GradientDrawable().apply {
                    setColor(0xF01D2230.toInt())
                    cornerRadius = dp(7).toFloat()
                    setStroke(dp(1), 0xFF7885FF.toInt())
                }
                elevation = dp(3).toFloat()
            }

            label.measure(
                View.MeasureSpec.makeMeasureSpec(maxWidth, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            val width = label.measuredWidth.coerceAtLeast(dp(58)).coerceAtMost(maxWidth)
            val x = (bounds.centerX() - width / 2).coerceIn(0, (screenWidth - width).coerceAtLeast(0))
            val y = bounds.top.coerceAtLeast(0)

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
                // Ignore a window transition while Discord is changing screens.
            }
        }
    }

    private fun removeOverlays() {
        if (!::windowManager.isInitialized) return
        overlays.toList().forEach { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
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

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        removeOverlays()
        if (::translator.isInitialized) translator.close()
        recognizer.close()
        super.onDestroy()
    }

    private data class OverlayItem(val bounds: Rect, val text: String)
    private data class TranslatedItem(val bounds: Rect, val text: String)

    companion object {
        private const val DISCORD_PACKAGE = "com.discord"
        private const val MAX_BLOCKS = 24
        private const val MODEL_RETRY_DELAY_MS = 30_000L
    }
}
