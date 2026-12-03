package com.meuapp.fps

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.database.Cursor
import android.net.Uri
import android.os.Bundle

object SentExtra {

    private var iniciado = false

    private val escutador = SharedPreferences.OnSharedPreferenceChangeListener { sp, chave ->
        if (chave == "escala") {
            val v = sp.getInt("escala", -1)
            if (v >= 0 && sp.getInt("escala2", -1) != v) {
                sp.edit().putInt("escala2", v).apply()
            }
        } else if (chave == "escala2") {
            val v = sp.getInt("escala2", -1)
            if (v >= 0 && sp.getInt("escala", -1) != v) {
                sp.edit().putInt("escala", v).apply()
            }
        }
    }

    fun iniciar(app: Application) {
        if (iniciado) return
        iniciado = true

        val p = app.getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val e1 = p.getInt("escala", -1)
        val e2 = p.getInt("escala2", -1)
        if (e1 >= 0 && e1 != e2) {
            p.edit().putInt("escala2", e1).apply()
        } else if (e1 < 0 && e2 >= 0) {
            p.edit().putInt("escala", e2).apply()
        }
        p.registerOnSharedPreferenceChangeListener(escutador)

        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(a: Activity, s: Bundle?) {
                if (a.javaClass.simpleName == "MainActivity" &&
                    !a.intent.getBooleanExtra("direto", false)
                ) {
                    try {
                        val i = Intent().setClassName(a, "com.meuapp.fps.CentralActivity")
                        a.startActivity(i)
                        a.finish()
                        a.overridePendingTransition(0, 0)
                    } catch (e: Throwable) {
                    }
                }
            }

            override fun onActivityStarted(a: Activity) {}

            override fun onActivityResumed(a: Activity) {}

            override fun onActivityPaused(a: Activity) {}

            override fun onActivityStopped(a: Activity) {}

            override fun onActivitySaveInstanceState(a: Activity, o: Bundle) {}

            override fun onActivityDestroyed(a: Activity) {}
        })
    }
}

class SentInitProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        val app = context?.applicationContext as? Application
        if (app != null) SentExtra.iniciar(app)
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?
    ): Cursor? {
        return null
    }

    override fun getType(uri: Uri): String? {
        return null
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        return null
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int {
        return 0
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<String>?
    ): Int {
        return 0
    }
}
