package cl.sebag20xx.altoke.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import cl.sebag20xx.altoke.MainViewModel
import cl.sebag20xx.altoke.UiState
import cl.sebag20xx.altoke.data.LIMACHE
import cl.sebag20xx.altoke.data.Sentido
import cl.sebag20xx.altoke.data.nombreDe

private enum class Fase { PREGUNTA, CERCANA, LISTA, SENTIDO }

/** Primer uso: ubicación opcional → estación sugerida o lista → sentido. */
@Composable
fun Bienvenida(st: UiState, vm: MainViewModel) {
    val ctx = LocalContext.current
    var fase by rememberSaveable { mutableStateOf(if (st.estacion != null) Fase.SENTIDO else Fase.PREGUNTA) }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { vm.ubicar(); fase = Fase.CERCANA } else fase = Fase.LISTA
    }

    if (fase == Fase.LISTA) {
        BackHandler { fase = Fase.PREGUNTA }
        Elegir(st, vm, onElegir = { vm.elegirEstacion(it); fase = Fase.SENTIDO }, onVolver = { fase = Fase.PREGUNTA })
        return
    }
    if (fase != Fase.PREGUNTA) BackHandler { fase = Fase.PREGUNTA }

    val t = LocalTablero.current
    // Con scroll: en horizontal o con letra grande, la segunda opción no debe quedar fuera de la pantalla.
    BoxWithConstraints(Modifier.fillMaxSize().background(t.suelo).windowInsetsPadding(WindowInsets.safeDrawing)) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("ALTOKE", style = Tipo.marca, color = t.tinta)
        Column(Modifier.padding(top = 32.dp)) {
        when (fase) {
            Fase.PREGUNTA -> Pregunta(
                onUbicacion = {
                    val ya = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (ya) { vm.ubicar(); fase = Fase.CERCANA } else permiso.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                },
                onLista = { fase = Fase.LISTA },
            )
            Fase.CERCANA -> Cercana(
                st,
                onUsar = { id -> vm.elegirEstacion(id); fase = Fase.SENTIDO },
                onLista = { fase = Fase.LISTA },
            )
            Fase.SENTIDO -> ElegirSentido(st.estacion ?: LIMACHE, vm::elegirSentido)
            Fase.LISTA -> Unit
        }
        }
    }
    }
}

@Composable
private fun ColumnScope.Pregunta(onUbicacion: () -> Unit, onLista: () -> Unit) {
    val t = LocalTablero.current
    Text("¿Cuál es tu estación?", style = Tipo.grande.copy(fontSize = 36.sp), color = t.tinta, modifier = Modifier.semantics { heading() })
    Spacer(Modifier.size(12.dp))
    Text(
        "Con tu ubicación te sugerimos la más cercana. Se usa solo en tu teléfono: no se envía ni se guarda.",
        fontSize = 16.sp, lineHeight = 23.sp, color = t.suave,
    )
    Spacer(Modifier.size(28.dp))
    Boton("Usar mi ubicación", principal = true, icono = { Icon(Iconos.ubicacion, null, Modifier.size(20.dp), tint = it) }, onClick = onUbicacion)
    Spacer(Modifier.size(10.dp))
    Boton("Elegir de la lista", principal = false, onClick = onLista)
}

