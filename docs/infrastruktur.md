# Infrastruktur

Tanpa server dan tanpa biaya. Kode di GitHub, APK dibuat GitHub Actions, dipasang manual di HP.

## Build otomatis

`.github/workflows/apk.yml` berjalan di setiap push:

1. Tes (`./gradlew testDebugUnitTest`, termasuk render layar dengan Robolectric).
2. `./gradlew assembleRelease` (R8 aktif, APK sekitar 2 MB).
3. APK diunggah sebagai artifact (bisa diunduh dari halaman Actions, semua branch).
4. Di branch `main` saja: job `rilis` membuat GitHub Release `v1.0.<nomor run>` berisi APK dari langkah 3.

Action dari luar dikunci ke SHA (bukan tag), dan hanya job `rilis` yang boleh menulis ke repo, karena job `build`
memegang kunci tanda tangan. Memperbarui action: ganti SHA dan komentar versinya bersamaan.

Nomor versi = nomor run GitHub Actions (`NOMOR_BUILD`), jadi setiap build lebih baru dari sebelumnya.

## Kunci tanda tangan (sekali saja)

**Status: terpasang sejak 18 Desember 2026, mulai rilis v1.0.4.** Cadangan kunci (sandi dan teks base64) dipegang
pemilik di file `kunci-storage-analyzer.txt`. Rilis v1.0.1 dan v1.0.2 memakai kunci sementara (v1.0.3 hanya build branch): HP yang memasangnya
harus copot pasang sekali sebelum memasang v1.0.4 atau yang lebih baru. Build di `main` gagal bila secret kunci kosong,
agar tidak ada rilis dengan kunci sementara lagi.

Cara membuat kunci baru (bila cadangan hilang):

Android hanya mau memasang update bila APK ditandatangani kunci yang sama. Tanpa secret di bawah, CI memakai kunci
debug sementara yang berbeda setiap build: update harus didahului copot pasang (riwayat pindai ikut hilang).

1. Buat kunci di komputer (butuh Java):

   ```bash
   keytool -genkeypair -v -keystore rilis.jks -alias storage -keyalg RSA -keysize 4096 -validity 36500
   base64 -w0 rilis.jks > rilis.txt
   ```

2. Di GitHub: Settings > Secrets and variables > Actions > New repository secret:
   - `KUNCI_BASE64`: isi `rilis.txt`
   - `KUNCI_SANDI`: sandi yang diketik saat `keytool` (sandi keystore dan kunci sama)
   - `KUNCI_ALIAS`: `storage`
3. Simpan `rilis.jks` dan sandinya di tempat aman (mis. pengelola sandi). Jangan di-commit (`.gitignore` menolak `*.jks`).
   Bila hilang, buat kunci baru; HP harus copot pasang sekali.

## Memasang di HP

1. Buka halaman Releases repo ini di HP (bila repo privat, login GitHub dulu), unduh `files-*.apk` (sebelum v1.0.11 bernama `storage-analyzer-*.apk`).
2. Buka file itu. Android meminta izin "Instal aplikasi tidak dikenal" untuk browser/Files: izinkan sekali.
3. Buka aplikasi, beri izin "Akses semua file". Untuk ukuran aplikasi, beri juga "Akses penggunaan" dari kartu di Ringkasan.

Update: unduh APK baru dan pasang di atas yang lama (dengan kunci tetap, data tidak hilang).

## Build di lokal / sesi Claude

Butuh JDK 17+, Android SDK dengan `platforms;android-37.2` dan `build-tools;36.1.0`, dan `local.properties` berisi
`sdk.dir=...`. Host yang perlu diizinkan: `dl.google.com` (SDK dan pustaka Google), Maven Central atau mirrornya
`maven-central.storage-download.googleapis.com` (dipakai lebih dulu karena Maven Central sering membalas 429),
`services.gradle.org`, `plugins.gradle.org`.
