package net.oyasai.meltype.conversion

object ZenzaiOutputValidator {
    private val repetition = Regex("""(.{1,8})\1{3,}""")

    fun validate(reading: String, output: String?): String? {
        if (reading.length > 80 || !ZenzaiPrompt.safe(reading)) return null
        if (output.isNullOrBlank() || output.length > 96 || !ZenzaiPrompt.safe(output)) return null
        val input = normalize(reading)
        val answer = normalize(output)
        if (answer.length > input.length || repetition.containsMatchIn(answer)) return null
        // かな、英数字、記号は同じ位置で消費。漢字はかな1〜6字分だけに対応させる。
        var positions = setOf(0)
        for (c in answer) {
            val next = mutableSetOf<Int>()
            for (i in positions) {
                if (i == input.length) continue
                if (c == input[i]) next.add(i + 1)
                if (c in '一'..'鿿' || c == '々') {
                    for (j in i until minOf(input.length, i + 6)) {
                        if (input[j] !in 'ぁ'..'ゖ' && input[j] != 'ー') break
                        next.add(j + 1)
                    }
                }
            }
            if (next.isEmpty()) return null
            positions = next
        }
        if (input.length !in positions) return null
        // 元の全角記号を復元する。
        val symbols = reading.filter { it in '！'..'～' || it in '!'..'~' }.iterator()
        return output.map { if (it in '！'..'～' || it in '!'..'~') symbols.nextChar() else it }.joinToString("")
    }

    private fun normalize(text: String) = ZenzaiPrompt.narrow(text)
        .map { if (it in 'ァ'..'ヶ') it - 0x60 else it }.joinToString("")
}
