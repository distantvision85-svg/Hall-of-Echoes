package com.hallofechoes.game.ui

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class BiomeStyle { ASHLAR, CRYPT, AQUEDUCT, CLOCKWORK, SANCTUM }

@Serializable
enum class ParticleKind { EMBERS, SPORES, DROPLETS, SPARKS, RUNES }

@Serializable
data class ThemeTokenSpec(
    val shellBg: String = "#0E1016",
    val surfaceBg: String = "#171B24",
    val elevatedSurfaceBg: String = "#222836",
    val screenBg: String = "#090B10",
    val accentPrimary: String = "#FFD166",
    val accentSecondary: String = "#5CE1E6",
    val borderColor: String = "#465066",
    val textPrimary: String = "#EDF2FA",
    val textMuted: String = "#A8B6CC",
    val danger: String = "#FF7575",
    val success: String = "#5BE4A8",
    val manaAccent: String = "#74BDFF",
    val modalBackdrop: String = "#CC080A0F",
    val modalCard: String = "#161A23",
    val activeRowBg: String = "#283952",
    val tabActiveBg: String = "#344E78",
    val buttonFill: String = "#273144",
    val buttonBorder: String = "#546380"
)

@Serializable
data class LayoutSpec(
    val viewportHeightFraction: Float = 0.36f,
    val minTouchTargetDp: Int = 48,
    val minControlGapDp: Int = 6,
    val maxControlsPerRow: Int = 5,
    val maxParticles: Int = 24
)

@Serializable
data class BiomeSpec(
    val levelIndex: Int,
    val name: String,
    val style: BiomeStyle = BiomeStyle.ASHLAR,
    val ceilingNear: String = "#2A2C36",
    val ceilingFar: String = "#0B0C11",
    val floorNear: String = "#433930",
    val floorFar: String = "#0D0B0E",
    val wallPrimary: String = "#6A6E7A",
    val wallSecondary: String = "#545864",
    val mortar: String = "#15161C",
    val trimAccent: String = "#B5864A",
    val torchGlow: String = "#FFB454",
    val fogTint: String = "#12131A",
    val waterReflect: String = "#3A546B",
    val particleColor: String = "#FFAE42",
    val particleKind: ParticleKind = ParticleKind.EMBERS
)

@Serializable
data class UiBlueprintSpec(
    val blueprintId: String = "hall_of_echoes_torchlit_stone",
    val version: String = "1.1.0",
    val displayName: String = "Torchlit Stone & Arcane Bronze",
    val tokens: ThemeTokenSpec = ThemeTokenSpec(),
    val layout: LayoutSpec = LayoutSpec(),
    val biomes: List<BiomeSpec> = listOf(BiomeSpec(levelIndex = 0, name = "Hall of Echoes"))
)

@Immutable
data class ResolvedThemeTokens(
    val shellBg: Color,
    val surfaceBg: Color,
    val elevatedSurfaceBg: Color,
    val screenBg: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val borderColor: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val danger: Color,
    val success: Color,
    val manaAccent: Color,
    val modalBackdrop: Color,
    val modalCard: Color,
    val activeRowBg: Color,
    val tabActiveBg: Color,
    val buttonFill: Color,
    val buttonBorder: Color
)

@Immutable
data class ResolvedBiome(
    val levelIndex: Int,
    val name: String,
    val style: BiomeStyle,
    val ceilingNear: Color,
    val ceilingFar: Color,
    val floorNear: Color,
    val floorFar: Color,
    val wallPrimary: Color,
    val wallSecondary: Color,
    val mortar: Color,
    val trimAccent: Color,
    val torchGlow: Color,
    val fogTint: Color,
    val waterReflect: Color,
    val particleColor: Color,
    val particleKind: ParticleKind
)

@Immutable
data class ResolvedUiBlueprint(
    val blueprintId: String,
    val version: String,
    val displayName: String,
    val tokens: ResolvedThemeTokens,
    val layout: LayoutSpec,
    val biomes: List<ResolvedBiome>
) {
    fun biomeForLevel(levelIndex: Int): ResolvedBiome =
        biomes.firstOrNull { it.levelIndex == levelIndex }
            ?: biomes.getOrNull(levelIndex.coerceIn(0, biomes.lastIndex.coerceAtLeast(0)))
            ?: biomes.first()
}

