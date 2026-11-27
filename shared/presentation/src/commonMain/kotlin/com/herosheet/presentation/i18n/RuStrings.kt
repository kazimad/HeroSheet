package com.herosheet.presentation.i18n

import com.herosheet.domain.engine.StatTerm
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.CoinUnit
import com.herosheet.domain.model.Recharge
import com.herosheet.domain.usecase.AbilityScoreProblem
import com.herosheet.domain.usecase.ErrorCodes
import com.herosheet.presentation.builder.BuilderStep
import com.herosheet.presentation.compendium.CompendiumCategory
import com.herosheet.presentation.sheet.CustomEffect
import com.herosheet.presentation.sheet.CustomEffectGroup

/** Russian. Game terms follow the established Russian 5e terminology. */
object RuStrings : Strings {
    /** Russian plural form: 1 заклинание, 2 заклинания, 5 заклинаний. */
    internal fun plural(n: Int, one: String, few: String, many: String): String {
        val m100 = n % 100
        val m10 = n % 10
        return when {
            m100 in 11..14 -> many
            m10 == 1 -> one
            m10 in 2..4 -> few
            else -> many
        }
    }

    override fun ability(a: Ability) =
        when (a) {
            Ability.STR -> "Сила"
            Ability.DEX -> "Ловкость"
            Ability.CON -> "Телосложение"
            Ability.INT -> "Интеллект"
            Ability.WIS -> "Мудрость"
            Ability.CHA -> "Харизма"
        }

    override fun abilityAbbr(a: Ability) =
        when (a) {
            Ability.STR -> "СИЛ"
            Ability.DEX -> "ЛОВ"
            Ability.CON -> "ТЕЛ"
            Ability.INT -> "ИНТ"
            Ability.WIS -> "МДР"
            Ability.CHA -> "ХАР"
        }

    private val skills =
        mapOf(
            "acrobatics" to "Акробатика",
            "animal-handling" to "Уход за животными",
            "arcana" to "Магия",
            "athletics" to "Атлетика",
            "deception" to "Обман",
            "history" to "История",
            "insight" to "Проницательность",
            "intimidation" to "Запугивание",
            "investigation" to "Анализ",
            "medicine" to "Медицина",
            "nature" to "Природа",
            "perception" to "Внимательность",
            "performance" to "Выступление",
            "persuasion" to "Убеждение",
            "religion" to "Религия",
            "sleight-of-hand" to "Ловкость рук",
            "stealth" to "Скрытность",
            "survival" to "Выживание",
        )

    override fun skill(slug: String) = skills[slug]

    private val conditions =
        mapOf(
            "Blinded" to "Ослеплённый",
            "Charmed" to "Очарованный",
            "Deafened" to "Оглохший",
            "Exhaustion" to "Истощение",
            "Frightened" to "Испуганный",
            "Grappled" to "Схваченный",
            "Incapacitated" to "Недееспособный",
            "Invisible" to "Невидимый",
            "Paralyzed" to "Парализованный",
            "Petrified" to "Окаменевший",
            "Poisoned" to "Отравленный",
            "Prone" to "Сбитый с ног",
            "Restrained" to "Опутанный",
            "Stunned" to "Ошеломлённый",
            "Unconscious" to "Бессознательный",
        )

    override fun condition(name: String) = conditions[name] ?: name

    private val damageTypes =
        mapOf(
            "acid" to "кислота",
            "bludgeoning" to "дробящий",
            "cold" to "холод",
            "fire" to "огонь",
            "force" to "силовое поле",
            "lightning" to "электричество",
            "necrotic" to "некротическая энергия",
            "piercing" to "колющий",
            "poison" to "яд",
            "psychic" to "психическая энергия",
            "radiant" to "излучение",
            "slashing" to "рубящий",
            "thunder" to "звук",
        )

    override fun damageType(slug: String) = damageTypes[slugOf(slug)] ?: slugOf(slug)

