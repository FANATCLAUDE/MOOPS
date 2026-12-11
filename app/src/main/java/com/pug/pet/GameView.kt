package com.pug.pet

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import java.util.Random
import kotlin.math.min
import kotlin.math.sin

/**
 * Мини-игра: мопс бежит по крыше Сапсана. Тап — прыжок (в воздухе можно ещё раз).
 * Перепрыгивай вентиляторы и пантографы, не прыгай высоко под птицами, собирай бананы.
 * Все размеры в «юнитах»: 1 юнит = высота экрана / 360.
 */
class GameView(ctx: Context) : View(ctx) {

    private class Obs(var x: Float, val type: Int, val w: Float, val h: Float, val alt: Float)
    private class Ban(var x: Float, val y: Float) {
        var taken = false
    }

    private val acc = Acc.load(ctx)
    private val sp = Prefs.sp(ctx)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val r = RectF()
    private val rnd = Random()

    private val obs = ArrayList<Obs>()
    private val bans = ArrayList<Ban>()

    private var u = 1f
    private var groundY = 0f
    private var sky: Shader? = null
    private var lastNs = 0L

    private var started = false
    private var dead = false
    private var deadAt = 0f
    private var time = 0f
    private var dist = 0f
    private var speed = 260f
    private var h0 = 0f
    private var vy = 0f
    private var jumps = 0
    private var phase = 0f
    private var sinceLast = 0f
    private var gap = 450f
    private var bananas = 0
    private var best = sp.getInt(Prefs.K_BEST, 0)
    private val pugU = 120f

    init {
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        u = h / 360f
        groundY = h * 0.66f
        sky = LinearGradient(
            0f, 0f, 0f, groundY, 0xFF7EC3F2.toInt(), 0xFFE3F4FF.toInt(), Shader.TileMode.CLAMP
        )
        resetGame(false)
    }

    private fun resetGame(start: Boolean) {
        obs.clear()
        bans.clear()
        dist = 0f
        speed = 260f
        h0 = 0f
        vy = 0f
        jumps = 0
        sinceLast = 0f
        gap = 450f
        bananas = 0
        dead = false
        started = start
    }

