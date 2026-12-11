package cl.sebag20xx.altoke.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.sebag20xx.altoke.data.ESTACIONES
import cl.sebag20xx.altoke.data.PUERTO
import cl.sebag20xx.altoke.data.Sentido
import cl.sebag20xx.altoke.ui.LocalTablero
import cl.sebag20xx.altoke.ui.MetroTheme
import cl.sebag20xx.altoke.ui.Tipo
import kotlinx.coroutines.launch

/**
 * Elegir la estación y el sentido de un widget. Se abre al agregar el widget y al tocar el nombre de
 * la estación en él. Cada widget guarda lo suyo, así se puede tener uno por estación.
 */
class ConfigWidget : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Si se cierra sin elegir, el sistema no agrega el widget.
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()

        // Parte con lo que ya tenía el widget o, si es nuevo, con lo elegido en la app.
        val prefs = getSharedPreferences("altoke", MODE_PRIVATE)
        val inicial = AltokeWidget.config(this, widgetId)
        val estacionInicial = inicial?.first ?: prefs.getInt("estacion", 0).takeIf { it in 1..20 } ?: 0
        val sentidoInicial = inicial?.second
            ?: prefs.getString("sentido", null)?.let { n -> Sentido.entries.firstOrNull { it.name == n } } ?: Sentido.PUERTO

        enableEdgeToEdge()
        setContent {
            MetroTheme {
                val t = LocalTablero.current
                val scope = rememberCoroutineScope()
                var estacion by mutableIntStateOf(estacionInicial)
                var sentido by mutableStateOf(if (estacionInicial == PUERTO) Sentido.LIMACHE else sentidoInicial)

                Column(Modifier.fillMaxSize().background(t.suelo).windowInsetsPadding(WindowInsets.safeDrawing)) {
                    Text("Widget de AlToke", style = Tipo.titulo, color = t.tinta, modifier = Modifier.padding(start = 20.dp, top = 16.dp, end = 20.dp))
                    Text("Elige la estación y hacia dónde vas.", fontSize = 15.sp, color = t.gris, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))

                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
                            .border(1.dp, t.borde, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).selectableGroup(),
                    ) {
                        for (s in Sentido.entries) {
                            val sel = s == sentido
                            val habilitado = !(s == Sentido.PUERTO && estacion == PUERTO)
                            Box(
                                Modifier.weight(1f).heightIn(min = 48.dp).background(if (sel) t.sel else Color.Transparent)
                                    .selectable(selected = sel, enabled = habilitado, role = Role.RadioButton) { sentido = s },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    s.titulo, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                                    color = if (sel) t.selTinta else if (habilitado) t.gris else t.gris.copy(alpha = .4f),
                                )
                            }
                        }
                    }

                    LazyColumn(Modifier.weight(1f).selectableGroup()) {
                        items(ESTACIONES, key = { it.id }) { e ->
                            val sel = e.id == estacion
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .selectable(selected = sel, role = Role.RadioButton) {
                                        estacion = e.id
                                        if (e.id == PUERTO) sentido = Sentido.LIMACHE
                                    }
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(
                                    Modifier.size(14.dp).clip(CircleShape)
                                        .background(if (sel) t.tinta else Color.Transparent)
                                        .border(2.dp, if (sel) t.tinta else t.borde, CircleShape),
                                )
                                Text(e.nombre, fontSize = 17.sp, color = t.tinta, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }

                    val listo = estacion in 1..20
                    Box(
                        Modifier.padding(16.dp).fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp))
                            .background(if (listo) t.sel else t.linea)
                            .clickable(enabled = listo) {
                                scope.launch {
                                    AltokeWidget.guardar(this@ConfigWidget, widgetId, estacion, sentido)
                                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                                    finish()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (listo) "Listo" else "Elige una estación", fontWeight = FontWeight.SemiBold, color = if (listo) t.selTinta else t.gris)
                    }
                }
            }
        }
    }

}
