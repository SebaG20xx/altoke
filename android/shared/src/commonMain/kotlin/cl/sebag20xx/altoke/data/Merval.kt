package cl.sebag20xx.altoke.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import cl.sebag20xx.altoke.plataforma.Config
import cl.sebag20xx.altoke.plataforma.ahoraMs
import cl.sebag20xx.altoke.plataforma.esSinInternet
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.encodeURLParameter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Cliente de la API pública de próximos trenes de Metro Valparaíso (ms4.metrovalparaiso.cl).
 *
 * IDs (1..20) según la numeración que usa esa API, confirmada observando la app EFE 1.26.0:
 * Limache = 20, Quilpué = 12. Valencia (inaugurada en 2026) aún no tiene ID en esta API.
 * La dirección se indica con idDestino: 1 = hacia Puerto, 20 = hacia Limache.
 */
data class Estacion(val id: Int, val nombre: String, val lat: Double, val lon: Double)

/** Coordenadas de OpenStreetMap; Francia y Barón, entregadas por el usuario. */
val ESTACIONES = listOf(
    Estacion(1, "Puerto", -33.03938, -71.62596),
    Estacion(2, "Bellavista", -33.04310, -71.62052),
    Estacion(3, "Francia", -33.04388, -71.61283),
    Estacion(4, "Barón", -33.04220, -71.60560),
    Estacion(5, "Portales", -33.03274, -71.59142),
    Estacion(6, "Recreo", -33.02719, -71.57529),
    Estacion(7, "Miramar", -33.02490, -71.56152),
    Estacion(8, "Viña del Mar", -33.02636, -71.55186),
    Estacion(9, "Hospital", -33.02853, -71.54294),
    Estacion(10, "Chorrillos", -33.03335, -71.53284),
    Estacion(11, "El Salto", -33.04123, -71.52118),
    Estacion(12, "Quilpué", -33.04527, -71.44464),
    Estacion(13, "El Sol", -33.03957, -71.42882),
    Estacion(14, "El Belloto", -33.04317, -71.40653),
    Estacion(15, "Las Américas", -33.04389, -71.39468),
    Estacion(16, "La Concepción", -33.04167, -71.38204),
    Estacion(17, "Villa Alemana", -33.04249, -71.37355),
    Estacion(18, "Sargento Aldea", -33.04206, -71.36596),
    Estacion(19, "Peñablanca", -33.04020, -71.35298),
    Estacion(20, "Limache", -32.98441, -71.27801),
)

/** Valencia (2026) existe en la vía pero la fuente todavía no la informa. */
val VALENCIA = Estacion(0, "Valencia", -33.04017, -71.46883)

data class Cercana(val estacion: Estacion, val metros: Int)

/** Estaciones con datos ordenadas por distancia (línea recta). */
fun cercanas(lat: Double, lon: Double, n: Int = 3): List<Cercana> =
    ESTACIONES.map { Cercana(it, distancia(lat, lon, it.lat, it.lon).toInt()) }.sortedBy { it.metros }.take(n)

private fun distancia(la1: Double, lo1: Double, la2: Double, lo2: Double): Double {
    val r = 6_371_000.0
    val dLa = rad(la2 - la1)
    val dLo = rad(lo2 - lo1)
    val a = sin(dLa / 2).let { it * it } + cos(rad(la1)) * cos(rad(la2)) * sin(dLo / 2).let { it * it }
    return 2 * r * asin(sqrt(a))
}

private fun rad(g: Double) = g * kotlin.math.PI / 180

const val PUERTO = 1
const val LIMACHE = 20
const val ID_EL_SALTO = 11 // Valencia queda entre El Salto y Quilpué

fun nombreDe(id: Int?): String = ESTACIONES.getOrNull((id ?: 0) - 1)?.nombre ?: "?"

enum class Sentido(val destino: Int, val titulo: String) {
    PUERTO(1, "Hacia Puerto"), LIMACHE(20, "Hacia Limache")
}

data class Servicio(
    val idServicio: String,
    val hasta: String,
    val doble: Boolean,
    val minutos: Int,
    val estimado: Boolean = false,
)

