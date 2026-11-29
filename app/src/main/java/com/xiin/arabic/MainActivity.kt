package com.athar.app

import android.Manifest
import android.animation.ValueAnimator
import android.content.ComponentName
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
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
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Looper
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
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.io.File
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan
import java.util.concurrent.Executors

class MainActivity : Activity(), SensorEventListener {
    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var page: LinearLayout
    private lateinit var navigation: LinearLayout
    private val sensorManager by lazy { getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    private val rotationSensor by lazy { sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }
    private var qiblaArrowView: TextView? = null
    private var qiblaBearingView: TextView? = null
    private var qiblaStatusView: TextView? = null
    private var deviceAzimuth = 0f
    private var firstLaunchSetup = false

    private var currentTab = 0
    private var prayerData: PrayerData? = null
    private var prayerLoading = false
    private var surahs = mutableListOf<SurahInfo>()
    private var loadingSurahs = false
    private var hasAttemptedSurahs = false
    private var selectedSurah = 0
    private var surahJson: JSONObject? = null
    private var loadingSelectedSurah = false
    private var mediaController: MediaController? = null
    private var mediaControllerFuture: ListenableFuture<MediaController>? = null
    private var pendingAudio: PendingAudio? = null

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
        if (prefs.getBoolean(KEY_SETUP_COMPLETE, false)) {
            refreshPrayerTimes()
        } else {
            firstLaunchSetup = true
            showFirstLaunchSetup()
        }
    }

    override fun onResume() {
        super.onResume()
        connectQuranController()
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
        rotationSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        updateQiblaUi()
    }

