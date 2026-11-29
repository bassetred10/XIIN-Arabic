package com.xiin.arabic

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.graphics.drawable.GradientDrawable
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    private lateinit var statusText: TextView
    private lateinit var modelText: TextView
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
            setPadding(dp(22), dp(28), dp(22), dp(26))
            setBackgroundColor(0xFF101116.toInt())
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val scroll = ScrollView(this).apply { addView(root) }

        root.addView(TextView(this).apply {
            text = "XIIN  /  ARABIC"
            textSize = 13f
            letterSpacing = 0.2f
            setTextColor(0xFF9BA6FF.toInt())
        })

        root.addView(TextView(this).apply {
            text = "ديسكورد بالعربية."
            textSize = 30f
            setTextColor(0xFFF5F5F7.toInt())
            setPadding(0, dp(13), 0, dp(7))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })

        root.addView(TextView(this).apply {
            text = "ترجمة النصوص الإنجليزية الظاهرة داخل Discord إلى العربية، مع إبقاء الأزرار الأصلية قابلة للاستخدام."
            textSize = 15f
            setTextColor(0xFFB9BBC6.toInt())
            setLineSpacing(dp(4).toFloat(), 1f)
        })

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = rounded(0xFF20232D.toInt(), dp(18))
        }
        root.addView(panel, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(28)
        })

        panel.addView(TextView(this).apply {
            text = "حالة الترجمة"
            textSize = 18f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(0xFFF4F4F6.toInt())
        })

        statusText = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFFD4D5DE.toInt())
            setPadding(0, dp(13), 0, dp(8))
            setLineSpacing(dp(3).toFloat(), 1f)
        }
        panel.addView(statusText)

        modelText = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFFAEB4CC.toInt())
            setPadding(0, dp(3), 0, dp(16))
            setLineSpacing(dp(3).toFloat(), 1f)
        }
        panel.addView(modelText)

        toggleButton = makeButton("تفعيل الترجمة")
        panel.addView(toggleButton, matchWidth())
        toggleButton.setOnClickListener { beginActivation() }

        val offButton = makeButton("إيقاف الترجمة", secondary = true)
        panel.addView(offButton, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(10)
        })
        offButton.setOnClickListener {
            prefs.edit().putBoolean(KEY_ENABLED, false).apply()
            refreshStatus()
        }

        root.addView(TextView(this).apply {
            text = "طريقة التفعيل\n\n١. اضغط «تفعيل الترجمة».\n٢. إذا ظهر حظر أندرويد، افتح معلومات التطبيق ثم القائمة ⋮ واختر «السماح بالإعدادات المحظورة».\n٣. ارجع وافتح إعدادات إمكانية الوصول وفعّل «ترجمة ديسكورد — XIIN Arabic» بنفسك.\n٤. افتح Discord وانتظر تجهيز نموذج الترجمة.\n\nملاحظة: أول تنزيل يحتاج الإنترنت وقد يستهلك بيانات الهاتف. لا يلزم تثبيت Rust؛ جزء Android وخدمة إمكانية الوصول مبنيان بـKotlin ليتعاملا مباشرة مع واجهات Android."
            textSize = 14f
            setTextColor(0xFFD0D1D8.toInt())
            setLineSpacing(dp(5).toFloat(), 1f)
            setPadding(0, dp(24), 0, 0)
        })

        root.addView(TextView(this).apply {
            text = "الخصوصية: الخدمة مقيّدة بحزمة Discord فقط. تُلتقط الشاشة محلياً للتعرّف البصري، وتتم الترجمة على الجهاز بعد تنزيل نموذج ML Kit. لا يطلب التطبيق كلمة مرور Discord أو رمز الحساب، ولا يرسل نص الشاشة إلى خادم ترجمة. صلاحية إمكانية الوصول حساسة؛ فعّلها فقط بعد مراجعة المصدر والثقة به."
            textSize = 12f
            setTextColor(0xFF9295A2.toInt())
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(0, dp(22), 0, 0)
        })

        setContentView(scroll)
        refreshStatus()
    }

    private fun beginActivation() {
        prefs.edit().putBoolean(KEY_ENABLED, true).apply()

        if (isServiceEnabled()) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }

        if (Build.VERSION.SDK_INT >= 33) {
            AlertDialog.Builder(this)
                .setTitle("خطوة حماية من أندرويد")
                .setMessage(
                    "قد يمنع أندرويد تفعيل إمكانية الوصول للتطبيقات المثبّتة من ملف APK. " +
                        "إذا راجعت مصدر التطبيق وتثق به، افتح معلومات التطبيق، ثم اضغط ⋮ واختر " +
                        "«السماح بالإعدادات المحظورة». بعد ذلك ارجع وافتح إعدادات إمكانية الوصول وفعّل الخدمة."
                )
                .setPositiveButton("معلومات التطبيق") { _, _ ->
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + packageName)
                    )
                    startActivity(intent)
                }
                .setNeutralButton("إعدادات إمكانية الوصول") { _, _ ->
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                .setNegativeButton("لاحقاً", null)
                .show()
        } else {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        refreshStatus()
    }

    private fun refreshStatus() {
        val enabledByUser = prefs.getBoolean(KEY_ENABLED, false)
        val serviceEnabled = isServiceEnabled()

        statusText.text = when {
            !enabledByUser -> "متوقفة — اضغط تفعيل الترجمة للبدء."
            !serviceEnabled -> "بانتظار موافقتك على خدمة إمكانية الوصول من إعدادات الهاتف."
            else -> "الخدمة مفعّلة، وتعمل داخل Discord فقط."
        }

        val modelStatus = prefs.getString(KEY_MODEL_STATUS, null)
        modelText.text = if (serviceEnabled) {
            modelStatus ?: "جارٍ تجهيز نموذج الترجمة..."
        } else {
            "نموذج الترجمة سيبدأ تنزيله بعد تفعيل الخدمة."
        }

        toggleButton.text = when {
            serviceEnabled -> "إعدادات إمكانية الوصول"
            enabledByUser -> "متابعة التفعيل"
            else -> "تفعيل الترجمة"
        }
    }

    private fun isServiceEnabled(): Boolean {
        val manager = getSystemService(ACCESSIBILITY_SERVICE) as AccessibilityManager
        val expected = ComponentName(this, DiscordTranslationService::class.java)
        return manager.getEnabledAccessibilityServiceList(
            android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK
        ).any { info ->
            val serviceInfo = info.resolveInfo.serviceInfo
            ComponentName(serviceInfo.packageName, serviceInfo.name) == expected
        }
    }

    private fun makeButton(label: String, secondary: Boolean = false) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 15f
        minHeight = dp(54)
        setTextColor(0xFFFFFFFF.toInt())
        background = rounded(
            if (secondary) 0xFF343743.toInt() else 0xFF5D6BF2.toInt(),
            dp(13)
        )
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun matchWidth() = LinearLayout.LayoutParams(-1, -2)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val PREFS = "xiin_arabic_prefs"
        const val KEY_ENABLED = "translation_enabled"
        const val KEY_MODEL_STATUS = "translation_model_status"
    }
}