    private val schools =
        mapOf(
            "abjuration" to "Ограждение",
            "conjuration" to "Вызов",
            "divination" to "Прорицание",
            "enchantment" to "Очарование",
            "evocation" to "Воплощение",
            "illusion" to "Иллюзия",
            "necromancy" to "Некромантия",
            "transmutation" to "Преобразование",
        )

    override fun school(slug: String) = schools[slug] ?: readable(slug)

    private val sizes =
        mapOf(
            "tiny" to "Крошечный",
            "small" to "Маленький",
            "medium" to "Средний",
            "large" to "Большой",
            "huge" to "Огромный",
            "gargantuan" to "Громадный",
        )

    override fun size(slug: String) = sizes[slug] ?: readable(slug)

    private val creatureTypes =
        mapOf(
            "aberration" to "Аберрация",
            "beast" to "Зверь",
            "celestial" to "Небожитель",
            "construct" to "Конструкт",
            "dragon" to "Дракон",
            "elemental" to "Элементаль",
            "fey" to "Фея",
            "fiend" to "Исчадие",
            "giant" to "Великан",
            "humanoid" to "Гуманоид",
            "monstrosity" to "Чудовище",
            "ooze" to "Слизь",
            "plant" to "Растение",
            "undead" to "Нежить",
        )

    override fun creatureType(slug: String) = creatureTypes[slug] ?: readable(slug)

    private val itemCategories =
        mapOf(
            "armor" to "Доспехи",
            "gear" to "Снаряжение",
            "pack" to "Наборы",
            "shield" to "Щит",
            "tool" to "Инструменты",
            "weapon" to "Оружие",
            "magic" to "Магический предмет",
            "custom" to "Свой предмет",
        )

    override fun itemCategory(slug: String) = itemCategories[slug] ?: readable(slug)

    private val featCategories =
        mapOf(
            "origin" to "Черта происхождения",
            "general" to "Общая черта",
            "fighting_style" to "Боевой стиль",
            "epic_boon" to "Эпический дар",
        )

    override fun featCategory(slug: String) = featCategories[slug] ?: readable(slug)

    private val weaponProperties =
        mapOf(
            "ammunition" to "боеприпасы",
            "finesse" to "фехтовальное",
            "heavy" to "тяжёлое",
            "light" to "лёгкое",
            "loading" to "перезарядка",
            "reach" to "досягаемость",
            "thrown" to "метательное",
            "two-handed" to "двуручное",
            "versatile" to "универсальное",
        )

    override fun weaponProperty(slug: String) = weaponProperties[slug] ?: slug

    private val masteries =
        mapOf(
            "cleave" to "рассечение",
            "graze" to "задевание",
            "nick" to "надрез",
            "push" to "толчок",
            "sap" to "ослабление",
            "slow" to "замедление",
            "topple" to "опрокидывание",
            "vex" to "раздражение",
        )

    override fun weaponMastery(slug: String) = masteries[slug] ?: slug

    override fun weaponLine(kind: String, range: String): String {
        val k =
            when (kind) {
                "simple" -> "Простое"
                "martial" -> "Воинское"
                else -> readable(kind)
            }
        val r =
            when (range) {
                "melee" -> "рукопашное"
                "ranged" -> "дальнобойное"
                else -> range
            }
        return "$k $r оружие"
    }

