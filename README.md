# Saku

Pelacak anggaran pribadi Android 8+ dengan Kotlin, Compose dan Room. Bisa dipakai offline tanpa login.

## Pembaruan dari v0.10

Pasang APK baru di atas aplikasi lama tanpa menghapus data. Saat dibuka pertama kali, Saku memasukkan seluruh catatan lokal dan cache akun yang saat itu masih aktif ke Room dalam satu transaksi. Masing-masing memakai buku terpisah. Jika sebelumnya ada sesi aktif, gunakan Profil → Backup & pemulihan untuk berganti buku. Buat backup terpisah untuk setiap buku.

Sesi lama dibersihkan setelah migrasi. Salinan SharedPreferences lama dibiarkan di perangkat sebagai pengaman dan tidak diimpor ulang. Akun yang sudah keluar dan catatan yang hanya ada di server tidak diimpor. Database Room memakai penyimpanan privat aplikasi, tanpa enkripsi database tambahan.

## Google Drive privat mulai v0.12

Pasang di atas v0.11 tanpa menghapus aplikasi. Buka Profil → Backup & pemulihan. Setelah ada anggaran atau transaksi, ketuk Hubungkan Google Drive, pilih akun Google di HP, buat kata sandi minimal 10 karakter dan setujui akses. Simpan kata sandi di luar Saku. Akses akun Google saja tidak cukup untuk membuka arsip.

Saku meminta izin drive.appdata lewat Google Play Services. File terenkripsi disimpan di folder tersembunyi aplikasi. Akun yang dipilih ditampilkan di Profil dan digunakan kembali untuk backup harian saat ada jaringan. Jika izin dicabut, hubungkan ulang. Satu buku memiliki satu tujuan aktif. Mengganti tujuan menghentikan pembaruan ke tujuan lama dan mempertahankan file sebelumnya. Memutus tujuan menghentikan jadwal lokal tanpa mencabut izin di Google.

Di HP baru pilih Pulihkan dari Google Drive, pilih akun yang sama, masukkan kata sandi dan pilih tanggal backup. Periksa jumlah data sebelum konfirmasi. Pemulihan menambahkan ID baru ke buku aktif dan melewati ID yang sudah ada. Hubungkan lagi untuk menjadwalkan backup dari HP baru. Perangkat tidak melakukan sinkronisasi dua arah.

## Backup manual lewat pemilih file Android

1. Buka Profil → Backup & pemulihan → Buat backup terenkripsi. Buat kata sandi panjang yang unik dan simpan di pengelola kata sandi. Kata sandi yang hilang tidak bisa direset.
2. Di pemilih file Android, pilih Google Drive, akun, dan folder tujuan. Jika Drive tidak muncul, pastikan aplikasi Google Drive aktif dan sudah login. Beri nama file baru berakhiran .saku.
3. Jika penyedia memberi izin baca dan tulis persisten, Saku mengaktifkan WorkManager harian saat jaringan tersedia. Android menentukan waktu eksekusi. Untuk membuat salinan langsung pilih Backup sekarang.
4. Waktu di Saku menunjukkan saat penulisan ke penyedia dokumen selesai. Cek unggahan di Drive sebelum menghapus aplikasi atau mengganti HP. Berkas terlihat di Drive. Gunakan satu perangkat penulis per file.
5. Di HP baru, pilih Pulihkan dari file .saku, masukkan kata sandi dan pilih file di Drive. Konfirmasikan jumlah data. ID yang sudah ada dilewati, termasuk anggaran bulan yang sama. Untuk memulai jadwal baru, buat file baru sesudah pemulihan.

File backup berisi anggaran dan transaksi dengan batas 16 MiB. Enkripsi AES-256-GCM memakai IV acak dan kunci dari PBKDF2-HMAC-SHA256 dengan garam acak dan 600.000 iterasi. Android Keystore melindungi kata sandi di perangkat untuk backup berkala. Sebelum menulis ulang file pilihan, Saku memeriksa backup lama dan menyimpan satu generasi sebelumnya secara lokal. Saat file lama rusak atau tidak terbaca, buat tujuan baru. Ekspor JSON dan CSV untuk Excel tidak dienkripsi.

## Build

GitHub Actions menjalankan tes dan build APK saat kode Android atau konfigurasi build berubah di `main`. Untuk menerbitkan rilis baru, perbarui `release-notes.md` dan naikkan `versionCode` serta `versionName` di `app/build.gradle` dalam push yang sama. Setelah tes dan verifikasi tanda tangan berhasil, APK dan checksum tersedia di GitHub Releases. Jika rilis gagal sebelum tag dibuat, jalankan ulang **Saku signed release** secara manual dari `main`.

Gunakan JDK 17, Android SDK 35 dan Gradle Wrapper. Jalankan `./gradlew testDebugUnitTest assembleDebug`. Di Windows gunakan gradlew.bat. Hasil ada di app/build/outputs/apk/debug. Gunakan sertifikat yang sama saat membuat pembaruan.

OAuth aktif pada build standar. Aktifkan Google Drive API, siapkan layar persetujuan dan daftarkan OAuth Android di Google Cloud dengan ID paket serta SHA-1 sertifikat dari `./gradlew signingReport`. Paket debug memakai id.danar.saku.debug dan rilis memakai id.danar.saku. Tambahkan akun penguji bila aplikasi masih dalam tahap Testing. Untuk build tanpa OAuth gunakan `./gradlew -PdriveOAuth=false assembleDebug`. Jangan simpan client secret dalam APK.

## Tampilan v0.5

- Beranda menampilkan jatah hari ini. Ikon koin menghitung transaksi bulan terpilih dan ikon api menampilkan sisa hari. Ketuk baris transaksi untuk mengubah atau menghapusnya.
- Statistik menampilkan jumlah titik oranye relatif terhadap hari dengan pengeluaran tertinggi. Panjang indikator kategori mengikuti proporsinya terhadap total belanja fleksibel. Ketuk Ringkasan untuk melihat rincian dan mengubah anggaran.
- Profil memuat ringkasan bulanan, backup dan pemulihan data. Tombol panah bulan berlaku untuk ketiga halaman.
- Font Outfit (subset Latin, bobot 400 dan 700) digunakan sesuai lisensi SIL Open Font License di OFL-Outfit.txt.

## Input di dalam aplikasi (v0.6)

Form pengeluaran dan anggaran menggunakan halaman Compose dengan keypad internal. Titik pemisah ribuan muncul selama mengetik dan tidak disimpan dalam angka. Nominal dibatasi 12 digit rupiah. Saat membuka transaksi lama, ketukan angka pertama mengganti nominal. Tombol hapus mengurangi satu digit. Tekan 000 untuk tiga nol sekaligus.

- Pilih tanggal dari kalender pada bulan aktif. Tanggal yang akan datang tidak bisa dipilih.
- Ketuk Catatan untuk membuka papan ketik huruf, lalu OK untuk kembali ke nominal. Simpan pengeluaran untuk menyimpan transaksi.
- Pada anggaran, ketuk nilai yang ingin diubah. Baris aktif berwarna cokelat. Target tabungan dan batas bulanan dihitung dari gaji secara timbal balik.
- Keyboard sistem tetap tersedia pada form kata sandi backup.

## Navigasi v0.7

Tab aktif menampilkan nama halaman di samping ikon. Saat berpindah halaman, ruang label berpindah ke tab baru selama 330 ms. Lebar luar navigasi tetap agar posisinya stabil. Semua tab tetap memiliki nama untuk pembaca layar, termasuk saat label visualnya tersembunyi.