    override fun onPause() {
        sensorManager.unregisterListener(this)
        super.onPause()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_ROTATION_VECTOR) return
        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
        SensorManager.getOrientation(rotationMatrix, orientation)
        val degrees = Math.toDegrees(orientation[0].toDouble()).toFloat()
        deviceAzimuth = (degrees + 360f) % 360f
        updateQiblaUi()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Android reports compass calibration changes here.
    }

    override fun onDestroy() {
        mediaControllerFuture?.let { MediaController.releaseFuture(it) }
        mediaControllerFuture = null
        mediaController = null
        executor.shutdownNow()
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            REQUEST_LOCATION -> {
                if (hasLocationPermission()) {
                    fetchDeviceLocation()
                } else {
                    Toast.makeText(this, "لم يتم السماح بالموقع. يمكنك اختيار المدينة يدوياً.", Toast.LENGTH_LONG).show()
                    if (firstLaunchSetup) showCityDialog()
                }
            }
            REQUEST_NOTIFICATIONS -> {
                val granted = grantResults.isNotEmpty() &&
                    grantResults[0] == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    if (prefs.getBoolean(KEY_NOTIFICATIONS, false)) askForExactAlarm()
                    if (prefs.getBoolean(KEY_SALAWAT_REMINDER, false)) {
                        SalawatReminderScheduler.schedule(this)
                    }
                } else {
                    prefs.edit()
                        .putBoolean(KEY_NOTIFICATIONS, false)
                        .putBoolean(KEY_SALAWAT_REMINDER, false)
                        .apply()
                    PrayerScheduler.cancel(this)
                    SalawatReminderScheduler.cancel(this)
                    Toast.makeText(this, "الإشعارات متوقفة. يمكنك تفعيلها من إعدادات أثر.", Toast.LENGTH_LONG).show()
                    renderTab()
                }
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
        val labels = listOf("الرئيسية", "القرآن", "الأذكار", "القبلة", "المزيد")
        val symbols = listOf("⌂", "۞", "✧", "⌖", "⋯")
        labels.forEachIndexed { index, label ->
            val selected = currentTab == index
            val item = TextView(this).apply {
                text = symbols[index] + "\n" + label
                textSize = if (selected) 12f else 10.5f
                gravity = Gravity.CENTER
                setTextColor(if (selected) ACCENT else MUTED)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(2), dp(7), dp(2), dp(7))
                minHeight = dp(54)
                background = if (selected) rounded(0xFF29483B.toInt(), dp(15)) else transparent()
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
                leftMargin = dp(2)
                rightMargin = dp(2)
            })
        }
    }

    private fun renderTab() {
        if (!::page.isInitialized) return
        if (page.childCount > 0) {
            TransitionManager.beginDelayedTransition(page, AutoTransition().apply { duration = 190 })
        }
        page.removeAllViews()
        renderNavigation()
        qiblaArrowView = null
        qiblaBearingView = null
        qiblaStatusView = null
        when (currentTab) {
            0 -> renderHome()
            1 -> renderQuran()
            2 -> renderAzkar()
            3 -> renderQibla()
            else -> renderSettings()
        }
    }

    private fun renderHome() {
        val date = SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar", "DZ")).format(Date())
        val city = prayerData?.city ?: prefs.getString(KEY_CITY, "Blida") ?: "Blida"

        val hero = card(page)
        hero.background = gradientDrawable(intArrayOf(0xFF24533E.toInt(), 0xFF10291F.toInt()), dp(25))
        addText(hero, "أثــــر", 32f, 0xFFF7EEDC.toInt(), true, center = true, bottom = 3)
        addText(hero, "رفيق يومك إلى القرآن والذكر", 14f, 0xFFE0D7C0.toInt(), center = true, bottom = 9)
        addText(hero, date, 12f, 0xFFD8BA78.toInt(), true, center = true)
        addText(hero, city + " • الجزائر", 12f, 0xFFB8C9BC.toInt(), center = true, top = 3)

        val prayerCard = card(page)
        prayerCard.background = gradientDrawable(intArrayOf(0xFF1B3C30.toInt(), 0xFF10271F.toInt()), dp(23))
        addText(prayerCard, "مواقيت الصلاة", 17f, TEXT, true, bottom = 5)
        if (prayerData == null) {
            addText(
                prayerCard,
                if (prayerLoading) "جارٍ تحميل المواقيت..." else "حدد موقعك لعرض مواقيت مدينتك.",
                16f, MUTED, center = true, top = 12, bottom = 12
            )
            addButton(prayerCard, "تحديد الموقع") { requestLocationAccess() }
            addButton(prayerCard, "اختيار المدينة يدوياً", secondary = true) { showCityDialog() }
        } else {
            val data = prayerData!!
            val next = nextPrayerInfo(data)
            val entry = data.prayers.firstOrNull { it.name == next.first }
            addText(prayerCard, "الصلاة القادمة", 12f, MUTED, center = true, bottom = 3)
            addText(prayerCard, next.first, 32f, 0xFFE6C77C.toInt(), true, center = true, bottom = 2)
            addText(prayerCard, entry?.time ?: "--:--", 23f, TEXT, true, center = true, bottom = 4)
            addText(prayerCard, "متبقٍ على الصلاة  •  " + next.second, 13f, 0xFFC6D6C8.toInt(), center = true, bottom = 12)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            data.prayers.forEach { prayer ->
                val selected = prayer.name == next.first
                val tile = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(2), dp(12), dp(2), dp(12))
                    background = rounded(if (selected) 0xFF876B35.toInt() else 0xFF1A332A.toInt(), dp(14))
                }
                addText(tile, prayer.name, 11f, if (selected) 0xFFFFE7B4.toInt() else MUTED, true, center = true, bottom = 5)
                addText(tile, prayer.time, 13f, TEXT, true, center = true)
                row.addView(tile, LinearLayout.LayoutParams(0, dp(72), 1f).apply {
                    leftMargin = dp(2); rightMargin = dp(2)
                })
            }
            prayerCard.addView(row, LinearLayout.LayoutParams(-1, -2))
            addButton(prayerCard, "تحديث موقعي والمواقيت", secondary = true) { requestLocationAccess() }
        }

        addText(page, "مساحات أثر", 20f, TEXT, true, top = 7, bottom = 8)
        val shortcuts = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val quick = listOf(
            Triple("القرآن", "۞", 1),
            Triple("الأذكار", "✧", 2),
            Triple("القبلة", "⌖", 3)
        )
        quick.forEach { item ->
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(5), dp(13), dp(5), dp(13))
                background = rounded(0xFF17372C.toInt(), dp(17))
                setOnClickListener { currentTab = item.third; renderTab() }
            }
            addText(tile, item.second, 27f, 0xFFE3C47C.toInt(), true, center = true, bottom = 5)
            addText(tile, item.first, 13f, TEXT, true, center = true)
            shortcuts.addView(tile, LinearLayout.LayoutParams(0, dp(94), 1f).apply {
                leftMargin = dp(4); rightMargin = dp(4)
            })
        }
        page.addView(shortcuts, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(13) })

        val reading = card(page)
        reading.background = gradientDrawable(intArrayOf(0xFF34442F.toInt(), 0xFF1D3027.toInt()), dp(22))
        addText(reading, "ورد القرآن", 18f, 0xFFE6C77C.toInt(), true, bottom = 5)
        val lastSurah = prefs.getInt(KEY_LAST_SURAH, 0)
        addText(
            reading,
            if (lastSurah in 1..114) "آخر قراءة محفوظة • السورة رقم " + lastSurah else "افتح المصحف وابدأ وردك اليوم.",
            13f, 0xFFE1E4D7.toInt(), bottom = 8
        )
        addButton(reading, if (lastSurah in 1..114) "متابعة القراءة" else "افتح المصحف") {
            currentTab = 1
            if (lastSurah in 1..114) openSurah(lastSurah) else renderTab()
        }

        val salawat = card(page)
        salawat.background = gradientDrawable(intArrayOf(0xFF51452D.toInt(), 0xFF292F25.toInt()), dp(22))
        addText(salawat, "الصلاة على النبي ﷺ", 18f, 0xFFE6C77C.toInt(), true, center = true, bottom = 7)
        addText(
            salawat,
            "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ وَعَلَى آلِ مُحَمَّدٍ، كَمَا صَلَّيْتَ عَلَى إِبْرَاهِيمَ وَعَلَى آلِ إِبْرَاهِيمَ، إِنَّكَ حَمِيدٌ مَجِيدٌ.",
            18f, CREAM, center = true, bottom = 8
        )
        addText(salawat, "صلوات اليوم  •  " + getCount("salawat"), 13f, 0xFFE6C77C.toInt(), true, center = true, bottom = 7)
        addButton(salawat, "صلِّ على النبي ﷺ") {
            incrementCount("salawat")
            renderTab()
        }
        addText(page, "أثر  •  سكينة، تلاوة، وذكر", 11f, MUTED, center = true, top = 4)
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
        addText(page, "المصحف الشريف", 30f, TEXT, true, bottom = 3)
        addText(page, "اقرأ من موضعك، واختر القارئ الذي ترتاح لتلاوته.", 14f, MUTED, bottom = 10)
        val selectedReciter = currentReciterName()
        addButton(page, "القارئ • " + selectedReciter + "   تغيير", secondary = true) { showReciterPicker() }
        addText(page, "السور • 114 سورة", 13f, ACCENT, true, top = 9, bottom = 8)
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
        addButton(page, "رجوع إلى فهرس السور", secondary = true) {
            selectedSurah = 0
            surahJson = null
            renderTab()
        }
        val name = data.optString("name", "السورة")
        val number = data.optInt("number")
        val ayahs = data.optJSONArray("ayahs") ?: JSONArray()

        val header = card(page)
        header.background = gradientDrawable(intArrayOf(0xFF264E3C.toInt(), 0xFF10271F.toInt()), dp(22))
        addText(header, "المصحف الشريف", 12f, 0xFFCAD8C7.toInt(), center = true, bottom = 4)
        addText(header, name, 31f, 0xFFE6C77C.toInt(), true, center = true, bottom = 4)
        addText(header, data.optString("englishName") + "  •  " + ayahs.length() + " آية", 13f, TEXT, center = true, bottom = 8)
        val reciter = currentReciterName()
        addButton(header, "▶  استمع إلى السورة كاملة • " + reciter) { playSurah(number) }
        addButton(header, "إيقاف التلاوة", secondary = true) { stopQuranAudio() }

        val fontSize = prefs.getInt(KEY_QURAN_FONT_SIZE, 27).coerceIn(22, 38)
        val tools = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val smaller = addButton(tools, "A−", secondary = true) {
            prefs.edit().putInt(KEY_QURAN_FONT_SIZE, (fontSize - 2).coerceAtLeast(22)).apply()
            renderTab()
        }
        val bigger = addButton(tools, "A+", secondary = true) {
            prefs.edit().putInt(KEY_QURAN_FONT_SIZE, (fontSize + 2).coerceAtMost(38)).apply()
            renderTab()
        }
        smaller.layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { rightMargin = dp(4) }
        bigger.layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { leftMargin = dp(4) }
        page.addView(tools, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        val reader = card(page)
        reader.background = rounded(0xFF172F27.toInt(), dp(21))
        addText(reader, "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", 22f, 0xFFE2C986.toInt(), true, center = true, top = 4, bottom = 17)
        val text = buildString {
            for (i in 0 until ayahs.length()) {
                val ayah = ayahs.optJSONObject(i) ?: continue
                append(ayah.optString("text"))
                append("  ۞  ")
            }
        }.trim()
        val mushafText = TextView(this).apply {
            this.text = text
            textSize = fontSize.toFloat()
            setTextColor(CREAM)
            gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL
            typeface = Typeface.create("serif", Typeface.NORMAL)
            setLineSpacing(dp(15).toFloat(), 1.23f)
            setPadding(dp(4), dp(7), dp(4), dp(12))
            textIsSelectable = true
        }
        reader.addView(mushafText, LinearLayout.LayoutParams(-1, -2))
        addText(reader, "صدق الله العظيم", 16f, 0xFFE2C986.toInt(), true, center = true, top = 12, bottom = 4)
        addText(page, "النص العثماني من AlQuran Cloud. التلاوة الصوتية تعمل في الخلفية ويمكن التحكم بها من إشعار الوسائط.", 12f, MUTED, center = true, top = 8)
    }

    private data class PendingAudio(val url: String, val title: String, val artist: String)

    private fun connectQuranController() {
        if (mediaController != null || mediaControllerFuture != null) return
        val token = SessionToken(this, ComponentName(this, QuranPlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        mediaControllerFuture = future
        future.addListener({
            try {
                val controller = future.get()
                mediaController = controller
                pendingAudio?.let {
                    pendingAudio = null
                    startQuranItem(it)
                }
            } catch (e: Exception) {
                mediaControllerFuture = null
                Toast.makeText(this, "تعذر الاتصال بمشغل القرآن.", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun playQuranUrl(url: String, title: String, artist: String) {
        val request = PendingAudio(url, title, artist)
        val controller = mediaController
        if (controller == null) {
            pendingAudio = request
            connectQuranController()
            Toast.makeText(this, "جارٍ تجهيز مشغل التلاوة...", Toast.LENGTH_SHORT).show()
            return
        }
        startQuranItem(request)
    }

    private fun startQuranItem(request: PendingAudio) {
        val controller = mediaController ?: return
        try {
            val item = MediaItem.Builder()
                .setUri(request.url)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(request.title)
                        .setArtist(request.artist)
                        .setDisplayTitle(request.title)
                        .build()
                )
                .build()
            controller.setMediaItem(item)
            controller.prepare()
            controller.play()
        } catch (e: Exception) {
            Toast.makeText(this, "تعذر تشغيل التلاوة. تحقق من الاتصال.", Toast.LENGTH_LONG).show()
        }
    }

    private fun playAyah(number: Int) {
        if (number !in 1..6236) return
        playQuranUrl(
            "https://cdn.islamic.network/quran/audio/128/ar.alafasy/" + number + ".mp3",
            "آية رقم " + number,
            "مشاري راشد العفاسي"
        )
    }

    private fun playSurah(number: Int) {
        if (number !in 1..114) return
        val edition = prefs.getString(KEY_QURAN_RECITER, "ar.alafasy") ?: "ar.alafasy"
        val reciter = currentReciterName()
        val url = "https://cdn.islamic.network/quran/audio-surah/128/" + edition + "/" + number + ".mp3"
        playQuranUrl(url, "سورة رقم " + number, reciter)
    }

    private fun stopQuranAudio() {
        try {
            mediaController?.stop()
            mediaController?.clearMediaItems()
        } catch (_: Exception) {
        }
    }

    private fun toggleQuranPlayback() {
        val controller = mediaController ?: return
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    private data class ReciterOption(val id: String, val name: String)

    private fun reciters(): List<ReciterOption> = listOf(
        ReciterOption("ar.alafasy", "مشاري راشد العفاسي"),
        ReciterOption("ar.sudais", "عبدالرحمن السديس"),
        ReciterOption("ar.shuraim", "سعود الشريم"),
        ReciterOption("ar.abdulbasit", "عبد الباسط عبد الصمد"),
        ReciterOption("ar.husary", "محمود خليل الحصري"),
        ReciterOption("ar.minshawi", "محمد صديق المنشاوي")
    )

    private fun currentReciterName(): String {
        val id = prefs.getString(KEY_QURAN_RECITER, "ar.alafasy") ?: "ar.alafasy"
        return reciters().firstOrNull { it.id == id }?.name ?: "مشاري راشد العفاسي"
    }

    private fun showReciterPicker() {
        val items = reciters()
        val selected = items.indexOfFirst {
            it.id == (prefs.getString(KEY_QURAN_RECITER, "ar.alafasy") ?: "ar.alafasy")
        }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("اختر القارئ")
            .setSingleChoiceItems(items.map { it.name }.toTypedArray(), selected) { dialog, which ->
                prefs.edit().putString(KEY_QURAN_RECITER, items[which].id).apply()
                dialog.dismiss()
                renderTab()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }



    private fun renderAzkar() {
        addText(page, "الأذكار", 27f, TEXT, true, bottom = 5)
        addText(page, "اجعل لسانك رطباً بذكر الله، وخذ وردك على مهل.", 13f, MUTED, bottom = 15)

        val tasbih = card(page)
        tasbih.background = gradientDrawable(intArrayOf(0xFF1E4435.toInt(), 0xFF0F271F.toInt()), dp(24))
        addText(tasbih, "المسبحة التفاعلية", 20f, 0xFFE6C77C.toInt(), true, center = true, bottom = 3)
        addText(tasbih, "المس الخرز للتسبيح", 13f, MUTED, center = true, bottom = 5)
        val counter = addText(tasbih, getCount("tasbih").toString(), 38f, TEXT, true, center = true, bottom = 2)
        addText(tasbih, "تسبيحة اليوم", 12f, MUTED, center = true, bottom = 7)
        val beads = Tasbih3DView(this)
        beads.contentDescription = "مسبحة ثلاثية الأبعاد، المس للتسبيح"
        beads.onBeadPressed = {
            incrementCount("tasbih")
            counter.text = getCount("tasbih").toString()
        }
        tasbih.addView(beads, LinearLayout.LayoutParams(-1, dp(235)).apply {
            topMargin = dp(2)
            bottomMargin = dp(8)
        })
        val reset = addButton(tasbih, "إعادة ضبط عدّاد اليوم", secondary = true) {
            prefs.edit().putInt("tasbih_" + LocalDate.now(), 0).apply()
            counter.text = "0"
            beads.setCounter(0)
        }
        beads.setCounter(getCount("tasbih"))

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

    private fun renderQibla() {
        addText(page, "اتجاه القبلة", 29f, TEXT, true, bottom = 4)
        addText(page, "اتجاه مكة المكرمة من موقعك الحالي.", 14f, MUTED, bottom = 15)
        val lat = prefs.getFloat(KEY_LATITUDE, Float.NaN).toDouble()
        val lon = prefs.getFloat(KEY_LONGITUDE, Float.NaN).toDouble()
        val compass = card(page)
        compass.background = gradientDrawable(intArrayOf(0xFF18392E.toInt(), 0xFF10271F.toInt()), dp(22))
        if (lat.isNaN() || lon.isNaN()) {
            addText(compass, "نحتاج إلى موقعك لحساب اتجاه القبلة.", 16f, TEXT, true, center = true, bottom = 10)
            addButton(compass, "تحديد موقعي") { requestLocationAccess() }
            addButton(compass, "اختيار المدينة") { showCityDialog() }
            return
        }
        addText(compass, "وجّه الهاتف بشكل أفقي وبعيداً عن المعادن.", 13f, MUTED, center = true, bottom = 10)
        qiblaArrowView = TextView(this).apply {
            text = "↑"
            textSize = 82f
            gravity = Gravity.CENTER
            setTextColor(ACCENT)
            typeface = Typeface.DEFAULT_BOLD
            background = gradientDrawable(intArrayOf(0xFF24483A.toInt(), 0xFF10271F.toInt()), dp(110))
        }
        compass.addView(qiblaArrowView, LinearLayout.LayoutParams(dp(218), dp(218)).apply {
            gravity = Gravity.CENTER
            topMargin = dp(12)
            bottomMargin = dp(13)
        })
        qiblaBearingView = addText(compass, "---°", 27f, CREAM, true, center = true, bottom = 6)
        qiblaStatusView = addText(compass, "جارٍ قراءة حساس البوصلة...", 13f, MUTED, center = true)
        updateQiblaUi()
        addButton(compass, "تحديث الموقع") { requestLocationAccess() }
        val note = card(page)
        addText(note, "معايرة البوصلة", 16f, ACCENT, true, bottom = 5)
        addText(note, "إذا تحرّك السهم بشكل غير دقيق، حرّك الهاتف على شكل رقم 8 بعيداً عن المعادن والمغناطيس. الاتجاه محسوب من إحداثيات الكعبة.", 13f, MUTED)
    }

    private fun qiblaBearing(latitude: Double, longitude: Double): Float {
        val kaabaLatitude = Math.toRadians(21.4225)
        val kaabaLongitude = Math.toRadians(39.8262)
        val currentLatitude = Math.toRadians(latitude)
        val deltaLongitude = kaabaLongitude - Math.toRadians(longitude)
        val y = sin(deltaLongitude)
        val x = cos(currentLatitude) * tan(kaabaLatitude) -
            sin(currentLatitude) * cos(deltaLongitude)
        return ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0).toFloat()
    }

    private fun updateQiblaUi() {
        val lat = prefs.getFloat(KEY_LATITUDE, Float.NaN).toDouble()
        val lon = prefs.getFloat(KEY_LONGITUDE, Float.NaN).toDouble()
        if (lat.isNaN() || lon.isNaN()) return
        val bearing = qiblaBearing(lat, lon)
        val relative = (bearing - deviceAzimuth + 360f) % 360f
        qiblaArrowView?.rotation = relative
        qiblaBearingView?.text = String.format(Locale.US, "%.0f°", bearing)
        qiblaStatusView?.text = if (rotationSensor == null) {
            "حساس البوصلة غير متوفر • الاتجاه من الشمال"
        } else {
            "اتبع السهم حتى يستقر باتجاه القبلة"
        }
    }

    private fun renderSettings() {
        addText(page, "المزيد", 29f, TEXT, true, bottom = 4)
        addText(page, "كل ما تحتاجه لضبط أثر على يومك.", 14f, MUTED, bottom = 15)

        val location = card(page)
        addText(location, "الموقع والمواقيت", 18f, TEXT, true, bottom = 5)
        val currentCity = prefs.getString(KEY_CITY, "Blida") ?: "Blida"
        val hasCoordinates = !prefs.getFloat(KEY_LATITUDE, Float.NaN).isNaN()
        addText(location, if (hasCoordinates) "الموقع الحالي • " + currentCity else "المدينة المختارة • " + currentCity, 14f, ACCENT, true, bottom = 8)
        addButton(location, "تحديد موقعي تلقائياً") { requestLocationAccess() }
        addButton(location, "اختيار المدينة يدوياً") { showCityDialog() }

        val alerts = card(page)
        addText(alerts, "الأذان والتنبيهات", 18f, TEXT, true, bottom = 5)
        val enabled = prefs.getBoolean(KEY_NOTIFICATIONS, false)
        addText(
            alerts,
            if (enabled) "تنبيهات الصلاة مفعّلة. يصلك عدّاد قبل الصلاة بـ 30 دقيقة ثم يبدأ الأذان في الوقت." else "فعّل التنبيهات ليظهر عدّاد قبل الصلاة بنصف ساعة ثم يعمل الأذان.",
            13f, MUTED, bottom = 9
        )
        addButton(alerts, if (enabled) "إيقاف تنبيهات الصلاة" else "تفعيل تنبيهات الصلاة") {
            if (enabled) disablePrayerAlerts() else enablePrayerAlerts()
        }
        addText(alerts, "توقيت التنبيه يعتمد على السماح بالإشعارات والمنبّهات الدقيقة من Android.", 11.5f, MUTED, top = 8)

        val salawatReminder = card(page)
        addText(salawatReminder, "تذكير الصلاة على النبي ﷺ", 17f, TEXT, true, bottom = 5)
        val salawatEnabled = prefs.getBoolean(KEY_SALAWAT_REMINDER, false)
        val salawatHour = prefs.getInt(KEY_SALAWAT_HOUR, 10)
        val salawatMinute = prefs.getInt(KEY_SALAWAT_MINUTE, 0)
        val salawatTime = String.format(Locale.US, "%02d:%02d", salawatHour, salawatMinute)
        addText(salawatReminder,
            if (salawatEnabled) "التذكير اليومي مفعّل • " + salawatTime else "اختر وقتاً ثابتاً يصلك فيه تذكير يومي.",
            13f, MUTED, bottom = 8
        )
        addButton(salawatReminder, if (salawatEnabled) "إيقاف التذكير اليومي" else "تفعيل التذكير اليومي") { toggleSalawatReminder() }
        addButton(salawatReminder, "اختيار وقت التذكير • " + salawatTime, secondary = true) { showSalawatTimePicker() }

        val audio = card(page)
        addText(audio, "أصوات الأذان", 19f, TEXT, true, bottom = 5)
        addText(audio, "اختر الأذان الذي تفضّله، ثم جرّب صوته قبل اعتماده لمواقيت الصلاة.", 13f, MUTED, bottom = 8)
        addButton(audio, "اختيار صوت الأذان • " + currentAdhanName()) { showAdhanPicker() }
        addButton(audio, "تجربة الأذان المختار") { playAdhanTest() }
        addButton(audio, "إيقاف الأذان", secondary = true) { stopAdhan() }

        val recitation = card(page)
        addText(recitation, "قارئ القرآن", 18f, TEXT, true, bottom = 5)
        addText(recitation, currentReciterName(), 14f, ACCENT, true, bottom = 7)
        addButton(recitation, "تغيير القارئ") { showReciterPicker() }

        val sources = card(page)
        addText(sources, "المصادر والخصوصية", 17f, TEXT, true, bottom = 7)
        addText(sources, "القرآن والتلاوة: AlQuran Cloud • الرسم العثماني، وتلاوة مشاري العفاسي.", 12.5f, MUTED, bottom = 7)
        addText(sources, "المواقيت: AlAdhan API • طريقة الحساب 19 للجزائر. قد تختلف دقائق عن توقيت المسجد المحلي.", 12.5f, MUTED, bottom = 7)
        addText(sources, "الأذان: تسجيل المسجد النبوي • ejaz215 • CC BY 3.0؛ Beautiful adhan • Adam-synagda • CC0؛ Azan.ogg • Andrewler • CC BY-SA 4.0.", 12.5f, MUTED, bottom = 7)
        addText(sources, "مصدر القرآن: AlQuran Cloud CDN. يعمل بث التلاوة عبر الإنترنت. تشغيل السورة الكاملة يستمر بالخلفية من خلال خدمة وسائط Android.", 12.5f, MUTED, bottom = 7)
        addText(sources, "لا يوجد حساب أو تتبّع خلفي. يُطلب الموقع أثناء الاستخدام فقط، وتُحفظ إحداثياته على الجهاز وتُرسل لحساب المواقيت عند الحاجة.", 12.5f, MUTED)
        addText(page, "أثر • الإصدار 1.2.0", 11f, MUTED, center = true, top = 8)
    }

    private fun refreshPrayerTimes() {
        if (prayerLoading) return
        prayerLoading = true
        if (currentTab == 0 || currentTab == 3) renderTab()
        val city = prefs.getString(KEY_CITY, "Blida") ?: "Blida"
        val latitude = prefs.getFloat(KEY_LATITUDE, Float.NaN)
        val longitude = prefs.getFloat(KEY_LONGITUDE, Float.NaN)
        executor.execute {
            var result: PrayerData? = null
            var error: String? = null
            try {
                result = if (latitude.isFinite() && longitude.isFinite()) {
                    PrayerApi.fetch(latitude.toDouble(), longitude.toDouble(), city)
                } else {
                    PrayerApi.fetch(city)
                }
                prefs.edit().putString(KEY_PRAYER_CACHE, result!!.toJson()).apply()
            } catch (e: Exception) {
                error = e.localizedMessage ?: "تعذر جلب المواقيت"
            }
            runOnUiThread {
                prayerLoading = false
                if (result != null) {
                    prayerData = result
                    if (prefs.getBoolean(KEY_NOTIFICATIONS, false)) PrayerScheduler.schedule(this, result!!)
                }
                if (currentTab == 0 || currentTab == 3) renderTab()
                if (error != null && prayerData == null) {
                    Toast.makeText(this, "تعذر تحميل المواقيت. تحقق من الإنترنت.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showFirstLaunchSetup() {
        AlertDialog.Builder(this)
            .setTitle("أهلاً بك في أثر")
            .setMessage("لإظهار مواقيت الصلاة وحساب اتجاه القبلة حسب مكانك، نحتاج إذن الموقع أثناء استخدام التطبيق فقط. ونحتاج الإشعارات حتى يصلك عدّاد قبل الصلاة بنصف ساعة ثم الأذان. لا نستخدم الموقع للتتبّع في الخلفية.")
            .setPositiveButton("تحديد موقعي") { _, _ -> requestLocationAccess() }
            .setNeutralButton("اختيار المدينة") { _, _ -> showCityDialog() }
            .setNegativeButton("لاحقاً") { _, _ ->
                prefs.edit().putBoolean(KEY_SETUP_COMPLETE, true).apply()
                firstLaunchSetup = false
                refreshPrayerTimes()
                requestNotificationAccess()
            }
            .setOnCancelListener {
                prefs.edit().putBoolean(KEY_SETUP_COMPLETE, true).apply()
                firstLaunchSetup = false
                refreshPrayerTimes()
            }
            .show()
    }

    private fun hasLocationPermission(): Boolean {
        val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun requestLocationAccess() {
        if (hasLocationPermission()) {
            fetchDeviceLocation()
        } else {
            requestPermissions(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                REQUEST_LOCATION
            )
        }
    }

    private fun fetchDeviceLocation() {
        val manager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val fineAllowed = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val providers = mutableListOf<String>()
        if (fineAllowed && runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
            providers.add(LocationManager.GPS_PROVIDER)
        }
        if (runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
            providers.add(LocationManager.NETWORK_PROVIDER)
        }
        val cached = providers.mapNotNull { provider ->
            runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
        if (cached != null && System.currentTimeMillis() - cached.time < 6L * 60L * 60L * 1000L) {
            acceptDeviceLocation(cached)
            return
        }
        if (providers.isEmpty()) {
            locationUnavailable()
            return
        }
        fun requestProvider(index: Int) {
            if (index >= providers.size) {
                locationUnavailable()
                return
            }
            val provider = providers[index]
            try {
                if (Build.VERSION.SDK_INT >= 30) {
                    manager.getCurrentLocation(provider, null, mainExecutor) { location ->
                        if (location != null) acceptDeviceLocation(location) else requestProvider(index + 1)
                    }
                } else {
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            manager.removeUpdates(this)
                            acceptDeviceLocation(location)
                        }
                        override fun onProviderEnabled(provider: String) {}
                        override fun onProviderDisabled(provider: String) {}
                        @Suppress("DEPRECATION")
                        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    }
                    @Suppress("DEPRECATION")
                    manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                }
            } catch (_: Exception) {
                requestProvider(index + 1)
            }
        }
        requestProvider(0)
        Toast.makeText(this, "جارٍ تحديد موقعك...", Toast.LENGTH_SHORT).show()
    }

    private fun acceptDeviceLocation(location: Location) {
        val latitude = location.latitude
        val longitude = location.longitude
        executor.execute {
            var city = "موقعي الحالي"
            try {
                if (Geocoder.isPresent()) {
                    @Suppress("DEPRECATION")
                    val address = Geocoder(this, Locale("ar", "DZ"))
                        .getFromLocation(latitude, longitude, 1)?.firstOrNull()
                    city = address?.locality ?: address?.subAdminArea ?: address?.adminArea ?: city
                }
            } catch (_: Exception) {
            }
            prefs.edit()
                .putFloat(KEY_LATITUDE, latitude.toFloat())
                .putFloat(KEY_LONGITUDE, longitude.toFloat())
                .putString(KEY_CITY, city)
                .putBoolean(KEY_SETUP_COMPLETE, true)
                .apply()
            runOnUiThread {
                val shouldAskNotifications = firstLaunchSetup
                firstLaunchSetup = false
                Toast.makeText(this, "تم تحديد الموقع: " + city, Toast.LENGTH_LONG).show()
                refreshPrayerTimes()
                if (shouldAskNotifications) requestNotificationAccess()
            }
        }
    }

    private fun locationUnavailable() {
        runOnUiThread {
            Toast.makeText(this, "تعذر تحديد الموقع. فعّل GPS أو اختر المدينة يدوياً.", Toast.LENGTH_LONG).show()
            if (firstLaunchSetup) showCityDialog()
        }
    }

    private fun requestNotificationAccess() {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS, true).apply()
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
            return
        }
        askForExactAlarm()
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
                    val needsNotifications = firstLaunchSetup
                    prefs.edit()
                        .putString(KEY_CITY, city)
                        .remove(KEY_LATITUDE)
                        .remove(KEY_LONGITUDE)
                        .putBoolean(KEY_SETUP_COMPLETE, true)
                        .apply()
                    firstLaunchSetup = false
                    prayerData = null
                    refreshPrayerTimes()
                    if (needsNotifications) requestNotificationAccess()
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

    private data class AdhanOption(val id: String, val name: String, val url: String, val attribution: String)

    private fun adhanOptions() = listOf(
        AdhanOption(
            "madinah",
            "المسجد النبوي • ejaz215",
            "https://upload.wikimedia.org/wikipedia/commons/7/7c/33937_ejaz215_call-to-prayer-from-the-prophet-s-mo.ogg",
            "ejaz215 • CC BY 3.0"
        ),
        AdhanOption(
            "beautiful",
            "أذان جميل • Adam-synagda",
            "https://upload.wikimedia.org/wikipedia/commons/b/b0/Beautiful_adhan.ogg",
            "Adam-synagda • CC0 1.0"
        ),
        AdhanOption(
            "azan",
            "الأذان • Andrewler",
            "https://upload.wikimedia.org/wikipedia/commons/8/86/Azan.ogg",
            "Andrewler • CC BY-SA 4.0"
        )
    )

    private fun currentAdhanOption(): AdhanOption {
        val selected = prefs.getString(KEY_ADHAN_ID, "madinah") ?: "madinah"
        return adhanOptions().firstOrNull { it.id == selected } ?: adhanOptions().first()
    }

    private fun currentAdhanName(): String = currentAdhanOption().name

    private fun showAdhanPicker() {
        val items = adhanOptions()
        val selected = items.indexOfFirst { it.id == currentAdhanOption().id }.coerceAtLeast(0)
        val labels = items.map { it.name + "\n" + it.attribution }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("اختيار صوت الأذان")
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                val choice = items[which]
                prefs.edit()
                    .putString(KEY_ADHAN_ID, choice.id)
                    .putString(KEY_ADHAN_URL, choice.url)
                    .putString(KEY_ADHAN_CREDIT, choice.attribution)
                    .apply()
                dialog.dismiss()
                renderTab()
                Toast.makeText(this, "تم اختيار " + choice.name, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إلغاء", null)
            .show()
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
            background = rounded(PANEL, dp(21))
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
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(if (secondary) 0xFFE4C984.toInt() else 0xFF10251D.toInt())
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(14), dp(14), dp(14), dp(14))
            minHeight = dp(52)
            background = rounded(if (secondary) 0xFF24483A.toInt() else 0xFFE3C47C.toInt(), dp(17))
            elevation = dp(1).toFloat()
            setOnClickListener {
                animate().scaleX(0.985f).scaleY(0.985f).setDuration(70).withEndAction {
                    animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                    action()
                }.start()
            }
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

    private fun gradientDrawable(colors: IntArray, radius: Int) =
        GradientDrawable(GradientDrawable.Orientation.TL_BR, colors).apply {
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
        const val KEY_LATITUDE = "saved_latitude"
        const val KEY_LONGITUDE = "saved_longitude"
        const val KEY_SETUP_COMPLETE = "first_run_setup_complete"
        const val KEY_QURAN_RECITER = "quran_reciter"
        const val KEY_QURAN_FONT_SIZE = "quran_font_size"
        const val KEY_ADHAN_ID = "adhan_id"
        const val KEY_ADHAN_URL = "adhan_url"
        const val KEY_ADHAN_CREDIT = "adhan_credit"
        private const val REQUEST_NOTIFICATIONS = 702
        private const val REQUEST_LOCATION = 703

        private val BG = 0xFF081A15.toInt()
        private val PANEL = 0xFF112D24.toInt()
        private val TEXT = 0xFFF5F0E4.toInt()
        private val CREAM = 0xFFF0E6D2.toInt()
        private val MUTED = 0xFFB5C6BB.toInt()
        private val ACCENT = 0xFFD8BA78.toInt()
    }
}

private class SimpleTextWatcher(private val changed: (String) -> Unit) : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
        changed(s?.toString().orEmpty())
    }
    override fun afterTextChanged(s: android.text.Editable?) {}
}
