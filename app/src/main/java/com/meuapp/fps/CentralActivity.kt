package com.meuapp.fps

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

private class Item(val icone: String, val titulo: String, val valor: String?, val acao: () -> Unit)

class CentralActivity : Activity() {

    private var conteudo: LinearLayout? = null
    private val pedirFundo = 31
    private var statusTxt: TextView? = null
    private val h = Handler(Looper.getMainLooper())
    private val tf by lazy { Atalhos.typeface(this) }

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

    private fun abrir(tela: String) {
        try {
            startActivity(Intent().setClassName(this, "com.meuapp.fps." + tela))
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

    private fun rotulo(t: String): TextView {
        val v = TextView(this)
        v.text = t
        v.setTextColor(Atalhos.suaveTema(this))
        v.textSize = 12f
        v.setPadding(dp(6), dp(18), 0, dp(6))
        return v
    }

    private fun bloco(item: Item): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.gravity = Gravity.CENTER
        l.background = arred(Atalhos.cartaoTema(this), 16)
        l.setPadding(dp(6), dp(8), dp(6), dp(8))
        val lp = LinearLayout.LayoutParams(0, dp(84), 1f)
        lp.setMargins(dp(4), dp(4), dp(4), dp(4))
        l.layoutParams = lp

        val ic = TextView(this)
        ic.text = item.icone
        ic.textSize = 22f
        ic.gravity = Gravity.CENTER

        val t = TextView(this)
        t.text = item.titulo
        t.setTextColor(Color.WHITE)
        t.textSize = 12f
        t.maxLines = 1
        t.gravity = Gravity.CENTER

        l.addView(ic)
        l.addView(t)
        if (item.valor != null) {
            val v = TextView(this)
            v.text = item.valor
            v.setTextColor(Atalhos.acento(this))
            v.textSize = 10f
            v.maxLines = 1
            v.gravity = Gravity.CENTER
            l.addView(v)
        }
        l.setOnClickListener { item.acao() }
        return l
    }

    private fun grade(itens: List<Item>): LinearLayout {
        val deitado = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val colunas = if (deitado) 5 else 3
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        for (parte in itens.chunked(colunas)) {
            val linha = LinearLayout(this)
            linha.orientation = LinearLayout.HORIZONTAL
            for (item in parte) linha.addView(bloco(item))
            for (i in parte.size until colunas) {
                val vazio = View(this)
                val lp = LinearLayout.LayoutParams(0, 1, 1f)
                lp.setMargins(dp(4), 0, dp(4), 0)
                vazio.layoutParams = lp
                linha.addView(vazio)
            }
            col.addView(linha)
        }
        return col
    }

    private fun tela(icone: String, titulo: String, nome: String): Item {
        return Item(icone, titulo, null) { abrir(nome) }
    }

    private fun chave(icone: String, titulo: String, k: String, padrao: Boolean, depois: () -> Unit): Item {
        val ligado = Atalhos.getB(this, k, padrao)
        return Item(icone, titulo, if (ligado) "Ligado" else "Desligado") {
            Atalhos.setB(this, k, !ligado)
            depois()
            montar()
        }
    }

    private fun lista(icone: String, titulo: String, opcoes: List<String>, atual: Int, salvar: (Int) -> Unit): Item {
        return Item(icone, titulo, opcoes[atual]) {
            Atalhos.escolher(this, titulo, opcoes) { i ->
                salvar(i)
                montar()
            }
        }
    }

    private fun escolherFundo() {
        val i = Intent(Intent.ACTION_GET_CONTENT)
        i.type = "image/*"
        startActivityForResult(i, pedirFundo)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pedirFundo && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            if (!Atalhos.salvarFundo(this, uri)) Atalhos.aviso(this, "Erro ao trocar o fundo")
        }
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
        c.orientation = LinearLayout.HORIZONTAL
        c.gravity = Gravity.CENTER_VERTICAL
        c.background = arred(Atalhos.cartaoTema(this), 16)
        c.setPadding(dp(18), dp(14), dp(14), dp(14))
        val lpC = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lpC.setMargins(dp(4), 0, dp(4), 0)
        c.layoutParams = lpC

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

        val titulo = TextView(this)
        titulo.text = "⚡ Game Turbo"
        titulo.setTextColor(Color.WHITE)
        titulo.textSize = 16f

        val st = TextView(this)
        st.setTextColor(Atalhos.suaveTema(this))
        st.textSize = 11f
        st.text = textoTurbo()
        statusTxt = st

        col.addView(titulo)
        col.addView(st)

        val ativo = GameTurbo.ativo(this)
        val b = TextView(this)
        b.text = if (ativo) "Desligar" else "Ligar"
        b.textSize = 14f
        b.gravity = Gravity.CENTER
        b.setTextColor(Color.BLACK)
        b.background = arred(if (ativo) Color.parseColor("#FF6B6B") else Atalhos.acento(this), 22)
        b.layoutParams = LinearLayout.LayoutParams(dp(110), dp(44))
        b.setOnClickListener { acaoTurbo() }

        c.addView(col)
        c.addView(b)
        return c
    }

