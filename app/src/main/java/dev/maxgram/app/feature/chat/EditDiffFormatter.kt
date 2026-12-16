package dev.maxgram.app.feature.chat

enum class DiffKind {
    UNCHANGED,
    REMOVED,
    ADDED,
}

data class DiffSegment(
    val text: String,
    val kind: DiffKind,
)

object EditDiffFormatter {
    fun diff(oldText: String, newText: String): List<DiffSegment> {
        if (oldText == newText) {
            return if (oldText.isEmpty()) emptyList() else listOf(DiffSegment(oldText, DiffKind.UNCHANGED))
        }
        val a = tokenize(oldText)
        val b = tokenize(newText)
        val n = a.size
        val m = b.size

        // Guard DP table size for very long messages
        if (n * m > 25_000) {
            return listOfNotNull(
                oldText.takeIf { it.isNotEmpty() }?.let { DiffSegment(it, DiffKind.REMOVED) },
                newText.takeIf { it.isNotEmpty() }?.let { DiffSegment(it, DiffKind.ADDED) },
            )
        }

        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (a[i] == b[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val raw = mutableListOf<DiffSegment>()
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                a[i] == b[j] -> {
                    raw += DiffSegment(a[i], DiffKind.UNCHANGED)
                    i++
                    j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    raw += DiffSegment(a[i], DiffKind.REMOVED)
                    i++
                }
                else -> {
                    raw += DiffSegment(b[j], DiffKind.ADDED)
                    j++
                }
            }
        }
        while (i < n) {
            raw += DiffSegment(a[i++], DiffKind.REMOVED)
        }
        while (j < m) {
            raw += DiffSegment(b[j++], DiffKind.ADDED)
        }

        val merged = mutableListOf<DiffSegment>()
        for (seg in raw) {
            val prev = merged.lastOrNull()
            if (prev != null && prev.kind == seg.kind) {
                merged[merged.lastIndex] = prev.copy(text = prev.text + seg.text)
            } else {
                merged += seg
            }
        }
        return merged
    }

    private fun tokenize(input: String): List<String> {
        if (input.isEmpty()) return emptyList()
        val tokens = mutableListOf<String>()
        val sb = StringBuilder()
        var lastWs = input[0].isWhitespace()
        for (ch in input) {
            val ws = ch.isWhitespace()
            if (ws != lastWs && sb.isNotEmpty()) {
                tokens += sb.toString()
                sb.clear()
            }
            sb.append(ch)
            lastWs = ws
        }
        if (sb.isNotEmpty()) {
            tokens += sb.toString()
        }
        return tokens
    }
}
