package com.meuapp.fps

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.hardware.input.InputManager
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import rikka.shizuku.Shizuku

// roda dentro do Shizuku e envia os toques na hora
class ToqueService : Binder() {

    private var inicio = 0L

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        when (code) {
            1 -> tocar(data.readInt(), data.readFloat(), data.readFloat(), data.readInt() == 1)
            2 -> rolar(data.readFloat(), data.readFloat(), data.readFloat())
            3 -> {
                val r = mudarModo(data.readInt(), data.readInt())
                reply?.writeString(r)
            }
            4 -> direito(data.readFloat(), data.readFloat())
            16777115 -> System.exit(0)
            else -> return super.onTransact(code, data, reply, flags)
        }
        return true
    }

    // Android 11: troca janela/tela cheia sem fechar o app
    private fun mudarModo(id: Int, modo: Int): String {
        return try {
            val binder = Class.forName("android.os.ServiceManager")
                .getMethod("getService", String::class.java)
                .invoke(null, "activity_task") as IBinder
            val atm = Class.forName("android.app.IActivityTaskManager\$Stub")
                .getMethod("asInterface", IBinder::class.java)
                .invoke(null, binder)
            val inteiro = Int::class.javaPrimitiveType
            Class.forName("android.app.IActivityTaskManager")
                .getMethod("setTaskWindowingMode", inteiro, inteiro, Boolean::class.javaPrimitiveType)
                .invoke(atm, id, modo, true)
            ""
        } catch (e: Throwable) {
            (e.cause ?: e).toString()
        }
    }

    private fun tocar(acao: Int, x: Float, y: Float, mouse: Boolean) {
        val agora = SystemClock.uptimeMillis()
        if (acao == MotionEvent.ACTION_DOWN) inicio = agora
        if (!mouse) {
            val e = MotionEvent.obtain(inicio, agora, acao, x, y, 0)
            e.source = InputDevice.SOURCE_TOUCHSCREEN
            enviar(e)
            return
        }
        // clique de mouse de verdade (apps de arquivos usam clique duplo)
        val p = MotionEvent.PointerProperties()
        p.id = 0
        p.toolType = MotionEvent.TOOL_TYPE_MOUSE
        val c = MotionEvent.PointerCoords()
        c.x = x
        c.y = y
        c.pressure = 1f
        val botao = if (acao == MotionEvent.ACTION_UP || acao == MotionEvent.ACTION_CANCEL) {
            0
        } else {
            MotionEvent.BUTTON_PRIMARY
        }
        if (acao == MotionEvent.ACTION_DOWN) {
            // o navegador precisa saber que o mouse chegou ali antes do clique
            enviar(mouseEv(agora, MotionEvent.ACTION_HOVER_MOVE, p, c, 0, false))
            enviar(mouseEv(agora, acao, p, c, botao, false))
            enviar(mouseEv(agora, MotionEvent.ACTION_BUTTON_PRESS, p, c, botao, true))
            return
        }
        if (acao == MotionEvent.ACTION_UP || acao == MotionEvent.ACTION_CANCEL) {
            enviar(mouseEv(agora, MotionEvent.ACTION_BUTTON_RELEASE, p, c, 0, true))
            enviar(mouseEv(agora, acao, p, c, 0, false))
            return
        }
        enviar(mouseEv(agora, acao, p, c, botao, false))
    }

    private fun mouseEv(
        t: Long, acao: Int,
        p: MotionEvent.PointerProperties, c: MotionEvent.PointerCoords,
        botao: Int, comBotao: Boolean
    ): MotionEvent {
        val e = MotionEvent.obtain(
            inicio, t, acao, 1, arrayOf(p), arrayOf(c),
            0, botao, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0
        )
        if (comBotao) {
            try {
                MotionEvent::class.java
                    .getMethod("setActionButton", Int::class.javaPrimitiveType)
                    .invoke(e, MotionEvent.BUTTON_PRIMARY)
            } catch (x: Throwable) {
            }
        }
        return e
    }

    // botão direito igual ao do ponteiro do Android
    private fun direito(x: Float, y: Float) {
        val t = SystemClock.uptimeMillis()
        val b = MotionEvent.BUTTON_SECONDARY
        botao(t, MotionEvent.ACTION_DOWN, x, y, b)
        botao(t, MotionEvent.ACTION_BUTTON_PRESS, x, y, b)
        botao(t, MotionEvent.ACTION_BUTTON_RELEASE, x, y, 0)
        botao(t, MotionEvent.ACTION_UP, x, y, 0)
    }

    private fun botao(t: Long, acao: Int, x: Float, y: Float, estado: Int) {
        val p = MotionEvent.PointerProperties()
        p.id = 0
        p.toolType = MotionEvent.TOOL_TYPE_MOUSE
        val c = MotionEvent.PointerCoords()
        c.x = x
        c.y = y
        c.pressure = 1f
        val e = MotionEvent.obtain(
            t, SystemClock.uptimeMillis(), acao, 1, arrayOf(p), arrayOf(c),
            0, estado, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0
        )
        if (acao == MotionEvent.ACTION_BUTTON_PRESS || acao == MotionEvent.ACTION_BUTTON_RELEASE) {
            try {
                MotionEvent::class.java
                    .getMethod("setActionButton", Int::class.javaPrimitiveType)
                    .invoke(e, MotionEvent.BUTTON_SECONDARY)
            } catch (x: Throwable) {
            }
        }
        enviar(e)
    }

    private fun rolar(x: Float, y: Float, v: Float) {
        val agora = SystemClock.uptimeMillis()
        val p = MotionEvent.PointerProperties()
        p.id = 0
        p.toolType = MotionEvent.TOOL_TYPE_MOUSE
        val c = MotionEvent.PointerCoords()
        c.x = x
        c.y = y
        c.setAxisValue(MotionEvent.AXIS_VSCROLL, v)
        val e = MotionEvent.obtain(
            agora, agora, MotionEvent.ACTION_SCROLL, 1, arrayOf(p), arrayOf(c),
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0
        )
        enviar(e)
    }

    private fun enviar(e: MotionEvent) {
        try {
            val im = InputManager::class.java.getDeclaredMethod("getInstance").invoke(null)!!
            im.javaClass
                .getMethod("injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType)
                .invoke(im, e, 0)
        } catch (x: Throwable) {
        }
        e.recycle()
    }
}

