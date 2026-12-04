package com.weighttrainer.app

import com.weighttrainer.app.data.BodyPartClassifier
import org.junit.Assert.assertEquals
import org.junit.Test

class BodyPartClassifierTest {

    @Test
    fun extractsMultipleBodyPartsStrictlyFromMainLineIgnoringSynergists() {
        // Main has 대흉근 + 삼각근 -> both 가슴 and 어깨
        assertEquals(
            listOf("가슴", "어깨"),
            BodyPartClassifier.extractBodyParts(
                "메인: 대흉근(상부), 전면 삼각근\n협응근: 상완삼두근, 전거근",
                fallbackFolder = "가슴"
            )
        )

        // Main has 대흉근 only, synergist has 전면 삼각근 & 상완삼두근 -> 가슴 ONLY!
        assertEquals(
            listOf("가슴"),
            BodyPartClassifier.extractBodyParts(
                "메인: 대흉근(중부)\n협응근: 전면 삼각근, 상완삼두근, 전거근",
                fallbackFolder = "가슴"
            )
        )

        // Main has 대흉근 + 상완삼두근 -> 가슴 and 팔
        assertEquals(
            listOf("가슴", "팔"),
            BodyPartClassifier.extractBodyParts(
                "메인: 대흉근(내측·중부), 상완삼두근\n협응근: 전면 삼각근",
                fallbackFolder = "가슴"
            )
        )

        // Main has 광배근 + 중·하부 승모근 -> 등 and 승모
        assertEquals(
            listOf("등", "승모"),
            BodyPartClassifier.extractBodyParts(
                "메인: 광배근(상부), 대원근, 중·하부 승모근\n협응근: 능형근, 후면 삼각근, 상완이두근",
                fallbackFolder = "등"
            )
        )

        // Main has 중·상부 승모근, 능형근, 후면 삼각근 -> 등, 어깨, 승모
        assertEquals(
            listOf("등", "어깨", "승모"),
            BodyPartClassifier.extractBodyParts(
                "메인: 중·상부 승모근, 능형근, 후면 삼각근\n협응근: 광배근(상부), 대원근, 상완이두근",
                fallbackFolder = "승모"
            )
        )

        // Lower body muscles -> 하체
        assertEquals(
            listOf("하체"),
            BodyPartClassifier.extractBodyParts(
                "메인: 햄스트링(대퇴이두근, 반건양근, 반막양근)\n협응근: 비복근, 슬와근",
                fallbackFolder = "하체"
            )
        )
    }

    @Test
    fun fallsBackToFolderNameWhenCsvInfoMissing() {
        assertEquals(
            listOf("기타"),
            BodyPartClassifier.extractBodyParts(null, fallbackFolder = "기타")
        )
        assertEquals(
            listOf("하체"),
            BodyPartClassifier.extractBodyParts("", fallbackFolder = "하체")
        )
    }
}
