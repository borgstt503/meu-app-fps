package com.meuapp.fps

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import rikka.shizuku.Shizuku

private class Perm(
    val titulo: String,
    val sub: String,
    val ok: Boolean,
    val rotulo: String,
    val acao: (() -> Unit)?
)

class PermissoesActivity : Activity() {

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

    private fun abrirConfig(i: Intent) {
        try {
            startActivity(i)
        } catch (e: Throwable) {
            Atalhos.aviso(this, "Não foi possível abrir")
        }
    }

    private fun itens(): List<Perm> {
        val l = ArrayList<Perm>()

        val rodando = try {
            Shizuku.pingBinder()
        } catch (e: Throwable) {
            false
        }
        val shOk = Atalhos.shizukuOk()
        l.add(
            Perm(
                "Shizuku",
                if (shOk) "Rodando e autorizado"
                else if (rodando) "Rodando, falta autorizar o Sent"
                else "Desligado. Abra o Shizuku e toque em Iniciar",
                shOk,
                if (rodando) "Autorizar" else "Abrir Shizuku"
            ) {
                if (rodando) {
                    try {
                        Shizuku.requestPermission(1)
                    } catch (e: Throwable) {
                    }
                } else {
                    Atalhos.abrirNormal(this, "moe.shizuku.privileged.api")
                }
            }
        )

        l.add(
            Perm(
                "Exibir sobre outros apps",
                "Necessário para barras, janelas e FPS por cima dos apps",
                Settings.canDrawOverlays(this),
                "Permitir"
            ) {
                abrirConfig(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName))
                )
            }
        )

        val acc = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        l.add(
            Perm(
                "Serviço Sent atalhos (Acessibilidade)",
                "Teclas F1 a F12, barra de tarefas e gesto da borda",
                acc.contains(packageName + "/"),
                "Ativar"
            ) { abrirConfig(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        )

        val home = Intent(Intent.ACTION_MAIN)
        home.addCategory(Intent.CATEGORY_HOME)
        val rh = packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        l.add(
            Perm(
                "Launcher padrão",
                "O Sent como tela inicial do celular",
                rh?.activityInfo?.packageName == packageName,
                "Definir"
            ) { abrirConfig(Intent(Settings.ACTION_HOME_SETTINGS)) }
        )

        val arquivos = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager() else true
        l.add(
            Perm(
                "Acesso a todos os arquivos",
                "Gerenciador de arquivos e imagens do Sent",
                arquivos,
                "Permitir"
            ) {
                abrirConfig(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + packageName)
                    )
                )
            }
        )

        val livres = Settings.Global.getInt(contentResolver, "enable_freeform_support", 0) == 1
        l.add(
            Perm(
                "Janelas livres",
                "Abrir apps reais em janela. Depois de ativar, reinicie o celular",
                livres,
                "Ativar"
            ) {
                if (Atalhos.shizukuOk()) {
                    Thread {
                        Atalhos.rodar(
                            "settings put global enable_freeform_support 1; " +
                                "settings put global force_resizable_activities 1"
                        )
                        runOnUiThread {
                            Atalhos.aviso(this, "Pronto. Reinicie o celular e ligue o Shizuku de novo.")
                            montar()
                        }
                    }.start()
                } else {
                    Atalhos.aviso(this, "Ligue o Shizuku primeiro")
                }
            }
        )

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        l.add(
            Perm(
                "Bateria sem restrição",
                "Evita que o Android feche o Sent em segundo plano",
                pm.isIgnoringBatteryOptimizations(packageName),
                "Liberar"
            ) {
                if (Atalhos.shizukuOk()) {
                    Thread {
                        Atalhos.rodar("dumpsys deviceidle whitelist +" + packageName)
                        runOnUiThread { montar() }
                    }.start()
                } else {
                    Atalhos.aviso(this, "Ligue o Shizuku primeiro")
                }
            }
        )
        return l
    }

    private fun montar() {
        val c = corpo ?: return
        c.removeAllViews()
        val lista = itens()
        val oks = lista.count { it.ok }

        val resumo = TextView(this)
        resumo.text = oks.toString() + " de " + lista.size + " permissões em ordem"
        resumo.setTextColor(if (oks == lista.size) Atalhos.acento(this) else Color.WHITE)
        resumo.textSize = 15f
        resumo.setPadding(dp(4), 0, 0, dp(10))
        c.addView(resumo)

        for (p in lista) {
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

            val marca = TextView(this)
            marca.text = if (p.ok) "✓" else "✗"
            marca.setTextColor(if (p.ok) Color.parseColor("#69F0AE") else Color.parseColor("#FF6B6B"))
            marca.textSize = 20f
            marca.setPadding(0, 0, dp(14), 0)

            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

            val t = TextView(this)
            t.text = p.titulo
            t.setTextColor(Color.WHITE)
            t.textSize = 14f

            val s = TextView(this)
            s.text = p.sub
            s.setTextColor(Atalhos.suaveTema(this))
            s.textSize = 11f

            col.addView(t)
            col.addView(s)
            l.addView(marca)
            l.addView(col)

            val acao = p.acao
            if (!p.ok && acao != null) {
                val b = TextView(this)
                b.text = p.rotulo
                b.setTextColor(Color.BLACK)
                b.textSize = 12f
                b.gravity = Gravity.CENTER
                b.background = arred(Atalhos.acento(this), 8)
                b.setPadding(dp(12), dp(8), dp(12), dp(8))
                b.setOnClickListener { acao() }
                l.addView(b)
            }
            c.addView(l)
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
        titulo.text = "Permissões"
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
