package cl.sebag20xx.altoke.plataforma

import androidx.compose.runtime.Composable
import platform.Foundation.NSUserDefaults

// Pendiente para la fase 2 (requiere Mac): ubicación con CoreLocation y su permiso.
// Mientras tanto la app iOS ofrece elegir la estación a mano.

actual fun esSinInternet(e: Throwable): Boolean =
    generateSequence(e) { it.cause }.any { it.message?.contains("Code=-1009") == true }

@Composable
actual fun Atras(activo: Boolean, alVolver: () -> Unit) {}

@Composable
actual fun rememberPermisoUbicacion(alResponder: (Boolean) -> Unit): PermisoUbicacion =
    object : PermisoUbicacion {
        override fun concedido() = false
        override fun pedir() = alResponder(false)
    }

class PreferenciasIos : Preferencias {
    private val d = NSUserDefaults.standardUserDefaults
    override fun entero(clave: String) = if (d.objectForKey(clave) != null) d.integerForKey(clave).toInt() else null
    override fun texto(clave: String) = d.stringForKey(clave)
    override fun guardar(clave: String, valor: Int) = d.setInteger(valor.toLong(), clave)
    override fun guardar(clave: String, valor: String) = d.setObject(valor, clave)
}
