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
        assertEquals("Latihan selesai; peningkatan atribut +3", localizeUiText("Training completed; attribute gain +3", "id"))
        assertEquals("Development session gain +2", localizeUiText("Peningkatan sesi pengembangan +2", "en"))
        assertEquals("Paket dimuat ke editor Android. Periksa dan edit JSON sebelum mengimpor.", localizeUiText("Package loaded into the Android editor. Review and edit its JSON before importing.", "id"))
        assertEquals("Package loaded into the Android editor. Review and edit its JSON before importing.", localizeUiText("Paket dimuat ke editor Android. Periksa dan edit JSON sebelum mengimpor.", "en"))
        assertEquals("Tidak ada organisasi aktif yang ditetapkan untuk karier GM ini.", localizeUiText("No active organization is assigned to this GM career.", "id"))
        assertEquals("TIM NASIONAL", localizeUiText("NATIONAL TEAM", "id"))
        assertEquals("Filosofi tim diperbarui: Balanced", localizeUiText("Team philosophy updated: Balanced", "id"))
        assertEquals("Pilih pemain", localizeUiText("Select player", "id"))
        assertEquals("Mantan pelatih", localizeUiText("Former Coach", "id"))
        assertEquals("Tidak ada organisasi aktif", localizeUiText("No active organization", "id"))
        assertEquals("No active organization", localizeUiText("Tidak ada organisasi aktif", "en"))
        assertEquals("Pemain • Usia 19 • OVR 80", localizeUiText("Pemain • Age 19 • OVR 80", "id"))
    }
}
