package com.athar.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.Manifest
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date
import java.util.Locale

data class PrayerEntry(val name: String, val time: String)

data class PrayerData(
    val city: String,
    val date: String,
    val prayers: List<PrayerEntry>,
    val latitude: Double? = null,
    val longitude: Double? = null
) {
    fun toJson(): String {
        val obj = JSONObject()
        obj.put("city", city)
        obj.put("date", date)
        if (latitude != null) obj.put("latitude", latitude)
        if (longitude != null) obj.put("longitude", longitude)
        val array = JSONArray()
        prayers.forEach {
            val item = JSONObject()
            item.put("name", it.name)
            item.put("time", it.time)
            array.put(item)
        }
        obj.put("prayers", array)
        return obj.toString()
    }

    companion object {
        fun fromJson(raw: String?): PrayerData? {
            if (raw.isNullOrBlank()) return null
            return try {
                val obj = JSONObject(raw)
                val array = obj.getJSONArray("prayers")
                val entries = mutableListOf<PrayerEntry>()
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    entries.add(PrayerEntry(item.getString("name"), item.getString("time")))
                }
                PrayerData(
                    obj.getString("city"),
                    obj.getString("date"),
                    entries,
                    if (obj.has("latitude")) obj.optDouble("latitude") else null,
                    if (obj.has("longitude")) obj.optDouble("longitude") else null
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

object ApiHttp {
    fun get(address: String): String {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("User-Agent", "Athar-Android/1.0")
        try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                throw IllegalStateException("HTTP " + status)
            }
            return body
        } finally {
            connection.disconnect()
        }
    }
}

object PrayerApi {
    fun fetch(city: String): PrayerData {
        val date = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
        val encodedCity = URLEncoder.encode(city, "UTF-8")
        val address = "https://api.aladhan.com/v1/timingsByCity/" + date +
            "?city=" + encodedCity + "&country=Algeria&method=19"
        return parse(address, city, null, null)
    }

    fun fetch(latitude: Double, longitude: Double, city: String): PrayerData {
        val date = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
        val address = "https://api.aladhan.com/v1/timings/" + date +
            "?latitude=" + latitude + "&longitude=" + longitude + "&method=19"
        return parse(address, city, latitude, longitude)
    }

    private fun parse(
        address: String,
        city: String,
        latitude: Double?,
        longitude: Double?
    ): PrayerData {
        val response = JSONObject(ApiHttp.get(address))
        if (response.optInt("code") != 200) throw IllegalStateException("Prayer times unavailable")
        val timings = response.getJSONObject("data").getJSONObject("timings")
        val entries = listOf(
            PrayerEntry("الفجر", normalize(timings.getString("Fajr"))),
            PrayerEntry("الظهر", normalize(timings.getString("Dhuhr"))),
            PrayerEntry("العصر", normalize(timings.getString("Asr"))),
            PrayerEntry("المغرب", normalize(timings.getString("Maghrib"))),
            PrayerEntry("العشاء", normalize(timings.getString("Isha")))
        )
        return PrayerData(city, SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date()), entries, latitude, longitude)
    }

    private fun normalize(value: String): String = value.take(5)
}

object PrayerScheduler {
    private const val REFRESH_REQUEST = 899
    private const val PRAYER_REQUEST_BASE = 300
    private const val REMINDER_REQUEST_BASE = 400
    private const val HALF_HOUR_MILLIS = 30L * 60L * 1000L

    fun schedule(context: Context, data: PrayerData) {
        val prefs = context.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(MainActivity.KEY_NOTIFICATIONS, false)) return
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelPrayerAlarms(context)
        cancelPrayerReminders(context)

        val now = System.currentTimeMillis()
        data.prayers.forEachIndexed { index, prayer ->
            val time = try { LocalTime.parse(prayer.time) } catch (_: Exception) { return@forEachIndexed }
            val trigger = LocalDate.now().atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (trigger <= now + 2000L) return@forEachIndexed

            val reminderAt = maxOf(now + 1500L, trigger - HALF_HOUR_MILLIS)
            val reminderIntent = Intent(context, PrayerReminderReceiver::class.java).apply {
                putExtra(PrayerReminderReceiver.EXTRA_PRAYER, prayer.name)
                putExtra(PrayerReminderReceiver.EXTRA_TIME, trigger)
            }
            val reminderPending = PendingIntent.getBroadcast(
                context, REMINDER_REQUEST_BASE + index, reminderIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            setAlarm(manager, reminderAt, reminderPending)

            val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
                putExtra(PrayerAlarmService.EXTRA_PRAYER, prayer.name)
                putExtra(PrayerAlarmService.EXTRA_TIME, prayer.time)
            }
            val pending = PendingIntent.getBroadcast(
                context, PRAYER_REQUEST_BASE + index, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            setAlarm(manager, trigger, pending)
        }
        scheduleDailyRefresh(context, manager)
    }

    fun cancel(context: Context) {
        cancelPrayerAlarms(context)
        cancelPrayerReminders(context)
        PrayerCountdownNotifier.cancel(context)
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val refresh = PendingIntent.getBroadcast(
            context, REFRESH_REQUEST, Intent(context, PrayerRefreshReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        manager.cancel(refresh)
        refresh.cancel()
    }

    private fun cancelPrayerAlarms(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        repeat(5) { index ->
            val pending = PendingIntent.getBroadcast(
                context, PRAYER_REQUEST_BASE + index, Intent(context, PrayerAlarmReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                manager.cancel(pending)
                pending.cancel()
            }
        }
    }

    private fun cancelPrayerReminders(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        repeat(5) { index ->
            val pending = PendingIntent.getBroadcast(
                context, REMINDER_REQUEST_BASE + index, Intent(context, PrayerReminderReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                manager.cancel(pending)
                pending.cancel()
            }
        }
    }

    private fun scheduleDailyRefresh(context: Context, manager: AlarmManager) {
        val nextRefresh = LocalDate.now().plusDays(1).atTime(0, 4)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pending = PendingIntent.getBroadcast(
            context, REFRESH_REQUEST, Intent(context, PrayerRefreshReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setAlarm(manager, nextRefresh, pending)
    }

    private fun setAlarm(manager: AlarmManager, trigger: Long, pending: PendingIntent) {
        if (Build.VERSION.SDK_INT >= 31 && manager.canScheduleExactAlarms()) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
        }
    }
}

object PrayerCountdownNotifier {
    private const val CHANNEL_ID = "athar_prayer_countdown"
    private const val NOTIFICATION_ID = 503

    fun show(context: Context, prayer: String, prayerTimeMillis: Long) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID, "العدّ التنازلي للصلاة", NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "يظهر قبل دخول وقت الصلاة بنصف ساعة"
                setSound(null, null)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }
        val openIntent = PendingIntent.getActivity(
            context, 503, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, CHANNEL_ID)
            else Notification.Builder(context)
        manager.notify(
            NOTIFICATION_ID,
            builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("باقي 30 دقيقة على صلاة " + prayer)
                .setContentText("يبدأ العدّ التنازلي الآن، ثم يعمل الأذان عند دخول الوقت.")
                .setWhen(prayerTimeMillis)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setContentIntent(openIntent)
                .setCategory(Notification.CATEGORY_ALARM)
                .build()
        )
    }

    fun cancel(context: Context) {
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NOTIFICATION_ID)
    }
}

class PrayerReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prayer = intent?.getStringExtra(EXTRA_PRAYER) ?: return
        val prayerTime = intent.getLongExtra(EXTRA_TIME, 0L)
        if (prayerTime <= System.currentTimeMillis()) return
        PrayerCountdownNotifier.show(context, prayer, prayerTime)
    }

    companion object {
        const val EXTRA_PRAYER = "countdown_prayer"
        const val EXTRA_TIME = "countdown_prayer_time"
    }
}

object SalawatReminderScheduler {
    private const val REQUEST_CODE = 1001
    private const val NOTIFICATION_ID = 502
    private const val CHANNEL_ID = "athar_salawat_reminder"

    fun schedule(context: Context) {
        val prefs = context.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(MainActivity.KEY_SALAWAT_REMINDER, false)) {
            cancel(context)
            return
        }

        val hour = prefs.getInt(MainActivity.KEY_SALAWAT_HOUR, 10).coerceIn(0, 23)
        val minute = prefs.getInt(MainActivity.KEY_SALAWAT_MINUTE, 0).coerceIn(0, 59)
        var next = LocalDate.now().atTime(hour, minute)
        if (!next.isAfter(LocalDateTime.now())) next = next.plusDays(1)
        val triggerAt = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, SalawatReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        manager.cancel(pending)
        if (Build.VERSION.SDK_INT >= 31 && manager.canScheduleExactAlarms()) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    fun cancel(context: Context) {
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, SalawatReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        manager.cancel(pending)
        pending.cancel()
    }

    fun notify(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "تذكير الصلاة على النبي ﷺ",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "تذكير يومي اختياري بالصلاة على النبي ﷺ"
            }
            manager.createNotificationChannel(channel)
        }

        val openIntent = PendingIntent.getActivity(
            context,
            1002,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(context, CHANNEL_ID)
        } else {
            Notification.Builder(context)
        }
        manager.notify(
            NOTIFICATION_ID,
            builder
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("لا تنسَ الصلاة على النبي ﷺ")
                .setContentText("اللهم صلِّ وسلم وبارك على نبينا محمد.")
                .setContentIntent(openIntent)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_REMINDER)
                .build()
        )
    }
}

class SalawatReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(MainActivity.KEY_SALAWAT_REMINDER, false)) return

        // Queue the next daily reminder before posting the current notification.
        SalawatReminderScheduler.schedule(context)
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        SalawatReminderScheduler.notify(context)
    }
}

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prayer = intent?.getStringExtra(PrayerAlarmService.EXTRA_PRAYER) ?: "الصلاة"
        val service = Intent(context, PrayerAlarmService::class.java).apply {
            action = PrayerAlarmService.ACTION_PLAY
            putExtra(PrayerAlarmService.EXTRA_PRAYER, prayer)
        }
        try {
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(service)
            else context.startService(service)
        } catch (_: Exception) {
            // The app will try again with the next scheduled prayer.
        }
    }
}

class PrayerRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(MainActivity.KEY_NOTIFICATIONS, false)) return

        val pending = goAsync()
        Thread {
            try {
                val city = prefs.getString(MainActivity.KEY_CITY, "Blida") ?: "Blida"
                val latitude = prefs.getFloat(MainActivity.KEY_LATITUDE, Float.NaN)
                val longitude = prefs.getFloat(MainActivity.KEY_LONGITUDE, Float.NaN)
                val data = if (latitude.isFinite() && longitude.isFinite()) {
                    PrayerApi.fetch(latitude.toDouble(), longitude.toDouble(), city)
                } else {
                    PrayerApi.fetch(city)
                }
                prefs.edit().putString(MainActivity.KEY_PRAYER_CACHE, data.toJson()).apply()
                PrayerScheduler.schedule(context, data)
            } catch (_: Exception) {
                // Keep existing alarms; the app refreshes again on the next launch.
            } finally {
                pending.finish()
            }
        }.start()
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val refresh = Intent(context, PrayerRefreshReceiver::class.java)
        context.sendBroadcast(refresh)
        SalawatReminderScheduler.schedule(context)
    }
}

