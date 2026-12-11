package com.pug.pet

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Выбранные аксессуары. outfit: 0 нет, 1 военная форма, 2 деловая одежда */
class Acc(var outfit: Int = 0, var cap: Boolean = false, var banana: Boolean = false) {
    companion object {
        fun load(c: Context): Acc {
            val sp = Prefs.sp(c)
            return Acc(
                sp.getInt(Prefs.K_OUTFIT, 0),
                sp.getBoolean(Prefs.K_CAP, false),
                sp.getBoolean(Prefs.K_BANANA, false)
            )
        }
    }
}

/**
 * Рисует мопса целиком кодом (без картинок).
 * Начало координат = под центром мопса (на уровне лап), мопс смотрит вправо.
 * mode: 0 стоит, 1 бежит, 2 ест, 3 в воздухе, 4 радуется
 */
object PugPainter {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val r = RectF()
    private val r2 = RectF()

    private val TAN = 0xFFE6C28C.toInt()
    private val TAN_D = 0xFFC9A06A.toInt()
    private val DARK = 0xFF3B2E28.toInt()
    private val MASK = 0xFF4A3A30.toInt()
    private val BLACK = 0xFF111111.toInt()
    private val WHITE = 0xFFFFFFFF.toInt()
    private val YELLOW = 0xFFFDD835.toInt()
    private val BLUE = 0xFF1E88E5.toInt()
    private val RED = 0xFFE53935.toInt()

    private fun fill(col: Int) {
        p.style = Paint.Style.FILL
        p.color = col
    }

    private fun stroke(col: Int, w: Float) {
        p.style = Paint.Style.STROKE
        p.color = col
        p.strokeWidth = w
        p.strokeCap = Paint.Cap.ROUND
    }