/**
 * Estación donde termina el tren, sin el "Hasta" de la API ("Hasta Sargento Aldea" → "Sargento Aldea").
 * Hacia Limache hay recorridos cortos que terminan en Sargento Aldea (sobre todo en hora punta).
 */
val Servicio.terminaEn: String get() = hasta.trim().replaceFirst(Regex("^hasta\\s+",RegexOption.IGNORE_CASE), "")

/** El tren termina antes de la terminal (p. ej. en Sargento Aldea en vez de Limache). */
val Servicio.corto: Boolean get() = terminaEn.isNotEmpty() && terminaEn != "Limache" && terminaEn != "Puerto"

/** Abreviado para espacios chicos: "Sargento Aldea" → "Sgto. Aldea". */
fun abreviado(nombre: String) = nombre.replace("Sargento", "Sgto.")

data class Consulta(val servicios: List<Servicio>, val incidencias: List<String>, val estado: String? = null)

data class Salidas(
    val servicios: List<Servicio> = emptyList(),
    val incidencias: List<String> = emptyList(),
    val aviso: String? = null,
    val error: String? = null,
)

data class Tren(
    val idServicio: String,
    val sentido: Sentido,
    val doble: Boolean,
    val proxima: Int,
    val minutos: Int,
    val vieneDe: Int?, // null: está en la terminal de origen, por salir
    val terminaEn: String = "",
    val corto: Boolean = false,
)

class MervalApi {
    private data class Cacheado(val t: Long, val c: Consulta)

    private val cache = HashMap<String, Cacheado>()
    private val http = HttpClient {
        install(HttpTimeout) { connectTimeoutMillis = 10_000; requestTimeoutMillis = 15_000; socketTimeoutMillis = 10_000 }
    }
    private val mutex = Mutex()
    private val limite = Semaphore(6) // no saturar la API

    private suspend fun consultar(origen: Int, destino: Int): Consulta {
        val key = "$origen-$destino"
        mutex.withLock { cache[key]?.takeIf { ahoraMs() - it.t < CACHE_MS }?.let { return it.c } }
        val c = limite.withPermit { pedir(origen, destino) }
        mutex.withLock { cache[key] = Cacheado(ahoraMs(), c) }
        return c
    }

    private suspend fun pedir(origen: Int, destino: Int): Consulta {
        if (Config.demo) return Demo.consulta(origen, destino)
        val arg = """{"idOrigen":$origen,"idDestino":$destino}"""
        val body = http.get("https://ms4.metrovalparaiso.cl/?arg=" + arg.encodeURLParameter()) {
            header("Accept", "application/json")
        }.bodyAsText()
        val json = Json.parseToJsonElement(body).jsonObject
        if (json.texto("status") != "OK") throw ApiException(json.texto("message").ifEmpty { "Respuesta inválida" })
        val obj = json.objeto("object")
        val servicios = obj?.lista("servicios").orEmpty().mapNotNull { it as? JsonObject }.map { s ->
            val tiempo = s.texto("tiempo")
            Servicio(
                idServicio = s.texto("idServicio"),
                hasta = s.texto("hasta"),
                doble = s.texto("tipo") == "doble",
                minutos = if (tiempo == "cercano") 0 else tiempo.takeWhile { it.isDigit() }.toIntOrNull() ?: 0,
            )
        }
        val incidencias = obj?.objeto("estado")?.lista("tramos").orEmpty().map { (it as? JsonPrimitive)?.content ?: it.toString() }
        val estado = json.objeto("message")?.objeto("serviceState")?.texto("warningMessage")?.takeIf { it.isNotBlank() }
        return Consulta(servicios, incidencias, estado)
    }

