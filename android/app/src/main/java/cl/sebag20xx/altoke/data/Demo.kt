package cl.sebag20xx.altoke.data

/**
 * Datos simulados para las capturas de la ficha de Play (solo en la compilación "demo").
 * Trenes cada 12 min desde cada terminal, con tiempos entre estaciones aproximados a los reales.
 * Uno de cada tres hacia Limache termina en Sargento Aldea.
 * Un tren hacia Puerto se atrasa 3 min a los 25 s de verlo, para mostrar el aviso de atraso.
 */
object Demo {
    /** Minutos entre la estación i y la i+1 (i = 1..19). */
    private val tramo = intArrayOf(2, 2, 2, 3, 2, 2, 2, 2, 2, 3, 9, 2, 2, 2, 2, 2, 2, 2, 8)
    private val desdePuerto = IntArray(21).also { c -> for (i in 2..20) c[i] = c[i - 1] + tramo[i - 2] }
    private val total = desdePuerto[20]
    private const val CADA = 12
    private val inicio = System.currentTimeMillis()
    private var vistoAtrasado: Long? = null

    fun consulta(origen: Int, destino: Int): Consulta {
        val ahora = (System.currentTimeMillis() - inicio) / 60_000.0 + 5.0
        val hacia = if (destino == LIMACHE) Sentido.LIMACHE else Sentido.PUERTO
        val servicios = mutableListOf<Servicio>()
        val ultima = (ahora / CADA).toInt()
        for (k in -2..8) {
            val salida = (ultima - k) * CADA + if (hacia == Sentido.PUERTO) 7 else 0
            var recorrido = ahora - salida
            // Incluye los que aún esperan en la terminal (recorrido negativo = minutos para salir).
            if (recorrido < -CADA || recorrido > total) continue
            val id = (if (hacia == Sentido.LIMACHE) "L" else "P") + salida
            if (hacia == Sentido.PUERTO && k == 3) {
                val t = vistoAtrasado ?: System.currentTimeMillis().also { vistoAtrasado = it }
                if (System.currentTimeMillis() - t > 25_000) recorrido -= 3.0
            }
            val faltan = if (hacia == Sentido.LIMACHE) desdePuerto[origen] - recorrido
            else (total - desdePuerto[origen]) - recorrido
            if (faltan < 0) continue
            // Uno de cada tres hacia Limache es corto: termina en Sargento Aldea, como en hora punta.
            val corto = hacia == Sentido.LIMACHE && (salida / CADA) % 3 == 1
            if (corto && origen > 18) continue
            val hasta = "Hasta " + if (corto) "Sargento Aldea" else nombreDe(hacia.destino)
            servicios += Servicio(id, hasta, doble = (salida / CADA) % 2 == 0, minutos = faltan.toInt())
        }
        return Consulta(servicios.sortedBy { it.minutos }.take(5), emptyList())
    }
}
