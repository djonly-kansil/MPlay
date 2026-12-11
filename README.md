# MPLAY

Pemutar musik lokal untuk Android. Sepenuhnya offline: koleksi dari MediaStore, pemutaran latar dengan Media3, lirik LRC atau TXT di layar penuh.

## Yang dibutuhkan

- Android 12 atau lebih baru
- Tidak perlu akun, internet, root, atau Android Studio
- Build APK lewat GitHub Actions

## Memasang dari GitHub

1. Jadikan isi folder ini sebagai root repositori (file `settings.gradle.kts` ada di root).
2. Push ke branch `main`.
3. Buka tab Actions. Workflow **Android Build** berjalan otomatis, atau jalankan manual lewat **Run workflow**.
4. Jika berhasil, unduh artifact `mplay-debug` dan pasang APK-nya.
5. Jika gagal, log lengkap ada di langkah **Build debug APK**.

Gradle dipasang oleh Actions. Tidak perlu mengunggah `gradle-wrapper.jar`.

## Izin

- Musik: membaca audio lewat MediaStore
- Notifikasi: kontrol di notifikasi dan layar kunci
- Folder lirik (opsional, sekali): Storage Access Framework. Izinnya disimpan.

## Lirik

Letakkan berkas di satu folder, lalu pilih folder itu di Pengaturan.

- `Lagu A.mp3` memakai `Lagu A.lrc`, atau `Lagu A.txt` jika LRC tidak ada
- LRC mendukung banyak timestamp dalam satu baris, `[offset:+/-ms]`, dan tetap mengikuti posisi saat seek atau ganti lagu
- TXT mempertahankan baris kosong dan digulir manual

## Pemutaran

Daftar lagu, cari, playlist sederhana, mini player, now playing, serta sebelumnya / jeda / berikutnya. Musik tetap berjalan saat aplikasi diminimalkan atau layar mati.
