package com.hiago.forja.timer

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hiago.forja.MainActivity
import com.hiago.forja.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Timer de descanso e notificação do treino, independentes da tela do app.
 * O fim do descanso é agendado no AlarmManager, então funciona com o app fechado
 * ou com a tela bloqueada. O estado fica salvo em SharedPreferences.
 */
object RestTimer {
    private const val PREFS = "forja_timer"
    private const val CH_WORKOUT = "treino"
    private const val CH_REST = "descanso_fim"
    private const val ID_WORKOUT = 1
    private const val ID_REST_DONE = 2

    const val ACTION_ALARM = "com.hiago.forja.REST_ALARM"
    const val ACTION_PLUS = "com.hiago.forja.REST_PLUS"
    const val ACTION_MINUS = "com.hiago.forja.REST_MINUS"
    const val ACTION_SKIP = "com.hiago.forja.REST_SKIP"

    /** Horário (relógio do sistema, ms) em que o descanso acaba; null = sem descanso rodando. */
    private val _endAt = MutableStateFlow<Long?>(null)
    val endAt: StateFlow<Long?> = _endAt.asStateFlow()

    private val _defaultSeconds = MutableStateFlow(90)
    val defaultSeconds: StateFlow<Int> = _defaultSeconds.asStateFlow()

    private var loaded = false

    fun init(ctx: Context) {
        if (loaded) return
        loaded = true
        val p = prefs(ctx)
        _defaultSeconds.value = p.getInt("default", 90)
        val end = p.getLong("endAt", 0L)
        _endAt.value = end.takeIf { it > System.currentTimeMillis() }
        createChannels(ctx)
    }

    /** Relê o descanso padrão salvo (depois de restaurar um backup). */
    fun reloadDefault(ctx: Context) {
        _defaultSeconds.value = prefs(ctx).getInt("default", 90)
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---------------- treino ativo ----------------

    /** Chamado sempre que o treino ativo muda (ou acaba, com title = null). */
    fun setWorkout(ctx: Context, title: String?, startTime: Long) {
        init(ctx)
        val p = prefs(ctx).edit()
        if (title == null) {
            p.remove("title").remove("start").apply()
            setEnd(ctx, null)
            NotificationManagerCompat.from(ctx).cancel(ID_WORKOUT)
            NotificationManagerCompat.from(ctx).cancel(ID_REST_DONE)
        } else {
            p.putString("title", title).putLong("start", startTime).apply()
            refresh(ctx)
        }
    }

    // ---------------- descanso ----------------

    fun start(ctx: Context, seconds: Int = _defaultSeconds.value) {
        init(ctx)
        NotificationManagerCompat.from(ctx).cancel(ID_REST_DONE)
        setEnd(ctx, System.currentTimeMillis() + seconds * 1000L)
    }

    /** Muda o padrão e, se houver descanso rodando, soma/subtrai do tempo restante. */
    fun adjust(ctx: Context, deltaSeconds: Int) {
        init(ctx)
        val d = (_defaultSeconds.value + deltaSeconds).coerceIn(15, 600)
        _defaultSeconds.value = d
        prefs(ctx).edit().putInt("default", d).apply()
        _endAt.value?.let { end ->
            val newEnd = end + deltaSeconds * 1000L
            setEnd(ctx, if (newEnd <= System.currentTimeMillis()) null else newEnd)
        }
    }

    fun skip(ctx: Context) {
        init(ctx)
        setEnd(ctx, null)
    }

    /** O alarme disparou: avisa e volta a notificação para o cronômetro do treino. */
    fun onAlarm(ctx: Context) {
        init(ctx)
        val end = _endAt.value ?: return
        if (end - System.currentTimeMillis() > 1500) { schedule(ctx, end); return } // alarme antigo
        setEnd(ctx, null)
        if (!notificationsAllowed(ctx)) vibrate(ctx) else showRestDone(ctx)
    }

    /** Usado pelo app aberto quando o tempo zera, caso o alarme atrase alguns segundos. */
    fun expireIfDue(ctx: Context) {
        val end = _endAt.value ?: return
        if (end <= System.currentTimeMillis()) onAlarm(ctx)
    }

    private fun setEnd(ctx: Context, end: Long?) {
        _endAt.value = end
        prefs(ctx).edit().putLong("endAt", end ?: 0L).apply()
        if (end != null) schedule(ctx, end) else cancelAlarm(ctx)
        refresh(ctx)
    }

    // ---------------- alarme ----------------

    private fun alarmIntent(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 10, Intent(ctx, RestReceiver::class.java).setAction(ACTION_ALARM),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun schedule(ctx: Context, end: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = alarmIntent(ctx)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        runCatching {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi)
        }
    }

    private fun cancelAlarm(ctx: Context) {
        ctx.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(ctx))
    }

    // ---------------- notificações ----------------

    fun notificationsAllowed(ctx: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    private fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CH_WORKOUT, "Treino em andamento", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Cronômetro do treino e do descanso"
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_REST, "Fim do descanso", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Avisa quando o descanso acaba"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 400)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            },
        )
    }

    private fun openApp(ctx: Context) = PendingIntent.getActivity(
        ctx, 0,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun action(ctx: Context, action: String, code: Int) = PendingIntent.getBroadcast(
        ctx, code, Intent(ctx, RestReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Atualiza a notificação fixa do treino (ou do descanso, se estiver rodando). */
    fun refresh(ctx: Context) {
        val p = prefs(ctx)
        val title = p.getString("title", null) ?: return
        val start = p.getLong("start", System.currentTimeMillis())
        if (!notificationsAllowed(ctx)) return
        val end = _endAt.value
        val b = NotificationCompat.Builder(ctx, CH_WORKOUT)
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openApp(ctx))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setColor(0xFFFF7A1A.toInt())
            .setShowWhen(true)
            .setUsesChronometer(true)
        if (end != null) {
            b.setContentTitle("Descanso")
                .setContentText(title)
                .setWhen(end)
                .setChronometerCountDown(true)
                .addAction(0, "-15s", action(ctx, ACTION_MINUS, 11))
                .addAction(0, "+15s", action(ctx, ACTION_PLUS, 12))
                .addAction(0, "Pular", action(ctx, ACTION_SKIP, 13))
        } else {
            b.setContentTitle(title)
                .setContentText("Treino em andamento · toque para voltar")
                .setWhen(start)
                .setChronometerCountDown(false)
        }
        runCatching { NotificationManagerCompat.from(ctx).notify(ID_WORKOUT, b.build()) }
    }

    private fun showRestDone(ctx: Context) {
        val n = NotificationCompat.Builder(ctx, CH_REST)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Descanso acabou")
            .setContentText("Hora da próxima série 💪")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setVibrate(longArrayOf(0, 400, 200, 400, 200, 400))
            .setColor(0xFFFF7A1A.toInt())
            .setContentIntent(openApp(ctx))
            .setAutoCancel(true)
            .setTimeoutAfter(60_000)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(ID_REST_DONE, n) }
    }

    @Suppress("DEPRECATION")
    private fun vibrate(ctx: Context) {
        val v = ctx.getSystemService(Vibrator::class.java) ?: return
        v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400), -1))
    }
}

class RestReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            RestTimer.ACTION_ALARM -> RestTimer.onAlarm(ctx)
            RestTimer.ACTION_PLUS -> RestTimer.adjust(ctx, 15)
            RestTimer.ACTION_MINUS -> RestTimer.adjust(ctx, -15)
            RestTimer.ACTION_SKIP -> RestTimer.skip(ctx)
        }
    }
}
