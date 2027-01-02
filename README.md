# Hall of Echoes

Native Android real-time first-person grid dungeon crawler RPG built in **Kotlin** and **Jetpack Compose**, featuring 24-rune magic, puzzle actuators, ancient scroll UI chrome, an animated Arcane Grimoire, Diablo-style paper-doll inventory, procedural 16-bit PCM audio, and optional GitHub Releases in-app updates.

## Highlights

- **Offline Gameplay & Local Saves:** Play anywhere with zero accounts, zero ads, and zero telemetry. Save progress across 3 local JSON slots with optional auto-save on floor transitions.
- **5 Hand-Crafted Biomes + Endless Echoing Abyss:** Explore *Hall of Echoes*, *Whispering Crypts*, *Sunken Aqueduct*, *Clockwork Vault*, and *The Echo Sanctum*, defeat the multi-phase Warden of Echoes, then descend into procedurally seeded Abyss depths.
- **24-Rune Magic & Animated Arcane Grimoire:** Weave `POWER`, `ELEMENT`, `FORM`, and `CLASS` runes across 17 spells, pin your top 3 to the quick-cast bar, flip illustrated grimoire pages one spell per page, and brew/recycle potions with Empty Flasks.
- **Diablo / Icewind Dale Paper-Doll Inventory & Forge:** Manage a 4-champion party recruited from 24 echoes, equip gear across `headArmor`, `torsoArmor`, `legsArmor`, `feetArmor`, `leftHand`, and `rightHand` slots, fuse forged relics (`+1`/`+2`/`+3`), and unlock biome gear synergies.
- **Unified Ancient Scroll Menus:** Parchment-and-iron dialogs for **Expedition, Saves & Settings**, **Automap**, **Bestiary**, **Echoes Codex**, **Expedition Feats**, and **Hall of Champions**.
- **Built-In GitHub Releases Updater:** Scoped `INTERNET` and `REQUEST_INSTALL_PACKAGES` permissions power quiet startup update checks, manual checks in **Settings → App Updates**, APK download with progress, and `FileProvider` installer handoff.

## Architecture Overview

| Module / Package | Responsibility |
| --- | --- |
| `com.hallofechoes.game.engine` | Pure immutable 6 Hz simulation (`GameEngine`), data models (`DungeonModels`), 24-rune spell system (`RuneMagic`), 24-hero roster (`ChampionRoster`), and JSON save serializer (`SaveSerializer`). |
| `com.hallofechoes.game.ui` | Jetpack Compose HUD (`DungeonHudScreen`), first-person 3D-projection viewport (`DungeonViewport`), declarative WCAG-validated theme (`UiBlueprint`), WebP/emissive asset bank (`ArtAssetBank`), scroll chrome (`AncientScrollChrome`), and game dialogs. |
| `com.hallofechoes.game.audio` | Zero-asset procedural 16-bit PCM SFX and biome ambience synthesizer (`SoundEngine`). |
| `com.hallofechoes.game.update` | Zero-dependency GitHub Releases checker, APK downloader, and `FileProvider` installer launcher (`AppUpdater`). |

## Building & Verification

Requires **JDK 17** and **Gradle 8.10.2** (`compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`).

```bash
# 1. Validate all 5 dungeon JSON layouts (schema + standing tiles + 5-floor BFS reachability)
python3 scripts/validate_dungeon_assets.py

# 2. Validate declarative UI blueprint & WCAG contrast ratios
python3 scripts/validate_ui_blueprint.py

# 3. Run JVM unit tests & Android Lint
gradle testGithubDebugUnitTest lintGithubDebug --no-daemon

# 4. Assemble downloadable APK & Play Store AAB
gradle assembleGithubDebug assembleGithubRelease bundlePlayRelease --no-daemon
```

## Documentation

- [Player & Developer Guide](GAME_GUIDE.md)
- [Changelog](CHANGELOG.md)
- [Privacy Policy](docs/PRIVACY_POLICY.md)
- [Google Play Launch Kit](docs/PLAY_STORE_LISTING.md)
