package com.hiago.forja.trainer

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Plano do Trainer: quais rotinas fazem parte, em ordem, e como foi gerado. Guardado em SharedPreferences. */
object TrainerStore {
    data class Plan(
        val routineIds: List<Long>,
        val split: String,
        val goal: String,
        val days: Int,
        val startedAt: Long,
        val weeks: Int = 8,
    )

    private const val PREFS = "forja_trainer"
    private val _plan = MutableStateFlow<Plan?>(null)
    val plan: StateFlow<Plan?> = _plan.asStateFlow()
    private var loaded = false

    fun init(ctx: Context) {
        if (loaded) return
        loaded = true
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ids = p.getString("ids", "").orEmpty().split(",").mapNotNull { it.trim().toLongOrNull() }
        _plan.value = if (ids.isEmpty()) null else Plan(
            ids, p.getString("split", "").orEmpty(), p.getString("goal", "").orEmpty(),
            p.getInt("days", ids.size), p.getLong("start", System.currentTimeMillis()), p.getInt("weeks", 8),
        )
    }

    fun save(ctx: Context, plan: Plan?) {
        init(ctx)
        _plan.value = plan
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            if (plan == null) clear() else {
                putString("ids", plan.routineIds.joinToString(","))
                putString("split", plan.split)
                putString("goal", plan.goal)
                putInt("days", plan.days)
                putLong("start", plan.startedAt)
                putInt("weeks", plan.weeks)
            }
        }.apply()
    }
}
