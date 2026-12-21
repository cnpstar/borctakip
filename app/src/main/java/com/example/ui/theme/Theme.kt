package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentPalette
import com.example.data.model.AppThemeMode
import com.example.data.model.FontScaleOption
import com.example.data.model.UiDensity

@Immutable
data class VadeSemanticColors(
    val paid: Color,
    val paidContainer: Color,
    val dueSoon: Color,
    val dueSoonContainer: Color,
    val overdue: Color,
    val overdueContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroText: Color,
    val heroSubtext: Color,
    val catLoan: Color,
    val catOverdraft: Color,
    val catCashAdvance: Color,
    val catCreditCard: Color,
    val catOther: Color,
)

@Immutable
data class VadeSpacing(
    val screenHorizontal: Dp = 16.dp,
    val sectionGap: Dp = 16.dp,
    val itemGap: Dp = 12.dp,
    val cardPadding: Dp = 16.dp,
    val compactPadding: Dp = 12.dp,
) {
    companion object {
        val Compact = VadeSpacing(
            screenHorizontal = 12.dp,
            sectionGap = 10.dp,
            itemGap = 8.dp,
            cardPadding = 12.dp,
            compactPadding = 10.dp,
        )
        val Standard = VadeSpacing(
            screenHorizontal = 16.dp,
            sectionGap = 16.dp,
            itemGap = 12.dp,
            cardPadding = 16.dp,
            compactPadding = 12.dp,
        )
        val Spacious = VadeSpacing(
            screenHorizontal = 20.dp,
            sectionGap = 20.dp,
            itemGap = 16.dp,
            cardPadding = 20.dp,
            compactPadding = 14.dp,
        )

        fun forDensity(density: UiDensity): VadeSpacing = when (density) {
            UiDensity.COMPACT -> Compact
            UiDensity.STANDARD -> Standard
            UiDensity.SPACIOUS -> Spacious
        }
    }
}

val LocalVadeColors = staticCompositionLocalOf {
    VadePalettes.bundleFor(AccentPalette.PETROL_EMERALD).lightSemantic
}

val LocalVadeSpacing = staticCompositionLocalOf { VadeSpacing.Standard }

val LocalIsDarkTheme = staticCompositionLocalOf { false }

val VadePlanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun VadePlanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeMode: AppThemeMode = if (darkTheme) AppThemeMode.DARK else AppThemeMode.LIGHT,
    accentPalette: AccentPalette = AccentPalette.PETROL_EMERALD,
    useDynamicColor: Boolean = false,
    uiDensity: UiDensity = UiDensity.STANDARD,
    fontScale: FontScaleOption = FontScaleOption.STANDARD,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val effectiveDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK, AppThemeMode.AMOLED -> true
    }
    val isAmoled = themeMode == AppThemeMode.AMOLED
    val canUseDynamic = useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val baseColorScheme = if (canUseDynamic) {
        if (effectiveDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        val bundle = VadePalettes.bundleFor(accentPalette)
        if (effectiveDark) bundle.darkScheme else bundle.lightScheme
    }

    val colorScheme = remember(baseColorScheme, isAmoled) {
        if (isAmoled) baseColorScheme.withAmoledSurfaces() else baseColorScheme
    }

    val semanticColors = remember(accentPalette, effectiveDark, canUseDynamic, colorScheme) {
        if (canUseDynamic) {
            VadePalettes.semanticForDynamic(effectiveDark, colorScheme)
        } else {
            val bundle = VadePalettes.bundleFor(accentPalette)
            if (effectiveDark) bundle.darkSemantic else bundle.lightSemantic
        }
    }

    val spacing = remember(uiDensity) { VadeSpacing.forDensity(uiDensity) }
    val currentDensity = LocalDensity.current
    val scaledDensity = remember(currentDensity, fontScale) {
        Density(
            density = currentDensity.density,
            fontScale = (currentDensity.fontScale * fontScale.scale).coerceIn(0.80f, 1.65f),
        )
    }

    CompositionLocalProvider(
        LocalVadeColors provides semanticColors,
        LocalVadeSpacing provides spacing,
        LocalIsDarkTheme provides effectiveDark,
        LocalDensity provides scaledDensity,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VadePlanTypography,
            shapes = VadePlanShapes,
            content = content,
        )
    }
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    VadePlanTheme(darkTheme = darkTheme, content = content)
}
