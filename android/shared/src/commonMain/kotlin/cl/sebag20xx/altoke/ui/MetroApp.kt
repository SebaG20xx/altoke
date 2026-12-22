package cl.sebag20xx.altoke.ui

import cl.sebag20xx.altoke.plataforma.Atras
import cl.sebag20xx.altoke.plataforma.Config
import cl.sebag20xx.altoke.plataforma.ahoraMs
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import cl.sebag20xx.altoke.MainViewModel
import cl.sebag20xx.altoke.UiState
import cl.sebag20xx.altoke.data.LIMACHE
import cl.sebag20xx.altoke.data.PUERTO
import cl.sebag20xx.altoke.data.Sentido
import cl.sebag20xx.altoke.data.Servicio
import cl.sebag20xx.altoke.data.Tren
import cl.sebag20xx.altoke.data.abreviado
import cl.sebag20xx.altoke.data.corto
import cl.sebag20xx.altoke.data.terminaEn
import cl.sebag20xx.altoke.data.nombreDe
import cl.sebag20xx.altoke.data.sinTrenes
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetroApp(vm: MainViewModel) {
    val st by vm.state.collectAsState()
    var selector by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var info by remember { mutableStateOf(false) }

    if (!st.configurado) {
        Bienvenida(st, vm)
        return
    }
    if (selector) {
        Atras { selector = false }
        Elegir(st, vm, onElegir = { vm.elegirEstacion(it); selector = false }, onVolver = { selector = false })
        return
    }

    // En Línea, atrás vuelve primero a Mi estación.
    Atras(activo = tab != 0) { tab = 0 }

    val t = LocalTablero.current
    val colores = NavigationBarItemDefaults.colors(
        selectedIconColor = t.tinta, selectedTextColor = t.tinta, indicatorColor = t.linea,
        unselectedIconColor = t.gris, unselectedTextColor = t.gris,
    )
    Scaffold(
        containerColor = t.suelo,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            NavigationBar(containerColor = t.panel) {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 }, colors = colores,
                    icon = { Icon(Iconos.tablero, contentDescription = null) },
                    label = { Text("Mi estación", fontWeight = if (tab == 0) FontWeight.Bold else FontWeight.Medium) },
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 }, colors = colores,
                    icon = { Icon(Iconos.linea, contentDescription = null) },
                    label = { Text("Línea", fontWeight = if (tab == 1) FontWeight.Bold else FontWeight.Medium) },
                )
            }
        },
    ) { pad ->
        PullToRefreshBox(
            isRefreshing = st.manual,
            onRefresh = vm::refrescarManual,
            modifier = Modifier.padding(pad).fillMaxSize(),
        ) {
            when (tab) {
                0 -> PantallaEstacion(
                    st,
                    onCambiar = { selector = true },
                    onSentido = vm::elegirSentido,
                    onReintentar = vm::refrescar,
                    onInfo = { info = true },
                )
                else -> {
                    DisposableEffect(Unit) {
                        vm.verLinea(true)
                        onDispose { vm.verLinea(false) }
                    }
                    PantallaLinea(st, onElegir = { vm.elegirEstacion(it); tab = 0 })
                }
            }
        }
    }

    if (info) Acerca { info = false }
}

