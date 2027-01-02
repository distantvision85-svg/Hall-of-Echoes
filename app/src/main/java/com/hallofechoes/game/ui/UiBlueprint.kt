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
    val shellBg: String = "#0B0A09",
    val surfaceBg: String = "#161413",
    val elevatedSurfaceBg: String = "#211E1B",
    val screenBg: String = "#060606",
    val accentPrimary: String = "#F4D080",
    val accentSecondary: String = "#4EE2FF",
    val borderColor: String = "#8A7448",
    val textPrimary: String = "#EDE6D6",
    val textMuted: String = "#B8AE9A",
    val danger: String = "#E05A52",
    val success: String = "#4EC66E",
    val manaAccent: String = "#4A9BFF",
    val modalBackdrop: String = "#CC080706",
    val modalCard: String = "#161412",
    val activeRowBg: String = "#26211B",
    val tabActiveBg: String = "#332B21",
    val buttonFill: String = "#24201C",
    val buttonBorder: String = "#786544",
    val bronzeTrim: String = "#B8924A",
    val cobbleMortar: String = "#0A0909",
    val runeSol: String = "#FFA22E",
    val runeVel: String = "#4EE2FF",
    val runeKai: String = "#56E27C",
    val runeOrn: String = "#52A2FF",
    val runeVex: String = "#C470FF",
    val runeAex: String = "#F5EED0",
    val gemRuby: String = "#DA3A3A",
    val gemEmerald: String = "#38C66C",
    val gemSapphire: String = "#4094EC",
    val gemTopaz: String = "#EBAE34",
    val parchmentLight: String = "#E8D8B5",
    val parchmentMid: String = "#D6C093",
    val parchmentEdge: String = "#AE905C",
    val parchmentInk: String = "#26180D",
    val parchmentInkMuted: String = "#59412A",
    val scrollVellumDark: String = "#221A13",
    val scrollRoller: String = "#5C3C22",
    val scrollRollerHighlight: String = "#8E613B",
    val waxSeal: String = "#8F221B",
    val tomeLeather: String = "#2C1812",
    val tomeSpine: String = "#180D0A",
    val slotRecess: String = "#14100D",
    val slotIronBorder: String = "#66533D"
)

@Serializable
data class LayoutSpec(
    val viewportHeightFraction: Float = 0.42f,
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
    val version: String = "1.4.1",
    val displayName: String = "Gothic Stone & Runic Bronze",
    val tokens: ThemeTokenSpec = ThemeTokenSpec(),
    val layout: LayoutSpec = LayoutSpec(),
    val biomes: List<BiomeSpec> = listOf(BiomeSpec(levelIndex = 0, name = "Hall of Echoes"))
)

@Immutable
/**
 * Parsed, WCAG-verified color tokens resolved from `assets/blueprints/hall_of_echoes_blueprint.json`.
 *
 * Centralizes all UI colors (parchment, iron borders, wax seals, rune elements, and status
 * accents) so `scripts/validate_ui_blueprint.py` can enforce zero hardcoded UI colors.
 */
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
    val buttonBorder: Color,
    val bronzeTrim: Color,
    val cobbleMortar: Color,
    val runeSol: Color,
    val runeVel: Color,
    val runeKai: Color,
    val runeOrn: Color,
    val runeVex: Color,
    val runeAex: Color,
    val gemRuby: Color,
    val gemEmerald: Color,
    val gemSapphire: Color,
    val gemTopaz: Color,
    val parchmentLight: Color,
    val parchmentMid: Color,
    val parchmentEdge: Color,
    val parchmentInk: Color,
    val parchmentInkMuted: Color,
    val scrollVellumDark: Color,
    val scrollRoller: Color,
    val scrollRollerHighlight: Color,
    val waxSeal: Color,
    val tomeLeather: Color,
    val tomeSpine: Color,
    val slotRecess: Color,
    val slotIronBorder: Color
) {
    fun runeElementColor(rune: String, index: Int = 0): Color = when (rune.uppercase()) {
        "SOL", "LO", "FUL", "IR", "VEN" -> runeSol
        "VEL", "UM", "YA", "EW", "KATH" -> runeVel
        "KAI", "ON", "VI", "NETA", "RA" -> runeKai
        "ORN", "EE", "OH", "BRO", "DAIN" -> runeOrn
        "VEX", "PAL", "DES", "GOR", "SAR" -> runeVex
        "AEX", "MON", "ZO", "ROS", "KU" -> runeAex
        else -> when (index % 6) {
            0 -> runeSol
            1 -> runeVel
            2 -> runeKai
            3 -> runeOrn
            4 -> runeVex
            else -> runeAex
        }
    }

    fun championGemColor(slotIndex: Int): Color = when (slotIndex % 4) {
        0 -> gemRuby
        1 -> gemEmerald
        2 -> gemSapphire
        else -> gemTopaz
    }
}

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

    fun parseHexColor(hex: String, fallback: Color = Color(0xFF161413)): Color =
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
            buttonBorder = parseHexColor(t.buttonBorder),
            bronzeTrim = parseHexColor(t.bronzeTrim),
            cobbleMortar = parseHexColor(t.cobbleMortar),
            runeSol = parseHexColor(t.runeSol),
            runeVel = parseHexColor(t.runeVel),
            runeKai = parseHexColor(t.runeKai),
            runeOrn = parseHexColor(t.runeOrn),
            runeVex = parseHexColor(t.runeVex),
            runeAex = parseHexColor(t.runeAex),
            gemRuby = parseHexColor(t.gemRuby),
            gemEmerald = parseHexColor(t.gemEmerald),
            gemSapphire = parseHexColor(t.gemSapphire),
            gemTopaz = parseHexColor(t.gemTopaz),
            parchmentLight = parseHexColor(t.parchmentLight),
            parchmentMid = parseHexColor(t.parchmentMid),
            parchmentEdge = parseHexColor(t.parchmentEdge),
            parchmentInk = parseHexColor(t.parchmentInk),
            parchmentInkMuted = parseHexColor(t.parchmentInkMuted),
            scrollVellumDark = parseHexColor(t.scrollVellumDark),
            scrollRoller = parseHexColor(t.scrollRoller),
            scrollRollerHighlight = parseHexColor(t.scrollRollerHighlight),
            waxSeal = parseHexColor(t.waxSeal),
            tomeLeather = parseHexColor(t.tomeLeather),
            tomeSpine = parseHexColor(t.tomeSpine),
            slotRecess = parseHexColor(t.slotRecess),
            slotIronBorder = parseHexColor(t.slotIronBorder)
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
