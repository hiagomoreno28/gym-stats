package com.hiago.forja.share

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.provider.MediaStore
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.hiago.forja.MainViewModel
import com.hiago.forja.fmtDate
import com.hiago.forja.fmtDuration
import com.hiago.forja.fmtTime
import com.hiago.forja.fmtVolume
import java.io.File

/** Desenha a imagem do treino para compartilhar (feito à mão com Canvas, sem nada externo). */
object ShareCard {
    enum class Format(val label: String, val w: Int, val h: Int) {
        FEED("Feed 4:5", 1080, 1350),
        STORY("Story 9:16", 1080, 1920),
    }

    private const val ORANGE = 0xFFFF7A1A.toInt()
    private const val GOLD = 0xFFFFC23D.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val MUTED = 0xFFA8A8B0.toInt()
    private const val PANEL = 0xFF26262C.toInt()

    private fun paint(size: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun fit(text: String, p: TextPaint, width: Float) =
        TextUtils.ellipsize(text, p, width, TextUtils.TruncateAt.END).toString()

    fun render(r: MainViewModel.WorkoutReport, format: Format): Bitmap {
        val w = format.w.toFloat()
        val h = format.h.toFloat()
        val bmp = Bitmap.createBitmap(format.w, format.h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        // fundo escuro com um brilho laranja no canto
        c.drawRect(0f, 0f, w, h, Paint().apply {
            shader = LinearGradient(0f, 0f, w * 0.4f, h, 0xFF2B1A0F.toInt(), 0xFF141417.toInt(), Shader.TileMode.CLAMP)
        })
        c.drawCircle(w * 0.95f, h * 0.02f, w * 0.55f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(
                w * 0.95f, h * 0.02f, w * 0.55f, 0x55FF7A1A, 0x00FF7A1A, Shader.TileMode.CLAMP,
            )
        })

        val m = 80f
        val inner = w - 2 * m
        val story = format == Format.STORY
        var y = if (story) 200f else 110f

        // marca e data
        val brand = paint(34f, ORANGE, bold = true).apply { letterSpacing = 0.25f }
        c.drawText("FORJA", m, y, brand)
        val dateP = paint(30f, MUTED)
        val date = "${fmtDate(r.workout.startTime)} · ${fmtTime(r.workout.startTime)}"
        c.drawText(fit(date, dateP, inner * 0.7f), w - m - dateP.measureText(fit(date, dateP, inner * 0.7f)), y, dateP)

        // título
        y += 110f
        val titleP = paint(if (r.workout.title.length > 18) 68f else 84f, WHITE, bold = true)
        c.drawText(fit(r.workout.title, titleP, inner), m, y, titleP)

        // grupos musculares
        val groups = r.exercises.groupBy { it.group }.entries
            .sortedByDescending { e -> e.value.sumOf { it.sets } }.map { it.key }.filter { it != "Outros" }.take(4)
        if (groups.isNotEmpty()) {
            y += 64f
            c.drawText(fit(groups.joinToString("  •  "), paint(32f, ORANGE), inner), m, y, paint(32f, ORANGE))
        }

        // três números grandes
        y += 50f
        val gap = 24f
        val boxW = (inner - 2 * gap) / 3
        val boxH = 180f
        val stats = listOf("Duração" to fmtDuration(r.durationMs), "Volume" to fmtVolume(r.volume), "Séries" to r.sets.toString())
        val panel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PANEL }
        stats.forEachIndexed { i, (label, value) ->
            val x = m + i * (boxW + gap)
            c.drawRoundRect(RectF(x, y, x + boxW, y + boxH), 32f, 32f, panel)
            c.drawText(label, x + 32f, y + 62f, paint(30f, MUTED))
            val vp = paint(56f, WHITE, bold = true)
            c.drawText(fit(value, vp, boxW - 48f), x + 32f, y + 140f, vp)
        }
        y += boxH

        // faixa de recordes
        if (r.recordCount > 0) {
            y += 32f
            val bandH = 110f
            c.drawRoundRect(RectF(m, y, w - m, y + bandH), 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFC23D })
            val txt = if (r.recordCount == 1) "🏆  1 recorde novo" else "🏆  ${r.recordCount} recordes novos"
            c.drawText(txt, m + 36f, y + 70f, paint(44f, GOLD, bold = true))
            y += bandH
        }

        // exercícios
        y += 80f
        c.drawText("EXERCÍCIOS", m, y, paint(30f, MUTED, bold = true).apply { letterSpacing = 0.15f })
        y += 24f
        val footerTop = h - (if (story) 230f else 120f)
        val rowH = 74f
        val maxRows = ((footerTop - y - 20f) / rowH).toInt().coerceAtLeast(1)
        val shown = if (r.exercises.size > maxRows) r.exercises.take(maxRows - 1) else r.exercises
        val nameP = paint(38f, WHITE, bold = true)
        val detailP = paint(32f, MUTED)
        val line = Paint().apply { color = 0x22FFFFFF }
        shown.forEach { e ->
            y += rowH
            val detail = "${e.sets}× · ${e.bestSet}"
            val detailW = detailP.measureText(detail)
            val trophyW = if (e.records.isNotEmpty()) 56f else 0f
            c.drawText(fit(e.name, nameP, inner - detailW - trophyW - 32f), m, y - 24f, nameP)
            c.drawText(detail, w - m - detailW, y - 24f, detailP)
            if (e.records.isNotEmpty()) c.drawText("🏆", w - m - detailW - 52f, y - 24f, paint(34f, GOLD))
            c.drawRect(m, y, w - m, y + 2f, line)
        }
        if (shown.size < r.exercises.size) {
            y += rowH
            val rest = r.exercises.size - shown.size
            c.drawText("+ $rest ${if (rest == 1) "exercício" else "exercícios"}", m, y - 24f, paint(36f, MUTED))
        }

        // rodapé
        val fy = h - (if (story) 160f else 80f)
        c.drawRect(m, fy - 56f, m + 80f, fy - 50f, Paint().apply { color = ORANGE })
        c.drawText("Registrado no Forja", m, fy, paint(30f, MUTED))
        return bmp
    }

    private fun fileName(r: MainViewModel.WorkoutReport) = "forja_treino_${r.workout.id}.png"

    /** Abre o compartilhamento do Android (WhatsApp, Instagram etc.). */
    fun shareIntent(ctx: Context, bmp: Bitmap, r: MainViewModel.WorkoutReport): Intent {
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, fileName(r))
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, "Compartilhar treino")
    }

    /** Salva na galeria (pasta Pictures/Forja). Só no Android 10+, que não pede permissão. */
    val canSave get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    fun saveToGallery(ctx: Context, bmp: Bitmap, r: MainViewModel.WorkoutReport): Boolean = runCatching {
        if (!canSave) return false
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName(r))
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Forja")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: return false
        true
    }.getOrDefault(false)
}
