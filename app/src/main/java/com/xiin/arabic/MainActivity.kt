package com.athar.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var page: LinearLayout
    private lateinit var navigation: LinearLayout

    private var currentTab = 0
    private var prayerData: PrayerData? = null
    private var prayerLoading = false
    private var surahs = mutableListOf<SurahInfo>()
    private var loadingSurahs = false
    private var hasAttemptedSurahs = false
    private var selectedSurah = 0
    private var surahJson: JSONObject? = null
    private var loadingSelectedSurah = false
    private var quranPlayer: MediaPlayer? = null

    private val dhikrItems = listOf(
        DhikrItem(
            "سيّد الاستغفار",
            "اللَّهُمَّ أَنْتَ رَبِّي لَا إِلَهَ إِلَّا أَنْتَ، خَلَقْتَنِي وَأَنَا عَبْدُكَ، وَأَنَا عَلَى عَهْدِكَ وَوَعْدِكَ مَا اسْتَطَعْتُ، أَعُوذُ بِكَ مِنْ شَرِّ مَا صَنَعْتُ، أَبُوءُ لَكَ بِنِعْمَتِكَ عَلَيَّ، وَأَبُوءُ بِذَنْبِي، فَاغْفِرْ لِي؛ فَإِنَّهُ لَا يَغْفِرُ الذُّنُوبَ إِلَّا أَنْتَ.",
            1,
            "صحيح البخاري • 6306"
        ),
        DhikrItem("سبحان الله وبحمده", "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ", 100, "صحيح البخاري • 6405"),
        DhikrItem(
            "كلمة التوحيد",
            "لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ، وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ",
            100,
            "صحيح البخاري • 3293، وصحيح مسلم • 2691"
        ),
        DhikrItem("الاستغفار", "أَسْتَغْفِرُ اللَّهَ وَأَتُوبُ إِلَيْهِ", 100, "صحيح مسلم • 2702"),
        DhikrItem("كنز من كنوز الجنة", "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ", 0, "صحيح البخاري • 6384، وصحيح مسلم • 2704"),
        DhikrItem(
            "دعاء بعد الصلاة",
            "اللَّهُمَّ أَعِنِّي عَلَى ذِكْرِكَ وَشُكْرِكَ وَحُسْنِ عِبَادَتِكَ",
            1,
            "سنن أبي داود • 1522"
        ),
        DhikrItem(
            "كلمات يحبها الله",
            "سُبْحَانَ اللَّهِ، وَالْحَمْدُ لِلَّهِ، وَلَا إِلَهَ إِلَّا اللَّهُ، وَاللَّهُ أَكْبَرُ",
            0,
            "صحيح مسلم • 2137"
        ),
        DhikrItem(
            "ذكر الصباح",
            "اللَّهُمَّ بِكَ أَصْبَحْنَا، وَبِكَ أَمْسَيْنَا، وَبِكَ نَحْيَا، وَبِكَ نَمُوتُ، وَإِلَيْكَ الْمَصِيرُ",
            1,
            "سنن أبي داود • 5068، جامع الترمذي • 3391"
        ),
        DhikrItem(
            "ذكر المساء",
            "اللَّهُمَّ بِكَ أَمْسَيْنَا، وَبِكَ أَصْبَحْنَا، وَبِكَ نَحْيَا، وَبِكَ نَمُوتُ، وَإِلَيْكَ النُّشُورُ",
            1,
            "سنن أبي داود • 5068، جامع الترمذي • 3391"
        ),
        DhikrItem(
            "ذكر الصباح والمساء",
            "أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ، وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ. رَبِّ أَسْأَلُكَ خَيْرَ مَا فِي هَذَا الْيَوْمِ وَخَيْرَ مَا بَعْدَهُ، وَأَعُوذُ بِكَ مِنْ شَرِّ مَا فِي هَذَا الْيَوْمِ وَشَرِّ مَا بَعْدَهُ، رَبِّ أَعُوذُ بِكَ مِنَ الْكَسَلِ وَسُوءِ الْكِبَرِ، رَبِّ أَعُوذُ بِكَ مِنْ عَذَابٍ فِي النَّارِ وَعَذَابٍ فِي الْقَبْرِ.",
            1,
            "صحيح مسلم • 2723، سنن أبي داود • 5071"
        ),
        DhikrItem(
            "دعاء العافية",
            "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْعَافِيَةَ فِي الدُّنْيَا وَالْآخِرَةِ، اللَّهُمَّ إِنِّي أَسْأَلُكَ الْعَفْوَ وَالْعَافِيَةَ فِي دِينِي وَدُنْيَايَ وَأَهْلِي وَمَالِي، اللَّهُمَّ اسْتُرْ عَوْرَاتِي، وَآمِنْ رَوْعَاتِي، اللَّهُمَّ احْفَظْنِي مِنْ بَيْنِ يَدَيَّ وَمِنْ خَلْفِي، وَعَنْ يَمِينِي وَعَنْ شِمَالِي، وَمِنْ فَوْقِي، وَأَعُوذُ بِعَظَمَتِكَ أَنْ أُغْتَالَ مِنْ تَحْتِي.",
            1,
            "سنن أبي داود • 5074، سنن ابن ماجه • 3871"
        ),
        DhikrItem(
            "ذكر الحفظ",
            "بِسْمِ اللَّهِ الَّذِي لَا يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ، وَهُوَ السَّمِيعُ الْعَلِيمُ",
            3,
            "سنن أبي داود • 5088، جامع الترمذي • 3388"
        ),
        DhikrItem(
            "الاستعاذة من الشر",
            "أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ",
            3,
            "صحيح مسلم • 2709، جامع الترمذي • 3604"
        ),
        DhikrItem(
            "دعاء أبي بكر",
            "اللَّهُمَّ عَالِمَ الْغَيْبِ وَالشَّهَادَةِ، فَاطِرَ السَّمَاوَاتِ وَالْأَرْضِ، رَبَّ كُلِّ شَيْءٍ وَمَلِيكَهُ، أَشْهَدُ أَنْ لَا إِلَهَ إِلَّا أَنْتَ، أَعُوذُ بِكَ مِنْ شَرِّ نَفْسِي، وَمِنْ شَرِّ الشَّيْطَانِ وَشِرْكِهِ",
            1,
            "سنن أبي داود • 5067، جامع الترمذي • 3392"
        ),
        DhikrItem(
            "ذكر المساء",
            "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ، وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ. رَبِّ أَسْأَلُكَ خَيْرَ مَا فِي هَذِهِ اللَّيْلَةِ وَخَيْرَ مَا بَعْدَهَا، وَأَعُوذُ بِكَ مِنْ شَرِّ مَا فِي هَذِهِ اللَّيْلَةِ وَشَرِّ مَا بَعْدَهَا، رَبِّ أَعُوذُ بِكَ مِنَ الْكَسَلِ وَسُوءِ الْكِبَرِ، رَبِّ أَعُوذُ بِكَ مِنْ عَذَابٍ فِي النَّارِ وَعَذَابٍ فِي الْقَبْرِ.",
            1,
            "صحيح مسلم • 2723، سنن أبي داود • 5071"
        ),
        DhikrItem(
            "سورة الإخلاص",
            "قُلْ هُوَ اللَّهُ أَحَدٌ، اللَّهُ الصَّمَدُ، لَمْ يَلِدْ وَلَمْ يُولَدْ، وَلَمْ يَكُنْ لَهُ كُفُوًا أَحَدٌ",
            3,
            "سنن أبي داود • 5082، جامع الترمذي • 3575"
        ),
        DhikrItem(
            "سورة الفلق",
            "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ، مِنْ شَرِّ مَا خَلَقَ، وَمِنْ شَرِّ غَاسِقٍ إِذَا وَقَبَ، وَمِنْ شَرِّ النَّفَّاثَاتِ فِي الْعُقَدِ، وَمِنْ شَرِّ حَاسِدٍ إِذَا حَسَدَ",
            3,
            "سنن أبي داود • 5082، جامع الترمذي • 3575"
        ),
        DhikrItem(
            "سورة الناس",
            "قُلْ أَعُوذُ بِرَبِّ النَّاسِ، مَلِكِ النَّاسِ، إِلَهِ النَّاسِ، مِنْ شَرِّ الْوَسْوَاسِ الْخَنَّاسِ، الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ، مِنَ الْجِنَّةِ وَالنَّاسِ",
            3,
            "سنن أبي داود • 5082، جامع الترمذي • 3575"
        ),
        DhikrItem(
            "دعاء الرضا",
            "رَضِيتُ بِاللَّهِ رَبًّا، وَبِالْإِسْلَامِ دِينًا، وَبِمُحَمَّدٍ ﷺ نَبِيًّا",
            3,
            "سنن أبي داود • 5072، جامع الترمذي • 3389"
        ),
        DhikrItem(
            "ذكر عظيم",
            "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، عَدَدَ خَلْقِهِ، وَرِضَا نَفْسِهِ، وَزِنَةَ عَرْشِهِ، وَمِدَادَ كَلِمَاتِهِ",
            3,
            "صحيح مسلم • 2726"
        ) 
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = BG
        window.navigationBarColor = BG
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        prayerData = PrayerData.fromJson(prefs.getString(KEY_PRAYER_CACHE, null))
        buildLayout()
        renderTab()
        refreshPrayerTimes()
    }

    override fun onResume() {
        super.onResume()
        val notificationsAllowed = Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (notificationsAllowed) {
            if (prefs.getBoolean(KEY_NOTIFICATIONS, false)) {
                prayerData?.let { PrayerScheduler.schedule(this, it) }
            }
            if (prefs.getBoolean(KEY_SALAWAT_REMINDER, false)) {
                SalawatReminderScheduler.schedule(this)
            }
        }
    }

    override fun onDestroy() {
        try { quranPlayer?.release() } catch (_: Exception) {}
        quranPlayer = null
        executor.shutdownNow()
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS) {
            val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            if (granted) {
                if (prefs.getBoolean(KEY_NOTIFICATIONS, false)) askForExactAlarm()
                if (prefs.getBoolean(KEY_SALAWAT_REMINDER, false)) {
                    SalawatReminderScheduler.schedule(this)
                }
                renderTab()
            } else {
                prefs.edit()
                    .putBoolean(KEY_NOTIFICATIONS, false)
                    .putBoolean(KEY_SALAWAT_REMINDER, false)
                    .apply()
                PrayerScheduler.cancel(this)
                SalawatReminderScheduler.cancel(this)
                Toast.makeText(this, "لم يتم تفعيل الإشعارات", Toast.LENGTH_LONG).show()
                renderTab()
            }
        }
    }

    private fun buildLayout() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(0, dp(8), 0, dp(14))
        }
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(19), dp(15), dp(19), dp(20))
        }
        scroll.addView(page, ViewGroup.LayoutParams(-1, -2))
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        navigation = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(9), dp(8), dp(9), dp(8))
            setBackgroundColor(0xFF10271F.toInt())
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        root.addView(navigation, LinearLayout.LayoutParams(-1, dp(70)))
        setContentView(root)
        renderNavigation()
    }

    private fun renderNavigation() {
        navigation.removeAllViews()
        val labels = listOf("الرئيسية", "القرآن", "الأذكار", "المزيد")
        val symbols = listOf("⌂", "۞", "✧", "⋯")
        labels.forEachIndexed { index, label ->
            val selected = currentTab == index
            val item = TextView(this).apply {
                text = symbols[index] + "\n" + label
                textSize = if (selected) 11.5f else 10.5f
                gravity = Gravity.CENTER
                setTextColor(if (selected) ACCENT else MUTED)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(3), dp(5), dp(3), dp(5))
                background = if (selected) rounded(0xFF254438.toInt(), dp(13)) else transparent()
                setOnClickListener {
                    currentTab = index
                    if (index != 1) {
                        selectedSurah = 0
                        surahJson = null
                    }
                    renderTab()
                }
            }
            navigation.addView(item, LinearLayout.LayoutParams(0, -1, 1f).apply {
                leftMargin = dp(3)
                rightMargin = dp(3)
            })
        }
    }

    private fun renderTab() {
        if (!::page.isInitialized) return
        page.removeAllViews()
        renderNavigation()
        when (currentTab) {
            0 -> renderHome()
            1 -> renderQuran()
            2 -> renderAzkar()
            else -> renderSettings()
        }
    }

    private fun renderHome() {
        addText(page, "أثر", 31f, TEXT, true)
        addText(page, "مساحتك اليومية للقرآن والذكر والصلاة", 13f, MUTED, bottom = 18)
        addText(page, SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar", "DZ")).format(Date()), 12f, MUTED, bottom = 12)

        val welcome = card(page)
        addText(welcome, "وَاذْكُرْ رَبَّكَ إِذَا نَسِيتَ", 23f, ACCENT, true, center = true, bottom = 8)
        addText(welcome, "اجعل لروحك ورداً من النور كل يوم.", 13f, MUTED, center = true)

        val prayerCard = card(page)
        addText(prayerCard, "مواقيت الصلاة", 18f, TEXT, true, bottom = 4)
        val city = prayerData?.city ?: prefs.getString(KEY_CITY, "Blida") ?: "Blida"
        addText(prayerCard, "المدينة: " + city + " • الجزائر", 12f, MUTED, bottom = 11)
        if (prayerData == null) {
            addText(prayerCard, if (prayerLoading) "جارٍ جلب المواقيت..." else "اتصل بالإنترنت لتحميل مواقيت اليوم.", 14f, MUTED, bottom = 8)
        } else {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            prayerData?.prayers?.forEach { prayer ->
                val cell = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(3), dp(10), dp(3), dp(10))
                    background = rounded(0xFF213D32.toInt(), dp(12))
                }
                addText(cell, prayer.name, 11f, MUTED, center = true, bottom = 5)
                addText(cell, prayer.time, 13f, TEXT, true, center = true)
                row.addView(cell, LinearLayout.LayoutParams(0, dp(68), 1f).apply {
                    leftMargin = dp(2)
                    rightMargin = dp(2)
                })
            }
            prayerCard.addView(row, LinearLayout.LayoutParams(-1, -2))
            val next = nextPrayerInfo(prayerData!!)
            addText(prayerCard, "الصلاة القادمة: " + next.first + " • بعد " + next.second, 13f, ACCENT, true, top = 12)
        }
        addButton(prayerCard, "تحديث المواقيت", secondary = true) { refreshPrayerTimes() }
        addButton(prayerCard, "تغيير المدينة", secondary = true) { showCityDialog() }

        val salawat = card(page)
        addText(salawat, "الصلاة على النبي ﷺ", 18f, TEXT, true, bottom = 6)
        addText(
            salawat,
            "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ وَعَلَى آلِ مُحَمَّدٍ، كَمَا صَلَّيْتَ عَلَى إِبْرَاهِيمَ وَعَلَى آلِ إِبْرَاهِيمَ، إِنَّكَ حَمِيدٌ مَجِيدٌ.",
            19f, CREAM, center = true, bottom = 8
        )
        addText(salawat, "عدد صلواتك اليوم: " + getCount("salawat"), 13f, ACCENT, true, center = true, bottom = 7)
        addButton(salawat, "صلِّ على النبي ﷺ") {
            incrementCount("salawat")
            renderTab()
        }

        val shortcuts = card(page)
        addText(shortcuts, "وردك اليوم", 18f, TEXT, true, bottom = 5)
        addText(shortcuts, "قرآن تتلوه، وذكر يطمئن قلبك، وخطوة ثابتة كل يوم.", 13f, MUTED, bottom = 10)
        val lastSurah = prefs.getInt(KEY_LAST_SURAH, 0)
        if (lastSurah in 1..114) {
            addButton(shortcuts, "متابعة آخر قراءة • السورة رقم " + lastSurah, secondary = true) {
                currentTab = 1
                openSurah(lastSurah)
            }
        }
        addButton(shortcuts, "افتح القرآن") {
            currentTab = 1
            renderTab()
        }
        addButton(shortcuts, "افتح الأذكار", secondary = true) {
            currentTab = 2
            renderTab()
        }
        addText(page, "أثر • رفيق يومك إلى الطاعة", 11f, MUTED, center = true, top = 4)
    }

    private fun nextPrayerInfo(data: PrayerData): Pair<String, String> {
        val now = LocalTime.now()
        val next = data.prayers.firstOrNull {
            runCatching { LocalTime.parse(it.time).isAfter(now) }.getOrDefault(false)
        } ?: data.prayers.firstOrNull()
        if (next == null) return "—" to "—"
        val prayerTime = runCatching { LocalTime.parse(next.time) }.getOrNull() ?: return next.name to next.time
        var duration = Duration.between(now, prayerTime)
        if (duration.isNegative) duration = duration.plusDays(1)
        val hours = duration.toHours()
        val minutes = duration.toMinutes() % 60
        return next.name to (hours.toString() + "س " + minutes + "د")
    }

    private fun renderQuran() {
        if (selectedSurah != 0 && surahJson != null) {
            renderSelectedSurah(surahJson!!)
            return
        }
        addText(page, "القرآن الكريم", 26f, TEXT, true, bottom = 5)
        addText(page, "اقرأ بتدبّر، واستمع إلى التلاوة بصوت مشاري العفاسي.", 13f, MUTED, bottom = 15)
        if (loadingSelectedSurah) {
            addText(page, "جارٍ فتح السورة...", 15f, ACCENT, center = true, top = 20)
            return
        }
        if (loadingSurahs) {
            addText(page, "جارٍ تحميل فهرس السور...", 15f, ACCENT, center = true, top = 20)
            return
        }
        if (surahs.isEmpty()) {
            addText(page, "قائمة السور تحتاج إلى اتصال بالإنترنت في أول استخدام.", 14f, MUTED, bottom = 12)
            addButton(page, "إعادة المحاولة") { loadSurahs() }
            if (!hasAttemptedSurahs) loadSurahs()
            return
        }

        val search = EditText(this).apply {
            hint = "ابحث عن سورة..."
            textSize = 14f
            setTextColor(TEXT)
            setHintTextColor(MUTED)
            isSingleLine = true
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = rounded(0xFF1B332A.toInt(), dp(12))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        page.addView(search, LinearLayout.LayoutParams(-1, dp(48)).apply { bottomMargin = dp(13) })

        val listHolder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(listHolder, LinearLayout.LayoutParams(-1, -2))
        fun populate(query: String) {
            listHolder.removeAllViews()
            val filtered = surahs.filter {
                query.isBlank() || it.name.contains(query.trim(), true) ||
                    it.englishName.contains(query.trim(), true) || it.number.toString() == query.trim()
            }
            filtered.forEach { surah ->
                val row = card(listHolder, compact = true)
                val line = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                }
                val number = TextView(this).apply {
                    text = surah.number.toString()
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setTextColor(ACCENT)
                    background = rounded(0xFF29483B.toInt(), dp(20))
                }
                line.addView(number, LinearLayout.LayoutParams(dp(38), dp(38)))
                val title = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(10), 0, dp(10), 0)
                }
                addText(title, surah.name, 17f, TEXT, true, bottom = 2)
                addText(title, surah.englishName + " • " + surah.ayahCount + " آية", 11f, MUTED)
                line.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
                addText(line, if (surah.revelationType == "Meccan") "مكية" else "مدنية", 11f, MUTED)
                row.addView(line, LinearLayout.LayoutParams(-1, -2))
                row.setOnClickListener { openSurah(surah.number) }
            }
            if (filtered.isEmpty()) addText(listHolder, "لم نعثر على سورة بهذا الاسم.", 13f, MUTED, center = true)
        }
        populate("")
        search.addTextChangedListener(SimpleTextWatcher { populate(it) })
        addText(page, "المصدر: AlQuran Cloud • النص العثماني", 11f, MUTED, top = 10)
    }

    private fun loadSurahs() {
        if (loadingSurahs) return
        hasAttemptedSurahs = true
        loadingSurahs = true
        renderTab()
        executor.execute {
            var error: String? = null
            val result = try {
                val cached = readCache("surahs.json")
                val content = cached ?: ApiHttp.get("https://api.alquran.cloud/v1/surah").also {
                    writeCache("surahs.json", it)
                }
                val array = JSONObject(content).getJSONArray("data")
                val parsed = mutableListOf<SurahInfo>()
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    parsed.add(
                        SurahInfo(
                            item.getInt("number"),
                            item.getString("name"),
                            item.optString("englishName"),
                            item.getInt("numberOfAyahs"),
                            item.optString("revelationType")
                        )
                    )
                }
                parsed
            } catch (e: Exception) {
                error = e.localizedMessage ?: "تعذر تحميل قائمة السور"
                mutableListOf()
            }
            runOnUiThread {
                loadingSurahs = false
                if (result.isNotEmpty()) surahs = result
                renderTab()
                if (error != null && surahs.isEmpty()) {
                    Toast.makeText(this, "تعذر تحميل فهرس السور. تحقق من الإنترنت.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun openSurah(number: Int) {
        if (loadingSelectedSurah) return
        prefs.edit().putInt(KEY_LAST_SURAH, number).apply()
        selectedSurah = number
        surahJson = null
        loadingSelectedSurah = true
        renderTab()
        executor.execute {
            var error: String? = null
            val result = try {
                val cached = readCache("surah_" + number + ".json")
                val content = cached ?: ApiHttp.get("https://api.alquran.cloud/v1/surah/" + number + "/quran-uthmani").also {
                    writeCache("surah_" + number + ".json", it)
                }
                JSONObject(content).getJSONObject("data")
            } catch (e: Exception) {
                error = e.localizedMessage ?: "تعذر تحميل السورة"
                null
            }
            runOnUiThread {
                loadingSelectedSurah = false
                surahJson = result
                renderTab()
                if (error != null) Toast.makeText(this, "تعذر تحميل السورة. تحقق من الإنترنت.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun renderSelectedSurah(data: JSONObject) {
        val name = data.optString("name", "السورة")
        addButton(page, "رجوع إلى فهرس السور", secondary = true) {
            selectedSurah = 0
            surahJson = null
            renderTab()
        }
        addText(page, name, 26f, ACCENT, true, center = true, top = 14, bottom = 6)
        addText(page, data.optString("englishName") + " • " + data.optInt("numberOfAyahs") + " آية", 12f, MUTED, center = true, bottom = 15)
        addText(page, "الرسم العثماني", 11f, MUTED, center = true, bottom = 12)
        addButton(page, "استمع إلى السورة كاملة • مشاري العفاسي") {
            playSurah(data.optInt("number"))
        }
        addButton(page, "إيقاف التلاوة", secondary = true) { stopQuranAudio() }
        val ayahs = data.optJSONArray("ayahs") ?: JSONArray()
        for (i in 0 until ayahs.length()) {
            val ayah = ayahs.optJSONObject(i) ?: continue
            val item = card(page, compact = true)
            val verseText = TextView(this).apply {
                text = ayah.optString("text")
                textSize = 23f
                setTextColor(CREAM)
                gravity = Gravity.CENTER
                textDirection = View.TEXT_DIRECTION_RTL
                typeface = Typeface.create("serif", Typeface.NORMAL)
                setLineSpacing(dp(9).toFloat(), 1.1f)
                setPadding(dp(4), dp(8), dp(4), dp(10))
            }
            item.addView(verseText, LinearLayout.LayoutParams(-1, -2))
            val actions = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            addText(actions, "آية " + ayah.optInt("numberInSurah"), 11f, MUTED)
            val play = TextView(this).apply {
                text = "▶ استمع"
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(ACCENT)
                setPadding(dp(12), dp(7), dp(12), dp(7))
                background = rounded(0xFF29483B.toInt(), dp(10))
                setOnClickListener { playAyah(ayah.optInt("number")) }
            }
            actions.addView(play, LinearLayout.LayoutParams(-2, dp(38)).apply { marginStart = dp(8) })
            item.addView(actions, LinearLayout.LayoutParams(-1, -2))
        }
        addText(page, "النص من AlQuran Cloud، ويُعرض كما ورد دون تعديل.", 11f, MUTED, center = true, top = 12)
    }

    private fun playAyah(number: Int) {
        if (number <= 0) return
        try {
            quranPlayer?.release()
            quranPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource("https://cdn.islamic.network/quran/audio/128/ar.alafasy/" + number + ".mp3")
                setOnPreparedListener { player ->
                    player.start()
                    Toast.makeText(this@MainActivity, "تلاوة مشاري العفاسي", Toast.LENGTH_SHORT).show()
                }
                setOnErrorListener { _, _, _ ->
                    Toast.makeText(this@MainActivity, "تعذر تشغيل التلاوة. تحقق من الإنترنت.", Toast.LENGTH_LONG).show()
                    true
                }
                prepareAsync()
            }
        } catch (_: Exception) {
            Toast.makeText(this, "تعذر تشغيل التلاوة.", Toast.LENGTH_LONG).show()
        }
    }

    private fun playSurah(number: Int) {
        if (number !in 1..114) return
        try {
            quranPlayer?.release()
            val player = MediaPlayer()
            quranPlayer = player
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            player.setDataSource(
                "https://cdn.islamic.network/quran/audio-surah/128/ar.alafasy/" + number + ".mp3"
            )
            player.setOnPreparedListener {
                it.start()
                Toast.makeText(this, "تلاوة السورة كاملة • مشاري العفاسي", Toast.LENGTH_SHORT).show()
            }
            player.setOnCompletionListener {
                try { it.release() } catch (_: Exception) {}
                if (quranPlayer === it) quranPlayer = null
            }
            player.setOnErrorListener { _, _, _ ->
                Toast.makeText(this, "تعذر تشغيل السورة. تحقق من الإنترنت.", Toast.LENGTH_LONG).show()
                true
            }
            player.prepareAsync()
        } catch (_: Exception) {
            Toast.makeText(this, "تعذر تشغيل التلاوة.", Toast.LENGTH_LONG).show()
        }
    }

    private fun stopQuranAudio() {
        try { quranPlayer?.stop() } catch (_: Exception) {}
        try { quranPlayer?.release() } catch (_: Exception) {}
        quranPlayer = null
    }

    private fun renderAzkar() {
        addText(page, "الأذكار", 27f, TEXT, true, bottom = 5)
        addText(page, "اجعل لسانك رطباً بذكر الله، وخذ وردك على مهل.", 13f, MUTED, bottom = 15)

        val tasbih = card(page)
        addText(tasbih, "المسبحة الرقمية", 18f, ACCENT, true, bottom = 5)
        addText(tasbih, "عدد تسبيحاتك اليوم: " + getCount("tasbih"), 14f, TEXT, true, center = true, bottom = 8)
        addButton(tasbih, "سبحان الله • اضغط للتسبيح") {
            incrementCount("tasbih")
            renderTab()
        }
        addButton(tasbih, "تصفير العداد", secondary = true) {
            prefs.edit().putInt("tasbih_" + LocalDate.now(), 0).apply()
            renderTab()
        }

        val salawat = card(page)
        addText(salawat, "الصلاة على النبي ﷺ", 18f, ACCENT, true, bottom = 8)
        addText(
            salawat,
            "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ وَعَلَى آلِ مُحَمَّدٍ، كَمَا صَلَّيْتَ عَلَى إِبْرَاهِيمَ وَعَلَى آلِ إِبْرَاهِيمَ، إِنَّكَ حَمِيدٌ مَجِيدٌ. اللَّهُمَّ بَارِكْ عَلَى مُحَمَّدٍ وَعَلَى آلِ مُحَمَّدٍ، كَمَا بَارَكْتَ عَلَى إِبْرَاهِيمَ وَعَلَى آلِ إِبْرَاهِيمَ، إِنَّكَ حَمِيدٌ مَجِيدٌ.",
            19f, CREAM, center = true, bottom = 8
        )
        addText(salawat, "مرات اليوم: " + getCount("salawat"), 13f, MUTED, center = true, bottom = 8)
        addButton(salawat, "صلِّ على النبي ﷺ") {
            incrementCount("salawat")
            renderTab()
        }

        addText(page, "أذكار مأثورة", 19f, TEXT, true, top = 4, bottom = 10)
        dhikrItems.forEachIndexed { index, item ->
            val box = card(page, compact = true)
            addText(box, item.title, 15f, ACCENT, true, bottom = 7)
            addText(box, item.text, 20f, CREAM, center = true, bottom = 9)
            addText(box, item.source, 11f, MUTED, center = true, bottom = 8)
            val count = getCount("dhikr_" + index)
            val label = if (item.target > 0) "كرّر الذكر  •  " + count + " / " + item.target else "كرّر الذكر  •  " + count
            val action = addButton(box, label)
            action.setOnClickListener {
                incrementCount("dhikr_" + index)
                val updated = getCount("dhikr_" + index)
                action.text = if (item.target > 0) "كرّر الذكر  •  " + updated + " / " + item.target else "كرّر الذكر  •  " + updated
                if (item.target > 0 && updated == item.target) {
                    Toast.makeText(this, "أحسنت، اكتمل هذا الورد.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        addText(page, "المراجع مذكورة أسفل كل ذكر لتسهيل الرجوع إليها.", 11f, MUTED, center = true, top = 5)
    }

    private fun renderSettings() {
        addText(page, "الإعدادات", 27f, TEXT, true, bottom = 5)
        addText(page, "رتّب أثر بما يناسب يومك.", 13f, MUTED, bottom = 15)

        val cityCard = card(page)
        addText(cityCard, "المدينة", 17f, TEXT, true, bottom = 5)
        addText(cityCard, (prefs.getString(KEY_CITY, "Blida") ?: "Blida") + " • الجزائر", 14f, ACCENT, bottom = 8)
        addButton(cityCard, "تغيير المدينة") { showCityDialog() }

        val alerts = card(page)
        addText(alerts, "تنبيهات الصلاة والأذان", 17f, TEXT, true, bottom = 5)
        val enabled = prefs.getBoolean(KEY_NOTIFICATIONS, false)
        addText(
            alerts,
            if (enabled) "التنبيهات مفعّلة. ستصلك تنبيهات الصلوات الخمس." else "التنبيهات متوقفة. فعّلها ليعمل تنبيه الصلاة في وقته.",
            13f, MUTED, bottom = 9
        )
        addButton(alerts, if (enabled) "إيقاف تنبيهات الصلاة" else "تفعيل تنبيهات الصلاة") {
            if (enabled) disablePrayerAlerts() else enablePrayerAlerts()
        }
        addText(alerts, "لأفضل دقة، اسمح بالمنبّهات الدقيقة وإظهار الإشعارات من إعدادات Android.", 11f, MUTED, top = 8)

        val salawatReminder = card(page)
        addText(salawatReminder, "تذكير الصلاة على النبي ﷺ", 17f, TEXT, true, bottom = 5)
        val salawatEnabled = prefs.getBoolean(KEY_SALAWAT_REMINDER, false)
        val salawatHour = prefs.getInt(KEY_SALAWAT_HOUR, 10)
        val salawatMinute = prefs.getInt(KEY_SALAWAT_MINUTE, 0)
        val salawatTime = String.format(Locale.US, "%02d:%02d", salawatHour, salawatMinute)
        addText(
            salawatReminder,
            if (salawatEnabled) "التذكير اليومي مفعّل • " + salawatTime
            else "اختر وقتاً يصلك فيه تذكير يومي بالصلاة على النبي ﷺ.",
            13f, MUTED, bottom = 8
        )
        addButton(salawatReminder, if (salawatEnabled) "إيقاف التذكير اليومي" else "تفعيل التذكير اليومي") {
            toggleSalawatReminder()
        }
        addButton(salawatReminder, "اختيار وقت التذكير • " + salawatTime, secondary = true) {
            showSalawatTimePicker()
        }

        val audio = card(page)
        addText(audio, "صوت الأذان", 17f, TEXT, true, bottom = 5)
        addText(audio, "تسجيل أذان من المسجد النبوي بصوت المؤذن ejaz215. يلزم اتصال بالإنترنت لتشغيله.", 13f, MUTED, bottom = 8)
        addButton(audio, "استمع إلى الأذان") { playAdhanTest() }
        addButton(audio, "إيقاف الأذان", secondary = true) { stopAdhan() }

        val sources = card(page)
        addText(sources, "المصادر والخصوصية", 17f, TEXT, true, bottom = 7)
        addText(sources, "القرآن والتلاوة: AlQuran Cloud • النص العثماني، والتلاوة بصوت مشاري العفاسي.", 12f, MUTED, bottom = 7)
        addText(sources, "المواقيت: AlAdhan API • طريقة الحساب الجزائرية (19). قد تختلف المواقيت قليلاً عن إعلان المسجد المحلي.", 12f, MUTED, bottom = 7)
        addText(sources, "الأذان: ejaz215، تسجيل من المسجد النبوي، مرخّص CC BY 3.0. تم الإبقاء على نسبة العمل إلى صاحبه.", 12f, MUTED, bottom = 7)
        addText(sources, "لا يطلب أثر حساباً أو كلمة مرور. لا يطلب الموقع تلقائياً؛ يرسل اسم المدينة الذي تختاره إلى خدمة المواقيت، ويطلب القرآن من مصدره عند فتحه.", 12f, MUTED)
        addText(page, "أثر • الإصدار 1.0.0", 11f, MUTED, center = true, top = 8)
    }

    private fun refreshPrayerTimes() {
        if (prayerLoading) return
        prayerLoading = true
        if (currentTab == 0) renderTab()
        val city = prefs.getString(KEY_CITY, "Blida") ?: "Blida"
        executor.execute {
            var result: PrayerData? = null
            var error: String? = null
            try {
                result = PrayerApi.fetch(city)
                prefs.edit().putString(KEY_PRAYER_CACHE, result!!.toJson()).apply()
            } catch (e: Exception) {
                error = e.localizedMessage ?: "تعذر جلب المواقيت"
            }
            runOnUiThread {
                prayerLoading = false
                if (result != null) {
                    prayerData = result
                    if (prefs.getBoolean(KEY_NOTIFICATIONS, false)) {
                        PrayerScheduler.schedule(this, result!!)
                    }
                }
                if (currentTab == 0) renderTab()
                if (error != null && prayerData == null) {
                    Toast.makeText(this, "تعذر تحميل المواقيت. تحقق من الإنترنت.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showCityDialog() {
        val input = EditText(this).apply {
            setText(prefs.getString(KEY_CITY, "Blida"))
            hint = "مثال: Blida أو Alger"
            setTextColor(TEXT)
            setHintTextColor(MUTED)
            isSingleLine = true
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        AlertDialog.Builder(this)
            .setTitle("اختيار المدينة")
            .setMessage("اكتب اسم المدينة باللاتينية حتى تتعرف عليها خدمة المواقيت.")
            .setView(input)
            .setPositiveButton("حفظ") { _, _ ->
                val city = input.text.toString().trim()
                if (city.isNotBlank()) {
                    prefs.edit().putString(KEY_CITY, city).apply()
                    prayerData = null
                    refreshPrayerTimes()
                    renderTab()
                }
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun toggleSalawatReminder() {
        val enabled = prefs.getBoolean(KEY_SALAWAT_REMINDER, false)
        if (enabled) {
            prefs.edit().putBoolean(KEY_SALAWAT_REMINDER, false).apply()
            SalawatReminderScheduler.cancel(this)
            Toast.makeText(this, "تم إيقاف التذكير اليومي.", Toast.LENGTH_SHORT).show()
        } else {
            prefs.edit().putBoolean(KEY_SALAWAT_REMINDER, true).apply()
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
                return
            }
            SalawatReminderScheduler.schedule(this)
            Toast.makeText(this, "تم تفعيل التذكير اليومي.", Toast.LENGTH_SHORT).show()
        }
        renderTab()
    }

    private fun showSalawatTimePicker() {
        val hour = prefs.getInt(KEY_SALAWAT_HOUR, 10).coerceIn(0, 23)
        val minute = prefs.getInt(KEY_SALAWAT_MINUTE, 0).coerceIn(0, 59)
        TimePickerDialog(
            this,
            { _, selectedHour, selectedMinute ->
                prefs.edit()
                    .putInt(KEY_SALAWAT_HOUR, selectedHour)
                    .putInt(KEY_SALAWAT_MINUTE, selectedMinute)
                    .apply()
                if (prefs.getBoolean(KEY_SALAWAT_REMINDER, false)) {
                    SalawatReminderScheduler.schedule(this)
                }
                renderTab()
            },
            hour,
            minute,
            true
        ).show()
    }

    private fun enablePrayerAlerts() {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS, true).apply()
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
            return
        }
        askForExactAlarm()
    }

    private fun askForExactAlarm() {
        if (Build.VERSION.SDK_INT >= 31) {
            val manager = getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
            if (!manager.canScheduleExactAlarms()) {
                try {
                    startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + packageName)
                        )
                    )
                    Toast.makeText(this, "اسمح بالمنبّهات الدقيقة ثم ارجع إلى أثر.", Toast.LENGTH_LONG).show()
                } catch (_: Exception) {
                }
            }
        }
        prayerData?.let { PrayerScheduler.schedule(this, it) } ?: refreshPrayerTimes()
        renderTab()
    }

    private fun disablePrayerAlerts() {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS, false).apply()
        PrayerScheduler.cancel(this)
        renderTab()
        Toast.makeText(this, "تم إيقاف تنبيهات الصلاة.", Toast.LENGTH_SHORT).show()
    }

    private fun playAdhanTest() {
        val intent = Intent(this, PrayerAlarmService::class.java).apply {
            action = PrayerAlarmService.ACTION_TEST
            putExtra(PrayerAlarmService.EXTRA_PRAYER, "تجربة الأذان")
        }
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "تعذر تشغيل الأذان. تحقق من الإنترنت.", Toast.LENGTH_LONG).show()
        }
    }

    private fun stopAdhan() {
        stopService(Intent(this, PrayerAlarmService::class.java))
    }

    private fun getCount(id: String): Int {
        return prefs.getInt(id + "_" + LocalDate.now(), 0)
    }

    private fun incrementCount(id: String) {
        val key = id + "_" + LocalDate.now()
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
    }

    private fun readCache(name: String): String? {
        return try {
            val file = File(File(filesDir, "quran"), name)
            if (file.exists()) file.readText(Charsets.UTF_8) else null
        } catch (_: Exception) {
            null
        }
    }

    private fun writeCache(name: String, content: String) {
        try {
            val directory = File(filesDir, "quran")
            directory.mkdirs()
            File(directory, name).writeText(content, Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    private fun card(parent: LinearLayout, compact: Boolean = false): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(
                dp(if (compact) 13 else 17),
                dp(if (compact) 13 else 17),
                dp(if (compact) 13 else 17),
                dp(if (compact) 13 else 17)
            )
            background = rounded(PANEL, dp(17))
        }
        parent.addView(box, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(13)
        })
        return box
    }

    private fun addText(
        parent: LinearLayout,
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false,
        center: Boolean = false,
        top: Int = 0,
        bottom: Int = 0
    ): TextView {
        val view = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = if (center) Gravity.CENTER else Gravity.END
            textDirection = View.TEXT_DIRECTION_RTL
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setLineSpacing(dp(4).toFloat(), 1.05f)
        }
        val textWidth = if (parent.orientation == LinearLayout.HORIZONTAL) -2 else -1
        parent.addView(view, LinearLayout.LayoutParams(textWidth, -2).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
        })
        return view
    }

    private fun addButton(
        parent: LinearLayout,
        label: String,
        secondary: Boolean = false,
        action: () -> Unit = {}
    ): TextView {
        val view = TextView(this).apply {
            text = label
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(if (secondary) ACCENT else BG)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(11), dp(12), dp(11))
            minHeight = dp(46)
            background = rounded(if (secondary) 0xFF29483B.toInt() else ACCENT, dp(12))
            setOnClickListener { action() }
        }
        parent.addView(view, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(5)
        })
        return view
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun transparent() = GradientDrawable().apply {
        setColor(Color.TRANSPARENT)
        cornerRadius = dp(13).toFloat()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private data class DhikrItem(val title: String, val text: String, val target: Int, val source: String)

    private data class SurahInfo(
        val number: Int,
        val name: String,
        val englishName: String,
        val ayahCount: Int,
        val revelationType: String
    )

    companion object {
        const val PREFS = "athar_settings"
        const val KEY_CITY = "prayer_city"
        const val KEY_NOTIFICATIONS = "prayer_notifications"
        const val KEY_PRAYER_CACHE = "prayer_cache"
        const val KEY_SALAWAT_REMINDER = "salawat_reminder_enabled"
        const val KEY_SALAWAT_HOUR = "salawat_reminder_hour"
        const val KEY_SALAWAT_MINUTE = "salawat_reminder_minute"
        const val KEY_LAST_SURAH = "last_read_surah"
        private const val REQUEST_NOTIFICATIONS = 702

        private val BG = 0xFF0C1F18.toInt()
        private val PANEL = 0xFF173129.toInt()
        private val TEXT = 0xFFF3F1E7.toInt()
        private val CREAM = 0xFFECE7D7.toInt()
        private val MUTED = 0xFFA8BCAF.toInt()
        private val ACCENT = 0xFFC8E0B7.toInt()
    }
}

private class SimpleTextWatcher(private val changed: (String) -> Unit) : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
        changed(s?.toString().orEmpty())
    }
    override fun afterTextChanged(s: android.text.Editable?) {}
}
