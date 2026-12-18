package com.mummysredcafe.delivery

import android.content.Context
import android.animation.ValueAnimator
import android.graphics.*
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.*

/** App process में splash सिर्फ़ एक बार दिखाने के लिए. */
internal var splashShownThisProcess = false

/**
 * 24 MEMORY RECORD CAFE का 3D animated लोगो (Canvas + Camera, कोई extra library नहीं).
 * App खुलते ही लोगो घूमकर आता है, फिर 24 / Memory / RECORD CAFE / रिबन एक-एक करके उभरते हैं.
 * उंगली से घुमा सकते हैं; टच (tap) करने पर आगे बढ़ जाता है; ~4.8 सेकंड बाद अपने-आप आगे बढ़ता है.
 */
class SplashLogoView(context: Context) : View(context) {
    var onFinished: (() -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val cam = Camera()
    private val m = Matrix()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val rnd = java.util.Random(24)
    private val sparks = Array(55) { floatArrayOf(rnd.nextFloat(), rnd.nextFloat(), 0.00008f + rnd.nextFloat() * 0.00022f, rnd.nextFloat() * 6.28f, 1f + rnd.nextFloat() * 2f) }

    private var startMs = 0L
    private var t = 0f
    private var finished = false
    private var px = 0f   // parallax / sway angle (degrees)
    private var py = 0f
    private var dragY = 0f
    private var dragX = 0f
    private var downX = 0f
    private var downY = 0f
    private var moved = 0f
    private var touching = false
    private var anim: ValueAnimator? = null

    private val gold = Color.rgb(242, 181, 58)
    private val gold2 = Color.rgb(255, 217, 120)
    private val cream = Color.rgb(255, 244, 220)

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startMs = SystemClock.uptimeMillis()
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
            addUpdateListener { invalidate() }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        anim?.cancel(); anim = null
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; moved = 0f; touching = true }
            MotionEvent.ACTION_MOVE -> {
                dragY = (dragY + (e.x - downX) * 0.25f).coerceIn(-40f, 40f)
                dragX = (dragX - (e.y - downY) * 0.25f).coerceIn(-30f, 30f)
                moved += abs(e.x - downX) + abs(e.y - downY)
                downX = e.x; downY = e.y
            }
            MotionEvent.ACTION_UP -> { touching = false; if (moved < 20 * density) finish() }
            MotionEvent.ACTION_CANCEL -> touching = false
        }
        return true
    }

    private fun finish() {
        if (finished) return
        finished = true
        post { onFinished?.invoke() }
    }

    private fun prog(a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
    private fun ease(x: Float) = 1f - (1f - x) * (1f - x) * (1f - x)

    override fun onDraw(c: Canvas) {
        t = (SystemClock.uptimeMillis() - startMs).toFloat()
        val w = width.toFloat(); val h = height.toFloat()
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(w / 2, h * 0.45f, max(w, h) * 0.8f,
            intArrayOf(Color.rgb(12, 74, 48), Color.rgb(6, 37, 26)), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p); p.shader = null

        // golden sparkles
        for (s in sparks) {
            val y = ((s[1] - t * s[2]) % 1f + 1f) % 1f
            p.color = Color.argb((255 * (0.3f + 0.7f * abs(sin(t / 700f + s[3])))).toInt(), 255, 217, 120)
            c.drawCircle(s[0] * w, y * h, s[4] * density, p)
        }

        val big = min(w * 0.86f, h * 0.6f)
        val cx = w / 2; val cy = h * 0.47f
        val spin = ease(prog(0f, 1500f))
        val idle = if (t > 1500f) min(1f, (t - 1500f) / 800f) else 0f
        if (!touching) { dragY *= 0.93f; dragX *= 0.93f }
        px = sin((t - 1500f) / 1100f) * 12f * idle + dragY
        py = sin((t - 1500f) / 1500f) * 4f * idle + dragX
        val angY = -540f * (1f - spin) + px
        val sc = 0.2f + 0.8f * spin

        c.save()
        cam.save(); cam.setLocation(0f, 0f, -8f * density)
        cam.rotateY(angY); cam.rotateX(py); cam.getMatrix(m); cam.restore()
        m.preTranslate(-cx, -cy); m.postTranslate(cx, cy)
        c.concat(m)
        c.scale(sc, sc, cx, cy)
        c.translate(cx - big / 2, cy - big / 2)
        c.saveLayerAlpha(-big, -big, 2 * big, 2 * big, (255 * min(1f, spin * 2.5f)).toInt())
        drawLogo(c, big)
        c.restore(); c.restore()

        if (t > 3800f) {
            txt.reset(); txt.isAntiAlias = true; txt.textAlign = Paint.Align.CENTER
            txt.color = Color.argb((200 * prog(3800f, 4400f)).toInt(), 255, 217, 120)
            txt.textSize = 15f * density
            c.drawText(tr("Touch to rotate • Tap to continue"), w / 2, h - 40f * density, txt)
        }
        if (t >= 4800f) finish()
    }

    private inline fun pop(c: Canvas, S: Float, from: Float, to: Float, depth: Float, body: () -> Unit) {
        val k = ease(prog(from, to))
        if (k <= 0f) return
        c.save()
        c.translate(-sin(Math.toRadians(px.toDouble())).toFloat() * depth * S * 2f, 0f)
        val z = 1.5f - 0.5f * k
        c.scale(z, z, S / 2, S / 2)
        c.saveLayerAlpha(-S, -S, 2 * S, 2 * S, (255 * k).toInt())
        body()
        c.restore(); c.restore()
    }

    private fun drawLogo(c: Canvas, S: Float) {
        val mid = S / 2
        // disc + glow
        for (i in 6 downTo 1) {
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE
            p.strokeWidth = S * 0.012f * i; p.color = Color.argb(14, 242, 181, 58)
            c.drawCircle(mid, mid, mid * 0.98f, p)
        }
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(S * 0.35f, S * 0.3f, S * 0.8f,
            intArrayOf(Color.rgb(15, 90, 57), Color.rgb(7, 51, 32), Color.rgb(4, 24, 15)),
            floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(mid, mid, mid * 0.98f, p)
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = S * 0.012f; p.color = gold
        c.drawCircle(mid, mid, mid * 0.98f, p)
        p.strokeWidth = S * 0.005f; p.color = Color.argb(180, 255, 217, 120)
        p.pathEffect = DashPathEffect(floatArrayOf(S * 0.015f, S * 0.02f), t * 0.02f)
        c.drawCircle(mid, mid, mid * 0.9f, p); p.pathEffect = null

        // cup
        pop(c, S, 1100f, 1800f, 0.04f) { drawCup(c, S) }
        // 24
        pop(c, S, 1500f, 2200f, 0.07f) {
            txt.reset(); txt.isAntiAlias = true; txt.textAlign = Paint.Align.CENTER
            txt.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC)
            txt.textSize = S * 0.46f
            val x = S * 0.66f; val y = S * 0.46f
            txt.color = Color.rgb(138, 45, 10)
            for (i in 1..8) c.drawText("24", x, y + i * S * 0.003f, txt)
            txt.shader = LinearGradient(0f, y - S * 0.34f, 0f, y, gold2, Color.rgb(255, 106, 43), Shader.TileMode.CLAMP)
            c.drawText("24", x, y, txt)
        }
        // Memory
        pop(c, S, 1800f, 2500f, 0.05f) {
            txt.reset(); txt.isAntiAlias = true; txt.textAlign = Paint.Align.CENTER
            txt.typeface = Typeface.create("cursive", Typeface.BOLD_ITALIC)
            txt.textSize = S * 0.2f
            txt.color = Color.rgb(122, 74, 0)
            for (i in 1..5) c.drawText("Memory", mid, S * 0.64f + i * S * 0.003f, txt)
            txt.color = gold
            c.drawText("Memory", mid, S * 0.64f, txt)
        }
        // RECORD CAFE
        pop(c, S, 2100f, 2800f, 0.035f) {
            txt.reset(); txt.isAntiAlias = true; txt.textAlign = Paint.Align.CENTER
            txt.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            txt.textSize = S * 0.13f; txt.letterSpacing = 0.02f
            txt.color = Color.rgb(156, 148, 132)
            for (i in 1..4) c.drawText("RECORD CAFE", mid, S * 0.78f + i * S * 0.003f, txt)
            txt.color = cream
            c.drawText("RECORD CAFE", mid, S * 0.78f, txt)
        }
        // ribbon
        pop(c, S, 2400f, 3100f, 0.09f) {
            val l = -S * 0.03f; val r = S * 1.03f; val tp = S * 0.83f; val b = S * 0.93f; val n = S * 0.04f
            val path = Path().apply {
                moveTo(l, tp); lineTo(r, tp); lineTo(r - n, (tp + b) / 2); lineTo(r, b); lineTo(l, b); lineTo(l + n, (tp + b) / 2); close()
            }
            p.reset(); p.isAntiAlias = true
            p.shader = LinearGradient(0f, tp, 0f, b, Color.rgb(255, 226, 154), Color.rgb(233, 176, 74), Shader.TileMode.CLAMP)
            c.drawPath(path, p)
            txt.reset(); txt.isAntiAlias = true; txt.textAlign = Paint.Align.CENTER
            txt.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            val line = "GOOD FOOD • GOOD MOOD • GREAT MEMORIES"
            txt.textSize = S * 0.034f
            val tw = txt.measureText(line)
            if (tw > S * 0.84f) txt.textSize *= S * 0.84f / tw
            txt.color = Color.rgb(58, 35, 0)
            c.drawText(line, mid, (tp + b) / 2 + txt.textSize * 0.35f, txt)
        }
        // shine sweep over the disc
        if (t > 3200f) {
            val q = ((t - 3200f) % 4500f) / 4500f
            if (q < 0.4f) {
                val x = (-0.3f + q / 0.4f * 1.6f) * S
                c.save()
                c.clipPath(Path().apply { addCircle(mid, mid, mid * 0.98f, Path.Direction.CW) })
                p.reset(); p.isAntiAlias = true
                p.shader = LinearGradient(x, 0f, x + S * 0.22f, 0f,
                    intArrayOf(Color.TRANSPARENT, Color.argb(120, 255, 255, 255), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
                c.drawRect(x, 0f, x + S * 0.22f, S, p)
                c.restore()
            }
        }
    }

    private fun drawCup(c: Canvas, S: Float) {
        val k = S * 0.28f / 100f
        c.save(); c.translate(S * 0.08f, S * 0.2f); c.scale(k, k)
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE
        p.strokeWidth = 3.6f; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.color = cream
        val bowl = Path().apply {
            moveTo(18f, 34f); lineTo(82f, 34f)
            cubicTo(82f, 56f, 72f, 70f, 50f, 70f); cubicTo(28f, 70f, 18f, 56f, 18f, 34f)
        }
        c.drawPath(bowl, p)
        c.drawOval(RectF(18f, 29f, 82f, 39f), p)
        c.drawOval(RectF(12f, 69f, 88f, 83f), p)
        c.drawArc(RectF(70f, 38f, 96f, 58f), -80f, 190f, false, p)
        for (i in 0..2) {
            val ph = ((t / 2600f) + i * 0.33f) % 1f
            p.color = Color.argb((255 * sin(PI * ph).toFloat()).toInt().coerceIn(0, 255), 255, 255, 255)
            val x = 38f + i * 12f
            val st = Path().apply { moveTo(x, 24f - ph * 14f); quadTo(x - 7f, 16f - ph * 14f, x, 12f - ph * 14f); quadTo(x + 7f, 8f - ph * 14f, x, 2f - ph * 14f) }
            c.drawPath(st, p)
        }
        c.restore()
    }
}
