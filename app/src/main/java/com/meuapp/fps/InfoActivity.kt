package com.meuapp.fps

import android.app.Activity
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Resources
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File

class InfoActivity : Activity() {

    private var corpo: LinearLayout? = null
    private var gpu = "carregando..."
    private var grupos: List<Pair<String, List<Pair<String, String>>>> = emptyList()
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

    private fun gb(b: Long): String {
        return "%.1f GB".format(b / 1073741824.0)
    }

    private fun freqMax(): String {
        var max = 0L
        for (i in 0 until Runtime.getRuntime().availableProcessors()) {
            try {
                val v = File("/sys/devices/system/cpu/cpu" + i + "/cpufreq/cpuinfo_max_freq")
                    .readText().trim().toLong()
                if (v > max) max = v
            } catch (e: Throwable) {
            }
        }
        return if (max > 0) (max / 1000).toString() + " MHz" else "não informado"
    }

    private fun modeloCpu(): String {
        try {
            for (ln in File("/proc/cpuinfo").readLines()) {
                if (ln.startsWith("Hardware")) return ln.substringAfter(":").trim()
            }
        } catch (e: Throwable) {
        }
        return ""
    }

    private fun saudeBateria(v: Int): String {
        return when (v) {
            2 -> "Boa"
            3 -> "Superaquecida"
            4 -> "Ruim"
            5 -> "Sobretensão"
            6 -> "Falha"
            7 -> "Fria"
            else -> "Desconhecida"
        }
    }

    private fun estadoBateria(v: Int): String {
        return when (v) {
            2 -> "Carregando"
            3 -> "Descarregando"
            4 -> "Não está carregando"
            5 -> "Cheia"
            else -> "Desconhecido"
        }
    }