object UiBlueprintLoader {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseHexColor(hex: String, fallback: Color = Color(0xFF171B24)): Color =
        runCatching {
            val clean = hex.trim().removePrefix("#")
            val argb = when (clean.length) {
                6 -> 0xFF000000L or clean.toLong(16)
                8 -> clean.toLong(16)
                else -> return fallback
            }
            Color(argb.toInt())
        }.getOrDefault(fallback)

    fun parseSpec(rawJson: String): UiBlueprintSpec =
        json.decodeFromString(rawJson)

    fun resolve(spec: UiBlueprintSpec): ResolvedUiBlueprint {
        val t = spec.tokens
        val resolvedTokens = ResolvedThemeTokens(
            shellBg = parseHexColor(t.shellBg),
            surfaceBg = parseHexColor(t.surfaceBg),
            elevatedSurfaceBg = parseHexColor(t.elevatedSurfaceBg),
            screenBg = parseHexColor(t.screenBg),
            accentPrimary = parseHexColor(t.accentPrimary),
            accentSecondary = parseHexColor(t.accentSecondary),
            borderColor = parseHexColor(t.borderColor),
            textPrimary = parseHexColor(t.textPrimary),
            textMuted = parseHexColor(t.textMuted),
            danger = parseHexColor(t.danger),
            success = parseHexColor(t.success),
            manaAccent = parseHexColor(t.manaAccent),
            modalBackdrop = parseHexColor(t.modalBackdrop),
            modalCard = parseHexColor(t.modalCard),
            activeRowBg = parseHexColor(t.activeRowBg),
            tabActiveBg = parseHexColor(t.tabActiveBg),
            buttonFill = parseHexColor(t.buttonFill),
            buttonBorder = parseHexColor(t.buttonBorder)
        )
        val resolvedBiomes = spec.biomes.ifEmpty {
            listOf(BiomeSpec(levelIndex = 0, name = "Hall of Echoes"))
        }.map { b ->
            ResolvedBiome(
                levelIndex = b.levelIndex,
                name = b.name,
                style = b.style,
                ceilingNear = parseHexColor(b.ceilingNear),
                ceilingFar = parseHexColor(b.ceilingFar),
                floorNear = parseHexColor(b.floorNear),
                floorFar = parseHexColor(b.floorFar),
                wallPrimary = parseHexColor(b.wallPrimary),
                wallSecondary = parseHexColor(b.wallSecondary),
                mortar = parseHexColor(b.mortar),
                trimAccent = parseHexColor(b.trimAccent),
                torchGlow = parseHexColor(b.torchGlow),
                fogTint = parseHexColor(b.fogTint),
                waterReflect = parseHexColor(b.waterReflect),
                particleColor = parseHexColor(b.particleColor),
                particleKind = b.particleKind
            )
        }
        return ResolvedUiBlueprint(
            blueprintId = spec.blueprintId,
            version = spec.version,
            displayName = spec.displayName,
            tokens = resolvedTokens,
            layout = spec.layout,
            biomes = resolvedBiomes
        )
    }

    fun defaultBlueprint(): ResolvedUiBlueprint = resolve(UiBlueprintSpec())

    fun loadFromAssets(context: Context, assetPath: String = "blueprints/hall_of_echoes_blueprint.json"): ResolvedUiBlueprint =
        runCatching {
            val raw = context.assets.open(assetPath).bufferedReader().use { it.readText() }
            resolve(parseSpec(raw))
        }.getOrElse { defaultBlueprint() }
}

val LocalUiBlueprint = staticCompositionLocalOf { UiBlueprintLoader.defaultBlueprint() }

@Composable
fun HallOfEchoesTheme(
    blueprint: ResolvedUiBlueprint,
    content: @Composable () -> Unit
) {
    val t = blueprint.tokens
    val colorScheme = darkColorScheme(
        primary = t.accentPrimary,
        onPrimary = t.screenBg,
        secondary = t.accentSecondary,
        onSecondary = t.screenBg,
        secondaryContainer = t.buttonFill,
        onSecondaryContainer = t.textPrimary,
        background = t.shellBg,
        onBackground = t.textPrimary,
        surface = t.surfaceBg,
        onSurface = t.textPrimary,
        surfaceVariant = t.elevatedSurfaceBg,
        onSurfaceVariant = t.textMuted,
        outline = t.borderColor,
        error = t.danger,
        onError = t.screenBg
    )
    CompositionLocalProvider(LocalUiBlueprint provides blueprint) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}
