package com.pug.pet

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/** Мопс, который бегает поверх экрана */
class PugView(ctx: Context) : View(ctx) {
    val S = resources.displayMetrics.density * 0.9f
    var right = true
    var phase = 0f
    var mode = 0
    var t = 0f
    var heartT = 99f
    var acc = Acc()

    override fun onDraw(c: Canvas) {
        PugPainter.draw(c, 70f * S, 98f * S, S, right, phase, mode, t, acc)
        if (heartT < 1.6f) {
            val hx = 70f * S + (if (right) 30f else -30f) * S
            PugPainter.hearts(c, hx, 28f * S, S, heartT / 1.6f)
        }
    }
}

/** Миска с кормом */
class BowlView(ctx: Context) : View(ctx) {
    var level = 1f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        p.style = Paint.Style.FILL

        // корм
        if (level > 0.03f) {
            val top = h * 0.12f + (1f - level) * h * 0.34f
            p.color = 0xFF8D5524.toInt()
            c.drawOval(w * 0.16f, top, w * 0.84f, h * 0.62f, p)
            p.color = 0xFF6D3F1A.toInt()
            c.drawCircle(w * 0.35f, top + h * 0.12f, h * 0.05f, p)
            c.drawCircle(w * 0.55f, top + h * 0.08f, h * 0.05f, p)
            c.drawCircle(w * 0.68f, top + h * 0.15f, h * 0.05f, p)
        }

        // миска
        path.reset()
        path.moveTo(w * 0.06f, h * 0.5f)
        path.lineTo(w * 0.94f, h * 0.5f)
        path.lineTo(w * 0.8f, h * 0.95f)
        path.lineTo(w * 0.2f, h * 0.95f)
        path.close()
        p.color = 0xFFE53935.toInt()
        c.drawPath(path, p)
        p.color = 0xFFB71C1C.toInt()
        c.drawRoundRect(w * 0.02f, h * 0.44f, w * 0.98f, h * 0.56f, h * 0.06f, h * 0.06f, p)
        p.color = 0xFFFFFFFF.toInt()
        c.drawCircle(w * 0.5f, h * 0.75f, h * 0.09f, p)
        c.drawCircle(w * 0.42f, h * 0.66f, h * 0.04f, p)
        c.drawCircle(w * 0.58f, h * 0.66f, h * 0.04f, p)
    }
}
