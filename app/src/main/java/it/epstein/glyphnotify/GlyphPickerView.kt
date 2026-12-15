package it.epstein.glyphnotify

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathEffect
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View

// Selettore visuale del glifo del Phone (1): cinque zone cliccabili.
// Layout sulle proporzioni reali del retro: C attorno al modulo fotocamera
// in alto a sinistra, apostrofo accanto, grande anello al centro con gap
// a sinistra, linea verticale sotto, puntino in fondo.
// Spenti: quasi invisibili (#2E2E2E sottile). Selezionato: bianco con alone,
// come un LED che filtra dal diffusore, piu' anello rosso di conferma.
class GlyphPickerView(
    context: Context,
    private val selected: () -> Int,
    private val onSelect: (Int) -> Unit
) : View(context) {

    private val dp = resources.displayMetrics.density
    private fun dp(v: Float) = v * dp

    private val colOff = Color.parseColor("#FF2E2E2E")
    private val colOn = Color.WHITE
    private val colAccent = Color.parseColor("#FFD71921")
    private val colBack = Color.parseColor("#FF0A0A0A")
    private val colBackStroke = Color.parseColor("#FF3A3A3A")

    private val stroke = Paint().apply {
        style = Paint.Style.STROKE
        isAntiAlias = true
        strokeCap = Paint.Cap.ROUND
    }
    private val fill = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = true
    }
    private val confirm = Paint().apply {
        style = Paint.Style.STROKE
        isAntiAlias = true
        strokeWidth = dp(1.5f)
        color = colAccent
        pathEffect = DashPathEffect(floatArrayOf(dp(4f), dp(6f)), 0f)
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null) // serve per il glow (shadow layer)
    }

    private class Zone(
        val hit: RectF,
        // centro e raggio dell'anello rosso di conferma
        val ringCx: () -> Float,
        val ringCy: () -> Float,
        val ringR: () -> Float,
        val draw: (Canvas, Paint, Boolean) -> Unit
    )

    private lateinit var zones: List<Zone>

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        // il retro del telefono: 1:2.1, centrato e largo quanto la vista
        val backH = minOf(h.toFloat(), w * 2.1f)
        val backW = backH / 2.1f
        val bx = (w - backW) / 2f
        val by = 0f
        fun x(f: Float) = bx + backW * f
        fun y(f: Float) = by + backH * f

        val circleR = backW * 0.286f + dp(14f)   // anello centrale
        val cameraR = backW * 0.121f   // C fotocamera
        val dotR = backW * 0.03f       // puntino

        val cx = x(0.50f)
        val cy = y(0.49f)

        val minHit = dp(48f)

        fun hitRect(cxh: Float, cyh: Float, r: Float): RectF {
            val half = maxOf(r, minHit / 2f)
            return RectF(cxh - half, cyh - half, cxh + half, cyh + half)
        }

        val cameraCx = x(0.236f)
        val cameraCy = y(0.136f)
        val apoCx = x(0.80f)
        val apoCy = cameraCy
        val lineCx = cx
        val lineTop = y(0.69f)
        val lineBot = y(0.91f)
        val dotCx = cx
        val dotCy = y(0.95f)

        zones = listOf(
            // 0: C fotocamera
            Zone(hitRect(cameraCx, cameraCy, cameraR), { cameraCx }, { cameraCy },
                { cameraR + dp(12f) }) { c, s, sel ->
                val rect = RectF(cameraCx - cameraR, cameraCy - cameraR,
                    cameraCx + cameraR, cameraCy + cameraR)
                val p = Path()
                p.addArc(rect, 60f, 240f)  // aperta a destra
                styleStroke(s, sel)
                c.drawPath(p, s)
            },
            // 1: apostrofo
            Zone(hitRect(apoCx, apoCy, dp(20f)), { apoCx }, { apoCy },
                { dp(26f) }) { c, s, sel ->
                val len = backW * 0.125f
                val bend = len * 0.45f
                val p = Path()
                p.moveTo(apoCx, apoCy - len / 2)
                p.quadTo(apoCx + bend, apoCy, apoCx, apoCy + len / 2)
                styleStroke(s, sel)
                c.drawPath(p, s)
            },
            // 2: grande anello, gap a sinistra
            Zone(hitRect(cx, cy, circleR), { cx }, { cy },
                { circleR + dp(14f) }) { c, s, sel ->
                val rect = RectF(cx - circleR, cy - circleR, cx + circleR, cy + circleR)
                val p = Path()
                p.addArc(rect, 45f, 270f) // da 45 a 315 gradi, passando per sinistra
                styleStroke(s, sel)
                c.drawPath(p, s)
            },
            // 3: linea verticale
            Zone(hitRect(lineCx, (lineTop + lineBot) / 2, (lineBot - lineTop) / 2),
                { lineCx }, { (lineTop + lineBot) / 2 },
                { (lineBot - lineTop) / 2 + dp(14f) }) { c, s, sel ->
                styleStroke(s, sel)
                c.drawLine(lineCx, lineTop, lineCx, lineBot, s)
            },
            // 4: puntino
            Zone(hitRect(dotCx, dotCy, dotR), { dotCx }, { dotCy },
                { dotR + dp(14f) }) { c, s, sel ->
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
        // anello rosso di conferma attorno alla zona selezionata
        val z = zones[sel]
        canvas.drawCircle(z.ringCx(), z.ringCy(), z.ringR(), confirm)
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
