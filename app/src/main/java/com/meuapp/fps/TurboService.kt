package com.meuapp.fps

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings

class TurboService : Service() {

    companion object {
        @Volatile
        var rodando = false
    }

    @Volatile
    private var laco = false

    @Volatile
    private var ocupado = false

    private var vistoJogo = 0
    private var vistoFora = 0
    private var ligouAuto = false
    private var fpsPorNos = false
    private var ultimoAviso = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        iniciarNotificacao()
        if (!laco) {
            laco = true
            rodando = true
            Thread { executar() }.start()
        }
        return START_STICKY
    }

    private fun iniciarNotificacao() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel("turbo", "Game Turbo", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val notif = Notification.Builder(this, "turbo")
            .setContentTitle("Turbo automático ativo")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(3, notif, 0x40000000)
        } else {
            startForeground(3, notif)
        }
    }

    private fun executar() {
        while (laco) {
            try {
                passo()
            } catch (e: Throwable) {
            }
            try {
                Thread.sleep(4000)
            } catch (e: Throwable) {
            }
        }
    }

    private fun passo() {
        if (!Atalhos.shizukuOk()) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isInteractive) return
        val jogo = GameTurbo.jogo(this)
        if (jogo.isEmpty()) return

        val r = Atalhos.rodar("dumpsys activity activities | grep ResumedActivity")
        val noJogo = r.contains(jogo)
        if (noJogo) {
            vistoJogo++
            vistoFora = 0
        } else {
            vistoFora++
            vistoJogo = 0
        }

        if (noJogo && vistoJogo >= 2 && !ocupado && !GameTurbo.ativo(this)) {
            ligar()
        }
        if (noJogo) {
            vigiarCalor()
            if (vistoJogo >= 2) ligarFps()
        }
        if (!noJogo && vistoFora >= 4 && ligouAuto && !ocupado) {
            desligar()
        }
    }

    private fun ligar() {
        ocupado = true
        GameTurbo.ligar(this) { msg ->
            ligouAuto = GameTurbo.ativo(this)
            ocupado = false
            Atalhos.aviso(this, msg)
        }
    }

    private fun desligar() {
        ocupado = true
        pararFps()
        GameTurbo.restaurar(this) { msg ->
            ligouAuto = false
            ocupado = false
            Atalhos.aviso(this, "Saiu do jogo. " + msg)
        }
    }

    private fun overlayRodando(): Boolean {
        return try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            @Suppress("DEPRECATION")
            am.getRunningServices(100).any {
                it.service.className == OverlayService::class.java.name
            }
        } catch (e: Throwable) {
            false
        }
    }

    private fun ligarFps() {
        if (!GameTurbo.opcao(this, "auto_fps", true)) return
        if (fpsPorNos || overlayRodando()) return
        if (!Settings.canDrawOverlays(this)) return
        try {
            startForegroundService(Intent(this, OverlayService::class.java))
            fpsPorNos = true
        } catch (e: Throwable) {
        }
    }

    private fun pararFps() {
        if (!fpsPorNos) return
        try {
            stopService(Intent(this, OverlayService::class.java))
        } catch (e: Throwable) {
        }
        fpsPorNos = false
    }

    private fun vigiarCalor() {
        val limite = Atalhos.getI(this, "turbo_calor", 42)
        if (limite <= 0) return
        val t = GameTurbo.temperatura(this)
        val agora = System.currentTimeMillis()
        if (t >= limite && agora - ultimoAviso > 180000L) {
            ultimoAviso = agora
            Atalhos.aviso(this, "⚠ Celular quente: " + t + " °C. Faça uma pausa ou tire a capa.")
        }
    }

    override fun onDestroy() {
        laco = false
        rodando = false
        pararFps()
        if (ligouAuto && GameTurbo.ativo(this)) {
            GameTurbo.restaurar(this) { }
        }
        super.onDestroy()
    }
}
