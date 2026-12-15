# Player and Staff System

## 1. Pemain

Setiap pemain mempunyai identitas, negara, tanggal lahir, status kewarganegaraan, role, atribut, hero pool, kontrak, riwayat, kondisi, kepribadian, dan hubungan.

### Atribut

Kelompok atribut:
- Mechanical: micro, execution, reaction, precision.
- Tactical: map awareness, rotation, decision making, objective reading.
- Teamplay: communication, coordination, adaptability.
- Mental: composure, consistency, confidence, discipline.
- Specialized: atribut khusus role dan gaya bermain.

Semua atribut memakai skala 1–100. Nilai aktual dan potensi harus terpisah. UI boleh menampilkan estimasi/scouting uncertainty.

## 2. Role dan komposisi

Role utama dan sekunder tersedia. Role sekunder memiliki penalti efektivitas. Komposisi roster bebas, tetapi sistem memberi warning saat role coverage tidak ideal. Warning bukan larangan otomatis kecuali regulasi kompetisi memerintahkan.

## 3. First team dan academy

- First team roster: 6–10.
- Academy roster: 6–10.
- Academy player age: 13–19.
- Promotion to first team: minimum age 16.
- Academy wajib mempunyai staf sendiri.
- Pemain dapat tampil untuk dua tim hanya bila regulasi kompetisi dan registration eligibility mengizinkan.
- Promosi dapat dilakukan kapan saja jika syarat usia dan registrasi terpenuhi.

## 4. Regeneration

Pool regen harus menghindari duplikasi lintas kompetisi. Target distribusi:
- 90% negara lokal liga tempat regen dihasilkan,
- 7% negara yang sudah memiliki kompetisi profesional,
- 3% negara tanpa liga profesional.

Jika pool kandidat kecil, engine menggunakan weighted fallback dan mencatat deviasi distribusi. Distribusi tidak boleh menghasilkan identitas palsu yang meniru orang nyata.

## 5. Perkembangan dan penurunan

Perkembangan dipengaruhi usia, potential, coaching, training quality, match experience, motivation, morale, fatigue, health, personality, dan environment. Penurunan dapat dipicu usia, kurang latihan, kondisi, performa, motivasi, atau cedera. Hindari kurva usia tunggal yang berlaku untuk semua pemain.

## 6. Kondisi dan kesehatan

Modelkan fatigue, morale, motivation, confidence, burnout, dan health status sebagai state terpisah. Efeknya harus terukur, dapat dijelaskan, dan tidak menghasilkan penalti ekstrem dari satu event acak.

## 7. Hero database

Hero memiliki role, difficulty, karakteristik gameplay, kekuatan early/mid/late, teamfight, objective ability, counter, synergy, dan meta fit. Nama/ikon/visual resmi hanya digunakan jika hak penggunaan tersedia. Default legal-safe dapat menggunakan nama dan aset orisinal yang tidak membingungkan pengguna sebagai aset resmi.

## 8. Retirement

Pensiun permanen. Setelah pensiun, pemain tidak dapat kembali menjadi pemain aktif. Mereka dapat beralih ke coaching, analyst, scouting, management, content/media, atau peran lain sesuai atribut dan minat.

## 9. Dual citizenship dan naturalisasi

Simpan citizenship history, residency, nationality change date, eligibility status, dan rule evidence. Eligibility dihitung oleh competition rule package resmi. Tidak boleh mengasumsikan pemain otomatis bebas slot import hanya karena mempunyai dua paspor.

## 10. Staff

Jenis staf:
- head coach,
- assistant coach,
- analyst,
- scout,
- performance coach,
- team manager,
- GM (user/AI role).

Staff memiliki skill, specialization, personality, reputation, contract, salary, workload, relationship, and performance. Academy wajib memiliki staf sendiri. Staf first team dan academy tidak boleh dianggap shared tanpa keputusan/aturan eksplisit.

## 11. Chemistry

Chemistry dipengaruhi:
- durasi bermain/berlatih bersama,
- komunikasi,
- personality compatibility,
- hubungan individu,
- hasil pertandingan,
- konflik dan penyelesaian,
- perubahan roster.

Chemistry memengaruhi koordinasi dan konsistensi, bukan menggantikan atribut individu.
