package com.meuapp.fps

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import rikka.shizuku.Shizuku

private class Perm(
    val grupo: String,
    val titulo: String,
    val sub: String,
    val ok: Boolean,
    val rotulo: String,
    // roda pelo Shizuku, sem sair do app (em segundo plano)
    val auto: (() -> Unit)?,
    // plano B: abre a tela do Android
    val manual: (() -> Unit)?
)

class PermissoesActivity : Activity() {

    private var corpo: LinearLayout? = null
    private var ocupado = false
    private var configurarDepois = false

    private val fundoA = Color.parseColor("#14082A")
    private val fundoB = Color.parseColor("#2B1259")
    private val cartao = Color.parseColor("#2A1552")
    private val borda = Color.parseColor("#4B2C8F")
    private val violeta = Color.parseColor("#8B5CF6")
    private val violetaClaro = Color.parseColor("#C4B5FD")
    private val violetaForte = Color.parseColor("#7C3AED")
    private val verde = Color.parseColor("#34D399")
    private val ambar = Color.parseColor("#FBBF24")
    private val vermelho = Color.parseColor("#F87171")
    private val textoSuave = Color.parseColor("#B9A8E0")

    private val negrito = Typeface.create("sans-serif-medium", Typeface.BOLD)
    private val normal = Typeface.create("sans-serif", Typeface.NORMAL)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Atalhos.comEscala(newBase))
    }

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }

    private fun arred(cor: Int, raio: Int, contorno: Int = 0): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(cor)
        g.cornerRadius = dp(raio).toFloat()
        if (contorno != 0) g.setStroke(dp(1), contorno)
        return g
    }

    private fun texto(t: String, tam: Float, cor: Int, forte: Boolean): TextView {
        val v = TextView(this)
        v.text = t
        v.textSize = tam
        v.setTextColor(cor)
        v.typeface = if (forte) negrito else normal
        return v
    }

    private fun abrirConfig(i: Intent) {
        try {
            startActivity(i)
        } catch (e: Throwable) {
            Atalhos.aviso(this, "Não foi possível abrir")
        }
    }

    private fun sh(cmd: String) {
        Atalhos.rodar(cmd + " 2>&1")
    }

    private val ouvinteShizuku = Shizuku.OnRequestPermissionResultListener { _, resultado ->
        runOnUiThread {
            montar()
            if (resultado == PackageManager.PERMISSION_GRANTED && configurarDepois) {
                configurarDepois = false
                configurarTudo()
            }
        }
    }

    private fun pedirShizuku() {
        val rodando = try {
            Shizuku.pingBinder()
        } catch (e: Throwable) {
            false
        }
        if (rodando) {
            try {
                Shizuku.requestPermission(1)
            } catch (e: Throwable) {
            }
        } else {
            Atalhos.aviso(this, "Ligue o Shizuku e toque em Iniciar")
            Atalhos.abrirNormal(this, "moe.shizuku.privileged.api")
        }
    }

    private fun itens(): List<Perm> {
        val pk = packageName
        val l = ArrayList<Perm>()

        val rodando = try {
            Shizuku.pingBinder()
        } catch (e: Throwable) {
            false
        }
        val shOk = Atalhos.shizukuOk()
        l.add(
            Perm(
                "SHIZUKU",
                "Shizuku",
                if (shOk) "Rodando e autorizado ao Sent"
                else if (rodando) "Rodando. Falta autorizar o Sent"
                else "Desligado. Abra o Shizuku e toque em Iniciar",
                shOk,
                if (rodando) "Conceder" else "Abrir",
                null
            ) { pedirShizuku() }
        )

        l.add(
            Perm(
                "ESSENCIAIS",
                "Sobrepor a outros apps",
                "Janelas flutuantes, barra de tarefas, contador de FPS e cursor",
                Settings.canDrawOverlays(this),
                "Conceder",
                { sh("appops set $pk SYSTEM_ALERT_WINDOW allow") }
            ) {
                abrirConfig(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$pk")))
            }
        )

        val acc = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        val comp = ComponentName(this, TeclaService::class.java).flattenToString()
        l.add(
            Perm(
                "ESSENCIAIS",
                "Teclas e atalhos (Acessibilidade)",
                "Teclas F1 a F12, barra de tarefas, gesto da borda e barra das janelas",
                acc.contains("$pk/"),
                "Conceder",
                {
                    val atual = Settings.Secure.getString(
                        contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                    ) ?: ""
                    val novo = if (atual.isEmpty()) comp else "$atual:$comp"
                    sh("settings put secure enabled_accessibility_services '$novo'")
                    sh("settings put secure accessibility_enabled 1")
                }
            ) { abrirConfig(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        )

        l.add(
            Perm(
                "ESSENCIAIS",
                "Modificar configurações do sistema",
                "Brilho, rotação e ajustes de tela do desktop",
                try {
                    Settings.System.canWrite(this)
                } catch (e: Throwable) {
                    false
                },
                "Conceder",
                { sh("appops set $pk WRITE_SETTINGS allow") }
            ) {
                abrirConfig(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$pk")))
            }
        )

        val arquivos = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager() else true
        l.add(
            Perm(
                "ESSENCIAIS",
                "Acesso a todos os arquivos",
                "Gerenciador de arquivos, imagens de fundo, cursor e backups",
                arquivos,
                "Conceder",
                { sh("appops set $pk MANAGE_EXTERNAL_STORAGE allow") }
            ) {
                abrirConfig(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$pk"))
                )
            }
        )

        l.add(
            Perm(
                "ESSENCIAIS",
                "Instalar apps desconhecidos",
                "Instalar APKs pelo gerenciador de arquivos",
                try {
                    packageManager.canRequestPackageInstalls()
                } catch (e: Throwable) {
                    false
                },
                "Conceder",
                { sh("appops set $pk REQUEST_INSTALL_PACKAGES allow") }
            ) {
                abrirConfig(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$pk")))
            }
        )

        val livres = Settings.Global.getInt(contentResolver, "enable_freeform_support", 0) == 1
        l.add(
            Perm(
                "JANELAS",
                "Janelas flutuantes livres",
                "Abre apps reais em janela. Depois de ativar, reinicie o celular",
                livres,
                "Conceder",
                {
                    sh("settings put global enable_freeform_support 1")
                    sh("settings put global force_resizable_activities 1")
                },
                null
            )
        )

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        l.add(
            Perm(
                "OPCIONAIS",
                "Bateria sem restrição",
                "Evita que o Android feche o Sent em segundo plano",
                pm.isIgnoringBatteryOptimizations(pk),
                "Conceder",
                { sh("dumpsys deviceidle whitelist +$pk") },
                null
            )
        )

        val home = Intent(Intent.ACTION_MAIN)
        home.addCategory(Intent.CATEGORY_HOME)
        val rh = packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        l.add(
            Perm(
                "OPCIONAIS",
                "Launcher padrão",
                "O Sent como tela inicial do celular",
                rh?.activityInfo?.packageName == pk,
                "Conceder",
                { sh("cmd package set-home-activity $pk/.DesktopActivity") }
            ) { abrirConfig(Intent(Settings.ACTION_HOME_SETTINGS)) }
        )
        return l
    }

    private fun tocar(titulo: String) {
        if (ocupado) return
        val p = itens().firstOrNull { it.titulo == titulo } ?: return
        if (p.ok) return
        val auto = p.auto
        if (auto != null && Atalhos.shizukuOk()) {
            ocupado = true
            montar()
            Thread {
                try {
                    auto()
                } catch (e: Throwable) {
                }
                val ainda = itens().firstOrNull { it.titulo == titulo }
                runOnUiThread {
                    ocupado = false
                    montar()
                    if (ainda != null && !ainda.ok && p.manual != null) p.manual.invoke()
                    if (titulo == "Janelas flutuantes livres" && ainda?.ok == true) {
                        Atalhos.aviso(this, "Pronto. Reinicie o celular e ligue o Shizuku de novo.")
                    }
                }
            }.start()
        } else {
            val m = p.manual
            if (m != null) m() else Atalhos.aviso(this, "Ligue o Shizuku primeiro")
        }
    }

    private fun configurarTudo() {
        if (ocupado) return
        if (!Atalhos.shizukuOk()) {
            configurarDepois = true
            pedirShizuku()
            return
        }
        ocupado = true
        montar()
        Thread {
            for (p in itens()) {
                if (!p.ok) {
                    try {
                        p.auto?.invoke()
                    } catch (e: Throwable) {
                    }
                }
            }
            val depois = itens()
            val ok = depois.count { it.ok }
            runOnUiThread {
                ocupado = false
                montar()
                val faltam = depois.filter { !it.ok && it.titulo != "Janelas flutuantes livres" }
                Atalhos.aviso(
                    this,
                    if (faltam.isEmpty()) "Tudo pronto: $ok de ${depois.size} ativadas"
                    else "$ok de ${depois.size} ativadas. Toque nas que faltam"
                )
            }
        }.start()
    }

    private fun montar() {
        val c = corpo ?: return
        c.removeAllViews()
        val lista = itens()
        val oks = lista.count { it.ok }

        // cabeçalho
        val cab = LinearLayout(this)
        cab.orientation = LinearLayout.HORIZONTAL
        cab.gravity = Gravity.CENTER_VERTICAL
        cab.background = arred(Color.parseColor("#5B21B6"), 16)
        cab.setPadding(dp(16), dp(14), dp(16), dp(14))
        val escudo = texto("🛡", 22f, violetaClaro, false)
        escudo.setPadding(0, 0, dp(12), 0)
        val ver = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: Throwable) {
            ""
        }
        val tit = texto("Central de permissões  v$ver", 19f, Color.WHITE, true)
        tit.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        val fechar = texto("✕", 20f, violetaClaro, false)
        fechar.setPadding(dp(10), 0, dp(4), 0)
        fechar.setOnClickListener { finish() }
        cab.addView(escudo)
        cab.addView(tit)
        cab.addView(fechar)
        c.addView(cab)

        // botão grande
        val botao = texto(
            if (ocupado) "CONFIGURANDO..." else "CONFIGURAR TUDO AUTOMATICAMENTE",
            15f, Color.WHITE, true
        )
        botao.gravity = Gravity.CENTER
        val g = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(violetaForte, Color.parseColor("#A855F7"))
        )
        g.cornerRadius = dp(16).toFloat()
        botao.background = g
        botao.alpha = if (ocupado) 0.6f else 1f
        botao.setPadding(dp(16), dp(16), dp(16), dp(16))
        val blp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        blp.topMargin = dp(12)
        botao.layoutParams = blp
        botao.setOnClickListener { configurarTudo() }
        c.addView(botao)

        val resumo = texto(
            "$oks de ${lista.size} ativadas",
            13f,
            if (oks == lista.size) verde else textoSuave,
            true
        )
        resumo.setPadding(dp(4), dp(14), 0, dp(4))
        c.addView(resumo)

        val feitas = lista.count { it.ok }
        if (feitas == lista.size) {
            val t = texto("Tudo ativado ✓", 17f, verde, true)
            t.gravity = Gravity.CENTER
            t.setPadding(0, dp(24), 0, dp(16))
            c.addView(t)
            if (intent.getBooleanExtra("auto", false)) {
                c.postDelayed({ if (!isFinishing) finish() }, 1200)
            }
        }
        var grupoAtual = ""
        for (p in lista) {
            if (p.grupo != grupoAtual) {
                grupoAtual = p.grupo
                val gt = texto(grupoAtual, 11f, violeta, true)
                gt.letterSpacing = 0.08f
                gt.setPadding(dp(4), dp(12), 0, dp(6))
                c.addView(gt)
            }
            c.addView(linha(p))
        }
    }

    private fun linha(p: Perm): View {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.HORIZONTAL
        l.gravity = Gravity.CENTER_VERTICAL
        l.background = arred(cartao, 14, if (p.ok) Color.parseColor("#1F6F55") else borda)
        l.setPadding(dp(16), dp(14), dp(14), dp(14))
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.bottomMargin = dp(8)
        l.layoutParams = lp

        val corEstado = if (p.ok) verde else ambar
        val ponto = View(this)
        ponto.background = arred(corEstado, 6)
        val plp = LinearLayout.LayoutParams(dp(12), dp(12))
        plp.rightMargin = dp(14)
        ponto.layoutParams = plp

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        col.addView(texto(p.titulo, 15f, Color.WHITE, true))
        col.addView(texto(p.sub, 12f, textoSuave, false))
        col.addView(
            texto(
                if (p.ok) "Ativada"
                else if (p.titulo == "Shizuku") "Pendente: autorize o Sent no Shizuku"
                else "Pendente: o Shizuku concede com um toque",
                12f, if (p.ok) verde else ambar, true
            )
        )

        l.addView(ponto)
        l.addView(col)

        if (!p.ok) {
            val b = texto(p.rotulo, 13f, Color.WHITE, true)
            b.gravity = Gravity.CENTER
            b.background = arred(violetaForte, 12)
            b.setPadding(dp(16), dp(10), dp(16), dp(10))
            b.setOnClickListener {
                if (p.titulo == "Shizuku") pedirShizuku() else tocar(p.titulo)
            }
            l.addView(b)
        }
        return l
    }

    override fun onResume() {
        super.onResume()
        montar()
    }

    override fun onDestroy() {
        try {
            Shizuku.removeRequestPermissionResultListener(ouvinteShizuku)
        } catch (e: Throwable) {
        }
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.parseColor("#99000000")))

        val tela = android.widget.FrameLayout(this)
        tela.setOnClickListener { finish() }

        val scroll = ScrollView(this)
        scroll.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(fundoA, fundoB)
        ).also {
            it.cornerRadius = dp(24).toFloat()
            it.setStroke(dp(1), borda)
        }
        scroll.isClickable = true
        scroll.clipToOutline = true
        scroll.outlineProvider = android.view.ViewOutlineProvider.BACKGROUND

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(14), dp(14), dp(14), dp(18))
        scroll.addView(col)

        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        corpo = c
        col.addView(c)

        val dm = resources.displayMetrics
        val largura = minOf(dm.widthPixels - dp(32), dp(560))
        val altura = minOf(dm.heightPixels - dp(48), dp(620))
        val lp = android.widget.FrameLayout.LayoutParams(
            largura, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        )
        lp.height = android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
        tela.addView(scroll, lp)
        scroll.viewTreeObserver.addOnGlobalLayoutListener {
            if (scroll.height > altura) {
                val l2 = scroll.layoutParams
                l2.height = altura
                scroll.layoutParams = l2
            }
        }

        val scrollFinal = tela
        setContentView(scrollFinal)
        try {
            Shizuku.addRequestPermissionResultListener(ouvinteShizuku)
        } catch (e: Throwable) {
        }
    }
}
