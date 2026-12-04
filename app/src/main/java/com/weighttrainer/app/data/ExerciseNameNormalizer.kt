package com.weighttrainer.app.data

object ExerciseNameNormalizer {

    private data class CanonicalRule(
        val regex: Regex,
        val canonicalName: String
    )

    // Ordered from most specific to more general so similar variants group cleanly
    private val canonicalRules = listOf(
        CanonicalRule(Regex("하이\\s*로우"), "하이 로우"),
        CanonicalRule(Regex("로우\\s*로우"), "로우 로우"),
        CanonicalRule(Regex("와이드.*로우"), "와이드 로우"),
        CanonicalRule(Regex("(미드|시티드|케이블|머신|덤벨|바벨)?\\s*로우"), "시티드 로우"),
        CanonicalRule(Regex("스트레이트\\s*암\\s*풀다운"), "스트레이트 암 풀다운"),
        CanonicalRule(Regex("랫\\s*풀다운"), "랫 풀다운"),
        CanonicalRule(Regex("페이스\\s*풀"), "페이스 풀"),
        CanonicalRule(Regex("리어\\s*델트\\s*(플라이|레이즈)|리버스\\s*플라이"), "리어 델트 플라이"),
        CanonicalRule(Regex("사이드\\s*레터럴\\s*레이즈"), "사이드 레터럴 레이즈"),
        CanonicalRule(Regex("레터럴\\s*레이즈"), "사이드 레터럴 레이즈"),
        CanonicalRule(Regex("숄더\\s*프레스"), "숄더 프레스"),
        CanonicalRule(Regex("체스트\\s*프레스"), "체스트 프레스"),
        CanonicalRule(Regex("벤치\\s*프레스"), "벤치프레스"),
        CanonicalRule(Regex("카프\\s*레이즈"), "카프 레이즈"),
        CanonicalRule(Regex("레그\\s*프레스"), "레그 프레스"),
        CanonicalRule(Regex("레그\\s*익스텐션"), "레그 익스텐션"),
        CanonicalRule(Regex("레그\\s*컬"), "레그 컬"),
        CanonicalRule(Regex("힙\\s*어덕션"), "힙 어덕션"),
        CanonicalRule(Regex("힙\\s*어브덕션"), "힙 어브덕션"),
        CanonicalRule(Regex("스쿼트"), "스쿼트"),
        CanonicalRule(Regex("데드리프트"), "데드리프트"),
        CanonicalRule(Regex("풀업|친업"), "풀업"),
        CanonicalRule(Regex("딥스"), "딥스"),
        CanonicalRule(Regex("체스트\\s*플라이|펙\\s*덱"), "체스트 플라이"),
        CanonicalRule(Regex("런지"), "런지")
    )

    private val leadingModifiers = listOf(
        Regex("^\\d+도\\s+"),
        Regex("^(시티드|스탠딩|라잉|닐링)\\s+"),
        Regex("^(인클라인|디클라인|플랫)\\s+"),
        Regex("^(체스트\\s*서포트|오버헤드|스미스|원암|싱글\\s*암)\\s+"),
        Regex("^(머신|케이블|바벨|덤벨|원판|스텝박스|밴드|로프|플레이트|프리웨이트)\\s+"),
        Regex("^(클로즈\\s*그립|와이드\\s*그립|언더\\s*그립|뉴트럴\\s*그립)\\s+")
    )

    fun normalize(rawExerciseName: String?, fallbackDisplayName: String = ""): String {
        val cleaned = stripDetails(rawExerciseName.orEmpty())
        if (cleaned.isNotEmpty()) {
            for (rule in canonicalRules) {
                if (rule.regex.containsMatchIn(cleaned)) {
                    return rule.canonicalName
                }
            }
            val simplified = stripLeadingModifiers(cleaned)
            if (simplified.isNotEmpty()) {
                return simplified
            }
            return cleaned
        }

        val fallback = fallbackDisplayName
            .replace(Regex("_\\d+$"), "")
            .trim()
        return fallback.ifEmpty { "미분류" }
    }

    private fun stripDetails(raw: String): String {
        var s = raw.trim()
        if (s.isEmpty()) return ""
        // Remove parenthetical details like "(패럴렐/뉴트럴 그립, ...)"
        s = s.replace(Regex("\\([^)]*\\)"), " ")
        // Remove suffix notes after em-dash/en-dash like "— 정점 수축 아이소메트릭 홀드"
        val dashIdx = s.indexOfFirst { it == '—' || it == '–' }
        if (dashIdx > 0) {
            s = s.substring(0, dashIdx)
        }
        val spacedHyphenIdx = s.indexOf(" - ")
        if (spacedHyphenIdx > 0) {
            s = s.substring(0, spacedHyphenIdx)
        }
        return s.replace(Regex("\\s+"), " ").trim()
    }

    private fun stripLeadingModifiers(input: String): String {
        var current = input.trim()
        var changed = true
        while (changed) {
            changed = false
            for (pattern in leadingModifiers) {
                val next = pattern.replaceFirst(current, "").trim()
                if (next != current && next.isNotEmpty()) {
                    current = next
                    changed = true
                }
            }
        }
        return current
    }
}
