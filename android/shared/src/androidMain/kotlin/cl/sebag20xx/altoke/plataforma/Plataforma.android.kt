package cl.sebag20xx.altoke.plataforma

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import java.net.UnknownHostException

actual fun esSinInternet(e: Throwable): Boolean =
    generateSequence(e) { it.cause }.any { it is UnknownHostException }

@Composable
actual fun Atras(activo: Boolean, alVolver: () -> Unit) = BackHandler(enabled = activo, onBack = alVolver)

@Composable
actual fun rememberPermisoUbicacion(alResponder: (Boolean) -> Unit): PermisoUbicacion {
    val ctx = LocalContext.current
    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), alResponder)
    return remember(ctx, lanzador) {
        object : PermisoUbicacion {
            override fun concedido() =
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            override fun pedir() = lanzador.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }
}

/** Las mismas SharedPreferences "altoke" de siempre: quien actualiza no pierde su estación. */
class PreferenciasAndroid(ctx: Context) : Preferencias {
    private val p = ctx.getSharedPreferences("altoke", Context.MODE_PRIVATE)
    override fun entero(clave: String) = if (p.contains(clave)) p.getInt(clave, 0) else null
    override fun texto(clave: String) = p.getString(clave, null)
    override fun guardar(clave: String, valor: Int) = p.edit().putInt(clave, valor).apply()
    override fun guardar(clave: String, valor: String) = p.edit().putString(clave, valor).apply()
}
