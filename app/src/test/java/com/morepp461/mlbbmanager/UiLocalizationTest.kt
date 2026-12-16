package com.morepp461.mlbbmanager

import org.junit.Assert.assertEquals
import org.junit.Test

class UiLocalizationTest {
    @Test
    fun englishCareerUsesEnglishCopy() {
        assertEquals("Choose an active organization", localizeUiText("Pilih organisasi aktif", "en"))
        assertEquals("CREATE CAREER", localizeUiText("CREATE CAREER", "en"))
    }

    @Test
    fun indonesianCareerUsesIndonesianCopy() {
        assertEquals("BUAT KARIER", localizeUiText("CREATE CAREER", "id"))
        assertEquals("Pilih organisasi aktif", localizeUiText("Pilih organisasi aktif", "id"))
        assertEquals("Hasil: 2 - 1", localizeUiText("Result: 2 - 1", "id"))
    }

    @Test
    fun unsupportedFutureLocaleFallsBackToEnglish() {
        assertEquals("CREATE CAREER", localizeUiText("CREATE CAREER", "ms"))
    }
}
