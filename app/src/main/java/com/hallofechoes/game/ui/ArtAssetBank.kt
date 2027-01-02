package com.hallofechoes.game.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hallofechoes.game.engine.Item
import com.hallofechoes.game.engine.ItemCategory
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ArtAssetEntrySpec(
    val path: String = "",
    val wallPath: String = "",
    val emissivePath: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val anchorX: Float = 0.5f,
    val anchorY: Float = 0.98f,
    val scaleRatio: Float = 0.9f,
    val bytes: Int = 0
)

@Serializable
data class ArtManifestSpec(
    val schemaVersion: String = "1.3.3",
    val title: ArtAssetEntrySpec = ArtAssetEntrySpec(),
    val biomes: Map<String, ArtAssetEntrySpec> = emptyMap(),
    val door: ArtAssetEntrySpec = ArtAssetEntrySpec(),
    val monsters: Map<String, ArtAssetEntrySpec> = emptyMap(),
    val items: Map<String, ArtAssetEntrySpec> = emptyMap(),
    val props: Map<String, ArtAssetEntrySpec> = emptyMap(),
    val portraits: Map<String, ArtAssetEntrySpec> = emptyMap(),
    val ui: Map<String, ArtAssetEntrySpec> = emptyMap()
)

@Immutable
data class SpriteAsset(
    val bitmap: ImageBitmap,
    val emissive: ImageBitmap? = null,
    val anchorX: Float = 0.5f,
    val anchorY: Float = 0.98f,
    val scaleRatio: Float = 0.9f
)

@Immutable
/**
 * In-memory cache of decoded WebP sprites, biome masonry textures, portraits, and paired
 * emissive glow maps loaded from `assets/art/asset_manifest.json`.
 *
 * Every lookup returns nullable `ImageBitmap` so composables fall back gracefully to
 * procedural Canvas rendering in headless previews or JVM tests.
 */
