# MLBB Manager — Checkpoint Pengerjaan

Dokumen ini adalah register resmi penyelesaian delapan tahap sesuai aturan di `point.md`.

## Status keseluruhan

- Tahap selesai: **0/8**
- Tahap aktif: **Tahap 1 — Fondasi aplikasi dan toolchain**
- Status proyek: **DALAM PENGERJAAN**
- Aturan batch: satu tahap tepat satu batch; tidak ada sub-batch atau pemecahan tahap.

## Register checkpoint

| Tahap | Nama | Status | Checkpoint |
|---|---|---|---|
| 1 | Fondasi aplikasi dan toolchain | DALAM PENGERJAAN | Belum diterbitkan |
| 2 | Database game dan data dunia | MENUNGGU | Belum diterbitkan |
| 3 | Karier GM dan manajemen organisasi | MENUNGGU | Belum diterbitkan |
| 4 | Pemain, roster, staf, kontrak dan pengembangan | MENUNGGU | Belum diterbitkan |
| 5 | Kompetisi, kalender dan tim nasional | MENUNGGU | Belum diterbitkan |
| 6 | Match engine, taktik dan pengalaman pertandingan | MENUNGGU | Belum diterbitkan |
| 7 | Simulasi dunia, keuangan, sejarah, save dan Database Editor | MENUNGGU | Belum diterbitkan |
| 8 | Integrasi akhir, hardening, QA dan rilis | MENUNGGU | Belum diterbitkan |

## Checkpoint

### Tahap 1 — Fondasi aplikasi dan toolchain

- **Status:** DALAM PENGERJAAN
- **Tanggal selesai:** Belum selesai.
- **Branch:** `feat/android-rust-foundation`
- **Commit SHA:** Akan dicatat setelah semua verifikasi selesai.
- **Hasil sementara:** Android/Kotlin/Compose shell, SQLite career metadata, Rust JNI foundation, offline manifest policy, local diagnostics, and CI test pipeline.
- **Pengujian:** Rust unit tests lulus pada run sebelumnya. Android NDK build sebelumnya gagal karena cargo-ndk dijalankan dari direktori repository root, bukan direktori crate. Workflow telah diperbaiki dan harus diverifikasi ulang.
- **CI/QA:** Belum lulus seluruhnya.
- **Kriteria penerimaan:** Belum terpenuhi sampai Android build, emulator smoke tests, dan Rust checks seluruhnya lulus.

Tahap berikutnya tidak boleh dimulai sebelum status Tahap 1 diubah menjadi SELESAI dengan bukti CI/QA.
