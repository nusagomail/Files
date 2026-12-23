package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MiripTest {
    private fun f(nama: String, ukuran: Long, jenis: Jenis = Jenis.FOTO, diubah: Long = 1) =
        InfoFile("/x/$nama", nama, ukuran, diubah, jenis)

    /** Gradasi dengan sedikit gangguan, seperti foto yang dikompres ulang. */
    private fun gambar(geser: Int = 0, gangguan: Int = 0): IntArray =
        IntArray(LEBAR_SIDIK * TINGGI_SIDIK) { i -> ((i * 37 + geser) % 251) + if (i % 7 == 0) gangguan else 0 }

    @Test fun dHashTahanKompresUlangTapiBedaGambarBeda() {
        val asli = dHash(gambar())
        assertEquals(0, jarakSidik(asli, dHash(gambar().map { it / 2 + 10 }.toIntArray()))) // lebih gelap, pola sama
        assertTrue(jarakSidik(asli, dHash(gambar(gangguan = 3))) <= AMBANG_MIRIP)
        assertTrue(jarakSidik(asli, dHash(gambar(geser = 120))) > AMBANG_MIRIP)
    }

    @Test fun kelompokSimpanResolusiTerbesar() {
        val h = dHash(gambar())
        val daftar = listOf(
            SidikMirip(f("WA.jpg", 200_000), h, 1600, 1200),
            SidikMirip(f("IMG.jpg", 4_000_000, diubah = 5), h, 4000, 3000),
            SidikMirip(f("putar.jpg", 300_000), h xor 0b11, 1200, 1600), // diputar 90°, rasio sama
            SidikMirip(f("lain.jpg", 500_000), dHash(gambar(geser = 120)), 4000, 3000),
            SidikMirip(f("lebar.jpg", 500_000), h, 4000, 1000), // bentuk berbeda
        )
        val k = kelompokMirip(daftar)
        assertEquals(1, k.size)
        assertEquals("IMG.jpg", k[0].simpan.nama)
        assertEquals(setOf("WA.jpg", "putar.jpg"), k[0].buang.map { it.nama }.toSet())
        assertEquals(500_000L, k[0].hemat)
    }

    @Test fun videoHarusSamaDurasinyaDanTidakDicampurFoto() {
        val h = dHash(gambar())
        val v1 = SidikMirip(f("a.mp4", 90_000_000, Jenis.VIDEO), h, 1920, 1080, 60_000)
        val v2 = SidikMirip(f("a_wa.mp4", 9_000_000, Jenis.VIDEO), h, 848, 478, 60_900)
        val v3 = SidikMirip(f("b.mp4", 9_000_000, Jenis.VIDEO), h, 1920, 1080, 75_000)
        val foto = SidikMirip(f("a.jpg", 2_000_000), h, 1920, 1080)
        assertTrue(mirip(v1, v2))
        assertFalse(mirip(v1, v3))
        assertFalse(mirip(v1, foto))
        val k = kelompokMirip(listOf(v1, v2, v3, foto))
        assertEquals(1, k.size)
        assertEquals("a.mp4", k[0].simpan.nama)
    }

    @Test fun calonHanyaFotoDanVideoCukupBesar() {
        val semua = listOf(
            f("besar.jpg", 2_000_000), f("ikon.png", 4_000), f("logo.svg", 90_000),
            f("v.mp4", 5_000_000, Jenis.VIDEO), f("d.pdf", 9_000_000, Jenis.DOKUMEN),
            InfoFile("/x/.thumbnails/t.jpg", "t.jpg", 80_000, 1, Jenis.FOTO),
        )
        assertEquals(listOf("besar.jpg", "v.mp4"), calonMirip(semua).map { it.nama })
    }

    /** "Screenshot" putih [w] x [h] dengan kotak hitam (x0, y0, x1, y1) dalam pecahan 0–1, seperti teks dan tombol. */
    private fun layar(w: Int, h: Int, vararg kotak: DoubleArray): IntArray {
        val px = IntArray(w * h) { 0xFFFFFFFF.toInt() }
        for (k in kotak) for (y in Math.round(k[1] * h).toInt() until Math.round(k[3] * h).toInt()) for (x in Math.round(k[0] * w).toInt() until Math.round(k[2] * w).toInt()) {
            px[y * w + x] = 0xFF000000.toInt()
        }
        return px
    }

    private val tataLetak = arrayOf(
        doubleArrayOf(0.0, 0.0, 1.0, 0.04), // bilah atas
        doubleArrayOf(0.35, 0.25, 0.65, 0.29), // judul
        doubleArrayOf(0.1, 0.40, 0.5, 0.42), doubleArrayOf(0.1, 0.45, 0.5, 0.47), // label
    )

    @Test fun salinanDiperkecilTetapKembar() {
        val asli = gambarKecil(layar(1080, 2400, *tataLetak, doubleArrayOf(0.3, 0.32, 0.6, 0.35)), 1080, 2400)
        val kecil = gambarKecil(layar(720, 1600, *tataLetak, doubleArrayOf(0.3, 0.32, 0.6, 0.35)), 720, 1600)
        assertTrue(gambarSama(asli, kecil))
    }

    @Test fun buktiTransferDenganAngkaLainBukanKembar() {
        // Tata letak sama, hanya satu "angka" (kotak kecil) berbeda tempat: dHash-nya sama, gambar kecilnya tidak.
        val a = layar(1080, 2400, *tataLetak, doubleArrayOf(0.30, 0.32, 0.34, 0.335))
        val b = layar(1080, 2400, *tataLetak, doubleArrayOf(0.40, 0.32, 0.44, 0.335))
        assertFalse(gambarSama(gambarKecil(a, 1080, 2400), gambarKecil(b, 1080, 2400)))
    }

    @Test fun logoBerbedaDiLatarPutihBukanKembar() {
        val a = layar(800, 800, doubleArrayOf(0.3, 0.3, 0.7, 0.5))
        val b = layar(800, 800, doubleArrayOf(0.3, 0.5, 0.7, 0.7))
        assertFalse(gambarSama(gambarKecil(a, 800, 800), gambarKecil(b, 800, 800)))
    }

    @Test fun calonYangTidakLolosPemastianTidakDikelompokkan() {
        val h = dHash(gambar())
        val daftar = listOf(SidikMirip(f("a.png", 200_000), h, 1080, 2400), SidikMirip(f("b.png", 210_000), h, 1080, 2400))
        assertEquals(listOf(0 to 1), pasanganCalon(daftar))
        assertTrue(kelompokMirip(daftar, sama = { _, _ -> false }).isEmpty())
        assertEquals(1, kelompokMirip(daftar, sama = { _, _ -> true }).size)
    }

    @Test fun setiapSalinanCocokLangsungDenganYangDisimpan() {
        // Abu-abu rata 100, 103, 106: yang bersebelahan sama, tetapi yang pertama dan terakhir tidak.
        val kecil = listOf(100, 103, 106).map { v -> ByteArray(SISI_KECIL * SISI_KECIL) { v.toByte() } }
        assertTrue(gambarSama(kecil[0], kecil[1])); assertTrue(gambarSama(kecil[1], kecil[2])); assertFalse(gambarSama(kecil[0], kecil[2]))
        fun kelompok(vararg piksel: Int) = kelompokMirip(
            piksel.mapIndexed { i, p -> SidikMirip(InfoFile("/x/$i.jpg", "$i.jpg", 500_000, 1, Jenis.FOTO), 0L, p, p) },
            sama = { i, j -> gambarSama(kecil[i], kecil[j]) },
        ).map { g -> g.file.map { it.nama } }
        // Yang disimpan 0.jpg: 2.jpg berbeda darinya, jadi tidak boleh ikut dianggap salinan.
        assertEquals(listOf(listOf("0.jpg", "1.jpg")), kelompok(3000, 2000, 1000))
        // Yang disimpan 1.jpg cocok langsung dengan keduanya.
        assertEquals(listOf(listOf("1.jpg", "0.jpg", "2.jpg")), kelompok(2000, 3000, 1000))
    }

    @Test fun salinanSetaraMenyimpanFileYangSamaDenganDaftarDuplikat() {
        // Salinan sama persis (ukuran, resolusi, dan tanggal sama): daftar duplikat menyimpan jalur terpendek, jadi
        // daftar kembar juga, apa pun urutan pindainya.
        val asli = InfoFile("/x/DCIM/a.jpg", "a.jpg", 500_000, 1, Jenis.FOTO)
        val salinan = InfoFile("/x/Pictures/Salinan/a.jpg", "a.jpg", 500_000, 1, Jenis.FOTO)
        for (urut in listOf(listOf(asli, salinan), listOf(salinan, asli))) {
            assertEquals(asli, kelompokMirip(urut.map { SidikMirip(it, 0L, 4000, 3000) }).single().simpan)
        }
    }
}