    private fun montar() {
        val c = conteudo ?: return
        c.removeAllViews()
        c.addView(cartaoTurbo())

        c.addView(rotulo("Jogos"))
        c.addView(
            grade(
                listOf(
                    tela("🚀", "Ajustar Turbo", "TurboActivity"),
                    chave("🤖", "Turbo automático", "turbo_op_auto", false) {
                        if (Atalhos.getB(this, "turbo_op_auto", false)) iniciarServico() else pararServico()
                    },
                    tela("🎮", "Console", "ConsoleActivity"),
                    tela("🖥️", "Resolução", "ResolucaoActivity"),
                    tela("🖱️", "Teste de DPI", "DpiActivity")
                )
            )
        )

        c.addView(rotulo("Visual"))
        c.addView(
            grade(
                listOf(
                    tela("🎨", "Aparência", "AparenciaActivity"),
                    Item("🖼️", "Papel de parede", null) { escolherFundo() },
                    lista("📐", "Escala", Atalhos.nomesEscala, Atalhos.indiceEscala(this)) { i ->
                        Atalhos.setI(this, "escala", i)
                        Atalhos.setI(this, "escala2", i)
                        recreate()
                    },
                    chave("🧼", "Modo clean", "clean", false) { },
                    tela("📌", "Barra do F11", "AtalhosActivity")
                )
            )
        )

        c.addView(rotulo("Janelas"))
        c.addView(
            grade(
                listOf(
                    lista("📏", "Tamanho", Atalhos.nomesTamanho, Atalhos.indiceTamanho(this)) { i ->
                        Atalhos.setI(this, "jan_tam", i)
                    },
                    lista("🔍", "Zoom", Atalhos.nomesZoom, Atalhos.indiceZoom(this)) { i ->
                        Atalhos.setI(this, "jan_zoom", i)
                    },
                    chave("🪟", "Janela livre", "modo_app", true) { },
                    chave("🛡️", "Sem anúncios", "bloq", true) { },
                    chave("⬇️", "Gesto da borda", "borda", true) {
                        TeclaService.instancia?.atualizarBorda()
                    },
                    chave("➖", "Alça na borda", "alca", true) {
                        TeclaService.instancia?.atualizarBorda()
                    }
                )
            )
        )

        c.addView(rotulo("Sistema"))
        c.addView(
            grade(
                listOf(
                    tela("✅", "Permissões", "PermissoesActivity"),
                    tela("🗑️", "Debloat", "DebloatActivity"),
                    tela("📋", "Tarefas", "GerenciadorActivity"),
                    tela("🔆", "Painel rápido", "PainelActivity"),
                    tela("📱", "Aparelho", "InfoActivity"),
                    tela("ℹ️", "Sobre e teclas", "SobreActivity")
                )
            )
        )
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
        titulo.text = "Central"
        titulo.setTextColor(Color.WHITE)
        titulo.textSize = 22f

        topo.addView(voltar)
        topo.addView(titulo)
        col.addView(topo)

        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        conteudo = l
        col.addView(l)

        setContentView(scroll)
    }
}
