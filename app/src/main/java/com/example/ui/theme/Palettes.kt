package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.example.data.model.AccentPalette

data class VadePaletteBundle(
    val lightScheme: ColorScheme,
    val darkScheme: ColorScheme,
    val lightSemantic: VadeSemanticColors,
    val darkSemantic: VadeSemanticColors,
)

private val AmoledBackground = Color(0xFF000000)
private val AmoledSurface = Color(0xFF0A0D0E)
private val AmoledSurfaceVariant = Color(0xFF141A1C)
private val AmoledOutline = Color(0xFF2B363A)
private val AmoledOutlineVariant = Color(0xFF1D2629)

fun ColorScheme.withAmoledSurfaces(): ColorScheme = copy(
    background = AmoledBackground,
    surface = AmoledSurface,
    surfaceVariant = AmoledSurfaceVariant,
    surfaceContainerLowest = AmoledBackground,
    surfaceContainerLow = Color(0xFF060809),
    surfaceContainer = AmoledSurface,
    surfaceContainerHigh = Color(0xFF101517),
    surfaceContainerHighest = AmoledSurfaceVariant,
    outline = AmoledOutline,
    outlineVariant = AmoledOutlineVariant,
)

object VadePalettes {

    fun bundleFor(palette: AccentPalette): VadePaletteBundle = when (palette) {
        AccentPalette.PETROL_EMERALD -> petrolEmeraldBundle
        AccentPalette.BOSPHORUS_NAVY -> bosphorusNavyBundle
        AccentPalette.EMERALD_VAULT -> emeraldVaultBundle
        AccentPalette.BURGUNDY_RESERVE -> burgundyReserveBundle
        AccentPalette.AMBER_GOLD -> amberGoldBundle
        AccentPalette.OBSIDIAN_GRAPHITE -> obsidianGraphiteBundle
    }

    fun semanticForDynamic(darkTheme: Boolean, scheme: ColorScheme): VadeSemanticColors {
        val base = if (darkTheme) petrolEmeraldBundle.darkSemantic else petrolEmeraldBundle.lightSemantic
        return base.copy(
            heroStart = if (darkTheme) scheme.primaryContainer else scheme.primary,
            heroEnd = if (darkTheme) scheme.secondaryContainer else scheme.secondary,
            heroText = if (darkTheme) scheme.onPrimaryContainer else scheme.onPrimary,
            heroSubtext = (if (darkTheme) scheme.onPrimaryContainer else scheme.onPrimary).copy(alpha = 0.82f),
        )
    }

    private fun buildBundle(
        primaryLight: Color,
        primaryContainerLight: Color,
        onPrimaryContainerLight: Color,
        secondaryLight: Color,
        secondaryContainerLight: Color,
        onSecondaryContainerLight: Color,
        primaryDark: Color,
        onPrimaryDark: Color,
        primaryContainerDark: Color,
        onPrimaryContainerDark: Color,
        secondaryDark: Color,
        onSecondaryDark: Color,
        secondaryContainerDark: Color,
        onSecondaryContainerDark: Color,
        heroStartLight: Color,
        heroEndLight: Color,
        heroStartDark: Color,
        heroEndDark: Color,
        bgLight: Color = IvoryBackgroundLight,
        surfaceVariantLight: Color = SageSurfaceVariantLight,
        bgDark: Color = ObsidianBackgroundDark,
        surfaceDark: Color = ObsidianSurfaceDark,
        surfaceVariantDark: Color = ObsidianSurfaceVariantDark,
    ): VadePaletteBundle {
        val light = lightColorScheme(
            primary = primaryLight,
            onPrimary = Color.White,
            primaryContainer = primaryContainerLight,
            onPrimaryContainer = onPrimaryContainerLight,
            secondary = secondaryLight,
            onSecondary = Color.White,
            secondaryContainer = secondaryContainerLight,
            onSecondaryContainer = onSecondaryContainerLight,
            tertiary = AmberTertiaryLight,
            onTertiary = OnAmberTertiaryLight,
            tertiaryContainer = AmberContainerLight,
            onTertiaryContainer = OnAmberContainerLight,
            error = CoralErrorLight,
            onError = OnCoralErrorLight,
            errorContainer = CoralContainerLight,
            onErrorContainer = OnCoralContainerLight,
            background = bgLight,
            onBackground = OnSurfaceDarkText,
            surface = CrispSurfaceLight,
            onSurface = OnSurfaceDarkText,
            surfaceVariant = surfaceVariantLight,
            onSurfaceVariant = OnSurfaceVariantLight,
            outline = OutlineSubtleLight,
            outlineVariant = OutlineVariantLight,
        )

        val dark = darkColorScheme(
            primary = primaryDark,
            onPrimary = onPrimaryDark,
            primaryContainer = primaryContainerDark,
            onPrimaryContainer = onPrimaryContainerDark,
            secondary = secondaryDark,
            onSecondary = onSecondaryDark,
            secondaryContainer = secondaryContainerDark,
            onSecondaryContainer = onSecondaryContainerDark,
            tertiary = AmberTertiaryDark,
            onTertiary = OnAmberTertiaryDark,
            tertiaryContainer = AmberContainerDark,
            onTertiaryContainer = OnAmberContainerDark,
            error = CoralErrorDark,
            onError = OnCoralErrorDark,
            errorContainer = CoralContainerDark,
            onErrorContainer = OnCoralContainerDark,
            background = bgDark,
            onBackground = OnSurfaceLightText,
            surface = surfaceDark,
            onSurface = OnSurfaceLightText,
            surfaceVariant = surfaceVariantDark,
            onSurfaceVariant = OnSurfaceVariantDark,
            outline = OutlineSubtleDark,
            outlineVariant = OutlineVariantDark,
        )

        val lightSem = VadeSemanticColors(
            paid = EmeraldSecondaryLight,
            paidContainer = EmeraldContainerLight,
            dueSoon = AmberTertiaryLight,
            dueSoonContainer = AmberContainerLight,
            overdue = CoralErrorLight,
            overdueContainer = CoralContainerLight,
            heroStart = heroStartLight,
            heroEnd = heroEndLight,
            heroText = Color(0xFFFFFFFF),
            heroSubtext = Color(0xFFE0F0EE),
            catLoan = primaryLight,
            catOverdraft = CatOverdraftLight,
            catCashAdvance = CatCashAdvanceLight,
            catCreditCard = CatCreditCardLight,
            catOther = CatOtherLight,
        )

        val darkSem = VadeSemanticColors(
            paid = EmeraldSecondaryDark,
            paidContainer = EmeraldContainerDark,
            dueSoon = AmberTertiaryDark,
            dueSoonContainer = AmberContainerDark,
            overdue = CoralErrorDark,
            overdueContainer = CoralContainerDark,
            heroStart = heroStartDark,
            heroEnd = heroEndDark,
            heroText = Color(0xFFF3FAFA),
            heroSubtext = Color(0xFFC2DCDA),
            catLoan = primaryDark,
            catOverdraft = CatOverdraftDark,
            catCashAdvance = CatCashAdvanceDark,
            catCreditCard = CatCreditCardDark,
            catOther = CatOtherDark,
        )

        return VadePaletteBundle(
            lightScheme = light,
            darkScheme = dark,
            lightSemantic = lightSem,
            darkSemantic = darkSem,
        )
    }

