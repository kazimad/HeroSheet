package com.herosheet.presentation.sheet

import com.herosheet.domain.engine.ChoiceOptions
import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.SubclassDef

/**
 * "Paladin 3 · Oath of Devotion" (multiclass: "Paladin 3 · Oath of Devotion / Wizard 1").
 * The subclass is `ClassLevel.subclassId`, or the pick of the class's `subclass` choice (`<classId>/subclass#subclass`),
 * the same two sources the engine reads.
 */
fun classLine(character: Character, index: ContentIndex): String =
    character.build.classes.joinToString(" / ") { cl ->
        val className = index.find<ClassDef>(cl.classId)?.name ?: ChoiceOptions.displayName(cl.classId)
        val subId = cl.subclassId ?: character.build.choices["${cl.classId}/subclass#subclass"]?.firstOrNull()
        val sub = subId?.let { index.find<SubclassDef>(it)?.name }
        if (sub != null) "$className ${cl.level} · $sub" else "$className ${cl.level}"
    }
