# Competition System

## 1. Prinsip

Kompetisi mengikuti format dan slot yang ditentukan database resmi yang dibundel dengan game. Community database tidak boleh mengubah aturan kompetisi atau jumlah slot. Perubahan dunia nyata ditangani melalui update resmi game berikutnya.

## 2. Cakupan

Database awal mencakup kompetisi profesional dan internasional MLBB yang relevan dan dapat diverifikasi: liga regional/MPL, MDL/development leagues, MSC, M Series, Esports World Cup, Games of the Future, IESF, SEA Games, invitational, dan turnamen lain yang memenuhi standar data.

Tidak semua event harus aktif pada setiap season; kalender mengikuti konfigurasi season dalam database.

## 3. Struktur format

Competition definition harus mendukung:
- regular season,
- group stage,
- round robin,
- single/double elimination,
- upper/lower bracket,
- playoffs,
- grand final,
- BO series per stage,
- tie-breaker,
- map/game scoring,
- qualification slots,
- roster registration windows,
- import restrictions,
- eligibility.

Format disimpan sebagai konfigurasi resmi yang versioned, bukan hard-coded ke UI.

## 4. Liga dan relegasi

Tidak ada promosi/degradasi. Liga profesional memiliki slot tetap sesuai konfigurasi. Kompetisi komunitas/semi-pro menjadi wadah pengembangan pemain muda dan tidak menjadi jalur kualifikasi regional.

## 5. Slot pengganti

Jika organisasi keluar/bangkrut, replacement candidate harus:
- memenuhi eligibility,
- tidak melanggar batas afiliasi/ownership,
- memenuhi kriteria liga/region,
- ditentukan oleh proses yang konsisten dan dapat dijelaskan.

Contoh prinsip: tim akademi dari organisasi yang sudah memiliki tim di liga yang sama tidak otomatis eligible untuk mengambil slot jika aturan afiliasi melarangnya.

## 6. Kalender

- Kalender global mengikuti kompetisi yang disertakan.
- Jadwal pertandingan profesional umumnya Jumat–Minggu, kecuali event khusus.
- Scrim umumnya Selasa–Rabu.
- Kalender menyimpan tanggal, zona waktu, venue/region jika relevan, stage, registration deadline, dan event.

## 7. Tim nasional

Mendukung pemanggilan pemain, staff selection, national coach, camp, roster registration, dan kompetisi tim nasional. Eligibility mengikuti aturan kewarganegaraan dan naturalisasi negara terkait.

## 8. Data format

Setiap competition package memiliki:
- competition_id,
- region_id,
- season_id,
- format_version,
- stage definitions,
- schedule template,
- slot configuration,
- qualification rules,
- roster rules,
- import/eligibility rules,
- source provenance,
- effective dates.

## 9. Update dan kompatibilitas

Update game dapat menyediakan competition package baru. Save lama tetap memakai snapshot aturan yang sudah digunakan saat career dimulai, kecuali migrasi resmi secara eksplisit disediakan. Jangan mengubah bracket atau slot pada career yang sedang berjalan secara diam-diam.
