package com.herosheet.domain.engine

import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityMethod
import com.herosheet.domain.model.AbilityScoresBuild
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.CharacterBuild
import com.herosheet.domain.model.CharacterState
import com.herosheet.domain.model.ClassLevel
import com.herosheet.domain.model.ContentPack
import com.herosheet.domain.model.FeatSelection
import com.herosheet.domain.model.ManualOverride
import com.herosheet.domain.model.Ruleset

/** Small synthetic content set for engine tests (no book text, only mechanics). */
object TestContent {
    const val HEADER = """"ruleset":"5e-2024","source":{"pack":"t"}"""

    val fighter =
        """
        {"id":"t:fighter","type":"class","name":"Fighter",$HEADER,"hitDie":10,
         "startingGrants":[
           {"type":"proficiency","kind":"save","ids":["ref:save/str","ref:save/con"]},
           {"type":"choice","id":"skills","prompt":"Pick 2 skills","choose":2,
            "from":{"options":["ref:skill/athletics","ref:skill/perception","ref:skill/stealth"]},
            "grant":{"type":"proficiency","kind":"skill"}}],
         "multiclass":{"grants":[{"type":"proficiency","kind":"armor","ids":["ref:armor/light"]}]},
         "features":[
           {"id":"t:fighter/second-wind","name":"Second Wind","level":1,"grants":[
             {"type":"resource","id":"second-wind","name":"Second Wind","max":"2","recharge":"short_rest"}]},
           {"id":"t:fighter/action-surge","name":"Action Surge","level":2,"grants":[
             {"type":"resource","id":"action-surge","name":"Action Surge","max":"1","recharge":"short_rest"},
             {"type":"action","name":"Action Surge","actionType":"free","description":"x",
              "uses":{"max":"1","recharge":"short_rest","resourceId":"action-surge"}}]},
           {"id":"t:fighter/capstone","name":"Capstone","level":20,"grants":[
             {"type":"modifier","target":"attack","value":"1"}]}]}
        """.trimIndent()

    val wizard =
        """
        {"id":"t:wizard","type":"class","name":"Wizard",$HEADER,"hitDie":6,
         "spellcasting":{"ability":"int","progression":"full","spellList":"t:list/wizard",
           "cantripsKnown":[3,3,3,4],"spellsPrepared":"int_mod + class_level"},
         "features":[]}
        """.trimIndent()

    val paladin =
        """
        {"id":"t:paladin","type":"class","name":"Paladin",$HEADER,"hitDie":10,
         "startingGrants":[{"type":"proficiency","kind":"save","ids":["ref:save/wis","ref:save/cha"]}],
         "multiclass":{"grants":[{"type":"proficiency","kind":"weapon","ids":["ref:weapon/martial"]}]},
         "spellcasting":{"ability":"cha","progression":"half","spellsPrepared":[2,3,4,5,6]},
         "columns":{"cd":[null,null,2,2,2]},
         "features":[
           {"id":"t:paladin/loh","name":"Lay On Hands","level":1,"grants":[
             {"type":"resource","id":"loh","name":"LoH","max":"5 * class_level","recharge":"long_rest"}]},
           {"id":"t:paladin/aura","name":"Aura","level":2,"grants":[
             {"type":"modifier","target":"save:wis","value":"max(1, cha_mod)","when":"aura"},
             {"type":"modifier","target":"save:dex","value":"1","when":"while raging"}]},
           {"id":"t:paladin/aura-plus","name":"Aura Plus","level":3,"replaces":"t:paladin/aura",
            "description":"better"},
           {"id":"t:paladin/cd","name":"CD","level":3,"grants":[
             {"type":"resource","id":"cd","name":"CD","max":"col:cd","recharge":"long_rest"}]}]}
        """.trimIndent()

    val warlock =
        """
        {"id":"t:warlock","type":"class","name":"Warlock",$HEADER,"hitDie":8,
         "spellcasting":{"ability":"cha","progression":"pact"},
         "columns":{"pact_slots":[1,2,2,2],"pact_slot_level":[1,1,2,2]},"features":[]}
        """.trimIndent()

    val brokenWarlock =
        """
        {"id":"t:warlock2","type":"class","name":"W2",$HEADER,"hitDie":8,
         "spellcasting":{"ability":"cha","progression":"pact"},"features":[]}
        """.trimIndent()

