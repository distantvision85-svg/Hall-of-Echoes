package com.hallofechoes.game.engine

/**
 * Full 24-Champion Hall of Champions roster inspired by classic Dungeon Master (1987).
 * Every champion has bespoke stats, starting skill XP, hidden sub-skills, signature gear,
 * and a matching bronze-medallion portrait in assets/art/portraits/.
 */
object ChampionRoster {

    private fun xp(ftr: Long = 0L, nin: Long = 0L, pri: Long = 0L, wiz: Long = 0L) = mapOf(
        SkillClass.FIGHTER to ftr,
        SkillClass.NINJA to nin,
        SkillClass.PRIEST to pri,
        SkillClass.WIZARD to wiz
    )

    val ALL_CHAMPIONS: List<Champion> = listOf(
        Champion(
            id = "echo_torin", name = "Torin", title = "Iron Vanguard",
            hp = 90, maxHp = 90, stamina = 82, maxStamina = 82, mana = 12, maxMana = 12,
            strength = 56, dexterity = 42, wisdom = 36, vitality = 54, antiMagic = 38, antiFire = 44, luck = 42,
            skillXp = xp(ftr = 1200L, pri = 500L),
            hiddenSkillXp = mapOf(HiddenSkill.SWING to 600L, HiddenSkill.CLUB to 600L, HiddenSkill.PARRY to 500L),
            torsoArmor = Item("arm_leather", "Worn Jerkin", ItemCategory.ARMOR, 3.0f, defensePower = 6, preferredSlot = EquipmentSlot.TORSO),
            rightHand = Item("wpn_mace", "Runed Mace", ItemCategory.WEAPON, 2.5f, attackPower = 13, preferredSlot = EquipmentSlot.RIGHT_HAND),
            backpack = listOf(
                Item("food_bread", "Waybread", ItemCategory.FOOD, 0.4f, nutrition = 240),
                Item("water_skin", "Waterskin", ItemCategory.WATER, 0.6f, hydration = 300)
            )
        ),
        Champion(
            id = "echo_lyra", name = "Lyra", title = "Arcane Seer",
            hp = 58, maxHp = 58, stamina = 65, maxStamina = 65, mana = 48, maxMana = 48,
            strength = 36, dexterity = 46, wisdom = 58, vitality = 40, antiMagic = 54, antiFire = 42, luck = 48,
            skillXp = xp(pri = 600L, wiz = 1500L),
            hiddenSkillXp = mapOf(HiddenSkill.FIRE to 700L, HiddenSkill.AIR to 600L, HiddenSkill.WATER to 500L),
            leftHand = Item("torch_1", "Echo Torch", ItemCategory.TORCH, 1.0f, lightCharge = 100, preferredSlot = EquipmentSlot.LEFT_HAND),
            rightHand = Item("wpn_yew_staff", "Yew Staff", ItemCategory.WEAPON, 1.6f, attackPower = 7, preferredSlot = EquipmentSlot.RIGHT_HAND),
            backpack = listOf(
                Item("pot_heal", "Vitality Flask", ItemCategory.POTION, 0.5f, healAmount = 35),
                Item("flask_empty_1", "Empty Flask", ItemCategory.FLASK, 0.2f),
                Item("flask_empty_2", "Empty Flask", ItemCategory.FLASK, 0.2f)
            )
        ),
        Champion(
            id = "echo_kael", name = "Kael", title = "Shadowblade",
            hp = 72, maxHp = 72, stamina = 86, maxStamina = 86, mana = 18, maxMana = 18,
            strength = 46, dexterity = 58, wisdom = 40, vitality = 44, antiMagic = 40, antiFire = 44, luck = 52,
            skillXp = xp(ftr = 600L, nin = 1400L),
            hiddenSkillXp = mapOf(HiddenSkill.THRUST to 600L, HiddenSkill.THROW to 700L, HiddenSkill.STEAL to 500L),
            rightHand = Item("wpn_dirk", "Silent Dirk", ItemCategory.WEAPON, 1.0f, attackPower = 11, preferredSlot = EquipmentSlot.RIGHT_HAND),
            backpack = listOf(Item("relic_rabbits_foot", "Rabbit's Foot", ItemCategory.MISC, 0.1f, luckBonus = 10))
        ),
        Champion(
            id = "echo_mira", name = "Mira", title = "Dawn Cleric",
            hp = 68, maxHp = 68, stamina = 74, maxStamina = 74, mana = 38, maxMana = 38,
            strength = 42, dexterity = 44, wisdom = 54, vitality = 52, antiMagic = 52, antiFire = 48, luck = 46,
            skillXp = xp(pri = 1400L, wiz = 600L),
            hiddenSkillXp = mapOf(HiddenSkill.HEAL to 800L, HiddenSkill.DEFEND to 600L, HiddenSkill.IDENTIFY to 500L),
            rightHand = Item("wpn_sceptre_lyf", "Sceptre of Dawn", ItemCategory.WEAPON, 1.8f, attackPower = 9, preferredSlot = EquipmentSlot.RIGHT_HAND),
            backpack = listOf(
                Item("pot_dawn", "Dawn Vial", ItemCategory.POTION, 0.5f, healAmount = 30),
                Item("flask_empty_mira", "Empty Flask", ItemCategory.FLASK, 0.2f)
            )
        ),
        Champion(
            id = "echo_aldric", name = "Aldric", title = "Oathbound Paladin",
            hp = 88, maxHp = 88, stamina = 78, maxStamina = 78, mana = 24, maxMana = 24,
            strength = 54, dexterity = 40, wisdom = 46, vitality = 55, antiMagic = 48, antiFire = 46, luck = 44,
            skillXp = xp(ftr = 1100L, pri = 900L),
            hiddenSkillXp = mapOf(HiddenSkill.SWING to 700L, HiddenSkill.DEFEND to 600L),
            torsoArmor = Item("arm_mail_aketon", "Mail Aketon", ItemCategory.ARMOR, 4.2f, defensePower = 9, preferredSlot = EquipmentSlot.TORSO),
            rightHand = Item("wpn_broadsword", "Steel Broadsword", ItemCategory.WEAPON, 2.8f, attackPower = 14, preferredSlot = EquipmentSlot.RIGHT_HAND)
        ),
        Champion(
            id = "echo_vespera", name = "Vespera", title = "Dusk Stalker",
            hp = 64, maxHp = 64, stamina = 88, maxStamina = 88, mana = 26, maxMana = 26,
            strength = 40, dexterity = 60, wisdom = 48, vitality = 40, antiMagic = 48, antiFire = 38, luck = 54,
            skillXp = xp(nin = 1500L, wiz = 700L),
            hiddenSkillXp = mapOf(HiddenSkill.STEAL to 800L, HiddenSkill.THROW to 700L),
            rightHand = Item("wpn_dusk_dagger", "Dusk Stiletto", ItemCategory.WEAPON, 0.9f, attackPower = 12, preferredSlot = EquipmentSlot.RIGHT_HAND)
        ),
        Champion(
            id = "echo_dorn", name = "Dorn", title = "Ironbreaker",
            hp = 96, maxHp = 96, stamina = 84, maxStamina = 84, mana = 8, maxMana = 8,
            strength = 60, dexterity = 36, wisdom = 34, vitality = 60, antiMagic = 42, antiFire = 56, luck = 40,
            skillXp = xp(ftr = 1600L),
            hiddenSkillXp = mapOf(HiddenSkill.CLUB to 900L, HiddenSkill.PARRY to 700L),
            headArmor = Item("arm_iron_helm", "Forged Helm", ItemCategory.ARMOR, 2.4f, defensePower = 6, preferredSlot = EquipmentSlot.HEAD),
            rightHand = Item("wpn_warhammer", "Forge Hammer", ItemCategory.WEAPON, 3.6f, attackPower = 16, preferredSlot = EquipmentSlot.RIGHT_HAND)
        ),
        Champion(
            id = "echo_sylvi", name = "Sylvi", title = "Briar Ranger",
            hp = 70, maxHp = 70, stamina = 90, maxStamina = 90, mana = 18, maxMana = 18,
            strength = 44, dexterity = 56, wisdom = 44, vitality = 48, antiMagic = 42, antiFire = 42, luck = 50,
            skillXp = xp(ftr = 500L, nin = 1300L, pri = 500L),
            hiddenSkillXp = mapOf(HiddenSkill.SHOOT to 900L, HiddenSkill.THROW to 600L),
            rightHand = Item("wpn_hunter_bow", "Yew Longbow", ItemCategory.WEAPON, 1.5f, attackPower = 12, preferredSlot = EquipmentSlot.RIGHT_HAND)
        ),
        Champion(
            id = "echo_orin", name = "Orin", title = "Elder Archmage",
            hp = 52, maxHp = 52, stamina = 58, maxStamina = 58, mana = 58, maxMana = 58,
            strength = 32, dexterity = 38, wisdom = 62, vitality = 38, antiMagic = 60, antiFire = 52, luck = 45,
            skillXp = xp(wiz = 2200L, pri = 700L),
            hiddenSkillXp = mapOf(HiddenSkill.FIRE to 900L, HiddenSkill.AIR to 900L, HiddenSkill.EARTH to 700L),
            rightHand = Item("wpn_arch_staff", "Staff of Echoes", ItemCategory.WEAPON, 1.7f, attackPower = 8, preferredSlot = EquipmentSlot.RIGHT_HAND),
            backpack = listOf(Item("flask_empty_orin", "Empty Flask", ItemCategory.FLASK, 0.2f))
        ),
        Champion(
            id = "echo_nyx", name = "Nyx", title = "Veil Assassin",
            hp = 62, maxHp = 62, stamina = 88, maxStamina = 88, mana = 14, maxMana = 14,
            strength = 45, dexterity = 62, wisdom = 38, vitality = 40, antiMagic = 38, antiFire = 40, luck = 56,
            skillXp = xp(nin = 1800L),
            hiddenSkillXp = mapOf(HiddenSkill.THRUST to 800L, HiddenSkill.STEAL to 800L),
            rightHand = Item("wpn_assassin_blade", "Nightfang Dirk", ItemCategory.WEAPON, 1.0f, attackPower = 13, preferredSlot = EquipmentSlot.RIGHT_HAND)
        ),
        Champion(
            id = "echo_bram", name = "Bram", title = "Ash Berserker",
            hp = 94, maxHp = 94, stamina = 90, maxStamina = 90, mana = 6, maxMana = 6,
            strength = 62, dexterity = 44, wisdom = 32, vitality = 56, antiMagic = 34, antiFire = 50, luck = 38,
            skillXp = xp(ftr = 1500L, nin = 500L),
            hiddenSkillXp = mapOf(HiddenSkill.SWING to 900L, HiddenSkill.FIGHT to 600L),
            rightHand = Item("wpn_cleaver", "Iron Cleaver", ItemCategory.WEAPON, 3.8f, attackPower = 17, preferredSlot = EquipmentSlot.RIGHT_HAND)
        ),
        Champion(
            id = "echo_isolde", name = "Isolde", title = "Runic Templar",
            hp = 78, maxHp = 78, stamina = 74, maxStamina = 74, mana = 34, maxMana = 34,
            strength = 48, dexterity = 42, wisdom = 52, vitality = 52, antiMagic = 54, antiFire = 48, luck = 44,
            skillXp = xp(ftr = 800L, pri = 1300L),
            hiddenSkillXp = mapOf(HiddenSkill.DEFEND to 800L, HiddenSkill.HEAL to 700L),
            torsoArmor = Item("arm_templar_mail", "Bronze Mail", ItemCategory.ARMOR, 3.8f, defensePower = 8, preferredSlot = EquipmentSlot.TORSO),
            rightHand = Item("wpn_flail", "Sanctified Mace", ItemCategory.WEAPON, 2.4f, attackPower = 12, preferredSlot = EquipmentSlot.RIGHT_HAND)
        ),
        Champion(
            id = "echo_garrick", name = "Garrick", title = "Gate Halberdier",
            hp = 86, maxHp = 86, stamina = 80, maxStamina = 80, mana = 10, maxMana = 10,
            strength = 55, dexterity = 46, wisdom = 38, vitality = 52, antiMagic = 40, antiFire = 44, luck = 42,
            skillXp = xp(ftr = 1500L),
            hiddenSkillXp = mapOf(HiddenSkill.THRUST to 800L, HiddenSkill.PARRY to 800L),
            rightHand = Item("wpn_halberd", "Watchman Halberd", ItemCategory.WEAPON, 3.4f, attackPower = 15, preferredSlot = EquipmentSlot.RIGHT_HAND)
        ),
        Champion(
            id = "echo_talia", name = "Talia", title = "Ember Weaver",
            hp = 56, maxHp = 56, stamina = 64, maxStamina = 64, mana = 52, maxMana = 52,
            strength = 36, dexterity = 46, wisdom = 58, vitality = 40, antiMagic = 50, antiFire = 62, luck = 46,
            skillXp = xp(wiz = 1800L),
            hiddenSkillXp = mapOf(HiddenSkill.FIRE to 1200L, HiddenSkill.AIR to 600L),
            leftHand = Item("torch_talia", "Ember Torch", ItemCategory.TORCH, 1.0f, lightCharge = 100, preferredSlot = EquipmentSlot.LEFT_HAND),
            rightHand = Item("wpn_ember_wand", "Ember Wand", ItemCategory.WEAPON, 0.8f, attackPower = 8, preferredSlot = EquipmentSlot.RIGHT_HAND)
        ),
        Champion(
            id = "echo_fenris", name = "Fenris", title = "Frost Fang",
            hp = 88, maxHp = 88, stamina = 88, maxStamina = 88, mana = 10, maxMana = 10,
            strength = 58, dexterity = 50, wisdom = 34, vitality = 54, antiMagic = 36, antiFire = 46, luck = 44,
            skillXp = xp(ftr = 1100L, nin = 900L),
            hiddenSkillXp = mapOf(HiddenSkill.SWING to 700L, HiddenSkill.FIGHT to 700L),
            rightHand = Item("wpn_frost_axe", "Wolfjaw Axe", ItemCategory.WEAPON, 3.2f, attackPower = 15, preferredSlot = EquipmentSlot.RIGHT_HAND)
        ),
        Champion(
            id = "echo_maren", name = "Maren", title = "Vault Alchemist",
            hp = 62, maxHp = 62, stamina = 72, maxStamina = 72, mana = 40, maxMana = 40,
            strength = 38, dexterity = 48, wisdom = 56, vitality = 46, antiMagic = 52, antiFire = 54, luck = 50,
            skillXp = xp(pri = 1200L, wiz = 1100L),
            hiddenSkillXp = mapOf(HiddenSkill.IDENTIFY to 900L, HiddenSkill.WATER to 700L),
            backpack = listOf(
                Item("flask_empty_m1", "Empty Flask", ItemCategory.FLASK, 0.2f),
                Item("flask_empty_m2", "Empty Flask", ItemCategory.FLASK, 0.2f),
                Item("pot_maren", "Alchemist Tonic", ItemCategory.POTION, 0.5f, manaRestore = 25)
            )
        ),
        Champion(
            id = "echo_corvus", name = "Corvus", title = "Iron Mask Monk",
            hp = 74, maxHp = 74, stamina = 92, maxStamina = 92, mana = 24, maxMana = 24,
            strength = 48, dexterity = 56, wisdom = 48, vitality = 50, antiMagic = 50, antiFire = 48, luck = 46,
            skillXp = xp(nin = 1400L, pri = 900L),
            hiddenSkillXp = mapOf(HiddenSkill.FIGHT to 900L, HiddenSkill.INFLUENCE to 600L)
        ),
        Champion(
            id = "echo_elara", name = "Elara", title = "Moon Sentinel",
            hp = 76, maxHp = 76, stamina = 78, maxStamina = 78, mana = 32, maxMana = 32,
            strength = 46, dexterity = 52, wisdom = 50, vitality = 48, antiMagic = 54, antiFire = 44, luck = 50,
            skillXp = xp(ftr = 1000L, wiz = 1000L),
            hiddenSkillXp = mapOf(HiddenSkill.THRUST to 700L, HiddenSkill.AIR to 700L),
            rightHand = Item("wpn_moon_blade", "Silver Runeblade", ItemCategory.WEAPON, 2.2f, attackPower = 14, preferredSlot = EquipmentSlot.RIGHT_HAND)
        ),
        Champion(
            id = "echo_thane", name = "Thane", title = "Bronze Runeguard",
            hp = 92, maxHp = 92, stamina = 76, maxStamina = 76, mana = 18, maxMana = 18,
            strength = 54, dexterity = 40, wisdom = 42, vitality = 58, antiMagic = 48, antiFire = 52, luck = 42,
            skillXp = xp(ftr = 1400L, pri = 600L),
            hiddenSkillXp = mapOf(HiddenSkill.PARRY to 900L, HiddenSkill.DEFEND to 700L),
            torsoArmor = Item("arm_bronze_plate", "Runed Cuirass", ItemCategory.ARMOR, 4.6f, defensePower = 10, preferredSlot = EquipmentSlot.TORSO)
        ),
        Champion(
            id = "echo_zara", name = "Zara", title = "Dune Duelist",
            hp = 72, maxHp = 72, stamina = 86, maxStamina = 86, mana = 16, maxMana = 16,
            strength = 48, dexterity = 58, wisdom = 42, vitality = 46, antiMagic = 42, antiFire = 54, luck = 48,
            skillXp = xp(ftr = 1100L, nin = 1100L),
            hiddenSkillXp = mapOf(HiddenSkill.SWING to 800L, HiddenSkill.PARRY to 700L),
            rightHand = Item("wpn_scimitar", "Curved Scimitar", ItemCategory.WEAPON, 2.0f, attackPower = 13, preferredSlot = EquipmentSlot.RIGHT_HAND)
        ),
        Champion(
            id = "echo_ronan", name = "Ronan", title = "Crypt Lancer",
            hp = 80, maxHp = 80, stamina = 82, maxStamina = 82, mana = 12, maxMana = 12,
            strength = 50, dexterity = 50, wisdom = 38, vitality = 50, antiMagic = 40, antiFire = 42, luck = 46,
            skillXp = xp(ftr = 1200L, nin = 700L),
            hiddenSkillXp = mapOf(HiddenSkill.THRUST to 900L, HiddenSkill.THROW to 600L),
            rightHand = Item("wpn_spear", "Iron Spear", ItemCategory.WEAPON, 2.3f, attackPower = 13, preferredSlot = EquipmentSlot.RIGHT_HAND)
        ),
        Champion(
            id = "echo_seraphina", name = "Seraphina", title = "Golden Oracle",
            hp = 60, maxHp = 60, stamina = 68, maxStamina = 68, mana = 50, maxMana = 50,
            strength = 34, dexterity = 42, wisdom = 60, vitality = 48, antiMagic = 58, antiFire = 50, luck = 52,
            skillXp = xp(pri = 1900L, wiz = 800L),
            hiddenSkillXp = mapOf(HiddenSkill.HEAL to 1000L, HiddenSkill.INFLUENCE to 900L),
            rightHand = Item("wpn_oracle_wand", "Golden Sceptre", ItemCategory.WEAPON, 1.2f, attackPower = 8, preferredSlot = EquipmentSlot.RIGHT_HAND)
        ),
        Champion(
            id = "echo_vex", name = "Vex", title = "Lockpick Trickster",
            hp = 64, maxHp = 64, stamina = 86, maxStamina = 86, mana = 20, maxMana = 20,
            strength = 42, dexterity = 60, wisdom = 44, vitality = 42, antiMagic = 42, antiFire = 42, luck = 62,
            skillXp = xp(nin = 1600L),
            hiddenSkillXp = mapOf(HiddenSkill.STEAL to 1000L, HiddenSkill.THROW to 700L),
            rightHand = Item("wpn_vex_dirk", "Trickster Dagger", ItemCategory.WEAPON, 0.8f, attackPower = 11, preferredSlot = EquipmentSlot.RIGHT_HAND),
            backpack = listOf(Item("relic_lucky_charm", "Rabbit's Foot", ItemCategory.MISC, 0.1f, luckBonus = 10))
        ),
        Champion(
            id = "echo_malakor", name = "Malakor", title = "Void Warlock",
            hp = 56, maxHp = 56, stamina = 62, maxStamina = 62, mana = 56, maxMana = 56,
            strength = 36, dexterity = 42, wisdom = 60, vitality = 38, antiMagic = 62, antiFire = 54, luck = 36,
            skillXp = xp(wiz = 2000L),
            hiddenSkillXp = mapOf(HiddenSkill.AIR to 1000L, HiddenSkill.EARTH to 900L),
            rightHand = Item("wpn_void_blade", "Obsidian Runeblade", ItemCategory.WEAPON, 2.0f, attackPower = 13, preferredSlot = EquipmentSlot.RIGHT_HAND)
        )
    )

