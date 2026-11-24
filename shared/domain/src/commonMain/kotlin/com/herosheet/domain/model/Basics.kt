package com.herosheet.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Ruleset {
    @SerialName("5e-2014")
    RULES_2014,

    @SerialName("5e-2024")
    RULES_2024,
}

@Serializable
enum class Ability(
    val id: String,
) {
    @SerialName("str")
    STR("str"),

    @SerialName("dex")
    DEX("dex"),

    @SerialName("con")
    CON("con"),

    @SerialName("int")
    INT("int"),

    @SerialName("wis")
    WIS("wis"),

    @SerialName("cha")
    CHA("cha"),
    ;

    companion object {
        fun fromId(id: String): Ability? = entries.firstOrNull { it.id == id }
    }
}

@Serializable
enum class Recharge {
    @SerialName("short_rest")
    SHORT_REST,

    @SerialName("long_rest")
    LONG_REST,

    @SerialName("dawn")
    DAWN,

    @SerialName("turn")
    TURN,

    @SerialName("none")
    NONE,
}

@Serializable
data class Source(
    val pack: String = "",
    val page: Int? = null,
    val book: String? = null,
)

@Serializable
data class Uses(
    val max: String,
    val recharge: Recharge,
    val resourceId: String? = null,
)