@Composable
private fun ColumnScope.Cercana(st: UiState, onUsar: (Int) -> Unit, onLista: () -> Unit) {
    val t = LocalTablero.current
    val primera = st.cercanas.firstOrNull()
    when {
        st.ubicando || (primera == null && !st.sinUbicacion) -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp), color = t.tinta, strokeWidth = 3.dp)
                Spacer(Modifier.size(12.dp))
                Text("Buscando tu estación más cercana…", fontSize = 16.sp, color = t.suave)
            }
            Spacer(Modifier.size(28.dp))
            Boton("Elegir de la lista", principal = false, onClick = onLista)
        }
        primera == null -> {
            Text("No pudimos obtener tu ubicación", style = Tipo.titulo, color = t.tinta)
            Spacer(Modifier.size(8.dp))
            Text("Revisa que la ubicación del teléfono esté activada, o elige tu estación de la lista.", fontSize = 16.sp, color = t.suave)
            Spacer(Modifier.size(28.dp))
            Boton("Elegir de la lista", principal = true, onClick = onLista)
        }
        else -> {
            Text(primera.estacion.nombre, style = Tipo.gigante.copy(fontSize = 56.sp, lineHeight = 58.sp), color = t.tinta, modifier = Modifier.semantics { heading() })
            Text("Es la más cercana: a ${distancia(primera.metros)} de ti", fontSize = 16.sp, color = t.suave)
            Spacer(Modifier.size(20.dp))
            Column(Modifier.fillMaxWidth().background(t.panel, RoundedCornerShape(8.dp))) {
                st.cercanas.drop(1).forEachIndexed { i, c ->
                    if (i > 0) Box(Modifier.fillMaxWidth().heightIn(min = 1.dp).background(t.linea))
                    Row(
                        Modifier.fillMaxWidth().clickable(onClickLabel = "Usar ${c.estacion.nombre}") { onUsar(c.estacion.id) }
                            .padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(c.estacion.nombre, fontSize = 16.sp, color = t.tinta, modifier = Modifier.weight(1f))
                        Text(distancia(c.metros), fontSize = 14.sp, color = t.gris)
                    }
                }
            }
            Spacer(Modifier.size(24.dp))
            Boton("Usar ${primera.estacion.nombre}", principal = true) { onUsar(primera.estacion.id) }
            Spacer(Modifier.size(10.dp))
            Boton("Elegir otra", principal = false, onClick = onLista)
        }
    }
}

@Composable
private fun ColumnScope.ElegirSentido(estacion: Int, onSentido: (Sentido) -> Unit) {
    val t = LocalTablero.current
    Text("¿Hacia dónde vas desde ${nombreDe(estacion)}?", style = Tipo.grande, color = t.tinta, modifier = Modifier.semantics { heading() })
    Spacer(Modifier.size(8.dp))
    Text("Lo verás primero cada vez que abras la app. Lo cambias con un toque.", fontSize = 16.sp, lineHeight = 23.sp, color = t.suave)
    Spacer(Modifier.size(28.dp))
    OpcionSentido(
        "Hacia Puerto", "Viña del Mar, Valparaíso", principal = true, izquierda = true,
    ) { onSentido(Sentido.PUERTO) }
    Spacer(Modifier.size(10.dp))
    OpcionSentido(
        if (estacion == LIMACHE) "Llegando a Limache" else "Hacia Limache",
        if (estacion == LIMACHE) "Trenes que llegan aquí" else "Quilpué, Villa Alemana, Limache",
        principal = false, izquierda = false,
    ) { onSentido(Sentido.LIMACHE) }
}

@Composable
private fun OpcionSentido(titulo: String, sub: String, principal: Boolean, izquierda: Boolean, onClick: () -> Unit) {
    val t = LocalTablero.current
    val fondo = if (principal) t.sel else Color.Transparent
    val tinta = if (principal) t.selTinta else t.tinta
    Row(
        Modifier.fillMaxWidth().heightIn(min = 88.dp).clip(RoundedCornerShape(8.dp)).background(fondo)
            .then(if (principal) Modifier else Modifier.border(1.dp, t.borde, RoundedCornerShape(8.dp)))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (izquierda) Icon(Iconos.izquierda, null, tint = tinta, modifier = Modifier.size(26.dp).padding(end = 4.dp))
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(titulo, style = Tipo.titulo.copy(fontSize = 28.sp), color = tinta)
            Text(sub, fontSize = 14.sp, color = tinta.copy(alpha = .8f))
        }
        if (!izquierda) Icon(Iconos.derecha, null, tint = tinta, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun Boton(texto: String, principal: Boolean, icono: (@Composable (Color) -> Unit)? = null, onClick: () -> Unit) {
    val t = LocalTablero.current
    val tinta = if (principal) t.selTinta else t.tinta
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(28.dp))
            .background(if (principal) t.sel else Color.Transparent)
            .then(if (principal) Modifier else Modifier.border(1.dp, t.borde, RoundedCornerShape(28.dp)))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        icono?.invoke(tinta)
        if (icono != null) Spacer(Modifier.size(8.dp))
        Text(texto, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = tinta)
    }
}

private fun distancia(m: Int) = if (m < 1000) "$m m" else "%.1f km".format(m / 1000.0).replace('.', ',')
