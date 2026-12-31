package app.kotokoto.ui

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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.kotokoto.R
import app.kotokoto.core.Category

/** Toutes les couleurs de l'app sont dans ce fichier. */
@Immutable
data class KotokotoColors(
    val background: Color,
    val card: Color,
    val chip: Color,
    val border: Color,
    val text: Color,
    val textSecondary: Color,
    val button: Color,
    val onButton: Color,
    val error: Color,
    val scrim: Color,
    val isDark: Boolean,
)

private val LightColors = KotokotoColors(
    background = Color(0xFFFAFAF7),
    card = Color(0xFFFFFFFF),
    chip = Color(0xFFF0F0EA),
    border = Color(0xFFC9CDD6),
    text = Color(0xFF2F3A4F),
    textSecondary = Color(0xFF5B6273),
    button = Color(0xFF2F3A4F),
    onButton = Color(0xFFFFFFFF),
    error = Color(0xFFB3261E),
    scrim = Color(0x732F3A4F),
    isDark = false,
)

private val DarkColors = KotokotoColors(
    background = Color(0xFF171B24),
    card = Color(0xFF232835),
    chip = Color(0xFF2E3442),
    border = Color(0xFF465065),
    text = Color(0xFFECEEF3),
    textSecondary = Color(0xFFA3AABA),
    button = Color(0xFFC9CDD8),
    onButton = Color(0xFF171B24),
    error = Color(0xFFF2B8B5),
    scrim = Color(0x99000000),
    isDark = true,
)

/** Pastels, identiques en clair et en sombre. Le texte posé dessus est toujours [Ink]. */
object Pastel {
    val Peach = Color(0xFFFFC9A8)
    val Blue = Color(0xFFAFCBFF)
    val Lavender = Color(0xFFC9B8F0)
    val Yellow = Color(0xFFFFE59A)
    val Pink = Color(0xFFF7B8D0)
    val Aqua = Color(0xFFA6E3DD)
    val Sand = Color(0xFFE5D3B3)
    val Ink = Color(0xFF2F3A4F)

    fun of(category: Category): Color = when (category) {
        Category.APERITIF -> Lavender
        Category.STARTER -> Aqua
        Category.MAIN -> Peach
        Category.SIDE -> Yellow
        Category.DESSERT -> Pink
        Category.DRINK -> Blue
        Category.BASE -> Sand
    }
}

/** État positif (réussi, terminé). Jamais décoratif, jamais pour du texte. */
val Positive = Color(0xFF6CC48A)

/** Baloo 2 Bold, réduite aux lettres de « Kotokoto » et sans le vide qu'elle réserve autour des lignes : pour le nom de l'app seulement. Licence dans `assets/licences`. */
val NameStyle = TextStyle(
    fontFamily = FontFamily(Font(R.font.kotokoto_name, FontWeight.Bold)),
    fontSize = 30.sp,
    lineHeight = 34.sp,
    fontWeight = FontWeight.Bold,
)

/** La police du téléphone, sans l'espacement que Material ajoute entre les lettres. */
private val PlainTypography = Typography().let { it.copy(bodyLarge = it.bodyLarge.copy(letterSpacing = 0.sp)) }

private val LocalColors = staticCompositionLocalOf { LightColors }

object Kotokoto {
    val colors: KotokotoColors
        @Composable get() = LocalColors.current
}

@Composable
fun KotokotoTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) DarkColors else LightColors
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = colors.button,
        onPrimary = colors.onButton,
        background = colors.background,
        onBackground = colors.text,
        surface = colors.card,
        onSurface = colors.text,
        surfaceVariant = colors.chip,
        onSurfaceVariant = colors.textSecondary,
        outline = colors.border,
        error = colors.error,
    )
    CompositionLocalProvider(LocalColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = PlainTypography, content = content)
    }
}
