# Changelog

All notable changes to **Hall of Echoes** are documented here.

## [3.2.5] - 2027-01-02
### Changed
- Made the **Forbidden Echoes — Cheat Menu** button permanently visible in the **Settings** tab (removing the 5-tap hidden seal requirement) alongside a clean version footer.

## [3.2.4] - 2027-01-02
### Documentation & Code Comments
- Expanded `README.md`, `GAME_GUIDE.md`, and `docs/PLAY_STORE_LISTING.md` to reflect the current architecture, Ancient Scroll UI, animated Arcane Grimoire, Diablo-style inventory, unified Settings/Expedition menu, and in-app updater.
- Added `CHANGELOG.md` documenting release milestones.
- Added evergreen KDoc headers across `MainActivity`, `SoundEngine`, `SaveSerializer`, `UiBlueprint`, `ArtAssetBank`, `GameViewModel`, and UI screen/dialog composables without altering executable behavior.

## [3.2.3] - 2027-01-02
### Added
- Scoped `INTERNET` and `REQUEST_INSTALL_PACKAGES` permissions plus `FileProvider` (`res/xml/file_paths.xml`) for in-app APK updates.
- Zero-dependency `AppUpdater` backed by the GitHub Releases API (`releases/latest`) with semantic version comparison, APK download progress, and `FileProvider` installer handoff.
- Title Screen update banner and **Settings → App Updates** section with persisted launch-check toggle, manual check, download/install button, and Releases browser fallback.
- Unit tests in `AppUpdaterTest.kt` and updated `docs/PRIVACY_POLICY.md`.

## [3.2.2] - 2027-01-02
### Added
- Ancient parchment scroll styling (`AncientScrollChrome.kt`) across all game menus and dialogs.
- Animated Arcane Grimoire (`SpellbookDialog.kt`) with one spell per page, illustrated rune diagrams, arcane lore, and page-flip animations.
- Diablo / Icewind Dale-inspired paper-doll equipment layout and illustrated backpack grid (`ChampionInventoryDialog.kt`).
- Unified 3-tab **Expedition, Saves & Settings** menu (`SettingsDialog.kt`) with persisted haptics, swipe-to-turn, invert swipe, keep-screen-awake, corner radar, and auto-save on floor change.

## [3.1.2] - 2027-01-02
### Fixed
- Enabled edge-to-edge immersive fullscreen mode (`BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`) and display cutout padding so the bottom directional pad is never clipped by Android navigation controls.
- Enlarged the 3D dungeon viewport and tightened compact HUD spacing inside the Gothic outer frame.

## [3.1.1] - 2027-01-02
### Added
- Endless Echoing Abyss descent, Dungeon Forge upgrades, biome gear set synergies, and Google Play launch kit documentation.
