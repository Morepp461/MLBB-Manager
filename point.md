# point.md — Sumber Kebenaran MLBB Manager

**Versi baseline:** 1.0  
**Status:** Final untuk ruang lingkup keputusan yang telah dikonfirmasi  
**Urutan prioritas:** Keputusan produk di dokumen ini > dokumen sistem > rekomendasi implementasi.

## 1. Identitas produk

- Nama: **MLBB Manager**.
- Genre: realistic esports management simulation, menggabungkan kedalaman manajemen Football Manager dengan ekosistem Mobile Legends: Bang Bang.
- Peran pemain: selalu **General Manager (GM)**.
- Platform: aplikasi Android native.
- Orientasi: landscape wajib.
- UI: satu model UI, modern esports dashboard dengan informasi padat.
- Distribusi awal: APK instalasi langsung melalui Google Drive. Google Play dapat dipertimbangkan setelahnya.
- Harga: gratis; tidak ada monetisasi.
- Bahasa MVP: Bahasa Indonesia dan English. Arsitektur harus memungkinkan penambahan bahasa.
- Operasi: offline sepenuhnya setelah instalasi. Tidak memerlukan akun. Tidak ada cloud save.
- Penyimpanan: lokal pada perangkat.

## 2. Database dan lisensi

- New career menggunakan database season terbaru yang tersedia dalam rilis game.
- Hanya tim dan pemain aktif yang dapat dipilih sebagai entitas aktif pada awal career.
- Organisasi bubar dan pemain pensiun tetap tersedia dalam sejarah.
- Cakupan sejarah dimulai dari sejarah kompetitif MLBB paling awal yang datanya dapat diverifikasi.
- Database komunitas dapat diimpor.
- Satu database aktif pada satu waktu; pengguna boleh menyimpan beberapa file database dan menggantinya.
- Community database boleh mengubah nama, atribut, organisasi, pemain, staf, kompetisi non-rule content, hero, dan data terkait.
- Community database **tidak boleh mengubah aturan kompetisi atau slot tim**.
- Aturan kompetisi dan slot dikirim melalui update resmi game.
- Logo, foto, nama, dan aset pihak ketiga tunduk pada hak cipta, merek dagang, lisensi, dan ketentuan pemiliknya.

## 3. Organisasi dan tim

- Setiap organisasi memiliki tim utama dan akademi.
- Tim utama: roster 6–10 pemain.
- Akademi: roster 6–10 pemain.
- Usia akademi: 13–19 tahun.
- Promosi dari akademi ke tim utama hanya mulai usia 16 tahun.
- Akademi wajib memiliki staf sendiri.
- Komposisi role tim utama tetap dapat dipilih bebas, tetapi game memberi peringatan jika tidak ideal.
- Organisasi dapat memiliki owner, GM, staf, fasilitas, sponsor, keuangan, sejarah, rivalitas, dan reputasi.
- Organisasi dapat muncul secara dinamis, diakuisisi, dijual, mengalami krisis, atau bubar.
- GM pemain tidak dapat menjual atau mengakuisisi organisasi.
- Owner dan AI dapat menjual/mengakuisisi organisasi.
- Pembuatan organisasi pemain memiliki dua tahap: (1) identitas, liga, slot yang digantikan; (2) roster dan staf.
- Akuisisi dapat mempertahankan atau mengganti GM.

## 4. Karier GM

- Pemain selalu menjadi GM; tidak ada career path sebagai owner atau coach.
- Career start dapat berupa bergabung dengan organisasi, membuat organisasi, atau memulai tanpa pekerjaan.
- GM memiliki usia, kewarganegaraan, latar belakang, kontrak, gaji, bonus, dan reputasi.
- Reputasi GM berbeda menurut region dan level kompetisi.
- GM dapat melamar pekerjaan, menerima beberapa tawaran, memilih tawaran, pindah organisasi, mengundurkan diri, dan dipecat.
- GM dapat menerima tawaran melatih tim nasional.
- Empat tingkat kesulitan: Noob, Medium, Proplayer, God.
- GM menentukan keputusan transfer sendiri; delegasi ke staf untuk tugas operasional bersifat opsional.
- Board/owner menetapkan target dan dapat mengubah target di tengah season.
- Kinerja buruk, target gagal, masalah finansial, dan konflik dapat memicu pemecatan.

## 5. Roster, kontrak, transfer

