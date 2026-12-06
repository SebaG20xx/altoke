package cl.sebag20xx.altoke

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cl.sebag20xx.altoke.data.Cercana
import cl.sebag20xx.altoke.data.LIMACHE
import cl.sebag20xx.altoke.data.MervalApi
import cl.sebag20xx.altoke.data.PUERTO
import cl.sebag20xx.altoke.data.Salidas
import cl.sebag20xx.altoke.data.Sentido
import cl.sebag20xx.altoke.data.Tren
import cl.sebag20xx.altoke.data.cercanas
import cl.sebag20xx.altoke.data.ubicacionAproximada
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class UiState(
    val estacion: Int? = null,
    val sentido: Sentido? = null,
    /** Próximos trenes en el sentido elegido. */
    val principal: Salidas? = null,
    /** Próximos trenes en el otro sentido (se muestra solo el primero). */
    val otro: Salidas? = null,
    /** Trenes del sentido elegido ubicados en la línea, para saber de dónde viene cada uno. */
    val posiciones: List<Tren> = emptyList(),
    /** Minutos de atraso detectados por idServicio. */
    val atrasos: Map<String, Int> = emptyMap(),
    /** Todos los trenes, para la pantalla Línea (se carga solo al verla). */
    val linea: List<Tren> = emptyList(),
    /** Próximo tren por estación y sentido, para el selector (se carga solo al abrirlo). */
    val resumen: Map<Int, Map<Sentido, Int?>> = emptyMap(),
    val cercanas: List<Cercana> = emptyList(),
    val ubicando: Boolean = false,
    val sinUbicacion: Boolean = false,
    val cargando: Boolean = false,
    /** Recarga pedida por el usuario (tirar hacia abajo); la automática no muestra indicador. */
    val manual: Boolean = false,
    /** Última lectura correcta. */
    val actualizado: Long? = null,
    /** Error de la última consulta; si hay datos previos, se siguen mostrando. */
    val fallo: String? = null,
) {
    val configurado get() = estacion != null && sentido != null
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("altoke", Context.MODE_PRIVATE)
    private val api = MervalApi()
    private val _state = MutableStateFlow(
        UiState(
            estacion = prefs.getInt("estacion", 0).takeIf { it in 1..20 },
            sentido = prefs.getString("sentido", null)?.let { n -> Sentido.entries.firstOrNull { it.name == n } },
        )
    )
    val state: StateFlow<UiState> = _state

    private var auto: Job? = null
    private var carga: Job? = null
    private var verLinea = false
    private var verSelector = false

    /** Última lectura de cada tren (minutos y hora), para detectar atrasos. */
    private val vistos = HashMap<String, Pair<Int, Long>>()

    fun elegirEstacion(id: Int) {
        prefs.edit().putInt("estacion", id).apply()
        vistos.clear()
        _state.update {
            // En una terminal solo tiene sentido ir hacia la otra punta.
            val sentido = if (id == PUERTO) Sentido.LIMACHE else it.sentido
            sentido?.let { s -> prefs.edit().putString("sentido", s.name).apply() }
            it.copy(estacion = id, sentido = sentido, principal = null, otro = null, posiciones = emptyList(), atrasos = emptyMap())
        }
        refrescar()
    }

    fun elegirSentido(s: Sentido) {
        prefs.edit().putString("sentido", s.name).apply()
        vistos.clear()
        _state.update { st -> st.copy(sentido = s, principal = st.otro, otro = st.principal, posiciones = emptyList(), atrasos = emptyMap()) }
        refrescar()
    }

    fun ubicar() {
        viewModelScope.launch {
            _state.update { it.copy(ubicando = true, sinUbicacion = false) }
            val loc = runCatching { ubicacionAproximada(getApplication()) }.getOrNull()
            _state.update {
                if (loc == null) it.copy(ubicando = false, sinUbicacion = true)
                else it.copy(ubicando = false, cercanas = cercanas(loc.latitude, loc.longitude))
            }
        }
    }

    fun verLinea(si: Boolean) {
        verLinea = si
        if (si && _state.value.linea.isEmpty()) refrescar()
    }

    fun verSelector(si: Boolean) {
        verSelector = si
        if (si) refrescar()
    }

    fun refrescarManual() {
        _state.update { it.copy(manual = true) }
        refrescar()
    }

    fun refrescar() {
        carga?.cancel()
        carga = viewModelScope.launch {
            _state.update { it.copy(cargando = true) }
            var fallo: String? = null
            val st = _state.value
            val id = st.estacion
            val s = st.sentido
            val resumen = if (verSelector) async { runCatching { api.resumen() }.getOrDefault(st.resumen) } else null
            val linea = if (verLinea) async { runCatching { api.linea() }.getOrDefault(st.linea) } else null
            if (id != null && s != null) {
                val otroS = Sentido.entries.first { it != s }
                val principal = async { api.salidas(id, s) }
                val otro = async { api.salidas(id, otroS) }
                val pos = async { runCatching { api.trenes(s, api.porSentido(s)) }.getOrDefault(st.posiciones) }
                val p = principal.await()
                val o = otro.await()
                fallo = p?.error
                if (fallo == null) {
                    val atrasos = detectarAtrasos(p, st.atrasos)
                    _state.update { it.copy(principal = p, otro = o, posiciones = pos.await(), atrasos = atrasos) }
                } else {
                    // Con mala señal se conservan los últimos trenes conocidos; solo si no hay nada se muestra el error.
                    _state.update {
                        val previo = it.principal?.takeIf { x -> x.error == null }
                        it.copy(principal = previo ?: p, otro = it.otro?.takeIf { x -> x.error == null } ?: o)
                    }
                }
            }
            _state.update {
                it.copy(
                    resumen = resumen?.await() ?: it.resumen,
                    linea = linea?.await() ?: it.linea,
                    cargando = false,
                    manual = false,
                    fallo = fallo,
                    actualizado = if (fallo == null) System.currentTimeMillis() else it.actualizado,
                )
            }
        }
    }

    /** Un tren está atrasado si sus minutos bajaron 2 o más menos de lo que pasó el tiempo. */
    private fun detectarAtrasos(salidas: Salidas?, previos: Map<String, Int>): Map<String, Int> {
        val ahora = System.currentTimeMillis()
        val servicios = salidas?.servicios ?: return previos
        val nuevos = HashMap<String, Int>()
        for (sv in servicios) {
            val antes = vistos[sv.idServicio]
            var atraso = previos[sv.idServicio] ?: 0
            if (antes != null) {
                val esperado = antes.first - (ahora - antes.second) / 60_000.0
                val diff = (sv.minutos - esperado).roundToInt()
                if (diff >= 2) atraso += diff
            }
            if (atraso > 0) nuevos[sv.idServicio] = atraso
            vistos[sv.idServicio] = sv.minutos to ahora
        }
        vistos.keys.retainAll(servicios.map { it.idServicio }.toSet())
        return nuevos
    }

    /** Actualización automática mientras la app está visible. */
    fun iniciar() {
        if (auto?.isActive == true) return
        auto = viewModelScope.launch {
            while (isActive) {
                refrescar()
                delay(REFRESCO_MS)
            }
        }
    }

    fun detener() {
        auto?.cancel()
    }

    companion object {
        const val REFRESCO_MS = 30_000L
    }
}
