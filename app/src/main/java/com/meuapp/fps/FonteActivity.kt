package com.meuapp.fps

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.BufferedInputStream
import java.io.File
import java.util.zip.ZipInputStream

class FonteActivity : Activity() {

    private val pedirFonte = 31
    private var corpo: LinearLayout? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Atalhos.comEscala(newBase))
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun caixa(cor: Int, borda: Int, raio: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(cor)
        g.cornerRadius = dp(raio).toFloat()
        g.setStroke(dp(1), borda)
        return g
    }

    private fun botao(texto: String, acao: () -> Unit): TextView {
        val b = TextView(this)
        b.text = texto
        b.textSize = 14f
        b.gravity = Gravity.CENTER
        b.setTextColor(Color.WHITE)
        b.typeface = Typeface.DEFAULT_BOLD
        val g = GradientDrawable()
        g.setColor(Atalhos.acento(this))
        g.cornerRadius = dp(12).toFloat()
        b.background = g
        b.setPadding(dp(14), dp(12), dp(14), dp(12))
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.bottomMargin = dp(8)
        b.layoutParams = lp
        b.setOnClickListener { acao() }
        return b
    }

    private fun site(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Throwable) {
            Toast.makeText(this, "Não achei um navegador", Toast.LENGTH_SHORT).show()
        }
    }

    private fun montar() {
        val c = corpo ?: return
        c.removeAllViews()
        val fundoCartao = Atalhos.cartaoTema(this)
        val bordaC = Atalhos.bordaTema(this)
        val claro = Atalhos.claroTema(this)
        val suave = Atalhos.suaveTema(this)
        val acento = Atalhos.acento(this)
        val atual = Atalhos.indiceFonte(this)
        val temCustom = Atalhos.typefaceCustom(this) != null

        c.addView(botao("Importar fonte do celular (.ttf, .otf ou .zip)") {
            val i = Intent(Intent.ACTION_GET_CONTENT)
            i.type = "*/*"
            i.addCategory(Intent.CATEGORY_OPENABLE)
            startActivityForResult(i, pedirFonte)
        })
        c.addView(botao("Baixar fontes: Google Fonts (site)") { site("https://fonts.google.com") })
        c.addView(botao("Baixar fontes: DaFont (site)") { site("https://www.dafont.com") })

        val dica = TextView(this)
        dica.text = "Baixe a fonte no site, volte aqui e toque em Importar. Pode escolher o .zip direto."
        dica.textSize = 12f
        dica.setTextColor(suave)
        dica.setPadding(dp(4), dp(2), dp(4), dp(12))
        c.addView(dica)

        for (i in Atalhos.fontes.indices) {
            val ehCustom = i == Atalhos.fontes.size - 1
            if (ehCustom && !temCustom) continue
            val tf = if (ehCustom) {
                Atalhos.typefaceCustom(this) ?: Typeface.DEFAULT
            } else {
                Typeface.create(Atalhos.fontes[i].first, Typeface.NORMAL)
            }
            val linha = LinearLayout(this)
            linha.orientation = LinearLayout.VERTICAL
            linha.background = caixa(fundoCartao, if (i == atual) acento else bordaC, 12)
            linha.setPadding(dp(16), dp(12), dp(16), dp(12))
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.bottomMargin = dp(8)
            linha.layoutParams = lp

            val nome = TextView(this)
            nome.text = Atalhos.fontes[i].second + if (i == atual) "  ✓" else ""
            nome.textSize = 12f
            nome.setTextColor(if (i == atual) acento else suave)
            val amostra = TextView(this)
            amostra.text = "Sent: Aa Bb Cc 0123456789"
            amostra.textSize = 20f
            amostra.setTextColor(claro)
            amostra.typeface = tf
            linha.addView(nome)
            linha.addView(amostra)
            linha.setOnClickListener {
                Atalhos.setI(this, "fonte", i)
                finish()
            }
            c.addView(linha)
        }
    }

    private fun escolherDoZip(uri: Uri): String? {
        var melhor: String? = null
        var primeiro: String? = null
        contentResolver.openInputStream(uri)?.use { raw ->
            val z = ZipInputStream(BufferedInputStream(raw))
            var e = z.nextEntry
            while (e != null) {
                val n = e.name
                val m = n.lowercase()
                if (!e.isDirectory && (m.endsWith(".ttf") || m.endsWith(".otf"))) {
                    if (primeiro == null) primeiro = n
                    if (melhor == null && m.contains("regular") && !m.contains("italic")) melhor = n
                }
                e = z.nextEntry
            }
        }
        return melhor ?: primeiro
    }

    private fun importar(uri: Uri) {
        Toast.makeText(this, "Importando a fonte...", Toast.LENGTH_SHORT).show()
        Thread {
            var ok = false
            try {
                val tmp = File(filesDir, "fonte_tmp.ttf")
                val b = BufferedInputStream(contentResolver.openInputStream(uri)!!)
                b.mark(4)
                val a0 = b.read()
                val a1 = b.read()
                b.reset()
                if (a0 == 0x50 && a1 == 0x4B) {
                    b.close()
                    val nome = escolherDoZip(uri)
                    if (nome != null) {
                        contentResolver.openInputStream(uri)?.use { raw ->
                            val z = ZipInputStream(BufferedInputStream(raw))
                            var e = z.nextEntry
                            while (e != null) {
                                if (e.name == nome) {
                                    tmp.outputStream().use { z.copyTo(it) }
                                    break
                                }
                                e = z.nextEntry
                            }
                        }
                    }
                } else {
                    b.use { i -> tmp.outputStream().use { i.copyTo(it) } }
                }
                if (tmp.exists() && tmp.length() > 0) {
                    Typeface.createFromFile(tmp)
                    val destino = Atalhos.arquivoFonte(this)
                    tmp.copyTo(destino, true)
                    tmp.delete()
                    destino.setLastModified(System.currentTimeMillis())
                    ok = true
                }
            } catch (e: Throwable) {
                ok = false
            }
            runOnUiThread {
                if (ok) {
                    Atalhos.setI(this, "fonte", Atalhos.fontes.size - 1)
                    Toast.makeText(this, "Fonte aplicada", Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    Toast.makeText(this, "Esse arquivo não é uma fonte válida", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pedirFonte && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            importar(uri)
        }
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
        col.setPadding(dp(16), dp(16), dp(16), dp(24))
        scroll.addView(col)

        val topo = LinearLayout(this)
        topo.orientation = LinearLayout.HORIZONTAL
        topo.gravity = Gravity.CENTER_VERTICAL
        topo.setPadding(0, 0, 0, dp(12))
        val voltar = TextView(this)
        voltar.text = "‹"
        voltar.textSize = 28f
        voltar.setTextColor(Atalhos.claroTema(this))
        voltar.setPadding(0, 0, dp(14), 0)
        voltar.setOnClickListener { finish() }
        val titulo = TextView(this)
        titulo.text = "Fonte"
        titulo.textSize = 22f
        titulo.setTextColor(Atalhos.claroTema(this))
        titulo.typeface = Typeface.DEFAULT_BOLD
        topo.addView(voltar)
        topo.addView(titulo)
        col.addView(topo)

        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        corpo = c
        col.addView(c)
        setContentView(scroll)
        montar()
    }
}
