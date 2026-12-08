package com.weighttrainer.app

import com.weighttrainer.app.data.CsvParser
import com.weighttrainer.app.data.NaturalOrderComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.text.Normalizer

class CsvParserTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun parsesBomAndMultilineQuotedFields() {
        val sampleCsv = "\uFEFF분류 폴더,파일명,원본 파일명,기구명,운동이름,운동부위,운동방법,자세 수정 및 주의할 점\r\n" +
            "하체,가자미근_01.mp4,2026_08_12 09_45 (2).mp4,프리웨이트,\"시티드 원판 카프 레이즈\",\"메인: 가자미근(Soleus)\r\n" +
            "협응근: 비복근\",\"• 세팅: 벤치 끝에 앉는다.\r\n" +
            "• 동작: 뒤꿈치를 들어 올린다.\",\"• 이완 가동범위 부재\r\n" +
            "• 반동성 템포 주의\"\r\n" +
            "기타,상완삼두근_01.mp4,2026_07_24.mp4,바벨,\"클로즈 그립 벤치프레스\",\"메인: 상완삼두근\",\"• 세팅: 좁게 잡는다.\",\"• 정점 \"\"풀 락아웃\"\" 주의\""

        val index = CsvParser.parseText(sampleCsv)
        assertEquals(2, index.size)

        val calf = index.find("하체", "가자미근_01.mp4")
        assertNotNull(calf)
        assertEquals("메인: 가자미근(Soleus)\n협응근: 비복근", calf!!.targetMuscles)
        assertTrue(calf.method.contains("• 세팅: 벤치 끝에 앉는다."))
        assertTrue(calf.postureCorrections.contains("• 반동성 템포 주의"))