    fun draw(
        c: Canvas, x: Float, y: Float, sc: Float, right: Boolean,
        phase: Float, mode: Int, t: Float, acc: Acc
    ) {
        c.save()
        c.translate(x, y)
        c.scale(if (right) sc else -sc, sc)

        val walk = mode == 1
        val eat = mode == 2
        val happy = mode == 4
        val bob = if (walk) -abs(sin(phase)) * 2.5f else sin(t * 3f) * 0.6f

        // тень
        if (mode != 3) {
            fill(0x33000000)
            r.set(-38f, -3f, 42f, 4f)
            c.drawOval(r, p)
        }

        // хвост-колечко
        val wag = if (walk || happy) sin(t * 14f) * 2f else 0f
        stroke(TAN_D, 4f)
        c.drawCircle(-41f + wag, -47f + bob, 6f, p)

        // дальние лапы
        leg(c, -26f, bob, phase, PI.toFloat(), mode, TAN_D, true)
        leg(c, 10f, bob, phase, 0f, mode, TAN_D, false)

        // тело
        fill(TAN)
        r.set(-40f, -54f + bob, 20f, -20f + bob)
        c.drawOval(r, p)

        // одежда
        if (acc.outfit == 1) {
            r.set(-38f, -52f + bob, 18f, -24f + bob)
            path.reset()
            path.addRoundRect(r, 14f, 14f, Path.Direction.CW)
            c.save()
            c.clipPath(path)
            fill(0xFF6B7B3F.toInt())
            c.drawRect(r, p)
            fill(0xFF4C5A2B.toInt())
            r2.set(-30f, -48f + bob, -16f, -38f + bob); c.drawOval(r2, p)
            r2.set(-6f, -44f + bob, 10f, -32f + bob); c.drawOval(r2, p)
            r2.set(-22f, -34f + bob, -8f, -26f + bob); c.drawOval(r2, p)
            fill(0xFF8A7A4A.toInt())
            r2.set(0f, -50f + bob, 14f, -42f + bob); c.drawOval(r2, p)
            c.restore()
            fill(0xFFFFD54F.toInt())
            star(c, 4f, -38f + bob, 4.5f)
        } else if (acc.outfit == 2) {
            r.set(-38f, -52f + bob, 18f, -24f + bob)
            fill(0xFF2D3E5E.toInt())
            c.drawRoundRect(r, 14f, 14f, p)
            fill(WHITE)
            path.reset()
            path.moveTo(2f, -52f + bob)
            path.lineTo(16f, -52f + bob)
            path.lineTo(9f, -38f + bob)
            path.close()
            c.drawPath(path, p)
            fill(0xFFD32F2F.toInt())
            path.reset()
            path.moveTo(7.5f, -48f + bob)
            path.lineTo(10.5f, -48f + bob)
            path.lineTo(11.5f, -35f + bob)
            path.lineTo(9f, -31f + bob)
            path.lineTo(6.5f, -35f + bob)
            path.close()
            c.drawPath(path, p)
            fill(0xFFFFD54F.toInt())
            c.drawCircle(-8f, -38f + bob, 1.6f, p)
            c.drawCircle(-8f, -31f + bob, 1.6f, p)
        }

        // ближние лапы
        leg(c, -14f, bob, phase, 0f, mode, TAN, true)
        leg(c, 18f, bob, phase, PI.toFloat(), mode, TAN, false)

        // голова
        var hx = 26f
        var hy = -52f + bob
        if (eat) {
            hx += 8f
            hy += 14f + sin(t * 11f) * 3f
        }
        if (happy) hy -= abs(sin(t * 8f)) * 3f

        // уши
        fill(DARK)
        c.save()
        c.rotate(-28f, hx - 16f, hy - 16f)
        r.set(hx - 26f, hy - 26f, hx - 8f, hy - 4f)
        c.drawOval(r, p)
        c.restore()
        c.save()
        c.rotate(28f, hx + 16f, hy - 16f)
        r.set(hx + 8f, hy - 26f, hx + 26f, hy - 4f)
        c.drawOval(r, p)
        c.restore()

        fill(TAN)
        c.drawCircle(hx, hy, 22f, p)

        // морщинки
        stroke(0xFFB98C52.toInt(), 1.6f)
        r.set(hx - 9f, hy - 19f, hx + 9f, hy - 9f)
        c.drawArc(r, 200f, 140f, false, p)
        r.set(hx - 6f, hy - 22f, hx + 6f, hy - 14f)
        c.drawArc(r, 200f, 140f, false, p)

        // чёрная мордочка
        fill(MASK)
        r.set(hx - 15f, hy - 3f, hx + 15f, hy + 17f)
        c.drawOval(r, p)

        if (happy) {
            fill(0x55FF6F91)
            c.drawCircle(hx - 14f, hy + 4f, 4.5f, p)
            c.drawCircle(hx + 14f, hy + 4f, 4.5f, p)
        }

        // глаза
        val closed = happy || (t % 4f) < 0.12f
        eye(c, hx - 9f, hy - 6f, closed)
        eye(c, hx + 9f, hy - 6f, closed)

        // нос
        fill(BLACK)
        r.set(hx - 5.5f, hy + 1.5f, hx + 5.5f, hy + 8f)
        c.drawOval(r, p)
        fill(0x66FFFFFF)
        c.drawCircle(hx - 1.5f, hy + 3.2f, 1.3f, p)

        // рот
        stroke(0xFFD9B99B.toInt(), 1.5f)
        r.set(hx - 7f, hy + 6f, hx, hy + 12f)
        c.drawArc(r, 10f, 160f, false, p)
        r.set(hx, hy + 6f, hx + 7f, hy + 12f)
        c.drawArc(r, 10f, 160f, false, p)
        if (happy || (eat && sin(t * 11f) > 0f)) {
            fill(0xFFFF8FA3.toInt())
            r.set(hx - 3f, hy + 10f, hx + 3f, hy + 18f)
            c.drawOval(r, p)
        }

        // банан в зубах
        if (acc.banana && !eat) {
            banana(c, hx + 14f, hy + 9f, 13f)
        }

        // головные уборы
        if (acc.cap) {
            r.set(hx - 20f, hy - 32f, hx + 20f, hy)
            fill(RED)
            c.drawArc(r, 180f, 180f, true, p)
            fill(BLUE)
            c.drawArc(r, 235f, 35f, true, p)
            fill(YELLOW)
            c.drawArc(r, 270f, 35f, true, p)
            fill(0xFFB71C1C.toInt())
            r2.set(hx - 21f, hy - 18f, hx + 21f, hy - 13f)
            c.drawRoundRect(r2, 3f, 3f, p)
            r2.set(hx + 2f, hy - 19f, hx + 28f, hy - 13f)
            c.drawRoundRect(r2, 3f, 3f, p)
            fill(YELLOW)
            c.drawCircle(hx, hy - 32f, 2.6f, p)
            stroke(0xFF455A64.toInt(), 1.6f)
            c.drawLine(hx, hy - 32f, hx, hy - 38f, p)
            val w = abs(cos(t * 18f)) * 15f + 1.5f
            fill(BLUE)
            r2.set(hx - w, hy - 41f, hx, hy - 37f)
            c.drawRoundRect(r2, 2f, 2f, p)
            fill(YELLOW)
            r2.set(hx, hy - 41f, hx + w, hy - 37f)
            c.drawRoundRect(r2, 2f, 2f, p)
        } else if (acc.outfit == 1) {
            r.set(hx - 24f, hy - 32f, hx + 24f, hy)
            fill(0xFF6B7B3F.toInt())
            c.drawArc(r, 180f, 180f, true, p)
            fill(0xFF4C5A2B.toInt())
            r2.set(hx - 26f, hy - 19f, hx + 26f, hy - 13f)
            c.drawRoundRect(r2, 3f, 3f, p)
            fill(0xFFFFD54F.toInt())
            star(c, hx, hy - 26f, 4.5f)
        }

        c.restore()
    }

