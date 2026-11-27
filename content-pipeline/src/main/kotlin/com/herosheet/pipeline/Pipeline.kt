package com.herosheet.pipeline

import com.herosheet.domain.engine.ContentLoader
import com.herosheet.domain.engine.HeroSheetJson
import com.herosheet.domain.engine.PackFiles
import com.herosheet.domain.model.ContentPack
import com.herosheet.domain.model.Entity
import com.herosheet.domain.model.ReferenceDef
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.model.Source
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

const val SRD_VERSION = "5.2.1"
const val ATTRIBUTION =
    "This work includes material from the System Reference Document 5.2.1 (\"SRD 5.2.1\") by Wizards of the Coast " +
        "LLC, available at https://www.dndbeyond.com/srd. The SRD 5.2.1 is licensed under the Creative Commons " +
        "Attribution 4.0 International License, available at https://creativecommons.org/licenses/by/4.0/legalcode."

/** Hand-written patches that give features their mechanics (ADR-032). Kept, listed and hashed, never generated. */
private const val MECHANICS_FILE = "mechanics.json"

private val prettyJson = Json(HeroSheetJson) { prettyPrint = true }

class Pipeline(
    private val sourceDir: File,
    private val outDir: File,
) {
    val report = Report()

    fun run(): ContentPack {
        val src = SourceData(sourceDir)
        val corpus =
            sourceDir
                .listFiles { f ->
                    f.name.startsWith("5e-SRD-") && f.name != "5e-SRD-Monsters.json"
                }.orEmpty()
        val text = TextCleaner(corpus.asSequence().flatMap { it.allStrings() }, report)
        val proficiencies = ProficiencyMapper(report)
        val equipmentOptions = EquipmentOptions(report)

        val (spells, spellLists) = SpellConverter(text, report).convert(src.array("Spells"))
        val (items, categories) =
            ItemConverter(
                text,
                report,
            ).convert(src.array("Equipment"), src.array("Equipment-Categories"))
        val (classes, subclasses) =
            ClassConverter(text, report, proficiencies, equipmentOptions).convert(
                src.array("Classes"),
                src.array("Subclasses"),
                src.array("Features"),
                src.array("Levels"),
                spellLists.map { it.id }.toSet(),
            )
        val species =
            SpeciesConverter(
                text,
                report,
                proficiencies,
            ).convert(src.array("Species"), src.array("Subspecies"), src.array("Traits"))
        val backgrounds =
            BackgroundConverter(
                text,
                report,
                proficiencies,
                equipmentOptions,
            ).convert(src.array("Backgrounds"))
        val feats = FeatConverter(text, report).convert(src.array("Feats"))

        val files = LinkedHashMap<String, String>()
        classes.forEach { files["classes/${it.id.substringAfter(':')}.json"] = encode(listOf(it)) }
        files["subclasses.json"] = encode(subclasses)
        files["species.json"] = encode(species)
        files["backgrounds.json"] = encode(backgrounds)
        files["feats.json"] = encode(feats)
        files["spells.json"] = encode(spells)
        files["spell-lists.json"] = encode(spellLists)
        files["items.json"] = encode(items)
        val conditions =
            src.array("Conditions").map {
                ReferenceDef(
                    id = "$PACK_ID:condition/${it.str("index")!!}",
                    name = it.str("name")!!,
                    ruleset = Ruleset.RULES_2024,
                    source = Source(PACK_ID),
                    description = text.clean(it.str("description").orEmpty()),
                    kind = "condition",
                )
            }
        files["references.json"] = encode(categories + conditions)
        val mechanics = File(outDir, MECHANICS_FILE)
        if (mechanics.isFile) {
            files[MECHANICS_FILE] = mechanics.readText().trimEnd('\n')
        } else {
            report.note(
                "Missing hand-written files",
                "$MECHANICS_FILE not found in the output directory: no feature mechanics",
            )
        }

        val digest = MessageDigest.getInstance("SHA-256")
        files.toSortedMap().forEach { (path, body) ->
            digest.update(path.toByteArray())
            digest.update(body.toByteArray())
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it) }.take(8)
        val pack =
            ContentPack(
                id = PACK_ID,
                name = "System Reference Document 5.2.1",
                version = "$SRD_VERSION+$hash",
                ruleset = "5e-2024",
                license = "CC-BY-4.0",
                attribution = ATTRIBUTION,
                private = false,
                files = files.keys.toList(),
            )

        // Translations (i18n/, ADR-030) and mechanics (ADR-032) are written by hand, not generated: keep them.
        outDir
            .listFiles()
            .orEmpty()
            .filter { it.name != "i18n" && it.name != MECHANICS_FILE }
            .forEach { it.deleteRecursively() }
        files.forEach { (path, body) ->
            File(outDir, path).apply { parentFile.mkdirs() }.writeText(body + "\n")
        }
        File(outDir, "pack.json").writeText(prettyJson.encodeToString(ContentPack.serializer(), pack) + "\n")
        validate(pack, files)
        return pack
    }

    /** Loads the result exactly as the app will, and checks that every `srd-2024:` reference points at something. */
    private fun validate(pack: ContentPack, files: Map<String, String>) {
        val index = ContentLoader.load(listOf(PackFiles(pack, files)))
        index.problems.forEach { report.note("Loader problems", it) }
        val known = index.entities.keys
        val refPattern = Regex("\"($PACK_ID:[^\"]+)\"")
        val unresolved = sortedSetOf<String>()
        for ((path, body) in files) {
            for (m in refPattern.findAll(body)) {
                val ref = m.groupValues[1]
                if (ref !in known && !isFeatureId(ref, index.entities.values)) unresolved += "$path -> $ref"
            }
        }
        unresolved.forEach { report.note("Unresolved references", it) }
        report.count("entities (total)", index.entities.size)
    }

    private fun isFeatureId(ref: String, entities: Collection<Entity>): Boolean = featureIds(entities).contains(ref)

    private var cachedFeatureIds: Set<String>? = null

    private fun featureIds(entities: Collection<Entity>): Set<String> =
        cachedFeatureIds ?: buildSet {
            for (e in entities) {
                when (e) {
                    is com.herosheet.domain.model.ClassDef -> e.features.forEach { add(it.id) }
                    is com.herosheet.domain.model.SubclassDef -> e.features.forEach { add(it.id) }
                    is com.herosheet.domain.model.SpeciesDef -> {
                        e.features.forEach { add(it.id) }
                        e.variants.forEach { add(it.id) }
                    }
                    else -> Unit
                }
            }
        }.also { cachedFeatureIds = it }

    private fun encode(entities: List<Entity>): String =
        prettyJson.encodeToString(ListSerializer(Entity.serializer()), entities)
}
