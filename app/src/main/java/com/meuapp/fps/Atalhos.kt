package com.meuapp.fps

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.PointerIcon
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku
import java.io.File

private class FundoDrawable(
    private val bmp: Bitmap,
    private val zoom: Float,
    private val ox: Float,
    private val oy: Float
) : Drawable() {

    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    override fun draw(c: Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val s = maxOf(w / bmp.width, h / bmp.height) * zoom
        val dw = bmp.width * s
        val dh = bmp.height * s
        val l = b.left + (w - dw) / 2f + ox * w
        val t = b.top + (h - dh) / 2f + oy * h
        c.save()
        c.clipRect(b)
        c.drawColor(Color.BLACK)
        c.drawBitmap(bmp, null, RectF(l, t, l + dw, t + dh), p)
        c.restore()
    }

    override fun setAlpha(alpha: Int) {
        p.alpha = alpha
    }

    override fun setColorFilter(cf: ColorFilter?) {
        p.colorFilter = cf
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int {
        return PixelFormat.OPAQUE
    }
}

object Atalhos {

    val sites = mapOf(
        "com.google.android.youtube" to Pair("YouTube", "https://www.youtube.com"),
        "com.google.android.googlequicksearchbox" to Pair("Google", "https://www.google.com"),
        "com.android.chrome" to Pair("Chrome", "https://www.google.com"),
        "com.zhiliaoapp.musically" to Pair("TikTok", "https://www.tiktok.com")
    )

    private val operas = listOf(
        "com.opera.browser",
        "com.opera.mini.native",
        "com.opera.browser.beta",
        "com.opera.gx"
    )

    val tamanhos = floatArrayOf(0.4f, 0.6f, 0.8f, 0.95f)
    val nomesTamanho = listOf("Pequena", "Média", "Grande", "Quase cheia")
    val zooms = intArrayOf(100, 125, 150, 200)
    val nomesZoom = listOf("100%", "125%", "150%", "200%")

    val fontes = listOf(
        Pair("sans-serif", "Padrão"),
        Pair("sans-serif-light", "Leve"),
        Pair("sans-serif-thin", "Fina"),
        Pair("sans-serif-medium", "Média"),
        Pair("sans-serif-black", "Negrito forte"),
        Pair("sans-serif-condensed", "Condensada"),
        Pair("sans-serif-smallcaps", "Versalete"),
        Pair("serif", "Serifada"),
        Pair("monospace", "Monoespaçada"),
        Pair("serif-monospace", "Serifada mono"),
        Pair("casual", "Casual"),
        Pair("cursive", "Cursiva"),
        Pair("custom", "Minha fonte (importada)")
    )

    val cursores = listOf(
        "Seta Windows (branca)",
        "Seta preta",
        "Cruz",
        "Ponto",
        "Imagem da galeria"
    )

    val escalas = floatArrayOf(0.4f, 0.5f, 0.6f, 0.7f, 0.8f, 0.9f, 1.0f, 1.15f, 1.3f)
    val nomesEscala = listOf("40%", "50%", "60%", "70%", "80%", "90%", "100%", "115%", "130%")

    val nomesTema = listOf("Roxo", "Azul", "Verde", "Vermelho", "Laranja", "Rosa", "Ciano", "Cinza", "Personalizada (paleta)")
    private val acentos = listOf("#B388FF", "#64B5F6", "#69F0AE", "#FF6B6B", "#FFAB40", "#FF80AB", "#4DD0E1", "#B0BEC5")
    private val fundosTema = listOf("#150E26", "#0D1726", "#0D2018", "#260E0E", "#26180D", "#260E1A", "#0D2326", "#1A1A1A")
    private val cartoesTema = listOf("#2A1F47", "#1C2D4A", "#1B3A2B", "#4A1F1F", "#4A331F", "#4A1F35", "#1F434A", "#2E2E2E")
    private val bordasTema = listOf("#4A2F7A", "#2F5A8A", "#2F7A55", "#7A2F2F", "#7A5A2F", "#7A2F58", "#2F7A83", "#505050")
    private val suavesTema = listOf("#B7A5D6", "#A5C0D6", "#A5D6BA", "#D6A5A5", "#D6BFA5", "#D6A5BE", "#A5D3D6", "#B8B8B8")
    private val clarosTema = listOf("#E4D4FF", "#D4E8FF", "#D4FFE6", "#FFD4D4", "#FFE8D4", "#FFD4E8", "#D4F8FF", "#EEEEEE")

    var cursorImg: Bitmap? = null

    private var fundoCache: Bitmap? = null
    private var fundoMod = 0L

    private fun prefs(c: Context) = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)

    fun getI(c: Context, k: String, padrao: Int): Int {
        return prefs(c).getInt(k, padrao)
    }

    fun setI(c: Context, k: String, v: Int) {
        prefs(c).edit().putInt(k, v).apply()
    }

    fun getB(c: Context, k: String, padrao: Boolean): Boolean {
        return prefs(c).getBoolean(k, padrao)
    }

    fun setB(c: Context, k: String, v: Boolean) {
        prefs(c).edit().putBoolean(k, v).apply()
    }

    fun getF(c: Context, k: String, padrao: Float): Float {
        return prefs(c).getFloat(k, padrao)
    }

    fun setF(c: Context, k: String, v: Float) {
        prefs(c).edit().putFloat(k, v).apply()
    }

    fun assinatura(c: Context): String {
        val p = prefs(c)
        return listOf(
            p.getInt("tema", 0), p.getInt("tema_cor", 0), p.getInt("fonte", 0), p.getInt("escala2", 6),
            p.getInt("cursor", 0), p.getInt("jan_tam", 1),
            p.getFloat("fundo_zoom", 1f), p.getFloat("fundo_ox", 0f), p.getFloat("fundo_oy", 0f),
            File(c.filesDir, "fundo.img").lastModified(),
            File(c.filesDir, "cursor.img").lastModified(),
            File(c.filesDir, "fonte_custom.ttf").lastModified()
        ).joinToString("|")
    }

    // cores do tema personalizado, calculadas a partir de uma cor escolhida na paleta
    fun derivar(base: Int, tipo: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(base, hsv)
        val h = hsv[0]
        val sat = hsv[1]
        val v = hsv[2]
        return when (tipo) {
            0 -> Color.HSVToColor(floatArrayOf(h, sat, Math.max(v, 0.6f)))
            1 -> Color.HSVToColor(floatArrayOf(h, Math.min(sat, 0.75f) * 0.7f, 0.15f))
            2 -> Color.HSVToColor(floatArrayOf(h, Math.min(sat, 0.75f) * 0.6f, 0.29f))
            3 -> Color.HSVToColor(floatArrayOf(h, Math.min(sat, 0.75f) * 0.6f, 0.48f))
            4 -> Color.HSVToColor(floatArrayOf(h, Math.min(sat, 0.5f) * 0.3f, 0.84f))
            else -> Color.HSVToColor(floatArrayOf(h, Math.min(sat, 0.5f) * 0.18f, 1f))
        }
    }

    private fun tom(c: Context, lista: List<String>, tipo: Int): Int {
        val i = indiceTema(c)
        if (i < lista.size) return Color.parseColor(lista[i])
        return derivar(getI(c, "tema_cor", Color.parseColor("#B388FF")), tipo)
    }

    fun indiceTema(c: Context): Int {
        return getI(c, "tema", 0).coerceIn(0, nomesTema.size - 1)
    }

    fun acento(c: Context): Int {
        return tom(c, acentos, 0)
    }

    fun fundoTema(c: Context): Int {
        return tom(c, fundosTema, 1)
    }

    fun cartaoTema(c: Context): Int {
        return tom(c, cartoesTema, 2)
    }

    fun bordaTema(c: Context): Int {
        return tom(c, bordasTema, 3)
    }

    fun suaveTema(c: Context): Int {
        return tom(c, suavesTema, 4)
    }

    fun claroTema(c: Context): Int {
        return tom(c, clarosTema, 5)
    }

    fun comAlfa(cor: Int, a: Int): Int {
        return Color.argb(a, Color.red(cor), Color.green(cor), Color.blue(cor))
    }

    fun indiceTamanho(c: Context): Int {
        return getI(c, "jan_tam", 1).coerceIn(0, tamanhos.size - 1)
    }

    fun indiceZoom(c: Context): Int {
        return getI(c, "jan_zoom", 0).coerceIn(0, zooms.size - 1)
    }

    fun indiceFonte(c: Context): Int {
        return getI(c, "fonte", 0).coerceIn(0, fontes.size - 1)
    }

    fun indiceCursor(c: Context): Int {
        val i = getI(c, "cursor", 0).coerceIn(0, cursores.size - 1)
        if (i == 4 && cursorImg == null) carregarCursorImg(c)
        return i
    }

    fun indiceEscala(c: Context): Int {
        return getI(c, "escala2", 6).coerceIn(0, escalas.size - 1)
    }

    fun definirEscala(c: Context, i: Int) {
        setI(c, "escala2", i)
    }

    fun bloqueio(c: Context): Boolean {
        return getB(c, "bloq", true)
    }

    fun modoApp(c: Context): Boolean {
        return getB(c, "modo_app", true)
    }

    fun comEscala(base: Context): Context {
        val e = escalas[indiceEscala(base)]
        if (e == 1.0f) return base
        val cfg = Configuration(base.resources.configuration)
        cfg.densityDpi = (cfg.densityDpi * e).toInt()
        return base.createConfigurationContext(cfg)
    }

    private var tfCustom: Typeface? = null
    private var tfCustomMarca = 0L

    fun arquivoFonte(c: Context): File {
        return File(c.filesDir, "fonte_custom.ttf")
    }

    fun typefaceCustom(c: Context): Typeface? {
        val f = arquivoFonte(c)
        if (!f.exists()) return null
        if (tfCustom != null && tfCustomMarca == f.lastModified()) return tfCustom
        return try {
            val t = Typeface.createFromFile(f)
            tfCustom = t
            tfCustomMarca = f.lastModified()
            t
        } catch (e: Throwable) {
            null
        }
    }

    fun typeface(c: Context): Typeface {
        val i = indiceFonte(c)
        if (i == fontes.size - 1) {
            return typefaceCustom(c) ?: Typeface.create("sans-serif", Typeface.NORMAL)
        }
        return Typeface.create(fontes[i].first, Typeface.NORMAL)
    }

    fun aplicarFonte(v: View, tf: Typeface) {
        if (v is TextView) v.typeface = tf
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) aplicarFonte(v.getChildAt(i), tf)
        }
    }

    fun escolher(a: Activity, titulo: String, opcoes: List<String>, aoEscolher: (Int) -> Unit) {
        if (titulo == "Fonte") {
            a.startActivity(Intent(a, FonteActivity::class.java))
            return
        }
        AlertDialog.Builder(a)
            .setTitle(titulo)
            .setItems(opcoes.toTypedArray()) { _, i ->
                if (titulo == "Cursor" && i == 4) {
                    a.startActivity(Intent(a, CursorActivity::class.java))
                } else if (titulo == "Cor do tema" && i == 8) {
                    PaletaCor.mostrar(a)
                } else {
                    aoEscolher(i)
                }
            }
            .show()
    }

    fun hotspot(estilo: Int, t: Float): Pair<Float, Float> {
        return if (estilo == 4) {
            Pair(0f, 0f)
        } else if (estilo <= 1) {
            Pair(t * 0.10f, t * 0.05f)
        } else {
            Pair(t / 2f, t / 2f)
        }
    }

    fun carregarCursorImg(c: Context) {
        val f = File(c.filesDir, "cursor.img")
        if (!f.exists()) {
            cursorImg = null
            return
        }
        try {
            val o = BitmapFactory.Options()
            o.inJustDecodeBounds = true
            BitmapFactory.decodeFile(f.path, o)
            var s = 1
            while (o.outWidth / s > 256 || o.outHeight / s > 256) s *= 2
            val o2 = BitmapFactory.Options()
            o2.inSampleSize = s
            cursorImg = BitmapFactory.decodeFile(f.path, o2)
        } catch (e: Throwable) {
            cursorImg = null
        }
    }

    fun salvarCursor(c: Context, uri: Uri): Boolean {
        return try {
            val f = File(c.filesDir, "cursor.img")
            c.contentResolver.openInputStream(uri)?.use { entrada ->
                f.outputStream().use { saida ->
                    entrada.copyTo(saida)
                }
            }
            cursorImg = null
            val o = BitmapFactory.Options()
            o.inJustDecodeBounds = true
            BitmapFactory.decodeFile(f.path, o)
            o.outWidth > 0 && o.outHeight > 0
        } catch (e: Throwable) {
            false
        }
    }

    fun desenharCursor(cv: Canvas, estilo: Int, t: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.strokeJoin = Paint.Join.ROUND
        p.strokeCap = Paint.Cap.ROUND
        if (estilo == 4) {
            val bmp = cursorImg
            if (bmp != null) {
                val s = t / maxOf(bmp.width, bmp.height).toFloat()
                p.isFilterBitmap = true
                cv.drawBitmap(bmp, null, RectF(0f, 0f, bmp.width * s, bmp.height * s), p)
            } else {
                desenharCursor(cv, 0, t)
            }
            return
        }
        if (estilo <= 1) {
            val path = Path()
            path.moveTo(t * 0.10f, t * 0.05f)
            path.lineTo(t * 0.10f, t * 0.80f)
            path.lineTo(t * 0.28f, t * 0.64f)
            path.lineTo(t * 0.40f, t * 0.92f)
            path.lineTo(t * 0.52f, t * 0.87f)
            path.lineTo(t * 0.41f, t * 0.60f)
            path.lineTo(t * 0.66f, t * 0.60f)
            path.close()
            p.style = Paint.Style.FILL
            p.color = if (estilo == 0) Color.WHITE else Color.BLACK
            cv.drawPath(path, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = t * 0.07f
            p.color = if (estilo == 0) Color.BLACK else Color.WHITE
            cv.drawPath(path, p)
        } else if (estilo == 2) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = t * 0.16f
            p.color = Color.BLACK
            cv.drawLine(t * 0.5f, t * 0.12f, t * 0.5f, t * 0.88f, p)
            cv.drawLine(t * 0.12f, t * 0.5f, t * 0.88f, t * 0.5f, p)
            p.strokeWidth = t * 0.08f
            p.color = Color.WHITE
            cv.drawLine(t * 0.5f, t * 0.12f, t * 0.5f, t * 0.88f, p)
            cv.drawLine(t * 0.12f, t * 0.5f, t * 0.88f, t * 0.5f, p)
        } else {
            p.style = Paint.Style.FILL
            p.color = Color.BLACK
            cv.drawCircle(t / 2f, t / 2f, t * 0.28f, p)
            p.color = Color.WHITE
            cv.drawCircle(t / 2f, t / 2f, t * 0.20f, p)
        }
    }

    fun pointerIcon(c: Context): PointerIcon {
        val t = (28 * c.resources.displayMetrics.density).toInt()
        val bmp = Bitmap.createBitmap(t, t, Bitmap.Config.ARGB_8888)
        val est = indiceCursor(c)
        desenharCursor(Canvas(bmp), est, t.toFloat())
        val h = hotspot(est, t.toFloat())
        return PointerIcon.create(bmp, h.first, h.second)
    }

    fun aplicarPonteiro(v: View) {
        v.pointerIcon = pointerIcon(v.context)
    }

    fun fundoPadrao(): Drawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.parseColor("#1B1B2F"), Color.parseColor("#7A1F3D"))
        )
    }

    private fun carregarFundo(c: Context): Bitmap? {
        val f = File(c.filesDir, "fundo.img")
        if (!f.exists()) return null
        if (fundoCache != null && fundoMod == f.lastModified()) return fundoCache
        return try {
            val o = BitmapFactory.Options()
            o.inJustDecodeBounds = true
            BitmapFactory.decodeFile(f.path, o)
            var s = 1
            while (o.outWidth / s > 2000 || o.outHeight / s > 2000) s *= 2
            val o2 = BitmapFactory.Options()
            o2.inSampleSize = s
            val b = BitmapFactory.decodeFile(f.path, o2)
            fundoCache = b
            fundoMod = f.lastModified()
            b
        } catch (e: Throwable) {
            null
        }
    }

    fun temFundo(c: Context): Boolean {
        return File(c.filesDir, "fundo.img").exists()
    }

    fun fundoComAjuste(c: Context, zoom: Float, ox: Float, oy: Float): Drawable {
        val b = carregarFundo(c) ?: return fundoPadrao()
        return FundoDrawable(b, zoom, ox, oy)
    }

    fun fundoDrawable(c: Context): Drawable {
        return fundoComAjuste(
            c,
            getF(c, "fundo_zoom", 1f),
            getF(c, "fundo_ox", 0f),
            getF(c, "fundo_oy", 0f)
        )
    }

    fun salvarFundoAjuste(c: Context, zoom: Float, ox: Float, oy: Float) {
        setF(c, "fundo_zoom", zoom)
        setF(c, "fundo_ox", ox)
        setF(c, "fundo_oy", oy)
    }

    fun salvarFundo(c: Context, uri: Uri): Boolean {
        return try {
            c.contentResolver.openInputStream(uri)?.use { entrada ->
                File(c.filesDir, "fundo.img").outputStream().use { saida ->
                    entrada.copyTo(saida)
                }
            }
            salvarFundoAjuste(c, 1f, 0f, 0f)
            true
        } catch (e: Throwable) {
            false
        }
    }

    fun apagarFundo(c: Context) {
        File(c.filesDir, "fundo.img").delete()
        fundoCache = null
        salvarFundoAjuste(c, 1f, 0f, 0f)
    }

    fun instalado(c: Context, pacote: String): Boolean {
        return try {
            c.packageManager.getApplicationInfo(pacote, 0)
            true
        } catch (e: Throwable) {
            false
        }
    }

    fun pacoteOpera(c: Context): String? {
        for (p in operas) {
            if (instalado(c, p)) return p
        }
        return null
    }

    fun nomeDe(c: Context, pacote: String): String {
        return try {
            c.packageManager.getApplicationLabel(
                c.packageManager.getApplicationInfo(pacote, 0)
            ).toString()
        } catch (e: Throwable) {
            pacote
        }
    }

    fun shizukuOk(): Boolean {
        return try {
            Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Throwable) {
            false
        }
    }

    fun rodar(comando: String): String {
        return try {
            val metodo = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            metodo.isAccessible = true
            val proc = metodo.invoke(null, arrayOf("sh", "-c", comando), null, null) as Process
            val saida = proc.inputStream.bufferedReader().readText()
            proc.waitFor()
            saida
        } catch (e: Throwable) {
            "Erro: " + e.toString()
        }
    }

    fun aviso(c: Context, msg: String) {
        val app = c.applicationContext
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(app, msg, Toast.LENGTH_LONG).show()
        }
    }

    fun overlayRodando(c: Context): Boolean {
        return try {
            val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            @Suppress("DEPRECATION")
            am.getRunningServices(100).any {
                it.service.className == OverlayService::class.java.name
            }
        } catch (e: Throwable) {
            false
        }
    }

    fun navegacaoOculta(c: Context): Boolean {
        return getB(c, "nav_oculta", false)
    }

    private fun overlayNav(modo: String): String {
        val nome = when (modo) {
            "2" -> "gestural"
            "1" -> "twobutton"
            else -> "threebutton"
        }
        return rodar("cmd overlay enable com.android.internal.systemui.navbar." + nome + " 2>&1")
    }

    fun ocultarNavegacao(c: Context) {
        if (!shizukuOk()) {
            aviso(c, "Ligue o Shizuku e autorize o app")
            return
        }
        Thread {
            val p = prefs(c)
            val antes = rodar("settings get secure navigation_mode").trim()
            if (antes == "2") {
                p.edit().putBoolean("nav_oculta", true).putString("nav_antes", "2").apply()
                aviso(c, "A navegação por gestos já estava ativa")
                return@Thread
            }
            val r = overlayNav("2")
            Thread.sleep(1000)
            val novo = rodar("settings get secure navigation_mode").trim()
            if (novo == "2") {
                p.edit().putString("nav_antes", antes).putBoolean("nav_oculta", true).apply()
                aviso(c, "Barra de navegação escondida. Se os gestos não funcionarem, use a barra do Sent (F3)")
            } else {
                overlayNav(antes)
                aviso(c, "O Android não aceitou esconder a barra: " + r.take(100))
            }
        }.start()
    }

    fun restaurarNavegacao(c: Context) {
        if (!shizukuOk()) {
            aviso(c, "Ligue o Shizuku e autorize o app")
            return
        }
        Thread {
            val p = prefs(c)
            val antes = p.getString("nav_antes", "0") ?: "0"
            overlayNav(antes)
            p.edit().putBoolean("nav_oculta", false).apply()
            aviso(c, "Barra de navegação restaurada")
        }.start()
    }

    fun abrirNormal(c: Context, pacote: String) {
        val i = c.packageManager.getLaunchIntentForPackage(pacote) ?: return
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            c.startActivity(i)
        } catch (e: Throwable) {
        }
    }

    fun ajustarJanela(c: Context, pacote: String) {
        val m = c.resources.displayMetrics
        val frac = tamanhos[indiceTamanho(c)]
        val ww = (m.widthPixels * frac).toInt()
        val hh = (m.heightPixels * minOf(0.9f, frac + 0.1f)).toInt()
        val l = (m.widthPixels - ww) / 2
        val t = (m.heightPixels - hh) / 2

        var id: String? = null
        for (i in 0 until 8) {
            try {
                Thread.sleep(500)
            } catch (e: Throwable) {
            }
            val r = rodar("dumpsys activity activities | grep ResumedActivity")
            if (r.contains(pacote)) {
                id = Regex("t(\\d+)\\}").find(r)?.groupValues?.get(1)
                if (id != null) break
            }
        }
        if (id == null) {
            aviso(c, "Janela aberta, mas não achei a tarefa para ajustar o tamanho")
            return
        }
        val s = rodar(
            "am task resize " + id + " " + l + " " + t + " " +
                (l + ww) + " " + (t + hh) + " 2>&1"
        )
        if (s.contains("Error", true) || s.contains("Exception", true)) {
            aviso(c, "Ajuste de tamanho falhou: " + s.take(120))
        }
    }

    fun abrirJanela(c: Context, pacote: String) {
        if (!shizukuOk()) {
            aviso(c, "Shizuku desligado: abrindo em tela cheia")
            abrirNormal(c, pacote)
            return
        }
        val comp = c.packageManager.getLaunchIntentForPackage(pacote)
            ?.component?.flattenToShortString()
        if (comp == null) {
            abrirNormal(c, pacote)
            return
        }
        Thread {
            var r = rodar("am start -n " + comp + " --windowingMode 5 -f 0x10000000 2>&1")
            if (r.contains("Error", true) || r.contains("Exception", true)) {
                r = rodar("am start-activity -n " + comp + " --windowingMode 5 --display 0 2>&1")
            }
            if (r.contains("Error", true) || r.contains("Exception", true)) {
                aviso(c, "Janela livre falhou: " + r.take(140))
                abrirNormal(c, pacote)
            } else {
                if (r.contains("brought to the front", true)) {
                    aviso(c, "O app já estava aberto em tela cheia. Feche e abra de novo pelo Sent")
                }
                ajustarJanela(c, pacote)
            }
        }.start()
    }
}
