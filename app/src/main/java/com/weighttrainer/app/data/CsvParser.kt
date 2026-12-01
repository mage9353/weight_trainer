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

        internal fun normalizeKey(raw: String): String {
            return Normalizer.normalize(raw.trim(), Normalizer.Form.NFC).lowercase()
        }
    }
}

object CsvParser {

    private val DEFAULT_HEADERS = listOf(
        "분류 폴더",
        "파일명",
        "원본 파일명",
        "기구명",
        "운동이름",
        "운동부위",
        "운동방법",
        "자세 수정 및 주의할 점"
    )

    private data class ColumnMap(
        val folderIdx: Int,
        val fileIdx: Int,
        val origIdx: Int,
        val equipIdx: Int,
        val nameIdx: Int,
        val muscleIdx: Int,
        val methodIdx: Int,
        val postureIdx: Int
    ) {
        val maxIndex: Int
            get() = maxOf(folderIdx, fileIdx, origIdx, equipIdx, nameIdx, muscleIdx, methodIdx, postureIdx)
    }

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

        val cols = resolveColumns(rows.first())
        val entries = mutableListOf<ExerciseInfo>()
        for (i in 1 until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue
            fun cell(idx: Int): String = row.getOrNull(idx)?.trim().orEmpty()
            val fileName = cell(cols.fileIdx)
            if (fileName.isEmpty()) continue

            entries += ExerciseInfo(
                folder = cell(cols.folderIdx),
                fileName = fileName,
                originalFileName = cell(cols.origIdx),
                equipment = cell(cols.equipIdx),
                exerciseName = cell(cols.nameIdx),
                targetMuscles = cell(cols.muscleIdx),
                method = cell(cols.methodIdx),
                postureCorrections = cell(cols.postureIdx)
            )
        }
        return CsvExerciseIndex(entries)
    }

    fun updateExerciseInfo(
        csvFile: File,
        folderName: String,
        fileName: String,
        targetMuscles: String,
        method: String,
        postureCorrections: String
    ) {
        val rows = if (csvFile.exists() && csvFile.isFile) {
            val raw = csvFile.readText(Charsets.UTF_8).removePrefix("\uFEFF")
            parseRfc4180Rows(raw).map { it.toMutableList() }.toMutableList()
        } else {
            mutableListOf()
        }

        if (rows.isEmpty()) {
            rows.add(DEFAULT_HEADERS.toMutableList())
        } else {
            // Strip BOM from first header cell if any
            if (rows[0].isNotEmpty()) {
                rows[0][0] = rows[0][0].removePrefix("\uFEFF")
            }
        }

        val cols = resolveColumns(rows[0])
        val minSize = maxOf(rows[0].size, cols.maxIndex + 1)
        val matchIdx = findMatchingRowIndex(rows, cols, folderName, fileName)

        if (matchIdx > 0) {
            val row = rows[matchIdx]
            while (row.size < minSize) row.add("")
            row[cols.muscleIdx] = targetMuscles.trim()
            row[cols.methodIdx] = method.trim()
            row[cols.postureIdx] = postureCorrections.trim()
        } else {
            val newRow = MutableList(minSize) { "" }
            newRow[cols.folderIdx] = folderName.trim()
            newRow[cols.fileIdx] = fileName.trim()
            newRow[cols.muscleIdx] = targetMuscles.trim()
            newRow[cols.methodIdx] = method.trim()
            newRow[cols.postureIdx] = postureCorrections.trim()
            rows.add(newRow)
        }

        writeCsvSafely(csvFile, rows)
    }

    fun deleteExerciseRow(
        csvFile: File,
        folderName: String,
        fileName: String
    ): Boolean {
        if (!csvFile.exists() || !csvFile.isFile) return false
        val raw = csvFile.readText(Charsets.UTF_8).removePrefix("\uFEFF")
        val rows = parseRfc4180Rows(raw).map { it.toMutableList() }.toMutableList()
        if (rows.size < 2) return false
        if (rows[0].isNotEmpty()) {
            rows[0][0] = rows[0][0].removePrefix("\uFEFF")
        }

        val cols = resolveColumns(rows[0])
        val normFolder = CsvExerciseIndex.normalizeKey(folderName)
        val normFile = CsvExerciseIndex.normalizeKey(fileName)
        val normBase = CsvExerciseIndex.normalizeKey(fileName.substringBeforeLast('.'))

        // Remove exact (folder, file) matches first; otherwise fallback to fileName match
        val exactIndices = (1 until rows.size).filter { i ->
            val r = rows[i]
            CsvExerciseIndex.normalizeKey(r.getOrNull(cols.folderIdx).orEmpty()) == normFolder &&
                CsvExerciseIndex.normalizeKey(r.getOrNull(cols.fileIdx).orEmpty()) == normFile
        }

        val indicesToRemove = when {
            exactIndices.isNotEmpty() -> exactIndices
            else -> {
                val fileMatches = (1 until rows.size).filter { i ->
                    CsvExerciseIndex.normalizeKey(rows[i].getOrNull(cols.fileIdx).orEmpty()) == normFile
                }
                if (fileMatches.isNotEmpty()) {
                    fileMatches
                } else {
                    (1 until rows.size).filter { i ->
                        val cellFile = rows[i].getOrNull(cols.fileIdx).orEmpty()
                        CsvExerciseIndex.normalizeKey(cellFile.substringBeforeLast('.')) == normBase
                    }
                }
            }
        }

        if (indicesToRemove.isEmpty()) return false

        val removeSet = indicesToRemove.toSet()
        val keptRows = rows.filterIndexed { index, _ -> index !in removeSet }
        writeCsvSafely(csvFile, keptRows)
        return true
    }

    private fun findMatchingRowIndex(
        rows: List<List<String>>,
        cols: ColumnMap,
        folderName: String,
        fileName: String
    ): Int {
        val normFolder = CsvExerciseIndex.normalizeKey(folderName)
        val normFile = CsvExerciseIndex.normalizeKey(fileName)
        val normBase = CsvExerciseIndex.normalizeKey(fileName.substringBeforeLast('.'))

        for (i in 1 until rows.size) {
            val r = rows[i]
            if (CsvExerciseIndex.normalizeKey(r.getOrNull(cols.folderIdx).orEmpty()) == normFolder &&
                CsvExerciseIndex.normalizeKey(r.getOrNull(cols.fileIdx).orEmpty()) == normFile
            ) {
                return i
            }
        }
        for (i in 1 until rows.size) {
            val r = rows[i]
            if (CsvExerciseIndex.normalizeKey(r.getOrNull(cols.fileIdx).orEmpty()) == normFile) {
                return i
            }
        }
        for (i in 1 until rows.size) {
            val r = rows[i]
            val cellBase = r.getOrNull(cols.fileIdx).orEmpty().substringBeforeLast('.')
            if (normBase.isNotEmpty() && CsvExerciseIndex.normalizeKey(cellBase) == normBase) {
                return i
            }
        }
        return -1
    }

    private fun resolveColumns(headerRow: List<String>): ColumnMap {
        val headers = headerRow.map { it.trim().removePrefix("\uFEFF") }
        fun colIndex(vararg names: String, fallback: Int): Int {
            for (name in names) {
                val idx = headers.indexOfFirst { it.equals(name, ignoreCase = true) }
                if (idx >= 0) return idx
            }
            return fallback
        }
        return ColumnMap(
            folderIdx = colIndex("분류 폴더", "분류폴더", fallback = 0),
            fileIdx = colIndex("파일명", fallback = 1),
            origIdx = colIndex("원본 파일명", "원본파일명", fallback = 2),
            equipIdx = colIndex("기구명", fallback = 3),
            nameIdx = colIndex("운동이름", "운동 이름", fallback = 4),
            muscleIdx = colIndex("운동부위", "운동 부위", fallback = 5),
            methodIdx = colIndex("운동방법", "운동 방법", fallback = 6),
            postureIdx = colIndex("자세 수정 및 주의할 점", "자세 수정", "주의할 점", fallback = 7)
        )
    }

    internal fun serializeRfc4180Rows(rows: List<List<String>>): String {
        val sb = StringBuilder()
        sb.append('\uFEFF') // Preserve UTF-8 BOM for Excel compatibility
        rows.forEachIndexed { rowIndex, row ->
            row.forEachIndexed { colIndex, rawCell ->
                if (colIndex > 0) sb.append(',')
                val cell = rawCell.replace("\r\n", "\n").replace("\r", "\n")
                val needsQuotes = cell.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
                if (needsQuotes) {
                    sb.append('"')
                    for (ch in cell) {
                        if (ch == '"') sb.append("\"\"") else sb.append(ch)
                    }
                    sb.append('"')
                } else {
                    sb.append(cell)
                }
            }
            if (rowIndex < rows.lastIndex) {
                sb.append("\r\n")
            }
        }
        return sb.toString()
    }

    private fun writeCsvSafely(csvFile: File, rows: List<List<String>>) {
        csvFile.parentFile?.mkdirs()
        val serialized = serializeRfc4180Rows(rows)
        val bytes = serialized.toByteArray(Charsets.UTF_8)
        val tmpFile = File(csvFile.parentFile, ".${csvFile.name}.tmp")
        tmpFile.writeBytes(bytes)
        val renamed = tmpFile.renameTo(csvFile)
        if (!renamed) {
            // Android FUSE (/sdcard) may reject renameTo over existing file
            csvFile.writeBytes(bytes)
            tmpFile.delete()
        }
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
