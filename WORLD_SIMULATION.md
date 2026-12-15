# World Simulation

## 1. Tujuan

Menciptakan ekosistem esports yang hidup tanpa memerlukan pemain mengendalikan seluruh organisasi. Semua organisasi aktif dikelola AI, memiliki tujuan, anggaran, filosofi rekrutmen, dan tingkat toleransi risiko.

## 2. Entitas dunia

- organisasi dan pemilik,
- first team dan academy,
- pemain dan staf,
- liga dan kompetisi,
- sponsor,
- fasilitas,
- negara/region,
- federasi dan tim nasional,
- berita, rivalitas, penghargaan, dan sejarah.

## 3. Profil AI organisasi

Setiap organisasi mempunyai parameter:
- transfer aggressiveness,
- youth development preference,
- superstar preference,
- financial conservatism,
- coach stability,
- academy investment,
- risk tolerance,
- domestic/import preference,
- board patience.

Parameter ini memengaruhi keputusan tetapi tidak boleh menghasilkan perilaku deterministik yang mudah dieksploitasi.

## 4. Siklus simulasi

Simulasi berjalan dalam tick kalender:
1. proses kontrak, tenggat, dan status pemain;
2. proses latihan, kondisi, perkembangan, dan morale;
3. proses scouting dan transfer;
4. proses scrim;
5. proses kompetisi dan pertandingan;
6. proses keuangan dan sponsor;
7. proses board/owner;
8. proses berita dan reputasi;
9. simpan snapshot dan event sejarah.

Tick dapat dipadatkan ketika pemain melompati hari/minggu. Hasil harus sama dengan simulasi langkah demi langkah untuk seed dan input yang sama.

## 5. Organisasi baru, akuisisi, dan pembubaran

AI dapat membentuk organisasi baru jika ada ruang ekosistem dan parameter ekonomi mendukung. Organisasi dapat diakuisisi. Nama baru boleh menggabungkan identitas lama, misalnya pola `Nama Baru + Nama Lama`, sambil mempertahankan identitas historis. Riwayat pemilik, nama, prestasi, dan roster harus dipertahankan.

GM pemain tidak dapat melakukan transaksi jual/beli organisasi. Owner/AI dapat melakukannya.

## 6. Kebangkrutan dan slot

Organisasi yang bangkrut dapat dibubarkan atau direstrukturisasi sesuai aturan dunia. Pemain/staf menjadi free agent sesuai ketentuan kontrak dan hukum/aturan kompetisi yang dibundel. Slot profesional diberikan kepada organisasi pengganti yang memenuhi syarat. Aturan afiliasi mencegah satu kepemilikan menguasai slot yang dilarang.

## 7. News center

Berita dibentuk dari event yang benar-benar terjadi:
- hasil pertandingan,
- transfer dan rumor,
- pengumuman roster,
- cedera/ketidakhadiran,
- perubahan staf,
- konflik,
- sponsor,
- keuangan,
- pemilik/akuisisi,
- penghargaan dan rekor.

Rumor harus memiliki tingkat kepercayaan dan tidak ditampilkan sebagai fakta. Artikel berita tidak boleh mengubah fakta historis.

## 8. Rivalitas

Rivalitas dapat berupa:
- permanen: berasal dari sejarah nyata yang terdokumentasi dan dikurasi;
- dinamis: berkembang karena final, pertemuan, transfer, perebutan gelar, atau konflik.

Skor rivalitas mempertimbangkan frekuensi pertemuan, kepentingan pertandingan, hasil, final, perpindahan pemain, dan intensitas komunitas. Rivalitas permanen tidak hilang hanya karena beberapa season tanpa pertemuan.

## 9. Sejarah dan Hall of Fame

Simpan event penting secara append-only:
- hasil kompetisi,
- gelar,
- penghargaan,
- rekor,
- transfer,
- pergantian nama/owner,
- karier pemain/staf/GM,
- rivalitas.

Hall of Fame memiliki kriteria yang dapat dijelaskan dan tidak hanya berdasarkan satu statistik.

## 10. Kinerja dan determinisme

Setiap event simulasi menggunakan random seed yang disimpan. Dengan seed, versi engine, input, dan urutan event yang sama, hasil harus dapat direproduksi. Ketidakpastian berasal dari distribusi terkontrol, bukan random murni tanpa dasar.
