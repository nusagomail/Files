# Files: aturan kerja untuk Claude Code

Aplikasi Android pengelola file dan penganalisis penyimpanan HP, dipakai pemilik sendiri (dulu bernama Storage
Analyzer; repo `nusagomail/Files`). Kotlin + Jetpack Compose (Material 3),
minSdk 30 (Android 11), tanpa server. APK dibuat GitHub Actions dan dipasang manual (sideload), tidak lewat Play Store.
Infrastruktur, kunci tanda tangan, dan pemasangan: `docs/infrastruktur.md`.

## Keputusan pemilik (2026-12-18)

- Android saja (iOS tidak mengizinkan aplikasi membaca penyimpanan). Cukup APK sendiri, jadi izin "Akses semua file"
  (`MANAGE_EXTERNAL_STORAGE`), "Akses penggunaan" (`PACKAGE_USAGE_STATS`), dan `QUERY_ALL_PACKAGES` boleh dipakai.
- **Tahap 1 (selesai): hanya melihat.** Ringkasan (bar penyimpanan per jenis + aplikasi + sistem, perubahan sejak
  pindai sebelumnya), Folder (treemap + daftar), File (terbesar, lama > 1 tahun, saring per jenis), WhatsApp (per
  kategori, terkirim, file terbesar), Aplikasi (aplikasi/data/cache, ketuk membuka pengaturan aplikasi).
- **Tahap 2 (selesai 2026-12-18): membersihkan, hapus ke tempat sampah.** Tekan lama file di File, Folder, atau
  WhatsApp untuk memilih, lalu hapus; selalu dikonfirmasi dengan jumlah file dan total ukuran. Foto, video, dan audio
  lewat tempat sampah bawaan Android (`MediaStore.createTrashRequest`, Android ikut meminta konfirmasi, 30 hari);
  file lain dipindah ke folder `.StorageAnalyzer/sampah` (tidak dipindai) dengan aturan 30 hari yang sama, dibersihkan
  saat aplikasi dibuka. Menu Tempat sampah: pulihkan, hapus permanen, kosongkan. Saran bersih: duplikat (SHA-256 isi
  file, minimal 100 KB, yang disimpan file paling lama), APK, status WhatsApp tersimpan, folder kosong (langsung
  dihapus, menolak bila ternyata ada file). Ide "file sementara" tidak dibuat (tidak bisa dikenali dengan pasti).
  Sejak 2026-12-21: folder berisi ikut terhapus permanen (`hapusPohon`, tautan simbolik tidak diikuti); daftar
  `sampah.json` ditulis sebelum file dipindah dan ditukar utuh; isi sampah yang tidak tercatat (daftar rusak) tetap
  tampil dan dipulihkan ke Download; jalur di luar folder sampah di daftar itu diabaikan.
- **Penampil di dalam aplikasi (pemilik 2026-12-18, "capek bolak-balik aplikasi lain").** Ketuk file: foto (cubit
  untuk memperbesar), video dan audio (Media3 ExoPlayer), PDF (`PdfRenderer` bawaan), dan teks (512 KB pertama) tampil
  di dalam aplikasi; geser kiri/kanan untuk file lain di folder yang sama, terbaru dulu. Word, Excel, PowerPoint, RAW,
  dan jenis lain tetap dibuka dengan aplikasi lain (pembacanya butuh pustaka besar). Media3 menambah izin
  `ACCESS_NETWORK_STATE`; izin itu dibuang di manifest (`tools:node="remove"`).
- **Rebranding menjadi Files dan revamp menjadi pengelola file (pemilik 2026-12-18).** Empat tab: Beranda (cari,
  ringkasan penyimpanan, kategori Foto/Video/Audio/Dokumen/APK & arsip/Unduhan, saran bersih), Jelajah (semua folder
  dan file langsung dari disk, urut nama/ukuran/terbaru, file tersembunyi opsional, folder baru), Analisis (file besar,
  peta folder, WhatsApp), dan Aplikasi. Tekan lama untuk memilih; aksi: salin, pindahkan (lewat "papan" lalu Tempel di
  folder tujuan, nama bentrok diberi akhiran " (1)", tidak pernah menimpa), hapus, ganti nama, bagikan. Setelah
  operasi, hasil pindai diperbarui diam-diam (tidak masuk riwayat). **Sengaja tidak diganti**: `applicationId`
  `id.nusago.storage` (agar update terpasang di atas versi lama, izin dan riwayat tetap) dan folder sampah
  `.StorageAnalyzer` (agar isi sampah lama tetap terbaca).
