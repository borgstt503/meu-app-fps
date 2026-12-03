package com.meuapp.fps

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

private class Entrada(
    val grupo: String,
    val icone: String,
    val titulo: String,
    val sub: String,
    val tela: String
)

class CentralActivity : Activity() {

    private var conteudo: LinearLayout? = null
    private var statusTxt: TextView? = null
    private var filtro = ""
    private val h = Handler(Looper.getMainLooper())
    private val tf by lazy { Atalhos.typeface(this) }
    private val base = "com.meuapp.fps."

    private val entradas = listOf(
        Entrada("Acesso rápido", "⚡", "Game Turbo", "Desempenho para jogos", "TurboActivity"),
        Entrada("Acesso rápido", "🖥️", "Resolução da tela", "Qualquer resolução", "ResolucaoActivity"),
        Entrada("Acesso rápido", "📱", "Informações do aparelho", "Processador, RAM e tela", "InfoActivity"),
        Entrada("Acesso rápido", "🎮", "Console", "NX Launcher e emuladores", "ConsoleActivity"),
        Entrada("Sistema", "⚙️", "Configurações do Sent", "Janelas, jogo, tela e mouse", "MainActivity"),
        Entrada("Sistema", "🗑️", "Apps e debloat", "Desativar apps do sistema", "DebloatActivity"),
        Entrada("Sistema", "🛡️", "Permissões", "O que falta ligar", "PermissoesActivity"),
        Entrada("Sistema", "📋", "Gerenciador de tarefas", "Apps em execução", "GerenciadorActivity"),
        Entrada("Sistema", "🔆", "Painel rápido", "Wi-Fi, brilho e volume", "PainelActivity"),
        Entrada("Aparência", "🎨", "Aparência", "Tema, ponteiro e opacidade", "AparenciaActivity"),
        Entrada("Aparência", "🖼️", "Posição do fundo", "Arraste e dê zoom", "FundoActivity"),
        Entrada("Aparência", "📌", "Barra do F11", "Apps da barra de cima", "AtalhosActivity"),
        Entrada("Mouse e ajuda", "🖱️", "Teste de DPI", "Mede o DPI do mouse", "DpiActivity"),
        Entrada("Mouse e ajuda", "ℹ️", "Sobre e teclas", "Versão e atalhos", "SobreActivity")
    )

