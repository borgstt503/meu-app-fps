package com.meuapp.fps

import android.accessibilityservice.AccessibilityServiceInfo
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
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.LinearLayout
import android.widget.TextView

private class MTarefa(val id: Int, val pkg: String, val l: Int, val t: Int, val r: Int, val b: Int)

private class MBarra(
    val id: Int,
    val view: LinearLayout,
    val lp: WindowManager.LayoutParams,
    var tarefa: MTarefa,
    var arrastando: Boolean,
    var ultMov: Long
)

private class CursorOverlayView(c: Context, private var bmp: Bitmap) : View(c) {
    private var cx = 0f
    private var cy = 0f

    fun mover(x: Float, y: Float) {
        cx = x
        cy = y
        invalidate()
    }

    fun trocar(novo: Bitmap) {
        bmp = novo
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawBitmap(bmp, cx, cy, null)
    }
}

private class CaptureView(c: Context, val dono: MolduraService) : View(c) {

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        esconderNavegacao()
    }

    // quem tem o foco manda na barra de navegação
    @Suppress("DEPRECATION")
    private fun esconderNavegacao() {
        systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus) {
            esconderNavegacao()
            requestFocus()
            requestPointerCapture()
        }
    }

    override fun onPointerCaptureChange(hasCapture: Boolean) {
        super.onPointerCaptureChange(hasCapture)
        dono.capturaMudou(hasCapture)
    }

    override fun onCapturedPointerEvent(event: MotionEvent): Boolean {
        return dono.aoMouse(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (dono.aoTecla(keyCode)) return true
        if (event != null && !event.isCtrlPressed && !event.isAltPressed &&
            dono.repassarTecla(keyCode)
        ) return true
        // alguns mouses mandam os botões laterais como tecla
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_FORWARD) {
            dono.botaoLateral(keyCode == KeyEvent.KEYCODE_BACK)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}

class MolduraService : Service() {

    companion object {

        @Volatile
        private var ativo: MolduraService? = null

        fun recentes(em: Boolean) {
            ativo?.let { s -> s.handler.post { s.modoRecentes(em) } }
        }

        fun temBarras(): Boolean {
            return ativo?.barras?.isNotEmpty() == true
        }

        fun seguirJanelas(lista: List<Pair<String, android.graphics.Rect>>) {
            ativo?.let { s -> s.handler.post { s.seguir(lista) } }
        }

        // chamado quando um painel ou barra do Sent aparece
        fun subirCursor() {
            ativo?.let { s -> s.handler.post { s.cursorPorCima() } }
        }

        @Volatile
        private var ultMudanca = 0L

        @Volatile
        private var f11Ocupado = false

        private var pedidoReabrir = 0L
        private var pacoteReabrir = ""

        @Suppress("DEPRECATION")
        private fun telaReal(c: Context): DisplayMetrics {
            val dm = DisplayMetrics()
            val w = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            w.defaultDisplay.getRealMetrics(dm)
            return dm
        }

        private fun ehTelaCheia(a: IntArray, dm: DisplayMetrics): Boolean {
            return a[2] - a[0] >= dm.widthPixels * 0.92 && a[3] - a[1] >= dm.heightPixels * 0.85
        }

        private fun limites(id: Int): IntArray? {
            val s = Atalhos.rodar("am stack list 2>&1")
            val reg = Regex(
                "taskId=" + id + ":.*?bounds=\\[(-?\\d+),(-?\\d+)\\]\\[(-?\\d+),(-?\\d+)\\]"
            )
            val g = reg.find(s)?.groupValues ?: return null
            return intArrayOf(g[1].toInt(), g[2].toInt(), g[3].toInt(), g[4].toInt())
        }

        private fun redimensionar(id: Int, a: IntArray) {
            ultMudanca = System.currentTimeMillis()
            Atalhos.rodar(
                "am task resize " + id + " " + a[0] + " " + a[1] + " " + a[2] + " " + a[3] + " 2>&1"
            )
            ultMudanca = System.currentTimeMillis()
        }

        private fun janelaPadrao(dm: DisplayMetrics): IntArray {
            val w = (dm.widthPixels * 0.6f).toInt()
            val h = (dm.heightPixels * 0.7f).toInt()
            val l = (dm.widthPixels - w) / 2
            val t = (dm.heightPixels - h) / 2
            return intArrayOf(l, t, l + w, t + h)
        }

        // F11: alterna o app da frente entre janela e tela cheia
        fun alternarF11(c: Context) {
            if (!Atalhos.shizukuOk()) {
                Atalhos.aviso(c, "Ligue o Shizuku e autorize o app")
                return
            }
            if (f11Ocupado) return
            f11Ocupado = true
            Thread {
                try {
                    executarF11(c)
                } catch (e: Throwable) {
                    Atalhos.aviso(c, "F11 falhou: " + e.message)
                }
                f11Ocupado = false
            }.start()
        }

        private fun executarF11(c: Context) {
            val r = Atalhos.rodar("dumpsys activity activities | grep ResumedActivity")
            val linhas = r.lines()
            val linha = linhas.firstOrNull { it.contains("topResumedActivity") }
                ?: linhas.firstOrNull { it.contains("ResumedActivity") }
            val m = linha?.let { Regex("\\su\\d+\\s+([\\w.]+)/\\S+\\s+t(\\d+)").find(it) }
            if (m == null) {
                Atalhos.aviso(c, "Não achei o app da frente")
                return
            }
            val pkg = m.groupValues[1]
            val id = m.groupValues[2].toInt()
            val inicio = Intent(Intent.ACTION_MAIN)
            inicio.addCategory(Intent.CATEGORY_HOME)
            val home = c.packageManager.resolveActivity(inicio, 0)?.activityInfo?.packageName
            if (pkg == c.packageName || pkg == home || pkg == "com.android.systemui") {
                Atalhos.aviso(c, "Abra um app antes de apertar F11")
                return
            }
            val modo = modoDa(id)
            val emJanela = if (modo != null) {
                modo == "freeform"
            } else {
                val a = limites(id)
                a != null && !ehTelaCheia(a, telaReal(c))
            }
            trocarModo(c, pkg, id, !emJanela)
        }

        // lê no Android se a tarefa está em janela (freeform) ou tela cheia
        private fun modoDa(id: Int): String? {
            var modo: String? = null
            for (ln in Atalhos.rodar("am stack list 2>&1").lines()) {
                val m = Regex("mWindowingMode=([\\w-]+)").find(ln)
                if (m != null) modo = m.groupValues[1]
                if (ln.contains("taskId=" + id + ":")) return modo
            }
            return null
        }

        private fun trocarModo(c: Context, pkg: String, id: Int, paraJanela: Boolean) {
            val comp = c.packageManager.getLaunchIntentForPackage(pkg)
                ?.component?.flattenToShortString()
            if (comp == null) {
                Atalhos.aviso(c, "Não consegui abrir esse app")
                return
            }
            val numero = if (paraJanela) "5" else "1"
            val abrir = "am start -n " + comp + " --windowingMode " + numero + " -f 0x10000000 2>&1"

            // troca direta, sem fechar o app
            ultMudanca = System.currentTimeMillis()
            val erro = Toque.modoJanela(c, id, if (paraJanela) 5 else 1)
            Thread.sleep(400)
            ultMudanca = System.currentTimeMillis()
            val novo = modoDa(id)
            if (novo != null && (novo == "freeform") == paraJanela) {
                if (paraJanela) redimensionar(id, janelaPadrao(telaReal(c)))
                return
            }
            if (erro.isNotEmpty()) Atalhos.aviso(c, "Troca direta falhou: " + erro.take(120))

            // reserva: pedir pelo comando comum
            Atalhos.rodar(abrir)
            Thread.sleep(600)
            ultMudanca = System.currentTimeMillis()
            val modo = modoDa(id)
            if (modo != null && (modo == "freeform") == paraJanela) {
                if (paraJanela) redimensionar(id, janelaPadrao(telaReal(c)))
                return
            }

            // o Android não trocou: precisa reabrir o app
            val agora = System.currentTimeMillis()
            if (pacoteReabrir == pkg && agora - pedidoReabrir < 5000) {
                pacoteReabrir = ""
                Atalhos.rodar("am force-stop " + pkg)
                Thread.sleep(700)
                if (paraJanela) {
                    Atalhos.abrirJanela(c, pkg)
                } else {
                    Atalhos.rodar(abrir)
                }
                ultMudanca = System.currentTimeMillis()
            } else {
                pacoteReabrir = pkg
                pedidoReabrir = agora
                Atalhos.aviso(c, "Aperte de novo para trocar (o app vai reiniciar)")
            }
        }
    }

    private var wm: WindowManager? = null
    private val handler = Handler(Looper.getMainLooper())
    private val barras = HashMap<Int, MBarra>()
    private val anteriores = HashMap<Int, IntArray>()
    private var homePkg: String? = null
    private var largura = 0
    private var altura = 0

    private val workerThread = HandlerThread("moldura-cmd")
    private var worker: Handler? = null
    private val pend = HashMap<Int, IntArray>()

    @Volatile
    private var moldAtiva = false

    @Volatile
    private var primeiraLeitura = true

    private var cursorView: View? = null
    private var capView: CaptureView? = null
    private var hotX = 0f
    private var hotY = 0f

    @Volatile
    private var capEventos = 0

    @Volatile
    private var px = 0f

    @Volatile
    private var py = 0f

    private var primAnt = false
    private var secAnt = false
    private var downT = 0L
    private var downX = 0f
    private var downY = 0f
    private var sens = 1.0
    private var sensLida = 0L
    private var ultScroll = 0L
    private var tocando = false
    private var digitando = false
    private var avisouCursor = false
    private var semCampo = 0
    private var cliqueX = 0f
    private var cliqueY = 0f

    private val vigiaCampo = object : Runnable {
        override fun run() {
            if (!digitando) return
            worker?.post {
                val tem = temCampoFocado()
                handler.post {
                    semCampo = if (tem) 0 else semCampo + 1
                    if (semCampo >= 2) voltarCursor()
                }
            }
            handler.postDelayed(this, 600)
        }
    }

    // existe um campo de texto editável nesse ponto da tela?
    private fun campoEm(x: Int, y: Int): Boolean {
        val acess = TeclaService.instancia
        if (acess == null) {
            Atalhos.aviso(this, "Detector: ligue o 'Sent atalhos' na Acessibilidade")
            return false
        }
        try {
            val info = acess.serviceInfo
            val flag = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            if (info.flags and flag == 0) {
                info.flags = info.flags or flag
                acess.serviceInfo = info
                Thread.sleep(200)
            }
            for (janela in acess.windows) {
                val area = Rect()
                janela.getBoundsInScreen(area)
                if (!area.contains(x, y)) continue
                val raiz = janela.root ?: continue
                if (procurar(raiz, x, y, intArrayOf(0))) return true
                if (janela.type == AccessibilityWindowInfo.TYPE_APPLICATION) return false
            }
        } catch (e: Throwable) {
        }
        return false
    }

    private fun procurar(no: AccessibilityNodeInfo, x: Int, y: Int, vistos: IntArray): Boolean {
        if (vistos[0]++ > 2500) return false
        val area = Rect()
        no.getBoundsInScreen(area)
        if (no.isEditable && no.isVisibleToUser && area.contains(x, y)) return true
        for (i in 0 until no.childCount) {
            val filho = no.getChild(i) ?: continue
            if (procurar(filho, x, y, vistos)) return true
        }
        return false
    }

    private fun temCampoFocado(): Boolean {
        val acess = TeclaService.instancia ?: return false
        return try {
            acess.windows.any {
                it.root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.isEditable == true
            }
        } catch (e: Throwable) {
            false
        }
    }

    private fun conferirCampo(x: Int, y: Int) {
        handler.postDelayed({
            worker?.post {
                if (campoEm(x, y)) handler.post { pausarParaDigitar(x.toFloat(), y.toFloat()) }
            }
        }, 150)
    }

    // solta o mouse e o teclado para o app
    private fun pausarParaDigitar(x: Float, y: Float) {
        val cap = capView ?: return
        if (digitando) return
        val lp = cap.layoutParams as WindowManager.LayoutParams
        lp.flags = (lp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) and
            WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM.inv()
        digitando = true
        semCampo = 0
        try {
            cap.releasePointerCapture()
            wm?.updateViewLayout(cap, lp)
        } catch (e: Throwable) {
        }
        cursorView?.visibility = View.INVISIBLE
        // toca de novo no campo, agora que o app recebeu o foco
        handler.postDelayed({
            if (digitando && Toque.pronto) {
                Toque.tocar(MotionEvent.ACTION_DOWN, x, y)
                Toque.tocar(MotionEvent.ACTION_UP, x, y)
            }
        }, 400)
        handler.postDelayed(vigiaCampo, 1200)
    }

    private fun voltarCursor() {
        val cap = capView ?: return
        if (!digitando) return
        digitando = false
        handler.removeCallbacks(vigiaCampo)
        val lp = cap.layoutParams as WindowManager.LayoutParams
        lp.flags = (lp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()) or
            WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
        primAnt = false
        secAnt = false
        try {
            wm?.updateViewLayout(cap, lp)
        } catch (e: Throwable) {
        }
        cursorView?.visibility = View.VISIBLE
    }
    private var ultAvisoShizuku = 0L

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ativo = this
        workerThread.start()
        worker = Handler(workerThread.looper)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        iniciarNotificacao()
        when (intent?.getStringExtra("acao")) {
            "moldura_on" -> Atalhos.setB(this, "moldura_on", true)
            "moldura_off" -> Atalhos.setB(this, "moldura_on", false)
            "cursor_on" -> {
                Atalhos.setB(this, "cursor_cap", true)
                Atalhos.setB(this, "cursor_on", true)
            }
            "cursor_off" -> {
                Atalhos.setB(this, "cursor_cap", false)
                Atalhos.setB(this, "cursor_on", false)
            }
        }
        if (!Atalhos.getB(this, "cursor_cap", false)) Atalhos.setB(this, "cursor_on", false)
        if (wm == null) wm = getSystemService(WINDOW_SERVICE) as WindowManager
        atualizarTela()

        val mold = Atalhos.getB(this, "moldura_on", false)
        val cur = Atalhos.getB(this, "cursor_cap", false)
        if ((mold || cur) && !Settings.canDrawOverlays(this)) {
            Atalhos.aviso(this, "Ative 'Exibir sobre outros apps' para o Sent")
            stopSelf()
            return START_NOT_STICKY
        }
        if (mold) iniciarMoldura() else pararMoldura()
        if (cur) {
            if (!pausado) iniciarCursor()
            if (!vigiandoApp) {
                vigiandoApp = true
                handler.post(vigiaApp)
            }
        } else {
            vigiandoApp = false
            pausado = false
            handler.removeCallbacks(vigiaApp)
            pararCursor()
        }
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

    private fun enviarCmd(cmd: String) {
        if (!Atalhos.shizukuOk()) {
            val agora = System.currentTimeMillis()
            if (agora - ultAvisoShizuku > 5000) {
                ultAvisoShizuku = agora
                Atalhos.aviso(this, "Ligue o Shizuku e autorize o app para clicar")
            }
            return
        }
        worker?.post { Atalhos.rodar(cmd) }
    }

    private fun solicitarResize(id: Int, l: Int, t: Int, r: Int, b: Int) {
        ultMudanca = System.currentTimeMillis()
        synchronized(pend) { pend[id] = intArrayOf(l, t, r, b) }
        worker?.post {
            val p = synchronized(pend) { pend.remove(id) }
            if (p != null) {
                redimensionar(id, p)
                // a barra anda junto com a janela, sem se soltar dela
                handler.post {
                    val barra = barras[id]
                    if (barra != null) moverBarra(barra, p[0], p[1], p[2] - p[0])
                }
            }
        }
    }

    private fun interpretar(s: String): List<MTarefa> {
        val reg = Regex(
            "taskId=(\\d+):\\s*([\\w.]+)(?:/\\S*)?\\s+bounds=\\[(-?\\d+),(-?\\d+)\\]\\[(-?\\d+),(-?\\d+)\\]"
        )
        val out = ArrayList<MTarefa>()
        val escondidas = ArrayList<String>()
        for (ln in s.lines()) {
            val oculta = ln.contains("visible=false")
            val m = reg.find(ln) ?: continue
            val g = m.groupValues
            val id = g[1].toInt()
            val pkg = g[2]
            if (pkg == packageName || pkg == "com.android.systemui" || pkg == homePkg) continue
            val l = g[3].toInt()
            val t = g[4].toInt()
            val r = g[5].toInt()
            val b = g[6].toInt()
            val w = r - l
            val h = b - t
            // tela cheia não tem moldura
            if (w >= largura * 0.92 && h >= altura * 0.85) continue
            if (w < dp(100) || h < dp(60)) continue
            if (oculta) {
                // janela flutuante coberta por outro app
                escondidas.add(pkg)
                continue
            }
            out.add(MTarefa(id, pkg, l, t, r, b))
        }
        ocultasPkgs = escondidas
        return out
    }

    private fun iniciarMoldura() {
        if (moldAtiva) return
        moldAtiva = true
        primeiraLeitura = true
        val i = Intent(Intent.ACTION_MAIN)
        i.addCategory(Intent.CATEGORY_HOME)
        homePkg = packageManager.resolveActivity(i, 0)?.activityInfo?.packageName
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        Thread {
            while (moldAtiva) {
                try {
                    if (!pm.isInteractive) {
                        Thread.sleep(1000)
                        continue
                    }
                    if (Atalhos.shizukuOk()) {
                        val inicio = System.currentTimeMillis()
                        val s = Atalhos.rodar("am stack list 2>&1")
                        val lista = interpretar(s)
                        handler.post {
                            // descarta leitura feita antes da última mudança
                            if (moldAtiva && inicio >= ultMudanca) sincronizar(lista)
                        }
                        primeiraLeitura = false
                    } else if (primeiraLeitura) {
                        primeiraLeitura = false
                        Atalhos.aviso(this, "Moldura: ligue o Shizuku e autorize o app")
                    }
                } catch (e: Throwable) {
                }
                try {
                    Thread.sleep(100)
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
        val agora = System.currentTimeMillis()
        val ids = lista.map { it.id }.toSet()
        for (id in barras.keys.toList()) {
            if (!ids.contains(id)) removerBarra(id)
        }
        for (t in lista) {
            val b = barras[t.id]
            if (b == null) {
                criarBarra(t)
            } else {
                if (b.arrastando && agora - b.ultMov > 3000) b.arrastando = false
                if (!b.arrastando && agora - ultSeguir > 600) atualizarBarra(b, t)
            }
        }
        fixarNoTopo(lista)
    }

    private var ultFixar = 0L

    @Volatile
    private var ocultasPkgs: List<String> = emptyList()

    // janelas flutuantes vistas por último, para saber quais acabaram de ser cobertas
    private val vistasFlut = HashMap<String, Long>()

    // se um app em tela cheia cobriu as janelas, traz as janelas de volta para a frente
    private fun fixarNoTopo(lista: List<MTarefa>) {
        val agora = System.currentTimeMillis()
        for (t in lista) vistasFlut[t.pkg] = agora
        if (!Atalhos.getB(this, "fixar_topo", true)) return
        if (agora - ultFixar < 1500) return
        val cobertas = ocultasPkgs.filter { p ->
            (vistasFlut[p] ?: 0L) > agora - 8000 && lista.none { it.pkg == p }
        }.distinct()
        if (cobertas.isEmpty()) return
        val frente = TeclaService.instancia?.pacoteAgora() ?: TeclaService.ultPacote
        if (frente.isEmpty() || frente == packageName || frente == homePkg ||
            frente == "com.android.systemui" || frente.contains("inputmethod") ||
            frente.contains("launcher") || frente.contains("quickstep") ||
            TeclaService.emRecentes(frente, TeclaService.ultClasse)
        ) return
        ultFixar = agora
        worker?.post {
            for (pkg in cobertas) {
                val comp = packageManager.getLaunchIntentForPackage(pkg)
                    ?.component?.flattenToShortString() ?: continue
                Atalhos.rodar("am start -n " + comp + " --windowingMode 5 -f 0x10020000 2>&1")
            }
        }
    }

    private var ultSeguir = 0L

    private var pausadoRecentes = false

    private val sairRecentes = object : Runnable {
        override fun run() {
            if (!pausadoRecentes) return
            if (TeclaService.emRecentes(TeclaService.ultPacote, TeclaService.ultClasse)) {
                handler.postDelayed(this, 2000)
            } else {
                modoRecentes(false)
            }
        }
    }

    // nos recentes o cursor próprio sai e o do Android funciona
    fun modoRecentes(em: Boolean) {
        if (em) {
            if (!pausadoRecentes && cursorView != null) {
                pausadoRecentes = true
                pararCursor()
                handler.removeCallbacks(sairRecentes)
                handler.postDelayed(sairRecentes, 2000)
            }
        } else if (pausadoRecentes) {
            pausadoRecentes = false
            handler.removeCallbacks(sairRecentes)
            if (Atalhos.getB(this, "cursor_cap", false) && !pausado) iniciarCursor()
        }
    }

    // posição ao vivo vinda da acessibilidade (o am stack demora)
    fun seguir(lista: List<Pair<String, android.graphics.Rect>>) {
        val agora = System.currentTimeMillis()
        for (b in barras.values) {
            if (b.arrastando) continue
            var melhor: android.graphics.Rect? = null
            var dist = Int.MAX_VALUE
            for (item in lista) {
                if (item.first != b.tarefa.pkg) continue
                val r = item.second
                val d = Math.abs(r.left - b.tarefa.l) + Math.abs(r.top - b.tarefa.t) +
                    Math.abs(r.right - b.tarefa.r) + Math.abs(r.bottom - b.tarefa.b)
                if (d < dist) {
                    dist = d
                    melhor = r
                }
            }
            val r = melhor ?: continue
            if (dist == 0) continue
            if (r.width() >= largura * 0.92 && r.height() >= altura * 0.85) continue
            ultSeguir = agora
            atualizarBarra(b, MTarefa(b.tarefa.id, b.tarefa.pkg, r.left, r.top, r.right, r.bottom))
        }
    }

    private fun atualizarBarra(b: MBarra, t: MTarefa) {
        b.tarefa = t
        val nl = t.l
        val nt = topoBarra(t.t)
        val nw = t.r - t.l
        if (b.lp.x != nl || b.lp.y != nt || b.lp.width != nw || b.lp.height != alturaLegenda()) {
            b.lp.height = alturaLegenda()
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

    private fun moverBarra(b: MBarra, l: Int, t: Int, w: Int) {
        b.lp.x = l
        b.lp.y = topoBarra(t)
        b.lp.width = w
        try {
            wm?.updateViewLayout(b.view, b.lp)
        } catch (e: Throwable) {
        }
    }

    private fun alturaBarra(): Int {
        return dp(24)
    }

    // o Android põe uma barra cinza própria no topo da janela livre; a nossa cobre ela
    private fun alturaLegenda(): Int {
        return dp(42)
    }

    // a barra fica em cima da barra cinza do Android, no topo da janela
    private fun topoBarra(t: Int): Int {
        return maxOf(0, t)
    }

    private fun alturaTarefa(b: MBarra): Int {
        return b.tarefa.b - b.tarefa.t
    }

    private fun maximizar(b: MBarra) {
        if (!Atalhos.shizukuOk()) {
            Atalhos.aviso(this, "Ligue o Shizuku e autorize o app")
            return
        }
        val id = b.tarefa.id
        val pkg = b.tarefa.pkg
        worker?.post { trocarModo(this, pkg, id, false) }
    }

    private fun minimizar(b: MBarra) {
        val id = b.tarefa.id
        val ant = anteriores[id]
        if (ant == null) {
            anteriores[id] = intArrayOf(b.lp.x, b.tarefa.t, b.lp.x + b.lp.width, b.tarefa.b)
            val l = largura - dp(320)
            val tp = altura - dp(240)
            solicitarResize(id, l, tp, largura - dp(10), altura - dp(10))
            moverBarra(b, l, tp, dp(310))
        } else {
            anteriores.remove(id)
            solicitarResize(id, ant[0], ant[1], ant[2], ant[3])
            moverBarra(b, ant[0], ant[1], ant[2] - ant[0])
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
        v.textSize = 12f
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
        fundo.setColor(Color.BLACK)
        fundo.cornerRadius = 0f

        val v = LinearLayout(this)
        v.orientation = LinearLayout.HORIZONTAL
        v.gravity = Gravity.CENTER_VERTICAL
        v.background = fundo
        v.setPadding(dp(12), 0, dp(2), 0)

        val lp = WindowManager.LayoutParams(
            t.r - t.l,
            alturaLegenda() + 2,
            overlayTipo(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = t.l
        lp.y = topoBarra(t.t)
        usarTelaToda(lp)

        val b = MBarra(t.id, v, lp, t, false, 0L)

        val titulo = TextView(this)
        titulo.text = Atalhos.nomeDe(this, t.pkg)
        titulo.setTextColor(Color.WHITE)
        titulo.textSize = 12f
        titulo.maxLines = 1
        titulo.gravity = Gravity.CENTER_VERTICAL
        titulo.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        arrastar(titulo, b)

        v.addView(titulo)
        v.addView(botao("–", Color.WHITE) { minimizar(b) })
        v.addView(botao("▢", Color.WHITE) { maximizar(b) })
        v.addView(botao("✕", Color.parseColor("#FF5252")) { fechar(b) })

        try {
            wm?.addView(v, lp)
            barras[t.id] = b
            cursorPorCima()
        } catch (e: Throwable) {
        }
    }

    // faz a posição do overlay bater com a da janela (faixa da câmera)
    private fun usarTelaToda(lp: WindowManager.LayoutParams) {
        if (Build.VERSION.SDK_INT >= 30) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            lp.setFitInsetsTypes(0)
        } else if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun arrastar(alvo: View, b: MBarra) {
        var sx = 0
        var sy = 0
        var dx = 0f
        var dy = 0f
        alvo.setOnTouchListener { _, e ->
            val agora = System.currentTimeMillis()
            val nx = sx + (e.rawX - dx).toInt()
            val ny = maxOf(alturaBarra(), sy + (e.rawY - dy).toInt())
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = b.lp.x
                    sy = b.tarefa.t
                    dx = e.rawX
                    dy = e.rawY
                    b.arrastando = true
                    b.ultMov = agora
                }
                MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                    b.arrastando = e.actionMasked == MotionEvent.ACTION_MOVE
                    b.ultMov = agora
                    solicitarResize(b.tarefa.id, nx, ny, nx + b.lp.width, ny + alturaTarefa(b))
                }
                MotionEvent.ACTION_CANCEL -> b.arrastando = false
            }
            true
        }
    }

    // teclas que o app da frente precisa receber (vídeo, páginas, jogos)
    fun repassarTecla(k: Int): Boolean {
        val vale = k in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_CENTER ||
            k == KeyEvent.KEYCODE_SPACE || k == KeyEvent.KEYCODE_ENTER ||
            k == KeyEvent.KEYCODE_TAB || k == KeyEvent.KEYCODE_PAGE_UP ||
            k == KeyEvent.KEYCODE_PAGE_DOWN || k == KeyEvent.KEYCODE_MOVE_HOME ||
            k == KeyEvent.KEYCODE_MOVE_END || k == KeyEvent.KEYCODE_DEL ||
            k in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z ||
            k in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 ||
            (k >= KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && k <= KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
        if (!vale) return false
        val agora = System.currentTimeMillis()
        if (agora - ultTecla < 120) return true
        ultTecla = agora
        teclaNoApp(k)
        return true
    }

    private var ultTecla = 0L

    fun capturaMudou(tem: Boolean) {
        if (tem && !avisouCursor) {
            avisouCursor = true
        }
    }

    fun aoTecla(k: Int): Boolean {
        if (k == KeyEvent.KEYCODE_ESCAPE || k == KeyEvent.KEYCODE_SCROLL_LOCK ||
            k == KeyEvent.KEYCODE_BREAK
        ) {
            Atalhos.setB(this, "cursor_cap", false)
            Atalhos.setB(this, "cursor_on", false)
            handler.post {
                pararCursor()
                Atalhos.aviso(this, "Cursor próprio desligado")
                if (!Atalhos.getB(this, "moldura_on", false)) stopSelf()
            }
            return true
        }
        return false
    }

    fun aoMouse(e: MotionEvent): Boolean {
        capEventos++
        val agora = System.currentTimeMillis()
        if (agora - sensLida > 2000) {
            sensLida = agora
            val vel = Settings.System.getInt(contentResolver, "pointer_speed", 0)
            sens = Math.pow(2.0, vel / 4.0)
        }
        val a = e.actionMasked
        if (a == MotionEvent.ACTION_MOVE || a == MotionEvent.ACTION_HOVER_MOVE) {
            var dx = e.getAxisValue(MotionEvent.AXIS_RELATIVE_X)
            var dy = e.getAxisValue(MotionEvent.AXIS_RELATIVE_Y)
            if (dx == 0f && dy == 0f) {
                dx = e.x
                dy = e.y
            }
            px = (px + dx * sens).toFloat().coerceIn(0f, (largura - 1).toFloat())
            py = (py + dy * sens).toFloat().coerceIn(0f, (altura - 1).toFloat())
            posicionar()
            if (tocando && !nosRecentes) Toque.tocar(MotionEvent.ACTION_MOVE, px, py, cliqueMouse)
        }
        if (a == MotionEvent.ACTION_SCROLL) {
            val v = e.getAxisValue(MotionEvent.AXIS_VSCROLL)
            if (v != 0f && Toque.pronto) {
                Toque.rolar(px, py, v)
            } else if (v != 0f && agora - ultScroll > 200) {
                ultScroll = agora
                val x = px.toInt()
                val y = py.toInt()
                val fim = (y + v * dp(90)).toInt().coerceIn(0, altura - 1)
                enviarCmd("input swipe " + x + " " + y + " " + x + " " + fim + " 120")
            }
        }

        val bs = e.buttonState
        val voltar = (bs and MotionEvent.BUTTON_BACK) != 0
        val avancar = (bs and MotionEvent.BUTTON_FORWARD) != 0
        if (voltar && !voltarAnt) botaoLateral(true)
        if (avancar && !avancarAnt) botaoLateral(false)
        voltarAnt = voltar
        avancarAnt = avancar
        val prim = (bs and MotionEvent.BUTTON_PRIMARY) != 0
        val sec = (bs and MotionEvent.BUTTON_SECONDARY) != 0
        val x = px.toInt()
        val y = py.toInt()
        if (prim && !primAnt) {
            cliqueX = px
            cliqueY = py
        }
        if (!prim && primAnt && Math.hypot((px - cliqueX).toDouble(), (py - cliqueY).toDouble()) < dp(12)) {
            conferirCampo(x, y)
        }
        if (Toque.pronto || tocando) {
            if (prim && !primAnt) {
                tocando = true
                // clique de mouse: arrastar seleciona texto e clique duplo funciona.
                // Na tela de recentes vai como dedo, para dar para arrastar o app
                cliqueMouse = !telaDeDedo()
                nosRecentes = !cliqueMouse
                if (nosRecentes) {
                    recX = px
                    recY = py
                } else {
                    Toque.tocar(MotionEvent.ACTION_DOWN, px, py, cliqueMouse)
                }
            }
            if (!prim && primAnt && tocando) {
                tocando = false
                if (nosRecentes) {
                    nosRecentes = false
                    soltarNosRecentes()
                } else {
                    Toque.tocar(MotionEvent.ACTION_UP, px, py, cliqueMouse)
                }
            }
            if (sec && !secAnt && !tocando) Toque.direito(px, py)
            primAnt = prim
            secAnt = sec
            return true
        }
        // reserva (canal ainda conectando): jeito antigo
        Toque.ligar(this)
        if (prim && !primAnt) {
            downT = agora
            downX = px
            downY = py
        }
        if (!prim && primAnt) {
            val dist = Math.hypot((px - downX).toDouble(), (py - downY).toDouble())
            val dur = agora - downT
            if (dist < dp(12)) {
                if (dur > 500) {
                    enviarCmd("input swipe " + x + " " + y + " " + x + " " + y + " 700")
                } else {
                    enviarCmd("input tap " + x + " " + y)
                }
            } else {
                val d = maxOf(150L, minOf(dur, 1500L))
                enviarCmd(
                    "input swipe " + downX.toInt() + " " + downY.toInt() + " " + x + " " + y + " " + d
                )
            }
        }
        if (sec && !secAnt) segurar()
        primAnt = prim
        secAnt = sec
        return true
    }

    private var nosRecentes = false
    private var recX = 0f
    private var recY = 0f

    // nos recentes o arrasto vira um gesto rápido de uma vez, que o Android aceita
    private fun soltarNosRecentes() {
        val dx = px - recX
        val dy = py - recY
        val dist = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (dist < dp(12)) {
            Toque.tocar(MotionEvent.ACTION_DOWN, recX, recY, false)
            Toque.tocar(MotionEvent.ACTION_UP, recX, recY, false)
            return
        }
        val k = maxOf(1f, dp(220) / dist)
        val fx = (recX + dx * k).coerceIn(0f, (largura - 1).toFloat())
        val fy = (recY + dy * k).coerceIn(0f, (altura - 1).toFloat())
        enviarCmd(
            "input swipe " + recX.toInt() + " " + recY.toInt() + " " + fx.toInt() + " " +
                fy.toInt() + " 140"
        )
    }

    private fun telaDeDedo(): Boolean {
        val c = TeclaService.ultClasse
        val u = TeclaService.ultPacote
        if (c.contains("Recents", true) || u.contains("quickstep")) return true
        val p = TeclaService.instancia?.pacoteAgora() ?: TeclaService.topo
        return p.contains("launcher") || p.contains("quickstep") || p == "com.android.systemui"
    }

    private var marcaCursor = ""

    // muda quando o estilo, tamanho, cor ou imagem do cursor mudam
    private fun marcaAtual(): String {
        return listOf(
            Atalhos.getI(this, "cursor", 0),
            Atalhos.getI(this, "ptr_tam", 1),
            Atalhos.getI(this, "ptr_cor", 0),
            Atalhos.getI(this, "tema", 0),
            java.io.File(filesDir, "cursor.img").lastModified()
        ).joinToString("|")
    }

    private val vigiaDesenho = object : Runnable {
        override fun run() {
            val view = cursorView as? CursorOverlayView ?: return
            val marca = marcaAtual()
            if (marca != marcaCursor) {
                marcaCursor = marca
                val novo = Aparencia.previa(this@MolduraService)
                val h = Atalhos.hotspot(
                    Atalhos.indiceCursor(this@MolduraService), novo.width.toFloat()
                )
                hotX = h.first
                hotY = h.second
                view.trocar(novo)
                posicionar()
            }
            handler.postDelayed(this, 700)
        }
    }

    private var wmCursor: WindowManager? = null

    // a camada da acessibilidade fica acima do painel (F9) e da barra (F3)
    private fun porCursor(v: View, lp: WindowManager.LayoutParams) {
        val acess = TeclaService.instancia
        if (acess != null) {
            try {
                val w = acess.getSystemService(WINDOW_SERVICE) as WindowManager
                lp.type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                w.addView(v, lp)
                wmCursor = w
                return
            } catch (e: Throwable) {
            }
        }
        lp.type = overlayTipo()
        wm?.addView(v, lp)
        wmCursor = wm
    }

    private fun cursorPorCima() {
        val c = cursorView ?: return
        val lp = c.layoutParams as? WindowManager.LayoutParams ?: return
        try {
            wmCursor?.removeViewImmediate(c)
        } catch (e: Throwable) {
        }
        try {
            porCursor(c, lp)
        } catch (e: Throwable) {
        }
    }

    private var voltarAnt = false
    private var avancarAnt = false

    private var ultVoltar = 0L
    private var ultSelecionar = 0L

    // um botão lateral volta, o outro seleciona (toque longo no cursor)
    fun botaoLateral(eVoltar: Boolean) {
        val agora = System.currentTimeMillis()
        if (eVoltar) {
            // o mesmo clique pode chegar como botão e como tecla
            if (agora - ultVoltar < 300) return
            ultVoltar = agora
            teclaNoApp(KeyEvent.KEYCODE_BACK)
        } else {
            if (agora - ultSelecionar < 800 || tocando) return
            ultSelecionar = agora
            segurar()
        }
    }

    // segura o toque no cursor para abrir as opções (copiar, selecionar...)
    private fun segurar() {
        // respeita o tempo de "tocar e pressionar" configurado no celular
        val tempo = android.view.ViewConfiguration.getLongPressTimeout() + 350L
        val x = px
        val y = py
        if (Toque.pronto) {
            Toque.tocar(MotionEvent.ACTION_DOWN, x, y)
            handler.postDelayed({ Toque.tocar(MotionEvent.ACTION_UP, x, y) }, tempo)
        } else {
            val ix = x.toInt()
            val iy = y.toInt()
            enviarCmd("input swipe " + ix + " " + iy + " " + ix + " " + iy + " " + tempo)
        }
    }

    // solta o foco, manda a tecla para o app e pega o mouse de volta
    private fun teclaNoApp(codigo: Int) {
        val cap = capView ?: return
        if (digitando) return
        val lp = cap.layoutParams as WindowManager.LayoutParams
        lp.flags = (lp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) and
            WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM.inv()
        try {
            cap.releasePointerCapture()
            wm?.updateViewLayout(cap, lp)
        } catch (e: Throwable) {
        }
        handler.postDelayed({
            enviarCmd("input keyevent " + codigo)
            worker?.post {
                handler.postDelayed({
                    if (capView === cap && !digitando) {
                        lp.flags = (lp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()) or
                            WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
                        try {
                            wm?.updateViewLayout(cap, lp)
                        } catch (e: Throwable) {
                        }
                    }
                }, 150)
            }
        }, 150)
    }

    @Volatile
    private var pacoteFrente = ""
    private var pausado = false
    private var vigiandoApp = false
    private var cliqueMouse = false

    // nesses apps o cursor do Sent sai da frente
    private fun appBloqueado(pkg: String): Boolean {
        if (pkg.startsWith("com.dts.freefire")) return true
        val nome = Atalhos.nomeDe(this, pkg).lowercase()
        return nome.contains("free fire") || nome.contains("panda mouse") ||
            nome.contains("gg mouse")
    }

    private val vigiaApp = object : Runnable {
        override fun run() {
            if (!Atalhos.getB(this@MolduraService, "cursor_cap", false)) {
                vigiandoApp = false
                pausado = false
                return
            }
            val eu = this
            worker?.post {
                var pkg = ""
                var bloquear = false
                try {
                    val linhas = Atalhos.rodar("dumpsys activity activities | grep ResumedActivity").lines()
                    val linha = linhas.firstOrNull { it.contains("topResumedActivity") }
                        ?: linhas.firstOrNull { it.contains("ResumedActivity") }
                    pkg = linha?.let { Regex("\\su\\d+\\s+([\\w.]+)/").find(it) }?.groupValues?.get(1) ?: ""
                    bloquear = pkg.isNotEmpty() && appBloqueado(pkg)
                } catch (e: Throwable) {
                }
                handler.post {
                    // app em janela flutuante não tira o cursor
                    if (bloquear && barras.values.any { it.tarefa.pkg == pkg }) bloquear = false
                    if (vigiandoApp && pkg.isNotEmpty() &&
                        Atalhos.getB(this@MolduraService, "cursor_cap", false)
                    ) {
                        pacoteFrente = pkg
                        if (bloquear && !pausado) {
                            pausado = true
                            pararCursor()
                        } else if (!bloquear && pausado) {
                            pausado = false
                            iniciarCursor()
                        }
                    }
                    handler.postDelayed(eu, 1500)
                }
            }
        }
    }

    private fun iniciarCursor() {
        if (cursorView != null) return

        marcaCursor = marcaAtual()
        val bmp = Aparencia.previa(this)
        val h = Atalhos.hotspot(Atalhos.indiceCursor(this), bmp.width.toFloat())
        hotX = h.first
        hotY = h.second

        val cap = CaptureView(this, this)
        // 1x1: uma janela focada em tela cheia esconde os campos dos outros apps
        val lpc = WindowManager.LayoutParams(
            1,
            1,
            overlayTipo(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lpc.gravity = Gravity.TOP or Gravity.START
        usarTelaToda(lpc)

        val v = CursorOverlayView(this, bmp)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayTipo(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        usarTelaToda(lp)

        px = largura / 2f
        py = altura / 2f
        capEventos = 0
        tocando = false
        Toque.ligar(this)
        primAnt = false
        secAnt = false
        try {
            wm?.addView(cap, lpc)
            capView = cap
            porCursor(v, lp)
            cursorView = v
        } catch (e: Throwable) {
            Atalhos.aviso(this, "Cursor: não consegui desenhar por cima dos apps")
            pararCursor()
            return
        }
        posicionar()
        handler.postDelayed(vigiaDesenho, 700)

        handler.postDelayed({
            capView?.let {
                if (it.hasWindowFocus()) {
                    it.requestFocus()
                    it.requestPointerCapture()
                }
            }
        }, 400)
    }

    private fun posicionar() {
        (cursorView as? CursorOverlayView)?.mover(px - hotX, py - hotY)
    }

    private fun pararCursor() {
        if (tocando) Toque.tocar(MotionEvent.ACTION_CANCEL, px, py)
        tocando = false
        digitando = false
        avisouCursor = false
        handler.removeCallbacks(vigiaCampo)
        handler.removeCallbacks(vigiaDesenho)
        Toque.desligar()
        try {
            capView?.releasePointerCapture()
        } catch (e: Throwable) {
        }
        try {
            capView?.let { wm?.removeView(it) }
        } catch (e: Throwable) {
        }
        try {
            cursorView?.let { wmCursor?.removeView(it) }
        } catch (e: Throwable) {
        }
        capView = null
        cursorView = null
    }

    override fun onDestroy() {
        ativo = null
        vigiandoApp = false
        handler.removeCallbacks(vigiaApp)
        pararMoldura()
        pararCursor()
        try {
            workerThread.quitSafely()
        } catch (e: Throwable) {
        }
        super.onDestroy()
    }
}
