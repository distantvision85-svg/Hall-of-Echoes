package com.hallofechoes.game.engine

/**
 * 24-Rune 4-tier arcane casting grammar:
 * Power -> Element -> Form -> Alignment.
 */
enum class RuneRow(val runes: List<String>) {
    POWER(listOf("SOL", "VEL", "KAI", "ORN", "VEX", "AEX")),
    ELEMENT(listOf("TER", "VIT", "AER", "IGN", "UMB", "NEX")),
    FORM(listOf("TOX", "SPI", "SIG", "FLX", "FOR", "VOR")),
    CLASS(listOf("STR", "AGI", "WIS", "VITL", "LUX", "NUL"))
}

data class SpellDefinition(
    val sequence: List<String>,
    val name: String,
    val school: SkillClass,
    val baseMana: Int,
    val effect: SpellEffect,
    val description: String,
    val requiresEmptyFlask: Boolean = false
)

enum class SpellEffect {
    LIGHT,
    FIREBALL,
    POISON_BOLT,
    LIGHTNING_BOLT,
    DISPEL_SHADOW,
    OPEN_DOOR,
    TELEKINESIS,
    TRUE_SIGHT,
    FREEZE_FOES,
    BREW_HEALTH_POTION,
    BREW_STAMINA_POTION,
    BREW_MANA_POTION,
    BREW_CURE_POTION,
    PARTY_SHIELD,
    PARTY_HEAL,
    FIRE_SHIELD,
    REVIVE_ALLY
}

object RuneMagic {
    val powerMultipliers = mapOf(
        "SOL" to 1,
        "VEL" to 2,
        "KAI" to 3,
        "ORN" to 4,
        "VEX" to 5,
        "AEX" to 6
    )