- Transfer window mengikuti regulasi resmi kompetisi/season yang ada di database resmi.
- Kontrak umumnya 1–6 season.
- Buyout clause dapat dinegosiasikan.
- Loan mendukung fee, wage sharing, durasi, opsi pembelian, dan larangan bermain melawan parent club jika aturan kontrak/kompetisi menetapkannya.
- Free agent, transfer permanen, loan, negosiasi, perpanjangan, dan penolakan pihak terkait didukung.
- Pemain akademi dapat dipromosikan kapan saja setelah memenuhi usia minimum dan regulasi pendaftaran.
- Pemain akademi dapat tampil di dua tim hanya jika regulasi kompetisi mengizinkan.
- Dual citizenship/naturalisasi mengikuti aturan negara dan kompetisi yang berlaku.

## 6. Staf, latihan, scrim

- Staf memiliki spesialisasi, atribut, kepribadian, reputasi, kontrak, dan performa.
- Coach, assistant coach, analyst, scout, performance coach, team manager, dan fungsi terkait tersedia.
- GM boleh mengatur program latihan atau menyerahkannya kepada coach.
- Scrim dapat diatur berdasarkan lawan, jumlah game, fokus, dan waktu.
- Tim yang diundang dapat menolak scrim.
- Tim dengan performa buruk atau reputasi scrim rendah lebih sulit memperoleh lawan.
- Chemistry dipengaruhi waktu bersama, komunikasi, kepribadian, hasil, dan hubungan.

## 7. Kendali pertandingan

- GM memilih starting five dan pemain cadangan.
- Head coach mengambil keputusan draft pick/ban.
- GM menetapkan filosofi permainan tim; coach menerjemahkan filosofi menjadi strategi dan draft.
- Tidak ada instruksi live dari GM selama pertandingan.
- Kecepatan simulasi: 1X, 2X, 5X, 10X, Instant Result.
- Semua pertandingan disimulasikan, termasuk pertandingan AI vs AI.
- Hasil ditentukan oleh simulasi berbasis kemampuan dan keadaan, dengan unsur ketidakpastian yang terkontrol.
- MVP menampilkan timeline teks dan peta animasi sederhana dengan tiga lane, jungle, turret, base, Turtle, dan Lord.
- Presentasi visual pertandingan lebih lengkap dapat menjadi pengembangan lanjutan.

## 8. Pemain dan perkembangan

- Atribut pemain meliputi mekanik, taktik, teamplay, mental, dan spesialisasi, skala 1–100.
- Role sekunder diperbolehkan dengan efektivitas lebih rendah daripada role utama.
- Pemain mempunyai hero pool, proficiency, kepribadian, motivasi, morale, confidence, fatigue, burnout, dan kondisi kesehatan.
- Atribut dapat meningkat dan menurun karena usia, latihan, kondisi, performa, motivasi, dan faktor karier.
- Pensiun bersifat permanen.
- Pensiunan dapat beralih ke karier staf/media jika memenuhi syarat.
- Regen berasal dari akademi, komunitas, semi-pro, dan jalur pengembangan lain.
- Distribusi asal regen: 90% lokal, 7% negara yang sudah memiliki kompetisi profesional, 3% negara tanpa liga profesional. Distribusi harus diimplementasikan tanpa menggandakan pemain pada pool global.

## 9. Kompetisi dan kalender

- Cakupan kompetisi profesional lintas region dan internasional.
- Format kompetisi mengikuti konfigurasi resmi yang dibundel pada versi game.
- Perubahan format real-world tidak mengubah save otomatis; perubahan ditangani dalam update game berikutnya.
- Tidak ada promosi/degradasi.
- Slot kompetisi mengikuti jumlah yang ditetapkan database resmi.
- Pengganti slot organisasi bubar harus memenuhi eligibility dan aturan afiliasi organisasi.
- Kompetisi komunitas/semi-pro disimulasikan untuk pengembangan pemain muda, bukan jalur kualifikasi regional.
- Tim nasional dan kompetisi nasional tersedia.
- Kalender global mengikuti struktur kompetisi yang dibundel.

## 10. Dunia dan sejarah

- AI mengelola tim lain secara mandiri.
- AI dapat transfer pemain, mengubah staf, mengelola keuangan, membangun akademi, dan mengambil keputusan organisasi.
- Dunia memiliki news center dinamis.
- Rivalitas dapat bersifat dinamis atau permanen berdasarkan sejarah yang tervalidasi.
- Sistem Hall of Fame dan rekor global tersedia.
- Setiap save mempunyai sejarah independen.
- Maksimum career: 30 tahun / 60 season.
- Pada season 60 kalender berhenti. Save tetap dapat dibuka untuk melihat sejarah, tetapi karier tidak dapat dilanjutkan.