    private fun leg(
        c: Canvas, lx: Float, bob: Float, phase: Float, off: Float,
        mode: Int, col: Int, back: Boolean
    ) {
        var s = 0f
        var lift = 0f
        if (mode == 1) {
            s = sin(phase + off) * 9f
            lift = max(0f, cos(phase + off)) * 5f
        } else if (mode == 3) {
            s = if (back) -11f else 11f
            lift = 5f
        }
        stroke(col, 9f)
        c.drawLine(lx, -24f + bob, lx + s, -lift - 4.5f, p)
    }

    private fun eye(c: Canvas, ex: Float, ey: Float, closed: Boolean) {
        if (closed) {
            stroke(0xFF1E1511.toInt(), 2f)
            r.set(ex - 5f, ey - 3f, ex + 5f, ey + 5f)
            c.drawArc(r, 200f, 140f, false, p)
        } else {
            fill(WHITE)
            c.drawCircle(ex, ey, 6f, p)
            fill(BLACK)
            c.drawCircle(ex + 1.5f, ey + 0.5f, 3.8f, p)
            fill(WHITE)
            c.drawCircle(ex + 2.8f, ey - 1f, 1.3f, p)
        }
    }

    fun star(c: Canvas, cx: Float, cy: Float, rad: Float) {
        path.reset()
        for (i in 0 until 10) {
            val ang = -PI / 2 + i * PI / 5
            val rr = if (i % 2 == 0) rad else rad * 0.45f
            val px = (cx + cos(ang) * rr).toFloat()
            val py = (cy + sin(ang) * rr).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        c.drawPath(path, p)
    }

    fun banana(c: Canvas, cx: Float, cy: Float, s: Float) {
        path.reset()
        path.moveTo(cx - s, cy - s * 0.3f)
        path.quadTo(cx - s * 0.2f, cy + s * 1.1f, cx + s, cy - s * 0.5f)
        path.quadTo(cx - s * 0.1f, cy + s * 0.35f, cx - s, cy - s * 0.3f)
        path.close()
        fill(0xFFFFD83B.toInt())
        c.drawPath(path, p)
        stroke(0xFFB8932A.toInt(), s * 0.08f)
        c.drawPath(path, p)
        fill(0xFF5D4037.toInt())
        c.drawCircle(cx + s, cy - s * 0.5f, s * 0.1f, p)
    }

    fun heart(c: Canvas, x: Float, y: Float, s: Float) {
        p.style = Paint.Style.FILL
        c.drawCircle(x - s * 0.28f, y, s * 0.3f, p)
        c.drawCircle(x + s * 0.28f, y, s * 0.3f, p)
        path.reset()
        path.moveTo(x - s * 0.56f, y + s * 0.1f)
        path.lineTo(x + s * 0.56f, y + s * 0.1f)
        path.lineTo(x, y + s * 0.8f)
        path.close()
        c.drawPath(path, p)
    }

    /** k от 0 до 1 — сердечки поднимаются и тают */
    fun hearts(c: Canvas, x: Float, y: Float, s: Float, k: Float) {
        val a = ((1f - k) * 255f).toInt().coerceIn(0, 255)
        for (i in 0..2) {
            val hx = x + (i - 1) * 16f * s + sin(k * 6f + i) * 4f * s
            val hy = y - k * 40f * s - i * 8f * s
            p.color = (a shl 24) or 0xFF4D6D
            heart(c, hx, hy, 9f * s)
        }
    }
}
