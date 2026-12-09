package dev.bulu.detour.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bulu.detour.data.ThemeMode

/** Mint = the way out, coral = what is being avoided. Soft slate-violet dark surfaces, never pitch black. */
object Brand {
    val mint = Color(0xFF8FE3C0)
    val mintDeep = Color(0xFF2E9C78)
    val coral = Color(0xFFFF8F7E)
    val coralDeep = Color(0xFFD0503F)
}

private val Dark = darkColorScheme(
    primary = Brand.mint, onPrimary = Color(0xFF0E3A2B),
    primaryContainer = Color(0xFF235A47), onPrimaryContainer = Color(0xFFC9F5E2),
    secondary = Color(0xFFC9C4E0), onSecondary = Color(0xFF302D45),
    secondaryContainer = Color(0xFF3E3B52), onSecondaryContainer = Color(0xFFE5E0FA),
    tertiary = Brand.coral, onTertiary = Color(0xFF4A120A),
    tertiaryContainer = Color(0xFF4A3442), onTertiaryContainer = Color(0xFFFFDCE2),
    background = Color(0xFF1F1E28), onBackground = Color(0xFFECE9F4),
    surface = Color(0xFF1F1E28), onSurface = Color(0xFFECE9F4),
    surfaceVariant = Color(0xFF464554), onSurfaceVariant = Color(0xFFCFCCDA),
    surfaceContainerLowest = Color(0xFF1A1922), surfaceContainerLow = Color(0xFF24232E),
    surfaceContainer = Color(0xFF2A2934), surfaceContainerHigh = Color(0xFF33323F),
    surfaceContainerHighest = Color(0xFF3D3B4A), surfaceBright = Color(0xFF45434F), surfaceDim = Color(0xFF1F1E28),
    outline = Color(0xFF9A96A8), outlineVariant = Color(0xFF4C4A5A),
    error = Color(0xFFFFB4AB),
)

private val Light = lightColorScheme(
    primary = Brand.mintDeep, onPrimary = Color.White,
    primaryContainer = Color(0xFFC9F5E2), onPrimaryContainer = Color(0xFF00382A),
    secondary = Color(0xFF5E5A73), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4DFF6), onSecondaryContainer = Color(0xFF1C192C),
    tertiary = Brand.coralDeep, onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDAD3), onTertiaryContainer = Color(0xFF3E0602),
    background = Color(0xFFF8F6FB), onBackground = Color(0xFF1C1B22),
    surface = Color(0xFFF8F6FB), onSurface = Color(0xFF1C1B22),
    surfaceVariant = Color(0xFFE4E1EC), onSurfaceVariant = Color(0xFF47464F),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF3F0F8),
    surfaceContainer = Color(0xFFEDEAF3), surfaceContainerHigh = Color(0xFFE7E4EE),
    surfaceContainerHighest = Color(0xFFE1DEE9),
    outline = Color(0xFF78767F), outlineVariant = Color(0xFFC9C5D0),
    error = Color(0xFFBA1A1A),
)

private val base = Typography()
private val type = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)

/** One set of sizes for every screen: same gaps, same corners, same paddings. */
object Ui {
    val screen = 20.dp        // left/right screen margin
    val gap = 12.dp           // between cards in a group
    val block = 20.dp         // between blocks / above a section
    val cardRadius = 24.dp    // every card
    val controlRadius = 16.dp // buttons, fields
    val cardPad = 18.dp       // inside a card
}

val Mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp)

@Composable
fun isDark(mode: ThemeMode) = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
}

@Composable
fun DetourTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isDark(mode)) Dark else Light, typography = type, content = content)
}
