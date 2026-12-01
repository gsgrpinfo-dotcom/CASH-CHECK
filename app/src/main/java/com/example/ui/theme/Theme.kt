package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class CashBookSemanticColors(
  val cashIn: Color,
  val cashInContainer: Color,
  val onCashInContainer: Color,
  val cashOut: Color,
  val cashOutContainer: Color,
  val onCashOutContainer: Color,
  val cardBorder: Color,
)

val LocalCashBookColors = staticCompositionLocalOf {
  CashBookSemanticColors(
    cashIn = CashInGreen,
    cashInContainer = CashInGreenContainer,
    onCashInContainer = CashInOnContainer,
    cashOut = CashOutRed,
    cashOutContainer = CashOutRedContainer,
    onCashOutContainer = CashOutOnContainer,
    cardBorder = CrispOutline,
  )
}

private val LightColorScheme =
  lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = SlateSecondary,
    onSecondary = SlateOnSecondary,
    secondaryContainer = SlateSecondaryContainer,
    onSecondaryContainer = SlateOnSecondaryContainer,
    tertiary = LedgerGold,
    onTertiary = Color.White,
    tertiaryContainer = LedgerGoldContainer,
    onTertiaryContainer = LedgerOnGoldContainer,
    background = CleanWhiteBackground,
    onBackground = InkPrimary,
    surface = CleanSurface,
    onSurface = InkPrimary,
    surfaceVariant = CleanSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = CrispOutline,
    outlineVariant = CrispOutlineStrong,
    error = CashOutRed,
    onError = Color.White,
    errorContainer = CashOutRedContainer,
    onErrorContainer = CashOutOnContainer,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkEmeraldOnPrimary,
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = DarkEmeraldOnContainer,
    secondary = SlateSecondaryContainer,
    onSecondary = InkPrimary,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkInkPrimary,
    tertiary = LedgerGoldContainer,
    onTertiary = LedgerOnGoldContainer,
    background = DarkBackground,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = DarkCashOutRed,
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
  )

val AppShapes =
  Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
  )

@Composable
fun CashBookTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val semantic =
    if (darkTheme) {
      CashBookSemanticColors(
        cashIn = DarkCashInGreen,
        cashInContainer = Color(0xFF052E16),
        onCashInContainer = Color(0xFFBBF7D0),
        cashOut = DarkCashOutRed,
        cashOutContainer = Color(0xFF450A0A),
        onCashOutContainer = Color(0xFFFECACA),
        cardBorder = DarkOutline,
      )
    } else {
      CashBookSemanticColors(
        cashIn = CashInGreen,
        cashInContainer = CashInGreenContainer,
        onCashInContainer = CashInOnContainer,
        cashOut = CashOutRed,
        cashOutContainer = CashOutRedContainer,
        onCashOutContainer = CashOutOnContainer,
        cardBorder = CrispOutline,
      )
    }

  CompositionLocalProvider(LocalCashBookColors provides semantic) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = AppTypography,
      shapes = AppShapes,
      content = content,
    )
  }
}
