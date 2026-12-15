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
## Stage 3 implementation — GM Career & Organization Management

Career entry supports Take a Job, Create Organization, and Unemployed. GM identity requires a name, birth date, nationality, and primary language; background and difficulty are validated. Language proficiency is persisted in a separate language-profile table. The profile stores bounded global, home-region, and competition-tier reputation plus specialist strengths. Regional and tier reputation have separate keyed records so later world events can update each market independently.

An employed career starts with an explicit GM contract: annual salary, 1–6 season duration, signing bonus, performance bonus, and dismissal compensation. Job applications are recorded per organization; an organization decision can issue multiple expiring offers with separate contract terms. Accepting one offer closes competing offers and creates the active contract. Resignation closes the appointment without dismissal compensation. Board dismissal closes the contract and records the agreed dismissal-compensation settlement.

Organization creation has two stages:
1. Identity and league: organization name, optional local logo, independent organization country, active competition, and official replacement-slot selection.
2. Setup plan: first-team and academy roster targets (6–10 each), distinct staff plans, owner name/personality, customizable starting capital, board target, and initial GM contract.

The final confirmation persists the organization, optional local logo reference, country, owner/personality, ownership history, starting-capital profile, first-team and academy shells, board state, GM contract, and career-scoped slot replacement in one transaction. No temporary team shell is created while navigating the wizard. A replacement requires an active competition, an active slot linked to an official rule snapshot for the same competition/version, a valid SHA-256 source hash, and satisfied country/region eligibility. The career records the replaced organization without mutating the base competition rules.

Actual player registrations, player contracts, academy age validation, staff appointments, and roster role-composition checks are Stage 4 work. Stage 3 persists only the 6–10 roster capacity targets and separate staff plans; it does not invent players or staff. Starting capital is stored as a career setup value for the financial system to initialize in its later stage. Signing/performance bonus terms are stored; their payout evaluation belongs to the world/finance simulation.

Owner personality keys are Balanced, Ambitious, Patient, Strict, Investor, and Development-focused. Owner/board confidence and patience are stored per career. Board target revisions retain history, accept the actual season number, and supersede rather than overwrite the prior directive. The Board screen exposes the full directive history, including superseded targets. Expired job offers are marked EXPIRED together with their offered applications, which releases the GM to apply again to that organization. Home-region reputation updates also synchronize the manager's displayed regional score.

The generic Stage 2 seed intentionally has no licensed active competition slot definitions. The wizard therefore shows an empty state until a verified official slot/rules package is installed; it must never fabricate a slot or accept community-imported rules.
