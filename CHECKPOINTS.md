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

## Format entri checkpoint final

Setiap tahap yang benar-benar selesai akan memiliki satu entri final dengan format berikut:

### Tahap N — Nama tahap

- **Status:** SELESAI
- **Tanggal selesai:**
- **Branch:**
- **Commit SHA:**
- **Hasil yang diselesaikan:**
- **Dokumen/modul/artefak yang dibuat atau diubah:**
- **Pengujian dan hasil:**
- **CI:**
- **QA dan kriteria penerimaan:**
- **Pekerjaan tersisa yang dialokasikan ke tahap berikutnya:**

Entri final hanya boleh dibuat setelah seluruh kriteria penerimaan tahap terpenuhi. Jika belum terpenuhi, status tetap DALAM PENGERJAAN atau TERHALANG dan tahap berikutnya tidak dimulai.

## Catatan awal

- Fondasi awal Android, SQLite career metadata, Rust crate, dan workflow CI sudah berada di branch kerja.
- Ini belum merupakan checkpoint Tahap 1. Build Android dan pemeriksaan QA tahap tersebut belum dinyatakan lulus.
- Tidak ada tahap yang boleh dianggap selesai hanya berdasarkan keberadaan kode atau commit.