    private val petrolEmeraldBundle = buildBundle(
        primaryLight = PetrolPrimaryLight,
        primaryContainerLight = PetrolContainerLight,
        onPrimaryContainerLight = OnPetrolContainerLight,
        secondaryLight = EmeraldSecondaryLight,
        secondaryContainerLight = EmeraldContainerLight,
        onSecondaryContainerLight = OnEmeraldSecondaryContainerLight,
        primaryDark = PetrolPrimaryDark,
        onPrimaryDark = OnPetrolPrimaryDark,
        primaryContainerDark = PetrolContainerDark,
        onPrimaryContainerDark = OnPetrolContainerDark,
        secondaryDark = EmeraldSecondaryDark,
        onSecondaryDark = OnEmeraldSecondaryDark,
        secondaryContainerDark = EmeraldContainerDark,
        onSecondaryContainerDark = OnEmeraldSecondaryContainerDark,
        heroStartLight = HeroStartLight,
        heroEndLight = HeroEndLight,
        heroStartDark = HeroStartDark,
        heroEndDark = HeroEndDark,
    )

    private val bosphorusNavyBundle = buildBundle(
        primaryLight = Color(0xFF1B3A6B),
        primaryContainerLight = Color(0xFFD6E3FA),
        onPrimaryContainerLight = Color(0xFF0A1D3D),
        secondaryLight = Color(0xFF21678C),
        secondaryContainerLight = Color(0xFFCDE9F8),
        onSecondaryContainerLight = Color(0xFF062A3E),
        primaryDark = Color(0xFF93B8F8),
        onPrimaryDark = Color(0xFF0B254D),
        primaryContainerDark = Color(0xFF18335E),
        onPrimaryContainerDark = Color(0xFFD6E3FA),
        secondaryDark = Color(0xFF7ECBF0),
        onSecondaryDark = Color(0xFF063249),
        secondaryContainerDark = Color(0xFF134663),
        onSecondaryContainerDark = Color(0xFFCDE9F8),
        heroStartLight = Color(0xFF142C54),
        heroEndLight = Color(0xFF234D86),
        heroStartDark = Color(0xFF132544),
        heroEndDark = Color(0xFF1D3B69),
        bgLight = Color(0xFFF3F5F9),
        surfaceVariantLight = Color(0xFFE3E8F1),
        bgDark = Color(0xFF0C1018),
        surfaceDark = Color(0xFF141B26),
        surfaceVariantDark = Color(0xFF1F2A3A),
    )

