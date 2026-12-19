package me.spica27.spicamusic.storage.impl.index

import me.spica27.spicamusic.storage.api.ArtistSeparatorConfig

/**
 * 艺人名单拆分。
 * - 标签里本来就是多个值：始终按原值，不再二次拆分
 * - 单个值：开关关闭时整串算一位；开启时按分隔符和 feat. 拆分，`\` 转义的分隔符不拆
 */
object ArtistSplitter {
    /** 不含逗号，避免拆错 "Earth, Wind & Fire" 这类名称 */
    private val SEPARATORS = setOf('/', '／', ';', '；', '、', '&', '＆')

    /** feat. 前须有空白或左括号，避免拆开 "Defeat." 这类词 */
    private val FEATURING = Regex("(?i)[\\s(\\[（【]+(?:feat\\.|ft\\.|featuring)\\s+")
    /** " x " between two names, e.g. "A x B". Needs spaces on both sides. */
    private val X_SEPARATOR = Regex("(?i)\\s+x\\s+")
    private val OPEN_BRACKETS = "([（【"
    private val CLOSE_BRACKETS = ")]）】"

    fun split(
        values: List<String>,
        enabled: Boolean,
    ): List<String> {
        val cleaned = values.map(String::trim).filter(String::isNotEmpty)
        if (cleaned.size != 1 || !enabled) return cleaned
        return splitSingle(cleaned.single())
    }

    /**
     * With the Artist Separator add-on active its rules replace the built-in ones: the chosen
     * separators are used even when "Split artist names" is off, and names in the keep-whole list
     * are never split. Without it this is the same as [split].
     */
    fun split(
        values: List<String>,
        enabled: Boolean,
        custom: ArtistSeparatorConfig,
    ): List<String> {
        if (!custom.active) return split(values, enabled)
        val cleaned = values.map(String::trim).filter(String::isNotEmpty)
        if (cleaned.size != 1) return cleaned
        val value = cleaned.single()
        if (custom.isKept(value)) return cleaned
        return splitCustom(value, custom.separators)
    }

    /** Preview used by the add-on screen: split one name with these separators, ignoring the keep list. */
    fun splitWith(
        value: String,
        separators: Set<String>,
    ): List<String> = splitCustom(value.trim(), separators)

    private fun splitCustom(
        value: String,
        ids: Set<String>,
    ): List<String> {
        val chars = mutableSetOf<Char>()
        if (ArtistSeparatorConfig.Ids.COMMA in ids) chars.addAll(listOf(',', '，', '、'))
        if (ArtistSeparatorConfig.Ids.SLASH in ids) chars.addAll(listOf('/', '／'))
        if (ArtistSeparatorConfig.Ids.SEMICOLON in ids) chars.addAll(listOf(';', '；'))
        if (ArtistSeparatorConfig.Ids.AMPERSAND in ids) chars.addAll(listOf('&', '＆'))
        var parts = splitOnSeparators(value, chars)
        if (ArtistSeparatorConfig.Ids.X in ids) parts = parts.flatMap { it.split(X_SEPARATOR) }
        if (ArtistSeparatorConfig.Ids.FEAT in ids) parts = parts.flatMap { it.split(FEATURING) }
        val result = parts.map(::trimBrackets).filter(String::isNotEmpty)
        return result.ifEmpty { listOf(value) }
    }

    private fun splitSingle(value: String): List<String> =
        splitOnSeparators(value)
            .flatMap { part -> part.split(FEATURING) }
            .map(::trimBrackets)
            .filter(String::isNotEmpty)

    private fun splitOnSeparators(
        value: String,
        separators: Set<Char> = SEPARATORS,
    ): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var index = 0
        while (index < value.length) {
            val char = value[index]
            when {
                char == '\\' && index + 1 < value.length && value[index + 1] in separators -> {
                    current.append(value[index + 1])
                    index++
                }
                char in separators -> {
                    parts.add(current.toString())
                    current.clear()
                }
                else -> current.append(char)
            }
            index++
        }
        parts.add(current.toString())
        return parts
    }

    /** "B)" → "B"、"(A" → "A"：feat. 拆在括号里时只去掉落单的那一侧 */
    private fun trimBrackets(part: String): String {
        var text = part.trim()
        val opens = text.count { it in OPEN_BRACKETS }
        val closes = text.count { it in CLOSE_BRACKETS }
        if (closes > opens && text.lastOrNull()?.let { it in CLOSE_BRACKETS } == true) text = text.dropLast(1).trim()
        if (opens > closes && text.firstOrNull()?.let { it in OPEN_BRACKETS } == true) text = text.drop(1).trim()
        return text
    }
}
