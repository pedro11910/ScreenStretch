package com.screenstretch

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuProvider

class MainActivity : AppCompatActivity() {

    private val REQ = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ShizukuProvider.enableMultiProcessSupport(true)

        val dm = resources.displayMetrics
        getSharedPreferences("prefs", MODE_PRIVATE).edit()
            .putInt("baseDpi", dm.densityDpi)
            .putInt("baseW", dm.widthPixels)
            .putInt("baseH", dm.heightPixels)
            .apply()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 120, 60, 60)
        }

        val askShizukuBtn = Button(this).apply {
            text = "1. LIBERAR SHIZUKU"
            setOnClickListener { askShizuku() }
        }

        val overlayBtn = Button(this).apply {
            text = "2. ATIVAR BOTÃO FLUTUANTE"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                    toast("Autorize 'Sobrepor a outros apps' e toque de novo")
                    return@setOnClickListener
                }
                startForegroundService(Intent(this@MainActivity, OverlayService::class.java))
                toast("Botão flutuante ativo")
                moveTaskToBack(true)
            }
        }

        val stopBtn = Button(this).apply {
            text = "3. PARAR BOTÃO FLUTUANTE"
            setOnClickListener {
                stopService(Intent(this@MainActivity, OverlayService::class.java))
                toast("Parado")
            }
        }

        val resetBtn = Button(this).apply {
            text = "RESETAR TELA (1.0x)"
            setOnClickListener {
                if (!ensureShizuku()) return@setOnClickListener
                runShell("wm density reset")
                runShell("wm size reset")
                toast("Resetado")
            }
        }

        root.addView(askShizukuBtn)
        root.addView(overlayBtn)
        root.addView(stopBtn)
        root.addView(resetBtn)
        setContentView(root)

        Shizuku.addRequestPermissionResultListener { _, result ->
            if (result == android.content.pm.PackageManager.PERMISSION_GRANTED)
                toast("Shizuku liberado")
            else toast("Shizuku negado")
        }
    }

    private fun askShizuku() {
        if (!Shizuku.pingBinder()) {
            toast("Abra o Shizuku e inicie o serviço primeiro")
            return
        }
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(REQ)
        } else {
            toast("Shizuku já liberado")
        }
    }

    private fun ensureShizuku(): Boolean {
        if (!Shizuku.pingBinder()) { toast("Abra o Shizuku e inicie"); return false }
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(REQ)
            return false
        }
        return true
    }

    private fun runShell(cmd: String) {
        try {
            Shizuku.newProcess(arrayOf("sh", "-c", cmd), null, null).waitFor()
        } catch (e: Exception) {
            toast("Erro: ${e.message}")
        }
    }

    private fun toast(msg: String) = Handler(Looper.getMainLooper()).post {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
