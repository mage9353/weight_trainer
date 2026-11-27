package com.weighttrainer.app.data

import java.io.File
import java.io.InputStream
import java.text.Normalizer

class CsvExerciseIndex(private val entries: List<ExerciseInfo>) {
    private val byFolderAndFile: Map<Pair<String, String>, ExerciseInfo>
    private val byFileName: Map<String, ExerciseInfo>
    private val byBaseName: Map<String, ExerciseInfo>

    init {
        val folderFileMap = LinkedHashMap<Pair<String, String>, ExerciseInfo>()
        val fileMap = LinkedHashMap<String, ExerciseInfo>()
        val baseMap = LinkedHashMap<String, ExerciseInfo>()
        for (entry in entries) {
            val normFolder = normalizeKey(entry.folder)
            val normFile = normalizeKey(entry.fileName)
            val normBase = normalizeKey(entry.fileName.substringBeforeLast('.'))
            if (normFile.isNotEmpty()) {
                folderFileMap[normFolder to normFile] = entry
                fileMap.putIfAbsent(normFile, entry)
                if (normBase.isNotEmpty()) {
                    baseMap.putIfAbsent(normBase, entry)
                }
            }
        }
        byFolderAndFile = folderFileMap
        byFileName = fileMap
        byBaseName = baseMap
    }

    val size: Int get() = entries.size

    fun find(folderName: String, fileName: String): ExerciseInfo? {
        val normFolder = normalizeKey(folderName)
        val normFile = normalizeKey(fileName)
        byFolderAndFile[normFolder to normFile]?.let { return it }
        byFileName[normFile]?.let { return it }
        val normBase = normalizeKey(fileName.substringBeforeLast('.'))
        return byBaseName[normBase]
    }

    companion object {
        val EMPTY = CsvExerciseIndex(emptyList())

        private fun normalizeKey(raw: String): String {
            return Normalizer.normalize(raw.trim(), Normalizer.Form.NFC).lowercase()
        }
    }
}

object CsvParser {

    fun parseFile(file: File): CsvExerciseIndex {
        if (!file.exists() || !file.isFile) return CsvExerciseIndex.EMPTY
        return file.inputStream().use { parseStream(it) }
    }

    fun parseStream(inputStream: InputStream): CsvExerciseIndex {
        val text = inputStream.bufferedReader(Charsets.UTF_8).readText()
        return parseText(text)
    }

    fun parseText(rawText: String): CsvExerciseIndex {
        val text = rawText.removePrefix("\uFEFF")
        val rows = parseRfc4180Rows(text)
        if (rows.size < 2) return CsvExerciseIndex.EMPTY

        val headers = rows.first().map { it.trim().removePrefix("\uFEFF") }
        fun colIndex(vararg names: String, fallback: Int): Int {
            for (name in names) {
                val idx = headers.indexOfFirst { it.equals(name, ignoreCase = true) }
                if (idx >= 0) return idx
            }
            return fallback
        }

        val folderIdx = colIndex("분류 폴더", "분류폴더", fallback = 0)
        val fileIdx = colIndex("파일명", fallback = 1)
        val origIdx = colIndex("원본 파일명", "원본파일명", fallback = 2)
        val equipIdx = colIndex("기구명", fallback = 3)
        val nameIdx = colIndex("운동이름", "운동 이름", fallback = 4)
        val muscleIdx = colIndex("운동부위", "운동 부위", fallback = 5)
        val methodIdx = colIndex("운동방법", "운동 방법", fallback = 6)
        val postureIdx = colIndex("자세 수정 및 주의할 점", "자세 수정", "주의할 점", fallback = 7)

        val entries = mutableListOf<ExerciseInfo>()
        for (i in 1 until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue
            fun cell(idx: Int): String = row.getOrNull(idx)?.trim().orEmpty()
            val fileName = cell(fileIdx)
            if (fileName.isEmpty()) continue

            entries += ExerciseInfo(
                folder = cell(folderIdx),
                fileName = fileName,
                originalFileName = cell(origIdx),
                equipment = cell(equipIdx),
                exerciseName = cell(nameIdx),
                targetMuscles = cell(muscleIdx),
                method = cell(methodIdx),
                postureCorrections = cell(postureIdx)
            )
        }
        return CsvExerciseIndex(entries)
    }

    internal fun parseRfc4180Rows(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()

        var inQuotes = false
        var i = 0
        val length = text.length

        while (i < length) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < length && text[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else if (ch == '\r') {
                    if (i + 1 < length && text[i + 1] == '\n') {
                        field.append('\n')
                        i += 2
                        continue
                    } else {
                        field.append('\n')
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> {
                        if (field.isEmpty()) {
                            inQuotes = true
                        } else {
                            field.append(ch)
                        }
                    }
                    ',' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < length && text[i + 1] == '\n') {
                            i++
                        }
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }

        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow)
        }

        return rows
    }
}
