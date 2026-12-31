# Hall of Echoes (v1.0.0) — Player & Developer Guide

**Hall of Echoes** is a 100% offline, clean-room Android dungeon crawler built in Kotlin and Jetpack Compose, inspired by classic real-time grid dungeon crawlers.

## Core Features
- **Deterministic 6 Hz Simulation (`GameEngine.kt`):** Real-time movement, monster AI, door opening/closing animations, spell projectiles, survival decay, and timed actuators.
- **4-Champion Party & Inventory:** Recruit echoes from Champion Mirrors on Level 1 (*Kael* & *Mira* alongside starters *Torin* & *Lyra*), equip weapons/armor across 6 slots, manage carry weight (`kg`), mend body-part wounds, and camp to recover.
- **16-Spell 24-Rune Grimoire & Empty-Flask Alchemy:** Cast Wizard and Priest spells across 4 rune tiers (`POWER`, `ELEMENT`, `FORM`, `CLASS`) or quick-cast from the **Tome** dialog. Brewing potions consumes an `Empty Flask`, and drinking any potion recycles an `Empty Flask` back into your pack.
- **5 Connected Floors:**
  1. **Level 1: Hall of Echoes** — Champion Mirrors, pressure plate gate, pit switch, Echo Falchion.
  2. **Level 2: Whispering Crypts** — Crystal Fountain, Iron Crypt Key & keyhole gate, Crypt Crawlers.
  3. **Level 3: Sunken Aqueduct** — Teleporter chamber, illusory wall secret, Mist Wraiths.
  4. **Level 4: Clockwork Vault** — Pit bridge switch, Obsidian Vault Key, Astral Claymore, Clockwork Golem.
  5. **Level 5: The Echo Sanctum** — Warden of Echoes boss encounter and the **Crown of Echoes** victory relic.
- **Fog-of-War Automap, Procedural PCM SFX & Haptics:** Built-in 16-bit PCM synthesizer (`SoundEngine.kt`) with zero external audio assets, Compose haptics, and 3 offline JSON save slots.
- **Arcane Cheat Menu:** Toggle God Mode, Infinite Mana, Infinite Stamina, No Survival Decay, Full Bright, Rapid Attack, 5x XP, Skeleton Key, Reveal Secrets, or Full Party Restore at any time.

## Building & Testing
```bash
# Validate all 5 dungeon JSON floors
python3 scripts/validate_dungeon_assets.py

# Run JVM unit tests & Android Lint
gradle testGithubDebugUnitTest lintGithubDebug --no-daemon

# Assemble GitHub APK & Google Play AAB
gradle assembleGithubRelease bundlePlayRelease --no-daemon
```
