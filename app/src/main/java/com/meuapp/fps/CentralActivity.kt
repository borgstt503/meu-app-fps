package com.meuapp.fps

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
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

    private var lista: LinearLayout? = null
    private var cabecalho: LinearLayout? = null
    private var filtro = ""
    private val tf by lazy { Atalhos.typeface(this) }
    private val base = "com.meuapp.fps."

    private val entradas = listOf(
        Entrada("Acesso rápido", "⚡", "Game Turbo", "Desempenho para jogos e emuladores", "TurboActivity"),
        Entrada("Acesso rápido", "🖥️", "Resolução e proporção da tela", "Qualquer resolução, com presets", "ResolucaoActivity"),
        Entrada("Acesso rápido", "📱", "Informações do dispositivo", "Nome, processador, memória, armazenamento e tela", "InfoActivity"),
        Entrada("Acesso rápido", "🎮", "Console", "Abre o NX Launcher e os seus emuladores", "ConsoleActivity"),
        Entrada("Categorias", "⚙️", "Configurações do Sent", "Sistema, personalizar, janelas, jogo, tela, mouse e teclado", "MainActivity"),
        Entrada("Categorias", "🗑️", "Apps e debloat", "Desativar apps do sistema e remover bloatware", "DebloatActivity"),
        Entrada("Categorias", "🎨", "Aparência", "Tema, ponteiro, opacidade e modo clean", "AparenciaActivity"),
        Entrada("Categorias", "🔆", "Painel rápido", "Wi-Fi, Bluetooth, brilho e volume", "PainelActivity"),
        Entrada("Categorias", "📋", "Gerenciador de tarefas", "Apps em execução e memória", "GerenciadorActivity"),
        Entrada("Categorias", "📌", "Barra do F11", "Apps da barra de cima", "AtalhosActivity"),
        Entrada("Categorias", "🖱️", "Teste de DPI do mouse", "Mede o DPI do seu mouse", "DpiActivity"),
        Entrada("Categorias", "🖼️", "Posição do plano de fundo", "Arraste e dê zoom na foto", "FundoActivity"),
        Entrada("Categorias", "🛡️", "Permissões", "O que está ligado e o que falta", "PermissoesActivity"),
        Entrada("Categorias", "ℹ️", "Sobre", "Versão e ajuda", "SobreActivity")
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
            startActivity(Intent().setClassName(this, base + tela))
        } catch (e: Throwable) {
            Atalhos.aviso(this, "Não foi possível abrir")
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

    private fun montarCabecalho() {
        val c = cabecalho ?: return
        c.removeAllViews()
        c.orientation = LinearLayout.HORIZONTAL
        c.gravity = Gravity.CENTER_VERTICAL
        c.background = arred(Atalhos.cartaoTema(this), 12)
        c.setPadding(dp(16), dp(16), dp(16), dp(16))

        val bolha = TextView(this)
        bolha.text = "📱"
        bolha.textSize = 26f
        bolha.gravity = Gravity.CENTER
        bolha.background = arred(Atalhos.comAlfa(Atalhos.acento(this), 0x55), 40)
        bolha.layoutParams = LinearLayout.LayoutParams(dp(64), dp(64))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), 0, 0, 0)

        val nome = TextView(this)
        nome.text = nomeAparelho()
        nome.setTextColor(Color.WHITE)
        nome.textSize = 22f

        val det = TextView(this)
        det.text = "Sent  •  Android " + Build.VERSION.RELEASE + "  •  " + Build.MANUFACTURER.lowercase()
        det.setTextColor(Atalhos.suaveTema(this))
        det.textSize = 12f

        val padrao = launcherPadrao()
        val chip = TextView(this)
        chip.text = if (padrao) "✔ Launcher padrão" else "Definir como launcher padrão ›"
        chip.setTextColor(Atalhos.acento(this))
        chip.textSize = 12f
        chip.background = arred(Atalhos.comAlfa(Atalhos.acento(this), 0x33), 14)
        chip.setPadding(dp(12), dp(5), dp(12), dp(5))
        val lpChip = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lpChip.topMargin = dp(8)
        chip.layoutParams = lpChip
        if (!padrao) {
            chip.setOnClickListener { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
        }

        col.addView(nome)
        col.addView(det)
        col.addView(chip)
        c.addView(bolha)
        c.addView(col)
        Atalhos.aplicarFonte(c, tf)
    }

    private fun linha(e: Entrada): LinearLayout {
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

        val ic = TextView(this)
        ic.text = e.icone
        ic.textSize = 20f
        ic.setPadding(0, 0, dp(14), 0)

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

        val t = TextView(this)
        t.text = e.titulo
        t.setTextColor(Color.WHITE)
        t.textSize = 15f

        val s = TextView(this)
        s.text = e.sub
        s.setTextColor(Atalhos.suaveTema(this))
        s.textSize = 12f

        col.addView(t)
        col.addView(s)

        val seta = TextView(this)
        seta.text = "›"
        seta.setTextColor(Atalhos.suaveTema(this))
        seta.textSize = 22f

        l.addView(ic)
        l.addView(col)
        l.addView(seta)
        l.setOnClickListener { abrir(e.tela) }
        return l
    }

    private fun montarLista() {
        val l = lista ?: return
        l.removeAllViews()
        val f = filtro.trim()
        val grupos = entradas.map { it.grupo }.distinct()
        for (g in grupos) {
            val itens = entradas.filter {
                it.grupo == g && existe(it.tela) &&
                    (f.isEmpty() || it.titulo.contains(f, true) || it.sub.contains(f, true))
            }
            if (itens.isEmpty()) continue
            val rot = TextView(this)
            rot.text = g
            rot.setTextColor(Atalhos.acento(this))
            rot.textSize = 13f
            rot.setPadding(dp(4), dp(14), 0, dp(6))
            l.addView(rot)
            for (e in itens) l.addView(linha(e))
        }
        Atalhos.aplicarFonte(l, tf)
    }

    override fun onResume() {
        super.onResume()
        montarCabecalho()
        montarLista()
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
        titulo.text = "Central Sent"
        titulo.setTextColor(Color.WHITE)
        titulo.textSize = 22f

        topo.addView(voltar)
        topo.addView(titulo)
        col.addView(topo)

        val cab = LinearLayout(this)
        cab.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        cabecalho = cab
        col.addView(cab)

        val busca = EditText(this)
        busca.hint = "Localizar uma configuração"
        busca.setHintTextColor(Atalhos.suaveTema(this))
        busca.setTextColor(Color.WHITE)
        busca.textSize = 14f
        busca.setSingleLine(true)
        busca.background = arred(Atalhos.cartaoTema(this), 10)
        busca.setPadding(dp(16), 0, dp(16), 0)
        val lpBusca = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(44)
        )
        lpBusca.topMargin = dp(12)
        busca.layoutParams = lpBusca
        busca.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                filtro = s?.toString() ?: ""
                montarLista()
            }

            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}

            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        col.addView(busca)

        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        lista = l
        col.addView(l)

        setContentView(scroll)
    }
}
