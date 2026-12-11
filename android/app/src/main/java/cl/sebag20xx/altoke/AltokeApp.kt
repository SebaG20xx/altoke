package cl.sebag20xx.altoke

import android.app.Application
import cl.sebag20xx.altoke.plataforma.Config

/** Fija el modo demo antes que nada: también lo necesita el widget, que corre sin abrir la app. */
class AltokeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Config.demo = BuildConfig.DEMO
    }
}
