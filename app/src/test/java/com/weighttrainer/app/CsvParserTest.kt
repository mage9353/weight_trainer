package com.weighttrainer.app

import com.weighttrainer.app.data.CsvParser
import com.weighttrainer.app.data.NaturalOrderComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.Normalizer

class CsvParserTest {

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
    fun parsesLocalPtReportIfPresent() {
        val localCsv = java.io.File("../PT 영상/sorted_report_20261127_174408.csv")
        if (!localCsv.exists()) return

        val index = CsvParser.parseFile(localCsv)
        assertTrue("Expected at least 50 CSV entries, got ${index.size}", index.size >= 50)

        val chest = index.find("가슴", "대흉근 상부_01.mp4")
        assertNotNull(chest)
        assertTrue(chest!!.targetMuscles.contains("대흉근"))
        assertTrue(chest.method.isNotBlank())
        assertTrue(chest.postureCorrections.isNotBlank())

        // Triceps moved into 가슴 folder locally while CSV says 기타
        val movedTriceps = index.find("가슴", "상완삼두근_01.mp4")
        assertNotNull(movedTriceps)
        assertTrue(movedTriceps!!.targetMuscles.contains("상완삼두근"))
    }
}