    private val emeraldVaultBundle = buildBundle(
        primaryLight = Color(0xFF145A3E),
        primaryContainerLight = Color(0xFFCDEEDB),
        onPrimaryContainerLight = Color(0xFF052E1D),
        secondaryLight = Color(0xFF0E7C6B),
        secondaryContainerLight = Color(0xFFC8EFE8),
        onSecondaryContainerLight = Color(0xFF03312A),
        primaryDark = Color(0xFF72DAA8),
        onPrimaryDark = Color(0xFF043824),
        primaryContainerDark = Color(0xFF104932),
        onPrimaryContainerDark = Color(0xFFCDEEDB),
        secondaryDark = Color(0xFF6AD9C8),
        onSecondaryDark = Color(0xFF003730),
        secondaryContainerDark = Color(0xFF0C4F45),
        onSecondaryContainerDark = Color(0xFFC8EFE8),
        heroStartLight = Color(0xFF0F4831),
        heroEndLight = Color(0xFF166F52),
        heroStartDark = Color(0xFF0D3A28),
        heroEndDark = Color(0xFF145742),
        bgLight = Color(0xFFF2F7F4),
        surfaceVariantLight = Color(0xFFE1EDE6),
    )

    private val burgundyReserveBundle = buildBundle(
        primaryLight = Color(0xFF7B1E3A),
        primaryContainerLight = Color(0xFFF9D8E1),
        onPrimaryContainerLight = Color(0xFF3E0819),
        secondaryLight = Color(0xFF9F5320),
        secondaryContainerLight = Color(0xFFFCE2CE),
        onSecondaryContainerLight = Color(0xFF3B1A05),
        primaryDark = Color(0xFFF29BB3),
        onPrimaryDark = Color(0xFF4D0C21),
        primaryContainerDark = Color(0xFF61172E),
        onPrimaryContainerDark = Color(0xFFF9D8E1),
        secondaryDark = Color(0xFFF1B284),
        onSecondaryDark = Color(0xFF492206),
        secondaryContainerDark = Color(0xFF6B3512),
        onSecondaryContainerDark = Color(0xFFFCE2CE),
        heroStartLight = Color(0xFF5D142B),
        heroEndLight = Color(0xFF8C2A45),
        heroStartDark = Color(0xFF4A1023),
        heroEndDark = Color(0xFF6F2038),
        bgLight = Color(0xFFF8F4F5),
        surfaceVariantLight = Color(0xFFEEE4E7),
        bgDark = Color(0xFF140E11),
        surfaceDark = Color(0xFF1D1519),
        surfaceVariantDark = Color(0xFF2B2025),
    )

    private val amberGoldBundle = buildBundle(
        primaryLight = Color(0xFF7A4300),
        primaryContainerLight = Color(0xFFFCE3C2),
        onPrimaryContainerLight = Color(0xFF341A00),
        secondaryLight = Color(0xFF8F6510),
        secondaryContainerLight = Color(0xFFFAECCB),
        onSecondaryContainerLight = Color(0xFF332100),
        primaryDark = Color(0xFFF5BA70),
        onPrimaryDark = Color(0xFF422100),
        primaryContainerDark = Color(0xFF5D3200),
        onPrimaryContainerDark = Color(0xFFFCE3C2),
        secondaryDark = Color(0xFFE8C46E),
        onSecondaryDark = Color(0xFF3E2B00),
        secondaryContainerDark = Color(0xFF594008),
        onSecondaryContainerDark = Color(0xFFFAECCB),
        heroStartLight = Color(0xFF5A3100),
        heroEndLight = Color(0xFF94580B),
        heroStartDark = Color(0xFF472600),
        heroEndDark = Color(0xFF704208),
        bgLight = Color(0xFFF9F6F1),
        surfaceVariantLight = Color(0xFFEEE8DC),
        bgDark = Color(0xFF14110D),
        surfaceDark = Color(0xFF1E1913),
        surfaceVariantDark = Color(0xFF2D251C),
    )

    private val obsidianGraphiteBundle = buildBundle(
        primaryLight = Color(0xFF2F3B46),
        primaryContainerLight = Color(0xFFDAE2EA),
        onPrimaryContainerLight = Color(0xFF141C24),
        secondaryLight = Color(0xFF4B6073),
        secondaryContainerLight = Color(0xFFE0E8F0),
        onSecondaryContainerLight = Color(0xFF1B2732),
        primaryDark = Color(0xFFB5C4D4),
        onPrimaryDark = Color(0xFF1B252E),
        primaryContainerDark = Color(0xFF2A3642),
        onPrimaryContainerDark = Color(0xFFDAE2EA),
        secondaryDark = Color(0xFF9EB3C7),
        onSecondaryDark = Color(0xFF182532),
        secondaryContainerDark = Color(0xFF324252),
        onSecondaryContainerDark = Color(0xFFE0E8F0),
        heroStartLight = Color(0xFF222B33),
        heroEndLight = Color(0xFF3B4A58),
        heroStartDark = Color(0xFF1A2229),
        heroEndDark = Color(0xFF2C3945),
        bgLight = Color(0xFFF4F5F7),
        surfaceVariantLight = Color(0xFFE5E8EC),
        bgDark = Color(0xFF0E1013),
        surfaceDark = Color(0xFF171A1E),
        surfaceVariantDark = Color(0xFF23282E),
    )
}
