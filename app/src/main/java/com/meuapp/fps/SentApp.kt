package com.meuapp.fps

import android.app.Activity
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.PointerIcon
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File

private class FundoBlur(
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

private class Orig(val d: Drawable?)

object Aparencia {

    val nomesTam = listOf("Pequeno", "Padrão", "Grande", "Enorme")
    private val tamanhosPtr = intArrayOf(22, 28, 36, 48)
    val nomesCor = listOf("Original", "Branco", "Preto", "Cor do tema", "Vermelho", "Verde", "Azul", "Amarelo")
    private val coresPtr = intArrayOf(
        0, Color.WHITE, Color.BLACK, 0,
        Color.parseColor("#FF5252"), Color.parseColor("#69F0AE"),
        Color.parseColor("#448AFF"), Color.parseColor("#FFD740")
    )

    private val excluidas = setOf(
        "DesktopActivity", "FundoActivity", "ResolucaoActivity", "PainelActivity", "CursorActivity"
    )

    private var cacheBmp: Bitmap? = null
    private var cacheNivel = -1
    private var cacheMod = 0L

    private fun prefs(c: Context) = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)

    private fun bitmapFundo(c: Context, nivel: Int): Bitmap? {
        val f = File(c.filesDir, "fundo.img")
        if (!f.exists()) return null
        if (cacheBmp != null && cacheNivel == nivel && cacheMod == f.lastModified()) return cacheBmp
        return try {
            val o = BitmapFactory.Options()
            o.inJustDecodeBounds = true
            BitmapFactory.decodeFile(f.path, o)
            var s = 1
            while (o.outWidth / s > 1000 || o.outHeight / s > 1000) s *= 2
            val o2 = BitmapFactory.Options()
            o2.inSampleSize = s
            val b = BitmapFactory.decodeFile(f.path, o2) ?: return null
            var r = b
            if (nivel > 0) {
                val d = 1 + nivel * 2
                val w = maxOf(8, b.width / d)
                val h = maxOf(8, b.height / d)
                r = Bitmap.createScaledBitmap(b, w, h, true)
            }
            cacheBmp = r
            cacheNivel = nivel
            cacheMod = f.lastModified()
            r
        } catch (e: Throwable) {
            null
        }
    }

    private fun desenharColorido(cv: Canvas, estilo: Int, t: Float, cor: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.strokeJoin = Paint.Join.ROUND
        p.strokeCap = Paint.Cap.ROUND
        val lum = (Color.red(cor) * 299 + Color.green(cor) * 587 + Color.blue(cor) * 114) / 1000
        val borda = if (lum > 140) Color.BLACK else Color.WHITE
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
            p.color = cor
            cv.drawPath(path, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = t * 0.07f
            p.color = borda
            cv.drawPath(path, p)
        } else if (estilo == 2) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = t * 0.16f
            p.color = borda
            cv.drawLine(t * 0.5f, t * 0.12f, t * 0.5f, t * 0.88f, p)
            cv.drawLine(t * 0.12f, t * 0.5f, t * 0.88f, t * 0.5f, p)
            p.strokeWidth = t * 0.08f
            p.color = cor
            cv.drawLine(t * 0.5f, t * 0.12f, t * 0.5f, t * 0.88f, p)
            cv.drawLine(t * 0.12f, t * 0.5f, t * 0.88f, t * 0.5f, p)
        } else {
            p.style = Paint.Style.FILL
            p.color = borda
            cv.drawCircle(t / 2f, t / 2f, t * 0.28f, p)
            p.color = cor
            cv.drawCircle(t / 2f, t / 2f, t * 0.20f, p)
        }
    }

    private fun gerar(c: Context): Pair<Bitmap, Pair<Float, Float>> {
        val ti = Atalhos.getI(c, "ptr_tam", 1).coerceIn(0, tamanhosPtr.size - 1)
        val ci = Atalhos.getI(c, "ptr_cor", 0).coerceIn(0, nomesCor.size - 1)
        val t = (tamanhosPtr[ti] * c.resources.displayMetrics.density).toInt()
        val bmp = Bitmap.createBitmap(t, t, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val est = Atalhos.indiceCursor(c)
        val cor = if (ci == 3) Atalhos.acento(c) else coresPtr[ci]
        if (ci == 0 || est == 4) {
            Atalhos.desenharCursor(cv, est, t.toFloat())
        } else {
            desenharColorido(cv, est, t.toFloat(), cor)
        }
        return Pair(bmp, Atalhos.hotspot(est, t.toFloat()))
    }

    fun previa(c: Context): Bitmap {
        return gerar(c).first
    }

    fun ponteiro(c: Context): PointerIcon {
        val g = gerar(c)
        return PointerIcon.create(g.first, g.second.first, g.second.second)
    }

    private fun aplicarPonteiro(a: Activity) {
        val icon = ponteiro(a)
        val content = a.findViewById<ViewGroup>(android.R.id.content) ?: return
        content.pointerIcon = icon
        content.getChildAt(0)?.pointerIcon = icon
    }

    private fun aplicarOpacidade(a: Activity) {
        if (excluidas.contains(a.javaClass.simpleName)) return
        val content = a.findViewById<ViewGroup>(android.R.id.content) ?: return
        val root = content.getChildAt(0) ?: return
        val op = Atalhos.getI(a, "janela_op", 100).coerceIn(20, 100)
        val blur = Atalhos.getI(a, "fundo_blur", 0).coerceIn(0, 10)
        var o = root.tag as? Orig
        if (o == null) {
            o = Orig(root.background)
            root.tag = o
        }
        if (op >= 100 && blur == 0) {
            root.background = o.d
            return
        }
        val b = bitmapFundo(a, blur)
        val p = prefs(a)
        val fundo: Drawable = if (b != null) {
            FundoBlur(
                b,
                p.getFloat("fundo_zoom", 1f),
                p.getFloat("fundo_ox", 0f),
                p.getFloat("fundo_oy", 0f)
            )
        } else {
            Atalhos.fundoPadrao()
        }
        val camada = ColorDrawable(Atalhos.comAlfa(Atalhos.fundoTema(a), op * 255 / 100))
        root.background = LayerDrawable(arrayOf(fundo, camada))
    }

    private fun aplicarClean(a: Activity) {
        if (a.javaClass.simpleName != "DesktopActivity") return
        val content = a.findViewById<ViewGroup>(android.R.id.content) ?: return
        val raiz = content.getChildAt(0) as? FrameLayout ?: return
        val coluna = raiz.getChildAt(0) as? LinearLayout ?: return
        if (coluna.childCount < 2) return
        val clean = Atalhos.getB(a, "clean", false)
        val area = coluna.getChildAt(0) as? ViewGroup
        val barra = coluna.getChildAt(1)
        barra.visibility = if (clean) View.GONE else View.VISIBLE
        if (area != null) {
            for (i in 0 until area.childCount) {
                area.getChildAt(i).visibility = if (clean) View.INVISIBLE else View.VISIBLE
            }
        }
        val botao = raiz.findViewWithTag<View>("sent_clean")
        if (clean && botao == null) {
            val d = a.resources.displayMetrics.density
            val t = TextView(a)
            t.tag = "sent_clean"
            t.text = "⋯"
            t.textSize = 20f
            t.gravity = Gravity.CENTER
            t.setTextColor(Color.WHITE)
            t.alpha = 0.45f
            val g = GradientDrawable()
            g.setColor(Color.argb(0x66, 0, 0, 0))
            g.cornerRadius = 22f * d
            t.background = g
            t.setOnClickListener {
                Atalhos.setB(a, "clean", false)
                aplicarClean(a)
                Atalhos.aviso(a, "Modo clean desligado")
            }
            val lp = FrameLayout.LayoutParams(
                (44 * d).toInt(), (44 * d).toInt(), Gravity.BOTTOM or Gravity.END
            )
            lp.rightMargin = (10 * d).toInt()
            lp.bottomMargin = (10 * d).toInt()
            raiz.addView(t, lp)
        }
        if (!clean && botao != null) raiz.removeView(botao)
    }

    fun aplicar(a: Activity) {
        try {
            aplicarPonteiro(a)
            aplicarOpacidade(a)
            aplicarClean(a)
        } catch (e: Throwable) {
        }
    }
}

class SentApp : Application() {

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(a: Activity, s: Bundle?) {}

            override fun onActivityStarted(a: Activity) {}

            override fun onActivityResumed(a: Activity) {
                Aparencia.aplicar(a)
            }

            override fun onActivityPaused(a: Activity) {}

            override fun onActivityStopped(a: Activity) {}

            override fun onActivitySaveInstanceState(a: Activity, o: Bundle) {}

            override fun onActivityDestroyed(a: Activity) {}
        })
    }
}