    private fun score() = (dist / 25f).toInt() + bananas * 5

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            if (!started) {
                started = true
                jump()
            } else if (dead) {
                if (time - deadAt > 0.4f) resetGame(true)
            } else {
                jump()
            }
        }
        return true
    }

    private fun jump() {
        if (h0 <= 0.01f) {
            vy = 560f
            jumps = 1
        } else if (jumps == 1) {
            vy = 470f
            jumps = 2
        }
    }

    private fun die() {
        dead = true
        deadAt = time
        val s = score()
        if (s > best) {
            best = s
            sp.edit().putInt(Prefs.K_BEST, best).apply()
        }
    }

    private fun spawn() {
        val x = width / u + 60f
        val roll = rnd.nextInt(10)
        val type = if (roll < 4) 0 else if (roll < 8) 1 else 2
        when (type) {
            0 -> obs.add(Obs(x, 0, 46f, 30f, 0f))
            1 -> obs.add(Obs(x, 1, 56f, 64f, 0f))
            else -> obs.add(Obs(x, 2, 36f, 24f, 56f))
        }
        if (type != 2) {
            val cx = x + obs[obs.size - 1].w / 2f
            bans.add(Ban(cx - 34f, 78f))
            bans.add(Ban(cx, 100f))
            bans.add(Ban(cx + 34f, 78f))
        } else {
            bans.add(Ban(x - 90f, 26f))
            bans.add(Ban(x - 60f, 26f))
        }
        sinceLast = 0f
        gap = speed * 0.85f + 140f + rnd.nextFloat() * 260f
    }

    private fun update(dt: Float) {
        time += dt
        if (!started || dead) return

        speed = min(560f, 260f + dist * 0.02f)
        dist += speed * dt
        phase += dt * speed / 22f

        vy -= 1500f * dt
        h0 += vy * dt
        if (h0 <= 0f) {
            h0 = 0f
            vy = 0f
            jumps = 0
        }

        val dx = speed * dt
        for (o in obs) o.x -= dx
        for (b in bans) b.x -= dx
        obs.removeAll { it.x < -120f }
        bans.removeAll { it.x < -60f || it.taken }
        sinceLast += dx
        if (sinceLast >= gap) spawn()

        // столкновения
        val px0 = pugU - 13f
        val px1 = pugU + 13f
        val py0 = h0 + 3f
        val py1 = h0 + 40f
        for (o in obs) {
            val sh = if (o.type == 1) 12f else 5f
            val ox0 = o.x + sh
            val ox1 = o.x + o.w - sh
            val oy0 = o.alt
            val oy1 = o.alt + o.h
            if (px1 > ox0 && px0 < ox1 && py1 > oy0 && py0 < oy1) {
                die()
                break
            }
        }
        // бананы
        for (b in bans) {
            val ddx = b.x - pugU
            val ddy = b.y - (h0 + 22f)
            if (!b.taken && ddx * ddx + ddy * ddy < 28f * 28f) {
                b.taken = true
                bananas++
            }
        }
    }

    override fun onDraw(c: Canvas) {
        val now = System.nanoTime()
        var dt = if (lastNs == 0L) 0.016f else (now - lastNs) / 1e9f
        lastNs = now
        if (dt > 0.05f) dt = 0.05f
        update(dt)
        drawScene(c)
        postInvalidateOnAnimation()
    }

    private fun hills(c: Canvas, off: Float, base: Float, amp: Float, wl: Float, color: Int) {
        val w = width.toFloat()
        val step = 10f * u
        path.reset()
        path.moveTo(0f, groundY)
        var x = 0f
        while (x <= w + step) {
            val s = sin((x + off) / (wl * u)) * 0.6f + sin((x + off) / (wl * u * 0.43f)) * 0.4f
            path.lineTo(x, base - amp * u * (0.5f + 0.5f * s))
            x += step
        }
        path.lineTo(w + step, groundY)
        path.close()
        p.style = Paint.Style.FILL
        p.color = color
        c.drawPath(path, p)
    }

    private fun drawScene(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val g = groundY

        // небо
        p.style = Paint.Style.FILL
        p.shader = sky
        c.drawRect(0f, 0f, w, g, p)
        p.shader = null

        // солнце
        p.color = 0x44FFF1A8
        c.drawCircle(w * 0.82f, h * 0.17f, 40f * u, p)
        p.color = 0xFFFFF1A8.toInt()
        c.drawCircle(w * 0.82f, h * 0.17f, 26f * u, p)

        // облака
        p.color = 0xCCFFFFFF.toInt()
        val span = w + 200f * u
        for (i in 0..3) {
            var cx = (i * span / 4f - dist * u * 0.05f) % span
            if (cx < 0f) cx += span
            cx -= 100f * u
            val cy = (36f + (i * 41) % 80) * u
            r.set(cx - 40f * u, cy - 10f * u, cx + 40f * u, cy + 12f * u)
            c.drawOval(r, p)
            r.set(cx - 20f * u, cy - 22f * u, cx + 24f * u, cy + 6f * u)
            c.drawOval(r, p)
        }

        // холмы
        hills(c, dist * u * 0.12f, g - 30f * u, 55f, 90f, 0xFFA5D2A8.toInt())
        hills(c, dist * u * 0.30f, g - 4f * u, 36f, 55f, 0xFF6DB37E.toInt())

        // столбы
        val spacing = 240f * u
        val offs = (dist * u * 0.7f) % spacing
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 3f * u
        p.color = 0xFF4E5B63.toInt()
        for (k in -1..(w / spacing).toInt() + 1) {
            val x = k * spacing - offs
            c.drawLine(x, g - 70f * u, x, g, p)
            c.drawLine(x - 14f * u, g - 62f * u, x + 14f * u, g - 62f * u, p)
        }

        // поезд
        p.style = Paint.Style.FILL
        p.color = 0xFFEFF2F4.toInt()
        c.drawRect(0f, g, w, h, p)
        p.color = 0xFFB0BEC5.toInt()
        c.drawRect(0f, g, w, g + 8f * u, p)
        p.color = 0xFFFFFFFF.toInt()
        c.drawRect(0f, g, w, g + 2f * u, p)

        // окна
        val ws = 92f * u
        val woff = (dist * u) % ws
        for (k in -1..(w / ws).toInt() + 1) {
            val x = k * ws - woff
            p.color = 0xFF263238.toInt()
            r.set(x, g + 16f * u, x + 78f * u, g + 50f * u)
            c.drawRoundRect(r, 8f * u, 8f * u, p)
            p.color = 0x22FFFFFF
            r.set(x + 6f * u, g + 18f * u, x + 30f * u, g + 24f * u)
            c.drawRoundRect(r, 3f * u, 3f * u, p)
        }
        // красная полоса
        p.color = 0xFFC62828.toInt()
        c.drawRect(0f, g + 62f * u, w, g + 72f * u, p)
        p.color = 0xFFCFD8DC.toInt()
        c.drawRect(0f, g + 72f * u, w, h, p)

        // вагоны и надпись
        val car = 520f * u
        val coff = (dist * u) % car
        tp.textAlign = Paint.Align.CENTER
        tp.textSize = 17f * u
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
        tp.color = 0xFF455A64.toInt()
        tp.clearShadowLayer()
        for (k in -1..(w / car).toInt() + 1) {
            val x = k * car - coff
            p.color = 0xFF78909C.toInt()
            c.drawRect(x - 3f * u, g, x + 3f * u, h, p)
            c.drawText("САПСАН", x + car / 2f, g + 100f * u, tp)
        }
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        // препятствия
        for (o in obs) drawObs(c, o)

        // бананы
        for (b in bans) {
            if (!b.taken) PugPainter.banana(c, b.x * u, g - b.y * u, 10f * u)
        }

        // мопс
        val mode = if (h0 > 0.5f) 3 else if (started && !dead) 1 else 0
        PugPainter.draw(c, pugU * u, g - h0 * u, 0.62f * u, true, phase, mode, time, acc)

        // интерфейс
        tp.color = 0xFFFFFFFF.toInt()
        tp.setShadowLayer(3f * u, 1f, 1f, 0x88000000.toInt())
        tp.textSize = 20f * u
        tp.textAlign = Paint.Align.LEFT
        c.drawText("Счёт: ${score()}", 16f * u, 30f * u, tp)
        c.drawText("🍌 $bananas", 16f * u, 56f * u, tp)
        tp.textAlign = Paint.Align.RIGHT
        c.drawText("Рекорд: $best", w - 16f * u, 30f * u, tp)
        tp.textAlign = Paint.Align.CENTER

        if (!started) {
            tp.textSize = 26f * u
            c.drawText("Тапни, чтобы прыгнуть", w / 2f, h * 0.30f, tp)
            tp.textSize = 16f * u
            c.drawText("Прыгай через вентиляторы и пантографы, собирай бананы", w / 2f, h * 0.30f + 28f * u, tp)
            c.drawText("В воздухе можно прыгнуть ещё раз", w / 2f, h * 0.30f + 52f * u, tp)
        } else if (dead) {
            p.style = Paint.Style.FILL
            p.color = 0x99000000.toInt()
            c.drawRect(0f, 0f, w, h, p)
            tp.textSize = 38f * u
            c.drawText("Игра окончена", w / 2f, h * 0.38f, tp)
            tp.textSize = 22f * u
            c.drawText("Счёт: ${score()}   Рекорд: $best", w / 2f, h * 0.38f + 40f * u, tp)
            tp.textSize = 18f * u
            c.drawText("Тапни, чтобы играть снова", w / 2f, h * 0.38f + 76f * u, tp)
        }
        tp.clearShadowLayer()
    }

    private fun drawObs(c: Canvas, o: Obs) {
        val sx = o.x * u
        val g = groundY
        val ow = o.w * u
        val oh = o.h * u
        when (o.type) {
            0 -> { // вентиляционный короб
                p.style = Paint.Style.FILL
                p.color = 0xFFB0BEC5.toInt()
                c.drawRect(sx, g - oh, sx + ow, g, p)
                p.color = 0xFF78909C.toInt()
                c.drawRect(sx - 3f * u, g - oh, sx + ow + 3f * u, g - oh + 6f * u, p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 1.5f * u
                for (i in 1..3) {
                    val y = g - oh + 6f * u + i * 5f * u
                    c.drawLine(sx + 4f * u, y, sx + ow - 4f * u, y, p)
                }
            }
            1 -> { // пантограф
                val cx = sx + ow / 2f
                p.style = Paint.Style.FILL
                p.color = 0xFF37474F.toInt()
                c.drawRect(sx + 8f * u, g - 8f * u, sx + ow - 8f * u, g, p)
                p.style = Paint.Style.STROKE
                p.strokeCap = Paint.Cap.ROUND
                p.color = 0xFF263238.toInt()
                p.strokeWidth = 3f * u
                c.drawLine(cx - 6f * u, g - 8f * u, cx - 16f * u, g - oh * 0.5f, p)
                c.drawLine(cx + 8f * u, g - 8f * u, cx - 16f * u, g - oh * 0.5f, p)
                c.drawLine(cx - 16f * u, g - oh * 0.5f, cx + 4f * u, g - oh + 4f * u, p)
                p.strokeWidth = 4f * u
                c.drawLine(cx - 14f * u, g - oh + 4f * u, cx + 22f * u, g - oh + 4f * u, p)
            }
            else -> { // птица
                val cx = sx + ow / 2f
                val cy = g - o.alt * u - oh / 2f
                p.style = Paint.Style.FILL
                p.color = 0xFF37474F.toInt()
                r.set(cx - 14f * u, cy - 7f * u, cx + 14f * u, cy + 7f * u)
                c.drawOval(r, p)
                c.drawCircle(cx - 14f * u, cy - 3f * u, 6f * u, p)
                p.color = 0xFFFFA000.toInt()
                path.reset()
                path.moveTo(cx - 19f * u, cy - 4f * u)
                path.lineTo(cx - 28f * u, cy - 1f * u)
                path.lineTo(cx - 19f * u, cy)
                path.close()
                c.drawPath(path, p)
                val wy = sin(time * 16f) * 12f * u
                p.color = 0xFF546E7A.toInt()
                path.reset()
                path.moveTo(cx - 6f * u, cy)
                path.lineTo(cx + 8f * u, cy)
                path.lineTo(cx + 1f * u, cy - 6f * u - wy)
                path.close()
                c.drawPath(path, p)
            }
        }
    }
}
