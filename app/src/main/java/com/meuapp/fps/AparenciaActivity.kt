package com.meuapp.fps

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import java.io.File

class AparenciaActivity : Activity() {

    private var corpo: LinearLayout? = null
    private val tf by lazy { Atalhos.typeface(this) }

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

    private fun base(): LinearLayout {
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
        return l
    }

    private fun colunaTexto(titulo: String, sub: String): LinearLayout {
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
        s.textSize = 12f

        col.addView(t)
        col.addView(s)
        return col
    }

    private fun linhaNav(titulo: String, sub: String, acao: () -> Unit): LinearLayout {
        val l = base()
        l.addView(colunaTexto(titulo, sub))
        val seta = TextView(this)
        seta.text = "›"
        seta.setTextColor(Atalhos.suaveTema(this))
        seta.textSize = 22f
        l.addView(seta)
        l.setOnClickListener { acao() }
        return l
    }

    private fun pintar(v: TextView, ligado: Boolean) {
        v.text = if (ligado) "Ligado" else "Desligado"
        v.setTextColor(if (ligado) Atalhos.acento(this) else Atalhos.suaveTema(this))
    }

    private fun linhaSwitch(titulo: String, sub: String, chave: String): LinearLayout {
        val l = base()
        l.addView(colunaTexto(titulo, sub))
        val v = TextView(this)
        v.textSize = 13f
        v.setPadding(dp(10), 0, 0, 0)
        pintar(v, Atalhos.getB(this, chave, false))
        l.addView(v)
        l.setOnClickListener {
            val novo = !Atalhos.getB(this, chave, false)
            Atalhos.setB(this, chave, novo)
            pintar(v, novo)
            Aparencia.aplicar(this)
        }
        return l
    }

    private fun slider(
        titulo: String,
        sub: String,
        min: Int,
        max: Int,
        chave: String,
        padrao: Int,
        sufixo: String
    ): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = arred(Atalhos.cartaoTema(this), 10)
        c.setPadding(dp(16), dp(12), dp(16), dp(12))
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.bottomMargin = dp(6)
        c.layoutParams = lp

        val topo = LinearLayout(this)
        topo.orientation = LinearLayout.HORIZONTAL
        topo.gravity = Gravity.CENTER_VERTICAL
        topo.addView(colunaTexto(titulo, sub))

        val atual = Atalhos.getI(this, chave, padrao).coerceIn(min, max)
        val valor = TextView(this)
        valor.text = atual.toString() + sufixo
        valor.setTextColor(Atalhos.acento(this))
        valor.textSize = 14f
        topo.addView(valor)

        val tinta = ColorStateList.valueOf(Atalhos.acento(this))
        val s = SeekBar(this)
        s.max = max - min
        s.progress = atual - min
        s.progressTintList = tinta
        s.thumbTintList = tinta
        s.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, user: Boolean) {
                valor.text = (p + min).toString() + sufixo
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}

            override fun onStopTrackingTouch(sb: SeekBar?) {
                Atalhos.setI(this@AparenciaActivity, chave, (sb?.progress ?: 0) + min)
                Aparencia.aplicar(this@AparenciaActivity)
            }
        })

        c.addView(topo)
        c.addView(s)
        return c
    }

    private fun linhaPrevia(): LinearLayout {
        val l = base()
        l.addView(colunaTexto("Pré-visualização", "Como o ponteiro vai aparecer"))
        val img = ImageView(this)
        img.setImageBitmap(Aparencia.previa(this))
        img.setBackgroundColor(Color.argb(0x55, 128, 128, 128))
        img.setPadding(dp(8), dp(8), dp(8), dp(8))
        l.addView(img)
        return l
    }

    private fun montar() {
        val c = corpo ?: return
        c.removeAllViews()

        c.addView(rotulo("TELA INICIAL"))
        c.addView(linhaSwitch("Modo clean", "Esconde os atalhos e a barra de baixo. Um ⋯ no canto desliga", "clean"))

        c.addView(rotulo("TELAS DO APP"))
        c.addView(slider("Opacidade das telas", "Valores menores deixam o fundo aparecer", 20, 100, "janela_op", 100, "%"))
        c.addView(slider("Desfoque do fundo", "Desfoque simulado da foto de fundo", 0, 10, "fundo_blur", 0, ""))
        c.addView(
            linhaNav("Posição do plano de fundo", "Arraste e dê zoom na foto") {
                if (File(filesDir, "fundo.img").exists()) {
                    try {
                        startActivity(Intent().setClassName(this, "com.meuapp.fps.FundoActivity"))
                    } catch (e: Throwable) {
                        Atalhos.aviso(this, "Tela não encontrada")
                    }
                } else {
                    Atalhos.aviso(this, "Escolha uma foto de fundo primeiro")
                }
            }
        )

        c.addView(rotulo("PONTEIRO DO MOUSE"))
        c.addView(
            linhaNav(
                "Tamanho",
                Aparencia.nomesTam[Atalhos.getI(this, "ptr_tam", 1).coerceIn(0, 3)]
            ) {
                Atalhos.escolher(this, "Tamanho do ponteiro", Aparencia.nomesTam) { i ->
                    Atalhos.setI(this, "ptr_tam", i)
                    Aparencia.aplicar(this)
                    montar()
                }
            }
        )
        c.addView(
            linhaNav(
                "Cor",
                Aparencia.nomesCor[Atalhos.getI(this, "ptr_cor", 0).coerceIn(0, Aparencia.nomesCor.size - 1)]
            ) {
                Atalhos.escolher(this, "Cor do ponteiro", Aparencia.nomesCor) { i ->
                    Atalhos.setI(this, "ptr_cor", i)
                    Aparencia.aplicar(this)
                    montar()
                }
            }
        )
        c.addView(
            linhaNav("Estilo", Atalhos.cursores[Atalhos.indiceCursor(this)]) {
                Atalhos.escolher(this, "Cursor", Atalhos.cursores) { i ->
                    Atalhos.setI(this, "cursor", i)
                    Aparencia.aplicar(this)
                    montar()
                }
            }
        )
        c.addView(linhaPrevia())

        c.addView(rotulo("TEMA E FONTE"))
        c.addView(
            linhaNav("Cor do tema", Atalhos.nomesTema[Atalhos.indiceTema(this)]) {
                Atalhos.escolher(this, "Cor do tema", Atalhos.nomesTema) { i ->
                    Atalhos.setI(this, "tema", i)
                    recreate()
                }
            }
        )
        c.addView(
            linhaNav("Fonte", Atalhos.fontes[Atalhos.indiceFonte(this)].second) {
                Atalhos.escolher(this, "Fonte", Atalhos.fontes.map { it.second }) { i ->
                    Atalhos.setI(this, "fonte", i)
                    recreate()
                }
            }
        )
        Atalhos.aplicarFonte(c, tf)
    }

    override fun onResume() {
        super.onResume()
        montar()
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
        topo.setPadding(0, 0, 0, dp(6))

        val voltar = TextView(this)
        voltar.text = "‹"
        voltar.setTextColor(Color.WHITE)
        voltar.textSize = 26f
        voltar.setPadding(dp(4), 0, dp(16), 0)
        voltar.setOnClickListener { finish() }

        val titulo = TextView(this)
        titulo.text = "Aparência"
        titulo.setTextColor(Color.WHITE)
        titulo.textSize = 22f

        topo.addView(voltar)
        topo.addView(titulo)
        col.addView(topo)

        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        corpo = c
        col.addView(c)

        setContentView(scroll)
    }
}