@Composable
private fun PantallaEstacion(
    st: UiState,
    onCambiar: () -> Unit,
    onSentido: (Sentido) -> Unit,
    onReintentar: () -> Unit,
    onInfo: () -> Unit,
) {
    val t = LocalTablero.current
    val id = st.estacion ?: return
    val s = st.sentido ?: return
    val p = st.principal
    val servicios = p?.servicios.orEmpty()
    val primero = servicios.firstOrNull()
    val siguientes = servicios.drop(1)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
        item(key = "cabecera") { Cabecera(st, onInfo) }

        item(key = "estacion") {
            Row(
                Modifier.padding(horizontal = 8.dp).fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = "Cambiar estación", onClick = onCambiar).padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Estás en", fontSize = 13.sp, color = t.gris)
                    Text(nombreDe(id), style = Tipo.estacion, color = t.tinta)
                }
                Text("Cambiar", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = t.gris)
                Icon(Iconos.abajo, null, tint = t.gris, modifier = Modifier.size(18.dp))
            }
        }

        item(key = "sentido") { SelectorSentido(s, id, onSentido) }

        item(key = "proximo") {
            Column(
                Modifier.padding(start = 12.dp, end = 12.dp, top = 14.dp).fillMaxWidth()
                    .background(t.panel, RoundedCornerShape(8.dp)).padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(tituloProximo(id, s), style = Tipo.titulo, color = t.tinta, modifier = Modifier.semantics { heading() })
                when {
                    p == null && st.cargando -> Text("Cargando…", fontSize = 16.sp, color = t.gris)
                    p == null -> Text(
                        "Puerto es la terminal: desde aquí los trenes solo van hacia Limache.",
                        fontSize = 16.sp, color = t.suave,
                    )
                    p.error != null -> {
                        Text("${p.error}.", fontSize = 16.sp, color = t.suave)
                        TextButton(onClick = onReintentar) { Text("Reintentar") }
                    }
                    primero == null -> Text(
                        sinTrenes(id),
                        fontSize = 16.sp, color = t.suave,
                    )
                    else -> Proximo(primero, tren(st, primero), st.atrasos[primero.idServicio], id)
                }
                if (primero != null) p?.aviso?.let { Text(it, fontSize = 13.sp, color = t.gris) }
                p?.incidencias?.forEach { Text("Aviso: $it", fontSize = 14.sp, color = t.alerta) }
            }
        }

        if (siguientes.isNotEmpty()) {
            item(key = "columnas") {
                Row(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("MIN", style = Tipo.columna, color = t.gris, modifier = Modifier.width(56.dp))
                    Text("VIENE DE", style = Tipo.columna, color = t.gris, modifier = Modifier.weight(1f))
                    Text("PASA", style = Tipo.columna, color = t.gris, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
                }
            }
            items(siguientes, key = { it.idServicio }) { sv ->
                FilaTablero(sv, tren(st, sv), st.atrasos[sv.idServicio], id, Modifier.animateItem())
            }
        }

        item(key = "otro") { OtroSentido(st, onSentido) }

        item(key = "pie") {
            Text(
                "App no oficial: no representa a EFE ni a Metro Valparaíso",
                fontSize = 12.sp, color = t.gris, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun Cabecera(st: UiState, onInfo: () -> Unit) {
    val t = LocalTablero.current
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("ALTOKE", style = Tipo.marca, color = t.tinta, modifier = Modifier.weight(1f))
        val enVivo = st.actualizado != null && st.fallo == null
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (enVivo) t.vivo else t.gris))
        Spacer(Modifier.width(6.dp))
        Text(
            when {
                st.fallo != null && st.actualizado != null -> "sin conexión · datos de " + hora(st.actualizado)
                st.fallo != null -> "sin conexión"
                st.actualizado != null -> "en vivo · " + hora(st.actualizado)
                else -> "conectando…"
            },
            fontSize = 13.sp, color = t.gris,
        )
        IconButton(onClick = onInfo) { Icon(Iconos.info, contentDescription = "Acerca de AlToke", tint = t.gris) }
    }
}

