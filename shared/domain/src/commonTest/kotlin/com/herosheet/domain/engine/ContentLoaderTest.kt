package com.herosheet.domain.engine

import com.herosheet.domain.model.ContentPack
import com.herosheet.domain.model.SpellListDef
import com.herosheet.domain.model.SubclassDef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContentLoaderTest {
    private fun pack(id: String, vararg files: Pair<String, String>) =
        PackFiles(
            ContentPack(
                id = id,
                name = id,
                version = "1",
                ruleset = "5e-2024",
                license = "CC-BY-4.0",
                files =
                    files.map {
                        it.first
                    },
            ),
            files.toMap(),
        )

    private val list =
        """{"id":"a:list","type":"spell_list","name":"L","ruleset":"5e-2024","spells":["a:x","a:y"],""" +
            """"i18n":{"ru":{"name":"Х"}}}"""

    private fun patch(op: String, value: String?, path: String = "spells", target: String = "a:list") =
        """{"type":"patch","target":"$target","op":"$op","path":"$path"${value?.let { ""","value":$it""" } ?: ""}}"""

    private fun load(patchJson: String): ContentIndex =
        ContentLoader.load(listOf(pack("a", "l.json" to list), pack("b", "p.json" to "[$patchJson]")))

    @Test
    fun loadsEntitiesIgnoringUnknownKeys() {
        val idx = ContentLoader.load(listOf(pack("a", "l.json" to list)))
        assertEquals(emptyList(), idx.problems)
        assertEquals(listOf("a:x", "a:y"), idx.find<SpellListDef>("a:list")?.spells)
        assertEquals(1, idx.all<SpellListDef>().size)
        assertNull(idx["nope"])
    }

    @Test
    fun appendReplaceRemovePatches() {
        assertEquals(
            listOf("a:x", "a:y", "b:z"),
            load(patch("append", """["b:z"]""")).find<SpellListDef>("a:list")?.spells,
        )
        assertEquals(listOf("a:x", "a:y", "b:z"), load(patch("append", "\"b:z\"")).find<SpellListDef>("a:list")?.spells)
        assertEquals(listOf("only"), load(patch("replace", """["only"]""")).find<SpellListDef>("a:list")?.spells)
        assertEquals(listOf("a:y"), load(patch("remove", "\"a:x\"")).find<SpellListDef>("a:list")?.spells)
        assertEquals(listOf("a:x"), load(patch("remove", """["a:y"]""")).find<SpellListDef>("a:list")?.spells)
        assertEquals(emptyList(), load(patch("remove", null)).find<SpellListDef>("a:list")?.spells)
    }

    @Test
    fun nestedPathPatchCreatesObjects() {
        val sub =
            """{"id":"a:s","type":"subclass","name":"S","ruleset":"5e-2024","classId":"a:c",""" +
                """"source":{"pack":"a"}}"""
        val p = patch("replace", "\"Book\"", path = "source.book", target = "a:s")
        val idx = ContentLoader.load(listOf(pack("a", "s.json" to sub, "p.json" to "[$p]")))
        assertEquals(emptyList(), idx.problems)
        assertEquals("Book", idx.find<SubclassDef>("a:s")?.source?.book)
        assertEquals("a", idx.find<SubclassDef>("a:s")?.source?.pack)
    }

    @Test
    fun reportsProblemsInsteadOfThrowing() {
        val idx =
            ContentLoader.load(
                listOf(
                    PackFiles(
                        ContentPack(
                            "a",
                            "a",
                            "1",
                            "5e-2024",
                            "x",
                            files = listOf("missing.json", "bad.json", "dup.json", "odd.json", "ok.json"),
                        ),
                        mapOf(
                            "bad.json" to "{not json",
                            "dup.json" to "[$list,$list]",
                            "odd.json" to
                                """[1, {"type":"spell_list","name":"no id"}, {"id":"a:q","type":"weird","name":"x"}, {"type":"patch","op":"explode"}]""",
                            "ok.json" to patch("append", null),
                        ),
                    ),
                ),
            )
        val text = idx.problems.joinToString("\n")
        assertTrue("file listed in pack.json not found: missing.json" in text, text)
        assertTrue("invalid JSON" in text, text)
        assertTrue("duplicate ID: a:list" in text, text)
        assertTrue("expected an object" in text, text)
        assertTrue("entity without id" in text, text)
        assertTrue("invalid entity a:q" in text, text)
        assertTrue("invalid patch" in text, text)
        assertNotNull(idx["a:list"])
    }

    @Test
    fun badPatchesAreReported() {
        assertTrue(load(patch("append", "[1]", target = "a:nope")).problems.single().contains("patch target not found"))
        assertTrue(load(patch("append", null)).problems.single().contains("failed"))
        assertTrue(load(patch("replace", null)).problems.single().contains("failed"))
        assertTrue(load(patch("replace", "1", path = "")).problems.single().contains("failed"))
    }
}
