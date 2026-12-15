# Financial System

## 1. Prinsip

Semua nominal menggunakan USD. Organisasi memakai satu global budget. Keuangan adalah simulasi jangka panjang yang memengaruhi stabilitas, reputasi, kemampuan mempertahankan roster, dan risiko kebangkrutan.

## 2. Pendapatan

- sponsorship,
- tournament prize money,
- merchandise,
- media/appearance revenue jika tersedia dalam model data,
- owner investment,
- transfer income,
- other approved income.

## 3. Pengeluaran

- player salaries,
- staff salaries,
- transfer fees,
- loan fees,
- signing bonuses,
- academy operations,
- training/facilities,
- bootcamp/travel,
- medical/performance,
- operating costs,
- interest and debt repayment.

## 4. Global budget

Satu saldo dan proyeksi cash flow menjadi sumber utama. UI boleh memecah laporan berdasarkan kategori, tetapi bukan budget silo yang mengunci pengeluaran secara terpisah.

## 5. Prize money split

Pada awal season, organisasi menetapkan persentase hadiah yang dialokasikan kepada pemain dan staf. Hadiah diterima organisasi terlebih dahulu, lalu distribusi mengikuti kebijakan dan kontrak. Motivasi dipengaruhi persepsi keadilan, ekspektasi, dan besaran alokasi:
- terlalu rendah: motivasi dan komitmen mengejar gelar dapat turun;
- seimbang: motivasi positif;
- terlalu tinggi: over-motivation dapat meningkatkan tekanan, kecemasan performa, atau konflik ekspektasi.

Efek tidak boleh berupa bonus linear tanpa batas. Tampilkan estimasi konsekuensi sebelum konfirmasi.

## 6. Sponsor

Sponsor memiliki nilai, durasi, pembayaran, target, bonus, penalti, reputasi, dan klausul. GM dapat memperpanjang, menegosiasikan, atau mengakhiri kontrak sesuai persyaratan. Target dapat berupa exposure, hasil, aktivitas, atau reputasi.

## 7. Utang dan kebangkrutan

Organisasi dapat mengambil pinjaman, membayar bunga, mengalami tunggakan, restrukturisasi, dan kebangkrutan. Model harus menampilkan:
- principal,
- interest rate,
- payment schedule,
- maturity,
- collateral/covenant jika digunakan,
- default status.

Bunga dan risiko harus transparan. Jangan membuat pinjaman sebagai uang gratis. Kebangkrutan dapat menyebabkan perubahan owner, restrukturisasi, pembubaran, dan pelepasan pemain/staf sesuai kontrak serta aturan kompetisi.

## 8. Salary cap

Tidak ada salary cap generik. Jika suatu kompetisi memiliki aturan khusus yang benar-benar dibundel sebagai aturan resmi, implementasi harus mengikutinya. Namun baseline saat ini tidak mengaktifkan salary cap umum.

## 9. Akuisisi

Owner/AI dapat menjual dan mengakuisisi organisasi. GM pemain tidak memiliki kontrol jual/beli organisasi. Akuisisi menyimpan histori nama, owner, prestasi, dan identitas organisasi.
