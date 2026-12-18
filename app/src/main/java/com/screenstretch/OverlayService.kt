package com.screenstretch

import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.*
import android.widget.*
import androidx.core.app.NotificationCompat
import rikka.shizuku.Shizuku

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var rootView: LinearLayout
    private var params: WindowManager.LayoutParams? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        startForeground(2, buildNotification())
        buildOverlay()
    }

    private fun buildOverlay() {
        rootView = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        val btn = TextView(this).apply {
            text = "⚙"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xCC222222.toInt())
            }
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        }

        val panelView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xDD111111.toInt())
            setPadding(dp(8), dp(8), dp(8), dp(8))
            visibility = View.GONE
        }

        val presets = listOf(
            "1.0x" to 1.0f, "1.25x" to 1.25f, "1.5x" to 1.5f,
            "2.0x" to 2.0f, "2.5x" to 2.5f, "3.0x" to 3.0f
        )
        for ((label, scale) in presets) {
            panelView.addView(makeBtn(label) { apply(scale) })
        }
        panelView.addView(makeBtn("RESET") { resetAll() })
        panelView.addView(makeBtn("FECHAR") { panelView.visibility = View.GONE })

        rootView.addView(btn)
        rootView.addView(panelView)

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(20)
            y = dp(120)
        }

        btn.setOnClickListener {
            panelView.visibility = if (panelView.visibility == View.GONE) View.VISIBLE else View.GONE
        }

        val touch = object : View.OnTouchListener {
            private var ix = 0; private var iy = 0; private var tx = 0; private var ty = 0
            private var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        ix = params!!.x; iy = params!!.y
                        tx = e.rawX.toInt(); ty = e.rawY.toInt()
                        moved = false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params!!.x = ix + (e.rawX.toInt() - tx)
                        params!!.y = iy + (e.rawY.toInt() - ty)
                        wm.updateViewLayout(rootView, params)
                        moved = true
                    }
                    MotionEvent.ACTION_UP -> if (!moved) v.performClick()
                }
                return true
            }
        }
        btn.setOnTouchListener(touch)

        wm.addView(rootView, params)
    }

    private fun makeBtn(label: String, onClick: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 14f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        setPadding(dp(12), dp(8), dp(12), dp(8))
        setOnClickListener { onClick() }
    }

    private fun apply(scale: Float) {
        if (!Shizuku.pingBinder()) { toast("Shizuku não está rodando"); return }
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            toast("Abra o app e libere o Shizuku"); return
        }
        val prefs = getSharedPreferences("prefs", MODE_PRIVATE)
        val baseDpi = prefs.getInt("baseDpi", resources.displayMetrics.densityDpi)
        val baseW = prefs.getInt("baseW", resources.displayMetrics.widthPixels)
        val baseH = prefs.getInt("baseH", resources.displayMetrics.heightPixels)

        runShell("wm density ${(baseDpi * scale).toInt()}")
        runShell("wm size ${(baseW * scale).toInt()}x${(baseH * scale).toInt()}")
        toast("Aplicado %.2fx".format(scale))
    }

    private fun resetAll() {
        if (!Shizuku.pingBinder()) return
        runShell("wm density reset")
        runShell("wm size reset")
        toast("Resetado")
    }

    private fun runShell(cmd: String) {
        try {
            Shizuku.newProcess(arrayOf("sh", "-c", cmd), null, null).waitFor()
        } catch (e: Exception) { toast("Erro: ${e.message}") }
    }

    private fun toast(m: String) = Handler(Looper.getMainLooper()).post {
        Toast.makeText(this, m, Toast.LENGTH_SHORT).show()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel("ss_ov", "ScreenStretch Overlay", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    private fun buildNotification() = NotificationCompat.Builder(this, "ss_ov")
        .setContentTitle("ScreenStretch")
        .setContentText("Botão flutuante ativo")
        .setSmallIcon(android.R.drawable.ic_menu_manage)
        .build()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        if (::rootView.isInitialized) wm.removeView(rootView)
    }
}