    private val atualizador = object : Runnable {
        override fun run() {
            statusTxt?.text = textoTurbo()
            h.postDelayed(this, 3000)
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Atalhos.comEscala(newBase))
    }

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }

    private fun arred(cor: Int, raio: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(cor)
        g.cornerRadius = dp(raio).toFloat()
        return g
    }

    private fun existe(tela: String): Boolean {
        return try {
            Class.forName(base + tela)
            true
        } catch (e: Throwable) {
            false
        }
    }

    private fun abrir(tela: String) {
        try {
            val i = Intent().setClassName(this, base + tela)
            if (tela == "MainActivity") i.putExtra("direto", true)
            startActivity(i)
        } catch (e: Throwable) {
            Atalhos.aviso(this, "Não foi possível abrir")
        }
    }

    private fun iniciarServico() {
        try {
            startForegroundService(Intent(this, TurboService::class.java))
        } catch (e: Throwable) {
            Atalhos.aviso(this, "Não foi possível iniciar o Turbo automático")
        }
    }

    private fun pararServico() {
        try {
            stopService(Intent(this, TurboService::class.java))
        } catch (e: Throwable) {
        }
    }

    private fun nomeAparelho(): String {
        val n = try {
            Settings.Global.getString(contentResolver, "device_name")
        } catch (e: Throwable) {
            null
        }
        return if (n.isNullOrBlank()) Build.MODEL else n
    }

    private fun launcherPadrao(): Boolean {
        val i = Intent(Intent.ACTION_MAIN)
        i.addCategory(Intent.CATEGORY_HOME)
        val r = packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)
        return r?.activityInfo?.packageName == packageName
    }

    private fun rotulo(t: String): TextView {
        val v = TextView(this)
        v.text = t
        v.setTextColor(Atalhos.acento(this))
        v.textSize = 12f
        v.setPadding(dp(4), dp(12), 0, dp(4))
        return v
    }

    private fun tile(icone: String, titulo: String, sub: String, acao: () -> Unit): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.HORIZONTAL
        l.gravity = Gravity.CENTER_VERTICAL
        l.background = arred(Atalhos.cartaoTema(this), 10)
        l.setPadding(dp(12), dp(10), dp(12), dp(10))
        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        lp.setMargins(dp(3), dp(3), dp(3), dp(3))
        l.layoutParams = lp

        val ic = TextView(this)
        ic.text = icone
        ic.textSize = 18f
        ic.setPadding(0, 0, dp(10), 0)

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

        val t = TextView(this)
        t.text = titulo
        t.setTextColor(Color.WHITE)
        t.textSize = 13f
        t.maxLines = 1

        val s = TextView(this)
        s.text = sub
        s.setTextColor(Atalhos.suaveTema(this))
        s.textSize = 10f
        s.maxLines = 1

        col.addView(t)
        col.addView(s)
        l.addView(ic)
        l.addView(col)
        l.setOnClickListener { acao() }
        return l
    }

    private fun tileSwitch(
        icone: String,
        titulo: String,
        chave: String,
        padrao: Boolean,
        aoMudar: (Boolean) -> Unit
    ): LinearLayout {
        val ligado = Atalhos.getB(this, chave, padrao)
        val t = tile(icone, titulo, if (ligado) "Ligado" else "Desligado") {}
        val sub = (t.getChildAt(1) as LinearLayout).getChildAt(1) as TextView
        sub.setTextColor(if (ligado) Atalhos.acento(this) else Atalhos.suaveTema(this))
        t.setOnClickListener {
            val novo = !Atalhos.getB(this, chave, padrao)
            Atalhos.setB(this, chave, novo)
            sub.text = if (novo) "Ligado" else "Desligado"
            sub.setTextColor(if (novo) Atalhos.acento(this) else Atalhos.suaveTema(this))
            aoMudar(novo)
        }
        return t
    }

    private fun tileEscala(): LinearLayout {
        return tile("📐", "Escala do app", Atalhos.nomesEscala[Atalhos.indiceEscala(this)]) {
            Atalhos.escolher(this, "Escala do app", Atalhos.nomesEscala) { i ->
                Atalhos.setI(this, "escala", i)
                Atalhos.setI(this, "escala2", i)
                recreate()
            }
        }
    }

    private fun grade(itens: List<LinearLayout>): LinearLayout {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        var i = 0
        while (i < itens.size) {
            val linha = LinearLayout(this)
            linha.orientation = LinearLayout.HORIZONTAL
            linha.addView(itens[i])
            if (i + 1 < itens.size) {
                linha.addView(itens[i + 1])
            } else {
                val vazio = View(this)
                vazio.layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                linha.addView(vazio)
            }
            col.addView(linha)
            i += 2
        }
        return col
    }

    private fun linhaUnica(t: LinearLayout): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.HORIZONTAL
        l.addView(t)
        return l
    }

    private fun cabecalho(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.HORIZONTAL
        c.gravity = Gravity.CENTER_VERTICAL
        c.background = arred(Atalhos.cartaoTema(this), 12)
        c.setPadding(dp(16), dp(12), dp(16), dp(12))
        val lpC = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lpC.bottomMargin = dp(8)
        c.layoutParams = lpC

        val bolha = TextView(this)
        bolha.text = "📱"
        bolha.textSize = 22f
        bolha.gravity = Gravity.CENTER
        bolha.background = arred(Atalhos.comAlfa(Atalhos.acento(this), 0x55), 40)
        bolha.layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(14), 0, 0, 0)

        val nome = TextView(this)
        nome.text = nomeAparelho()
        nome.setTextColor(Color.WHITE)
        nome.textSize = 19f

        val det = TextView(this)
        det.text = "Sent  •  Android " + Build.VERSION.RELEASE
        det.setTextColor(Atalhos.suaveTema(this))
        det.textSize = 12f

        val padrao = launcherPadrao()
        val chip = TextView(this)
        chip.text = if (padrao) "✔ Launcher padrão" else "Definir como launcher padrão ›"
        chip.setTextColor(Atalhos.acento(this))
        chip.textSize = 11f
        chip.background = arred(Atalhos.comAlfa(Atalhos.acento(this), 0x33), 14)
        chip.setPadding(dp(10), dp(4), dp(10), dp(4))
        val lpChip = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lpChip.topMargin = dp(6)
        chip.layoutParams = lpChip
        if (!padrao) {
            chip.setOnClickListener { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
        }

        col.addView(nome)
        col.addView(det)
        col.addView(chip)
        c.addView(bolha)
        c.addView(col)
        return c
    }

    private fun textoTurbo(): String {
        return "Turbo: " + (if (GameTurbo.ativo(this)) "LIGADO" else "desligado") +
            "    " + GameTurbo.temperatura(this) + " °C\n" + GameTurbo.memoria(this)
    }

    private fun acaoTurbo() {
        if (GameTurbo.ativo(this)) {
            Atalhos.aviso(this, "Restaurando...")
            GameTurbo.restaurar(this) { msg ->
                runOnUiThread {
                    Atalhos.aviso(this, msg)
                    montar()
                }
            }
        } else {
            Atalhos.aviso(this, "Ligando o Turbo...")
            GameTurbo.ligar(this) { msg ->
                runOnUiThread {
                    Atalhos.aviso(this, msg)
                    montar()
                    if (GameTurbo.ativo(this) && GameTurbo.opcao(this, "abrir")) {
                        val j = GameTurbo.jogo(this)
                        if (j.isNotEmpty()) Atalhos.abrirNormal(this, j)
                    }
                }
            }
        }
    }

    private fun cartaoTurbo(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = arred(Atalhos.cartaoTema(this), 12)
        c.setPadding(dp(16), dp(12), dp(16), dp(10))
        val lpC = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lpC.bottomMargin = dp(4)
        c.layoutParams = lpC

        val titulo = TextView(this)
        titulo.text = "⚡ Game Turbo"
        titulo.setTextColor(Color.WHITE)
        titulo.textSize = 16f

        val st = TextView(this)
        st.setTextColor(Atalhos.suaveTema(this))
        st.textSize = 12f
        st.setLineSpacing(0f, 1.2f)
        st.text = textoTurbo()
        st.setPadding(0, dp(4), 0, dp(8))
        statusTxt = st

        val ativo = GameTurbo.ativo(this)
        val b = TextView(this)
        b.text = if (ativo) "DESLIGAR TURBO E RESTAURAR" else "LIGAR TURBO"
        b.textSize = 15f
        b.gravity = Gravity.CENTER
        b.setTextColor(Color.BLACK)
        b.background = arred(if (ativo) Color.parseColor("#FF6B6B") else Atalhos.acento(this), 10)
        b.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(48)
        )
        b.setOnClickListener { acaoTurbo() }

        val auto = tileSwitch("🤖", "Turbo automático ao abrir o jogo", "turbo_op_auto", false) { ligado ->
            if (ligado) iniciarServico() else pararServico()
        }

        c.addView(titulo)
        c.addView(st)
        c.addView(b)
        c.addView(linhaUnica(auto))
        return c
    }

    private fun montar() {
        val c = conteudo ?: return
        c.removeAllViews()
        statusTxt = null
        val f = filtro.trim()

        if (f.isEmpty()) {
            c.addView(cabecalho())
            c.addView(cartaoTurbo())
        }

        val grupos = entradas.map { it.grupo }.distinct()
        for (g in grupos) {
            val itens = entradas.filter {
                it.grupo == g && existe(it.tela) &&
                    (f.isEmpty() || it.titulo.contains(f, true) || it.sub.contains(f, true))
            }
            if (itens.isEmpty()) continue
            c.addView(rotulo(g))
            c.addView(grade(itens.map { e -> tile(e.icone, e.titulo, e.sub) { abrir(e.tela) } }))
        }

        if (f.isEmpty()) {
            c.addView(rotulo("Opções rápidas"))
            c.addView(
                grade(
                    listOf(
                        tileEscala(),
                        tileSwitch("🧼", "Modo clean", "clean", false) { },
                        tileSwitch("⬇️", "Gesto da borda inferior", "borda", true) {
                            TeclaService.instancia?.atualizarBorda()
                        },
                        tileSwitch("➖", "Alça na borda", "alca", true) {
                            TeclaService.instancia?.atualizarBorda()
                        }
                    )
                )
            )
        }
        Atalhos.aplicarFonte(c, tf)
    }

    override fun onResume() {
        super.onResume()
        montar()
        h.post(atualizador)
    }

    override fun onPause() {
        super.onPause()
        h.removeCallbacks(atualizador)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val fundo = Atalhos.fundoTema(this)
        window.statusBarColor = fundo
        window.navigationBarColor = fundo

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(fundo)

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(12), dp(16), dp(28))
        scroll.addView(col)

        val topo = LinearLayout(this)
        topo.orientation = LinearLayout.HORIZONTAL
        topo.gravity = Gravity.CENTER_VERTICAL
        topo.setPadding(0, 0, 0, dp(8))

        val voltar = TextView(this)
        voltar.text = "‹"
        voltar.setTextColor(Color.WHITE)
        voltar.textSize = 26f
        voltar.setPadding(dp(4), 0, dp(16), 0)
        voltar.setOnClickListener { finish() }

        val titulo = TextView(this)
        titulo.text = "Central Sent"
        titulo.setTextColor(Color.WHITE)
        titulo.textSize = 22f

        topo.addView(voltar)
        topo.addView(titulo)
        col.addView(topo)

        val busca = EditText(this)
        busca.hint = "Localizar uma configuração"
        busca.setHintTextColor(Atalhos.suaveTema(this))
        busca.setTextColor(Color.WHITE)
        busca.textSize = 14f
        busca.setSingleLine(true)
        busca.background = arred(Atalhos.cartaoTema(this), 10)
        busca.setPadding(dp(16), 0, dp(16), 0)
        val lpBusca = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(42)
        )
        lpBusca.bottomMargin = dp(8)
        busca.layoutParams = lpBusca
        busca.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                filtro = s?.toString() ?: ""
                montar()
            }

            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}

            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        col.addView(busca)

        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        conteudo = l
        col.addView(l)

        setContentView(scroll)
    }
}
