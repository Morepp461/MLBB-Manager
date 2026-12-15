# Career System — General Manager

## 1. Peran dan batas kewenangan

Pemain selalu mengendalikan GM. GM tidak menjadi owner, coach, atau pemain. Owner/board menentukan arah kepemilikan dan target organisasi. Head coach memimpin aspek teknis pertandingan, termasuk draft. GM memilih roster pertandingan dan filosofi permainan, mengelola sumber daya, serta bertanggung jawab pada board.

## 2. Identitas GM

Profil:
- nama,
- usia,
- kewarganegaraan,
- bahasa,
- latar belakang,
- reputasi global dan regional,
- pengalaman,
- riwayat pekerjaan,
- pencapaian,
- preferensi/keahlian.

Latar belakang yang tersedia mencakup beginner, former pro, former coach, analyst, dan experienced manager. Pengaruhnya harus berupa modifier awal yang wajar, bukan jaminan sukses.

## 3. Kontrak GM

Kontrak menyimpan organisasi, tanggal mulai/akhir, gaji, bonus, target, klausul, status, dan riwayat negosiasi. Kompensasi pemecatan dihitung dari ketentuan kontrak. Bonus dapat terkait target individu/organisasi.

## 4. Reputasi

Reputasi dipisah:
- global,
- regional,
- tier kompetisi,
- bidang keahlian (roster building, finance, youth development, performance).

Reputasi diperbarui dari pencapaian, stabilitas finansial, kualitas rekrutmen, pengembangan pemain, dan kegagalan. Hasil satu season tidak boleh menjadi satu-satunya penentu.

## 5. Pekerjaan dan lamaran

- GM dapat mencari lowongan dan mengajukan lamaran.
- Organisasi mengevaluasi reputasi, pengalaman, kecocokan, ekspektasi gaji, dan kebutuhan.
- Beberapa tawaran dapat aktif bersamaan.
- GM memilih satu tawaran; menerima satu otomatis menutup/menolak tawaran lain sesuai tenggat.
- Saat unemployed, kalender tetap berjalan dan lowongan dapat muncul.
- GM dapat mengundurkan diri.
- GM yang dipecat dapat melamar pekerjaan lain seperti Football Manager.
- Pemilik baru boleh mempertahankan atau mengganti GM.

## 6. Board dan pemecatan

Board menetapkan target awal season dan dapat mengubah target di tengah season. Perubahan harus memiliki alasan dan disampaikan melalui inbox. Evaluasi mencakup:
- hasil kompetisi,
- target board,
- keuangan,
- pengembangan akademi,
- kualitas roster,
- hubungan dengan owner/board,
- kepatuhan dan stabilitas organisasi.

Pemecatan tidak boleh diblokir karena roster sedang tidak ideal. AI successor mengambil alih dan memperbaiki kondisi organisasi. Kompensasi mengikuti kontrak.

## 7. Kesulitan

- **Noob:** toleransi board lebih besar, bantuan dan penjelasan lebih banyak, AI lawan lebih konservatif.
- **Medium:** keseimbangan standar.
- **Proplayer:** ekspektasi lebih tinggi, AI lebih adaptif, kesalahan lebih mahal.
- **God:** tantangan tertinggi dan margin kesalahan kecil.

Kesulitan tidak boleh mengubah aturan kompetisi atau membuat hasil pertandingan ditentukan secara curang. Perbedaan berada pada toleransi board, kualitas keputusan AI, ekonomi, dan kompleksitas tantangan.

## 8. Delegasi

Delegasi opsional. GM dapat:
- melakukan sendiri,
- menunjuk staf,
- menggunakan rekomendasi otomatis coach/staf,
- mengambil kembali kendali kapan saja.

Setiap delegasi memiliki scope, batas anggaran, prioritas, dan log tindakan. Tindakan berisiko tinggi (kontrak besar, transfer mahal, perubahan starting five jika diaktifkan) dapat memerlukan approval GM.

## 9. Tim nasional

GM dapat ditawari posisi pelatih tim nasional. Kelayakan bergantung reputasi, pengalaman, kewarganegaraan/eligibility bila aturan memerlukan, dan keputusan federasi. Posisi ini merupakan jabatan tambahan, bukan perubahan role karier utama GM organisasi.

## 10. Arsip akhir karier

Setelah 60 season, career masuk read-only archive. Semua layar sejarah tetap tersedia. Tidak ada kalender, pertandingan, transfer, atau perubahan dunia baru.
## Stage 3 implementation — GM career and organization management

The Android implementation now supports the three career entry modes: Take a Job from an active organization, Create Organization, and Unemployed. GM profiles persist birth date/country, background, difficulty, structured global/regional/tier reputation, specialist strengths, and background-effect metadata. Initial background modifiers are deliberately bounded and stored as career data rather than hard-coded UI labels.

Employment state is career-specific. An unemployed GM can apply to active organizations; an organization decision can issue an expiring offer; the GM explicitly accepts one offer, which closes competing pending offers and creates the manager contract. Resignation updates the employment state and closes an active contract.

Organization creation is a two-step wizard:
1. Identity, competition, and official slot selection.
2. First-team and academy roster-size plans, separate staff plans, owner, and initial board target.

A replacement is accepted only when the selected slot is active and linked to an official competition-rule snapshot for the same competition. Community-imported competition rules and slot definitions are not accepted. The career records the replaced organization without mutating the base competition rules. The organization receives separate first-team and academy team records. Actual player registrations and staff appointments remain Stage 4 work; the Stage 3 wizard records the requested roster/staff plan and does not invent players or staff.

Owner, board confidence/patience, and active board target are stored per career. Changing the target supersedes the previous target instead of overwriting its history. The generic reference seed does not contain licensed active competitions or official slots, so Create Organization and Take a Job remain data-driven and show an empty state until an eligible official/community-safe dataset is installed.

