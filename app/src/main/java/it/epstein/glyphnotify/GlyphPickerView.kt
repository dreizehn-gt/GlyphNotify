package it.epstein.glyphnotify

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View

// Selettore visuale del glifo del Phone (1): cinque zone cliccabili.
// Geometria ricavata dall'asset ufficiale Nothing Frame5-transparent.png
// (analisi pixel: corpo 483x1009). C: ovale attorno al modulo fotocamera
// con apertura a destra; apostrofo: diagonale dritta in alto a destra;
// anello: grande rettangolo arrotondato col lato sinistro dritto e
// apertura a destra; linea verticale sotto; puntino in fondo.
// Spenti: quasi invisibili (GLYPH_DIM sottile). Selezionato: bianco con
// alone statico, come un LED che filtra dal diffusore.
class GlyphPickerView(
    context: Context,
    private val selected: () -> Int,
    private val onSelect: (Int) -> Unit
) : View(context) {

    private val dp = resources.displayMetrics.density
    private fun dp(v: Float) = v * dp

    private val colOff = MainActivity.GlyphTheme.GLYPH_DIM
    private val colOn = MainActivity.GlyphTheme.GLYPH_ON
    private val colBack = MainActivity.GlyphTheme.BG
    private val colBackStroke = MainActivity.GlyphTheme.BORDER

    private val stroke = Paint().apply {
        style = Paint.Style.STROKE
        isAntiAlias = true
        strokeCap = Paint.Cap.ROUND
    }
    private val fill = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null) // il glow (shadow layer) richiede rendering software
    }

    private class Zone(
        val hit: RectF,
        val draw: (Canvas, Paint, Boolean) -> Unit
    )

    private lateinit var zones: List<Zone>

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        // geometria misurata a programmi sull'asset ufficiale Nothing
        // (Glyph-Developer-Kit assets/Frame5-transparent.png, 1025x1660):
        // corpo telefono 483x1009 (aspect 2.09), zone in frazioni del corpo.
        val backH = minOf(h.toFloat(), w * 2.09f)
        val backW = backH / 2.09f
        val bx = (w - backW) / 2f
        val by = 0f
        fun x(f: Float) = bx + backW * f
        fun y(f: Float) = by + backH * f

        val minHit = dp(48f)
        fun hitRect(cxh: Float, cyh: Float, r: Float): RectF {
            val half = maxOf(r, minHit / 2f)
            return RectF(cxh - half, cyh - half, cxh + half, cyh + half)
        }

        // 0: C fotocamera: ovale attorno al modulo, apertura a destra (+-15 gradi)
        // leggermente ridotto rispetto alla misura dell'asset: non deve toccare l'anello
        val cCx = x(0.190f); val cCy = y(0.122f)
        val cRx = backW * 0.108f; val cRy = backH * 0.086f

        // 1: apostrofo: diagonale dritta (non curva), dall'alto a destra al basso a sinistra
        val apoX1 = x(0.867f); val apoY1 = y(0.0565f)
        val apoX2 = x(0.664f); val apoY2 = y(0.1755f)

        // 2: anello centrale: rettangolo arrotondato, lato sinistro dritto,
        //    apertura sul lato destro a meta' altezza
        val rCx = x(0.502f); val rCy = y(0.487f)
        val rHw = backW * 0.420f; val rHh = backH * 0.257f
        val rCorr = backW * 0.25f   // angoli ampi: lettura ottagonale
        val gapTop = y(0.338f); val gapBot = y(0.497f)

        // 3: linea verticale
        val lineCx = x(0.502f)
        val lineTop = y(0.801f); val lineBot = y(0.913f)

        // 4: puntino
        val dotCx = x(0.504f); val dotCy = y(0.944f)
        val dotR = maxOf(backW * 0.022f, dp(2.5f))

        zones = listOf(
            // 0: C fotocamera
            Zone(hitRect(cCx, cCy, cRy)) { c, s, sel ->
                val rect = RectF(cCx - cRx, cCy - cRy, cCx + cRx, cCy + cRy)
                val p = Path()
                p.addArc(rect, 15f, 330f)  // apertura a destra
                styleStroke(s, sel)
                c.drawPath(p, s)
            },
            // 1: apostrofo
            Zone(hitRect((apoX1 + apoX2) / 2, (apoY1 + apoY2) / 2, backW * 0.16f)) { c, s, sel ->
                styleStroke(s, sel)
                c.drawLine(apoX1, apoY1, apoX2, apoY2, s)
            },
            // 2: anello centrale con gap a destra
            Zone(hitRect(rCx, rCy, rHh)) { c, s, sel ->
                val left = rCx - rHw; val right = rCx + rHw
                val top = rCy - rHh; val bot = rCy + rHh
                val p = Path()
                p.moveTo(right, gapBot)
                p.lineTo(right, bot - rCorr)
                p.arcTo(RectF(right - 2 * rCorr, bot - 2 * rCorr, right, bot), 0f, 90f)
                p.lineTo(left + rCorr, bot)
                p.arcTo(RectF(left, bot - 2 * rCorr, left + 2 * rCorr, bot), 90f, 90f)
                p.lineTo(left, top + rCorr)
                p.arcTo(RectF(left, top, left + 2 * rCorr, top + 2 * rCorr), 180f, 90f)
                p.lineTo(right - rCorr, top)
                p.arcTo(RectF(right - 2 * rCorr, top, right, top + 2 * rCorr), 270f, 90f)
                p.lineTo(right, gapTop)
                styleStroke(s, sel)
                c.drawPath(p, s)
            },
            // 3: linea verticale
            Zone(hitRect(lineCx, (lineTop + lineBot) / 2, (lineBot - lineTop) / 2)) { c, s, sel ->
                styleStroke(s, sel)
                c.drawLine(lineCx, lineTop, lineCx, lineBot, s)
            },
            // 4: puntino
            Zone(hitRect(dotCx, dotCy, dotR)) { c, s, sel ->
                if (sel) {
                    fill.color = colOn
                    fill.setShadowLayer(dp(8f), 0f, 0f, colOn)
                    c.drawCircle(dotCx, dotCy, dotR, fill)
                    fill.setShadowLayer(0f, 0f, 0f, 0)
                } else {
                    fill.color = colOff
                    c.drawCircle(dotCx, dotCy, dotR, fill)
                }
            }
        )
    }

    private fun styleStroke(s: Paint, sel: Boolean) {
        if (sel) {
            s.color = colOn
            s.strokeWidth = dp(5f)
            s.setShadowLayer(dp(8f), 0f, 0f, colOn)
        } else {
            s.color = colOff
            s.strokeWidth = dp(2f)
            s.setShadowLayer(0f, 0f, 0f, 0)
        }
    }

    override fun onDraw(canvas: Canvas) {
        // retro del telefono
        val w = width.toFloat()
        val backH = minOf(height.toFloat(), w * 2.1f)
        val backW = backH / 2.1f
        fill.color = colBack
        canvas.drawRoundRect(
            (w - backW) / 2f, 0f, (w + backW) / 2f, backH,
            dp(28f), dp(28f), fill
        )
        stroke.color = colBackStroke
        stroke.strokeWidth = dp(1f)
        stroke.setShadowLayer(0f, 0f, 0f, 0)
        canvas.drawRoundRect(
            (w - backW) / 2f, 0f, (w + backW) / 2f, backH,
            dp(28f), dp(28f), stroke
        )

        val sel = selected()
        zones.forEachIndexed { i, z -> z.draw(canvas, stroke, i == sel) }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action != MotionEvent.ACTION_DOWN) return false
        zones.forEachIndexed { i, z ->
            if (z.hit.contains(e.x, e.y)) {
                onSelect(i)
                invalidate()
                performClick()
                return true
            }
        }
        return false
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
