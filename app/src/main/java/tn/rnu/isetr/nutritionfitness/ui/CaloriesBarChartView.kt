package tn.rnu.isetr.nutritionfitness.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import tn.rnu.isetr.nutritionfitness.data.remote.CaloriesPointDto

/**
 * Graphique en barres natif des calories dépensées (unité kcal),
 * points fournis par GET /api/clients/statistiques/calories?jours=.
 */
class CaloriesBarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var points: List<CaloriesPointDto> = emptyList()

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF4FAF6.toInt()
        style = Paint.Style.FILL
    }
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF39795A.toInt()
        style = Paint.Style.FILL
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFDDE8E2.toInt()
        strokeWidth = 2f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF59665D.toInt()
        textSize = 26f
    }

    fun setPoints(list: List<CaloriesPointDto>) {
        // ordre chronologique pour l'affichage gauche → droite
        points = list.reversed()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        canvas.drawRoundRect(0f, 0f, w, h, 24f, 24f, bgPaint)

        if (points.isEmpty()) {
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("Pas encore de calories sur la période", w / 2f, h / 2f + 10f, textPaint)
            return
        }

        val padLeft = 74f
        val padRight = 28f
        val padTop = 30f
        val padBottom = 34f
        val chartW = (w - padLeft - padRight).coerceAtLeast(10f)
        val chartH = (h - padTop - padBottom).coerceAtLeast(10f)

        val maxKcal = points.mapNotNull { it.calories }.maxOrNull() ?: 0.0
        val max = if (maxKcal <= 0.0) 1.0 else maxKcal

        canvas.drawLine(padLeft, padTop, w - padRight, padTop, gridPaint)
        canvas.drawLine(padLeft, padTop + chartH, w - padRight, padTop + chartH, gridPaint)

        textPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("${max.toInt()}", padLeft - 10f, padTop + 10f, textPaint)
        canvas.drawText("0", padLeft - 10f, padTop + chartH, textPaint)
        // légende unité
        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("kcal", padLeft + 4f, padTop - 12f, textPaint)

        val n = points.size
        val slot = chartW / n
        val barW = (slot * 0.6f).coerceAtLeast(6f)

        points.forEachIndexed { idx, p ->
            val kcal = p.calories ?: 0.0
            val ratio = (kcal / max).toFloat().coerceIn(0f, 1f)
            val barH = ratio * chartH
            val cx = padLeft + slot * idx + (slot - barW) / 2f
            val top = padTop + chartH - barH
            canvas.drawRoundRect(cx, top, cx + barW, padTop + chartH, 8f, 8f, barPaint)
        }
    }
}
