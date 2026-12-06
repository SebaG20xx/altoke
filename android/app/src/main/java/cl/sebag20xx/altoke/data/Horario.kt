package cl.sebag20xx.altoke.data

import java.util.Calendar

/**
 * Horario de apertura y cierre de estaciones (Merval):
 * lunes a viernes 05:45–23:30; sábado Limache 06:45, Puerto 07:00, cierre 23:30;
 * domingo y festivos 07:00–23:30. Los festivos no se detectan: se tratan como día normal.
 */
private const val CIERRE = 23 * 60 + 30

private fun apertura(dia: Int, estacion: Int?): Int = when (dia) {
    Calendar.SATURDAY -> if (estacion == PUERTO) 7 * 60 else 6 * 60 + 45
    Calendar.SUNDAY -> 7 * 60
    else -> 5 * 60 + 45
}

private fun hhmm(min: Int) = "%02d:%02d".format(min / 60, min % 60)

/** Mensaje para cuando no hay trenes: cerrado (con hora de apertura) o simplemente sin trenes. */
fun sinTrenes(estacion: Int?, ahora: Calendar = Calendar.getInstance()): String {
    val min = ahora.get(Calendar.HOUR_OF_DAY) * 60 + ahora.get(Calendar.MINUTE)
    val hoy = ahora.get(Calendar.DAY_OF_WEEK)
    val abreHoy = apertura(hoy, estacion)
    return when {
        min < abreHoy -> "La estación está cerrada. Abre hoy a las ${hhmm(abreHoy)}."
        min >= CIERRE -> {
            val manana = (ahora.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }.get(Calendar.DAY_OF_WEEK)
            "La estación ya cerró. Mañana abre a las ${hhmm(apertura(manana, estacion))}."
        }
        else -> "No hay trenes por ahora."
    }
}
