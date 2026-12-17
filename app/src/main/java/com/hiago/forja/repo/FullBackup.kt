package com.hiago.forja.repo

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import androidx.room.withTransaction
import com.hiago.forja.data.ForjaDatabase
import org.json.JSONArray
import org.json.JSONObject

/**
 * Backup completo do Forja num arquivo JSON: todas as tabelas do banco (treinos, séries, exercícios
 * com nota e descanso, rotinas, medições) e os ajustes (meta semanal e lembrete, plano do Trainer,
 * descanso padrão). Restaurar troca tudo o que existe pelo conteúdo do arquivo.
 *
 * As tabelas são copiadas coluna a coluna, sem depender das classes do app, então um backup de uma
 * versão antiga continua restaurando numa versão nova (colunas novas ficam com o valor padrão).
 */
class FullBackup(private val db: ForjaDatabase, private val context: Context, private val clock: () -> Long = System::currentTimeMillis) {

    data class Summary(val workouts: Int, val sets: Int, val exercises: Int, val routines: Int, val bodyLogs: Int) {
        override fun toString() =
            "$workouts treinos, $sets séries, $exercises exercícios, $routines rotinas e $bodyLogs medições"
    }

    suspend fun export(): String = db.withTransaction {
        val sql = db.openHelper.writableDatabase
        val tables = JSONObject()
        for (t in TABLES) {
            val rows = JSONArray()
            sql.query("SELECT * FROM `$t` ORDER BY id").use { c ->
                while (c.moveToNext()) rows.put(row(c))
            }
            tables.put(t, rows)
        }
        val prefs = JSONObject()
        for ((file, keys) in PREFS) prefs.put(file, prefsToJson(file, keys))
        JSONObject()
            .put("app", "forja")
            .put("format", FORMAT)
            .put("dbVersion", sql.version)
            .put("createdAt", clock())
            .put("tables", tables)
            .put("prefs", prefs)
            .toString()
    }

    /** Lê o arquivo sem gravar nada: serve para mostrar o que tem nele antes de restaurar. */
    fun inspect(json: String): Summary {
        val tables = parse(json).getJSONObject("tables")
        fun n(t: String) = tables.optJSONArray(t)?.length() ?: 0
        return Summary(n("workouts"), n("workout_sets"), n("exercises"), n("routines"), n("body_logs"))
    }

    /** Apaga tudo e grava o conteúdo do backup. Se algo der errado no meio, nada muda (transação). */
    suspend fun restore(json: String): Summary {
        val root = parse(json)
        val tables = root.getJSONObject("tables")
        db.withTransaction {
            val sql = db.openHelper.writableDatabase
            // filhos primeiro ao apagar, pais primeiro ao gravar (chaves estrangeiras)
            for (t in TABLES.reversed()) sql.execSQL("DELETE FROM `$t`")
            for (t in TABLES) {
                val rows = tables.optJSONArray(t) ?: continue
                val columns = columnsOf(t)
                for (i in 0 until rows.length()) {
                    val r = rows.getJSONObject(i)
                    val cv = ContentValues()
                    for (k in r.keys()) {
                        if (k !in columns) continue
                        when (val v = r.get(k)) {
                            JSONObject.NULL -> cv.putNull(k)
                            is Int -> cv.put(k, v.toLong())
                            is Long -> cv.put(k, v)
                            is Number -> cv.put(k, v.toDouble())
                            is Boolean -> cv.put(k, if (v) 1L else 0L)
                            else -> cv.put(k, v.toString())
                        }
                    }
                    sql.insert(t, android.database.sqlite.SQLiteDatabase.CONFLICT_ABORT, cv)
                }
            }
        }
        root.optJSONObject("prefs")?.let { prefs ->
            for ((file, keys) in PREFS) prefs.optJSONObject(file)?.let { jsonToPrefs(file, keys, it) }
        }
        return inspect(json)
    }

    private fun parse(json: String): JSONObject {
        val root = runCatching { JSONObject(json) }.getOrNull()
        require(root != null && root.optString("app") == "forja" && root.has("tables")) {
            "Este arquivo não é um backup completo do Forja."
        }
        require(root.optInt("format", 1) <= FORMAT) { "Este backup é de uma versão mais nova do Forja. Atualize o app." }
        return root
    }

    private fun columnsOf(table: String): Set<String> =
        db.openHelper.writableDatabase.query("PRAGMA table_info(`$table`)").use { c ->
            val i = c.getColumnIndexOrThrow("name")
            buildSet { while (c.moveToNext()) add(c.getString(i)) }
        }

    private fun row(c: Cursor): JSONObject {
        val o = JSONObject()
        for (i in 0 until c.columnCount) {
            val name = c.getColumnName(i)
            when (c.getType(i)) {
                Cursor.FIELD_TYPE_NULL -> o.put(name, JSONObject.NULL)
                Cursor.FIELD_TYPE_INTEGER -> o.put(name, c.getLong(i))
                Cursor.FIELD_TYPE_FLOAT -> o.put(name, c.getDouble(i))
                else -> o.put(name, c.getString(i))
            }
        }
        return o
    }

    private fun prefsToJson(file: String, keys: Set<String>?): JSONObject {
        val o = JSONObject()
        for ((k, v) in context.getSharedPreferences(file, Context.MODE_PRIVATE).all) {
            if (keys != null && k !in keys) continue
            val type = when (v) {
                is Int -> "int"
                is Long -> "long"
                is Float -> "float"
                is Boolean -> "bool"
                is String -> "string"
                else -> continue
            }
            o.put(k, JSONObject().put("t", type).put("v", v))
        }
        return o
    }

    private fun jsonToPrefs(file: String, keys: Set<String>?, o: JSONObject) {
        val e = context.getSharedPreferences(file, Context.MODE_PRIVATE).edit()
        if (keys == null) e.clear() else keys.forEach { e.remove(it) }
        for (k in o.keys()) {
            if (keys != null && k !in keys) continue
            val item = o.optJSONObject(k) ?: continue
            when (item.optString("t")) {
                "int" -> e.putInt(k, item.getInt("v"))
                "long" -> e.putLong(k, item.getLong("v"))
                "float" -> e.putFloat(k, item.getDouble("v").toFloat())
                "bool" -> e.putBoolean(k, item.getBoolean("v"))
                "string" -> e.putString(k, item.getString("v"))
            }
        }
        e.commit()
    }

    companion object {
        const val FORMAT = 1
        /** Em ordem de dependência: quem é referenciado vem antes. */
        val TABLES = listOf("exercises", "routines", "routine_exercises", "workouts", "workout_sets", "body_logs")
        /** Arquivos de ajustes e quais chaves vão no backup (null = todas). Do timer, só o descanso padrão. */
        val PREFS: Map<String, Set<String>?> = mapOf(
            "forja_goals" to null,
            "forja_trainer" to null,
            "forja_timer" to setOf("default"),
        )
    }
}
