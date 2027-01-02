# Hall of Echoes — Player & Developer Guide

**Hall of Echoes** is a clean-room native Android real-time grid dungeon crawler built in Kotlin and Jetpack Compose. Gameplay and saves run 100% offline, with optional scoped network access solely for checking and installing updates from GitHub Releases.

## Core Systems

- **Deterministic 6 Hz Simulation (`GameEngine.kt`):** Runs on a 166 ms coroutine loop in `GameViewModel` while unpaused, driving party movement, monster AI, door animations, spell projectiles, survival decay, biome traps, and timed actuator events.
- **24-Champion Roster & Diablo-Style Paper-Doll Inventory (`ChampionRoster.kt`, `ChampionInventoryDialog.kt`):** Recruit or reincarnate up to 4 champions, inspect silhouettes and illustrated equipment slots (`headArmor`, `torsoArmor`, `legsArmor`, `feetArmor`, `leftHand`, `rightHand`), manage carry load (`kg`), transfer items between backpacks, mend wounds, and forge upgraded relics (`+1`/`+2`/`+3`).
- **24-Rune Magic & Animated Arcane Grimoire (`RuneMagic.kt`, `SpellbookDialog.kt`):** Cast 17 Wizard and Priest spells across 4 rune tiers (`POWER`, `ELEMENT`, `FORM`, `CLASS`), browse one illustrated spell per page with animated page flips and arcane lore, pin 3 quick-cast spells, and brew potions using recyclable `Empty Flask` items.
- **5 Connected Dungeon Floors + Endless Echoing Abyss:**
  1. **Level 1: Hall of Echoes** — Champion Mirrors, pressure plate gate, pit switch, Echo Falchion.
  2. **Level 2: Whispering Crypts** — Crystal Fountain, Iron Crypt Key & keyhole gate, Crypt Crawlers.
  3. **Level 3: Sunken Aqueduct** — Teleporter chamber, illusory wall secret, Mist Wraiths.
  4. **Level 4: Clockwork Vault** — Pit bridge switch, Obsidian Vault Key, Astral Claymore, Clockwork Golem.
  5. **Level 5: The Echo Sanctum** — Multi-phase Warden of Echoes boss encounter and the **Crown of Echoes** victory relic.
  6. **Echoing Abyss (Floor 6+):** Procedurally seeded endless descent with scaled Abyss Warden encounters every 5 floors.
- **Unified Expedition, Saves & Settings Scroll (`SettingsDialog.kt`):**
  - **Expedition Tab:** Live party telemetry, Quick-Save (Slot 1), Quick-Heal, Camp/Sleep, Automap, Echoes Codex, Bestiary, and Expedition Feats.
  - **Saves Tab:** 3 atomic JSON save slots (`filesDir`) with inline load, save, and confirmation-guarded delete.
  - **Settings Tab:** Master mute, independent SFX and biome ambience sliders, haptics, viewport swipe-to-turn (with invert option), 5×5 corner radar toggle, auto-save on floor change, keep-screen-awake, gamepad/keyboard reference, **App Updates** controls, and direct access to the **Forbidden Echoes — Cheat Menu**.
- **Controls & Immersion (`MainActivity.kt`, `DungeonHudScreen.kt`):** Edge-to-edge immersive fullscreen with transient swipe-to-reveal system bars, display-cutout padding, compact cobblestone D-pad, optional viewport swipe turning, and hardware keyboard/gamepad bindings (`WASD` / D-Pad, `Q`/`E` strafe, `Space`/`A` attack, `F`/`X` interact, `H`/`Y` quick-heal, `I`/`B` bag, `M` map).
- **In-App GitHub Releases Updater (`AppUpdater.kt`):** Quietly checks `releases/latest` on startup (when enabled in Settings), displays a tappable update banner on the Title Screen, downloads the APK to private app cache with progress reporting, and hands off installation via Android `FileProvider`.

## Building & Testing

```bash
# Validate dungeon JSON schema, standing tiles, and 5-floor BFS reachability
python3 scripts/validate_dungeon_assets.py

# Validate declarative UI blueprint tokens and WCAG contrast ratios
python3 scripts/validate_ui_blueprint.py

# Run JVM unit tests & Android Lint
gradle testGithubDebugUnitTest lintGithubDebug --no-daemon

# Assemble GitHub APK & Google Play AAB
gradle assembleGithubDebug assembleGithubRelease bundlePlayRelease --no-daemon
```