    val spellBook: List<SpellDefinition> = listOf(
        // Wizard Spells
        SpellDefinition(
            sequence = listOf("IGN"),
            name = "Arcane Torch",
            school = SkillClass.WIZARD,
            baseMana = 3,
            effect = SpellEffect.LIGHT,
            description = "Summons magical illumination around the party."
        ),
        SpellDefinition(
            sequence = listOf("IGN", "FLX"),
            name = "Cinder Orb",
            school = SkillClass.WIZARD,
            baseMana = 7,
            effect = SpellEffect.FIREBALL,
            description = "Launches a blazing sphere down the corridor."
        ),
        SpellDefinition(
            sequence = listOf("UMB", "TOX"),
            name = "Venom Bolt",
            school = SkillClass.WIZARD,
            baseMana = 5,
            effect = SpellEffect.POISON_BOLT,
            description = "Fires a corrosive dart of shadow venom."
        ),
        SpellDefinition(
            sequence = listOf("AER", "FLX"),
            name = "Arc Lightning",
            school = SkillClass.WIZARD,
            baseMana = 8,
            effect = SpellEffect.LIGHTNING_BOLT,
            description = "Hurls a long-range bolt of storm lightning."
        ),
        SpellDefinition(
            sequence = listOf("NEX", "VOR"),
            name = "Phantom Mist",
            school = SkillClass.WIZARD,
            baseMana = 6,
            effect = SpellEffect.DISPEL_SHADOW,
            description = "Releases a disruptive wave that rends dungeon foes."
        ),
        SpellDefinition(
            sequence = listOf("NEX"),
            name = "Unseal Gate",
            school = SkillClass.WIZARD,
            baseMana = 4,
            effect = SpellEffect.OPEN_DOOR,
            description = "Remotely toggles a gate or door directly ahead."
        ),
        SpellDefinition(
            sequence = listOf("AER", "SPI"),
            name = "Zephyr Push",
            school = SkillClass.WIZARD,
            baseMana = 4,
            effect = SpellEffect.TELEKINESIS,
            description = "Shoves an adjacent foe back one tile."
        ),
        SpellDefinition(
            sequence = listOf("UMB", "SIG", "LUX"),
            name = "Veil of Sight",
            school = SkillClass.WIZARD,
            baseMana = 5,
            effect = SpellEffect.TRUE_SIGHT,
            description = "Reveals illusory walls and hidden pits temporarily."
        ),
        SpellDefinition(
            sequence = listOf("TER", "FOR"),
            name = "Freeze Time",
            school = SkillClass.WIZARD,
            baseMana = 6,
            effect = SpellEffect.FREEZE_FOES,
            description = "Binds nearby monsters in temporal stasis."
        ),

        // Priest & Alchemy Spells
        SpellDefinition(
            sequence = listOf("VIT"),
            name = "Vitality Draught",
            school = SkillClass.PRIEST,
            baseMana = 5,
            effect = SpellEffect.BREW_HEALTH_POTION,
            description = "Brews a healing potion into an Empty Flask.",
            requiresEmptyFlask = true
        ),
        SpellDefinition(
            sequence = listOf("TER", "VIT"),
            name = "Stamina Tonic",
            school = SkillClass.PRIEST,
            baseMana = 4,
            effect = SpellEffect.BREW_STAMINA_POTION,
            description = "Brews a vigor elixir into an Empty Flask.",
            requiresEmptyFlask = true
        ),
        SpellDefinition(
            sequence = listOf("NEX", "WIS"),
            name = "Aether Elixir",
            school = SkillClass.PRIEST,
            baseMana = 6,
            effect = SpellEffect.BREW_MANA_POTION,
            description = "Brews a mana-restoring elixir into an Empty Flask.",
            requiresEmptyFlask = true
        ),
        SpellDefinition(
            sequence = listOf("VIT", "TOX"),
            name = "Purify Draught",
            school = SkillClass.PRIEST,
            baseMana = 4,
            effect = SpellEffect.BREW_CURE_POTION,
            description = "Brews a wound-mending draught into an Empty Flask.",
            requiresEmptyFlask = true
        ),
        SpellDefinition(
            sequence = listOf("TER"),
            name = "Stone Ward",
            school = SkillClass.PRIEST,
            baseMana = 4,
            effect = SpellEffect.PARTY_SHIELD,
            description = "Shields the party with stone armor and restores stamina."
        ),
        SpellDefinition(
            sequence = listOf("VIT", "SIG", "VITL"),
            name = "Sanctuary Mend",
            school = SkillClass.PRIEST,
            baseMana = 7,
            effect = SpellEffect.PARTY_HEAL,
            description = "Directly heals all living champions without a flask."
        ),
        SpellDefinition(
            sequence = listOf("IGN", "SIG", "STR"),
            name = "Flame Ward",
            school = SkillClass.PRIEST,
            baseMana = 5,
            effect = SpellEffect.FIRE_SHIELD,
            description = "Raises a radiant ward and adds magical light."
        ),
        SpellDefinition(
            sequence = listOf("VIT", "FLX", "VITL"),
            name = "Vi Revival",
            school = SkillClass.PRIEST,
            baseMana = 12,
            effect = SpellEffect.REVIVE_ALLY,
            description = "Calls a fallen champion back from the echo, or mends the living."
        )
    )

    fun nextRowFor(queuedRunes: List<String>): RuneRow? = when (queuedRunes.size) {
        0 -> RuneRow.POWER
        1 -> RuneRow.ELEMENT
        2 -> RuneRow.FORM
        3 -> RuneRow.CLASS
        else -> null
    }

    fun manaCost(powerRune: String, spell: SpellDefinition): Int {
        val mult = powerMultipliers[powerRune] ?: 1
        return spell.baseMana + (mult - 1) * 2
    }

    fun resolveSpell(queuedRunes: List<String>): Pair<Int, SpellDefinition>? {
        if (queuedRunes.size < 2) return null
        val power = powerMultipliers[queuedRunes[0]] ?: return null
        val body = queuedRunes.drop(1)
        val spell = spellBook.firstOrNull { it.sequence == body } ?: return null
        return power to spell
    }
}
