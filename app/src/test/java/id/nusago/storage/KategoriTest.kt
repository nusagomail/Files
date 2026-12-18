package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.assertEquals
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
        val r = cari(h, "laporan")
        assertEquals(listOf("Laporan", "Laporan Tahunan.pdf"), r.map { it.nama })
        assertEquals(listOf(true, false), r.map { it.folder })
        assertEquals(emptyList<InfoFile>(), cari(h, "  "))
    }
}
