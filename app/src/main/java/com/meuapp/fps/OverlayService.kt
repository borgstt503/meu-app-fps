package com.meuapp.fps

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

class OverlayService : Service() {

    private var wm: WindowManager? = null
    private var texto: TextView? = null
    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    private var fpsTexto = "--"

    @Volatile
    private var ativo = false

    private var camada: String? = null
    private var ultimaBusca = 0L
    private val pacotes = listOf("com.dts.freefireth", "com.dts.freefiremax")

    private val atualiza = object : Runnable {
        override fun run() {
            texto?.text = "FPS  " + fpsTexto
            handler.postDelayed(this, 1000)
        }
    }

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        iniciarNotificacao()
        if (texto == null) criarOverlay()
        iniciarMedicao()
        return START_STICKY
    }

    private fun iniciarNotificacao() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel("overlay", "Overlay", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val notif = Notification.Builder(this, "overlay")
            .setContentTitle("FPS ativo")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notif, 0x40000000)
        } else {
            startForeground(1, notif)
        }
    }

    private fun criarOverlay() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager

        val t = TextView(this)
        t.textSize = when (Atalhos.getI(this, "fps_tam", 0)) {
            1 -> 14f
            2 -> 18f
            else -> 11f
        }
        t.setTextColor(Color.WHITE)
        t.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        t.letterSpacing = 0.15f
        t.setShadowLayer(6f, 0f, 0f, Color.BLACK)
        t.setPadding(dp(6), dp(2), dp(6), dp(2))
        texto = t

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = when (Atalhos.getI(this, "fps_pos", 0)) {
            1 -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            2 -> Gravity.BOTTOM or Gravity.END
            3 -> Gravity.TOP or Gravity.START
            else -> Gravity.BOTTOM or Gravity.START
        }
        params.x = dp(4)
        params.y = dp(2)

        wm?.addView(t, params)
        handler.post(atualiza)
    }

    private fun iniciarMedicao() {
        if (ativo) return
        ativo = true
        Thread {
            while (ativo) {
                try {
                    fpsTexto = medir()
                } catch (e: Throwable) {
                    fpsTexto = "--"
                }
                try {
                    Thread.sleep(1000)
                } catch (e: Throwable) {
                }
            }
        }.start()
    }

    private fun medir(): String {
        if (!Atalhos.shizukuOk()) return "--"
        val agora = System.currentTimeMillis()
        if (camada == null) {
            if (agora - ultimaBusca < 3000) return "?"
            ultimaBusca = agora
            camada = acharCamada()
            if (camada == null) return "?"
        }
        val saida = Atalhos.rodar("dumpsys SurfaceFlinger --latency '" + camada + "'")
        val fps = calcular(saida)
        if (fps < 0) {
            camada = null
            return "?"
        }
        return fps.toString()
    }

    private fun acharCamada(): String? {
        val linhas = Atalhos.rodar("dumpsys SurfaceFlinger --list").lines()
        for (l in linhas) {
            val ehJogo = pacotes.any { l.contains(it) }
            val lixo = l.contains("Background") || l.contains("Bounds")
            if (ehJogo && l.contains("SurfaceView") && !lixo) return l.trim()
        }
        for (l in linhas) {
            val ehJogo = pacotes.any { l.contains(it) }
            val lixo = l.contains("Background") || l.contains("Bounds")
            if (ehJogo && !lixo) return l.trim()
        }
        return null
    }

    private fun calcular(saida: String): Int {
        val tempos = ArrayList<Long>()
        val linhas = saida.lines()
        for (i in 1 until linhas.size) {
            val p = linhas[i].trim().split(Regex("\\s+"))
            if (p.size >= 3) {
                val t = p[1].toLongOrNull() ?: continue
                if (t > 0L && t != Long.MAX_VALUE) tempos.add(t)
            }
        }
        if (tempos.size < 2) return -1
        val ultimo = tempos.maxOrNull() ?: return -1
        if (System.nanoTime() - ultimo > 2000000000L) return 0

        val janela = tempos.filter { it > ultimo - 1000000000L }.sorted()
        if (janela.size < 2) return 0
        val span = janela.last() - janela.first()
        if (span <= 0L) return 0
        return Math.round((janela.size - 1) * 1000000000.0 / span).toInt()
    }

    override fun onDestroy() {
        ativo = false
        handler.removeCallbacks(atualiza)
        texto?.let {
            try {
                wm?.removeView(it)
            } catch (e: Throwable) {
            }
        }
        texto = null
        super.onDestroy()
    }
}