- **Pemeriksaan keamanan dan RAM (pemilik 2026-12-18).** Bukan antivirus (butuh daftar virus dari internet; aplikasi
  tetap tanpa `INTERNET`, pemeriksaan virus diserahkan ke Play Protect). Keamanan: aplikasi selain bawaan HP yang
  memegang akses khusus (aksesibilitas, admin, membaca notifikasi, tampil di atas, memasang aplikasi, akses
  penggunaan), dipasang dari luar toko resmi, tanpa ikon, atau tidak dibuka 90 hari tetapi masih memegang izin
  kamera/mikrofon/lokasi/SMS/kontak/log panggilan; ketuk membuka info aplikasi untuk dicabut sendiri. RAM: hanya info
  terpakai/tersedia dan aplikasi yang paling lama menjalankan layanan latar 3 hari terakhir, **tanpa tombol
  "bersihkan RAM"** (aplikasi tidak bisa menutup aplikasi lain sejak Android 8 dan menutup paksa memboroskan baterai).
- **Kompres video (pemilik 2026-12-19, "video penting, kalau dihapus repot").** Pilih video lalu Lainnya → Kompres
  video: dikodekan ulang ke H.265 dengan resolusi tetap dan suara disalin (Media3 Transformer, encoder HP). Bitrate
  tujuan = lebar × tinggi × fps (maks 60) × 0,1, minimal 2 Mbps; video yang bitratenya tidak lebih dari 1,25 kali
  tujuan dilewati (mis. video WhatsApp), hasil yang hematnya kurang dari 10% atau durasinya beda lebih dari 1 detik
  dari aslinya (terpotong) dibuang. Hasil "<nama> (kecil).mp4" di
  sebelah aslinya; file asli baru ke tempat sampah setelah pemilik memilih "Buang asli". Kompres tetap lossy (tidak
  ada kompres video tanpa turun kualitas sama sekali). **ZIP ditolak pemilik**: jangan ditambahkan. Foto belum.
- **Saringan dan duplikat mirip (pemilik 2026-12-19).** Kategori, Cari, dan Jelajah punya urutan Terbaru, Terlama,
  Terbesar, Terkecil, Nama A–Z/Z–A; Kategori dan Cari juga saringan waktu (hari ini, 7/30 hari, tahun ini, > 1 tahun)
  dan ukuran (< 1 MB, 1–100 MB, 100 MB–1 GB, > 1 GB), Cari juga jenis (tanpa kata kunci = menjelajah semua file yang
  cocok, paling banyak 500 ditampilkan). Duplikat isi sama persis tetap SHA-256 untuk semua jenis, hasilnya bisa
  disaring per jenis. "Foto & video kembar" (dulu "mirip"): dHash 64 bit dari gambar kecil (video: bingkai tengah, durasi selisih
  maks 1 detik), beda maks 5 bit, rasio sisi sama, hanya sebagai penyaring. Setiap pasangan calon dipastikan dengan
  gambar abu-abu 96 x 96 (rata-rata area; video: bingkai tepat di tengah): tidak ada piksel yang beda lebih dari 28 dan
  rata-rata maks 3 (pemilik 2026-12-19: bukti transfer, logo, dan screenshot web sempat dianggap mirip; yang dicari
  hanya yang double). Gambar 96 x 96 disimpan di `cacheDir/kembar`. Yang disimpan resolusi terbesar lalu file terbesar,
  dan setiap salinan harus cocok langsung dengan yang disimpan (bukan berantai lewat file lain, 2026-12-21);
  pemilik tetap memeriksa sebelum membuang (lewat tempat sampah).
- **Pekerjaan panjang tetap jalan di latar (pemilik 2026-12-19, "sering berhenti tengah jalan").** Cari duplikat,
  foto & video kembar, dan kompres video berjalan bersama layanan latar dengan notifikasi kemajuan
  (`sistem/Latar.kt`, tipe `dataSync`, wake lock paling lama 3 jam); izin notifikasi diminta saat pekerjaan dimulai
  (ditolak pun tetap jalan). Sidik foto/video dan SHA-256 disimpan di `filesDir/ingatan-sidik.txt` (`hitung/Ingatan.kt`,
  kunci jalur + ukuran + waktu ubah), jadi pencarian yang terhenti atau diulang melanjutkan. Foto & video kembar dibaca
  4 sekaligus; file yang tidak terbaca dalam 15 detik dilewati dan diingat sebagai tak terbaca sampai file berubah.
  Pindai ulang di tengah pencarian menghentikan lalu mengulang pencarian dengan hasil baru.
