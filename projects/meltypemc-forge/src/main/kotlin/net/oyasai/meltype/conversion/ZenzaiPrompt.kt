package net.oyasai.meltype.conversion

object ZenzaiPrompt {
    const val MAX_TOKENS = 96
    val stops = ('\uEE00'..'\uEE08').map { it.toString() }

    fun narrow(text: String) = text.map { if (it in '！'..'～') it - 0xFEE0 else it }.joinToString("")

    fun safe(text: String) = text.none {
        it == '\uFFFD' || it.category in invalid
    } && listOf("<s>", "</s>", "[PAD]", "[UNK]").none { it in text }

    private val invalid = setOf(CharCategory.CONTROL, CharCategory.FORMAT, CharCategory.PRIVATE_USE,
        CharCategory.UNASSIGNED, CharCategory.SURROGATE, CharCategory.LINE_SEPARATOR, CharCategory.PARAGRAPH_SEPARATOR)

    fun build(reading: String, before: String?): String? {
        if (reading.length > 80 || reading.isBlank() || !safe(reading)) return null
        val kana = narrow(reading).map { if (it in 'ぁ'..'ゖ') it + 0x60 else it }.joinToString("")
        val input = "\uEE00$kana\uEE01"
        // Byte BPE のトークン数の上限で見積もり、BOS と生成分を予約する。
        val budget = 256 - MAX_TOKENS - 1 - input.toByteArray().size
        if (budget < 0) return null
        val left = narrow(before.orEmpty().takeLast(128))
        if (left.isBlank() || !safe(left)) return input
        var bytes = 3
        var start = left.length
        while (start > 0) {
            bytes += left[start - 1].toString().toByteArray().size
            if (bytes > budget) break
            start--
        }
        return if (start == left.length) input else "\uEE02" + left.substring(start) + input
    }
}
