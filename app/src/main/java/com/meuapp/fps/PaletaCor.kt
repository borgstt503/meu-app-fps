package com.meuapp.fps

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

// roda de cores redonda
class RodaCor(c: Context, var matiz: Float, var sat: Float, val aoMudar: () -> Unit) : View(c) {

    private val pintura = Paint(Paint.ANTI_ALIAS_FLAG)
    private val marca = Paint(Paint.ANTI_ALIAS_FLAG)
    private var cx = 0f
    private var cy = 0f
    private var raio = 0f

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onMeasure(w: Int, h: Int) {
        val t = dp(250)
        setMeasuredDimension(t, t)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        cx = w / 2f
        cy = h / 2f
        raio = Math.min(w, h) / 2f - dp(8)
    }

    override fun onDraw(canvas: Canvas) {
        val cores = intArrayOf(
            Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED
        )
        pintura.shader = SweepGradient(cx, cy, cores, null)
        canvas.drawCircle(cx, cy, raio, pintura)
        pintura.shader = RadialGradient(
            cx, cy, raio, 0xFFFFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, raio, pintura)
        pintura.shader = null

        val ang = Math.toRadians(matiz.toDouble())
        val x = cx + (Math.cos(ang) * sat * raio).toFloat()
        val y = cy + (Math.sin(ang) * sat * raio).toFloat()
        marca.style = Paint.Style.STROKE
        marca.strokeWidth = dp(3).toFloat()
        marca.color = Color.BLACK
        canvas.drawCircle(x, y, dp(11).toFloat(), marca)
        marca.strokeWidth = dp(2).toFloat()
        marca.color = Color.WHITE
        canvas.drawCircle(x, y, dp(11).toFloat(), marca)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        val dx = e.x - cx
        val dy = e.y - cy
        var graus = Math.toDegrees(Math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
        if (graus < 0) graus += 360f
        matiz = graus
        sat = Math.min(1f, Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat() / raio)
        invalidate()
        aoMudar()
        return true
    }
}

object PaletaCor {

    fun mostrar(a: Activity) {
        val inicial = Atalhos.getI(a, "tema_cor", Color.parseColor("#B388FF"))
        val hsv = FloatArray(3)
        Color.colorToHSV(inicial, hsv)
        var brilho = hsv[2]
        val d = a.resources.displayMetrics.density

        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.setPadding((16 * d).toInt(), (12 * d).toInt(), (16 * d).toInt(), (4 * d).toInt())

        val previa = LinearLayout(a)
        previa.orientation = LinearLayout.HORIZONTAL
        val amostras = ArrayList<View>()
        for (t in 0..2) {
            val v = View(a)
            val lp = LinearLayout.LayoutParams(0, (36 * d).toInt(), 1f)
            lp.setMargins((3 * d).toInt(), 0, (3 * d).toInt(), 0)
            v.layoutParams = lp
            amostras.add(v)
            previa.addView(v)
        }
        val rotulo = TextView(a)
        rotulo.text = "Prévia: cor principal, cartão e fundo"
        rotulo.textSize = 12f
        rotulo.gravity = Gravity.CENTER
        rotulo.setPadding(0, (4 * d).toInt(), 0, (8 * d).toInt())

        lateinit var roda: RodaCor
        fun corAtual(): Int {
            return Color.HSVToColor(floatArrayOf(roda.matiz, roda.sat, brilho))
        }
        fun atualizar() {
            val c = corAtual()
            val tipos = intArrayOf(0, 2, 1)
            for (i in 0..2) {
                val g = GradientDrawable()
                g.cornerRadius = 10 * d
                g.setColor(Atalhos.derivar(c, tipos[i]))
                g.setStroke((1 * d).toInt(), Atalhos.derivar(c, 3))
                amostras[i].background = g
            }
        }
        roda = RodaCor(a, hsv[0], hsv[1]) { atualizar() }

        val barra = SeekBar(a)
        barra.max = 100
        barra.progress = (brilho * 100).toInt()
        barra.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar, p: Int, u: Boolean) {
                brilho = Math.max(0.1f, p / 100f)
                atualizar()
            }

            override fun onStartTrackingTouch(sb: SeekBar) {}

            override fun onStopTrackingTouch(sb: SeekBar) {}
        })
        val txtBrilho = TextView(a)
        txtBrilho.text = "Brilho"
        txtBrilho.textSize = 12f
        txtBrilho.setPadding(0, (10 * d).toInt(), 0, 0)

        col.addView(roda)
        col.addView(txtBrilho)
        col.addView(
            barra,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
        col.addView(
            rotulo,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
        col.addView(
            previa,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
        atualizar()

        AlertDialog.Builder(a)
            .setTitle("Cor do tema (paleta)")
            .setView(col)
            .setPositiveButton("Aplicar") { _, _ ->
                Atalhos.setI(a, "tema_cor", corAtual())
                Atalhos.setI(a, "tema", 8)
                a.recreate()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
