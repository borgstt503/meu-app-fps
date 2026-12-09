package com.meuapp.fps

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import rikka.shizuku.Shizuku

private class MTarefa(val id: Int, val pkg: String, val l: Int, val t: Int, val r: Int, val b: Int)

private class MBarra(
    val id: Int,
    val view: LinearLayout,
    val lp: WindowManager.LayoutParams,
    var tarefa: MTarefa,
    var arrastando: Boolean
)

private class CursorOverlayView(c: Context, val bmp: Bitmap) : View(c) {
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawBitmap(bmp, 0f, 0f, null)
    }
}

class MolduraService : Service() {

    private var wm: WindowManager? = null
    private val handler = Handler(Looper.getMainLooper())
    private val barras = HashMap<Int, MBarra>()
    private val anteriores = HashMap<Int, IntArray>()
    private val bordas = ArrayList<View>()
    private var homePkg: String? = null
    private var largura = 0
    private var altura = 0

    @Volatile
    private var moldAtiva = false

    @Volatile
    private var primeiraLeitura = true

    private var cursorView: View? = null
    private var cursorLp: WindowManager.LayoutParams? = null
    private var procCursor: Process? = null
    private var ultX = -1f
    private var ultY = -1f
    private var hotX = 0f
    private var hotY = 0f

    @Volatile
    private var rodandoCursor = false

    @Volatile
    private var eventosLidos = 0

    @Volatile
    private var px = 0f

    @Volatile
    private var py = 0f

    private val loopCursor = object : Runnable {
        override fun run() {
            if (cursorView != null) {
                if (px != ultX || py != ultY) {
                    posicionar()
                    ultX = px
                    ultY = py
                }
                handler.postDelayed(this, 16)
            }
        }
    }

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        iniciarNotificacao()
        when (intent?.getStringExtra("acao")) {
            "moldura_on" -> Atalhos.setB(this, "moldura_on", true)
            "moldura_off" -> Atalhos.setB(this, "moldura_on", false)
            "cursor_on" -> Atalhos.setB(this, "cursor_on", true)
            "cursor_off" -> Atalhos.setB(this, "cursor_on", false)
        }
        if (wm == null) wm = getSystemService(WINDOW_SERVICE) as WindowManager
        atualizarTela()