    override fun proficiencyTerm(type: String, slug: String): String? =
        when ("$type/$slug") {
            "armor/light" -> "Лёгкие доспехи"
            "armor/medium" -> "Средние доспехи"
            "armor/heavy" -> "Тяжёлые доспехи"
            "armor/shield" -> "Щиты"
            "weapon/simple" -> "Простое оружие"
            "weapon/martial" -> "Воинское оружие"
            "weapon/martial-melee" -> "Воинское рукопашное оружие"
            "weapon/martial-ranged" -> "Воинское дальнобойное оружие"
            "weapon/simple-melee" -> "Простое рукопашное оружие"
            "weapon/simple-ranged" -> "Простое дальнобойное оружие"
            "language/common" -> "Общий"
            "language/common-sign-language" -> "Общий язык жестов"
            "language/dwarvish" -> "Дварфский"
            "language/elvish" -> "Эльфийский"
            "language/giant" -> "Великаний"
            "language/gnomish" -> "Гномий"
            "language/goblin" -> "Гоблинский"
            "language/halfling" -> "Язык полуросликов"
            "language/orc" -> "Орочий"
            "language/abyssal" -> "Бездны"
            "language/celestial" -> "Небесный"
            "language/deep-speech" -> "Глубинная речь"
            "language/draconic" -> "Драконий"
            "language/druidic" -> "Друидический"
            "language/infernal" -> "Инфернальный"
            "language/primordial" -> "Первичный"
            "language/sylvan" -> "Сильван"
            "language/thieves-cant" -> "Воровской жаргон"
            "language/undercommon" -> "Подземный"
            else -> null
        }

    override fun coin(unit: CoinUnit) =
        when (unit) {
            CoinUnit.CP -> "Медные"
            CoinUnit.SP -> "Серебряные"
            CoinUnit.EP -> "Электрумовые"
            CoinUnit.GP -> "Золотые"
            CoinUnit.PP -> "Платиновые"
        }

    override fun coinAbbr(slug: String) =
        when (slug) {
            "cp" -> "мм"
            "sp" -> "см"
            "ep" -> "эм"
            "gp" -> "зм"
            "pp" -> "пм"
            else -> slug
        }

    override fun recharge(r: Recharge) =
        when (r) {
            Recharge.SHORT_REST -> "Короткий отдых"
            Recharge.LONG_REST -> "Долгий отдых"
            Recharge.DAWN -> "На рассвете"
            Recharge.TURN -> "Каждый ход"
            Recharge.NONE -> "—"
        }

    override fun casterProgression(slug: String) =
        when (slug) {
            "full" -> "полный заклинатель"
            "half" -> "полузаклинатель"
            "third" -> "заклинатель на треть"
            "pact" -> "магия договора"
            else -> slug
        }

    override fun feet(n: Int) = "$n фт."

    override fun pounds(n: String) = "$n фнт."

    private fun unit(amount: Int, unit: String): String =
        when (unit) {
            "minute" -> plural(amount, "минута", "минуты", "минут")
            "hour" -> plural(amount, "час", "часа", "часов")
            "day" -> plural(amount, "день", "дня", "дней")
            "round" -> plural(amount, "раунд", "раунда", "раундов")
            "action" -> plural(amount, "действие", "действия", "действий")
            else -> unit
        }

    override fun actionType(type: String) =
        when (type) {
            "action" -> "Действие"
            "bonus" -> "Бонусное действие"
            "reaction" -> "Реакция"
            "free" -> "Без действия"
            else -> readable(type)
        }

    private val diceRegex = Regex("""(\d*)d(\d+)""")

    override fun dice(expr: String) = diceRegex.replace(expr) { "${it.groupValues[1]}к${it.groupValues[2]}" }

    override fun components(verbal: Boolean, somatic: Boolean, material: String?) =
        listOfNotNull("В".takeIf { verbal }, "С".takeIf { somatic }, material?.let { "М ($it)" }).joinToString()

    override fun movementOrSense(key: String) =
        when (key) {
            "walk" -> "ходьба"
            "fly" -> "полёт"
            "swim" -> "плавание"
            "climb" -> "лазание"
            "burrow" -> "копание"
            "darkvision" -> "тёмное зрение"
            "blindsight" -> "слепое зрение"
            "tremorsense" -> "чувство вибраций"
            "truesight" -> "истинное зрение"
            else -> readable(key).lowercase()
        }

    override fun castingTime(amount: Int, unit: String) =
        when (unit) {
            "action" -> if (amount == 1) "Действие" else "$amount ${unit(amount, unit)}"
            "bonus" -> "Бонусное действие"
            "reaction" -> "Реакция"
            else -> "$amount ${unit(amount, unit)}"
        }

