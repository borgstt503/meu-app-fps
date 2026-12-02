package com.meuapp.fps

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

private class ItemDebloat(
    val pkg: String,
    val nome: String,
    val ativo: Boolean,
    val sugerido: Boolean
)

class DebloatActivity : Activity() {

    private var listaView: LinearLayout? = null
    private var botaoDes: TextView? = null
    private var itens: List<ItemDebloat> = emptyList()
    private var filtro = ""
    private val sel = HashSet<String>()
    private val tf by lazy { Atalhos.typeface(this) }

    private val sugeridos = setOf(
        "com.google.android.videos",
        "com.google.android.apps.youtube.music",
        "com.google.android.music",
        "com.google.android.apps.tachyon",
        "com.google.android.apps.docs",
        "com.google.android.apps.magazines",
        "com.google.android.apps.podcasts",
        "com.google.android.apps.books",
        "com.google.android.apps.subscriptions.red",
        "com.google.android.apps.wellbeing",
        "com.facebook.appmanager",
        "com.facebook.services",
        "com.facebook.system",
        "com.motorola.genie",
        "com.motorola.help"
    )

    private val criticos = listOf(
        "systemui", "settings", "packageinstaller", "permissioncontroller", "launcher",
        "dialer", "telecom", "telephony", "phone", "contacts", "messag", "mms",
        "bluetooth", "nfc", "wifi", "networkstack", "provider", "webview", "vending",
        "gms", "gsf", "frameworks", "shell", "keychain", "certinstaller", "location",
        "overlay", "emergency", "setupwizard", "inputmethod", "keyboard", "ims", "carrier"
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

    private fun extras(): Set<String> {
        val s = HashSet<String>()
        s.add(packageName)
        s.add("moe.shizuku.privileged.api")
        val ime = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        if (ime != null) s.add(ime.substringBefore("/"))
        val acc = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        if (acc != null) {
            for (item in acc.split(":")) {
                val pk = item.substringBefore("/")
                if (pk.isNotEmpty()) s.add(pk)
            }
        }
        val home = Intent(Intent.ACTION_MAIN)
        home.addCategory(Intent.CATEGORY_HOME)
        val res = packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        val ph = res?.activityInfo?.packageName
        if (ph != null) s.add(ph)
        return s
    }

    private fun protegido(p: String, extra: Set<String>): Boolean {
        if (extra.contains(p)) return true
        if (p == "android" || p.startsWith("android.")) return true
        for (c in criticos) {
            if (p.contains(c)) return true
        }
        return false
    }

    private fun carregar() {
        val pm = packageManager
        val extra = extras()
        val li = Intent(Intent.ACTION_MAIN)
        li.addCategory(Intent.CATEGORY_LAUNCHER)
        val comLauncher = pm.queryIntentActivities(li, 0).map { it.activityInfo.packageName }.toSet()
        val out = ArrayList<ItemDebloat>()
        for (ai in pm.getInstalledApplications(0)) {
            if ((ai.flags and ApplicationInfo.FLAG_SYSTEM) == 0) continue
            val p = ai.packageName
            if (protegido(p, extra)) continue
            val nome = pm.getApplicationLabel(ai).toString()
            val sug = sugeridos.contains(p)
            if (!ai.enabled) {
                out.add(ItemDebloat(p, nome, false, sug))
            } else if (sug || comLauncher.contains(p)) {
                out.add(ItemDebloat(p, nome, true, sug))
            }
        }
        itens = out.sortedWith(
            compareBy<ItemDebloat>({ !it.sugerido }, { it.nome.lowercase() })
        )
    }

    private fun atualizarBotao() {
        botaoDes?.text = "Desativar selecionados (" + sel.size + ")"
    }

    private fun secao(t: String): TextView {
        val v = TextView(this)
        v.text = t
        v.setTextColor(Atalhos.acento(this))
        v.textSize = 12f
        v.setPadding(dp(4), dp(14), 0, dp(6))
        return v
    }

    private fun linhaBase(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.HORIZONTAL
        l.gravity = Gravity.CENTER_VERTICAL
        l.background = arred(Atalhos.cartaoTema(this), 8)
        l.setPadding(dp(12), dp(8), dp(12), dp(8))
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.bottomMargin = dp(5)
        l.layoutParams = lp
        return l
    }

    private fun textos(e: ItemDebloat): LinearLayout {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

        val t = TextView(this)
        t.text = e.nome
        t.setTextColor(Color.WHITE)
        t.textSize = 14f

        val s = TextView(this)
        s.text = e.pkg
        s.setTextColor(Atalhos.suaveTema(this))
        s.textSize = 10f

        col.addView(t)
        col.addView(s)
        return col
    }

    private fun linhaMarcar(e: ItemDebloat): LinearLayout {
        val l = linhaBase()
        val cb = CheckBox(this)
        cb.buttonTintList = ColorStateList.valueOf(Atalhos.acento(this))
        cb.isChecked = sel.contains(e.pkg)
        cb.setOnCheckedChangeListener { _, marcado ->
            if (marcado) sel.add(e.pkg) else sel.remove(e.pkg)
            atualizarBotao()
        }
        l.addView(cb)
        l.addView(textos(e))
        l.setOnClickListener { cb.isChecked = !cb.isChecked }
        return l
    }

    private fun linhaReativar(e: ItemDebloat): LinearLayout {
        val l = linhaBase()
        l.addView(textos(e))
        val b = TextView(this)
        b.text = "Reativar"
        b.setTextColor(Color.BLACK)
        b.textSize = 12f
        b.gravity = Gravity.CENTER
        b.background = arred(Atalhos.acento(this), 8)
        b.setPadding(dp(12), dp(8), dp(12), dp(8))
        b.setOnClickListener { executar(listOf(e.pkg), false) }
        l.addView(b)
        return l
    }

    private fun montarLista() {
        val l = listaView ?: return
        l.removeAllViews()
        val f = filtro.trim()
        val vis = itens.filter {
            f.isEmpty() || it.nome.contains(f, true) || it.pkg.contains(f, true)
        }
        val off = vis.filter { !it.ativo }
        val sug = vis.filter { it.ativo && it.sugerido }
        val out = vis.filter { it.ativo && !it.sugerido }

        if (off.isNotEmpty()) {
            l.addView(secao("DESATIVADOS (" + off.size + ")"))
            for (e in off) l.addView(linhaReativar(e))
        }
        if (sug.isNotEmpty()) {
            l.addView(secao("SUGERIDOS PARA DESATIVAR (" + sug.size + ")"))
            for (e in sug) l.addView(linhaMarcar(e))
        }
        if (out.isNotEmpty()) {
            l.addView(secao("OUTROS APPS DO SISTEMA (" + out.size + ")"))
            for (e in out) l.addView(linhaMarcar(e))
        }
        if (off.isEmpty() && sug.isEmpty() && out.isEmpty()) {
            val v = TextView(this)
            v.text = "Nenhum app encontrado"
            v.setTextColor(Atalhos.suaveTema(this))
            v.setPadding(dp(4), dp(12), 0, 0)
            l.addView(v)
        }
        Atalhos.aplicarFonte(l, tf)
    }

    private fun executar(lista: List<String>, desativar: Boolean) {
        if (!Atalhos.shizukuOk()) {
            Atalhos.aviso(this, "Ligue o Shizuku e autorize o app")
            return
        }
        Atalhos.aviso(this, if (desativar) "Desativando..." else "Reativando...")
        Thread {
            val cmd = StringBuilder()
            for (p in lista) {
                if (desativar) {
                    cmd.append("pm disable-user --user 0 ").append(p)
                        .append("; am force-stop ").append(p).append("; ")
                } else {
                    cmd.append("pm enable ").append(p).append("; ")
                }
            }
            val saida = Atalhos.rodar("(" + cmd.toString() + ") 2>&1")
            val erro = saida.lines().firstOrNull {
                it.contains("Exception", true) || it.contains("Error", true) ||
                    it.contains("Unknown", true)
            }
            runOnUiThread {
                sel.clear()
                carregar()
                montarLista()
                atualizarBotao()
                if (erro != null) {
                    Atalhos.aviso(this, "Alguns apps não aceitaram: " + erro.take(100))
                } else {
                    Atalhos.aviso(this, if (desativar) "Apps desativados" else "Apps reativados")
                }
            }
        }.start()
    }

    private fun pedirDesativar() {
        if (sel.isEmpty()) {
            Atalhos.aviso(this, "Marque os apps primeiro")
            return
        }
        val lista = sel.toList()
        AlertDialog.Builder(this)
            .setTitle("Desativar " + lista.size + " apps?")
            .setMessage("Eles somem e param de rodar. Você pode reativar aqui a qualquer momento.")
            .setPositiveButton("Desativar") { _, _ -> executar(lista, true) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun reativarTodos() {
        val off = itens.filter { !it.ativo }.map { it.pkg }
        if (off.isEmpty()) {
            Atalhos.aviso(this, "Nenhum app desativado")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Reativar " + off.size + " apps?")
            .setMessage("Vale para todos os apps da seção Desativados.")
            .setPositiveButton("Reativar") { _, _ -> executar(off, false) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun botao(texto: String, principal: Boolean, acao: () -> Unit): TextView {
        val b = TextView(this)
        b.text = texto
        b.textSize = 14f
        b.gravity = Gravity.CENTER
        b.setTextColor(if (principal) Color.BLACK else Atalhos.claroTema(this))
        b.background = arred(if (principal) Atalhos.acento(this) else Atalhos.cartaoTema(this), 10)
        val lp = LinearLayout.LayoutParams(0, dp(46), 1f)
        lp.setMargins(dp(3), 0, dp(3), 0)
        b.layoutParams = lp
        b.setOnClickListener { acao() }
        return b
    }

    override fun onResume() {
        super.onResume()
        carregar()
        montarLista()
        atualizarBotao()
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
        titulo.text = "Apps e debloat"
        titulo.setTextColor(Color.WHITE)
        titulo.textSize = 22f

        topo.addView(voltar)
        topo.addView(titulo)
        col.addView(topo)

        val info = LinearLayout(this)
        info.orientation = LinearLayout.VERTICAL
        info.background = arred(Atalhos.cartaoTema(this), 10)
        info.setPadding(dp(16), dp(12), dp(16), dp(12))
        val ti = TextView(this)
        ti.text = "Desativa apps do sistema que você não usa, para liberar RAM e deixar o celular mais leve. " +
            "Nada é apagado: dá para reativar aqui. Apps essenciais (telefone, mensagens, " +
            "teclado, loja e serviços do Google) não aparecem na lista."
        ti.setTextColor(Atalhos.suaveTema(this))
        ti.textSize = 12f
        ti.setLineSpacing(0f, 1.25f)
        info.addView(ti)
        col.addView(info)

        val acoes = LinearLayout(this)
        acoes.orientation = LinearLayout.HORIZONTAL
        val lpAc = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lpAc.topMargin = dp(10)
        acoes.layoutParams = lpAc
        val bd = botao("Desativar selecionados (0)", true) { pedirDesativar() }
        botaoDes = bd
        acoes.addView(bd)
        acoes.addView(botao("Reativar todos", false) { reativarTodos() })
        col.addView(acoes)

        val busca = EditText(this)
        busca.hint = "Buscar app"
        busca.setHintTextColor(Atalhos.suaveTema(this))
        busca.setTextColor(Color.WHITE)
        busca.textSize = 14f
        busca.setSingleLine(true)
        busca.background = arred(Atalhos.cartaoTema(this), 10)
        busca.setPadding(dp(16), 0, dp(16), 0)
        val lpB = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44))
        lpB.topMargin = dp(10)
        busca.layoutParams = lpB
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
        listaView = l
        col.addView(l)

        setContentView(scroll)
    }
}
