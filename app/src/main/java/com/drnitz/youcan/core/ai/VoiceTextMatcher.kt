package com.drnitz.youcan.core.ai

import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Lightweight offline fuzzy and token-overlap matcher used for ASR error correction,
 * N-best rescoring against user data, and countdown/subject lookup.
 */
object VoiceTextMatcher {

    private val NON_ALNUM = Regex("""[^a-z0-9\s]""")
    private val MULTI_SPACE = Regex("""\s+""")

    fun normalizeForMatch(text: String): String {
        return text.lowercase(Locale.ROOT)
            .replace(NON_ALNUM, " ")
            .replace(MULTI_SPACE, " ")
            .trim()
    }

    fun levenshteinDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)

        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = min(
                    min(curr[j] + 1, prev[j + 1] + 1),
                    prev[j] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }

    fun similarity(a: String, b: String): Float {
        val na = normalizeForMatch(a)
        val nb = normalizeForMatch(b)
        if (na.isEmpty() || nb.isEmpty()) return 0f
        if (na == nb) return 1f
        val maxLen = max(na.length, nb.length)
        return (1f - levenshteinDistance(na, nb).toFloat() / maxLen).coerceIn(0f, 1f)
    }

    /**
     * Scores how well [query] matches [target] across substring inclusion, token-level
     * fuzzy similarity, and whole-string edit similarity.
     */
    fun tokenMatchScore(query: String, target: String): Float {
        val q = normalizeForMatch(query)
        val t = normalizeForMatch(target)
        if (q.isEmpty() || t.isEmpty()) return 0f
        if (q == t) return 1f

        val wholeSim = similarity(q, t)
        val substringBonus = when {
            t.contains(q) && q.length >= 3 -> 0.78f + 0.22f * (q.length.toFloat() / t.length)
            q.contains(t) && t.length >= 3 -> 0.78f + 0.22f * (t.length.toFloat() / q.length)
            else -> 0f
        }

        val qTokens = q.split(" ").filter { it.length >= 2 }
        val tTokens = t.split(" ").filter { it.length >= 2 }
        val tokenScore = if (qTokens.isNotEmpty() && tTokens.isNotEmpty()) {
            val matchedSum = qTokens.sumOf { qt ->
                tTokens.maxOf { tt -> similarity(qt, tt).toDouble() }
            }
            (matchedSum / qTokens.size).toFloat()
        } else {
            0f
        }

        // Catch ASR word-splitting errors like "anna tomy" vs "anatomy"
        val qCollapsed = q.replace(" ", "")
        val tCollapsed = t.replace(" ", "")
        val collapsedWholeSim = similarity(qCollapsed, tCollapsed)
        val collapsedTokenSim = if (qCollapsed.length >= 4 && tTokens.isNotEmpty()) {
            tTokens.maxOf { tt -> similarity(qCollapsed, tt) } * 0.92f
        } else {
            0f
        }

        return max(
            max(wholeSim, collapsedWholeSim),
            max(substringBonus, max(tokenScore * 0.92f, collapsedTokenSim))
        ).coerceIn(0f, 1f)
    }

    fun bestEntityMatch(
        query: String,
        candidates: List<String>,
        minScore: Float = 0.55f
    ): Pair<String, Float>? {
        if (query.isBlank() || candidates.isEmpty()) return null
        var bestText: String? = null
        var bestScore = 0f
        for (candidate in candidates) {
            if (candidate.isBlank()) continue
            val score = tokenMatchScore(query, candidate)
            if (score > bestScore) {
                bestScore = score
                bestText = candidate
            }
        }
        return if (bestText != null && bestScore >= minScore) bestText to bestScore else null
    }
}