- **Tidak memindai otomatis lagi (pemilik 2026-12-19, "ngulang mulu prosesnya").** Hasil pindai disimpan di
  `filesDir/hasil-pindai.bin` dan hasil cari duplikat/kembar di `filesDir/hasil-cari.txt` (`hitung/Simpanan.kt`);
  saat aplikasi dibuka, hasil terakhir langsung tampil. Pindai penuh hanya saat pertama kali (belum ada simpanan) atau
  pemilik menekan "Pindai ulang". Setelah salin/pindah/ganti nama/hapus, pembaruan berjalan diam-diam tanpa tanda
  memindai, dan hasil cari tetap ada (hanya file yang tidak ada lagi dibuang).
- **Salinan terakhir tidak ikut terbuang (pemilik 2026-12-23).** Hasil cari tersimpan di HP, sedangkan file yang
  "Disimpan" bisa sudah dihapus lewat Galeri. Di Saran bersih, `jagaSalinan()` memeriksa disk tepat sebelum membuang:
  salinan yang tidak punya salinan lain yang masih utuh (ada, ukuran dan waktu ubah sama) ditahan dan pemilik diberi
  tahu; bila memang ingin dibuang, lewat Jelajah. Yang dipakai hasil cari asli (`asalDuplikat`, `asalKembar`), bukan
  daftar yang tampil. File yang dipilih dari daftar APK dan status WhatsApp tidak dijaga (`pemilihBebas`). Foto & video
  kembar yang kehilangan file yang disimpan kelompoknya bubar (`sisakan`), karena salinannya tidak saling dicocokkan.
- Setelah memulihkan dari tempat sampah, angka diperbarui diam-diam (`segarkan()`), bukan pindai penuh (2026-12-23).
- Android 16 menolak lebih dari 2.000 media per jendela konfirmasi, jadi permintaan dibagi per `BATAS_MEDIA` dan jendela
  berikutnya dibuka setelah yang sebelumnya disetujui (`KerjaMedia`).
- Layanan latar dihentikan hanya dari dalam (`stopSelf(startId)`), jangan `stopService`: menghentikannya sebelum
  `startForeground()` membuat Android menutup paksa aplikasi (`LatarTest`).
- Cache aplikasi lain tidak bisa dihapus tanpa root: aplikasi hanya membuka halaman pengaturan aplikasi itu.

## Aturan

- **Tidak ada yang dikirim ke luar HP.** Tanpa izin `INTERNET`, tanpa analitik, tanpa server.
- **Rumus di `hitung/`** (Kotlin murni, tanpa API Android kecuali `org.json`) dan setiap aturan punya tes di
  `app/src/test/`. Layar (`ui/`) hanya menampilkan; akses sistem Android di `sistem/`.
- Ukuran berbasis 1000 (1 GB = 10⁹ byte) seperti Pengaturan Android. Angka gaya Indonesia (titik ribuan, koma desimal)
  lewat `hitung/Format.kt`. Perubahan cara hitung wajib disebut di kartu "Cara menghitung" di Ringkasan.
- Android/data dan Android/obb tidak dipindai (tertutup sejak Android 11); ukurannya ikut di data aplikasi.
  Android/media/<paket> dihitung sebagai file dan dikurangkan dari data aplikasinya (`dataTanpaMedia`) agar tidak dobel.
- Tautan simbolik tidak diikuti. Penelusuran folder tanpa rekursi (folder dalam tidak menghabiskan stack).
- Grafik: palet kategori berurutan tetap di `ui/Tema.kt` (sudah divalidasi untuk buta warna, terang dan gelap); warna
  mengikuti jenis, bukan peringkat. Setiap grafik punya label teks (legenda/daftar), tidak hanya warna. Abu-abu untuk
  sistem dan "file di sini"; ruang bebas = warna latar.
- Teks antarmuka berbahasa Indonesia sehari-hari; istilah dipertahankan (cache, file, folder, APK, voice note, status).
- Tampilan diperiksa di lebar 390 dp lewat screenshot Robolectric (`TampilanTest`). Layar baru: tambah ke tes itu.
- Alur hapus, pulihkan, dan cari diuji utuh dengan file sungguhan dan MediaStore tiruan (`PenyimpananViewModelTest`), dan
  lewat tombolnya (`AlurSaranTest`).

## Peta kode (`app/src/main/java/id/nusago/storage/`)

