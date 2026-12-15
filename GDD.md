# Game Design Document (GDD)

## 1. High concept

MLBB Manager adalah simulasi manajemen esports MLBB. Pemain menjalani karier sebagai General Manager dan mengelola organisasi, roster, staf, kontrak, finansial, fasilitas, hubungan internal, serta strategi jangka panjang. Dunia berjalan secara independen: tim AI berlatih, bertanding, merekrut pemain, membangun akademi, dan mengalami perubahan organisasi.

## 2. Pilar desain

1. **Authentic esports ecosystem:** liga, turnamen, kalender, dan aturan mengikuti data resmi yang dibundel.
2. **Manager agency:** pemain mengambil keputusan GM yang bermakna, tanpa mengambil alih peran owner atau coach.
3. **Living world:** pertandingan AI vs AI dan aktivitas organisasi terus disimulasikan.
4. **Long-term consequences:** keputusan keuangan, kontrak, motivasi, dan reputasi memberi konsekuensi.
5. **Offline ownership:** data dan save tersimpan lokal, tanpa akun/cloud.
6. **Readable complexity:** sistem mendalam ditampilkan lewat dashboard, inbox, laporan, dan indikator yang mudah dipahami.

## 3. Player fantasy

Pemain membangun reputasi dari GM yang belum dikenal hingga menjadi figur manajemen esports yang dihormati. Pemain dapat mengambil alih organisasi besar, menyelamatkan organisasi yang kesulitan, membangun tim baru, mengembangkan akademi, atau mengelola tim nasional.

## 4. Core loop

1. Buka dashboard dan inbox.
2. Tinjau performa, kondisi roster, keuangan, target board, berita, dan jadwal.
3. Tentukan prioritas: roster, kontrak, latihan, scouting, scrim, staf, fasilitas, sponsor.
4. Delegasikan atau tangani sendiri aktivitas.
5. Persiapkan pertandingan: starting five, filosofi, review lawan, dan coach-led draft.
6. Simulasikan pertandingan.
7. Tinjau laporan, statistik, morale, reputasi, dan dampak finansial.
8. Lanjutkan kalender sampai milestone/season berakhir.
9. Evaluasi board dan rencanakan season berikutnya.

## 5. Mode dan career start

- **Take a Job:** pilih organisasi aktif yang tersedia.
- **Create Organization:** dua tahap, identitas/slot lalu roster/staf; organisasi menggantikan slot yang dipilih.
- **Unemployed:** mulai tanpa pekerjaan dan melamar lowongan.
- Kesulitan: Noob, Medium, Proplayer, God.
- Background GM: pilihan latar belakang yang memengaruhi reputasi awal, pengetahuan, dan jaringan. Tidak boleh memberi keunggulan yang merusak keseimbangan.

## 6. Sistem utama

- Career/GM
- Organization/ownership
- First team dan academy
- Player development
- Staff and training
- Transfers and contracts
- Scouting
- Scrims
- Tactics and draft
- Match simulation
- Competition calendar
- Finance and sponsorship
- News and social/fan sentiment
- National teams
- History, Hall of Fame, records

## 7. Progression

Progress utama berlangsung melalui:
- reputasi GM dan akses pekerjaan,
- pencapaian kompetisi,
- nilai organisasi dan kesehatan finansial,
- kualitas roster/staf,
- fasilitas dan akademi,
- sejarah dan legacy.

Tidak ada level-up linear untuk GM yang menggantikan hasil karier. Perkembangan berasal dari pengalaman, performa, jaringan, dan hasil keputusan.

## 8. Career length

Maksimum 60 season / 30 tahun. Saat season ke-60 selesai, kalender tidak dapat dilanjutkan. Pengguna tetap dapat membuka save dalam mode arsip: membaca sejarah, statistik, berita, Hall of Fame, dan rekor.

## 9. Match presentation MVP

- Match timeline teks.
- Peta animasi sederhana dengan tiga lane, jungle, turret, base, Turtle, Lord.
- Kecepatan 1X, 2X, 5X, 10X, Instant Result.
- Tidak ada kontrol live GM.
- Statistik lengkap tersedia setelah pertandingan.
- Rendering map bersifat representasi strategi dan momentum, bukan replika client MLBB.

## 10. UX principles

- Landscape-first, satu model UI.
- Dashboard padat tetapi hierarkis.
- Informasi penting tidak disembunyikan di banyak modal.
- Inbox menjadi pusat keputusan dan notifikasi.
- Setiap angka penting memiliki tooltip/penjelasan.
- Peringatan roster/finansial menjelaskan konsekuensi, bukan sekadar warna.
- Tidak ada theme switcher; desain visual tunggal.
- Animasi tidak menyediakan opsi mematikan; implementasi tetap harus menjaga frame pacing dan mengurangi animasi non-esensial pada perangkat rendah.

## 11. MVP scope

MVP yang dapat dimainkan harus mencakup:
- create/load career,
- database terbaru yang disertakan,
- organisasi dan roster,
- kontrak dan transfer dasar,
- staf dan latihan dasar,
- jadwal dan kompetisi,
- draft oleh head coach,
- simulasi match dan statistik,
- finansial inti,
- inbox/news,
- save/load/autosave/recovery,
- Bahasa Indonesia dan English.

Sistem yang terlalu luas seperti ekonomi media kompleks, animasi pertandingan lebih realistis, dan ekspansi fasilitas tingkat lanjut dapat dirilis bertahap, tetapi arsitektur domain harus menghindari hard-coding yang menghalangi ekspansi.
