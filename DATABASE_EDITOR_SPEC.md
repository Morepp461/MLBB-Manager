# Database Editor Specification

## 1. Produk

Database Editor adalah aplikasi terpisah dari game dan tersedia untuk:
- Android,
- desktop.

Editor mengelola database package komunitas. Format package harus sama agar dapat dipertukarkan antara Android dan desktop.

## 2. Editable content

Dapat diubah:
- nama dan identitas pemain,
- atribut, potensi, role, hero pool,
- organisasi, owner, staf,
- roster dan akademi,
- liga/turnamen sebagai konten non-rule sesuai schema yang diizinkan,
- hero data,
- sejarah dan pencapaian,
- sponsor dan fasilitas,
- foto/logo hanya jika pengguna memiliki hak penggunaan.

Tidak dapat diubah:
- aturan kompetisi,
- jumlah slot tim,
- slot qualification,
- aturan import/eligibility inti yang dikunci oleh game.

## 3. Import/export

- Native package format berbasis ZIP dengan manifest dan SQLite/JSON payload tervalidasi.
- Export menghasilkan file dengan checksum.
- Import menjalankan validation preview.
- Error ditampilkan per record dan field.
- Import gagal tidak boleh merusak package yang sedang aktif.
- Editor dapat menyimpan draft, validate, export, duplicate, dan compare package.

## 4. Validation

Validasi:
- schema/version compatibility,
- duplicate IDs,
- broken references,
- invalid dates/ages,
- roster limits,
- missing required fields,
- asset size/type,
- unsafe path traversal,
- package checksum,
- prohibited edits to competition rules/slots.

## 5. UX

Navigasi:
- Dashboard
- People
- Organizations
- Teams & Academy
- Staff
- Competitions (content metadata only)
- Heroes
- History
- Assets
- Validation
- Export

## 6. Safety and trust

Tampilkan asal data, lisensi, author, perubahan, dan tanggal. Editor tidak boleh menghapus provenance. Pengguna bertanggung jawab memastikan hak penggunaan data/aset yang mereka impor.

## 7. Technical architecture

Gunakan core schema/validator bersama Rust library agar Android dan desktop menghasilkan package yang kompatibel. UI dapat native Android dan desktop toolkit yang dipilih saat implementasi.
