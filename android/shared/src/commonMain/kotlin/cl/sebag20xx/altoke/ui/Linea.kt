package cl.sebag20xx.altoke.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.sebag20xx.altoke.UiState
import cl.sebag20xx.altoke.data.ESTACIONES
import cl.sebag20xx.altoke.data.ID_EL_SALTO
import cl.sebag20xx.altoke.data.LIMACHE
import cl.sebag20xx.altoke.data.Sentido
import cl.sebag20xx.altoke.data.Tren
import cl.sebag20xx.altoke.data.abreviado
import cl.sebag20xx.altoke.data.sinTrenes

/** Toda la línea: trenes hacia Puerto a la izquierda, hacia Limache a la derecha. */
@Composable
fun PantallaLinea(st: UiState, onElegir: (Int) -> Unit) {
    val t = LocalTablero.current
    val lista = rememberLazyListState()
    // Solo se baja hasta tu estación cuando hay trenes; si no, el aviso de arriba debe verse.
    val hayTrenes = st.linea.isNotEmpty()
    LaunchedEffect(hayTrenes) { if (hayTrenes) lista.scrollToItem(maxOf(0, (st.estacion ?: 1) - 3)) }
    LazyColumn(state = lista, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 12.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Iconos.izquierda, null, tint = t.gris, modifier = Modifier.size(14.dp))
                    Text(" PUERTO", style = Tipo.columna, color = t.gris)
                }
                Box(Modifier.width(140.dp))
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text("LIMACHE ", style = Tipo.columna, color = t.gris)
                    Icon(Iconos.derecha, null, tint = t.gris, modifier = Modifier.size(14.dp))
                }
            }
            if (st.linea.isEmpty()) Text(
                if (st.cargando) "Buscando los trenes…" else sinTrenes(st.estacion),
                fontSize = 14.sp, color = t.gris, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(8.dp),
            )
        }
        items(ESTACIONES, key = { it.id }) { e ->
            val enEst = { s: Sentido -> st.linea.filter { it.sentido == s && it.proxima == e.id && (it.minutos == 0 || it.vieneDe == null) } }
            val sig = e.id + 1
            val enTramo = { s: Sentido ->
                st.linea.filter { x -> x.sentido == s && x.minutos > 0 && x.vieneDe != null && setOf(x.vieneDe, x.proxima) == setOf(e.id, sig) }
            }
            Column {
                FilaLinea(izq = enEst(Sentido.PUERTO), der = enEst(Sentido.LIMACHE)) {
                    val sel = e.id == st.estacion
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Elegir ${e.nombre}") { onElegir(e.id) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Box(
                            Modifier.size(if (sel) 18.dp else 14.dp).clip(CircleShape).background(if (sel) t.sel else t.suelo)
                                .border(3.dp, if (sel) t.sel else t.gris, CircleShape)
                        )
                        Text(
                            e.nombre, fontSize = 14.sp, textAlign = TextAlign.Center,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, color = t.tinta,
                        )
                    }
                }
                if (e.id < LIMACHE) {
                    FilaLinea(izq = enTramo(Sentido.PUERTO), der = enTramo(Sentido.LIMACHE)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.width(4.dp).height(if (e.id == ID_EL_SALTO) 10.dp else 22.dp).background(t.borde))
                            if (e.id == ID_EL_SALTO) {
                                Text("Valencia (sin horarios)", fontSize = 12.sp, color = t.gris)
                                Box(Modifier.width(4.dp).height(10.dp).background(t.borde))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaLinea(izq: List<Tren>, der: List<Tren>, centro: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.End) { izq.forEach { Chip(it) } }
        Box(Modifier.width(140.dp), contentAlignment = Alignment.Center) { centro() }
        FlowRow(Modifier.weight(1f)) { der.forEach { Chip(it) } }
    }
}

/** Tren en la línea: hacia Puerto relleno, hacia Limache con borde; además flecha y texto. */
@Composable
private fun Chip(x: Tren) {
    val t = LocalTablero.current
    val puerto = x.sentido == Sentido.PUERTO
    val tinta = if (puerto) t.selTinta else t.tinta
    val texto = (if (x.minutos == 0) "llegando" else "${x.minutos} min") + (if (x.doble) " ×2" else "") +
        if (x.corto) " · ${abreviado(x.terminaEn)}" else ""
    Row(
        Modifier.padding(2.dp).clip(RoundedCornerShape(50))
            .background(if (puerto) t.sel else t.panel)
            .then(if (puerto) Modifier else Modifier.border(if (x.corto) 2.dp else 1.dp, if (x.corto) t.alerta else t.borde, RoundedCornerShape(50)))
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .semantics(mergeDescendants = true) { contentDescription = (if (puerto) "Hacia Puerto, " else if (x.corto) "Hacia ${x.terminaEn}, " else "Hacia Limache, ") + texto },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (puerto) Icon(Iconos.izquierda, null, tint = tinta, modifier = Modifier.size(12.dp))
        Text(texto, color = tinta, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 3.dp))
        if (!puerto) Icon(Iconos.derecha, null, tint = tinta, modifier = Modifier.size(12.dp))
    }
}
