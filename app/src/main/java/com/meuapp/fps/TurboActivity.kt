package com.meuapp.fps

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

object GameTurbo {

    private val chaves = listOf(
        "global window_animation_scale",
        "global transition_animation_scale",
        "global animator_duration_scale",
        "global zen_mode",
        "global heads_up_notifications_enabled",
        "global low_power",
        "global adaptive_battery_management_enabled",
        "global wifi_scan_always_enabled",
        "global ble_scan_always_enabled",
        "system peak_refresh_rate",
        "system min_refresh_rate"
    )

    private fun prefs(c: Context) = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)

    fun ativo(c: Context): Boolean {
        return prefs(c).getBoolean("turbo_ativo", false)
    }

    fun opcao(c: Context, k: String, padrao: Boolean = true): Boolean {
        return prefs(c).getBoolean("turbo_op_" + k, padrao)
    }

    fun definirOpcao(c: Context, k: String, v: Boolean) {
        prefs(c).edit().putBoolean("turbo_op_" + k, v).apply()
    }

    fun jogo(c: Context): String {
        val s = prefs(c).getString("turbo_jogo", "") ?: ""
        if (s.isNotEmpty() && Atalhos.instalado(c, s)) return s
        for (p in listOf("com.dts.freefireth", "com.dts.freefiremax")) {
            if (Atalhos.instalado(c, p)) return p
        }
        return ""
    }

    fun definirJogo(c: Context, p: String) {
        prefs(c).edit().putString("turbo_jogo", p).apply()
    }

    fun temperatura(c: Context): Double {
        val b = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return (b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
    }

    fun nivelBateria(c: Context): Int {
        val b = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return b?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
    }

    fun memoria(c: Context): String {
        return try {
            val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val m = ActivityManager.MemoryInfo()
            am.getMemoryInfo(m)
            "RAM livre: " + (m.availMem / (1024 * 1024)) + " MB de " + (m.totalMem / (1024 * 1024)) + " MB"
        } catch (e: Throwable) {
            "RAM: indisponível"
        }
    }

    fun protegidos(c: Context, jogo: String): Set<String> {
        val s = HashSet<String>(prefs(c).getStringSet("protegidos", emptySet()) ?: emptySet())
        s.add("com.dts.freefireth")
        s.add("com.dts.freefiremax")
        s.add("moe.shizuku.privileged.api")
        s.add(c.packageName)
        if (jogo.isNotEmpty()) s.add(jogo)
        val ime = Settings.Secure.getString(c.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        if (ime != null) s.add(ime.substringBefore("/"))
        val acc = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        if (acc != null) {
            for (item in acc.split(":")) {
                val pk = item.substringBefore("/")
                if (pk.isNotEmpty()) s.add(pk)
            }
        }
        val home = Intent(Intent.ACTION_MAIN)
        home.addCategory(Intent.CATEGORY_HOME)
        val res = c.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        val ph = res?.activityInfo?.packageName
        if (ph != null) s.add(ph)
        return s
    }

    private fun alvos(c: Context, jogo: String): List<String> {
        val prot = protegidos(c, jogo)
        val pm = c.packageManager
        return pm.getInstalledApplications(0)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
            .filter { !prot.contains(it.packageName) }
            .filter { !pm.getApplicationLabel(it).toString().contains("mouse", true) }
            .map { it.packageName }
    }

    fun ligar(c: Context, aoTerminar: (String) -> Unit) {
        if (!Atalhos.shizukuOk()) {
            aoTerminar("Ligue o Shizuku e autorize o app")
            return
        }
        Thread {
            val p = prefs(c)
            val jogo = jogo(c)
            if (!p.getBoolean("turbo_ativo", false)) {
                val e = p.edit()
                for (ch in chaves) {
                    e.putString(
                        "turbo_snap_" + ch.replace(' ', '_'),
                        Atalhos.rodar("settings get " + ch).trim()
                    )
                }
                e.apply()
            }

            val cmd = StringBuilder()
            if (opcao(c, "anim")) {
                cmd.append("settings put global window_animation_scale 0.0; ")
                cmd.append("settings put global transition_animation_scale 0.0; ")
                cmd.append("settings put global animator_duration_scale 0.0; ")
            }
            if (opcao(c, "dnd")) {
                cmd.append("settings put global zen_mode 1; ")
                cmd.append("settings put global heads_up_notifications_enabled 0; ")
            }
            if (opcao(c, "hz")) {
                cmd.append("settings put system peak_refresh_rate 60.0; ")
                cmd.append("settings put system min_refresh_rate 60.0; ")
            }
            if (opcao(c, "bateria")) {
                cmd.append("settings put global low_power 0; ")
                cmd.append("settings put global adaptive_battery_management_enabled 0; ")
            }
            if (opcao(c, "scan")) {
                cmd.append("settings put global wifi_scan_always_enabled 0; ")
                cmd.append("settings put global ble_scan_always_enabled 0; ")
            }
            if (cmd.isNotEmpty()) Atalhos.rodar(cmd.toString())

            var fechados = 0
            val fechar = opcao(c, "fechar")
            val bg = opcao(c, "bg")
            if (fechar || bg) {
                val lista = alvos(c, jogo)
                val ops = HashSet<String>(p.getStringSet("turbo_appops", emptySet()) ?: emptySet())
                val b = StringBuilder()
                for (pk in lista) {
                    if (bg) {
                        b.append("cmd appops set ").append(pk).append(" RUN_ANY_IN_BACKGROUND ignore; ")
                        ops.add(pk)
                    }
                    if (fechar) b.append("am force-stop ").append(pk).append("; ")
                }
                if (b.isNotEmpty()) Atalhos.rodar(b.toString())
                if (fechar) fechados = lista.size
                p.edit().putStringSet("turbo_appops", ops).apply()
            }

            if (opcao(c, "cache")) Atalhos.rodar("pm trim-caches 8G 2>&1")

            p.edit().putBoolean("turbo_ativo", true).apply()
            aoTerminar("Turbo ligado: " + fechados + " apps fechados, " + temperatura(c) + " °C")
        }.start()
    }

    fun restaurar(c: Context, aoTerminar: (String) -> Unit) {
        if (!Atalhos.shizukuOk()) {
            aoTerminar("Ligue o Shizuku e autorize o app")
            return
        }
        Thread {
            val p = prefs(c)
            val cmd = StringBuilder()
            for (ch in chaves) {
                val k = "turbo_snap_" + ch.replace(' ', '_')
                if (!p.contains(k)) continue
                val v = p.getString(k, "null") ?: "null"
                if (v == "null" || v.isEmpty() || v.startsWith("Erro")) {
                    cmd.append("settings delete ").append(ch).append("; ")
                } else {
                    cmd.append("settings put ").append(ch).append(' ').append(v).append("; ")
                }
            }
            val ops = p.getStringSet("turbo_appops", emptySet()) ?: emptySet()
            for (pk in ops) {
                cmd.append("cmd appops set ").append(pk).append(" RUN_ANY_IN_BACKGROUND default; ")
            }
            if (cmd.isNotEmpty()) Atalhos.rodar(cmd.toString())
            p.edit()
                .putStringSet("turbo_appops", HashSet<String>())
                .putBoolean("turbo_ativo", false)
                .apply()
            aoTerminar("Tudo restaurado")
        }.start()
    }
}

class TurboActivity : Activity() {

    private var conteudo: LinearLayout? = null
    private var statusTxt: TextView? = null
    private val h = Handler(Looper.getMainLooper())
    private val tf by lazy { Atalhos.typeface(this) }
    private val limitesCalor = intArrayOf(0, 40, 42, 45)

    private val atualizador = object : Runnable {
        override fun run() {
            statusTxt?.text = textoStatus()
            h.postDelayed(this, 3000)
        }
    }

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

    private fun iniciarServico() {
        try {
            startForegroundService(Intent(this, TurboService::class.java))
        } catch (e: Throwable) {
            Atalhos.aviso(this, "Não foi possível iniciar o Turbo automático")
        }
    }

    private fun pararServico() {
        try {
            stopService(Intent(this, TurboService::class.java))
        } catch (e: Throwable) {
        }
    }

    private fun textoStatus(): String {
        val j = GameTurbo.jogo(this)
        val nomeJogo = if (j.isEmpty()) "nenhum encontrado" else Atalhos.nomeDe(this, j)
        val t = GameTurbo.temperatura(this)
        val quente = if (t >= 42.0) "\n⚠ Celular quente. Faça uma pausa ou tire a capa." else ""
        val auto = if (GameTurbo.opcao(this, "auto", false)) "ligado" else "desligado"
        return "Turbo: " + (if (GameTurbo.ativo(this)) "LIGADO" else "desligado") +
            "\nTurbo automático: " + auto +
            "\nJogo: " + nomeJogo +
            "\n" + GameTurbo.memoria(this) +
            "\nTemperatura: " + t + " °C    Bateria: " + GameTurbo.nivelBateria(this) + "%" +
            quente
    }

    private fun pintarValor(v: TextView, ligado: Boolean) {
        v.text = if (ligado) "Ligado" else "Desligado"
        v.setTextColor(if (ligado) Atalhos.acento(this) else Atalhos.suaveTema(this))
    }

    private fun linhaBase(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.HORIZONTAL
        l.gravity = Gravity.CENTER_VERTICAL
        l.background = arred(Atalhos.cartaoTema(this), 8)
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
        t.textSize = 14f

        val s = TextView(this)
        s.text = sub
        s.setTextColor(Atalhos.suaveTema(this))
        s.textSize = 11f

        col.addView(t)
        col.addView(s)
        return col
    }

    private fun linhaOpcao(
        chave: String,
        titulo: String,
        sub: String,
        padrao: Boolean = true,
        aoMudar: ((Boolean) -> Unit)? = null
    ): LinearLayout {
        val l = linhaBase()
        val v = TextView(this)
        v.textSize = 13f
        v.setPadding(dp(10), 0, 0, 0)
        pintarValor(v, GameTurbo.opcao(this, chave, padrao))

        l.addView(colunaTexto(titulo, sub))
        l.addView(v)
        l.setOnClickListener {
            val novo = !GameTurbo.opcao(this, chave, padrao)
            GameTurbo.definirOpcao(this, chave, novo)
            pintarValor(v, novo)
            if (aoMudar != null) aoMudar(novo)
        }
        return l
    }

    private fun linhaCalor(): LinearLayout {
        val l = linhaBase()
        val atual = Atalhos.getI(this, "turbo_calor", 42)
        l.addView(
            colunaTexto(
                "Aviso de calor",
                if (atual <= 0) "Desligado" else "Avisa a partir de " + atual + " °C"
            )
        )
        val seta = TextView(this)
        seta.text = "›"
        seta.setTextColor(Atalhos.suaveTema(this))
        seta.textSize = 22f
        l.addView(seta)
        l.setOnClickListener {
            val nomes = listOf("Desligado", "40 °C", "42 °C", "45 °C")
            AlertDialog.Builder(this)
                .setTitle("Aviso de calor")
                .setItems(nomes.toTypedArray()) { _, k ->
                    Atalhos.setI(this, "turbo_calor", limitesCalor[k])
                    montar()
                }
                .show()
        }
        return l
    }

    private fun linhaJogo(): LinearLayout {
        val l = linhaBase()
        val j = GameTurbo.jogo(this)
        val t = TextView(this)
        t.text = "Jogo do Turbo: " + (if (j.isEmpty()) "escolher" else Atalhos.nomeDe(this, j))
        t.setTextColor(Color.WHITE)
        t.textSize = 14f
        t.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

        val seta = TextView(this)
        seta.text = "›"
        seta.setTextColor(Atalhos.suaveTema(this))
        seta.textSize = 22f

        l.addView(t)
        l.addView(seta)
        l.setOnClickListener { escolherJogo() }
        return l
    }

    private fun escolherJogo() {
        val i = Intent(Intent.ACTION_MAIN)
        i.addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(i, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }
        val nomes = apps.map { it.loadLabel(packageManager).toString() }
        AlertDialog.Builder(this)
            .setTitle("Jogo do Turbo")
            .setItems(nomes.toTypedArray()) { _, k ->
                GameTurbo.definirJogo(this, apps[k].activityInfo.packageName)
                montar()
            }
            .show()
    }

    private fun acaoPrincipal() {
        if (GameTurbo.ativo(this)) {
            Atalhos.aviso(this, "Restaurando...")
            GameTurbo.restaurar(this) { msg ->
                runOnUiThread {
                    Atalhos.aviso(this, msg)
                    montar()
                }
            }
        } else {
            Atalhos.aviso(this, "Ligando o Turbo...")
            GameTurbo.ligar(this) { msg ->
                runOnUiThread {
                    Atalhos.aviso(this, msg)
                    montar()
                    if (GameTurbo.ativo(this) && GameTurbo.opcao(this, "abrir")) {
                        val j = GameTurbo.jogo(this)
                        if (j.isNotEmpty()) Atalhos.abrirNormal(this, j)
                    }
                }
            }
        }
    }

    private fun botaoGrande(): TextView {
        val ativo = GameTurbo.ativo(this)
        val b = TextView(this)
        b.text = if (ativo) "DESLIGAR TURBO E RESTAURAR" else "LIGAR TURBO"
        b.textSize = 16f
        b.gravity = Gravity.CENTER
        b.setTextColor(Color.BLACK)
        b.background = arred(if (ativo) Color.parseColor("#FF6B6B") else Atalhos.acento(this), 12)
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(56)
        )
        lp.topMargin = dp(4)
        lp.bottomMargin = dp(8)
        b.layoutParams = lp
        b.setOnClickListener { acaoPrincipal() }
        return b
    }

    private fun montar() {
        val c = conteudo ?: return
        c.removeAllViews()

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
        titulo.text = "Game Turbo"
        titulo.setTextColor(Color.WHITE)
        titulo.textSize = 22f

        topo.addView(voltar)
        topo.addView(titulo)
        c.addView(topo)

        val cs = cartao()
        val st = TextView(this)
        st.setTextColor(Color.WHITE)
        st.textSize = 13f
        st.setLineSpacing(0f, 1.3f)
        st.text = textoStatus()
        statusTxt = st
        cs.addView(st)
        c.addView(cs)

        c.addView(botaoGrande())
        c.addView(linhaJogo())

        c.addView(rotulo("AUTOMÁTICO"))
        c.addView(
            linhaOpcao(
                "auto", "Turbo automático",
                "Liga sozinho ao abrir o jogo e desliga ao sair", false
            ) { ligado ->
                if (ligado) iniciarServico() else pararServico()
                statusTxt?.text = textoStatus()
            }
        )
        c.addView(linhaOpcao("auto_fps", "Mostrar FPS ao jogar", "Só no modo automático"))
        c.addView(linhaCalor())

        c.addView(rotulo("O QUE O TURBO FAZ"))
        c.addView(linhaOpcao("fechar", "Fechar apps em segundo plano", "Libera RAM e CPU"))
        c.addView(linhaOpcao("bg", "Impedir que voltem a rodar", "Eles ficam parados até você desligar o Turbo"))
        c.addView(linhaOpcao("dnd", "Sem notificações", "Não Perturbe e nada aparece por cima do jogo"))
        c.addView(linhaOpcao("anim", "Tirar as animações", "Menos trabalho para a tela"))
        c.addView(linhaOpcao("hz", "Travar em 60 Hz", "Esquenta menos (o sistema pode ignorar)"))
        c.addView(linhaOpcao("bateria", "Desligar economia de bateria", "A economia reduz o desempenho"))
        c.addView(linhaOpcao("scan", "Parar buscas de Wi-Fi e Bluetooth", "Menos coisas rodando por trás"))
        c.addView(linhaOpcao("cache", "Limpar cache dos apps", "Libera espaço e memória"))
        c.addView(linhaOpcao("abrir", "Abrir o jogo ao ligar", "Só no botão manual"))

        val info = cartao()
        val it = TextView(this)
        it.text = "Sem root o Android não deixa mexer no clock do processador nem da GPU, " +
            "e os gráficos do jogo (sombra, textura) só mudam nas configurações dele. " +
            "O Turbo libera RAM e CPU e corta o que causa travada. " +
            "Seus apps de mouse (GG Mouse Pro, Panda), o teclado e o Shizuku nunca são fechados. " +
            "Para proteger outro app, marque em Configurações, Jogo, Apps protegidos."
        it.setTextColor(Atalhos.suaveTema(this))
        it.textSize = 12f
        it.setLineSpacing(0f, 1.25f)
        info.addView(it)
        c.addView(rotulo("IMPORTANTE"))
        c.addView(info)

        Atalhos.aplicarFonte(c, tf)
    }

    override fun onResume() {
        super.onResume()
        montar()
        h.post(atualizador)
        if (GameTurbo.opcao(this, "auto", false) && !TurboService.rodando) iniciarServico()
    }

    override fun onPause() {
        super.onPause()
        h.removeCallbacks(atualizador)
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
        conteudo = col

        setContentView(scroll)
    }
}
