# Match Engine Specification

## 1. Tujuan

Mensimulasikan pertandingan MLBB sebagai sistem esports management. Engine tidak mengendalikan game client MLBB dan tidak menampilkan gameplay komersial asli. Engine menghasilkan state pertandingan, event timeline, statistik, dan hasil seri.

## 2. Input

- lineup dan role,
- player attributes dan condition,
- hero proficiency,
- hero selection/ban,
- draft synergy/counter,
- team philosophy,
- coach tactical profile,
- opponent scouting,
- team chemistry,
- meta version,
- match format,
- random seed.

## 3. Match phases

Early, mid, dan late game ditentukan oleh state permainan, bukan menit tetap. State mencakup gold, objective control, map pressure, structure status, level/item progress abstrak, dan team composition.

## 4. Simulasi

Siklus internal:
1. initialize match state;
2. apply draft and lineup;
3. calculate initial matchup tendencies;
4. advance simulation ticks;
5. evaluate lane/map pressure;
6. resolve skirmish/teamfight/objective contests;
7. update gold/economy and structures;
8. trigger event generation;
9. evaluate victory condition;
10. produce player/team statistics and ratings.

Semua model memakai probabilitas berbobot atribut/kondisi/taktik. Randomness harus bounded dan reproducible melalui seed.

## 5. Ketidakpastian

Hasil bukan deterministik sederhana dari rating tertinggi. Faktor day form, execution variance, mistakes, draft surprise, adaptation, fatigue, and pressure memengaruhi hasil. Namun randomness tidak boleh mendominasi sehingga atribut/taktik tidak bermakna.

## 6. Objective dan map abstraction

Map MVP terdiri dari:
- three lanes,
- jungle regions,
- turrets,
- base,
- Turtle,
- Lord.

Representasi peta menunjukkan pergerakan dan tekanan tim secara abstrak. Tidak mereplikasi aset, peta, atau UI proprietary MLBB tanpa izin.

## 7. Statistik

Team:
- result,
- duration,
- kills/deaths/assists,
- gold/net worth,
- gold difference,
- turret/structure status,
- Turtle/Lord control,
- damage,
- objective contribution.

Player:
- K/D/A,
- gold,
- damage,
- hero,
- objective contribution,
- participation,
- performance rating.

Statistik detail per hero dan game disimpan agar career stats dapat dihitung.

## 8. Best-of series

Match engine menjalankan game individual sesuai BO format. Draft dan strategi dapat berubah di antara game. Head coach mengambil keputusan draft. GM tidak memberi instruksi live.

## 9. Speed modes

1X, 2X, 5X, 10X, Instant Result. Percepatan hanya mengubah presentasi/waktu komputasi, bukan hasil. Instant Result menjalankan simulasi yang sama tanpa animasi.

## 10. Reproducibility

Simpan engine version, ruleset version, seed, input snapshot, dan event log. Hasil dapat direplay secara deterministik untuk QA dan audit.

## 11. Performance

AI-vs-AI dapat menggunakan abstraksi statistik yang tetap konsisten dengan engine penuh. Namun keputusan produk menyatakan semua pertandingan disimulasikan penuh. Optimasi harus mempertahankan model event dan statistik yang setara, bukan mengganti dengan hasil acak atau skor langsung.