// lado do app
object Toque {

    private var binder: IBinder? = null
    private var args: Shizuku.UserServiceArgs? = null

    private val conexao = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            binder = service
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            binder = null
        }
    }

    val pronto: Boolean
        get() = binder?.pingBinder() == true

    fun ligar(c: Context) {
        if (pronto || !Atalhos.shizukuOk()) return
        try {
            val a = Shizuku.UserServiceArgs(
                ComponentName(c.packageName, ToqueService::class.java.name)
            ).daemon(false).processNameSuffix("toque").version(5)
            args = a
            Shizuku.bindUserService(a, conexao)
        } catch (e: Throwable) {
        }
    }

    fun desligar() {
        try {
            args?.let { Shizuku.unbindUserService(it, conexao, true) }
        } catch (e: Throwable) {
        }
        binder = null
        args = null
    }

    private fun mandar(code: Int, encher: (Parcel) -> Unit) {
        val b = binder ?: return
        val p = Parcel.obtain()
        try {
            encher(p)
            b.transact(code, p, null, IBinder.FLAG_ONEWAY)
        } catch (e: Throwable) {
        }
        p.recycle()
    }

    // chamar fora da tela principal: espera o canal conectar
    fun modoJanela(c: Context, id: Int, modo: Int): String {
        if (!pronto) ligar(c)
        var espera = 0
        while (!pronto && espera < 30) {
            Thread.sleep(100)
            espera++
        }
        val b = binder ?: return "canal do Shizuku não conectou"
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInt(id)
            data.writeInt(modo)
            b.transact(3, data, reply, 0)
            reply.readString() ?: ""
        } catch (e: Throwable) {
            e.toString()
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    fun tocar(acao: Int, x: Float, y: Float, mouse: Boolean = false) {
        mandar(1) {
            it.writeInt(acao)
            it.writeFloat(x)
            it.writeFloat(y)
            it.writeInt(if (mouse) 1 else 0)
        }
    }

    fun direito(x: Float, y: Float) {
        mandar(4) {
            it.writeFloat(x)
            it.writeFloat(y)
        }
    }

    fun rolar(x: Float, y: Float, v: Float) {
        mandar(2) {
            it.writeFloat(x)
            it.writeFloat(y)
            it.writeFloat(v)
        }
    }
}
