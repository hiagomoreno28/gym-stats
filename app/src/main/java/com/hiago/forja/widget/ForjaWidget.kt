package com.hiago.forja.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.hiago.forja.ForjaApp
import com.hiago.forja.MainActivity
import com.hiago.forja.R
import com.hiago.forja.goals.Goals
import com.hiago.forja.toLocalDate
import com.hiago.forja.weekStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Widget da tela inicial: semana de treinos, sequência e botão para treinar. */
class ForjaWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, manager: AppWidgetManager, ids: IntArray) {
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { refresh(ctx) } finally { result.finish() }
        }
    }

    companion object {
        const val EXTRA_ACTION = "forja_widget_action"
        const val EXTRA_ID = "forja_widget_id"
        const val ACTION_CONTINUE = "continuar"
        const val ACTION_ROUTINE = "rotina"
        const val ACTION_EMPTY = "livre"

        private val dayIds = intArrayOf(R.id.day0, R.id.day1, R.id.day2, R.id.day3, R.id.day4, R.id.day5, R.id.day6)

        /** Redesenha todos os widgets com os dados atuais do banco. */
        suspend fun refresh(ctx: Context) {
            val app = ctx.applicationContext as ForjaApp
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, ForjaWidget::class.java))
            if (ids.isEmpty()) return
            val views = runCatching { build(app) }.getOrElse { fallback(app) }
            manager.updateAppWidget(ids, views)
        }

        private fun openIntent(ctx: Context, code: Int, action: String?, id: Long = 0): PendingIntent {
            val i = Intent(ctx, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if (action != null) i.putExtra(EXTRA_ACTION, action).putExtra(EXTRA_ID, id)
            return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        private fun fallback(app: ForjaApp) = RemoteViews(app.packageName, R.layout.widget_forja).apply {
            setTextViewText(R.id.week, "Forja")
            setTextViewText(R.id.action, "Abrir")
            setOnClickPendingIntent(R.id.widget_root, openIntent(app, 40, null))
            setOnClickPendingIntent(R.id.action, openIntent(app, 40, null))
        }

        private suspend fun build(app: ForjaApp): RemoteViews {
            Goals.init(app)
            val dao = app.db.dao()
            val target = Goals.settings.value.target
            val today = LocalDate.now()
            val st = Goals.status(dao.finishedStartTimesOnce(), target, today)
            val v = RemoteViews(app.packageName, R.layout.widget_forja)

            // cabeçalho
            v.setTextViewText(R.id.streak, if (st.streak > 0) "🔥 ${st.streak} ${if (st.streak == 1) "semana" else "semanas"}" else "")
            v.setTextViewText(
                R.id.week,
                if (st.done >= target) "Meta batida! ${st.done} de $target treinos" else "${st.done} de $target treinos na semana",
            )

            // bolinhas da semana (segunda a domingo)
            val monday = weekStart(today)
            for (i in 0 until 7) {
                val d = monday.plusDays(i.toLong())
                val bg = when {
                    d in st.trainedDays -> R.drawable.widget_day_on
                    d == today -> R.drawable.widget_day_today
                    else -> R.drawable.widget_day_off
                }
                v.setInt(dayIds[i], "setBackgroundResource", bg)
                v.setTextColor(dayIds[i], if (d in st.trainedDays) 0xFF1B1B1F.toInt() else if (d.isAfter(today)) 0xFF6E6E76.toInt() else 0xFFB8B8C0.toInt())
            }

            // linha de baixo e botão
            val active = dao.activeWorkoutOnce()
            if (active != null) {
                v.setTextViewText(R.id.last, "Em andamento:")
                v.setViewVisibility(R.id.chrono, View.VISIBLE)
                val elapsed = System.currentTimeMillis() - active.startTime
                v.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() - elapsed, null, true)
                v.setTextViewText(R.id.action, "▶  Continuar ${active.title}")
                v.setOnClickPendingIntent(R.id.action, openIntent(app, 41, ACTION_CONTINUE, active.id))
            } else {
                v.setViewVisibility(R.id.chrono, View.GONE)
                v.setChronometer(R.id.chrono, SystemClock.elapsedRealtime(), null, false)
                val last = dao.lastFinishedWorkoutOnce()
                v.setTextViewText(R.id.last, if (last == null) "Nenhum treino ainda" else "Último: ${last.title} · ${ago(last.startTime.toLocalDate(), today)}")
                val next = nextRoutine(app)
                if (next != null) {
                    v.setTextViewText(R.id.action, "▶  Começar ${next.name}")
                    v.setOnClickPendingIntent(R.id.action, openIntent(app, 42, ACTION_ROUTINE, next.id))
                } else {
                    v.setTextViewText(R.id.action, "▶  Treino livre")
                    v.setOnClickPendingIntent(R.id.action, openIntent(app, 43, ACTION_EMPTY))
                }
            }
            v.setOnClickPendingIntent(R.id.widget_root, openIntent(app, 40, null))
            return v
        }

        /** Próxima rotina na ordem alfabética, depois da última que foi treinada. */
        private suspend fun nextRoutine(app: ForjaApp): com.hiago.forja.data.Routine? {
            val dao = app.db.dao()
            val routines = dao.allRoutinesOnce().sortedBy { it.name.lowercase() }
            if (routines.isEmpty()) return null
            val lastId = dao.lastRoutineWorkoutOnce()?.routineId
            val idx = routines.indexOfFirst { it.id == lastId }
            return if (idx < 0) routines.first() else routines[(idx + 1) % routines.size]
        }

        private fun ago(d: LocalDate, today: LocalDate): String = when (val n = ChronoUnit.DAYS.between(d, today)) {
            0L -> "hoje"
            1L -> "ontem"
            else -> "há $n dias"
        }
    }
}
