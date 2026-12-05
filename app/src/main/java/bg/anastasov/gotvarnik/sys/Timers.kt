package bg.anastasov.gotvarnik.sys

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import bg.anastasov.gotvarnik.MainActivity
import bg.anastasov.gotvarnik.R
import org.json.JSONArray
import org.json.JSONObject

data class CookTimer(val id: Int, val label: String, val endAt: Long, val total: Int)

/** Таймери при готвене: AlarmManager + известие, работят и при заключен телефон. */
object Timers {
    private const val CH_ALARM = "timer_done"
    private const val CH_RUN = "timer_run"
    private const val PREF = "timers"

    fun list(ctx: Context): List<CookTimer> {
        val raw = ctx.getSharedPreferences(PREF, 0).getString("list", "[]") ?: "[]"
        val a = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return (0 until a.length()).map { a.getJSONObject(it) }.map { CookTimer(it.getInt("id"), it.getString("label"), it.getLong("endAt"), it.optInt("total")) }
    }

    private fun save(ctx: Context, l: List<CookTimer>) {
        val a = JSONArray(l.map { JSONObject().put("id", it.id).put("label", it.label).put("endAt", it.endAt).put("total", it.total) })
        ctx.getSharedPreferences(PREF, 0).edit().putString("list", a.toString()).apply()
    }

    private fun channels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CH_ALARM) == null) {
            nm.createNotificationChannel(NotificationChannel(CH_ALARM, "Таймер изтече", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Звъни, когато таймерът в режим „Готвя“ изтече"
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                enableVibration(true); vibrationPattern = longArrayOf(0, 600, 300, 600, 300, 600)
            })
        }
        if (nm.getNotificationChannel(CH_RUN) == null) {
            nm.createNotificationChannel(NotificationChannel(CH_RUN, "Таймер върви", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun pending(ctx: Context, t: CookTimer): PendingIntent =
        PendingIntent.getBroadcast(ctx, t.id, Intent(ctx, TimerReceiver::class.java).putExtra("id", t.id).putExtra("label", t.label),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun openApp(ctx: Context): PendingIntent =
        PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)

    fun canNotify(ctx: Context) = Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun start(ctx: Context, label: String, seconds: Int): CookTimer {
        val t = CookTimer((System.currentTimeMillis() % 1_000_000).toInt() + 1000, label, System.currentTimeMillis() + seconds * 1000L, seconds)
        save(ctx, list(ctx) + t)
        schedule(ctx, t)
        return t
    }

    fun schedule(ctx: Context, t: CookTimer) {
        channels(ctx)
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = pending(ctx, t)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exact) am.setAlarmClock(AlarmManager.AlarmClockInfo(t.endAt, openApp(ctx)), pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.endAt, pi)
        // известие с обратно броене на заключения екран
        if (canNotify(ctx)) {
            val n = android.app.Notification.Builder(ctx, CH_RUN)
                .setSmallIcon(R.drawable.ic_launcher_mono).setContentTitle("⏱ ${t.label}")
                .setContentText("Таймерът върви").setWhen(t.endAt).setShowWhen(true)
                .setUsesChronometer(true).setChronometerCountDown(true).setOngoing(true)
                .setContentIntent(openApp(ctx)).setVisibility(android.app.Notification.VISIBILITY_PUBLIC).build()
            ctx.getSystemService(NotificationManager::class.java).notify(t.id, n)
        }
    }

    fun cancel(ctx: Context, id: Int) {
        val t = list(ctx).firstOrNull { it.id == id } ?: return
        ctx.getSystemService(AlarmManager::class.java).cancel(pending(ctx, t))
        ctx.getSystemService(NotificationManager::class.java).cancel(id)
        save(ctx, list(ctx).filter { it.id != id })
    }

    fun fire(ctx: Context, id: Int, label: String) {
        save(ctx, list(ctx).filter { it.id != id })
        channels(ctx)
        if (!canNotify(ctx)) return
        val n = android.app.Notification.Builder(ctx, CH_ALARM)
            .setSmallIcon(R.drawable.ic_launcher_mono).setContentTitle("Времето изтече!")
            .setContentText(label).setCategory(android.app.Notification.CATEGORY_ALARM)
            .setAutoCancel(true).setContentIntent(openApp(ctx)).setVisibility(android.app.Notification.VISIBILITY_PUBLIC)
            .build().apply { flags = flags or android.app.Notification.FLAG_INSISTENT }
        ctx.getSystemService(NotificationManager::class.java).notify(id, n)
    }

    /** След рестарт на телефона. */
    fun reschedule(ctx: Context) {
        val now = System.currentTimeMillis()
        list(ctx).forEach { if (it.endAt > now) schedule(ctx, it) else fire(ctx, it.id, it.label) }
    }
}

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        when (i.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> Timers.reschedule(ctx)
            else -> Timers.fire(ctx, i.getIntExtra("id", 0), i.getStringExtra("label") ?: "Таймер")
        }
        TimerBus.changed?.invoke()
    }
}

/** Приложението слуша тук, за да махне изтеклия таймер от екрана. */
object TimerBus { @Volatile var changed: (() -> Unit)? = null }
