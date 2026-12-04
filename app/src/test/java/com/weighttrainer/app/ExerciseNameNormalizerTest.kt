package com.weighttrainer.app

import com.weighttrainer.app.data.CsvParser
import com.weighttrainer.app.data.ExerciseNameNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExerciseNameNormalizerTest {

    @Test
    fun simplifiesSpecificCsvExerciseNamesIntoGroupedNames() {
        assertEquals(
            "하이 로우",
            ExerciseNameNormalizer.normalize("시티드 머신 하이 로우 (패럴렐/뉴트럴 그립, 사선 하향 당김 각도)")
        )
        assertEquals(
            "하이 로우",
            ExerciseNameNormalizer.normalize("시티드 머신 하이 로우 — 이완 정점 아이소메트릭 홀드/세팅 확인 (패럴렐 그립)")
        )
        assertEquals(
            "로우 로우",
            ExerciseNameNormalizer.normalize("시티드 머신 로우 로우 (패럴렐/뉴트럴 그립, 하향 사선 당김 각도)")
        )
        assertEquals(
            "시티드 로우",
            ExerciseNameNormalizer.normalize("시티드 케이블 로우 (독립 D-핸들 패럴렐/뉴트럴 그립)")
        )
        assertEquals(
            "시티드 로우",
            ExerciseNameNormalizer.normalize("시티드 머신 미드 로우 (패럴렐/뉴트럴 그립, 수평 당김 각도)")
        )
        assertEquals(
            "와이드 로우",
            ExerciseNameNormalizer.normalize("시티드 머신 와이드 그립 로우 (오버핸드 와이드 그립)")
        )
        assertEquals(
            "숄더 프레스",
            ExerciseNameNormalizer.normalize("시티드 머신 오버헤드 숄더 프레스 (와이드 오버핸드 그립)")
        )
        assertEquals(
            "숄더 프레스",
            ExerciseNameNormalizer.normalize("시티드 밴드 덤벨 숄더 프레스 (오버핸드 그립)")
        )
        assertEquals(
            "벤치프레스",
            ExerciseNameNormalizer.normalize("인클라인 바벨 벤치프레스 (와이드 오버핸드 그립)")
        )
        assertEquals(
            "벤치프레스",
            ExerciseNameNormalizer.normalize("플랫 덤벨 벤치프레스 (패럴렐/뉴트럴 그립)")
        )
        assertEquals(
            "체스트 프레스",
            ExerciseNameNormalizer.normalize("시티드 머신 인클라인 체스트 프레스 (오버핸드 그립)")
        )
        assertEquals(
            "카프 레이즈",
            ExerciseNameNormalizer.normalize("시티드 원판 카프 레이즈 (10kg 원판 부하)")
        )
        assertEquals(
            "카프 레이즈",
            ExerciseNameNormalizer.normalize("스탠딩 스텝박스 카프 레이즈 (맨몸)")
        )
        assertEquals(
            "랫 풀다운",
            ExerciseNameNormalizer.normalize("케이블 클로즈 그립 랫 풀다운 (패럴렐/뉴트럴 V-바 그립)")
        )
        assertEquals(
            "스트레이트 암 풀다운",
            ExerciseNameNormalizer.normalize("스탠딩 케이블 로프 스트레이트 암 풀다운 (패럴렐 그립)")
        )
        assertEquals(
            "스쿼트",
            ExerciseNameNormalizer.normalize("스미스 머신 백 스쿼트 (하이바 포지션)")
        )
        assertEquals(
            "레그 프레스",
            ExerciseNameNormalizer.normalize("45도 인클라인 레그 프레스 (미니 루프 밴드 어브덕션 변형)")
        )
        assertEquals(
            "리어 델트 플라이",
            ExerciseNameNormalizer.normalize("벤트오버 덤벨 리어 델트 레이즈 / 리버스 플라이 (뉴트럴 그립)")
        )
        assertEquals(
            "와이드 로우",
            ExerciseNameNormalizer.normalize("시티드 머신 리어 델트 와이드 로우 (오버핸드 와이드 그립)")
        )
    }

    @Test
    fun stripsModifiersForUnknownFutureExercises() {
        assertEquals(
            "바이셉 컬",
            ExerciseNameNormalizer.normalize("시티드 덤벨 바이셉 컬 (언더그립)")
        )
        assertEquals(
            "트라이셉스 푸시다운",
            ExerciseNameNormalizer.normalize("스탠딩 케이블 로프 트라이셉스 푸시다운 (뉴트럴)")
        )
    }

    @Test
    fun groupsLocalPtCsvCleanly() {
        val localCsv = File("../PT 영상/sorted_report_20261127_174408.csv")
        if (!localCsv.exists()) return

        val index = CsvParser.parseFile(localCsv)
        val highRow = index.find("등", "광배근 상부_01.mp4")!!
        assertEquals("하이 로우", ExerciseNameNormalizer.normalize(highRow.exerciseName))

        val shoulder1 = index.find("어깨", "전면 삼각근_01.mp4")!!
        val shoulder2 = index.find("어깨", "전면 삼각근_02.mp4")!!
        assertEquals(
            ExerciseNameNormalizer.normalize(shoulder1.exerciseName),
            ExerciseNameNormalizer.normalize(shoulder2.exerciseName)
        )
        assertTrue(ExerciseNameNormalizer.normalize(shoulder1.exerciseName) == "숄더 프레스")
    }
}
