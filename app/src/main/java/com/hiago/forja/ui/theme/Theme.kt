package com.hiago.forja.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hiago.forja.R

// ---------- cores ----------
val Laranja = Color(0xFFFF7A1A)
val LaranjaClaro = Color(0xFFFFA14A)
val LaranjaFundo = Color(0xFFFF4D00)
val Verde = Color(0xFF3DDC84)
val Ouro = Color(0xFFFFC23D)
val Preto = Color(0xFF0A0A0C)
val Painel = Color(0xFF151518)
val PainelAlto = Color(0xFF1C1C21)
val Linha = Color(0xFF2A2A31)

/** Gradiente da marca: usado em botões principais, destaques e barras. */
val GradienteForja = Brush.linearGradient(listOf(LaranjaClaro, Laranja, LaranjaFundo))
/** Brilho sutil para cards de destaque. */
val GradienteCard = Brush.linearGradient(listOf(Color(0xFF2A1608), Painel, Painel))
/** Borda fina dos cards. */
val BordaCard = BorderStroke(1.dp, Linha)

private val scheme = darkColorScheme(
    primary = Laranja,
    onPrimary = Color(0xFF140800),
    primaryContainer = Color(0xFF3A1C06),
    onPrimaryContainer = Color(0xFFFFD9BF),
    secondary = LaranjaClaro,
    onSecondary = Color(0xFF140800),
    secondaryContainer = Color(0xFF2E1A0C),
    onSecondaryContainer = Color(0xFFFFD9BF),
    tertiary = Verde,
    background = Preto,
    onBackground = Color(0xFFF2F0ED),
    surface = Preto,
    onSurface = Color(0xFFF2F0ED),
    surfaceVariant = Color(0xFF24242A),
    onSurfaceVariant = Color(0xFF9E9CA3),
    surfaceContainerLowest = Preto,
    surfaceContainerLow = Color(0xFF111114),
    surfaceContainer = Painel,
    surfaceContainerHigh = PainelAlto,
    surfaceContainerHighest = Color(0xFF25252B),
    surfaceTint = Color.Transparent,
    outline = Color(0xFF4A4A52),
    outlineVariant = Linha,
    error = Color(0xFFFF5C5C),
    scrim = Color(0xCC000000),
)

// ---------- fontes (Barlow, licença OFL, embutida no app) ----------
val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold),
)
val BarlowCondensed = FontFamily(
    Font(R.font.barlowcondensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlowcondensed_bold, FontWeight.Bold),
    Font(R.font.barlowcondensed_extrabold, FontWeight.ExtraBold),
)

/** Números grandes (cronômetro, volume, recordes). */
val NumeroGrande = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, lineHeight = 36.sp)
/** Rótulo pequeno em caixa alta acima de números. */
val Rotulo = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.2.sp)

private fun cond(size: Int, line: Int, weight: FontWeight = FontWeight.Bold, spacing: Double = 0.0) =
    TextStyle(fontFamily = BarlowCondensed, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.sp)

private fun body(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, spacing: Double = 0.0) =
    TextStyle(fontFamily = Barlow, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.sp)

private val typography = Typography(
    displayLarge = cond(56, 60, FontWeight.ExtraBold),
    displayMedium = cond(44, 48, FontWeight.ExtraBold),
    displaySmall = cond(36, 40, FontWeight.ExtraBold),
    headlineLarge = cond(34, 38, FontWeight.ExtraBold),
    headlineMedium = cond(30, 34, FontWeight.ExtraBold),
    headlineSmall = cond(26, 30, FontWeight.Bold),
    titleLarge = cond(26, 30, FontWeight.Bold, 0.3),
    titleMedium = body(17, 22, FontWeight.SemiBold),
    titleSmall = body(15, 20, FontWeight.SemiBold),
    bodyLarge = body(16, 22),
    bodyMedium = body(14, 20),
    bodySmall = body(12, 16),
    labelLarge = body(15, 20, FontWeight.SemiBold, 0.2),
    labelMedium = body(12, 16, FontWeight.Medium, 0.3),
    labelSmall = body(11, 14, FontWeight.Medium, 0.4),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ForjaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes, content = content)
}
