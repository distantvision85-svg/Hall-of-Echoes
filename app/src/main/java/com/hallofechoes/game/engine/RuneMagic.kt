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
    val effect: SpellEffect
)

enum class SpellEffect {
    LIGHT,
    FIREBALL,
    POISON_BOLT,
    HEAL_POTION,
    PARTY_SHIELD,
    OPEN_DOOR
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
        SpellDefinition(listOf("IGN"), "Arcane Torch", SkillClass.WIZARD, 3, SpellEffect.LIGHT),
        SpellDefinition(listOf("IGN", "FLX"), "Cinder Orb", SkillClass.WIZARD, 7, SpellEffect.FIREBALL),
        SpellDefinition(listOf("UMB", "TOX"), "Venom Bolt", SkillClass.WIZARD, 5, SpellEffect.POISON_BOLT),
        SpellDefinition(listOf("VIT"), "Vitality Draught", SkillClass.PRIEST, 5, SpellEffect.HEAL_POTION),
        SpellDefinition(listOf("TER"), "Stone Ward", SkillClass.PRIEST, 4, SpellEffect.PARTY_SHIELD),
        SpellDefinition(listOf("NEX"), "Unseal Gate", SkillClass.WIZARD, 4, SpellEffect.OPEN_DOOR)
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
