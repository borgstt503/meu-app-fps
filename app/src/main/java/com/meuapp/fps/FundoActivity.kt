package com.meuapp.fps

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class FundoActivity : Activity() {

    private var zoom = 1f
    private var ox = 0f
    private var oy = 0f
    private var lx = 0f
    private var ly = 0f
    private var vista: View? = null
    private var detector: ScaleGestureDetector? = null
    private val tf by lazy { Atalhos.typeface(this) }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Atalhos.comEscala(newBase))
    }

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }

    @Suppress("DEPRECATION")
    private fun imersivo() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) imersivo()
    }

    private fun atualizar() {
        vista?.background = Atalhos.fundoComAjuste(this, zoom, ox, oy)
    }

    private fun chip(texto: String, principal: Boolean, acao: () -> Unit): TextView {
        val v = TextView(this)
        v.text = texto
        v.textSize = 14f
        v.gravity = Gravity.CENTER
        v.setTextColor(if (principal) Color.BLACK else Atalhos.claroTema(this))
        val g = GradientDrawable()
        g.setColor(if (principal) Atalhos.acento(this) else Atalhos.cartaoTema(this))
        g.cornerRadius = dp(10).toFloat()
        v.background = g
        v.setPadding(dp(14), 0, dp(14), 0)
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(40))
        lp.setMargins(dp(4), 0, dp(4), 0)
        v.layoutParams = lp
        v.setOnClickListener { acao() }
        return v
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Atalhos.temFundo(this)) {
            Atalhos.aviso(this, "Escolha uma foto de fundo primeiro")
            finish()
            return
        }
        zoom = Atalhos.getF(this, "fundo_zoom", 1f)
        ox = Atalhos.getF(this, "fundo_ox", 0f)
        oy = Atalhos.getF(this, "fundo_oy", 0f)

        val raiz = FrameLayout(this)
        raiz.setBackgroundColor(Color.BLACK)

        val v = View(this)
        vista = v
        raiz.addView(
            v,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        detector = ScaleGestureDetector(
            this,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(d: ScaleGestureDetector): Boolean {
                    zoom = (zoom * d.scaleFactor).coerceIn(0.5f, 5f)
                    atualizar()
                    return true
                }
            }
        )

        v.setOnTouchListener { view, e ->
            detector?.onTouchEvent(e)
            if (detector?.isInProgress == true) {
                return@setOnTouchListener true
            }
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_POINTER_DOWN -> {
                    lx = e.x
                    ly = e.y
                }
                MotionEvent.ACTION_MOVE -> {
                    if (e.pointerCount == 1 && view.width > 0 && view.height > 0) {
                        ox += (e.x - lx) / view.width
                        oy += (e.y - ly) / view.height
                        lx = e.x
                        ly = e.y
                        atualizar()
                    }
                }
            }
            true
        }

        v.setOnGenericMotionListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_SCROLL) {
                val s = e.getAxisValue(MotionEvent.AXIS_VSCROLL)
                zoom = (zoom * (1f + 0.08f * s)).coerceIn(0.5f, 5f)
                atualizar()
                true
            } else {
                false
            }
        }

        val dica = TextView(this)
        dica.text = "Arraste para mover  •  pinça ou roda do mouse para zoom"
        dica.setTextColor(Color.WHITE)
        dica.textSize = 13f
        dica.setShadowLayer(6f, 0f, 0f, Color.BLACK)
        val lpDica = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        )
        lpDica.topMargin = dp(16)
        raiz.addView(dica, lpDica)

        val barra = LinearLayout(this)
        barra.orientation = LinearLayout.HORIZONTAL
        barra.gravity = Gravity.CENTER_VERTICAL
        val fundo = GradientDrawable()
        fundo.setColor(Atalhos.comAlfa(Atalhos.fundoTema(this), 0xE6))
        fundo.cornerRadius = dp(24).toFloat()
        fundo.setStroke(dp(1), Atalhos.bordaTema(this))
        barra.background = fundo
        barra.setPadding(dp(10), dp(8), dp(10), dp(8))

        barra.addView(chip("−", false) {
            zoom = (zoom * 0.9f).coerceIn(0.5f, 5f)
            atualizar()
        })
        barra.addView(chip("+", false) {
            zoom = (zoom * 1.1f).coerceIn(0.5f, 5f)
            atualizar()
        })
        barra.addView(chip("Centralizar", false) {
            ox = 0f
            oy = 0f
            atualizar()
        })
        barra.addView(chip("Redefinir", false) {
            zoom = 1f
            ox = 0f
            oy = 0f
            atualizar()
        })
        barra.addView(chip("Cancelar", false) { finish() })
        barra.addView(chip("Salvar", true) {
            Atalhos.salvarFundoAjuste(this, zoom, ox, oy)
            finish()
        })

        val lpBarra = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        )
        lpBarra.bottomMargin = dp(24)
        raiz.addView(barra, lpBarra)

        setContentView(raiz)
        Atalhos.aplicarFonte(barra, tf)
        atualizar()
        imersivo()
    }
}
