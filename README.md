# Saku

Pelacak anggaran pribadi untuk Android 8+ dengan Kotlin, Compose Material 3 dan Supabase.

## Menjalankan

Buka direktori ini di Android Studio dengan JDK 17 dan Android SDK 35. Jalankan Gradle Sync lalu Run. Alternatif dari terminal:

```sh
./gradlew testDebugUnitTest assembleDebug
```

Di Windows gunakan gradlew.bat. APK debug berada di app/build/outputs/apk/debug/app-debug.apk. Gunakan kunci penandatanganan pribadi yang konsisten untuk rilis berikutnya. Sebelum menghapus aplikasi, pastikan semua perubahan tersinkron.

## Alur

1. Buat akun dan gunakan tautan atau kode dari email terbaru. Verifikasi yang berhasil langsung membuka Saku. Login pertama memerlukan internet.
2. Masukkan gaji bersih dan batas pengeluaran atau target tabungan. Masukkan total tagihan wajib yang sudah dicadangkan. Jangan catat lagi pembayaran tagihan tersebut.
3. Tambahkan transaksi fleksibel. Ketuk transaksi untuk mengubah atau menghapus. Gunakan navigasi bulan untuk mencatat pengeluaran sebelumnya.
4. Ketuk status sinkronisasi untuk mencoba lagi. Bila sesi kedaluwarsa dan tidak bisa diperbarui, keluar lalu masuk kembali dengan akun yang sama.

Satu anggaran per bulan kalender menurut waktu perangkat. Bila mulai di tengah bulan, masukkan pengeluaran sebelumnya dengan tanggal asli agar sisa akurat. Jatah pagi = maksimum nol atau (batas − tagihan − belanja sebelum hari ini) dibagi sisa hari termasuk hari ini, dibulatkan ke bawah. Jatah tersisa dikurangi seluruh belanja hari ini. Estimasi besok mengasumsikan tidak ada belanja lagi hari ini. Tidak ada transfer uang otomatis.

## Backend dan privasi

Konfigurasi URL dan publishable key di Store.kt mengarah ke proyek Supabase pemilik. Migrasi sudah diterapkan di sana. Untuk instalasi mandiri gunakan proyek sendiri, jalankan SQL di supabase/migrations satu kali, aktifkan email/password dan ganti kedua nilai tersebut. Jangan gunakan service role di aplikasi.

Tabel saku_entries memakai RLS per owner. ID plan-YYYY-MM untuk anggaran dan tx-UUID untuk transaksi. Penghapusan menggunakan penanda removed agar tersinkron ke perangkat lain. WorkManager mengirim perubahan lokal lewat upsert lalu membaca data akun per 500 baris. Sinkronisasi berjalan saat aplikasi dibuka, saat menyimpan, atau atas permintaan. Jika dua perangkat mengubah entri yang sama, unggahan terakhir menang.

Cache SharedPreferences privat dipisah per akun dan tetap ada setelah logout. Token sesi dienkripsi dengan Android Keystore. Cache transaksi tidak dienkripsi terpisah. Logout hanya membersihkan sesi perangkat ini. Versi awal ditujukan untuk catatan pribadi berukuran kecil.

## Uji manual sebelum digunakan rutin

- Buat anggaran dan transaksi saat online. Pastikan perangkat lain dengan akun sama melihatnya setelah sinkron.
- Aktifkan mode pesawat, tambah transaksi lalu buka ulang aplikasi. Nyalakan koneksi dan periksa jumlah perubahan tertunda.
- Masuk dengan akun lain, pastikan riwayat berbeda. Kembali ke akun pertama, ubah dan hapus transaksi.

## HTTP debug (v0.2)

Izinkan notifikasi saat pertama membuka build debug di Android 13+. Buka panel notifikasi dan ketuk Saku HTTP untuk melihat 50 kejadian terakhir selama proses aplikasi hidup. Setiap permintaan menampilkan metode, endpoint tanpa query, status, durasi, kode error dan Retry-After dalam detik bila tersedia. Riwayat hanya berada di memori. Tombol Bersihkan menghapus riwayat dan notifikasi. Jika izin ditolak, aktifkan lewat Setelan Android → Aplikasi → Saku → Notifikasi.

Build release tidak menyertakan TraceActivity atau izin notifikasi debug. Body, header autentikasi, dan alamat email tidak ditampilkan. HTTP 429 over_email_send_rate_limit berarti batas pengiriman email tercapai. Jika sudah mendaftar, buka tautan konfirmasi terdahulu dan gunakan Masuk.

## Konfirmasi email (v0.3)

Template bawaan masih memakai tautan. Tekan lama tombol konfirmasi di email terbaru, pilih Salin tautan lalu tempel di Saku. Aplikasi hanya mengambil token dari URL verifikasi signup milik proyek ini, mengabaikan redirect dan memeriksa email akun sebelum menyimpan sesi. Jangan membagikan tautan atau menempelkannya di chat.

Untuk beralih ke kode angka, aktifkan konfirmasi email dan simpan isi supabase/templates/confirmation.html sebagai template Confirm signup di Supabase Authentication → Email Templates. Jika editor dikunci, gunakan SMTP sendiri atau paket yang mengizinkan edit template. Template berlaku untuk seluruh proyek. Atur panjang OTP email ke 6 digit di pengaturan provider email. Aplikasi menerima 6–10 digit untuk kompatibilitas dengan pengaturan proyek lain. Supabase memvalidasi kode dan menentukan waktu kedaluwarsa.

Akun lama yang belum terkonfirmasi bisa mengisi email dan memilih **Sudah daftar? Konfirmasi email** → **Kirim ulang email**. Hanya email baru yang menggunakan template terbaru. Untuk email berisi angka, pilih **Gunakan kode OTP** lalu masukkan kode di Saku. Jangan bagikan OTP. Setelah keluar, gunakan email dan kata sandi untuk masuk kembali.

Pengiriman ulang menggunakan /auth/v1/resend dengan tipe signup. Verifikasi menggunakan /auth/v1/verify dengan tipe email. Hitung mundur disimpan lintas restart. Server tetap dapat membatasi kuota pengiriman setelah hitung mundur selesai.

APK debug v0.3 memakai ID id.danar.saku.debug dan label Saku Debug. Data lokal v0.2 tidak ikut tersalin. Sinkronkan data di aplikasi lama sebelum menghapusnya.
