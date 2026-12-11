package cl.sebag20xx.altoke.plataforma

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Ubicación aproximada de una sola vez, con el LocationManager del sistema (sin servicios de Google).
 * Se usa solo en el teléfono para sugerir la estación más cercana: no se guarda ni se envía.
 * Quien llama debe haber obtenido ACCESS_COARSE_LOCATION.
 */
class UbicadorAndroid(private val ctx: Context) : Ubicador {
    override suspend fun ubicar(): Coordenadas? = ubicacionAproximada(ctx)?.let { Coordenadas(it.latitude, it.longitude) }
}

@SuppressLint("MissingPermission")
private suspend fun ubicacionAproximada(ctx: Context): Location? {
    val lm = ctx.getSystemService(LocationManager::class.java) ?: return null
    val proveedores = lm.getProviders(true)
    val ultima = proveedores.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
        .maxByOrNull { it.time }
    if (ultima != null && System.currentTimeMillis() - ultima.time < 10 * 60_000) return ultima
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return ultima
    val proveedor = when {
        LocationManager.NETWORK_PROVIDER in proveedores -> LocationManager.NETWORK_PROVIDER
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && LocationManager.FUSED_PROVIDER in proveedores -> LocationManager.FUSED_PROVIDER
        LocationManager.GPS_PROVIDER in proveedores -> LocationManager.GPS_PROVIDER
        else -> return ultima
    }
    return withTimeoutOrNull(12_000) {
        suspendCancellableCoroutine { cont ->
            val cancelar = CancellationSignal()
            cont.invokeOnCancellation { cancelar.cancel() }
            lm.getCurrentLocation(proveedor, cancelar, ctx.mainExecutor) { cont.resume(it) }
        }
    } ?: ultima
}