## 11. Keuangan

- Seluruh nilai menggunakan USD.
- Satu global budget organisasi; tidak ada budget terpisah sebagai sistem utama.
- Tidak ada salary cap generik.
- Keuangan meliputi gaji, transfer, sponsor, hadiah, merchandise, fasilitas, akademi, operasional, utang, pinjaman, dan bunga.
- Hadiah turnamen masuk ke organisasi terlebih dahulu.
- Organisasi menetapkan persentase pembagian hadiah kepada pemain dan staf pada awal season.
- Persentase rendah dapat menurunkan motivasi; persentase terlalu tinggi dapat memicu over-motivation dan efek negatif.
- Organisasi dapat bangkrut.
- Sponsor dapat diperpanjang, dinegosiasikan, atau dihentikan.

## 12. Teknologi dan penyimpanan

- Android native UI + Rust simulation core.
- SQLite sebagai database lokal utama.
- Android 10+.
- Target perangkat low/mid/high dengan profil performa.
- Offline after install.
- Database Editor terpisah, tersedia Android dan desktop.
- Database Editor dapat mengubah seluruh konten database kecuali aturan kompetisi dan slot tim.
- Save slots jamak; autosave harian, sebelum/sesudah pertandingan, transaksi penting, saat keluar, serta opsi mingguan/dua mingguan.
- Ekspor/restore satu save tertentu sebagai ZIP.
- Checksum, atomic save, journal, dan recovery wajib.
- Aset dan historical database dapat dipisah untuk mengoptimalkan ukuran instalasi.
- Detail implementasi teknis dapat ditetapkan developer selama tidak melanggar keputusan produk.

## 13. Prioritas konflik

Jika ada konflik:
1. Keselamatan, hukum, dan lisensi.
2. Keputusan produk dalam dokumen ini.
3. Spesifikasi sistem.
4. Detail implementasi.
5. Kenyamanan atau preferensi implementasi.

## 14. Perubahan spesifikasi

Setiap perubahan harus:
- mencatat ID keputusan,
- menyebut alasan dan dampak,
- memperbarui dokumen terkait,
- menjaga kompatibilitas save atau menyediakan migrasi,
- tidak mengubah slot/aturan kompetisi melalui mod komunitas.

## 15. Aturan tahapan pengerjaan dan batch

Aturan ini mengikat seluruh proses implementasi MLBB Manager dan menjadi prioritas terhadap rencana teknis atau kebiasaan pengerjaan lain.

1. **Maksimal delapan (8) tahap pengerjaan untuk keseluruhan proyek.**
2. **Satu tahap pengerjaan = tepat satu batch pengerjaan.** Satu tahap tidak boleh dipecah menjadi beberapa batch, sub-batch, gelombang, sprint, atau paket pengerjaan terpisah.
3. Seluruh ruang lingkup satu tahap harus diselesaikan dalam batch tahap tersebut. Tugas internal boleh memiliki urutan teknis, tetapi tidak boleh diperlakukan atau dilaporkan sebagai batch terpisah.
4. Tahap harus mengikuti urutan dependensi. Tahap berikutnya baru dimulai setelah tahap sebelumnya memenuhi kriteria selesai dan checkpoint-nya didokumentasikan.
5. Jangan menambah tahap kesembilan. Jika ada pekerjaan tambahan, masukkan ke tahap yang paling relevan selama masih sesuai ruang lingkup produk. Perubahan ruang lingkup wajib dicatat sesuai Bagian 14.
6. Jangan menyatakan suatu tahap selesai hanya karena kode telah ditulis atau commit telah dibuat. Kriteria penerimaan, pengujian yang relevan, integrasi, dan dokumentasi tahap harus selesai.
7. Jangan menggabungkan beberapa tahap menjadi satu batch. Jangan pula memecah satu tahap menjadi beberapa batch hanya karena tahap tersebut besar.
8. Pengerjaan menggunakan branch kerja. Perubahan baru masuk ke `main` setelah tahap terkait lolos pemeriksaan, CI, dan QA yang relevan.

### 15.1 Delapan tahap resmi