    val subclass =
        """
        {"id":"t:champion","type":"subclass","name":"Champion",$HEADER,"classId":"t:fighter","tags":["fighter"],
         "features":[{"id":"t:champion/crit","name":"Crit","level":3,"grants":[
           {"type":"spell","ids":["t:spark"],"alwaysPrepared":true},
           {"type":"action","name":"Crit","actionType":"reaction"}]}]}
        """.trimIndent()

    /** A third-caster subclass (like Eldritch Knight) with maneuver-like variants picked by a feature choice. */
    val knight =
        """
        {"id":"t:knight","type":"subclass","name":"Knight",$HEADER,"classId":"t:fighter","tags":["fighter"],
         "spellcasting":{"ability":"int","progression":"third","spellList":"t:list/wizard",
           "cantripsKnown":[0,0,2,2,2,2,2,2,2,3],"spellsPrepared":[0,0,3,4,4,4,5]},
         "features":[{"id":"t:knight/maneuvers","name":"Maneuvers","level":3,"grants":[
           {"type":"choice","id":"pick","prompt":"Pick 2 maneuvers","choose":2,
            "from":{"options":["t:knight/m-trip","t:knight/m-parry","t:knight/m-rally"]},"grant":{"type":"feature"}}]}],
         "variants":[
           {"id":"t:knight/m-trip","name":"Trip Attack","grants":[
             {"type":"resource","id":"trip","name":"Trip","max":"class_level","recharge":"short_rest"}]},
           {"id":"t:knight/m-parry","name":"Parry","grants":[{"type":"action","name":"Parry","actionType":"reaction"}]},
           {"id":"t:knight/m-rally","name":"Rally","grants":[]}]}
        """.trimIndent()

    val dwarf =
        """
        {"id":"t:dwarf","type":"species","name":"Dwarf",$HEADER,"speed":25,"features":[
          {"id":"t:dwarf/dv","name":"Darkvision","grants":[{"type":"sense","sense":"darkvision","range":60}]},
          {"id":"t:dwarf/dv2","name":"Darkvision+","grants":[{"type":"sense","sense":"darkvision","range":30}]},
          {"id":"t:dwarf/res","name":"Res","grants":[{"type":"resistance","damageTypes":["ref:damage/poison"]}]},
          {"id":"t:dwarf/swim","name":"Swim","grants":[{"type":"speed","mode":"swim","value":"15 + prof"}]},
          {"id":"t:dwarf/lore","name":"Lore","grants":[
            {"type":"proficiency","kind":"skill","ids":["ref:skill/history"],"expertise":true}]},
          {"id":"t:dwarf/asi","name":"Stout","grants":[
            {"type":"ability_score","bonus":{"con":2,"str":1},"max":14}]}]}
        """.trimIndent()

    /** Small or Medium, chosen when the species is picked (like the 2024 Human and Tiefling). */
    val folk =
        """
        {"id":"t:folk","type":"species","name":"Folk",$HEADER,"size":["small","medium"],"speed":30,"features":[]}
        """.trimIndent()

    val noble =
        """
        {"id":"t:noble","type":"background","name":"Noble",$HEADER,"grants":[
          {"type":"choice","id":"asi","prompt":"ASI","choose":3,
           "from":{"options":["ref:ability/str","ref:ability/dex","ref:ability/cha"]},
           "grant":{"type":"ability_score","amount":1}},
          {"type":"feat","id":"t:polyglot"},
          {"type":"proficiency","kind":"skill","ids":["ref:skill/persuasion"]}]}
        """.trimIndent()

    val lucky =
        """
        {"id":"t:lucky","type":"feat","name":"Lucky",$HEADER,"category":"origin","grants":[
          {"type":"choice","id":"cantrip","prompt":"Pick a cantrip","choose":1,
           "from":{"filter":{"type":"spell","spellList":"t:list/wizard","level":0}},
           "grant":{"type":"spell"}},
          {"type":"choice","id":"always","prompt":"Pick a spell","choose":1,
           "from":{"filter":{"type":"spell","maxLevel":1}},"grant":{"type":"spell","alwaysPrepared":true}},
          {"type":"choice","id":"tool","prompt":"Pick tool","choose":1,
           "from":{"options":["ref:tool/a","ref:tool/b"]},
           "grant":{"type":"proficiency","kind":"tool","expertise":true}},
          {"type":"choice","id":"style","prompt":"Style","choose":1,
           "from":{"filter":{"type":"feat","category":"fighting_style"}},"grant":{"type":"feat"}},
          {"type":"choice","id":"sub","prompt":"Sub","choose":1,"from":{},"grant":{"type":"subclass"}},
          {"type":"choice","id":"feature","prompt":"Feature","choose":1,"from":{"options":["t:f1"]},"grant":{"type":"feature"}},
          {"type":"choice","id":"item","prompt":"Item","choose":1,
           "from":{"filter":{"type":"item","category":"weapon","tags":["martial"]}},"grant":{"type":"item"}}]}
        """.trimIndent()

