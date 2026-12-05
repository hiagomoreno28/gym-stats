package com.hiago.forja.share

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import com.hiago.forja.ForjaApp

/**
 * Dados do Forja só para leitura, para o app Desempenho (mesma chave de assinatura).
 * Protegido pela permissão de assinatura com.hiago.forja.permission.LER_DADOS: só apps
 * assinados com a chave do Forja conseguem ler. Nunca escreve nada.
 *
 * content://com.hiago.forja.dados/treinos?desde=<epoch ms>
 *   _id, titulo, inicio (epoch ms), fim (epoch ms), series (séries feitas)
 * content://com.hiago.forja.dados/peso?desde=<epoch ms>
 *   _id, data (epoch ms), peso (kg)
 */
class ForjaProvider : ContentProvider() {
    companion object {
        const val AUTHORITY = "com.hiago.forja.dados"
        private const val TREINOS = 1
        private const val PESO = 2
        private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(AUTHORITY, "treinos", TREINOS)
            addURI(AUTHORITY, "peso", PESO)
        }
        val TREINO_COLS = arrayOf("_id", "titulo", "inicio", "fim", "series")
        val PESO_COLS = arrayOf("_id", "data", "peso")
    }

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val app = context?.applicationContext as? ForjaApp ?: return null
        val since = uri.getQueryParameter("desde")?.toLongOrNull() ?: 0L
        val db = app.db.openHelper.readableDatabase
        return when (matcher.match(uri)) {
            TREINOS -> copy(
                db.query(
                    "SELECT w.id, w.title, w.startTime, w.endTime, " +
                        "(SELECT COUNT(*) FROM workout_sets s WHERE s.workoutId = w.id AND s.done = 1) " +
                        "FROM workouts w WHERE w.endTime IS NOT NULL AND w.startTime >= ? ORDER BY w.startTime",
                    arrayOf<Any>(since),
                ),
                TREINO_COLS,
            )
            PESO -> copy(
                db.query(
                    "SELECT id, date, weightKg FROM body_logs WHERE weightKg IS NOT NULL AND date >= ? ORDER BY date",
                    arrayOf<Any>(since),
                ),
                PESO_COLS,
            )
            else -> null
        }
    }

    /** Copia para um MatrixCursor com nomes de coluna estáveis (o esquema interno pode mudar). */
    private fun copy(c: Cursor, cols: Array<String>): Cursor = c.use {
        val out = MatrixCursor(cols, it.count)
        while (it.moveToNext()) {
            out.addRow(
                Array<Any?>(cols.size) { i ->
                    when (it.getType(i)) {
                        Cursor.FIELD_TYPE_NULL -> null
                        Cursor.FIELD_TYPE_INTEGER -> it.getLong(i)
                        Cursor.FIELD_TYPE_FLOAT -> it.getDouble(i)
                        else -> it.getString(i)
                    }
                },
            )
        }
        out
    }

    override fun getType(uri: Uri): String? = when (matcher.match(uri)) {
        TREINOS -> "vnd.android.cursor.dir/vnd.$AUTHORITY.treino"
        PESO -> "vnd.android.cursor.dir/vnd.$AUTHORITY.peso"
        else -> null
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException("só leitura")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("só leitura")
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("só leitura")
}
