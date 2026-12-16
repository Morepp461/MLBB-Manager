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
    
    @Test
    fun dynamicLabelsAreLocalizedForBothLanguages() {
        assertEquals("PEMAIN YANG MEMENUHI SYARAT • 12", localizeUiText("ELIGIBLE PLAYERS • 12", "id"))
        assertEquals("NATIONAL SQUAD • Indonesia", localizeUiText("SKUAD NASIONAL • Indonesia", "en"))
        assertEquals("Pensiunkan Player A", localizeUiText("Retire Player A", "id"))
        assertEquals("AUTOSAVE: DAILY", localizeUiText("SIMPAN OTOMATIS: DAILY", "en"))
        assertEquals("▌ SAVE", localizeUiText("▌ SAVES", "id"))
        assertEquals("   DUNIA & KEUANGAN", localizeUiText("   WORLD & FINANCE", "id"))
        assertEquals("Hasil: 2 - 1", localizeUiText("Result: 2 - 1", "id"))
    }
}
