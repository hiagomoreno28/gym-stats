package com.hiago.forja.goals

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.hiago.forja.ForjaApp
import com.hiago.forja.MainActivity
import com.hiago.forja.R
import com.hiago.forja.timer.RestTimer
import com.hiago.forja.toLocalDate
import com.hiago.forja.weekStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Meta semanal e lembrete diário. Guardados em SharedPreferences. */
object Goals {
    data class Settings(val target: Int = 3, val reminder: Boolean = false, val hour: Int = 18, val minute: Int = 0)

    private const val PREFS = "forja_goals"
    private const val CHANNEL = "lembretes"
    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()
    private var loaded = false

    fun init(ctx: Context) {
        if (loaded) return
        loaded = true
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _settings.value = Settings(p.getInt("target", 3), p.getBoolean("reminder", false), p.getInt("hour", 18), p.getInt("minute", 0))
        ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL, "Lembretes de treino", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Lembra de treinar quando a meta da semana ainda não foi batida"
            },
        )
        if (_settings.value.reminder) schedule(ctx)
    }

    /** Relê os ajustes salvos (depois de restaurar um backup). */
    fun reload(ctx: Context) {
        loaded = false
        init(ctx)
        if (!_settings.value.reminder) cancel(ctx)
    }

    fun update(ctx: Context, s: Settings) {
        init(ctx)
        val clean = s.copy(target = s.target.coerceIn(1, 7))
        _settings.value = clean
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("target", clean.target).putBoolean("reminder", clean.reminder)
            .putInt("hour", clean.hour).putInt("minute", clean.minute).apply()
        if (clean.reminder) schedule(ctx) else cancel(ctx)
    }

    // ---------------- cálculos ----------------

    data class WeekStatus(val done: Int, val target: Int, val trainedDays: Set<LocalDate>, val streak: Int)

    fun status(startTimes: List<Long>, target: Int, today: LocalDate = LocalDate.now()): WeekStatus {
        val days = startTimes.map { it.toLocalDate() }
        val perWeek = days.groupBy { weekStart(it) }.mapValues { it.value.size }
        val thisWeek = weekStart(today)
        val done = perWeek[thisWeek] ?: 0
        // sequência de semanas batendo a meta (a semana atual só conta se já bateu)
        var w = if (done >= target) thisWeek else thisWeek.minusWeeks(1)
        var streak = 0
        while ((perWeek[w] ?: 0) >= target) { streak++; w = w.minusWeeks(1) }
        val trained = days.filter { weekStart(it) == thisWeek }.toSet()
        return WeekStatus(done, target, trained, streak)
    }

    // ---------------- lembrete ----------------

    private fun pending(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 30, Intent(ctx, ReminderReceiver::class.java).setAction("com.hiago.forja.REMINDER"),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun schedule(ctx: Context) {
        val s = _settings.value
        var next = LocalDateTime.of(LocalDate.now(), LocalTime.of(s.hour, s.minute))
        if (!next.isAfter(LocalDateTime.now())) next = next.plusDays(1)
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        ctx.getSystemService(AlarmManager::class.java)?.setInexactRepeating(
            AlarmManager.RTC_WAKEUP, at, AlarmManager.INTERVAL_DAY, pending(ctx),
        )
    }

    fun cancel(ctx: Context) {
        ctx.getSystemService(AlarmManager::class.java)?.cancel(pending(ctx))
    }

    /** Decide se lembra hoje: meta da semana ainda aberta, sem treino hoje e ainda dá tempo na semana. */
    suspend fun checkAndNotify(ctx: Context) {
        init(ctx)
        val s = _settings.value
        if (!s.reminder || !RestTimer.notificationsAllowed(ctx)) return
        val times = (ctx.applicationContext as ForjaApp).db.dao().finishedStartTimesOnce()
        val st = status(times, s.target)
        val today = LocalDate.now()
        if (st.done >= s.target || today in st.trainedDays) return
        val missing = s.target - st.done
        val daysLeft = 7 - (today.dayOfWeek.value - 1) // incluindo hoje
        if (missing > daysLeft) return // não dá mais para bater, não enche o saco
        val text = if (missing == 1) "Falta 1 treino para bater a meta da semana." else "Faltam $missing treinos para bater a meta da semana."
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Bora treinar? 💪")
            .setContentText(text)
            .setColor(0xFFFF7A1A.toInt())
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(ctx, 31, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
            )
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(3, n) }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Goals.init(ctx) // reagenda se o lembrete estiver ligado
            return
        }
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { Goals.checkAndNotify(ctx) } finally { result.finish() }
        }
    }
}
