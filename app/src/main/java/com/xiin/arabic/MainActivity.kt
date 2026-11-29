package com.xiin.arabic

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    private lateinit var statusText: TextView
    private lateinit var toggleButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    override fun onResume() {
        super.onResume()
        if (::statusText.isInitialized) refreshStatus()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(28), dp(24), dp(24))
            setBackgroundColor(0xFF111216.toInt())
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val scroll = ScrollView(this).apply { addView(root) }

        root.addView(TextView(this).apply {
            text = "XIIN  /  ARABIC"
            textSize = 12f
            letterSpacing = 0.18f
            setTextColor(0xFF9AA4FF.toInt())
        })
        root.addView(TextView(this).apply {
            text = "خلّي ديسكورد بالعربية."
            textSize = 27f
            setTextColor(0xFFF4F4F6.toInt())
            setPadding(0, dp(12), 0, dp(8))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        root.addView(TextView(this).apply {
            text = "يقرأ XIIN Arabic الكلمات الإنجليزية الظاهرة على شاشة ديسكورد، ثم يعرض ترجمتها العربية فوقها مع إبقاء الأزرار الأصلية قابلة للضغط."
            textSize = 15f
            setTextColor(0xFFB8BAC4.toInt())
            setLineSpacing(dp(4).toFloat(), 1f)
        })

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            setBackgroundColor(0xFF202127.toInt())
        }
        val panelParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(28) }
        root.addView(panel, panelParams)
        panel.addView(TextView(this).apply {
            text = "حالة الأداة"
            textSize = 17f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(0xFFF4F4F6.toInt())
        })
        statusText = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFFB8BAC4.toInt())
            setPadding(0, dp(12), 0, dp(16))
        }
        panel.addView(statusText)

        toggleButton = makeButton("تفعيل الترجمة")
        panel.addView(toggleButton, matchWidth())
        toggleButton.setOnClickListener {
            prefs.edit().putBoolean(KEY_ENABLED, true).apply()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        val offButton = makeButton("إيقاف الترجمة", secondary = true)
        val offParams = matchWidth().apply { topMargin = dp(10) }
        panel.addView(offButton, offParams)
        offButton.setOnClickListener {
            prefs.edit().putBoolean(KEY_ENABLED, false).apply()
            refreshStatus()
        }

        val steps = TextView(this).apply {
            text = "طريقة التشغيل\n\n١. اضغط «تفعيل الترجمة».\n٢. من خدمات إمكانية الوصول، افتح خدمة XIIN Arabic وفعّلها.\n٣. وافق على تشغيل الخدمة.\n٤. افتح ديسكورد؛ ستظهر الترجمات فوق الكلمات الإنجليزية.\n\nملاحظة: أول تشغيل يحتاج تنزيل نموذج الترجمة للإنجليزية والعربية، والأفضل استعمال Wi‑Fi."
            textSize = 14f
            setTextColor(0xFFD0D1D8.toInt())
            setLineSpacing(dp(5).toFloat(), 1f)
            setPadding(0, dp(24), 0, 0)
        }
        root.addView(steps)

        root.addView(TextView(this).apply {
            text = "الخصوصية: لا يطلب التطبيق كلمة مرور ديسكورد أو توكن الحساب. تتم قراءة الشاشة والترجمة داخل الجهاز، ولا تُرسل رسائل الشاشة إلى خادم ترجمة. صلاحية إمكانية الوصول حساسة؛ فعّلها فقط لأنك تثق بهذا التطبيق وتستعمل النسخة التي بنيتها بنفسك."
            textSize = 12f
            setTextColor(0xFF858894.toInt())
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(0, dp(24), 0, 0)
        })
        setContentView(scroll)
        refreshStatus()
    }

    private fun refreshStatus() {
        val enabledByUser = prefs.getBoolean(KEY_ENABLED, false)
        val serviceEnabled = isServiceEnabled()
        statusText.text = when {
            !enabledByUser -> "متوقفة — فعّلها من الزر أعلاه."
            !serviceEnabled -> "بانتظار تفعيل خدمة XIIN Arabic من إعدادات إمكانية الوصول."
            else -> "مفعّلة — افتح ديسكورد لبدء الترجمة."
        }
        toggleButton.text = if (enabledByUser && serviceEnabled) "إعدادات إمكانية الوصول" else "تفعيل الترجمة"
        toggleButton.setOnClickListener {
            prefs.edit().putBoolean(KEY_ENABLED, true).apply()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    private fun isServiceEnabled(): Boolean {
        val manager = getSystemService(ACCESSIBILITY_SERVICE) as AccessibilityManager
        val expected = ComponentName(this, DiscordTranslationService::class.java)
        return manager.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.resolveInfo.serviceInfo.packageName == expected.packageName && it.resolveInfo.serviceInfo.name.endsWith(DiscordTranslationService::class.java.simpleName) }
    }

    private fun makeButton(label: String, secondary: Boolean = false) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 15f
        setTextColor(0xFFFFFFFF.toInt())
        setBackgroundColor(if (secondary) 0xFF353741.toInt() else 0xFF5865F2.toInt())
        minHeight = dp(52)
    }

    private fun matchWidth() = LinearLayout.LayoutParams(-1, -2)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val PREFS = "xiin_arabic_prefs"
        const val KEY_ENABLED = "translation_enabled"
    }
}