    private fun coletar(): List<Pair<String, List<Pair<String, String>>>> {
        val nome = try {
            Settings.Global.getString(contentResolver, "device_name")
        } catch (e: Throwable) {
            null
        }
        val aparelho = listOf(
            Pair("Nome", if (nome.isNullOrBlank()) Build.MODEL else nome),
            Pair("Fabricante", Build.MANUFACTURER),
            Pair("Modelo", Build.MODEL),
            Pair("Código", Build.DEVICE),
            Pair("Android", Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")"),
            Pair("Patch de segurança", Build.VERSION.SECURITY_PATCH),
            Pair("Versão do sistema", Build.DISPLAY)
        )

        val soc = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else ""
        val cpuInfo = modeloCpu()
        val proc = ArrayList<Pair<String, String>>()
        proc.add(Pair("Plataforma", Build.HARDWARE + (if (soc.isNotEmpty()) "  (" + soc + ")" else "")))
        if (cpuInfo.isNotEmpty()) proc.add(Pair("Modelo (cpuinfo)", cpuInfo))
        proc.add(Pair("Placa", Build.BOARD))
        proc.add(Pair("Núcleos", Runtime.getRuntime().availableProcessors().toString()))
        proc.add(Pair("Frequência máxima", freqMax()))
        proc.add(Pair("Arquitetura", Build.SUPPORTED_ABIS.joinToString(", ")))
        proc.add(Pair("GPU", gpu))

        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val usada = mi.totalMem - mi.availMem
        val memoria = listOf(
            Pair("Total", gb(mi.totalMem)),
            Pair("Livre", gb(mi.availMem)),
            Pair("Em uso", gb(usada) + "  (" + (usada * 100 / mi.totalMem) + "%)")
        )

        val sf = StatFs(Environment.getDataDirectory().path)
        val tot = sf.blockSizeLong * sf.blockCountLong
        val liv = sf.blockSizeLong * sf.availableBlocksLong
        val armaz = listOf(
            Pair("Total", gb(tot)),
            Pair("Livre", gb(liv)),
            Pair("Usado", gb(tot - liv))
        )

        val dm = Resources.getSystem().displayMetrics
        val hz = try {
            "%.0f Hz".format(windowManager.defaultDisplay.refreshRate)
        } catch (e: Throwable) {
            "não informado"
        }
        val tela = listOf(
            Pair("Resolução atual", dm.widthPixels.toString() + " x " + dm.heightPixels.toString()),
            Pair("Densidade", dm.densityDpi.toString() + " dpi"),
            Pair("Taxa de atualização", hz)
        )

        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val bateria = listOf(
            Pair("Nível", (b?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0).toString() + "%"),
            Pair("Temperatura", ((b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0).toString() + " °C"),
            Pair("Tensão", ((b?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0) / 1000.0).toString() + " V"),
            Pair("Saúde", saudeBateria(b?.getIntExtra(BatteryManager.EXTRA_HEALTH, 0) ?: 0)),
            Pair("Estado", estadoBateria(b?.getIntExtra(BatteryManager.EXTRA_STATUS, 0) ?: 0))
        )

        val seg = SystemClock.elapsedRealtime() / 1000
        val sistema = listOf(
            Pair("Ligado há", (seg / 3600).toString() + " h " + ((seg % 3600) / 60) + " min"),
            Pair("Shizuku", if (Atalhos.shizukuOk()) "Pronto" else "Desligado ou sem autorização")
        )

        return listOf(
            Pair("APARELHO", aparelho),
            Pair("PROCESSADOR E GPU", proc),
            Pair("MEMÓRIA", memoria),
            Pair("ARMAZENAMENTO", armaz),
            Pair("TELA", tela),
            Pair("BATERIA", bateria),
            Pair("SISTEMA", sistema)
        )
    }

    private fun linha(k: String, v: String): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.HORIZONTAL
        l.setPadding(0, dp(5), 0, dp(5))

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

    private fun montar() {
        val c = corpo ?: return
        c.removeAllViews()
        grupos = coletar()
        for (g in grupos) {
            val rot = TextView(this)
            rot.text = g.first
            rot.setTextColor(Atalhos.acento(this))
            rot.textSize = 12f
            rot.setPadding(dp(4), dp(14), 0, dp(6))
            c.addView(rot)

            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.background = arred(Atalhos.cartaoTema(this), 10)
            card.setPadding(dp(16), dp(8), dp(16), dp(8))
            for (p in g.second) card.addView(linha(p.first, p.second))
            c.addView(card)
        }
        Atalhos.aplicarFonte(c, tf)
    }

    private fun copiar() {
        val sb = StringBuilder()
        for (g in grupos) {
            sb.append(g.first).append('\n')
            for (p in g.second) sb.append("  ").append(p.first).append(": ").append(p.second).append('\n')
            sb.append('\n')
        }
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Informações do dispositivo", sb.toString()))
        Atalhos.aviso(this, "Informações copiadas")
    }

    private fun buscarGpu() {
        if (!Atalhos.shizukuOk()) {
            gpu = "Ligue o Shizuku para ver"
            montar()
            return
        }
        Thread {
            val s = Atalhos.rodar("dumpsys SurfaceFlinger | grep -m1 GLES")
            val g = if (s.contains("GLES:")) s.substringAfter("GLES:").trim() else "não informada"
            runOnUiThread {
                gpu = g.take(80)
                montar()
            }
        }.start()
    }

    override fun onResume() {
        super.onResume()
        montar()
        buscarGpu()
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
        titulo.text = "Informações do dispositivo"
        titulo.setTextColor(Color.WHITE)
        titulo.textSize = 20f
        titulo.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

        val copia = TextView(this)
        copia.text = "Copiar tudo"
        copia.setTextColor(Color.BLACK)
        copia.textSize = 12f
        copia.gravity = Gravity.CENTER
        copia.background = arred(Atalhos.acento(this), 8)
        copia.setPadding(dp(12), dp(8), dp(12), dp(8))
        copia.setOnClickListener { copiar() }

        topo.addView(voltar)
        topo.addView(titulo)
        topo.addView(copia)
        col.addView(topo)

        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        corpo = c
        col.addView(c)

        setContentView(scroll)
    }
}