| Tahap | Nama tahap | Ruang lingkup dan hasil akhir yang wajib tersedia |
|---|---|---|
| 1 | Fondasi aplikasi dan toolchain | Struktur Android native + Rust, build reproducible, CI, navigasi dasar, penyimpanan lokal dasar, arsitektur modul, logging dan penanganan error. |
| 2 | Database game dan data dunia | Skema SQLite final yang terversi, model domain, migrasi, validasi/import data, seed database awal yang legal dan terverifikasi, indeks serta relasi data inti. |
| 3 | Karier GM dan manajemen organisasi | Pembuatan/pemilihan career, latar belakang dan kesulitan GM, organisasi, owner/board, proses dua tahap pembuatan organisasi, slot replacement yang tervalidasi, target dan status pekerjaan GM. |
| 4 | Pemain, roster, staf, kontrak dan pengembangan | Tim utama dan akademi, validasi roster/usia/role, staf, lineup, scouting, transfer, loan, negosiasi kontrak, latihan, scrim, chemistry, atribut dan perkembangan pemain. |
| 5 | Kompetisi, kalender dan tim nasional | Kompetisi domestik, regional, internasional, komunitas/semi-pro, format dan eligibility, jadwal global, standings, bracket, hasil season, tim nasional dan kompetisi nasional. |
| 6 | Match engine, taktik dan pengalaman pertandingan | Simulasi Rust deterministik dengan uncertainty terkontrol, AI draft pick/ban, adaptasi antargame, filosofi tim, seluruh pertandingan AI vs AI, statistik, timeline dan peta pertandingan MVP serta kontrol kecepatan. |
| 7 | Simulasi dunia, keuangan, sejarah, save dan Database Editor | Operasi AI organisasi, transfer AI, ekonomi lengkap, sponsor, utang/bangkrut, berita, rivalitas, Hall of Fame, rekor, regen dan pensiun; multi-save, autosave, ZIP export/restore, checksum/recovery; Database Editor Android dan desktop dengan pembatasan aturan/slot. |
| 8 | Integrasi akhir, hardening, QA dan rilis | Integrasi seluruh sistem, lokalisasi Indonesia/English, performa dan kompatibilitas Android 10+, pengujian regresi dan simulasi jangka panjang, uji migrasi/save recovery, pemeriksaan lisensi/aset, perbaikan blocker, dokumentasi pengguna, build release APK dan verifikasi instalasi/offline. |

### 15.2 Checkpoint wajib setiap tahap

1. File `CHECKPOINTS.md` adalah catatan resmi checkpoint proyek dan wajib diperbarui setiap kali satu tahap selesai.
2. Setiap tahap memiliki satu entri checkpoint final yang mencantumkan minimal:
   - nomor dan nama tahap;
   - tanggal selesai;
   - branch dan commit SHA;
   - ringkasan hasil yang benar-benar selesai;
   - dokumen, modul, dan artefak yang dibuat/diubah;
   - pengujian yang dijalankan beserta hasilnya;
   - status CI dan QA;
   - kriteria penerimaan yang telah dipenuhi;
   - keterbatasan atau pekerjaan tertunda yang secara eksplisit berada di tahap berikutnya (bukan disamarkan sebagai selesai).
3. Checkpoint hanya berstatus **SELESAI** jika seluruh ruang lingkup tahap dan kriteria penerimaannya terpenuhi serta bukti pengujiannya tersedia.
4. Jika tahap belum memenuhi syarat, catat sebagai **DALAM PENGERJAAN** atau **TERHALANG**, bukan checkpoint selesai. Tahap berikutnya tidak boleh dimulai.
5. Checkpoint harus mencerminkan kondisi repository yang sebenarnya. Dilarang mengarang hasil test, status CI, build APK, QA, atau fitur yang belum tersedia.
6. Setelah checkpoint final dibuat, jangan mengubah riwayatnya secara diam-diam. Koreksi harus dicatat sebagai revisi checkpoint dengan alasan dan commit yang mendasarinya.
7. Setiap tahap harus memiliki commit yang dapat ditelusuri. Checkpoint dan perubahan implementasi tahap tersebut harus berada pada branch proyek dan dapat diaudit melalui Git.
8. Checkpoint tahap 8 harus menyertakan bukti build release APK dan verifikasi bahwa aplikasi dapat dipasang serta dimainkan secara offline. Jika bukti tersebut belum ada, proyek belum dinyatakan selesai.

### 15.3 Definisi selesai proyek

MLBB Manager hanya boleh dinyatakan selesai jika seluruh delapan tahap berstatus **SELESAI**, seluruh checkpoint tersedia di `CHECKPOINTS.md`, CI dan QA akhir lulus, serta artefak rilis yang diwajibkan pada Tahap 8 telah diverifikasi. Tidak boleh menggunakan istilah selesai, final, siap digunakan, atau siap rilis untuk menggambarkan proyek sebelum syarat ini terpenuhi.