class PrayerAlarmService : Service() {
    private var player: MediaPlayer? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopAudio()
            stopForeground(true)
            stopSelf()
            return START_NOT_STICKY
        }

        val prayer = intent?.getStringExtra(EXTRA_PRAYER) ?: "الصلاة"
        PrayerCountdownNotifier.cancel(this)
        val notification = buildNotification(prayer)
        startForeground(NOTIFICATION_ID, notification)
        playAdhan()
        return START_NOT_STICKY
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "تنبيهات الأذان",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "إشعار عند دخول وقت الصلاة أثناء تشغيل الأذان"
                setSound(null, null)
                enableVibration(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(prayer: String): Notification {
        val stopIntent = Intent(this, PrayerAlarmService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(
            this,
            777,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openIntent = PendingIntent.getActivity(
            this,
            778,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("حان وقت " + prayer)
            .setContentText("حيّ على الصلاة")
            .setContentIntent(openIntent)
            .setCategory(Notification.CATEGORY_ALARM)
            .setOngoing(true)
            .setAutoCancel(false)
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_media_pause,
                    "إيقاف الأذان",
                    stopPending
                ).build()
            )
            .build()
    }

    private fun playAdhan() {
        stopAudio()
        try {
            val audio = MediaPlayer()
            player = audio
            audio.setWakeMode(applicationContext, android.os.PowerManager.PARTIAL_WAKE_LOCK)
            audio.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            val chosenUrl = getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
                .getString(MainActivity.KEY_ADHAN_URL, DEFAULT_ADHAN_URL) ?: DEFAULT_ADHAN_URL
            audio.setDataSource(chosenUrl)
            audio.setOnPreparedListener { it.start() }
            audio.setOnCompletionListener { stopSelf() }
            audio.setOnErrorListener { _, _, _ ->
                stopSelf()
                true
            }
            audio.prepareAsync()
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun stopAudio() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }

    override fun onDestroy() {
        stopAudio()
        stopForeground(true)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_PLAY = "com.athar.app.PLAY_ADHAN"
        const val ACTION_TEST = "com.athar.app.TEST_ADHAN"
        const val ACTION_STOP = "com.athar.app.STOP_ADHAN"
        const val EXTRA_PRAYER = "extra_prayer"
        const val EXTRA_TIME = "extra_time"
        private const val NOTIFICATION_ID = 501
        private const val CHANNEL_ID = "athar_adhan"
        private const val DEFAULT_ADHAN_URL =
            "https://upload.wikimedia.org/wikipedia/commons/7/7c/33937_ejaz215_call-to-prayer-from-the-prophet-s-mo.ogg"
    }
}
