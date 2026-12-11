package cl.sebag20xx.altoke.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.remember
import cl.sebag20xx.altoke.recursos.Res
import cl.sebag20xx.altoke.recursos.barlow_sc_bold
import cl.sebag20xx.altoke.recursos.barlow_sc_semibold
import org.jetbrains.compose.resources.Font
import androidx.compose.runtime.ReadOnlyComposable

/** Paleta del tablero: paneles de alto contraste y un solo color de alerta, reservado para cambios. */
@Immutable
data class Tablero(
    val suelo: Color,
    val panel: Color,
    val linea: Color,
    val borde: Color,
    val tinta: Color,
    val suave: Color,
    val gris: Color,
    val alerta: Color,
    val alertaFondo: Color,
    val vivo: Color,
    val sel: Color,
    val selTinta: Color,
)

private val TableroOscuro = Tablero(
    suelo = Color(0xFF111418), panel = Color(0xFF1C2128), linea = Color(0xFF262C34), borde = Color(0xFF3A434E),
    tinta = Color.White, suave = Color(0xFFD5DBE1), gris = Color(0xFF9AA4AE),
    alerta = Color(0xFFFFB000), alertaFondo = Color(0xFF2A2210), vivo = Color(0xFF3FC6A5),
    sel = Color.White, selTinta = Color(0xFF111418),
)

private val TableroClaro = Tablero(
    suelo = Color(0xFFF2F4F6), panel = Color.White, linea = Color(0xFFDDE1E6), borde = Color(0xFF8A939E),
    tinta = Color(0xFF111418), suave = Color(0xFF2E3640), gris = Color(0xFF5A6470),
    alerta = Color(0xFF8A5200), alertaFondo = Color(0xFFFFF1D6), vivo = Color(0xFF0E7C66),
    sel = Color(0xFF111418), selTinta = Color.White,
)

val LocalTablero = staticCompositionLocalOf { TableroOscuro }

/**
 * Estilos del tablero; el cuerpo usa la fuente del sistema.
 * Barlow Semi Condensed (SIL OFL 1.1) para cifras tabulares y títulos. En Compose Multiplatform las
 * fuentes se cargan dentro de la composición, por eso los estilos se entregan con LocalTipo.
 */
class Estilos(Barlow: FontFamily) {
    val marca = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 1.sp)
    val estacion = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 32.sp)
    val titulo = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 27.sp)
    val gigante = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 96.sp, lineHeight = 90.sp, fontFeatureSettings = "tnum")
    val hora = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, fontFeatureSettings = "tnum")
    val columna = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 1.2.sp)
    val minFila = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 28.sp, fontFeatureSettings = "tnum")
    val horaFila = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, fontFeatureSettings = "tnum")
    val grande = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 42.sp)
}

private val LocalTipo = staticCompositionLocalOf { Estilos(FontFamily.Default) }

/** Los estilos del tablero; se usan igual que antes: Tipo.gigante, Tipo.hora… */
val Tipo: Estilos
    @Composable @ReadOnlyComposable get() = LocalTipo.current

@Composable
fun MetroTheme(content: @Composable () -> Unit) {
    val barlow = FontFamily(
        Font(Res.font.barlow_sc_semibold, FontWeight.SemiBold),
        Font(Res.font.barlow_sc_bold, FontWeight.Bold),
    )
    val estilos = remember(barlow) { Estilos(barlow) }
    val oscuro = isSystemInDarkTheme()
    val t = if (oscuro) TableroOscuro else TableroClaro
    val esquema = if (oscuro) darkColorScheme(
        primary = t.sel, onPrimary = t.selTinta, background = t.suelo, onBackground = t.tinta,
        surface = t.suelo, onSurface = t.tinta, surfaceVariant = t.panel, onSurfaceVariant = t.gris,
        surfaceContainer = t.panel, surfaceContainerHigh = t.panel, surfaceContainerLow = t.panel,
        secondary = t.tinta, onSecondary = t.suelo, tertiary = t.tinta, onTertiary = t.suelo,
        secondaryContainer = Color(0xFF2E3640), onSecondaryContainer = t.tinta,
        outline = t.borde, outlineVariant = t.linea, error = Color(0xFFFF8A80),
    ) else lightColorScheme(
        primary = t.sel, onPrimary = t.selTinta, background = t.suelo, onBackground = t.tinta,
        surface = t.suelo, onSurface = t.tinta, surfaceVariant = t.panel, onSurfaceVariant = t.gris,
        surfaceContainer = t.panel, surfaceContainerHigh = t.panel, surfaceContainerLow = t.panel,
        secondary = t.tinta, onSecondary = t.suelo, tertiary = t.tinta, onTertiary = t.suelo,
        secondaryContainer = Color(0xFFE1E6EC), onSecondaryContainer = t.tinta,
        outline = t.borde, outlineVariant = t.linea, error = Color(0xFFB3261E),
    )
    CompositionLocalProvider(LocalTablero provides t, LocalTipo provides estilos) {
        MaterialTheme(colorScheme = esquema, typography = Typography(), content = content)
    }
}
