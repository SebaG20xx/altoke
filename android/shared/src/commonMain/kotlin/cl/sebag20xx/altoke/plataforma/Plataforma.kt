package cl.sebag20xx.altoke.plataforma

import androidx.compose.runtime.Composable
import kotlin.time.Clock

/** Ajustes que pone cada app al partir (en Android salen de BuildConfig). */
object Config {
    /** Compilación para capturas de Play: trenes simulados y reloj corrido a las 08:12. */
    var demo: Boolean = false
}

fun ahoraMs(): Long = Clock.System.now().toEpochMilliseconds()

/** Preferencias guardadas en el teléfono (SharedPreferences en Android, NSUserDefaults en iOS). */
interface Preferencias {
    fun entero(clave: String): Int?
    fun texto(clave: String): String?
    fun guardar(clave: String, valor: Int)
    fun guardar(clave: String, valor: String)
}

data class Coordenadas(val lat: Double, val lon: Double)

/** Ubicación aproximada de una sola vez; null si no hay permiso o no se pudo obtener. */
fun interface Ubicador {
    suspend fun ubicar(): Coordenadas?
}

/** El error de red es por falta de conexión (no por la API). */
expect fun esSinInternet(e: Throwable): Boolean

/** Botón o gesto de volver del sistema. En iOS no hay botón: no hace nada. */
@Composable
expect fun Atras(activo: Boolean = true, alVolver: () -> Unit)

/** Permiso de ubicación aproximada. */
interface PermisoUbicacion {
    fun concedido(): Boolean
    fun pedir()
}

@Composable
expect fun rememberPermisoUbicacion(alResponder: (Boolean) -> Unit): PermisoUbicacion
