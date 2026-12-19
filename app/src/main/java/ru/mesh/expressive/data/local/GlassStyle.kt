package ru.mesh.expressive.data.local

/**
 * Стиль стеклянных поверхностей приложения.
 *
 * [LIQUID] — «Liquid Glass»: оптическое преломление по краям карточек и дока.
 * [FROSTED] — «Frosted Glass»: более сильное размытие, матовая поверхность
 * без радужных краёв; в тёмной теме дополнительно затемняется.
 */
enum class GlassStyle(val id: String) {
    OFF("OFF"),
    LIQUID("LIQUID"),
    FROSTED("FROSTED");

    companion object {
        fun fromId(raw: String?): GlassStyle =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: OFF
    }
}
