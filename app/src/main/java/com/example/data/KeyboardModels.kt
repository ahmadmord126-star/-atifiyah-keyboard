package com.example.data

object SpecialKeys {
    const val LANG_SWITCH = "LANG_SWITCH"
    const val SHIFT = "SHIFT"
    const val SPACE = "SPACE"
    const val BACKSPACE = "BACKSPACE"
    const val ENTER = "ENTER"

    val ALL = setOf(LANG_SWITCH, SHIFT, SPACE, BACKSPACE, ENTER)

    fun isSpecial(key: String): Boolean = key in ALL
}

val ATIFIYAH_DEFAULT_KEYS: List<List<String>> = listOf(
    listOf("i", "B", "ß", "K", "田", "Ө", "ⴲ", "Ȯ", "Θ"),
    listOf("د", "ذ", "ܡ", "ܡ̈", "S", "ş", "ƒ", "Z", "ł"),
    listOf("乃", "ñ", "ㅐ", "ω", "e", "ə", "З", "ɟ", "Π̈"),
    listOf(
        SpecialKeys.LANG_SWITCH,
        SpecialKeys.SHIFT,
        SpecialKeys.SPACE,
        SpecialKeys.BACKSPACE,
        SpecialKeys.ENTER
    )
)

val DEFAULT_SYMBOLS_ROWS: List<List<String>> = listOf(
    listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
    listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/"),
    listOf("*", "\"", "'", ":", ";", "!", "?", "،", "؟", "."),
    listOf(
        SpecialKeys.LANG_SWITCH,
        SpecialKeys.SHIFT,
        SpecialKeys.SPACE,
        SpecialKeys.BACKSPACE,
        SpecialKeys.ENTER
    )
)

const val ATIFIYAH_BUILTIN_ID = "builtin_atifiyah"

data class KeyboardLayout(
    val id: String,
    val name: String,
    val shortLabel: String,
    val rows: List<List<String>>,
    val symbolsRows: List<List<String>> = DEFAULT_SYMBOLS_ROWS,
    val isBuiltIn: Boolean = false,
    val sortOrder: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val editableRows: List<List<String>>
        get() = rows.filterNot { row -> row.all { SpecialKeys.isSpecial(it) } }

    val characterKeyCount: Int
        get() = rows.flatten().count { !SpecialKeys.isSpecial(it) }
}

enum class ThemeMode(val storageKey: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: DARK
    }
}

enum class KeyHeightMode(val storageKey: String, val keyHeightDp: Int) {
    COMPACT("compact", 42),
    COMFORTABLE("comfortable", 48),
    TALL("tall", 56);

    companion object {
        fun fromKey(key: String?): KeyHeightMode =
            entries.firstOrNull { it.storageKey == key } ?: COMFORTABLE
    }
}

enum class AnalysisMode(val storageKey: String) {
    HYBRID("hybrid"),
    LOCAL_ONLY("local");

    companion object {
        fun fromKey(key: String?): AnalysisMode =
            entries.firstOrNull { it.storageKey == key } ?: HYBRID
    }
}

enum class KeyboardLayer {
    NORMAL,
    UPPER,
    SYMBOLS
}

data class KeyboardSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val activeKeyboardId: String = ATIFIYAH_BUILTIN_ID,
    val hapticFeedback: Boolean = true,
    val soundFeedback: Boolean = false,
    val showKeyPreview: Boolean = true,
    val keyHeightMode: KeyHeightMode = KeyHeightMode.COMFORTABLE,
    val defaultAnalysisMode: AnalysisMode = AnalysisMode.HYBRID
)

data class UnicodeSuggestion(
    val char: String,
    val codePoint: String,
    val nameAr: String,
    val reason: String,
    val confidence: Int
)

enum class SuggestionSource {
    AI_VISION,
    LOCAL_GEOMETRY
}

fun formatCodePoints(text: String): String {
    if (text.isEmpty()) return ""
    val points = mutableListOf<String>()
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        points.add(String.format("U+%04X", cp))
        i += Character.charCount(cp)
    }
    return points.joinToString(" ")
}

fun extractLastGraphemeLike(text: String): String {
    if (text.isEmpty()) return ""
    val iterator = java.text.BreakIterator.getCharacterInstance()
    iterator.setText(text)
    val end = iterator.last()
    val start = iterator.previous()
    return if (start != java.text.BreakIterator.DONE && end > start) {
        text.substring(start, end)
    } else {
        text.takeLast(1)
    }
}

fun ensureControlRow(rows: List<List<String>>): List<List<String>> {
    val contentRows = rows
        .map { row -> row.map { it.trim() }.filter { it.isNotEmpty() } }
        .filter { it.isNotEmpty() && !it.all { k -> SpecialKeys.isSpecial(k) } }
    val controlRow = listOf(
        SpecialKeys.LANG_SWITCH,
        SpecialKeys.SHIFT,
        SpecialKeys.SPACE,
        SpecialKeys.BACKSPACE,
        SpecialKeys.ENTER
    )
    return if (contentRows.isEmpty()) {
        listOf(listOf("ا", "ب", "ت"), controlRow)
    } else {
        contentRows + listOf(controlRow)
    }
}
