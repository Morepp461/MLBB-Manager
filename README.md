# MLBB Manager — Dokumentasi Final v1.0

**Status:** Baseline spesifikasi produk dan teknis  
**Platform target:** Android native, landscape, offline-first/offline-only  
**Core simulation:** Rust  
**Database lokal:** SQLite  
**Bahasa MVP:** Bahasa Indonesia dan English  
**Distribusi awal:** APK langsung melalui Google Drive  
**Dokumen otoritatif:** [`point.md`](point.md)

## Tujuan paket

Paket ini menjadi acuan desain, arsitektur, implementasi, pengujian, dan pengembangan MLBB Manager. Semua keputusan produk yang diketahui dari diskusi 1–186 dikonsolidasikan di sini. Detail teknis yang belum dipilih pengguna ditetapkan sebagai rekomendasi implementasi dan diberi label **Keputusan teknis** agar tidak disalahartikan sebagai keputusan produk.

## Dokumen

| Dokumen | Isi |
|---|---|
| `point.md` | Sumber kebenaran keputusan produk |
| `GDD.md` | Visi, loop permainan, fitur, aturan produk |
| `CAREER_SYSTEM.md` | Karier General Manager |
| `WORLD_SIMULATION.md` | Dunia dinamis, organisasi, sejarah |
| `COMPETITION_SYSTEM.md` | Liga, turnamen, kalender, kualifikasi |
| `PLAYER_AND_STAFF_SYSTEM.md` | Pemain, akademi, staf, perkembangan |
| `MATCH_ENGINE.md` | Simulasi pertandingan |
| `TACTICS_AND_DRAFT.md` | Filosofi, taktik, draft, delegasi |
| `FINANCIAL_SYSTEM.md` | Keuangan, sponsor, hadiah, utang |
| `DATABASE_SPECIFICATION.md` | SQLite, skema domain, migrasi |
| `DATABASE_EDITOR_SPEC.md` | Editor database Android dan desktop |
| `ANDROID_ARCHITECTURE.md` | Arsitektur Android + Rust |
| `UI_UX_SPECIFICATION.md` | Navigasi, layar, desain landscape |
| `SAVE_AND_BACKUP_SYSTEM.md` | Save, autosave, ZIP, recovery |
| `AI_SIMULATION_SPECIFICATION.md` | Agen AI dan simulasi dunia |
| `DATA_SOURCES_AND_LICENSING.md` | Data, provenance, hak penggunaan |
| `THIRD_PARTY_NOTICES.md` | Atribusi, lisensi, dan batas redistribusi pihak ketiga |
| `USER_GUIDE.md` | Panduan pengguna Bahasa Indonesia dan English |
| `STAGE8_RELEASE_QA.md` | Matriks acceptance dan bukti QA rilis |
| `TESTING_AND_QA.md` | Strategi kualitas dan acceptance criteria |
| `ROADMAP.md` | Tahapan pengembangan |
| `ERD.md` | Relasi entitas utama |
| `INTERNAL_API.md` | Kontrak Rust–Android dan layanan internal |
| `FLOWS.md` | Alur proses utama |

## Cara membaca

1. Mulai dari `point.md`; keputusan produk di sana mengalahkan asumsi teknis di dokumen lain.
2. Gunakan GDD dan dokumen sistem sebagai spesifikasi perilaku.
3. Gunakan dokumen teknis untuk memilih implementasi yang konsisten.
4. Jika implementasi memerlukan keputusan produk baru, hentikan perubahan yang berdampak besar dan ajukan keputusan sebelum mengubah baseline.
5. Jangan mengubah aturan kompetisi atau slot tim melalui community database. Perubahan aturan kompetisi ditangani melalui update resmi game.

## Batas kepastian data lama

Jawaban 1–155 dipulihkan dari konteks percakapan dan ringkasan keputusan yang tersedia, bukan salinan verbatim seluruh transkrip. Karena itu, dokumen ini hanya mengunci keputusan yang dapat dikonfirmasi. Hal yang belum diketahui diberi label `TBD` atau rekomendasi teknis, bukan diisi sebagai jawaban pengguna.

## Prinsip produk

- Simulasi manajemen, bukan game MOBA yang dimainkan langsung.
- Pemain selalu mengendalikan peran General Manager.
- Dunia berjalan mandiri, termasuk pertandingan AI vs AI.
- Offline setelah instalasi; tidak ada akun wajib atau cloud save.
- Simulasi harus konsisten, dapat diuji, dan dapat dipulihkan.
- Real-world data dan aset hanya digunakan jika hak penggunaan dan sumbernya jelas.