class ArtAssetBank(
    val titleBg: ImageBitmap? = null,
    val titleEmissive: ImageBitmap? = null,
    val biomeWalls: Map<BiomeStyle, SpriteAsset> = emptyMap(),
    val doorBitmap: ImageBitmap? = null,
    val monsters: Map<String, SpriteAsset> = emptyMap(),
    val items: Map<String, SpriteAsset> = emptyMap(),
    val props: Map<String, SpriteAsset> = emptyMap(),
    val portraits: Map<String, ImageBitmap> = emptyMap(),
    val uiSprites: Map<String, ImageBitmap> = emptyMap()
) {
    fun biomeWall(style: BiomeStyle): SpriteAsset? = biomeWalls[style]

    fun biomeFloor(style: BiomeStyle): ImageBitmap? =
        uiSprites["floor_${style.name.lowercase()}"] ?: uiSprites["floor_flagstone"]

    fun biomeCeiling(style: BiomeStyle): ImageBitmap? =
        uiSprites["ceiling_${style.name.lowercase()}"] ?: biomeFloor(style)

    fun biomeDoor(style: BiomeStyle): ImageBitmap? =
        uiSprites["door_${style.name.lowercase()}"] ?: doorBitmap

    fun propSprite(key: String): SpriteAsset? = props[key.lowercase()]

    fun uiSprite(key: String): ImageBitmap? = uiSprites[key.lowercase()]

    fun championGem(slotIndex: Int): ImageBitmap? = when (slotIndex % 4) {
        0 -> uiSprites["gem_ruby"]
        1 -> uiSprites["gem_emerald"]
        2 -> uiSprites["gem_sapphire"]
        else -> uiSprites["gem_topaz"]
    }

    private val weaponKeyCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun weaponIconFor(item: Item?): ImageBitmap? {
        if (item == null) return uiSprites["weapon_unarmed"] ?: uiSprites["weapon_mace"]
        val key = weaponKeyCache.getOrPut(item.id) {
            val text = "${item.id} ${item.name}".lowercase()
            when {
                text.contains("bow") || text.contains("sling") || text.contains("crossbow") -> "weapon_bow"
                text.contains("staff") || text.contains("wand") || text.contains("rod") || text.contains("scepter") -> "weapon_staff"
                text.contains("dirk") || text.contains("dagger") || text.contains("knife") -> "weapon_dirk"
                text.contains("blade") || text.contains("sword") || text.contains("falchion") || text.contains("sabre") || text.contains("rapier") || text.contains("axe") -> "weapon_runeblade"
                else -> "weapon_mace"
            }
        }
        return uiSprites[key]
    }

    fun monsterSprite(kind: String): SpriteAsset? =
        monsters[kind.lowercase()] ?: monsters["sentinel"]

    fun itemSprite(item: Item): SpriteAsset? {
        val idLower = item.id.lowercase()
        val nameLower = item.name.lowercase()
        val key = when {
            idLower == "relic_echo_crown" || nameLower.contains("crown") -> "crown"
            idLower.contains("blade") || idLower.contains("falchion") || nameLower.contains("blade") || nameLower.contains("sword") -> "runeblade"
            item.category == ItemCategory.WEAPON -> "weapon"
            item.category == ItemCategory.TORCH -> "torch"
            item.category == ItemCategory.POTION || item.category == ItemCategory.FLASK -> "potion"
            item.category == ItemCategory.KEY -> "key"
            else -> null
        }
        return key?.let { items[it] }
    }

    fun portrait(championName: String): ImageBitmap? =
        portraits[championName.trim().lowercase()]

    companion object {
        val EMPTY = ArtAssetBank()
        private val json = Json { ignoreUnknownKeys = true }

        private fun decodeAssetBitmap(context: Context, assetPath: String?): ImageBitmap? {
            if (assetPath.isNullOrBlank()) return null
            return runCatching {
                context.assets.open(assetPath).use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }

        fun loadFromAssets(
            context: Context,
            manifestPath: String = "art/asset_manifest.json"
        ): ArtAssetBank = runCatching {
            val raw = context.assets.open(manifestPath).bufferedReader().use { it.readText() }
            val spec = json.decodeFromString<ArtManifestSpec>(raw)

            val titleBg = decodeAssetBitmap(context, spec.title.path)
            val titleEm = decodeAssetBitmap(context, spec.title.emissivePath)
            val door = decodeAssetBitmap(context, spec.door.path)

            val biomeWalls = buildMap {
                for ((styleName, entry) in spec.biomes) {
                    val style = runCatching { BiomeStyle.valueOf(styleName.uppercase()) }.getOrNull() ?: continue
                    val bmp = decodeAssetBitmap(context, entry.wallPath.ifBlank { entry.path }) ?: continue
                    val em = decodeAssetBitmap(context, entry.emissivePath)
                    put(style, SpriteAsset(bitmap = bmp, emissive = em))
                }
            }

            val monsters = buildMap {
                for ((kind, entry) in spec.monsters) {
                    val bmp = decodeAssetBitmap(context, entry.path) ?: continue
                    val em = decodeAssetBitmap(context, entry.emissivePath)
                    put(
                        kind.lowercase(),
                        SpriteAsset(
                            bitmap = bmp,
                            emissive = em,
                            anchorX = entry.anchorX,
                            anchorY = entry.anchorY,
                            scaleRatio = entry.scaleRatio
                        )
                    )
                }
            }

            val items = buildMap {
                for ((key, entry) in spec.items) {
                    val bmp = decodeAssetBitmap(context, entry.path) ?: continue
                    val em = decodeAssetBitmap(context, entry.emissivePath)
                    put(
                        key.lowercase(),
                        SpriteAsset(
                            bitmap = bmp,
                            emissive = em,
                            anchorX = entry.anchorX,
                            anchorY = entry.anchorY
                        )
                    )
                }
            }

            val props = buildMap {
                for ((key, entry) in spec.props) {
                    val bmp = decodeAssetBitmap(context, entry.path) ?: continue
                    val em = decodeAssetBitmap(context, entry.emissivePath)
                    put(
                        key.lowercase(),
                        SpriteAsset(
                            bitmap = bmp,
                            emissive = em,
                            anchorX = entry.anchorX,
                            anchorY = entry.anchorY,
                            scaleRatio = entry.scaleRatio
                        )
                    )
                }
            }

            val portraits = buildMap {
                for ((name, entry) in spec.portraits) {
                    val bmp = decodeAssetBitmap(context, entry.path) ?: continue
                    put(name.lowercase(), bmp)
                }
            }

            val uiSprites = buildMap {
                for ((key, entry) in spec.ui) {
                    val bmp = decodeAssetBitmap(context, entry.path) ?: continue
                    put(key.lowercase(), bmp)
                }
            }

            ArtAssetBank(
                titleBg = titleBg,
                titleEmissive = titleEm,
                biomeWalls = biomeWalls,
                doorBitmap = door,
                monsters = monsters,
                items = items,
                props = props,
                portraits = portraits,
                uiSprites = uiSprites
            )
        }.getOrElse { EMPTY }
    }
}

val LocalArtBank = staticCompositionLocalOf { ArtAssetBank.EMPTY }
