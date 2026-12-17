package com.hiago.forja.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.hiago.forja.data.ForjaDatabase
import com.hiago.forja.repo.FullBackup
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Backup automático: uma vez por semana grava o backup completo numa pasta que a pessoa escolheu
 * (pode ser uma pasta sincronizada com o Google Drive, por exemplo) e mantém só os últimos [KEEP].
 * Roda quando o app abre e quando um treino é finalizado, se já passou uma semana do último.
 */
object AutoBackup {
    data class State(val folder: Uri? = null, val folderName: String = "", val lastAt: Long = 0L, val lastError: String = "")

    const val INTERVAL_MS = 7L * 24 * 60 * 60 * 1000
    const val KEEP = 8
    const val PREFIX = "forja-backup-"
    private const val PREFS = "forja"
    private val nameFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()
    private val lock = Mutex()

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        val p = prefs(ctx)
        val folder = p.getString("auto_backup_uri", null)?.let(Uri::parse)
        _state.value = State(folder, p.getString("auto_backup_name", "").orEmpty(), p.getLong("auto_backup_last", 0L), p.getString("auto_backup_error", "").orEmpty())
    }

    /** Guarda a pasta escolhida (ACTION_OPEN_DOCUMENT_TREE) com permissão permanente. null desliga. */
    fun setFolder(ctx: Context, tree: Uri?) {
        val old = _state.value.folder
        if (old != null && old != tree) runCatching {
            ctx.contentResolver.releasePersistableUriPermission(old, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        if (tree != null) {
            ctx.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        val name = tree?.let { folderName(ctx, it) }.orEmpty()
        prefs(ctx).edit()
            .putString("auto_backup_uri", tree?.toString())
            .putString("auto_backup_name", name)
            .putLong("auto_backup_last", 0L)
            .remove("auto_backup_error")
            .apply()
        _state.value = State(tree, name, 0L)
    }

    fun isDue(now: Long = System.currentTimeMillis()): Boolean {
        val s = _state.value
        return s.folder != null && now - s.lastAt >= INTERVAL_MS
    }

    /** Faz o backup se já passou uma semana. Nunca lança erro: guarda a mensagem para mostrar na tela. */
    suspend fun runIfDue(ctx: Context, db: ForjaDatabase) {
        if (isDue()) runCatching { runNow(ctx, db) }
    }

    /** Grava o backup agora na pasta escolhida e devolve o nome do arquivo. */
    suspend fun runNow(ctx: Context, db: ForjaDatabase): String = lock.withLock {
        val tree = _state.value.folder ?: error("Escolha uma pasta para o backup automático.")
        try {
            val now = System.currentTimeMillis()
            val name = PREFIX + nameFmt.format(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())) + ".json"
            val json = FullBackup(db, ctx).export()
            val cr = ctx.contentResolver
            val dir = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            // mesmo dia: substitui o arquivo
            children(ctx, tree).filter { it.second == name }.forEach { DocumentsContract.deleteDocument(cr, it.first) }
            val doc = DocumentsContract.createDocument(cr, dir, "application/json", name)
                ?: error("Não consegui criar o arquivo na pasta.")
            cr.openOutputStream(doc, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)) } ?: error("Não consegui gravar o arquivo.")
            // mantém só os mais recentes
            children(ctx, tree).filter { it.second.startsWith(PREFIX) && it.second.endsWith(".json") }
                .sortedByDescending { it.second }
                .drop(KEEP)
                .forEach { runCatching { DocumentsContract.deleteDocument(cr, it.first) } }
            prefs(ctx).edit().putLong("auto_backup_last", now).remove("auto_backup_error").apply()
            _state.value = _state.value.copy(lastAt = now, lastError = "")
            name
        } catch (e: Exception) {
            val msg = e.message ?: e.javaClass.simpleName
            prefs(ctx).edit().putString("auto_backup_error", msg).apply()
            _state.value = _state.value.copy(lastError = msg)
            throw e
        }
    }

    /** (uri, nome) de cada arquivo da pasta. */
    private fun children(ctx: Context, tree: Uri): List<Pair<Uri, String>> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val cols = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        return ctx.contentResolver.query(uri, cols, null, null, null)?.use { c ->
            buildList {
                while (c.moveToNext()) add(DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)) to c.getString(1).orEmpty())
            }
        }.orEmpty()
    }

    private fun folderName(ctx: Context, tree: Uri): String = runCatching {
        val doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        ctx.contentResolver.query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: DocumentsContract.getTreeDocumentId(tree).substringAfterLast(':').ifBlank { "pasta escolhida" }
}
