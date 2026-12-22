package com.hiago.forja.trainer

import android.content.Context
import android.content.SharedPreferences
import com.hiago.forja.generator.RoutineGenerator as RG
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
        /** como o plano foi gerado (para poder mudar as configurações e gerar de novo) */
        val input: RG.Input? = null,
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
            readInput(p),
        )
    }

    /** Relê o plano salvo (depois de restaurar um backup). */
    fun reload(ctx: Context) {
        loaded = false
        init(ctx)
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
                plan.input?.let { writeInput(this, it) }
            }
        }.apply()
    }

    private inline fun <reified T : Enum<T>> SharedPreferences.enumOr(key: String, def: T): T =
        getString(key, null)?.let { v -> enumValues<T>().firstOrNull { it.name == v } } ?: def

    private fun readInput(p: SharedPreferences): RG.Input? {
        if (!p.contains("in_goal")) return null
        return RG.Input(
            goal = p.enumOr("in_goal", RG.Goal.HYPERTROPHY),
            days = p.getInt("in_days", 4),
            split = p.getInt("in_split", 0),
            time = p.enumOr("in_time", RG.Time.MEDIUM),
            equip = p.enumOr("in_equip", RG.Equip.GYM),
            focus = p.enumOr("in_focus", RG.Focus.NONE),
            level = p.enumOr("in_level", RG.Level.INTERMEDIATE),
            rest = p.enumOr("in_rest", RG.Rest.MEDIUM),
            variety = p.enumOr("in_variety", RG.Variety.VARIED),
            cardio = p.getBoolean("in_cardio", false),
            excluded = p.getString("in_excluded", "").orEmpty().split("|").filter { it.isNotBlank() }.toSet(),
            injuries = p.getString("in_injuries", "").orEmpty().split("|").mapNotNull { v -> RG.Injury.entries.firstOrNull { it.name == v } }.toSet(),
        )
    }

    private fun writeInput(e: SharedPreferences.Editor, i: RG.Input) {
        e.putString("in_goal", i.goal.name).putInt("in_days", i.days).putInt("in_split", i.split)
            .putString("in_time", i.time.name).putString("in_equip", i.equip.name).putString("in_focus", i.focus.name)
            .putString("in_level", i.level.name).putString("in_rest", i.rest.name).putString("in_variety", i.variety.name)
            .putBoolean("in_cardio", i.cardio).putString("in_excluded", i.excluded.joinToString("|"))
            .putString("in_injuries", i.injuries.joinToString("|") { it.name })
    }
}