| Ingin mengubah | File |
|---|---|
| Jenis file per ekstensi | `hitung/Jenis.kt` |
| Pemindaian, pohon folder, file terbesar/lama | `hitung/Pemindai.kt`, `hitung/Teratas.kt` |
| Kategori media WhatsApp | `hitung/WhatsApp.kt` |
| Pembagian bar (jenis, aplikasi, sistem, tempat sampah), hitung ganda media | `hitung/Pembagian.kt` |
| Saran bersih (duplikat, folder kosong), menjaga salinan terakhir, mengurangi hasil pindai setelah hapus | `hitung/Bersih.kt` |
| Foto & video kembar (dHash penyaring, pemastian piksel 96 x 96, pengelompokan) dan membacanya | `hitung/Mirip.kt`, `sistem/Mirip.kt` |
| Ingatan sidik/SHA-256 antarpencarian; layanan latar dan notifikasi kemajuan | `hitung/Ingatan.kt`, `sistem/Latar.kt` |
| Urutan dan saringan (waktu, ukuran, jenis), bar saringan | `hitung/Operasi.kt` (`Urutan`), `hitung/Saring.kt`, `ui/Saring.kt` |
| Aturan tempat sampah 30 hari, indeks sampah, jalur pulih | `hitung/Sampah.kt` |
| Pindah ke sampah, pulihkan, hapus permanen (aplikasi dan MediaStore) | `sistem/Hapus.kt` |
| Jenis file yang bisa ditampilkan di dalam aplikasi | `hitung/Penampil.kt` |
| Penampil foto, video, audio, PDF, teks | `ui/LayarPenampil.kt` |
| Aturan jelajah: urutan, nama valid, boleh tempel, nama tujuan, cocok cari | `hitung/Operasi.kt` |
| Kategori Beranda dan pencarian dari hasil pindai | `hitung/Kategori.kt` |
| Baca isi folder, salin/pindah, ganti nama, folder baru, bagikan | `sistem/Operasi.kt` |
| Layar Jelajah, Kategori, Cari, Analisis; gambar kecil (thumbnail) | `ui/LayarJelajah.kt`, `ui/LayarKategori.kt`, `ui/LayarCari.kt`, `ui/LayarAnalisis.kt`, `ui/Gambar.kt` |
| Aturan pemeriksaan keamanan (tingkat, alasan, toko resmi), aktif di latar | `hitung/Keamanan.kt`, `hitung/Ram.kt` |
| Membaca izin, akses khusus, pemasang, RAM, pemakaian latar | `sistem/Keamanan.kt` |
| Layar Keamanan dan RAM | `ui/LayarKeamanan.kt`, `ui/LayarRam.kt` |
| Aturan kompres video (bitrate tujuan, layak disimpan, nama hasil) | `hitung/Kompres.kt` |
| Menjalankan kompres video (Media3 Transformer) | `sistem/Kompres.kt`, dialog hasil `ui/DialogKompres.kt` |
| Tata letak treemap | `hitung/Treemap.kt` |
| Simpan/baca hasil pindai dan hasil cari di HP | `hitung/Simpanan.kt` |
| Riwayat pindai dan perbandingan | `hitung/Riwayat.kt` (disimpan di `filesDir/riwayat.json`, 30 terakhir) |
| Format ukuran, angka, tanggal | `hitung/Format.kt` |
| Izin, ukuran memori, ukuran aplikasi, buka file | `sistem/Sistem.kt`, `res/xml/berkas.xml` (FileProvider) |
| Alur pindai dan keadaan layar | `PenyimpananViewModel.kt` |
| Navigasi bawah dan tab | `MainActivity.kt` |
| Layar (termasuk `LayarSaran.kt`, `LayarSampah.kt`; pilih banyak lewat `Pemilih`) | `ui/Layar*.kt`; komponen bersama `ui/Komponen.kt`; warna `ui/Tema.kt` |
| Ikon aplikasi | `res/drawable/ikon_depan.xml`, `res/mipmap-anydpi/ic_launcher.xml` |
| Build APK dan rilis | `.github/workflows/apk.yml`, `app/build.gradle.kts` |

## Perintah

```bash
./gradlew testDebugUnitTest          # semua tes (rumus + render layar)
./gradlew recordRoborazziDebug       # screenshot layar ke app/build/outputs/roborazzi/
./gradlew assembleRelease            # APK rilis (kunci dari env KUNCI_*, tanpa itu kunci debug)
./gradlew lintDebug                  # lint
```

Sebelum menyatakan selesai: tes lulus, `assembleRelease` berhasil, dan screenshot layar yang diubah sudah dilihat.
Emulator tidak tersedia di sesi cloud (tanpa KVM), jadi perilaku di HP sungguhan dicek pemilik.

## Git

Commit kecil dengan pesan berbahasa Indonesia yang menjelaskan perubahan untuk pemilik. Push ke `main` membuat rilis APK.
