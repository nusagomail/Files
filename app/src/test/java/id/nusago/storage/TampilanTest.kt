package id.nusago.storage

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import id.nusago.storage.hitung.*
import id.nusago.storage.sistem.Memori
import id.nusago.storage.ui.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.RandomAccessFile

/**
 * Merender setiap layar dengan data contoh di lebar 390 dp dan menyimpan gambarnya di
 * app/build/outputs/roborazzi/ (jalankan ./gradlew recordRoborazziDebug). Tanpa perintah itu,
 * tes ini tetap memastikan setiap layar bisa dirender tanpa galat.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h1400dp-xhdpi")
class TampilanTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()

    private val GB = 1_000_000_000L
    private val MB = 1_000_000L

    /** File jarang (sparse): ukurannya besar tetapi tidak memakan disk. */
    private fun buat(akar: File, jalur: String, ukuran: Long, diubah: Long = 1_760_000_000_000) {
        val f = File(akar, jalur)
        f.parentFile!!.mkdirs()
        RandomAccessFile(f, "rw").use { it.setLength(ukuran) }
        f.setLastModified(diubah)
    }

    private fun contoh(): HasilPindai {
        val akar = tmp.newFolder("0")
        buat(akar, "DCIM/Camera/VID_20251203_101500.mp4", 3 * GB)
        buat(akar, "DCIM/Camera/VID_20250817_183012.mp4", 1_800 * MB)
        repeat(40) { buat(akar, "DCIM/Camera/IMG_2025_$it.jpg", 4 * MB) }
        buat(akar, "Movies/Film keluarga.mkv", 2_400 * MB, diubah = 1_600_000_000_000)
        buat(akar, "Download/installer-lama.apk", 650 * MB, diubah = 1_650_000_000_000)
        buat(akar, "Download/Laporan tahunan 2024.pdf", 45 * MB)
        buat(akar, "Music/Album/lagu.flac", 300 * MB)
        val wa = "Android/media/com.whatsapp/WhatsApp/Media"
        buat(akar, "$wa/WhatsApp Video/VID-20251101-WA0003.mp4", 900 * MB)
        buat(akar, "$wa/WhatsApp Video/Sent/VID-20251102-WA0001.mp4", 400 * MB)
        repeat(30) { buat(akar, "$wa/WhatsApp Images/IMG-2025-WA$it.jpg", 12 * MB) }
        buat(akar, "$wa/WhatsApp Voice Notes/202511/PTT-20251110-WA0001.opus", 80 * MB)
        buat(akar, "$wa/WhatsApp Documents/Kontrak.pdf", 25 * MB)
        buat(akar, "$wa/.Statuses/status.mp4", 60 * MB)
        buat(akar, "catatan.txt", 2 * MB)
        return pindai(akar, AturanPindai(batasLama = 1_700_000_000_000))
    }

    private val aplikasi = listOf(
        UkuranAplikasi("com.whatsapp", "WhatsApp", 150 * MB, 3_200 * MB, 400 * MB, false),
        UkuranAplikasi("com.instagram.android", "Instagram", 280 * MB, 1_100 * MB, 750 * MB, false),
        UkuranAplikasi("com.google.android.youtube", "YouTube", 210 * MB, 600 * MB, 320 * MB, false),
        UkuranAplikasi("id.bank.contoh", "Mobile Banking", 120 * MB, 90 * MB, 15 * MB, false),
        UkuranAplikasi("com.android.systemui", "System UI", 80 * MB, 20 * MB, 1 * MB, true),
    )

    private fun potret(nama: String, isi: @Composable () -> Unit) {
        compose.setContent { TemaAplikasi { Surface { isi() } } }
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$nama.png")
    }

    private fun keadaan(h: HasilPindai) = Keadaan(
        aksesFile = true,
        aksesPenggunaan = true,
        status = StatusPindai.Selesai(h),
        memori = Memori(total = 128 * GB, bebas = 23 * GB),
        aplikasi = aplikasi,
        perbandingan = bandingkan(
            catatanDari(h, 128 * GB, 101 * GB, 6 * GB).copy(
                waktu = h.selesai - 7L * 24 * 3600 * 1000,
                perJenis = h.ukuranPerJenis + (Jenis.VIDEO to (h.ukuranPerJenis[Jenis.VIDEO]!! - 1_500 * MB)),
                folderAtas = h.akar.anak.associate { it.nama to it.ukuran } + ("DCIM" to 3 * GB),
            ),
            catatanDari(h, 128 * GB, 105 * GB, 6 * GB),
        ),
    )

    @Test fun ringkasan() {
        val h = contoh()
        potret("1-ringkasan") { LayarRingkasan(keadaan(h), {}, {}, {}) }
    }

    @Test fun ringkasanSaatMemindaiTanpaIzinAplikasi() {
        potret("1b-memindai") {
            LayarRingkasan(
                Keadaan(aksesFile = true, status = StatusPindai.Memindai(48_210, "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images"), memori = Memori(128 * GB, 23 * GB)),
                {}, {}, {},
            )
        }
    }

    @Test fun izin() = potret("0-izin") { LayarIzin {} }

    @Test fun folder() {
        val h = contoh()
        potret("2-folder") { LayarFolder(h.akar, Pemilih.KOSONG, {}, {}) }
    }

    @Test fun file() {
        val h = contoh()
        potret("3-file") { LayarFile(h, Pemilih.KOSONG) {} }
    }

    @Test fun whatsapp() {
        val h = contoh()
        potret("4-whatsapp") { LayarWhatsApp(h.whatsapp, Pemilih.KOSONG) {} }
    }

    @Test fun aplikasi() {
        val h = contoh()
        potret("5-aplikasi") { LayarAplikasi(true, false, aplikasi, h.mediaPerPaket) {} }
    }

    @Test fun dialogFile() {
        val h = contoh()
        potret("6-dialog") { DialogFile(h.terbesar.first(), onTutup = {}, onHapus = {}) }
    }

    @Test fun filePilih() {
        val h = contoh()
        val pilih = h.terbesar.take(2).associateBy { it.jalur }
        potret("7-file-pilih") { LayarFile(h, Pemilih(pilih, {}, {})) {} }
    }

    @Test fun saran() {
        val h = contoh()
        val dup = cariDuplikat(h.ukuranSama)
        potret("8-saran") {
            val foto = h.semua.filter { it.jenis == Jenis.FOTO }.take(3)
            val mirip = if (foto.size >= 2) listOf(Duplikat(foto)) else emptyList()
            LayarSaran(h, StatusDuplikat.Selesai(dup), Pemilih.KOSONG, {}, {}, StatusDuplikat.Selesai(mirip), {}, {}, {}, {})
        }
    }

    @Test fun saranBelum() {
        val h = contoh()
        potret("8b-saran-belum") { LayarSaran(h, StatusDuplikat.Belum, Pemilih.KOSONG, {}, {}, StatusDuplikat.Mencari(340, 2100), {}, {}, {}, {}) }
    }

    @Test fun sampah() {
        val sekarang = 1_766_000_000_000L
        val hari = 24L * 3600 * 1000
        val isi = IsiTempatSampah(
            listOf(
                IsiSampah("1", "/storage/emulated/0/Download/installer-lama.apk", "x", 650 * MB, sekarang - 3 * hari),
                IsiSampah("2", "/storage/emulated/0/Download/Laporan tahunan 2024.pdf", "y", 45 * MB, sekarang - 29 * hari),
            ),
            listOf(
                id.nusago.storage.sistem.MediaSampah(
                    android.net.Uri.parse("content://media/external/video/media/7"), "VID_20250817_183012.mp4",
                    "/storage/emulated/0/DCIM/Camera", 1_800 * MB, sekarang + 20 * hari,
                ),
            ),
        )
        potret("9-sampah") { LayarSampah(isi, sekarang, { _, _ -> }, { _, _ -> }, {}) }
    }

    private fun infoDari(f: File) = InfoFile(f.path, f.name, f.length(), f.lastModified(), jenisDari(f.name))

    @Test fun penampilTeks() {
        val f = File(tmp.newFolder("teks"), "catatan belanja.txt")
        f.writeText("Belanja bulanan\n\n- Beras 5 kg\n- Minyak goreng 2 liter\n- Telur 1 kg\n\nTotal kira-kira Rp 350.000")
        potret("10-penampil-teks") { LayarPenampil(infoDari(f), {}, {}) }
    }

    @Test fun penampilGambar() {
        val d = tmp.newFolder("foto")
        val bmp = android.graphics.Bitmap.createBitmap(1200, 800, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(0xFF257DE0.toInt())
        c.drawCircle(600f, 400f, 250f, android.graphics.Paint().apply { color = 0xFFF2A600.toInt() })
        val f = File(d, "IMG_20251203.png")
        f.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        File(d, "IMG_20251202.png").writeBytes(f.readBytes())
        compose.setContent { TemaAplikasi { Surface { LayarPenampil(infoDari(f), {}, {}) } } }
        compose.waitUntil(10_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasContentDescription(f.name)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/11-penampil-gambar.png")
    }

    @Test fun penampilAudio() {
        val f = File(tmp.newFolder("audio"), "Rekaman rapat.wav")
        // WAV 1 detik, diam: cukup untuk memeriksa tata letak pemutar audio.
        val data = 16_000 * 2
        val h = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()).putInt(36 + data).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            .putInt(16_000).putInt(32_000).putShort(2).putShort(16).put("data".toByteArray()).putInt(data)
        f.writeBytes(h.array() + ByteArray(data))
        potret("12-penampil-audio") { LayarPenampil(infoDari(f), {}, {}, daftar = listOf(infoDari(f))) }
    }

    @Test fun jelajah() {
        val h = contoh()
        potret("13-jelajah") {
            LayarJelajah(h.akar.jalur, h.akar.jalur, h, 0, Pemilih.KOSONG, null, false, {}, { _, _ -> }, {}, {}, {})
        }
    }

    @Test fun jelajahTempel() {
        val h = contoh()
        val papan = Papan(h.terbesar.take(2), pindah = true)
        potret("14-jelajah-tempel") {
            LayarJelajah(h.akar.jalur, h.akar.jalur + "/Download", h, 0, Pemilih.KOSONG, papan, false, {}, { _, _ -> }, {}, {}, {})
        }
    }

    @Test fun kategoriDokumen() {
        val h = contoh()
        potret("15-kategori-dokumen") { LayarKategori(h, Kategori.DOKUMEN, Pemilih.KOSONG) { _, _ -> } }
    }

    @Test fun cariFile() {
        val h = contoh()
        potret("16-analisis") { LayarAnalisis(h, h.akar, Pemilih.KOSONG, {}, {}) }
    }

    private val hariMs = 24 * 3600 * 1000L

    private fun contohKeamanan(): List<InfoKeamanan> {
        val sekarang = System.currentTimeMillis()
        fun a(nama: String, pemasang: String?, label: String?, izin: Set<Izin>, khusus: Set<AksesKhusus> = emptySet(), ikon: Boolean = true, hari: Int = 1) =
            InfoKeamanan("p.$nama", nama, false, pemasang, label, ikon, sekarang - hari * hariMs, izin, khusus)
        return listOf(
            a("WhatsApp", "com.android.vending", "Play Store", setOf(Izin.KAMERA, Izin.MIKROFON, Izin.KONTAK)),
            a("Senter Super", "com.android.vending", "Play Store", setOf(Izin.KAMERA), setOf(AksesKhusus.AKSESIBILITAS)),
            a("Aplikasi Mod", "org.telegram.messenger", "Telegram", setOf(Izin.SMS, Izin.KONTAK), setOf(AksesKhusus.OVERLAY)),
            a("Ojek Lama", "com.android.vending", "Play Store", setOf(Izin.LOKASI), hari = 210),
            a("Layanan", null, "file APK", emptySet(), ikon = false),
            a("Tokopedia", "com.android.vending", "Play Store", setOf(Izin.KAMERA, Izin.LOKASI)),
        )
    }

    @Test fun keamanan() {
        potret("17-keamanan") { LayarKeamanan(contohKeamanan(), System.currentTimeMillis(), "saya", true, {}, {}) }
    }

    @Test fun ram() {
        val latar = listOf(
            PakaiLatar("a", "Spotify", false, 9 * 3_600_000L, 3_600_000L),
            PakaiLatar("b", "Layanan Google Play", true, 5 * 3_600_000L + 20 * 60_000L, 0),
            PakaiLatar("c", "WhatsApp", false, 2 * 3_600_000L + 5 * 60_000L, 4 * 3_600_000L),
            PakaiLatar("d", "Gojek", false, 40 * 60_000L, 25 * 60_000L),
        )
        potret("18-ram") { LayarRam(InfoRam(8 * GB, 2_600 * MB, false), latar, true, "saya", {}, {}) }
    }

    @Test fun dialogKompres() {
        val h = contoh()
        val r = RingkasanKompres(
            judul = "2 video dikompres",
            asli = h.terbesar.take(2),
            ukuranAsli = 4_800 * MB,
            ukuranHasil = 1_900 * MB,
            hasil = listOf("VID_20251203_101500 (kecil).mp4", "Film keluarga (kecil).mp4"),
            catatan = listOf("VID-20251101-WA0003.mp4: sudah hemat, tidak bisa lebih kecil tanpa turun kualitas"),
        )
        potret("19-dialog-kompres") { DialogKompres(r, {}, {}) }
    }

    @Test fun cari() {
        val h = contoh()
        potret("15b-cari") { LayarCari(h, Pemilih.KOSONG, onFolder = {}, onFile = { _, _ -> }) }
    }
}