    override fun duration(amount: Int?, unit: String?, type: String) =
        if (amount != null && unit != null) {
            "$amount ${unit(amount, unit)}"
        } else {
            when (type) {
                "instant" -> "Мгновенная"
                "until_dispelled" -> "Пока не рассеется"
                "special" -> "Особая"
                else -> readable(type)
            }
        }

    override fun rangeType(type: String) =
        when (type) {
            "self" -> "На себя"
            "touch" -> "Касание"
            "sight" -> "В пределах видимости"
            "unlimited" -> "Без ограничений"
            "special" -> "Особая"
            "ranged" -> "Дистанция"
            else -> readable(type)
        }

    override fun area(size: Int, shape: String): String {
        val s =
            when (shape) {
                "cone" -> "конус"
                "cube" -> "куб"
                "cylinder" -> "цилиндр"
                "line" -> "линия"
                "sphere" -> "сфера"
                "emanation" -> "эманация"
                else -> shape
            }
        return "$s ${feet(size)}"
    }

    override fun spellAttack(kind: String) =
        when (kind) {
            "ranged" -> "Дальнобойная атака"
            "melee" -> "Рукопашная атака"
            else -> "Атака"
        }

    override fun spellSave(a: Ability) = "Спасбросок ${abilityAbbr(a)}"

    override fun spellLevelHeading(level: Int) = if (level == 0) "Заговоры" else "$level-й круг"

    override fun spellLevel(level: Int) = if (level == 0) "Заговор" else "$level-й круг"

    override fun spellCounts(cantrips: Int, cantripsMax: Int, prepared: Int, preparedMax: Int?) =
        "Заговоры $cantrips/$cantripsMax · Подготовлено $prepared/${preparedMax ?: "∞"}"

    override val concentration = "Концентрация"
    override val ritual = "Ритуал"

    override fun builderStep(step: BuilderStep) =
        when (step) {
            BuilderStep.CLASS -> "Класс"
            BuilderStep.SPECIES -> "Вид"
            BuilderStep.BACKGROUND -> "Предыстория"
            BuilderStep.ABILITIES -> "Характеристики"
            BuilderStep.CHOICES -> "Выборы"
            BuilderStep.EQUIPMENT -> "Снаряжение"
            BuilderStep.DETAILS -> "Имя и описание"
        }

    override val chooseClass = "Выберите класс."
    override val chooseSpecies = "Выберите вид."
    override val chooseBackground = "Выберите предысторию."
    override val giveName = "Дайте персонажу имя."
    override val chooseSize = "Выберите размер"
    override val classProficiencies = "Владения класса"

    override fun needsDecision(prompts: String) = "Нужно решить: $prompts"

    override fun abilityProblem(p: AbilityScoreProblem) =
        when (p) {
            AbilityScoreProblem.NotRolled -> "Сначала бросьте кости для характеристик."
            AbilityScoreProblem.Incomplete -> "Задайте все шесть характеристик."
            is AbilityScoreProblem.StandardArrayUnused ->
                "Используйте каждое из значений ${p.values.joinToString(", ")} ровно один раз."
            is AbilityScoreProblem.OutOfRange ->
                if (p.pointBuy) {
                    "При покупке очков значения должны быть от ${p.min} до ${p.max}."
                } else {
                    "Значения должны быть от ${p.min} до ${p.max}."
                }
            is AbilityScoreProblem.OverBudget ->
                "Покупка стоит ${p.total} ${plural(p.total, "очко", "очка", "очков")}; доступно ${p.budget}."
            is AbilityScoreProblem.BadRoll ->
                "Выброшенные значения должны быть от ${p.min} до ${p.max} (4к6, без наименьшей кости)."
            is AbilityScoreProblem.RolledUnused ->
                "Распределите каждое выброшенное значение (${p.values.joinToString(", ")}) ровно один раз."
        }

    override val nothing = "ничего"

    override val unarmedStrike = "Безоружный удар"

    override fun versatile(dice: String) = "Универсальное ($dice)"

    override val item = "Предмет"

    override fun armorClassShort(ac: Int) = "КД $ac"

