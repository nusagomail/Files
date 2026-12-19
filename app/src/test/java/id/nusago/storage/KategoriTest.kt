package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class KategoriTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun hasil(): HasilPindai {
        val akar = tmp.newFolder("0")
        fun buat(j: String, ubah: Long) = File(akar, j).apply { parentFile!!.mkdirs(); writeText("x"); setLastModified(ubah) }
        buat("DCIM/Camera/IMG_1.jpg", 1_000_000)
        buat("DCIM/Camera/IMG_2.jpg", 3_000_000)
        buat("Download/Laporan Tahunan.pdf", 2_000_000)
        buat("Download/Foto KTP.jpg", 4_000_000)
        buat("Dokumen/Laporan/catatan.txt", 5_000_000)
        return pindai(akar, AturanPindai(batasLama = 0))
    }

    @Test fun kategoriTerbaruDulu() {
        val h = hasil()
        assertEquals(listOf("Foto KTP.jpg", "IMG_2.jpg", "IMG_1.jpg"), isiKategori(h, Kategori.FOTO).map { it.nama })
        assertEquals(listOf("Foto KTP.jpg", "Laporan Tahunan.pdf"), isiKategori(h, Kategori.UNDUHAN).map { it.nama })
    }

    @Test fun cariFolderDanFile() {
        val h = hasil()
        val sekarang = System.currentTimeMillis()
        val r = cari(h, "laporan", Saringan(), sekarang)
        assertEquals(listOf("Laporan", "Laporan Tahunan.pdf"), r.daftar.map { it.nama })
        assertEquals(listOf(true, false), r.daftar.map { it.folder })
        assertEquals(0, cari(h, "  ", Saringan(), sekarang).total)
        // Saringan jenis tanpa kata kunci: menjelajah semua file jenis itu, tanpa folder.
        val dok = cari(h, "", Saringan(jenis = Jenis.DOKUMEN), sekarang)
        assertTrue(dok.total > 0)
        assertTrue(dok.daftar.all { !it.folder && it.jenis == Jenis.DOKUMEN })
        assertEquals(1, cari(h, "laporan", Saringan(jenis = Jenis.DOKUMEN), sekarang).total)
    }

    @Test fun terbesarPerJenisTidakTerpotongJenisLain() {
        val akar = tmp.newFolder("1")
        fun buat(j: String, n: Int, ubah: Long) =
            File(akar, j).apply { parentFile!!.mkdirs(); writeBytes(ByteArray(n)); setLastModified(ubah) }
        val sekarang = System.currentTimeMillis()
        buat("Movies/a.mp4", 5000, sekarang)
        buat("Movies/b.mp4", 4000, sekarang)
        buat("DCIM/baru.jpg", 100, sekarang)
        buat("DCIM/lama.jpg", 50, sekarang - 2 * SETAHUN)
        val h = pindai(akar, AturanPindai(batasLama = sekarang - SETAHUN, batasTerbesar = 2))
        assertEquals(listOf("a.mp4", "b.mp4"), fileTerbesar(h, null, lama = false).map { it.nama })
        assertEquals(listOf("baru.jpg", "lama.jpg"), fileTerbesar(h, Jenis.FOTO, lama = false).map { it.nama })
        assertEquals(listOf("lama.jpg"), fileTerbesar(h, Jenis.FOTO, lama = true).map { it.nama })
    }
}
