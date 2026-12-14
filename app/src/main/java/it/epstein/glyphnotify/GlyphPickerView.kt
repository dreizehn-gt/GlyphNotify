package it.epstein.glyphnotify

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View

// Selettore visuale del glifo del Phone (1): cinque zone cliccabili.
// Layout stilizzato: apostrofo sopra il cerchio grande al centro,
// C fotocamera in alto a destra, I verticale a sinistra, puntino in basso.
class GlyphPickerView(
    context: Context,
    private val selected: () -> Int,
    private val onSelect: (Int) -> Unit
) : View(context) {

    private val stroke = Paint().apply {
        style = Paint.Style.STROKE
        isAntiAlias = true
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
    }
    private val fill = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private data class ZoneHit(val r: RectF, val draw: (Canvas, Paint, Paint, Boolean) -> Unit)

    private lateinit var zones: List<ZoneHit>

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val m = w * 0.06f
        val usableW = w - 2 * m
        val usableH = h - 2 * m
        fun x(f: Float) = m + usableW * f
        fun y(f: Float) = m + usableH * f

        val circleR = usableW * 0.25f
        val cx = x(0.50f)
        val cy = y(0.40f)

        zones = listOf(
            // 0: C fotocamera, a forma di C in alto a sinistra
            ZoneHit(
                RectF(x(0.20f) - circleR * 0.5f, y(0.09f) - circleR * 0.5f,
                    x(0.20f) + circleR * 0.5f, y(0.09f) + circleR * 0.5f)
            ) { c, s, f, sel ->
                drawCLetter(c, s, f, x(0.20f), y(0.09f), circleR * 0.30f, sel)
            },
            // 1: apostrofo, in alto a destra (opposto della C)
            ZoneHit(
                RectF(x(0.70f), y(0.05f), x(0.88f), y(0.20f))
            ) { c, s, f, sel ->
                drawApostrofo(c, s, f, x(0.78f), y(0.09f), circleR, sel)
            },
            // 2: "cerchio" grande: anello aperto con lato dritto a sinistra
            ZoneHit(
                RectF(cx - circleR, cy - circleR, cx + circleR, cy + circleR)
            ) { c, s, f, sel ->
                c.save()
                // ruota di 90 gradi: il lato dritto finisce a sinistra
                c.rotate(90f, cx, cy)
                drawBigGlyph(c, s, f, cx, cy, circleR, sel)
                c.restore()
            },
            // 3: I, segmento verticale sotto il cerchio
            ZoneHit(
                RectF(cx - usableW * 0.05f, y(0.72f),
                    cx + usableW * 0.05f, y(0.86f))
            ) { c, s, f, sel ->
                drawBar(c, s, f, cx, y(0.72f), cx, y(0.86f), sel)
            },
            // 4: puntino E1, in fondo al centro
            ZoneHit(
                RectF(cx - circleR * 0.4f, y(0.92f) - circleR * 0.4f,
                    cx + circleR * 0.4f, y(0.92f) + circleR * 0.4f)
            ) { c, s, f, sel ->
                drawCircle(c, s, f, cx, y(0.92f), circleR * 0.13f, sel)
            }
        )
    }

    private fun drawCircle(c: Canvas, s: Paint, f: Paint, cx: Float, cy: Float, r: Float, sel: Boolean) {
        if (sel) {
            f.color = Color.WHITE
            c.drawCircle(cx, cy, r, f)
        } else {
            s.color = Color.DKGRAY
            c.drawCircle(cx, cy, r, s)
        }
    }

    private fun drawBar(c: Canvas, s: Paint, f: Paint, x1: Float, y1: Float, x2: Float, y2: Float, sel: Boolean) {
        if (sel) {
            s.color = Color.WHITE
            s.strokeWidth = 14f
        } else {
            s.color = Color.DKGRAY
            s.strokeWidth = 8f
        }
        c.drawLine(x1, y1, x2, y2, s)
    }

    // anello aperto verso il basso, con lato sinistro dritto
    private fun drawBigGlyph(c: Canvas, s: Paint, f: Paint, cx: Float, cy: Float, r: Float, sel: Boolean) {
        val rect = RectF(cx - r, cy - r, cx + r, cy + r)
        // gap in basso tra 45 gradi e 135 gradi
        val gxR = cx + r * Math.cos(Math.toRadians(45.0)).toFloat()
        val gyR = cy + r * Math.sin(Math.toRadians(45.0)).toFloat()   // 45: basso-destra
        val p = Path()
        p.moveTo(gxR, gyR)
        // arco in senso antiorario: destra, alto, sinistra, fino a 180 gradi (sinistra piena)
        p.arcTo(rect, 45f, -225f, false)
        // lato sinistro dritto: linea verticale fino a ~155 gradi
        p.lineTo(cx + r * Math.cos(Math.toRadians(155.0)).toFloat(),
            cy + r * Math.sin(Math.toRadians(155.0)).toFloat())
        // ultimo pezzo d'arco fino all'estremo sinistro del gap (135 gradi)
        p.arcTo(rect, 155f, -20f, false)
        p.close()
        if (sel) {
            s.color = Color.WHITE
            s.strokeWidth = 16f
            c.drawPath(p, s)
        } else {
            s.color = Color.DKGRAY
            s.strokeWidth = 8f
            c.drawPath(p, s)
        }
    }

    // C fotocamera: arco aperto a destra, come una lettera C
    private fun drawCLetter(c: Canvas, s: Paint, f: Paint, cx: Float, cy: Float, r: Float, sel: Boolean) {
        val rect = RectF(cx - r, cy - r, cx + r, cy + r)
        val p = Path()
        p.arcTo(rect, 50f, 260f, false)
        if (sel) {
            s.color = Color.WHITE
            s.strokeWidth = 14f
            c.drawPath(p, s)
        } else {
            s.color = Color.DKGRAY
            s.strokeWidth = 8f
            c.drawPath(p, s)
        }
    }

    private fun drawApostrofo(c: Canvas, s: Paint, f: Paint, ax: Float, ay: Float, r: Float, sel: Boolean) {
        // piccola virgola, posizione assoluta passata dal chiamante
        val len = r * 0.30f
        val bend = r * 0.18f
        val p = Path()
        p.moveTo(ax, ay)
        p.quadTo(ax + bend, ay + len * 0.5f, ax, ay + len)
        if (sel) {
            s.color = Color.WHITE
            s.strokeWidth = 16f
            c.drawPath(p, s)
        } else {
            s.color = Color.DKGRAY
            s.strokeWidth = 8f
            c.drawPath(p, s)
        }
    }

    override fun onDraw(canvas: Canvas) {
        val sel = selected()
        zones.forEachIndexed { i, z ->
            z.draw(canvas, stroke, fill, i == sel)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action != MotionEvent.ACTION_DOWN) return false
        zones.forEachIndexed { i, z ->
            if (z.r.contains(e.x, e.y)) {
                onSelect(i)
                invalidate()
                return true
            }
        }
        return false
    }
}