    override fun customEffectGroup(g: CustomEffectGroup) =
        when (g) {
            CustomEffectGroup.STAT -> "Бонусы, пока предмет надет"
            CustomEffectGroup.ABILITY_SCORE -> "Характеристики"
            CustomEffectGroup.SKILL -> "Навыки"
        }

    override fun customEffect(e: CustomEffect) =
        when (e) {
            CustomEffect.AC -> "Класс доспеха"
            CustomEffect.INITIATIVE -> "Инициатива"
            CustomEffect.SPEED -> "Скорость (фт.)"
            CustomEffect.HP_MAX -> "Максимум хитов"
            CustomEffect.ATTACK -> "Броски атаки"
            CustomEffect.DAMAGE -> "Броски урона"
            CustomEffect.SPELL_DC -> "Сл спасброска от заклинаний"
            CustomEffect.SPELL_ATTACK -> "Атака заклинанием"
            CustomEffect.SAVES -> "Все спасброски"
            else ->
                e.ability?.let { ability(it) }
                    ?: e.skillSlug?.let { slug -> "${skill(slug)} (${abilityAbbr(e.skillAbility!!)})" }
                    ?: e.key
        }

    override val allSaves = "Все спасброски"

    override fun statTerm(term: StatTerm, arg: String?) =
        when (term) {
            StatTerm.DEX_MODIFIER -> "Модификатор Ловкости"
            StatTerm.DEX_MODIFIER_HEAVY_ARMOR -> "Модификатор Ловкости (не добавляется в тяжёлом доспехе)"
            StatTerm.DEX_MODIFIER_MAX -> "Модификатор Ловкости (макс. $arg)"
            StatTerm.UNARMORED -> "Без доспеха"
            StatTerm.CHARACTER_LEVEL -> "Уровень персонажа $arg"
            StatTerm.DEFAULT_SPEED -> "Скорость по умолчанию"
            StatTerm.SPECIES -> "Вид: $arg"
            StatTerm.MANUAL_OVERRIDE -> "Задано вручную"
        }

    override fun compendiumCategory(c: CompendiumCategory) =
        when (c) {
            CompendiumCategory.SPELLS -> "Заклинания"
            CompendiumCategory.CLASSES -> "Классы"
            CompendiumCategory.SUBCLASSES -> "Подклассы"
            CompendiumCategory.SPECIES -> "Виды"
            CompendiumCategory.BACKGROUNDS -> "Предыстории"
            CompendiumCategory.FEATS -> "Черты"
            CompendiumCategory.ITEMS -> "Предметы"
        }

    override fun hitDie(die: Int) = "Кость хитов к$die"

    override fun speedShort(n: Int) = "скорость $n"

    override val description = "Описание"
    override val higherLevelSlot = "Ячейка более высокого круга"
    override val castingTimeLabel = "Время накладывания"
    override val rangeLabel = "Дистанция"
    override val componentsLabel = "Компоненты"
    override val durationLabel = "Длительность"
    override val classesLabel = "Классы"

    override fun featureAtLevel(name: String, level: Int) = "$name · $level-й уровень"

    override val primaryAbilityLabel = "Основная характеристика"
    override val savingThrowsLabel = "Спасброски"
    override val spellcastingLabel = "Использование заклинаний"

    override fun subclassAtLevel(level: Int) = "Подкласс на $level-м уровне"

    override fun subclassOf(className: String) = "Подкласс: $className"

    override val sizeLabel = "Размер"
    override val speedLabel = "Скорость"
    override val or = " или "
    override val options = "Варианты"
    override val background = "Предыстория"
    override val originFeatLabel = "Черта происхождения"
    override val proficienciesLabel = "Владения"
    override val repeatable = "можно брать повторно"
    override val prerequisiteLabel = "Требование"

    override fun prerequisiteLevel(level: Int) = "$level-й уровень"

    override val prerequisiteSpellcasting = "умение накладывать заклинания"
    override val costLabel = "Цена"
    override val weightLabel = "Вес"
    override val propertiesLabel = "Свойства"
    override val masteryLabel = "Приём"

