package com.weighttrainer.app.data

object BodyPartClassifier {

    private data class BodyPartRule(
        val partName: String,
        val pattern: Regex
    )

    private val preferredOrder = listOf(
        "가슴",
        "등",
        "어깨",
        "승모",
        "하체",
        "팔",
        "코어"
    )

    private val rules = listOf(
        BodyPartRule(
            partName = "가슴",
            pattern = Regex("대흉근|소흉근|흉근|가슴")
        ),
        BodyPartRule(
            partName = "등",
            pattern = Regex("광배근|대원근|능형근|척추기립근|기립근")
        ),
        BodyPartRule(
            partName = "어깨",
            pattern = Regex("삼각근|어깨|회전근개|극상근|극하근|견갑하근|소원근")
        ),
        BodyPartRule(
            partName = "승모",
            pattern = Regex("승모근|승모")
        ),
        BodyPartRule(
            partName = "하체",
            pattern = Regex(
                "대퇴사두|사두근|대퇴직근|외측광근|내측광근|중간광근|" +
                    "햄스트링|대퇴이두|반건양근|반막양근|" +
                    "둔근|대둔근|중둔근|소둔근|" +
                    "내전근|가자미근|비복근|종아리|전경골근|장요근|하체|허벅지|엉덩이"
            )
        ),
        BodyPartRule(
            partName = "팔",
            pattern = Regex("삼두|(?<!대퇴)이두|상완근|상완요골근|전완")
        ),
        BodyPartRule(
            partName = "코어",
            pattern = Regex("복직근|복횡근|복사근|복근|코어")
        )
    )

    /**
     * Extracts body-part categories strictly from the "메인:" (primary muscles) section
     * of the CSV `운동부위` column. Falls back to [fallbackFolder] when CSV info is absent
     * or no main muscle keyword is matched.
     */
    fun extractBodyParts(targetMusclesText: String?, fallbackFolder: String): List<String> {
        val mainSection = extractMainSection(targetMusclesText.orEmpty())
        if (mainSection.isNotEmpty()) {
            val matched = rules
                .filter { rule -> rule.pattern.containsMatchIn(mainSection) }
                .map { it.partName }
            if (matched.isNotEmpty()) {
                return matched
            }
        }
        val cleanFallback = fallbackFolder.trim().ifEmpty { "기타" }
        return listOf(cleanFallback)
    }

    internal fun extractMainSection(rawText: String): String {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return ""

        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return ""

        val mainStartIdx = lines.indexOfFirst { line ->
            line.startsWith("메인") || line.startsWith("주동근")
        }

        val collected = StringBuilder()
        if (mainStartIdx >= 0) {
            val firstLine = lines[mainStartIdx]
            val afterColon = firstLine.substringAfter(':', firstLine).trim()
            collected.append(afterColon)
            for (i in (mainStartIdx + 1) until lines.size) {
                val line = lines[i]
                if (isSecondarySectionHeader(line)) break
                collected.append(' ').append(line)
            }
        } else {
            for (line in lines) {
                if (isSecondarySectionHeader(line)) break
                collected.append(' ').append(line)
            }
        }

        return collected.toString().trim()
    }

    private fun isSecondarySectionHeader(line: String): Boolean {
        return line.startsWith("협응근") ||
            line.startsWith("보조근") ||
            line.startsWith("안정근") ||
            line.startsWith("길항근") ||
            line.contains(':')
    }

    fun sortOrderKey(bodyPartName: String): Int {
        val idx = preferredOrder.indexOf(bodyPartName)
        return if (idx >= 0) idx else preferredOrder.size
    }
}