        // Cross-folder fallback: video moved from 기타 -> 가슴
        val triceps = index.find("가슴", "상완삼두근_01.mp4")
        assertNotNull(triceps)
        assertEquals("메인: 상완삼두근", triceps!!.targetMuscles)
        assertEquals("• 정점 \"풀 락아웃\" 주의", triceps.postureCorrections)
    }

    @Test
    fun matchesNfdNormalizedKoreanFilenames() {
        val sampleCsv = "분류 폴더,파일명,원본 파일명,기구명,운동이름,운동부위,운동방법,자세 수정 및 주의할 점\n" +
            "등,광배근 상부_01.mp4,orig.mp4,머신,하이 로우,광배근 상부,당긴다,어깨 고정"

        val index = CsvParser.parseText(sampleCsv)
        val nfdFolder = Normalizer.normalize("등", Normalizer.Form.NFD)
        val nfdFile = Normalizer.normalize("광배근 상부_01.mp4", Normalizer.Form.NFD)

        val found = index.find(nfdFolder, nfdFile)
        assertNotNull(found)
        assertEquals("광배근 상부", found!!.targetMuscles)
    }

    @Test
    fun sortsVideoFilenamesNaturally() {
        val names = listOf("광배근_10.mp4", "광배근_02.mp4", "광배근_01.mp4", "광배근_3.mp4")
        val sorted = names.sortedWith(NaturalOrderComparator)
        assertEquals(listOf("광배근_01.mp4", "광배근_02.mp4", "광배근_3.mp4", "광배근_10.mp4"), sorted)
    }

    @Test
    fun updatesExistingAndAppendsNewRowsPreservingBomAndOtherColumns() {
        val csvFile = File(tempFolder.root, "report.csv")
        csvFile.writeText(
            "\uFEFF분류 폴더,파일명,원본 파일명,기구명,운동이름,운동부위,운동방법,자세 수정 및 주의할 점\r\n" +
                "가슴,대흉근_01.mp4,orig1.mp4,바벨,벤치프레스,대흉근,원래 방법,원래 자세\r\n" +
                "등,광배근_01.mp4,orig2.mp4,머신,하이 로우,광배근,등 방법,등 자세",
            Charsets.UTF_8
        )

        CsvParser.updateExerciseInfo(
            csvFile = csvFile,
            folderName = "가슴",
            fileName = "대흉근_01.mp4",
            targetMuscles = "대흉근 (중부, 상부)",
            method = "• 수정 방법 1\n• \"천천히\" 내리기",
            postureCorrections = "• 수정된 자세 포인트"
        )

        // Appending a brand-new row not previously in CSV
        CsvParser.updateExerciseInfo(
            csvFile = csvFile,
            folderName = "어깨",
            fileName = "신규_01.mp4",
            targetMuscles = "측면 삼각근",
            method = "사이드 레터럴 레이즈",
            postureCorrections = "승모근 힘 빼기"
        )

        // Verify UTF-8 BOM is preserved
        val bytes = csvFile.readBytes()
        assertEquals(0xEF.toByte(), bytes[0])
        assertEquals(0xBB.toByte(), bytes[1])
        assertEquals(0xBF.toByte(), bytes[2])

        val reloaded = CsvParser.parseFile(csvFile)
        assertEquals(3, reloaded.size)

        val updated = reloaded.find("가슴", "대흉근_01.mp4")!!
        assertEquals("orig1.mp4", updated.originalFileName)
        assertEquals("바벨", updated.equipment)
        assertEquals("벤치프레스", updated.exerciseName)
        assertEquals("대흉근 (중부, 상부)", updated.targetMuscles)
        assertEquals("• 수정 방법 1\n• \"천천히\" 내리기", updated.method)
        assertEquals("• 수정된 자세 포인트", updated.postureCorrections)

        val untouched = reloaded.find("등", "광배근_01.mp4")!!
        assertEquals("등 자세", untouched.postureCorrections)

        val appended = reloaded.find("어깨", "신규_01.mp4")!!
        assertEquals("측면 삼각근", appended.targetMuscles)
        assertEquals("승모근 힘 빼기", appended.postureCorrections)
    }

    @Test
    fun deletesMatchingCsvRowIncludingCrossFolderFallback() {
        val csvFile = File(tempFolder.root, "report_del.csv")
        csvFile.writeText(
            "\uFEFF분류 폴더,파일명,원본 파일명,기구명,운동이름,운동부위,운동방법,자세 수정 및 주의할 점\r\n" +
                "가슴,대흉근_01.mp4,o1.mp4,바벨,벤치1,대흉근,방법1,자세1\r\n" +
                "기타,상완삼두근_01.mp4,o2.mp4,바벨,삼두1,삼두근,방법2,자세2\r\n" +
                "등,광배근_01.mp4,o3.mp4,머신,로우1,광배근,방법3,자세3",
            Charsets.UTF_8
        )

        // Delete video moved into 가슴 while CSV says 기타
        val deleted = CsvParser.deleteExerciseRow(csvFile, "가슴", "상완삼두근_01.mp4")
        assertTrue(deleted)

        val notFound = CsvParser.deleteExerciseRow(csvFile, "가슴", "없는파일.mp4")
        assertFalse(notFound)

        val reloaded = CsvParser.parseFile(csvFile)
        assertEquals(2, reloaded.size)
        assertNotNull(reloaded.find("가슴", "대흉근_01.mp4"))
        assertNull(reloaded.find("가슴", "상완삼두근_01.mp4"))
        assertNotNull(reloaded.find("등", "광배근_01.mp4"))
    }

    @Test
    fun renamesExerciseGroupAndVideoMetadataPreservingCustomGroupVerbatim() {
        val csvFile = File(tempFolder.root, "report_rename.csv")
        csvFile.writeText(
            "\uFEFF분류 폴더,파일명,원본 파일명,기구명,운동이름,운동부위,운동방법,자세 수정 및 주의할 점\r\n" +
                "등,광배근_01.mp4,o1.mp4,머신,시티드 머신 와이드 그립 로우 (오버핸드),메인: 광배근,방법1,자세1\r\n" +
                "어깨,후면_01.mp4,o2.mp4,머신,시티드 머신 리어 델트 와이드 로우,메인: 후면 삼각근,방법2,자세2",
            Charsets.UTF_8
        )

        // Bulk rename group -> custom name containing "와이드" + "로우" must stay verbatim!
        CsvParser.renameExerciseGroup(
            csvFile = csvFile,
            targets = listOf("등" to "광배근_01.mp4", "어깨" to "후면_01.mp4"),
            newGroupName = "와이드 그립 등 로우"
        )

        val afterGroupRename = CsvParser.parseFile(csvFile)
        val g1 = afterGroupRename.find("등", "광배근_01.mp4")!!
        val g2 = afterGroupRename.find("어깨", "후면_01.mp4")!!
        assertEquals("와이드 그립 등 로우", g1.customExerciseGroup)
        assertEquals("와이드 그립 등 로우", g2.customExerciseGroup)
        assertEquals("시티드 머신 와이드 그립 로우 (오버핸드)", g1.exerciseName)

        // Individual video filename + exercise name update
        CsvParser.updateVideoMetadata(
            csvFile = csvFile,
            folderName = "등",
            oldFileName = "광배근_01.mp4",
            newFileName = "등_로우_수정.mp4",
            exerciseName = "원암 덤벨 로우",
            customGroupName = "원암 덤벨 로우"
        )

        val afterVideoEdit = CsvParser.parseFile(csvFile)
        assertNull(afterVideoEdit.find("등", "광배근_01.mp4"))
        val edited = afterVideoEdit.find("등", "등_로우_수정.mp4")!!
        assertEquals("원암 덤벨 로우", edited.exerciseName)
        assertEquals("원암 덤벨 로우", edited.customExerciseGroup)
        assertEquals("방법1", edited.method)
        assertEquals("자세1", edited.postureCorrections)
    }

    @Test
    fun parsesLocalPtReportIfPresent() {
        val localCsv = File("../PT 영상/sorted_report_20261127_174408.csv")
        if (!localCsv.exists()) return

        val index = CsvParser.parseFile(localCsv)
        assertTrue("Expected at least 50 CSV entries, got ${index.size}", index.size >= 50)

        val chest = index.find("가슴", "대흉근 상부_01.mp4")
        assertNotNull(chest)
        assertTrue(chest!!.targetMuscles.contains("대흉근"))
        assertTrue(chest.method.isNotBlank())
        assertTrue(chest.postureCorrections.isNotBlank())

        val movedTriceps = index.find("가슴", "상완삼두근_01.mp4")
        assertNotNull(movedTriceps)
        assertTrue(movedTriceps!!.targetMuscles.contains("상완삼두근"))
    }
}
