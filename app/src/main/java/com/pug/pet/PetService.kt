package com.pug.pet

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import java.util.Random
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Живёт в фоне и держит мопса (и миску) поверх всех окон */
class PetService : Service() {

    companion object {
        @Volatile
        var instance: PetService? = null

        private const val CH = "pug_pet"
        private const val WALK = 0
        private const val PAUSE = 1
        private const val TO_BOWL = 2
        private const val EAT = 3
        private const val HAPPY = 4
    }

    private lateinit var wm: WindowManager
    private var pet: PugView? = null
    private var petLp: WindowManager.LayoutParams? = null
    private var bowl: BowlView? = null
    private val handler = Handler(Looper.getMainLooper())
    private val rnd = Random()

    private var d = 1f
    private var winW = 0
    private var winH = 0
    private var px = 100f
    private var py = 300f
    private var tx = 100f
    private var ty = 300f
    private var state = PAUSE
    private var stateT = 1f
    private var held = false
    private var moved = false
    private var downX = 0f
    private var downY = 0f
    private var offX = 0f
    private var offY = 0f
    private var last = 0L
    private var t = 0f
    private val bowlTotal = 3.5f

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onCreate() {
        super.onCreate()
        instance = this
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        d = resources.displayMetrics.density
        startFg()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        try {
            createPet()
        } catch (e: Exception) {
            stopSelf()
            return
        }
        last = SystemClock.uptimeMillis()
        handler.post(tick)
    }

    private fun startFg() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Мопс", NotificationManager.IMPORTANCE_LOW))
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, CH)
            .setContentTitle("Мопс гуляет по экрану")
            .setContentText("Нажми, чтобы открыть управление")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    private fun overlayParams(w: Int, h: Int, touchable: Boolean): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val lp = WindowManager.LayoutParams(
            w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        return lp
    }

    @Suppress("DEPRECATION")
    private fun screen(): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.currentWindowMetrics.bounds
            return Pair(b.width(), b.height())
        }
        val dm = DisplayMetrics()
        wm.defaultDisplay.getRealMetrics(dm)
        return Pair(dm.widthPixels, dm.heightPixels)
    }

    private fun createPet() {
        val pv = PugView(this)
        pv.acc = Acc.load(this)
        winW = (140f * pv.S).toInt()
        winH = (102f * pv.S).toInt()
        val lp = overlayParams(winW, winH, true)

        pv.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    held = true
                    moved = false
                    downX = e.rawX
                    downY = e.rawY
                    offX = e.rawX - px
                    offY = e.rawY - py
                }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(e.rawX - downX) > 10f * d || abs(e.rawY - downY) > 10f * d) moved = true
                    if (moved) {
                        px = e.rawX - offX
                        py = e.rawY - offY
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    held = false
                    if (moved) {
                        if (bowl != null) {
                            state = TO_BOWL
                        } else {
                            state = PAUSE
                            stateT = 0.8f
                        }
                    } else if (e.actionMasked == MotionEvent.ACTION_UP) {
                        cheer()
                    }
                }
            }
            true
        }

        pickTarget()
        px = tx
        py = ty
        lp.x = px.toInt()
        lp.y = py.toInt()
        wm.addView(pv, lp)
        pet = pv
        petLp = lp
        pickTarget()
        state = WALK
    }

    private fun pickTarget() {
        val (w, h) = screen()
        val maxX = max(1f, (w - winW).toFloat())
        val minY = h * 0.08f
        val maxY = max(minY + 1f, h - winH - 60f * d)
        tx = rnd.nextFloat() * maxX
        ty = minY + rnd.nextFloat() * (maxY - minY)
    }

    private val tick = object : Runnable {
        override fun run() {
            val now = SystemClock.uptimeMillis()
            var dt = (now - last) / 1000f
            last = now
            if (dt > 0.05f) dt = 0.05f
            update(dt)
            handler.postDelayed(this, 33)
        }
    }

    private fun update(dt: Float) {
        val pv = pet ?: return
        val lp = petLp ?: return
        t += dt
        pv.t = t
        if (pv.heartT < 5f) pv.heartT += dt

        if (held) {
            pv.mode = 3
        } else {
            when (state) {
                WALK, TO_BOWL -> {
                    val sp = (if (state == TO_BOWL) 170f else 100f) * d
                    val dx = tx - px
                    val dy = ty - py
                    val dist = sqrt(dx * dx + dy * dy)
                    if (dist < 6f * d) {
                        if (state == WALK) {
                            state = PAUSE
                            stateT = 0.6f + rnd.nextFloat() * 2f
                            pv.mode = 0
                        } else {
                            state = EAT
                            stateT = bowlTotal
                            pv.right = true
                            pv.mode = 2
                        }
                    } else {
                        val step = min(dist, sp * dt)
                        px += dx / dist * step
                        py += dy / dist * step
                        if (abs(dx) > 3f * d) pv.right = dx > 0f
                        pv.mode = 1
                        pv.phase += dt * (if (state == TO_BOWL) 17f else 12f)
                    }
                }
                PAUSE -> {
                    pv.mode = 0
                    stateT -= dt
                    if (stateT <= 0f) {
                        pickTarget()
                        state = WALK
                    }
                }
                EAT -> {
                    pv.mode = 2
                    stateT -= dt
                    bowl?.level = max(0f, stateT / bowlTotal)
                    bowl?.invalidate()
                    if (stateT <= 0f) {
                        removeBowl()
                        state = HAPPY
                        stateT = 1.6f
                        pv.heartT = 0f
                    }
                }
                HAPPY -> {
                    pv.mode = 4
                    stateT -= dt
                    if (stateT <= 0f) {
                        state = PAUSE
                        stateT = 0.8f
                    }
                }
            }
        }

        lp.x = px.toInt()
        lp.y = py.toInt()
        try {
            wm.updateViewLayout(pv, lp)
        } catch (e: Exception) {
        }
        pv.invalidate()
    }

    /** Кнопка «Покормить» */
    fun feed() {
        if (bowl != null || state == EAT || state == TO_BOWL) return
        val pv = pet ?: return
        val (w, h) = screen()
        val bw = (70f * d).toInt()
        val bh = (46f * d).toInt()
        val bv = BowlView(this)
        val lp = overlayParams(bw, bh, false)
        lp.x = w - bw - (14f * d).toInt()
        lp.y = h - bh - (110f * d).toInt()
        try {
            wm.addView(bv, lp)
        } catch (e: Exception) {
            return
        }
        bowl = bv
        val bcx = lp.x + bw / 2f
        tx = bcx - 104f * pv.S
        ty = lp.y + bh / 2f + 28f * pv.S - 98f * pv.S
        state = TO_BOWL
    }

    fun reloadAcc() {
        pet?.acc = Acc.load(this)
    }

    private fun cheer() {
        if (state == EAT || state == TO_BOWL) return
        state = HAPPY
        stateT = 1.4f
        pet?.heartT = 0f
    }

    private fun removeBowl() {
        val b = bowl ?: return
        try {
            wm.removeView(b)
        } catch (e: Exception) {
        }
        bowl = null
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        removeBowl()
        pet?.let {
            try {
                wm.removeView(it)
            } catch (e: Exception) {
            }
        }
        pet = null
        instance = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
