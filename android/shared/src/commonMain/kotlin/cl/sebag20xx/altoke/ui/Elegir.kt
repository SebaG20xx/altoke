package cl.sebag20xx.altoke.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.sebag20xx.altoke.MainViewModel
import cl.sebag20xx.altoke.UiState
import cl.sebag20xx.altoke.data.ESTACIONES
import cl.sebag20xx.altoke.data.ID_EL_SALTO
import cl.sebag20xx.altoke.data.LIMACHE
import cl.sebag20xx.altoke.data.sinTrenes
import cl.sebag20xx.altoke.data.Sentido
import cl.sebag20xx.altoke.data.VALENCIA

/** Selector de estación como tablero: cada estación con su próximo tren hacia Puerto y hacia Limache. */
@Composable
fun Elegir(st: UiState, vm: MainViewModel, onElegir: (Int) -> Unit, onVolver: (() -> Unit)?) {
    val t = LocalTablero.current
    var q by rememberSaveable { mutableStateOf("") }
    DisposableEffect(Unit) {
        vm.verSelector(true)
        onDispose { vm.verSelector(false) }
    }
    val cercana = st.cercanas.firstOrNull()

    Column(Modifier.fillMaxSize().background(t.suelo).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(Modifier.padding(start = 4.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onVolver != null) IconButton(onClick = onVolver) { Icon(Iconos.volver, "Volver", tint = t.tinta) }
            else Box(Modifier.width(16.dp))
            Text("Elegir estación", style = Tipo.estacion.copy(fontSize = 26.sp), color = t.tinta, modifier = Modifier.semantics { heading() })
        }
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().heightIn(min = 52.dp)
                .background(t.panel, RoundedCornerShape(26.dp)).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Iconos.buscar, null, tint = t.gris, modifier = Modifier.size(20.dp))
            BasicTextField(
                q, { q = it }, singleLine = true,
                textStyle = TextStyle(fontSize = 16.sp, color = t.tinta),
                cursorBrush = SolidColor(t.tinta),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                decorationBox = { campo ->
                    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 10.dp), contentAlignment = Alignment.CenterStart) {
                        if (q.isEmpty()) Text("Buscar estación", fontSize = 16.sp, color = t.gris)
                        campo()
                    }
                },
            )
        }
        if (st.resumen.isNotEmpty() && st.resumen.values.all { r -> r.values.all { it == null } }) {
            Text(
                sinTrenes(null).replace("La estación está", "Las estaciones están").replace("La estación ya cerró", "Las estaciones ya cerraron"),
                fontSize = 14.sp, color = t.suave, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
        Row(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("ESTACIÓN", style = Tipo.columna, color = t.gris, modifier = Modifier.weight(1f))
            Row(Modifier.width(76.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Icon(Iconos.izquierda, null, tint = t.gris, modifier = Modifier.size(12.dp))
                Text(" PUERTO", style = Tipo.columna, color = t.gris)
            }
            Row(Modifier.width(76.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Text("LIMACHE ", style = Tipo.columna, color = t.gris)
                Icon(Iconos.derecha, null, tint = t.gris, modifier = Modifier.size(12.dp))
            }
        }

        val filtro = normal(q)
        val lista = ESTACIONES.filter { filtro.isEmpty() || normal(it.nombre).contains(filtro) }
        LazyColumn(Modifier.weight(1f)) {
            items(lista, key = { it.id }) { e ->
                val tuya = e.id == st.estacion
                val nota = when {
                    tuya -> "tu estación"
                    cercana?.estacion?.id == e.id -> "la más cercana · ${distancia(cercana.metros)}"
                    else -> null
                }
                val r = st.resumen[e.id]
                Row(
                    Modifier.fillMaxWidth().background(if (tuya) t.panel else Color.Transparent)
                        .clickable(onClickLabel = "Elegir ${e.nombre}") { onElegir(e.id) }
                        .padding(horizontal = 20.dp, vertical = 8.dp).heightIn(min = 40.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(e.nombre, fontSize = 16.sp, fontWeight = if (tuya) FontWeight.Bold else FontWeight.Normal, color = t.tinta)
                        nota?.let { Text(it, fontSize = 12.sp, color = t.gris) }
                    }
                    Minutos(r?.get(Sentido.PUERTO), cargado = r != null, "hacia Puerto")
                    Minutos(r?.get(Sentido.LIMACHE), cargado = r != null, if (e.id == LIMACHE) "llegando a Limache" else "hacia Limache")
                }
                Box(Modifier.fillMaxWidth().heightIn(min = 1.dp).background(t.linea))
                if (e.id == ID_EL_SALTO && filtro.isEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                        Text(VALENCIA.nombre, fontSize = 16.sp, color = t.gris)
                        Text("estación nueva, todavía sin horarios", fontSize = 12.sp, color = t.gris)
                    }
                    Box(Modifier.fillMaxWidth().heightIn(min = 1.dp).background(t.linea))
                }
            }
        }
    }
}

@Composable
private fun Minutos(min: Int?, cargado: Boolean, sentido: String) {
    val t = LocalTablero.current
    val dicho = when {
        !cargado -> "$sentido: consultando"
        min == null -> "$sentido: sin trenes"
        min == 0 -> "$sentido: llegando"
        else -> "$sentido: $min minutos"
    }
    Text(
        when {
            !cargado -> "…"
            min == null -> "—"
            min == 0 -> "ya"
            else -> "$min"
        },
        style = Tipo.minFila.copy(fontSize = 22.sp), color = t.tinta, textAlign = TextAlign.End,
        modifier = Modifier.width(76.dp).semantics { contentDescription = dicho },
    )
}

private fun distancia(m: Int) = metrosOKm(m)

/** Para buscar sin importar tildes: "peñablanca" y "penablanca" calzan. */
private fun normal(s: String) = s.trim().lowercase().map { c -> TILDES[c] ?: c }.joinToString("")

private val TILDES = mapOf('á' to 'a', 'é' to 'e', 'í' to 'i', 'ó' to 'o', 'ú' to 'u', 'ü' to 'u', 'ñ' to 'n')
