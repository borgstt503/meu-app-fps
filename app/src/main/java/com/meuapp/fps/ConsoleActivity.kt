package com.meuapp.fps

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class ConsoleActivity : Activity() {

    private var corpo: LinearLayout? = null
    private val tf by lazy { Atalhos.typeface(this) }
    private val pacoteNx = "ph.mikesoft.nxlauncher"

    private val emuladores = listOf(
        Pair("org.ppsspp.ppsspp", "PPSSPP (PSP)"),
        Pair("org.ppsspp.ppssppgold", "PPSSPP Gold (PSP)"),
        Pair("com.github.stenzek.duckstation", "DuckStation (PS1)"),
        Pair("xyz.aethersx2.android", "AetherSX2 (PS2)"),
        Pair("com.retroarch", "RetroArch"),
        Pair("com.retroarch.aarch64", "RetroArch 64 bits"),
        Pair("org.dolphinemu.dolphinemu", "Dolphin (GameCube e Wii)"),
        Pair("com.explusalpha.Snes9xPlus", "Snes9x EX+ (Super Nintendo)"),
        Pair("me.magnum.melonds", "melonDS (Nintendo DS)")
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

    private fun prefs() = getSharedPreferences("cfg", MODE_PRIVATE)

    private fun acharConsole(): String? {
        val salvo = prefs().getString("console_pkg", "") ?: ""
        if (salvo.isNotEmpty() && Atalhos.instalado(this, salvo)) return salvo
        if (Atalhos.instalado(this, pacoteNx)) return pacoteNx
        val i = Intent(Intent.ACTION_MAIN)
        i.addCategory(Intent.CATEGORY_LAUNCHER)
        for (ri in packageManager.queryIntentActivities(i, 0)) {
            val nome = ri.loadLabel(packageManager).toString()
            if (nome.contains("nx launcher", true) || nome.contains("console launcher", true)) {
                return ri.activityInfo.packageName
            }
        }
        return null
    }

    private fun baixar() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pacoteNx)))
        } catch (e: Throwable) {
            try {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=" + pacoteNx)
                    )
                )
            } catch (e2: Throwable) {
                Atalhos.aviso(this, "Não foi possível abrir a Play Store")
            }
        }
    }

    private fun escolherOutro() {
        val i = Intent(Intent.ACTION_MAIN)
        i.addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(i, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }
        val nomes = apps.map { it.loadLabel(packageManager).toString() }
        AlertDialog.Builder(this)
            .setTitle("App de console")
            .setItems(nomes.toTypedArray()) { _, k ->
                prefs().edit().putString("console_pkg", apps[k].activityInfo.packageName).apply()
                montar()
            }
            .show()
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

    private fun botao(texto: String, principal: Boolean, acao: () -> Unit): TextView {
        val b = TextView(this)
        b.text = texto
        b.textSize = if (principal) 16f else 14f
        b.gravity = Gravity.CENTER
        b.setTextColor(if (principal) Color.BLACK else Atalhos.claroTema(this))
        b.background = arred(if (principal) Atalhos.acento(this) else Atalhos.cartaoTema(this), 12)
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(if (principal) 56 else 46)
        )
        lp.bottomMargin = dp(8)
        b.layoutParams = lp
        b.setOnClickListener { acao() }
        return b
    }

    private fun rotulo(t: String): TextView {
        val v = TextView(this)
        v.text = t
        v.setTextColor(Atalhos.acento(this))
        v.textSize = 12f
        v.setPadding(dp(4), dp(14), 0, dp(6))
        return v
    }

    private fun montar() {
        val c = corpo ?: return
        c.removeAllViews()

        val achado = acharConsole()
        val st = cartao()
        val t = TextView(this)
        t.setTextColor(Color.WHITE)
        t.textSize = 13f
        t.setLineSpacing(0f, 1.3f)
        t.text = if (achado != null) {
            "App de console: " + Atalhos.nomeDe(this, achado) +
                "\nPara voltar ao Sent, aperte o botão Início ou F8."
        } else {
            "O NX Launcher não está instalado. Ele transforma o celular em um console. " +
                "Toque em Baixar para abrir a página dele na Play Store."
        }
        st.addView(t)
        c.addView(st)

        if (achado != null) {
            c.addView(botao("ABRIR CONSOLE", true) { Atalhos.abrirNormal(this, achado) })
        } else {
            c.addView(botao("BAIXAR O NX LAUNCHER", true) { baixar() })
        }
        c.addView(botao("Escolher outro app de console", false) { escolherOutro() })

        c.addView(rotulo("MEUS EMULADORES"))
        val instalados = emuladores.filter { Atalhos.instalado(this, it.first) }
        if (instalados.isEmpty()) {
            val v = cartao()
            val tv = TextView(this)
            tv.text = "Nenhum emulador conhecido foi encontrado neste celular."
            tv.setTextColor(Atalhos.suaveTema(this))
            tv.textSize = 12f
            v.addView(tv)
            c.addView(v)
        } else {
            for (e in instalados) {
                c.addView(botao(e.second, false) { Atalhos.abrirNormal(this, e.first) })
            }
        }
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
        topo.setPadding(0, 0, 0, dp(10))

        val voltar = TextView(this)
        voltar.text = "‹"
        voltar.setTextColor(Color.WHITE)
        voltar.textSize = 26f
        voltar.setPadding(dp(4), 0, dp(16), 0)
        voltar.setOnClickListener { finish() }

        val titulo = TextView(this)
        titulo.text = "Console"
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