    override fun versatileLower(dice: String) = "универсальное $dice"

    override fun armorLine(baseAc: Int, dexCap: Int?, strength: Int?, stealthDisadvantage: Boolean) =
        "КД $baseAc" +
            when (dexCap) {
                null -> " + Лов"
                0 -> ""
                else -> " + Лов (макс. $dexCap)"
            } +
            (strength?.let { ", Сил $it" }.orEmpty()) +
            (if (stealthDisadvantage) ", помеха на Скрытность" else "")

    override fun packImported(name: String, entries: Int, replaced: Boolean) =
        "${if (replaced) "Обновлён" else "Импортирован"} пакет «$name» " +
            "($entries ${plural(entries, "запись", "записи", "записей")})."

    override val aboutDisclaimer =
        "HeroSheet — неофициальный офлайн-лист персонажа для настольных ролевых игр по пятой редакции. " +
            "Приложение не связано с Wizards of the Coast и не одобрено ею. Все данные остаются на устройстве: " +
            "приложение не обращается к сети и не собирает аналитику."
    override val aboutSrdNote =
        "Встроенные игровые данные взяты из System Reference Document 5.2.1 по лицензии Creative Commons " +
            "Attribution 4.0 International (CC-BY-4.0)."

    override fun error(code: String, args: List<String>): String? {
        fun a(i: Int) = args.getOrElse(i) { "" }

        fun n(i: Int) = a(i).toIntOrNull() ?: 0
        return when (code) {
            ErrorCodes.CANTRIPS_MAX -> "Можно знать не больше ${a(
                0,
            )} ${plural(n(0), "заговора", "заговоров", "заговоров")}."
            ErrorCodes.CANTRIPS_MAX_MULTI ->
                "Можно знать не больше ${a(0)} ${plural(n(0), "заговора", "заговоров", "заговоров")} на все классы."
            ErrorCodes.PREPARED_MAX ->
                "Можно подготовить не больше ${a(0)} ${plural(n(0), "заклинания", "заклинаний", "заклинаний")}."
            ErrorCodes.PREPARED_CLASS_LIMIT -> "Слишком много заклинаний для одного из ваших классов."
            ErrorCodes.NOT_A_CASTER -> "Этот персонаж не накладывает заклинания."
            ErrorCodes.SPELL_LEVEL_TOO_HIGH -> "${a(
                0,
            )}: ${a(1)}-й круг, а у вас есть ячейки только до ${a(2)}-го круга."
            ErrorCodes.SPELL_NOT_ON_LIST -> "${a(0)} нет в списке заклинаний вашего класса."
            ErrorCodes.NOT_ENOUGH_USES -> "Не хватает использований (максимум ${a(0)})"
            ErrorCodes.RESTORE_TOO_MUCH -> "Нельзя восстановить больше, чем потрачено"
            ErrorCodes.NO_HIT_DICE -> "Не осталось костей хитов ${a(0).replace("d", "к")}"
            ErrorCodes.MAX_LEVEL -> "Уже достигнут ${a(0)}-й уровень."
            ErrorCodes.MULTICLASS_REQUIREMENTS -> "Требования для мультикласса: ${requirements(args)}"
            ErrorCodes.CONTENT_MISSING -> "Нет в подключённых пакетах: ${a(0)}"
            ErrorCodes.FORMULA_ERROR -> "Ошибка в формуле контента: ${a(0)}"
            ErrorCodes.HP_ROLL_RANGE -> "Результат броска к${a(0)} должен быть от 1 до ${a(0)}."
            ErrorCodes.NEEDS_DECISION -> needsDecision(a(0))
            ErrorCodes.NAME_MISSING -> giveName
            ErrorCodes.CLASS_MISSING -> chooseClass
            ErrorCodes.SPECIES_MISSING -> chooseSpecies
            ErrorCodes.BACKGROUND_MISSING -> chooseBackground
            else -> null
        }
    }
}