@Composable
private fun SelectorSentido(actual: Sentido, estacion: Int, onSentido: (Sentido) -> Unit) {
    val t = LocalTablero.current
    val enPuerto = estacion == PUERTO
    Row(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp).fillMaxWidth()
            .border(1.dp, t.borde, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).selectableGroup(),
    ) {
        for (s in Sentido.entries) {
            val sel = s == actual
            val habilitado = !(s == Sentido.PUERTO && enPuerto)
            Row(
                Modifier.weight(1f).heightIn(min = 48.dp).background(if (sel) t.sel else Color.Transparent)
                    .selectable(selected = sel, enabled = habilitado, role = Role.RadioButton) { onSentido(s) }
                    .alpha(if (habilitado) 1f else .4f).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val color = if (sel) t.selTinta else t.gris
                if (s == Sentido.PUERTO) Icon(Iconos.izquierda, null, tint = color, modifier = Modifier.size(16.dp))
                BasicText(
                    if (s == Sentido.LIMACHE && estacion == LIMACHE) "Llegando a Limache" else s.titulo, style = TextStyle(color = color, fontWeight = FontWeight.SemiBold),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 15.sp),
                    modifier = Modifier.weight(1f, fill = false).padding(horizontal = 4.dp),
                )
                if (s == Sentido.LIMACHE) Icon(Iconos.derecha, null, tint = color, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun Proximo(sv: Servicio, tren: Tren?, atraso: Int?, estacion: Int) {
    val t = LocalTablero.current
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.semantics(mergeDescendants = true) {
        contentDescription = (if (sv.minutos == 0) "Llegando" else "${if (sv.estimado) "unos " else ""}${sv.minutos} minutos") +
            ", pasa a las ${pasa(sv.minutos)}" + (destino(sv, estacion)?.let { ", $it" } ?: "")
    }) {
        if (sv.minutos == 0) {
            Text("Llegando", style = Tipo.grande, color = if (atraso != null) t.alerta else t.tinta)
        } else {
            Text((if (sv.estimado) "~" else "") + sv.minutos, style = Tipo.gigante, color = if (atraso != null) t.alerta else t.tinta)
            Text(" min", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = t.tinta, modifier = Modifier.padding(bottom = 10.dp))
        }
        Spacer(Modifier.weight(1f))
        Text(pasa(sv.minutos), style = Tipo.hora, color = if (atraso != null) t.alerta else t.gris, modifier = Modifier.padding(bottom = 8.dp))
    }
    destino(sv, estacion)?.let {
        Text(it, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = if (sv.corto) t.alerta else t.suave)
    }
    Text(detalle(sv, tren, atraso, estacion, largo = true), fontSize = 15.sp, color = if (atraso != null) t.alerta else t.suave)
}

@Composable
private fun FilaTablero(sv: Servicio, tren: Tren?, atraso: Int?, estacion: Int, modifier: Modifier) {
    val t = LocalTablero.current
    Row(
        modifier.fillMaxWidth().background(if (atraso != null) t.alertaFondo else Color.Transparent)
            .padding(horizontal = 20.dp, vertical = 8.dp).heightIn(min = 44.dp)
            .clearAndSetSemantics {
                contentDescription = (if (sv.minutos == 0) "Llegando" else "${if (sv.estimado) "unos " else ""}${sv.minutos} minutos") +
                    ", " + detalle(sv, tren, atraso, estacion, largo = true) + ", pasa a las " + pasa(sv.minutos) +
                    (destino(sv, estacion)?.let { ", $it" } ?: "")
            },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (atraso != null) t.alerta else t.tinta
        Text((if (sv.estimado) "~" else "") + sv.minutos, style = Tipo.minFila, color = color, modifier = Modifier.width(56.dp))
        Column(Modifier.weight(1f)) {
            Text(detalle(sv, tren, atraso, estacion, largo = false), fontSize = 15.sp, color = t.tinta)
            destinoCorto(sv, estacion)?.let {
                Text(
                    it, fontSize = 13.sp, color = if (sv.corto) t.alerta else t.gris,
                    fontWeight = if (sv.corto) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
        Text(pasa(sv.minutos), style = Tipo.horaFila, color = color, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
    }
    Box(Modifier.padding(horizontal = 0.dp).fillMaxWidth().heightIn(min = 1.dp).background(t.linea))
}

@Composable
private fun OtroSentido(st: UiState, onSentido: (Sentido) -> Unit) {
    val t = LocalTablero.current
    val id = st.estacion ?: return
    val otroS = Sentido.entries.first { it != st.sentido }
    if (otroS == Sentido.PUERTO && id == PUERTO) return
    val o = st.otro ?: return
    if (o.error != null) return
    val prox = o.servicios.firstOrNull()
    val nombre = if (otroS == Sentido.LIMACHE && id == LIMACHE) "Llegando a Limache" else otroS.titulo
    val texto = when {
        prox == null -> "$nombre: sin trenes por ahora"
        prox.minutos == 0 -> "$nombre: uno llegando ahora"
        else -> "$nombre: el próximo en ${prox.minutos} min" + if (prox.corto) " (hasta ${abreviado(prox.terminaEn)})" else ""
    }
    Row(
        Modifier.padding(start = 12.dp, end = 12.dp, top = 14.dp).fillMaxWidth().heightIn(min = 52.dp)
            .border(1.dp, t.linea, RoundedCornerShape(8.dp)).clip(RoundedCornerShape(8.dp))
            .clickable(onClickLabel = "Ver ${otroS.titulo.lowercase()}") { onSentido(otroS) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, fontSize = 14.sp, color = t.gris, modifier = Modifier.weight(1f))
        Icon(Iconos.intercambiar, null, tint = t.gris, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun Acerca(onCerrar: () -> Unit) {
    val uri = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onCerrar,
        confirmButton = { TextButton(onClick = onCerrar) { Text("Entendido") } },
        dismissButton = { TextButton(onClick = { uri.openUri(POLITICA) }) { Text("Política de privacidad") } },
        title = { Text("Acerca de AlToke") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "AlToke no es una app oficial y no representa a ninguna entidad pública: " +
                        "no es de EFE ni de Metro Valparaíso (Merval).\n\n" +
                        "Los tiempos de llegada vienen de los datos públicos que publica Metro Valparaíso " +
                        "y pueden fallar. Si un tren se demora más de lo esperado, te lo marcamos como atrasado. " +
                        "Para información oficial, revisa las fuentes:"
                )
                FUENTES.forEach { (nombre, url) ->
                    TextButton(onClick = { uri.openUri(url) }) { Text(nombre) }
                }
                Text(
                    "No te pide cuenta ni tiene publicidad. Tu ubicación solo se usa para sugerirte " +
                        "la estación más cercana; no se guarda ni se envía.\n\n" +
                        "Tipografía Barlow Semi Condensed, licencia SIL Open Font License 1.1."
                )
            }
        },
    )
}

private const val POLITICA = "https://altoke.sebag20xx.cl/privacidad/"

/** Fuentes oficiales; Google Play exige enlazarlas porque la app muestra información de una empresa pública. */
private val FUENTES = listOf(
    "EFE: horarios del tren Limache–Puerto" to "https://www.efe.cl/nuestros-servicios/limache-puerto/servicio-y-trazado/",
    "EFE: frecuencias del tren Limache–Puerto" to "https://www.efe.cl/nuestros-servicios/limache-puerto/servicio-y-trazado/frecuencias/",
    "Ministerio de Transportes (gob.cl): tren Limache–Puerto" to "https://mtt.gob.cl/tren-limache-puerto-iniciara-marzo-con-aumento-en-la-capacidad-de-transporte-y-mejor-frecuencia/",
)

private fun tituloProximo(id: Int, s: Sentido) = when {
    s == Sentido.PUERTO -> "Próximo tren a Puerto"
    id == LIMACHE -> "Próximo tren llegando a Limache"
    else -> "Próximo tren hacia Limache"
}

/**
 * Hasta dónde llega el tren, para la tarjeta grande. Hacia Puerto no se dice (todos llegan a Puerto),
 * y en Limache tampoco (ahí solo aparecen los que llegan).
 */
private fun destino(sv: Servicio, estacion: Int): String? {
    val fin = sv.terminaEn
    return when {
        fin.isEmpty() || fin == "Puerto" || estacion == LIMACHE -> null
        !sv.corto -> "Va hasta Limache"
        nombreDe(estacion) == fin -> "Termina aquí, en $fin"
        else -> "Va solo hasta $fin, no llega a Limache"
    }
}

/** Lo mismo, corto, para las filas del tablero. */
private fun destinoCorto(sv: Servicio, estacion: Int): String? {
    val fin = sv.terminaEn
    return when {
        fin.isEmpty() || fin == "Puerto" || estacion == LIMACHE -> null
        nombreDe(estacion) == fin -> "termina aquí"
        else -> "hasta ${abreviado(fin)}"
    }
}

private fun tren(st: UiState, sv: Servicio): Tren? = st.posiciones.firstOrNull { it.idServicio == sv.idServicio }

/** De dónde viene el tren, en palabras. */
private fun detalle(sv: Servicio, tren: Tren?, atraso: Int?, estacion: Int, largo: Boolean): String {
    val partes = mutableListOf<String>()
    if (atraso != null) partes += "Atrasado +$atraso min"
    partes += when {
        sv.minutos == 0 -> "Llegando a la estación"
        tren == null -> if (largo) "Buscando dónde viene…" else "—"
        tren.vieneDe == null && tren.proxima == estacion -> "Sale desde aquí"
        tren.vieneDe == null -> "Sale de ${nombreDe(tren.proxima)}"
        else -> {
            val n = abs(tren.proxima - estacion) + 1
            if (largo) "Viene de ${nombreDe(tren.vieneDe)}, a $n ${if (n == 1) "estación" else "estaciones"}"
            else nombreDe(tren.vieneDe)
        }
    }
    if (sv.doble) partes += "doble"
    return partes.joinToString(" · ")
}

private fun pasa(minutos: Int): String = hora(ahoraMs() + minutos * 60_000L)

/** En la compilación demo el reloj se corre a las 08:12, para que las capturas muestren horario de servicio. */
private val desfase: Long by lazy {
    if (!Config.demo) 0L else {
        val t = local(ahoraMs())
        ((8 * 60 + 12) - (t.hour * 60 + t.minute)) * 60_000L
    }
}

private fun local(ms: Long) = Instant.fromEpochMilliseconds(ms).toLocalDateTime(TimeZone.currentSystemDefault())

/** Hora local HH:MM (la usa también el widget de Android). */
fun hora(ms: Long): String = local(ms + desfase).let { "${it.hour.toString().padStart(2, '0')}:${it.minute.toString().padStart(2, '0')}" }

/** 850 → "850 m"; 1234 → "1,2 km". */
internal fun metrosOKm(m: Int): String =
    if (m < 1000) "$m m" else ((m + 50) / 100).let { d -> "${d / 10},${d % 10} km" }