        val mold = Atalhos.getB(this, "moldura_on", false)
        val cur = Atalhos.getB(this, "cursor_on", false)
        if ((mold || cur) && !Settings.canDrawOverlays(this)) {
            Atalhos.aviso(this, "Ative 'Exibir sobre outros apps' para o Sent")
            stopSelf()
            return START_NOT_STICKY
        }
        if (mold) iniciarMoldura() else pararMoldura()
        if (cur) iniciarCursor() else pararCursor()
        if (!mold && !cur) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun iniciarNotificacao() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel("moldura", "Moldura e cursor", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val notif = Notification.Builder(this, "moldura")
            .setContentTitle("Moldura e cursor ativos")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(4, notif, 0x40000000)
        } else {
            startForeground(4, notif)
        }
    }

    @Suppress("DEPRECATION")
    private fun atualizarTela() {
        val dm = DisplayMetrics()
        wm?.defaultDisplay?.getRealMetrics(dm)
        largura = dm.widthPixels
        altura = dm.heightPixels
    }

    private fun overlayTipo(): Int {
        return WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    }

    private fun alinhar(x: Float?, y: Float?) {
        if (x != null) px = x.coerceIn(0f, (largura - 1).toFloat())
        if (y != null) py = y.coerceIn(0f, (altura - 1).toFloat())
    }

    private fun interpretar(s: String): List<MTarefa> {
        val reg = Regex(
            "taskId=(\\d+):\\s*([\\w.]+)(?:/\\S*)?\\s+bounds=\\[(-?\\d+),(-?\\d+)\\]\\[(-?\\d+),(-?\\d+)\\]"
        )
        val out = ArrayList<MTarefa>()
        for (ln in s.lines()) {
            if (ln.contains("visible=false")) continue
            val m = reg.find(ln) ?: continue
            val g = m.groupValues
            val pkg = g[2]
            if (pkg == packageName || pkg == "com.android.systemui" || pkg == homePkg) continue
            val l = g[3].toInt()
            val t = g[4].toInt()
            val r = g[5].toInt()
            val b = g[6].toInt()
            val w = r - l
            val h = b - t
            if (w >= largura * 0.95 && h >= altura * 0.9) continue
            if (w < dp(100) || h < dp(60)) continue
            out.add(MTarefa(g[1].toInt(), pkg, l, t, r, b))
        }
        return out
    }

    private fun iniciarMoldura() {
        if (moldAtiva) return
        moldAtiva = true
        primeiraLeitura = true
        val i = Intent(Intent.ACTION_MAIN)
        i.addCategory(Intent.CATEGORY_HOME)
        homePkg = packageManager.resolveActivity(i, 0)?.activityInfo?.packageName
        Thread {
            while (moldAtiva) {
                try {
                    if (Atalhos.shizukuOk()) {
                        val s = Atalhos.rodar("am stack list 2>&1")
                        val lista = interpretar(s)
                        handler.post { if (moldAtiva) sincronizar(lista) }
                        if (primeiraLeitura) {
                            primeiraLeitura = false
                            if (!s.contains("taskId=")) {
                                Atalhos.aviso(this, "Moldura: não entendi a lista de janelas: " + s.take(90))
                            } else if (lista.isEmpty()) {
                                Atalhos.aviso(this, "Moldura ligada: nenhuma janela livre agora. Abra um app em janela.")
                            } else {
                                Atalhos.aviso(this, "Moldura ligada: " + lista.size + " janela(s) livre(s)")
                            }
                        }
                    } else if (primeiraLeitura) {
                        primeiraLeitura = false
                        Atalhos.aviso(this, "Moldura: ligue o Shizuku e autorize o app")
                    }
                } catch (e: Throwable) {
                }
                try {
                    Thread.sleep(1000)
                } catch (e: Throwable) {
                }
            }
        }.start()
    }

    private fun pararMoldura() {
        moldAtiva = false
        for (id in barras.keys.toList()) removerBarra(id)
        anteriores.clear()
    }

    private fun sincronizar(lista: List<MTarefa>) {
        atualizarTela()
        val ids = lista.map { it.id }.toSet()
        for (id in barras.keys.toList()) {
            if (!ids.contains(id)) removerBarra(id)
        }
        for (t in lista) {
            val b = barras[t.id]
            if (b == null) criarBarra(t) else if (!b.arrastando) atualizarBarra(b, t)
        }
    }

    private fun atualizarBarra(b: MBarra, t: MTarefa) {
        b.tarefa = t
        val nl = t.l
        val nt = maxOf(0, t.t)
        val nw = t.r - t.l
        if (b.lp.x != nl || b.lp.y != nt || b.lp.width != nw) {
            b.lp.x = nl
            b.lp.y = nt
            b.lp.width = nw
            try {
                wm?.updateViewLayout(b.view, b.lp)
            } catch (e: Throwable) {
            }
        }
    }

    private fun removerBarra(id: Int) {
        val b = barras.remove(id) ?: return
        try {
            wm?.removeView(b.view)
        } catch (e: Throwable) {
        }
    }

    private fun redimensionar(id: Int, l: Int, t: Int, r: Int, b: Int) {
        Thread {
            Atalhos.rodar("am task resize " + id + " " + l + " " + t + " " + r + " " + b + " 2>&1")
        }.start()
    }

    private fun maximizar(b: MBarra) {
        val t = b.tarefa
        val ant = anteriores[t.id]
        if (ant == null) {
            anteriores[t.id] = intArrayOf(t.l, t.t, t.r, t.b)
            redimensionar(t.id, 0, 0, largura, altura)
        } else {
            anteriores.remove(t.id)
            redimensionar(t.id, ant[0], ant[1], ant[2], ant[3])
        }
    }

    private fun minimizar(b: MBarra) {
        val t = b.tarefa
        val ant = anteriores[t.id]
        if (ant == null) {
            anteriores[t.id] = intArrayOf(t.l, t.t, t.r, t.b)
            redimensionar(t.id, largura - dp(320), altura - dp(240), largura - dp(10), altura - dp(10))
        } else {
            anteriores.remove(t.id)
            redimensionar(t.id, ant[0], ant[1], ant[2], ant[3])
        }
    }

    private fun fechar(b: MBarra) {
        val p = b.tarefa.pkg
        Thread { Atalhos.rodar("am force-stop " + p) }.start()
    }

    private fun botao(txt: String, cor: Int, acao: () -> Unit): TextView {
        val v = TextView(this)
        v.text = txt
        v.setTextColor(cor)
        v.textSize = 15f
        v.gravity = Gravity.CENTER
        v.setPadding(dp(11), 0, dp(11), 0)
        v.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.MATCH_PARENT
        )
        v.setOnClickListener { acao() }
        return v
    }

    private fun criarBarra(t: MTarefa) {
        val r = dp(10).toFloat()
        val fundo = GradientDrawable()
        fundo.setColor(Atalhos.comAlfa(Atalhos.cartaoTema(this), 0xF5))
        fundo.cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)

        val v = LinearLayout(this)
        v.orientation = LinearLayout.HORIZONTAL
        v.gravity = Gravity.CENTER_VERTICAL
        v.background = fundo
        v.setPadding(dp(12), 0, dp(2), 0)
        v.setOnHoverListener { _, e ->
            if (cursorView != null) alinhar(e.rawX, e.rawY)
            false
        }

        val lp = WindowManager.LayoutParams(
            t.r - t.l,
            dp(32),
            overlayTipo(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = t.l
        lp.y = maxOf(0, t.t)

        val b = MBarra(t.id, v, lp, t, false)

        val titulo = TextView(this)
        titulo.text = Atalhos.nomeDe(this, t.pkg)
        titulo.setTextColor(Atalhos.claroTema(this))
        titulo.textSize = 12f
        titulo.maxLines = 1
        titulo.gravity = Gravity.CENTER_VERTICAL
        titulo.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        arrastar(titulo, b)

        v.addView(titulo)
        v.addView(botao("–", Atalhos.claroTema(this)) { minimizar(b) })
        v.addView(botao("▢", Atalhos.claroTema(this)) { maximizar(b) })
        v.addView(botao("✕", Color.parseColor("#FF6B6B")) { fechar(b) })

        try {
            wm?.addView(v, lp)
            barras[t.id] = b
        } catch (e: Throwable) {
        }
    }

    private fun arrastar(alvo: View, b: MBarra) {
        var sx = 0
        var sy = 0
        var dx = 0f
        var dy = 0f
        alvo.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = b.lp.x
                    sy = b.lp.y
                    dx = e.rawX
                    dy = e.rawY
                    b.arrastando = true
                }
                MotionEvent.ACTION_MOVE -> {
                    b.lp.x = sx + (e.rawX - dx).toInt()
                    b.lp.y = sy + (e.rawY - dy).toInt()
                    try {
                        wm?.updateViewLayout(b.view, b.lp)
                    } catch (x: Throwable) {
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    b.arrastando = false
                    val t = b.tarefa
                    val w = t.r - t.l
                    val h = t.b - t.t
                    val nl = b.lp.x
                    val nt = b.lp.y
                    redimensionar(t.id, nl, nt, nl + w, nt + h)
                }
            }
            true
        }
    }

    private fun abrirProcesso(cmd: String): Process? {
        return try {
            val m = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            m.isAccessible = true
            m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
        } catch (e: Throwable) {
            null
        }
    }

    private fun criarBorda(w: Int, h: Int, gravidade: Int, aoHover: (MotionEvent) -> Unit) {
        val v = View(this)
        v.setOnHoverListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_HOVER_ENTER ||
                e.actionMasked == MotionEvent.ACTION_HOVER_MOVE
            ) {
                aoHover(e)
            }
            false
        }
        val lp = WindowManager.LayoutParams(
            w,
            h,
            overlayTipo(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = gravidade
        try {
            wm?.addView(v, lp)
            bordas.add(v)
        } catch (e: Throwable) {
        }
    }

    private fun criarBordas() {
        val g = dp(2)
        criarBorda(g, altura, Gravity.TOP or Gravity.START) { e -> alinhar(0f, e.rawY) }
        criarBorda(g, altura, Gravity.TOP or Gravity.END) { e -> alinhar((largura - 1).toFloat(), e.rawY) }
        criarBorda(largura, g, Gravity.TOP or Gravity.START) { e -> alinhar(e.rawX, 0f) }
        criarBorda(largura, g, Gravity.BOTTOM or Gravity.START) { e -> alinhar(e.rawX, (altura - 1).toFloat()) }
    }

    private fun removerBordas() {
        for (v in bordas) {
            try {
                wm?.removeView(v)
            } catch (e: Throwable) {
            }
        }
        bordas.clear()
    }

    private fun iniciarCursor() {
        if (cursorView != null) return

        val bmp = Aparencia.previa(this)
        val h = Atalhos.hotspot(Atalhos.indiceCursor(this), bmp.width.toFloat())
        hotX = h.first
        hotY = h.second

        val v = CursorOverlayView(this, bmp)
        val lp = WindowManager.LayoutParams(
            bmp.width,
            bmp.height,
            overlayTipo(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START

        px = largura / 2f
        py = altura / 2f
        ultX = -1f
        try {
            criarBordas()
            wm?.addView(v, lp)
            cursorView = v
            cursorLp = lp
        } catch (e: Throwable) {
            Atalhos.aviso(this, "Cursor: não consegui desenhar por cima dos apps")
            return
        }
        handler.post(loopCursor)

        eventosLidos = 0
        rodandoCursor = true

        handler.postDelayed({
            if (cursorView != null) {
                if (eventosLidos == 0) {
                    Atalhos.aviso(
                        this,
                        "Cursor: nenhum movimento do mouse chegou. O GG Mouse Pro ou o Panda pode estar segurando o mouse. Teste com eles fechados."
                    )
                } else {
                    Atalhos.aviso(this, "Cursor: lendo o mouse (" + eventosLidos + " movimentos)")
                }
            }
        }, 4000)

        Thread {
            val p = abrirProcesso("getevent -lt 2>&1")
            if (p == null) {
                Atalhos.aviso(this, "Cursor: não consegui ler o mouse")
                return@Thread
            }
            procCursor = p
            Atalhos.aviso(this, "Cursor ligado. Encoste o mouse em uma borda da tela para alinhar.")

            val vel = Settings.System.getInt(contentResolver, "pointer_speed", 0)
            val base = Math.pow(2.0, vel / 4.0)
            val regT = Regex("\\[\\s*(\\d+\\.\\d+)\\]")
            val regX = Regex("EV_REL\\s+REL_X\\s+([0-9a-fA-F]{8})")
            val regY = Regex("EV_REL\\s+REL_Y\\s+([0-9a-fA-F]{8})")
            var ax = 0.0
            var ay = 0.0
            var rawX = 0.0
            var rawY = 0.0
            var tAtual = 0.0
            var ultT = 0.0
            val hist = ArrayList<DoubleArray>()
            try {
                val r = p.inputStream.bufferedReader()
                while (rodandoCursor) {
                    val ln = r.readLine() ?: break
                    val mt = regT.find(ln)
                    if (mt != null) tAtual = mt.groupValues[1].toDouble() * 1000.0
                    val mx = regX.find(ln)
                    if (mx != null) {
                        ax += java.lang.Long.parseLong(mx.groupValues[1], 16).toInt().toDouble()
                        continue
                    }
                    val my = regY.find(ln)
                    if (my != null) {
                        ay += java.lang.Long.parseLong(my.groupValues[1], 16).toInt().toDouble()
                        continue
                    }
                    if (ln.contains("SYN_REPORT")) {
                        if (ax == 0.0 && ay == 0.0) continue
                        val t = if (tAtual > 0.0) tAtual else System.nanoTime() / 1000000.0
                        if (t - ultT > 100.0) hist.clear()
                        ultT = t
                        rawX += ax
                        rawY += ay
                        hist.add(doubleArrayOf(t, rawX, rawY))
                        while (hist.size > 2 && t - hist[0][0] > 100.0) hist.removeAt(0)
                        var fator = 1.0
                        if (hist.size >= 2) {
                            val dt = (t - hist[0][0]) / 1000.0
                            if (dt > 0.0) {
                                val vx = (rawX - hist[0][1]) / dt
                                val vy = (rawY - hist[0][2]) / dt
                                val rapidez = Math.hypot(vx, vy) * base
                                if (rapidez >= 3000.0) {
                                    fator = 3.0
                                } else if (rapidez > 500.0) {
                                    fator = 1.0 + (rapidez - 500.0) / 2500.0 * 2.0
                                }
                            }
                        }
                        val total = base * fator
                        px = (px + ax * total).toFloat().coerceIn(0f, (largura - 1).toFloat())
                        py = (py + ay * total).toFloat().coerceIn(0f, (altura - 1).toFloat())
                        ax = 0.0
                        ay = 0.0
                        eventosLidos++
                    }
                }
            } catch (e: Throwable) {
            }
        }.start()
    }

    private fun posicionar() {
        val lp = cursorLp ?: return
        lp.x = (px - hotX).toInt()
        lp.y = (py - hotY).toInt()
        try {
            wm?.updateViewLayout(cursorView, lp)
        } catch (e: Throwable) {
        }
    }

    private fun pararCursor() {
        rodandoCursor = false
        try {
            procCursor?.destroy()
        } catch (e: Throwable) {
        }
        procCursor = null
        handler.removeCallbacks(loopCursor)
        removerBordas()
        try {
            cursorView?.let { wm?.removeView(it) }
        } catch (e: Throwable) {
        }
        cursorView = null
        cursorLp = null
    }

    override fun onDestroy() {
        pararMoldura()
        pararCursor()
        super.onDestroy()
    }
}
