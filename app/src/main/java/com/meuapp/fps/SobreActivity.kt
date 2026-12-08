package com.meuapp.fps

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class SobreActivity : Activity() {

    private val tf by lazy { Atalhos.typeface(this) }

    private val teclas = listOf(
        Pair("F1", "Janelas recentes"),
        Pair("F2", "Controle da janela da frente"),
        Pair("F3", "Barra de tarefas flutuante"),
        Pair("F4", "Fixar ou soltar a tela"),
        Pair("F5", "Recarregar janela ou reiniciar o app"),
        Pair("F6", "Resolução da tela"),
        Pair("F7", "Teclado na janela de site"),
        Pair("F8", "Voltar ao Sent"),
        Pair("F9", "Painel rápido"),
        Pair("F10", "FPS"),
        Pair("F11", "Barra de apps no topo"),
        Pair("F12", "Apagar a tela")
    )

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

    private fun rotulo(t: String): TextView {
        val v = TextView(this)
        v.text = t
        v.setTextColor(Atalhos.acento(this))
        v.textSize = 12f
        v.setPadding(dp(4), dp(14), 0, dp(6))
        return v
    }

    private fun cartao(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = arred(Atalhos.cartaoTema(this), 10)
        c.setPadding(dp(16), dp(12), dp(16), dp(12))
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.bottomMargin = dp(8)
        c.layoutParams = lp
        return c
    }

    private fun enviar(acao: String) {
        try {
            val i = Intent(this, MolduraService::class.java)
            i.putExtra("acao", acao)
            startForegroundService(i)
        } catch (e: Throwable) {
            Atalhos.aviso(this, "Não foi possível iniciar o serviço")
        }
    }

    private fun linhaTeste(titulo: String, sub: String, chave: String, on: String, off: String): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.HORIZONTAL
        l.gravity = Gravity.CENTER_VERTICAL
        l.background = arred(Atalhos.cartaoTema(this), 10)
        l.setPadding(dp(16), dp(12), dp(16), dp(12))
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.bottomMargin = dp(6)
        l.layoutParams = lp

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

        val t = TextView(this)
        t.text = titulo
        t.setTextColor(Color.WHITE)
        t.textSize = 15f

        val s = TextView(this)
        s.text = sub
        s.setTextColor(Atalhos.suaveTema(this))
        s.textSize = 11f

        col.addView(t)
        col.addView(s)

        val v = TextView(this)
        v.textSize = 13f
        v.setPadding(dp(10), 0, 0, 0)

        fun pintar(ligado: Boolean) {
            v.text = if (ligado) "Ligado" else "Desligado"
            v.setTextColor(if (ligado) Atalhos.acento(this) else Atalhos.suaveTema(this))
        }
        pintar(Atalhos.getB(this, chave, false))

        l.addView(col)
        l.addView(v)
        l.setOnClickListener {
            val novo = !Atalhos.getB(this, chave, false)
            if (novo) {
                if (!Settings.canDrawOverlays(this)) {
                    Atalhos.aviso(this, "Ative 'Exibir sobre outros apps' para o Sent")
                    return@setOnClickListener
                }
                if (!Atalhos.shizukuOk()) {
                    Atalhos.aviso(this, "Ligue o Shizuku e autorize o app")
                    return@setOnClickListener
                }
            }
            enviar(if (novo) on else off)
            Atalhos.setB(this, chave, novo)
            pintar(novo)
        }
        return l
    }

    private fun par(k: String, v: String): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.HORIZONTAL
        l.setPadding(0, dp(4), 0, dp(4))

        val a = TextView(this)
        a.text = k
        a.setTextColor(Atalhos.suaveTema(this))
        a.textSize = 12f
        a.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

        val b = TextView(this)
        b.text = v
        b.setTextColor(Color.WHITE)
        b.textSize = 13f
        b.gravity = Gravity.END
        b.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f)

        l.addView(a)
        l.addView(b)
        return l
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
        topo.setPadding(0, 0, 0, dp(10))

        val voltar = TextView(this)
        voltar.text = "‹"
        voltar.setTextColor(Color.WHITE)
        voltar.textSize = 26f
        voltar.setPadding(dp(4), 0, dp(16), 0)
        voltar.setOnClickListener { finish() }

        val titulo = TextView(this)
        titulo.text = "Sobre e testes"
        titulo.setTextColor(Color.WHITE)
        titulo.textSize = 22f

        topo.addView(voltar)
        topo.addView(titulo)
        col.addView(topo)

        col.addView(rotulo("TESTES (precisam do Shizuku e de 'Exibir sobre outros apps')"))
        col.addView(
            linhaTeste(
                "Moldura nas janelas",
                "Barra com –, ▢ e ✕ por cima da barra do Android",
                "moldura_on", "moldura_on", "moldura_off"
            )
        )
        col.addView(
            linhaTeste(
                "Cursor por cima dos apps",
                "Desenha o seu cursor sobre tudo (aparecem 2 cursores)",
                "cursor_on", "cursor_on", "cursor_off"
            )
        )

        col.addView(rotulo("APP"))
        val c1 = cartao()
        c1.addView(par("Aparelho", Build.MODEL))
        c1.addView(par("Android", Build.VERSION.RELEASE))
        c1.addView(par("Pacote", packageName))
        col.addView(c1)

        col.addView(rotulo("TECLAS DE ATALHO"))
        val c2 = cartao()
        for (p in teclas) c2.addView(par(p.first, p.second))
        col.addView(c2)

        setContentView(scroll)
        Atalhos.aplicarFonte(col, tf)
    }
}
