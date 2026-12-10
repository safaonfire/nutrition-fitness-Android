package tn.rnu.isetr.nutritionfitness.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import tn.rnu.isetr.nutritionfitness.data.local.WeightLogEntity

/**
 * Graphique natif affichant l'évolution chronologique des pesées.
 */
class WeightChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var points: List<WeightLogEntity> = emptyList()

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF4FAF6.toInt()
        style = Paint.Style.FILL
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFDDE8E2.toInt()
        strokeWidth = 2f
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF39795A.toInt()
        strokeWidth = 6f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF194130.toInt()
        style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF59665D.toInt()
        textSize = 28f
    }

    fun setLogs(logs: List<WeightLogEntity>) {
        // Les logs arrivent triés du plus récent au plus ancien -> on inverse pour le graphe
        points = logs.reversed()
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
            canvas.drawText("Ajoutez des pesées pour voir la courbe", w / 2f, h / 2f + 10f, textPaint)
            return
        }

        val padLeft = 80f
        val padRight = 32f
        val padTop = 32f
        val padBottom = 36f
        val chartW = (w - padLeft - padRight).coerceAtLeast(10f)
        val chartH = (h - padTop - padBottom).coerceAtLeast(10f)

        val minW = points.minOf { it.weightKg }
        val maxW = points.maxOf { it.weightKg }
        val range = (maxW - minW).let { if (it < 0.5) 2.0 else it }
        val baseMin = if (maxW - minW < 0.5) minW - 1.0 else minW

        // Lignes de grille horizontales + labels min/max
        canvas.drawLine(padLeft, padTop, w - padRight, padTop, gridPaint)
        canvas.drawLine(padLeft, padTop + chartH, w - padRight, padTop + chartH, gridPaint)

        textPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("${String.format("%.1f", baseMin + range)}", padLeft - 10f, padTop + 10f, textPaint)
        canvas.drawText("${String.format("%.1f", baseMin)}", padLeft - 10f, padTop + chartH, textPaint)

        val path = Path()
        val coords = points.mapIndexed { idx, log ->
            val x = if (points.size == 1) padLeft + chartW / 2f
            else padLeft + (idx.toFloat() / (points.size - 1)) * chartW
            val ratio = ((log.weightKg - baseMin) / range).toFloat().coerceIn(0f, 1f)
            val y = padTop + chartH - (ratio * chartH)
            x to y
        }

        coords.forEachIndexed { idx, (x, y) ->
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, linePaint)

        for ((x, y) in coords) {
            canvas.drawCircle(x, y, 9f, dotPaint)
        }
    }
}
