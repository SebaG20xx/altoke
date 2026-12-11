package cl.sebag20xx.altoke.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import cl.sebag20xx.altoke.MainActivity
import cl.sebag20xx.altoke.R
import cl.sebag20xx.altoke.data.LIMACHE
import cl.sebag20xx.altoke.data.MervalApi
import cl.sebag20xx.altoke.data.PUERTO
import cl.sebag20xx.altoke.data.Sentido
import cl.sebag20xx.altoke.data.Servicio
import cl.sebag20xx.altoke.data.abreviado
import cl.sebag20xx.altoke.data.corto
import cl.sebag20xx.altoke.data.nombreDe
import cl.sebag20xx.altoke.data.sinTrenes
import cl.sebag20xx.altoke.data.terminaEn
import cl.sebag20xx.altoke.ui.hora

/**
 * Widget de la pantalla de inicio: próximos trenes de la estación y el sentido elegidos en la app.
 *
 * Android solo deja actualizar un widget cada 30 min (más al abrir la app o al tocar ⟳), así que
 * muestra la HORA a la que pasa cada tren y no los minutos que faltan: la hora sigue siendo cierta
 * aunque el widget no se haya refrescado.
 */
class AltokeWidget : GlanceAppWidget() {

    private sealed interface Datos {
        data object Cargando : Datos
        data object SinEstacion : Datos
        data class Error(val titulo: String, val mensaje: String) : Datos
        data class Trenes(val titulo: String, val leido: Long, val servicios: List<Servicio>, val vacio: String) : Datos
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        // Tocar el nombre abre la configuración de ESTE widget (el data distingue un widget de otro).
        val configurar = Intent(context, ConfigWidget::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            .setData(Uri.parse("altoke://widget/$widgetId"))
        provideContent {
            // Los datos se cargan aquí dentro y no antes de provideContent: mientras el widget está
            // activo, update() solo vuelve a dibujar, así que cada recarga cambia VERSION y eso
            // relanza la consulta.
            val version = currentState(VERSION) ?: 0L
            var datos by remember { mutableStateOf<Datos>(Datos.Cargando) }
            LaunchedEffect(version) { datos = cargar(context, widgetId) }
            Contenido(datos, configurar)
        }
    }

    private suspend fun cargar(context: Context, widgetId: Int): Datos {
        val (estacion, sentido) = elegido(context, widgetId) ?: return Datos.SinEstacion
        val titulo = nombreDe(estacion) + when {
            sentido == Sentido.PUERTO -> " → Puerto"
            estacion == LIMACHE -> " · llegando"
            else -> " → Limache"
        }
        val salidas = MervalApi().salidas(estacion, sentido) ?: return Datos.SinEstacion
        salidas.error?.let { return Datos.Error(titulo, "$it.") }
        return Datos.Trenes(titulo, System.currentTimeMillis(), salidas.servicios.take(3), sinTrenes(estacion))
    }

