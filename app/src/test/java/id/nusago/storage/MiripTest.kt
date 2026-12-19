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
}