    /** Próximos trenes de una estación en un sentido. */
    suspend fun salidas(id: Int, sentido: Sentido): Salidas? {
        // En Limache, la app oficial consulta 20→20: trenes que vienen llegando a Limache.
        if (id == sentido.destino && id != LIMACHE) return null
        return try {
            if (id == 2 && sentido == Sentido.PUERTO) {
                // La API entrega tiempos imposibles para Bellavista hacia Puerto (la app EFE muestra el
                // mismo error): se estima desde Francia + 2 min, el tramo medido en la otra dirección.
                val c = consultar(3, PUERTO)
                Salidas(
                    servicios = c.servicios.map { it.copy(minutos = it.minutos + 2, estimado = true) },
                    incidencias = c.incidencias,
                    aviso = "En Bellavista hacia Puerto el tiempo es aproximado.",
                )
            } else {
                val c = consultar(id, sentido.destino)
                Salidas(c.servicios, c.incidencias, aviso = c.estado?.takeIf { c.servicios.isEmpty() })
            }
        } catch (e: Exception) {
            Salidas(error = mensaje(e))
        }
    }

    /**
     * Ubica cada tren siguiendo su idServicio por todas las estaciones: la estación con menos minutos
     * es la próxima; la anterior en el sentido de marcha es de donde viene.
     */
    suspend fun linea(): List<Tren> = coroutineScope {
        Sentido.entries.map { s -> async { trenes(s, porSentido(s)) } }.awaitAll().flatten()
    }

    /** Lectura de todas las estaciones en un sentido (una consulta por estación, con caché). */
    suspend fun porSentido(sentido: Sentido): Map<Int, Consulta?> = coroutineScope {
        ESTACIONES.map { it.id }
            .filter { (it != sentido.destino || it == LIMACHE) && !(sentido == Sentido.PUERTO && it == 2) }
            .map { id -> async { id to runCatching { consultar(id, sentido.destino) }.getOrNull() } }
            .awaitAll().toMap()
    }

    /** Próximo tren por estación en ambos sentidos, para el selector. */
    suspend fun resumen(): Map<Int, Map<Sentido, Int?>> = coroutineScope {
        val lecturas = Sentido.entries.associateWith { s -> async { porSentido(s) } }.mapValues { it.value.await() }
        ESTACIONES.associate { e ->
            e.id to Sentido.entries.associateWith { s ->
                val c = if (s == Sentido.PUERTO && e.id == 2) lecturas[s]?.get(3)?.let { it.copy(servicios = it.servicios.map { x -> x.copy(minutos = x.minutos + 2) }) }
                else lecturas[s]?.get(e.id)
                c?.servicios?.minOfOrNull { it.minutos }
            }
        }
    }

    /**
     * Ubica cada tren siguiendo su idServicio por todas las estaciones: la estación con menos minutos
     * es la próxima; la anterior en el sentido de marcha es de donde viene.
     */
    fun trenes(sentido: Sentido, lecturas: Map<Int, Consulta?>): List<Tren> {
        val paradas = LinkedHashMap<String, MutableList<Pair<Int, Servicio>>>()
        for ((id, c) in lecturas) c?.servicios?.forEach { s -> paradas.getOrPut(s.idServicio) { mutableListOf() }.add(id to s) }
        return paradas.map { (idServicio, lista) ->
            val (proxima, s) = lista.minBy { it.second.minutos }
            val anterior = if (sentido == Sentido.LIMACHE) proxima - 1 else proxima + 1
            Tren(idServicio, sentido, s.doble, proxima, s.minutos, anterior.takeIf { it in 1..20 }, s.terminaEn, s.corto)
        }
    }

    private fun mensaje(e: Exception) =
        if (esSinInternet(e)) "Estás sin internet" else "No pudimos cargar los horarios. Revisa tu conexión"

    class ApiException(msg: String) : Exception(msg)

    companion object {
        const val CACHE_MS = 20_000L
    }
}

// Lectura tolerante del JSON, igual que optString/optJSONObject de org.json: lo que falta queda vacío.
private fun JsonObject.texto(k: String): String = when (val v = this[k]) {
    null, JsonNull -> ""
    is JsonPrimitive -> v.content
    else -> v.toString()
}
private fun JsonObject.objeto(k: String): JsonObject? = this[k] as? JsonObject
private fun JsonObject.lista(k: String): List<JsonElement>? = this[k] as? JsonArray
