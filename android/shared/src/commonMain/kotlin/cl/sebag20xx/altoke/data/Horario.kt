package cl.sebag20xx.altoke.data

import cl.sebag20xx.altoke.plataforma.ahoraMs
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * Horario de apertura y cierre de estaciones (Merval):
 * lunes a viernes 05:45–23:30; sábado Limache 06:45, Puerto 07:00, cierre 23:30;
 * domingo y festivos 07:00–23:30. Los festivos no se detectan: se tratan como día normal.
 */
private const val CIERRE = 23 * 60 + 30

private fun apertura(dia: DayOfWeek, estacion: Int?): Int = when (dia) {
    DayOfWeek.SATURDAY -> if (estacion == PUERTO) 7 * 60 else 6 * 60 + 45
    DayOfWeek.SUNDAY -> 7 * 60
    else -> 5 * 60 + 45
}

private fun hhmm(min: Int) = "${(min / 60).toString().padStart(2, '0')}:${(min % 60).toString().padStart(2, '0')}"

/** Mensaje para cuando no hay trenes: cerrado (con hora de apertura) o simplemente sin trenes. */
fun sinTrenes(estacion: Int?, ahora: LocalDateTime = Instant.fromEpochMilliseconds(ahoraMs()).toLocalDateTime(TimeZone.currentSystemDefault())): String {
    val min = ahora.hour * 60 + ahora.minute
    val hoy = ahora.dayOfWeek
    val abreHoy = apertura(hoy, estacion)
    return when {
        min < abreHoy -> "La estación está cerrada. Abre hoy a las ${hhmm(abreHoy)}."
        min >= CIERRE -> {
            val manana = DayOfWeek.entries[(hoy.ordinal + 1) % 7]
            "La estación ya cerró. Mañana abre a las ${hhmm(apertura(manana, estacion))}."
        }
        else -> "No hay trenes por ahora."
    }
}
