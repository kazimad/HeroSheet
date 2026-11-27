package com.herosheet.presentation.i18n

import com.herosheet.core.AppError
import com.herosheet.domain.model.Ability
import com.herosheet.domain.settings.AppLanguage
import com.herosheet.domain.usecase.AbilityScoreProblem
import com.herosheet.domain.usecase.ErrorCodes
import com.herosheet.presentation.sheet.ALL_CONDITIONS
import com.herosheet.presentation.sheet.CustomEffect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertSame

class StringsTest {
    @Test
    fun actionsDiceComponentsAndRequirements() {
        assertEquals("Без действия", RuStrings.actionType("free"))
        assertEquals("Free", EnStrings.actionType("free"))
        assertEquals("2к6 + 3", RuStrings.dice("2d6 + 3"))
        assertEquals("2d6 + 3", EnStrings.dice("2d6 + 3"))
        assertEquals("В, С, М (жемчужина)", RuStrings.components(true, true, "жемчужина"))
        assertEquals("лазание", RuStrings.movementOrSense("climb"))
        assertEquals("Воинское дальнобойное оружие", RuStrings.proficiencyTerm("weapon", "martial-ranged"))
        val error =
            AppError(
                "x",
                code = ErrorCodes.MULTICLASS_REQUIREMENTS,
                args = listOf("Волшебник|int|13", "Паладин|str|13|cha|13"),
            )
        assertEquals(
            "Требования для мультикласса: Волшебник: ИНТ 13; Паладин: СИЛ 13, ХАР 13",
            RuStrings.error(error.code!!, error.args),
        )
    }

    @Test
    fun languageFromLocaleTag() {
        assertSame(RuStrings, stringsForTag("ru-RU"))
        assertSame(RuStrings, stringsForTag("ru_UA"))
        assertSame(EnStrings, stringsForTag("en-GB"))
        assertSame(EnStrings, stringsForTag("de"))
        assertSame(EnStrings, stringsForTag(null))
        assertEquals(AppLanguage.RUSSIAN, AppLanguage.fromTag("RU"))
    }

    @Test
    fun russianPlurals() {
        assertEquals("1 минута", RuStrings.castingTime(1, "minute"))
        assertEquals("3 минуты", RuStrings.castingTime(3, "minute"))
        assertEquals("11 минут", RuStrings.castingTime(11, "minute"))
        assertEquals("21 минута", RuStrings.castingTime(21, "minute"))
        assertEquals("24 часа", RuStrings.duration(24, "hour", "timed"))
    }

    @Test
    fun everyGameTermIsTranslated() {
        Ability.entries.forEach { assertNotEquals(EnStrings.ability(it), RuStrings.ability(it)) }
        ALL_CONDITIONS.forEach { assertNotEquals(it, RuStrings.condition(it), it) }
        CustomEffect.entries.forEach { assertNotEquals(EnStrings.customEffect(it), RuStrings.customEffect(it), it.key) }
        CustomEffect.entries.mapNotNull { it.skillSlug }.forEach { assertNotEquals(null, RuStrings.skill(it), it) }
    }

    @Test
    fun domainErrorsAreTranslatedByCode() {
        val error = AppError("You can prepare at most 5 spells.", code = ErrorCodes.PREPARED_MAX, args = listOf("5"))
        assertEquals("You can prepare at most 5 spells.", error.toUiText().resolve(EnStrings))
        assertEquals("Можно подготовить не больше 5 заклинаний.", error.toUiText().resolve(RuStrings))
        assertEquals("Odd failure", AppError("Odd failure").toUiText().resolve(RuStrings))
    }

    @Test
    fun englishAbilityProblemsKeepTheDomainText() {
        val p = AbilityScoreProblem.OverBudget(29, 27)
        assertEquals(p.message, EnStrings.abilityProblem(p))
        assertEquals("Покупка стоит 29 очков; доступно 27.", RuStrings.abilityProblem(p))
    }

    @Test
    fun engineTextsAreTranslatedAndContentPassesThrough() {
        assertEquals("Выберите размер", RuStrings.engineText(com.herosheet.domain.engine.CharacterEngine.SIZE_PROMPT))
        assertEquals(
            "Владения класса",
            RuStrings.engineText(com.herosheet.domain.engine.CharacterEngine.CLASS_PROFICIENCIES),
        )
        assertEquals("Choose 1 skill", RuStrings.engineText("Choose 1 skill"))
    }
}
