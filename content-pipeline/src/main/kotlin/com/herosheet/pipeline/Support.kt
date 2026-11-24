package com.herosheet.pipeline

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import java.io.File
import java.util.TreeMap

const val PACK_ID = "srd-2024"

fun id(key: String) = "$PACK_ID:$key"

/** Collects the numbers and notes that end up in `content-pipeline/report.md`. */
class Report {
    val counts = TreeMap<String, Int>()
    private val notes = TreeMap<String, MutableList<String>>()

    fun count(what: String, n: Int = 1) {
        counts[what] = (counts[what] ?: 0) + n
    }

    /** A problem or a gap; [category] groups the lines in the report. */
    fun note(category: String, text: String) {
        notes.getOrPut(category) { mutableListOf() } += text
    }

    fun notes(): Map<String, List<String>> = notes
}

/** The 5e-database JSON files of one edition directory. */
class SourceData(
    private val dir: File,
) {
    private val parser = Json { ignoreUnknownKeys = true }

    fun array(name: String): List<JsonObject> {
        val file = File(dir, "5e-SRD-$name.json")
        require(file.exists()) { "Missing source file: $file" }
        return (parser.parseToJsonElement(file.readText(Charsets.UTF_8)) as JsonArray).map { it as JsonObject }
    }
}

fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull

fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull

fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

fun JsonObject.arr(key: String): List<JsonObject> =
    (this[key] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()

fun JsonObject.idx(key: String): String? = obj(key)?.str("index")

fun JsonElement?.double(): Double? = (this as? JsonPrimitive)?.doubleOrNull

/**
 * Cleans text taken from the SRD PDF: fixes UTF-8 mis-decoded as Windows-1252, drops the indentation that follows
 * line breaks, and re-joins words broken across lines ("ex- pended"). A broken word is only re-joined when the joined
 * form occurs elsewhere in the corpus unbroken, so legitimate hyphenation such as "two- handed" is never guessed.
 */
class TextCleaner(
    corpus: Sequence<String>,
    private val report: Report,
) {
    private val vocabulary: Set<String> =
        buildSet {
            for (text in corpus) {
                for (m in WORD.findAll(BROKEN.replace(text, " "))) add(m.value.lowercase())
            }
        }

    fun clean(raw: String): String {
        var text = raw
        if ("â€" in text) {
            text = fixMojibake(text)
            report.count("text: mojibake repaired")
        }
        for ((broken, fixed) in MANUAL) text = text.replace(broken, fixed)
        text = text.replace("\r\n", "\n").replace(Regex("\n[ \t]+"), "\n").trim()
        text =
            BROKEN.replace(text) { m ->
                val joined = m.groupValues[1] + m.groupValues[2]
                if (joined.lowercase() in vocabulary) {
                    report.count("text: broken words re-joined")
                    joined
                } else {
                    report.note("Unrepaired broken words", "\"${m.value}\"")
                    m.value
                }
            }
        return text
    }

    private fun fixMojibake(text: String): String {
        val fixed = String(text.toByteArray(charset("windows-1252")), Charsets.UTF_8)
        return if ('�' in fixed) text else fixed
    }

    private companion object {
        /** Line-break artifacts of the source that the vocabulary rule cannot decide. */
        val MANUAL =
            mapOf(
                "dis- rupt" to "disrupt",
                "tradi- tions" to "traditions",
                "Great- axes" to "Greataxes",
                "time- the" to "time—the",
            )
        val BROKEN = Regex("([A-Za-z]+)- ([a-z]+)")
        val WORD = Regex("[A-Za-z]{3,}")
    }
}

fun slug(text: String): String =
    text
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')

/** Reads every string in the file; used to build the text-cleaning vocabulary. */
fun File.allStrings(): Sequence<String> {
    val root = Json.parseToJsonElement(readText(Charsets.UTF_8))
    return sequence { yieldAll(strings(root)) }
}

private fun strings(e: JsonElement): Sequence<String> =
    when (e) {
        is JsonPrimitive -> if (e.isString) sequenceOf(e.content) else emptySequence()
        is JsonArray -> e.asSequence().flatMap(::strings)
        is JsonObject -> e.values.asSequence().flatMap(::strings)
    }