    @Composable
    private fun Contenido(d: Datos, configurar: Intent) {
        Column(
            GlanceModifier.fillMaxSize().cornerRadius(16.dp).background(PANEL).padding(14.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            when (d) {
                Datos.Cargando -> {
                    Text("ALTOKE", style = TextStyle(color = GRIS, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.height(6.dp))
                    Text("Cargando…", style = TextStyle(color = GRIS, fontSize = 14.sp))
                }
                Datos.SinEstacion -> {
                    Text("ALTOKE", style = TextStyle(color = GRIS, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.height(6.dp))
                    Text(
                        "Toca aquí para elegir la estación.", style = TextStyle(color = TINTA, fontSize = 15.sp),
                        modifier = GlanceModifier.clickable(actionStartActivity(configurar)),
                    )
                }
                is Datos.Error -> {
                    Cabecera(d.titulo, configurar)
                    Spacer(GlanceModifier.height(6.dp))
                    Text(d.mensaje, style = TextStyle(color = GRIS, fontSize = 14.sp))
                }
                is Datos.Trenes -> {
                    Cabecera(d.titulo, configurar)
                    Spacer(GlanceModifier.height(6.dp))
                    if (d.servicios.isEmpty()) {
                        Text(d.vacio, style = TextStyle(color = GRIS, fontSize = 14.sp))
                    } else {
                        d.servicios.forEach { Fila(it, d.leido) }
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    Text("actualizado ${hora(d.leido)}", style = TextStyle(color = GRIS, fontSize = 11.sp))
                }
            }
        }
    }

    @Composable
    private fun Cabecera(titulo: String, configurar: Intent) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                titulo, maxLines = 1,
                style = TextStyle(color = TINTA, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity(configurar)),
            )
            Image(
                ImageProvider(R.drawable.ic_widget_sentido), contentDescription = "Cambiar sentido",
                colorFilter = ColorFilter.tint(GRIS),
                modifier = GlanceModifier.size(28.dp).padding(2.dp).clickable(actionRunCallback<CambiarSentido>()),
            )
            Spacer(GlanceModifier.width(4.dp))
            Image(
                ImageProvider(R.drawable.ic_widget_refrescar), contentDescription = "Actualizar",
                colorFilter = ColorFilter.tint(GRIS),
                modifier = GlanceModifier.size(28.dp).padding(2.dp).clickable(actionRunCallback<Refrescar>()),
            )
        }
    }

    @Composable
    private fun Fila(sv: Servicio, leido: Long) {
        // Hacia Limache se dice hasta dónde llega (algunos terminan en Sargento Aldea); hacia Puerto, todos llegan.
        val destino = when {
            sv.terminaEn.isEmpty() || sv.terminaEn == "Puerto" -> null
            sv.terminaEn == "Limache" -> "hasta Limache"
            else -> "hasta ${abreviado(sv.terminaEn)}"
        }
        val extra = listOfNotNull(destino, "doble".takeIf { sv.doble }).joinToString(" · ")
        Row(GlanceModifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                (if (sv.estimado) "~" else "") + hora(leido + sv.minutos * 60_000L),
                style = TextStyle(color = TINTA, fontSize = 20.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(GlanceModifier.width(10.dp))
            Text(
                extra, maxLines = 1,
                style = TextStyle(
                    color = if (sv.corto) ALERTA else GRIS, fontSize = 13.sp,
                    fontWeight = if (sv.corto) FontWeight.Bold else FontWeight.Normal,
                ),
            )
        }
    }

    companion object {
        // Los mismos colores de la app (Theme.kt), claro y oscuro.
        private val PANEL = ColorProvider(day = Color.White, night = Color(0xFF1C2128))
        private val TINTA = ColorProvider(day = Color(0xFF111418), night = Color.White)
        private val GRIS = ColorProvider(day = Color(0xFF5A6470), night = Color(0xFF9AA4AE))
        private val ALERTA = ColorProvider(day = Color(0xFF8A5200), night = Color(0xFFFFB000))

        private val VERSION = longPreferencesKey("version")

        /** Vuelve a consultar la API para un widget. */
        suspend fun recargar(context: Context, glanceId: GlanceId) {
            updateAppWidgetState(context, glanceId) { it[VERSION] = System.currentTimeMillis() }
            AltokeWidget().update(context, glanceId)
        }

        /** Recarga todos los widgets (p. ej. al salir de la app). */
        suspend fun actualizar(context: Context) {
            GlanceAppWidgetManager(context).getGlanceIds(AltokeWidget::class.java).forEach { recargar(context, it) }
        }

        private fun prefs(context: Context) = context.getSharedPreferences("altoke_widgets", Context.MODE_PRIVATE)

        /** Estación y sentido guardados para un widget, o null si todavía no tiene. */
        fun config(context: Context, widgetId: Int): Pair<Int, Sentido>? {
            val p = prefs(context)
            val estacion = p.getInt("estacion_$widgetId", 0).takeIf { it in 1..20 } ?: return null
            val sentido = p.getString("sentido_$widgetId", null)?.let { n -> Sentido.entries.firstOrNull { it.name == n } } ?: return null
            return estacion to sentido
        }

        /** Lo del widget o, si no tiene (p. ej. se agregó sin configurar), lo elegido en la app. */
        fun elegido(context: Context, widgetId: Int): Pair<Int, Sentido>? = config(context, widgetId) ?: run {
            val p = context.getSharedPreferences("altoke", Context.MODE_PRIVATE)
            val estacion = p.getInt("estacion", 0).takeIf { it in 1..20 } ?: return null
            val sentido = p.getString("sentido", null)?.let { n -> Sentido.entries.firstOrNull { it.name == n } } ?: return null
            estacion to sentido
        }

        suspend fun guardar(context: Context, widgetId: Int, estacion: Int, sentido: Sentido) {
            prefs(context).edit().putInt("estacion_$widgetId", estacion).putString("sentido_$widgetId", sentido.name).apply()
            recargar(context, GlanceAppWidgetManager(context).getGlanceIdBy(widgetId))
        }

        fun olvidar(context: Context, widgetIds: IntArray) {
            val e = prefs(context).edit()
            widgetIds.forEach { e.remove("estacion_$it").remove("sentido_$it") }
            e.apply()
        }
    }
}

/** Botón ⟳: vuelve a consultar la API. */
class Refrescar : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        AltokeWidget.recargar(context, glanceId)
    }
}

/** Botón ⇄: invierte el sentido de este widget (desde Puerto solo se puede ir a Limache). */
class CambiarSentido : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val (estacion, sentido) = AltokeWidget.elegido(context, widgetId) ?: return
        if (estacion == PUERTO) return
        val otro = if (sentido == Sentido.PUERTO) Sentido.LIMACHE else Sentido.PUERTO
        AltokeWidget.guardar(context, widgetId, estacion, otro)
    }
}

class AltokeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AltokeWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        AltokeWidget.olvidar(context, appWidgetIds)
    }
}