    val polyglot = """{"id":"t:polyglot","type":"feat","name":"Polyglot",$HEADER,"category":"origin",
        "grants":[{"type":"proficiency","kind":"language","ids":["ref:language/cant"]}]}"""

    val style = """{"id":"t:defense","type":"feat","name":"Defense",$HEADER,"category":"fighting_style",
        "grants":[{"type":"modifier","target":"ac","value":"1"}]}"""

    val spells =
        listOf(
            """{"id":"t:spark","type":"spell","name":"Spark",$HEADER,"level":0,"school":"evocation"}""",
            """{"id":"t:bolt","type":"spell","name":"Bolt",$HEADER,"level":1,"school":"evocation"}""",
            """{"id":"t:nova","type":"spell","name":"Nova",$HEADER,"level":3,"school":"evocation"}""",
            """{"id":"t:list/wizard","type":"spell_list","name":"Wizard",$HEADER,"spells":["t:spark","t:bolt"]}""",
        )

    val items =
        listOf(
            """{"id":"t:chain","type":"item","name":"Chain Mail",$HEADER,"category":"armor","armor":{"kind":"heavy","baseAc":16,"dexCap":0}}""",
            """{"id":"t:scale","type":"item","name":"Scale",$HEADER,"category":"armor","armor":{"kind":"medium","baseAc":14,"dexCap":2}}""",
            """{"id":"t:leather","type":"item","name":"Leather",$HEADER,"category":"armor","armor":{"kind":"light","baseAc":11}}""",
            """{"id":"t:shield","type":"item","name":"Shield",$HEADER,"category":"shield"}""",
            """{"id":"t:shield2","type":"item","name":"Tower",$HEADER,"category":"shield","armor":{"baseAc":3}}""",
            """{"id":"t:sword","type":"item","name":"Sword",$HEADER,"category":"weapon","tags":["martial"],
            "weapon":{"kind":"martial","range":"melee","properties":[]}}""",
            """{"id":"t:club","type":"item","name":"Club",$HEADER,"category":"weapon","weapon":{"kind":"simple","range":"melee"}}""",
            """{"id":"t:ref","type":"reference","name":"Ref",$HEADER,"kind":"skill","ability":"str"}""",
        )

    val all: List<String> =
        listOf(
            fighter,
            wizard,
            paladin,
            warlock,
            brokenWarlock,
            subclass,
            knight,
            dwarf,
            folk,
            noble,
            lucky,
            polyglot,
            style,
        ) +
            spells +
            items

    fun index(extra: List<String> = emptyList(), patches: List<String> = emptyList()): ContentIndex {
        val files =
            (all + extra).mapIndexed { i, s -> "f$i.json" to s }.toMap() +
                if (patches.isEmpty()) {
                    emptyMap()
                } else {
                    mapOf(
                        "patches.json" to patches.joinToString(prefix = "[", postfix = "]"),
                    )
                }
        val pack = ContentPack("t", "Test", "1", "5e-2024", "private", files = files.keys.toList())
        return ContentLoader.load(listOf(PackFiles(pack, files))).also {
            check(it.problems.isEmpty()) { it.problems.toString() }
        }
    }

    fun character(
        classes: List<ClassLevel>,
        species: String = "t:dwarf",
        background: String = "t:noble",
        scores: Map<Ability, Int> = Ability.entries.associateWith { 10 },
        choices: Map<String, List<String>> = emptyMap(),
        feats: List<FeatSelection> = emptyList(),
        state: CharacterState = CharacterState(),
        overrides: List<ManualOverride> = emptyList(),
        ruleset: Ruleset = Ruleset.RULES_2024,
    ) = Character(
        id = "c1",
        name = "Test",
        ruleset = ruleset,
        packs = listOf("t"),
        build =
            CharacterBuild(
                abilityScores = AbilityScoresBuild(AbilityMethod.MANUAL, scores),
                speciesId = species,
                backgroundId = background,
                classes = classes,
                choices = choices,
                feats = feats,
            ),
        state = state,
        overrides = overrides,
    )
}
