package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.*
import org.junit.Test

class OperasiTest {
    private fun item(nama: String, folder: Boolean = false, ukuran: Long? = 0, diubah: Long = 0) =
        ItemJelajah("/s/$nama", nama, folder, ukuran, diubah)

    @Test fun folderSelaluDiAtasLaluMenurutUrutan() {
        val isi = listOf(
            item("b.jpg", ukuran = 5, diubah = 3),
            item("Download", folder = true, ukuran = 1, diubah = 1),
            item("a.pdf", ukuran = 9, diubah = 2),
            item("DCIM", folder = true, ukuran = 8, diubah = 4),
        )
        assertEquals(listOf("DCIM", "Download", "a.pdf", "b.jpg"), urutkanIsi(isi, Urutan.NAMA).map { it.nama })
        assertEquals(listOf("DCIM", "Download", "a.pdf", "b.jpg"), urutkanIsi(isi, Urutan.TERBESAR).map { it.nama })
        assertEquals(listOf("Download", "DCIM", "b.jpg", "a.pdf"), urutkanIsi(isi, Urutan.TERKECIL).map { it.nama })
        assertEquals(listOf("DCIM", "Download", "b.jpg", "a.pdf"), urutkanIsi(isi, Urutan.TERBARU).map { it.nama })
        assertEquals(listOf("Download", "DCIM", "a.pdf", "b.jpg"), urutkanIsi(isi, Urutan.TERLAMA).map { it.nama })
        assertEquals(listOf("Download", "DCIM", "b.jpg", "a.pdf"), urutkanIsi(isi, Urutan.NAMA_TURUN).map { it.nama })
    }

    @Test fun namaAlami() {
        val urut = listOf("IMG_10.jpg", "img_2.jpg", "IMG_1.jpg", "Abc").sortedWith { a, b -> bandingNama(a, b) }
        assertEquals(listOf("Abc", "IMG_1.jpg", "img_2.jpg", "IMG_10.jpg"), urut)
        assertEquals(0, bandingNama("a", "A"))
    }

    @Test fun periksaNamaBaru() {
        assertNull(periksaNama("Laporan 2025.pdf"))
        assertNotNull(periksaNama(""))
        assertNotNull(periksaNama("  "))
        assertNotNull(periksaNama(" spasi"))
        assertNotNull(periksaNama("a/b"))
        assertNotNull(periksaNama(".."))
        assertNotNull(periksaNama("x".repeat(256)))
    }

    @Test fun tempelTidakKeDalamDirinyaSendiri() {
        assertEquals(HasilTempel.KE_DALAM_DIRINYA, bolehTempel("/s/Foto", "/s/Foto", false))
        assertEquals(HasilTempel.KE_DALAM_DIRINYA, bolehTempel("/s/Foto", "/s/Foto/Liburan", true))
        assertEquals(HasilTempel.BOLEH, bolehTempel("/s/Foto", "/s/Foto2", true))
        assertEquals(HasilTempel.TEMPAT_SAMA, bolehTempel("/s/Foto/a.jpg", "/s/Foto", true))
        assertEquals(HasilTempel.BOLEH, bolehTempel("/s/Foto/a.jpg", "/s/Foto", false))
    }

    @Test fun jalurTujuanTidakMenimpa() {
        val ada = setOf("/s/D/a.jpg", "/s/D/a (1).jpg")
        assertEquals("/s/D/a (2).jpg", jalurTujuan("/s/D/", "a.jpg") { it in ada })
        assertEquals("/s/D/b.jpg", jalurTujuan("/s/D", "b.jpg") { it in ada })
    }

    @Test fun cariSemuaKata() {
        assertTrue(cocokCari("Laporan Tahunan 2024.pdf", "laporan 2024"))
        assertFalse(cocokCari("Laporan Tahunan 2024.pdf", "laporan 2025"))
        assertFalse(cocokCari("apa saja", "   "))
    }
}