    fun byId(id: String): Champion? = ALL_CHAMPIONS.firstOrNull { it.id == id }

    /**
     * Classic Dungeon Master Reincarnation:
     * Wipes all starting skill ranks back to 0 in exchange for higher base statistics,
     * allowing stronger long-term stat scaling as skills level up from scratch.
     */
    fun applyReincarnation(champion: Champion): Champion = champion.copy(
        maxHp = champion.maxHp + 10,
        hp = champion.maxHp + 10,
        maxStamina = champion.maxStamina + 8,
        stamina = champion.maxStamina + 8,
        strength = (champion.strength + 4).coerceAtMost(99),
        dexterity = (champion.dexterity + 4).coerceAtMost(99),
        wisdom = (champion.wisdom + 4).coerceAtMost(99),
        vitality = (champion.vitality + 4).coerceAtMost(99),
        antiMagic = (champion.antiMagic + 4).coerceAtMost(99),
        antiFire = (champion.antiFire + 4).coerceAtMost(99),
        reincarnated = true,
        skillXp = mapOf(
            SkillClass.FIGHTER to 0L,
            SkillClass.NINJA to 0L,
            SkillClass.PRIEST to 0L,
            SkillClass.WIZARD to 0L
        ),
        hiddenSkillXp = emptyMap()
    )
}
