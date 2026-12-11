package com.pug.pet

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var toggle: Button
    private lateinit var status: TextView
    private lateinit var permBox: LinearLayout
    private val accBtns = ArrayList<Button>()
    private val labels = arrayOf(
        "🎖 Военная форма", "👔 Деловая одежда", "🚁 Кепка с пропеллером", "🍌 Банан"
    )
    private var askedNotif = false
    private var askedOverlay = false

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun shape(color: Int, r: Int = 24): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(r).toFloat()
        return g
    }

    private fun label(s: String, size: Float, bold: Boolean, color: Int, top: Int = 0): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(null, Typeface.BOLD)
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(top)
        t.layoutParams = lp
        return t
    }

    private fun mkBtn(text: String, color: Int, size: Float = 18f): Button {
        val b = Button(this)
        b.text = text
        b.isAllCaps = false
        b.textSize = size
        b.setTextColor(Color.WHITE)
        b.background = shape(color)
        b.setPadding(dp(16), dp(14), dp(16), dp(14))
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(10)
        b.layoutParams = lp
        return b
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(20), dp(32), dp(20), dp(28))
        val sv = ScrollView(this)
        sv.setBackgroundColor(0xFFFFF4E0.toInt())
        sv.addView(root)
        setContentView(sv)

        val dark = 0xFF3B2E28.toInt()
        root.addView(label("🐶 Мопс на экране", 28f, true, dark))

        // блок разрешения
        permBox = LinearLayout(this)
        permBox.orientation = LinearLayout.VERTICAL
        permBox.background = shape(0xFFFFE0E0.toInt(), 16)
        permBox.setPadding(dp(14), dp(12), dp(14), dp(14))
        val pl = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        pl.topMargin = dp(14)
        permBox.layoutParams = pl
        permBox.addView(label("Нужно разрешение «Поверх других окон», чтобы мопс бегал по экрану.", 15f, false, dark))
        val permBtn = mkBtn("Выдать разрешение", 0xFFD32F2F.toInt(), 16f)
        permBtn.setOnClickListener { requestOverlay() }
        permBox.addView(permBtn)
        root.addView(permBox)

        // ВКЛ / ВЫКЛ
        toggle = mkBtn("ВКЛ / ВЫКЛ", 0xFF8D8D8D.toInt(), 26f)
        toggle.setPadding(dp(16), dp(26), dp(16), dp(26))
        toggle.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                requestOverlay()
            } else {
                val i = Intent(this, PetService::class.java)
                if (PetService.instance != null) stopService(i) else startForegroundService(i)
                toggle.postDelayed({ refresh() }, 400)
            }
        }
        root.addView(toggle)

        status = label("", 15f, false, dark, 6)
        status.gravity = android.view.Gravity.CENTER
        root.addView(status)

        // покормить
        val feed = mkBtn("🍖 Покормить", 0xFFEF6C00.toInt(), 22f)
        feed.setOnClickListener {
            val s = PetService.instance
            if (s == null) {
                Toast.makeText(this, "Сначала нажми ВКЛ", Toast.LENGTH_SHORT).show()
            } else {
                s.feed()
            }
        }
        root.addView(feed)

        // аксессуары
        root.addView(label("Аксессуары", 20f, true, dark, 26))
        for (i in 0..3) {
            val b = mkBtn(labels[i], 0xFFBDBDBD.toInt(), 17f)
            b.setOnClickListener { onAcc(i) }
            accBtns.add(b)
            root.addView(b)
        }

        // игры
        root.addView(label("Мини-игры", 20f, true, dark, 26))
        val game = mkBtn("🚆 Мопс на крыше Сапсана", 0xFF1E88E5.toInt(), 18f)
        game.setOnClickListener { startActivity(Intent(this, GameActivity::class.java)) }
        root.addView(game)
        root.addView(label("В игре мопс будет в тех же аксессуарах, что ты выбрал.", 13f, false, 0xFF6D5A50.toInt(), 6))
    }

    private fun onAcc(i: Int) {
        val sp = Prefs.sp(this)
        val e = sp.edit()
        when (i) {
            0 -> e.putInt(Prefs.K_OUTFIT, if (sp.getInt(Prefs.K_OUTFIT, 0) == 1) 0 else 1)
            1 -> e.putInt(Prefs.K_OUTFIT, if (sp.getInt(Prefs.K_OUTFIT, 0) == 2) 0 else 2)
            2 -> e.putBoolean(Prefs.K_CAP, !sp.getBoolean(Prefs.K_CAP, false))
            3 -> e.putBoolean(Prefs.K_BANANA, !sp.getBoolean(Prefs.K_BANANA, false))
        }
        e.apply()
        PetService.instance?.reloadAcc()
        refresh()
    }

    private fun requestOverlay() {
        startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        )
    }

    private fun refresh() {
        val on = PetService.instance != null
        toggle.background = shape(if (on) 0xFF2E9E5B.toInt() else 0xFF8D8D8D.toInt())
        status.text = if (on) "● Мопс гуляет по экрану" else "○ Мопс спит"
        val a = Acc.load(this)
        val states = booleanArrayOf(a.outfit == 1, a.outfit == 2, a.cap, a.banana)
        for (i in 0..3) {
            accBtns[i].background = shape(if (states[i]) 0xFFF57C00.toInt() else 0xFFBDBDBD.toInt(), 18)
            accBtns[i].text = labels[i] + if (states[i]) "  ✓" else ""
        }
        permBox.visibility = if (Settings.canDrawOverlays(this)) View.GONE else View.VISIBLE
    }

    override fun onResume() {
        super.onResume()
        if (!Settings.canDrawOverlays(this)) {
            if (!askedOverlay) {
                askedOverlay = true
                requestOverlay()
            }
        } else if (!askedNotif) {
            askedNotif = true
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
        }
        refresh()
    }
}
