package com.meuapp.fps

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import rikka.shizuku.Shizuku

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
        Pair("F12", "Apagar a tela"),
        Pair("Scroll Lock", "Auto click"),
        Pair("+ e − (numérico)", "Volume")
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

    private fun rotulo(t: String): TextView {
        val v = TextView(this)
        v.text = t
        v.setTextColor(Atalhos.acento(this))
        v.textSize = 12f
        v.setPadding(dp(4), dp(14), 0, dp(6))
        return v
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
        titulo.text = "Sobre"
        titulo.setTextColor(Color.WHITE)
        titulo.textSize = 22f

        topo.addView(voltar)
        topo.addView(titulo)
        col.addView(topo)

        val pi = try {
            packageManager.getPackageInfo(packageName, 0)
        } catch (e: Throwable) {
            null
        }
        val versao = pi?.versionName ?: "1.0"
        val shizuku = try {
            if (Shizuku.pingBinder()) "versão " + Shizuku.getVersion() else "desligado"
        } catch (e: Throwable) {
            "indisponível"
        }

        val c1 = cartao()
        val nome = TextView(this)
        nome.text = "Sent"
        nome.setTextColor(Color.WHITE)
        nome.textSize = 26f
        c1.addView(nome)
        c1.addView(par("Versão", versao))
        c1.addView(par("Pacote", packageName))
        c1.addView(par("Aparelho", Build.MODEL))
        c1.addView(par("Android", Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")"))
        c1.addView(par("Shizuku", shizuku))
        col.addView(c1)

        col.addView(rotulo("TECLAS DE ATALHO"))
        val c2 = cartao()
        for (p in teclas) c2.addView(par(p.first, p.second))
        col.addView(c2)

        col.addView(rotulo("DICAS"))
        val c3 = cartao()
        val dicas = TextView(this)
        dicas.text = "• Para usar as teclas e as barras, ative o serviço Sent atalhos em Acessibilidade.\n" +
            "• Para abrir apps em janela e usar o Turbo, deixe o Shizuku ligado.\n" +
            "• Se as teclas F1 a F12 não chegarem no jogo, leve o mouse à borda de baixo da tela " +
            "ou clique na alça para abrir a barra de tarefas.\n" +
            "• A Central Sent reúne todas as telas do app."
        dicas.setTextColor(Color.WHITE)
        dicas.textSize = 12f
        dicas.setLineSpacing(0f, 1.3f)
        c3.addView(dicas)
        col.addView(c3)

        setContentView(scroll)
        Atalhos.aplicarFonte(col, tf)
    }
}
