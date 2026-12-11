package cl.sebag20xx.altoke.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Íconos de trazo, 24×24, en una sola familia (se tiñen con Icon). */
object Iconos {
    private fun trazo(nombre: String, ancho: Float = 2f, vararg paths: String): ImageVector =
        ImageVector.Builder(nombre, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach {
                addPath(
                    pathData = addPathNodes(it),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = ancho,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val izquierda = trazo("izquierda", 2.4f, "M19 12H5", "M11 6l-6 6 6 6")
    val derecha = trazo("derecha", 2.4f, "M5 12h14", "M13 6l6 6-6 6")
    val abajo = trazo("abajo", 2f, "M6 9l6 6 6-6")
    val volver = trazo("volver", 2f, "M19 12H5", "M11 6l-6 6 6 6")
    val intercambiar = trazo("intercambiar", 2f, "M7 4L3 8l4 4", "M3 8h14", "M17 20l4-4-4-4", "M21 16H7")
    val buscar = trazo("buscar", 2f, "M18 11a7 7 0 1 1-14 0a7 7 0 1 1 14 0", "M20 20l-4-4")
    val ubicacion = trazo("ubicacion", 2f, "M12 21s-7-6.2-7-11.5a7 7 0 0 1 14 0C19 14.8 12 21 12 21z", "M14.5 9.5a2.5 2.5 0 1 1-5 0a2.5 2.5 0 1 1 5 0")
    val tablero = trazo("tablero", 2f, "M4 6h16", "M4 12h16", "M4 18h10")
    val linea = trazo("linea", 2f, "M12 3v18", "M14 6a2 2 0 1 1-4 0a2 2 0 1 1 4 0", "M14 12a2 2 0 1 1-4 0a2 2 0 1 1 4 0", "M14 18a2 2 0 1 1-4 0a2 2 0 1 1 4 0")
    val info = trazo("info", 2f, "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0", "M12 11v5", "M12 8h.01")
}
