package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SampahTest {
    @Test fun simpanDanBacaUlang() {
        val a = listOf(IsiSampah("1", "/s/0/Download/a.pdf", "/s/0/.StorageAnalyzer/sampah/1/a.pdf", 10, 5))
        assertEquals(a, sampahDariTeks(sampahKeTeks(a)))
        assertTrue(sampahDariTeks("rusak").isEmpty())
        assertTrue(sampahDariTeks(null).isEmpty())
    }

    @Test fun sisaHariDibulatkanKeAtas() {
        val isi = IsiSampah("1", "/a", "/b", 1, dihapus = 0)
        assertEquals(30, sisaHari(isi.kedaluwarsa(), 0))
        assertEquals(30, sisaHari(isi.kedaluwarsa(), 1))
        assertEquals(1, sisaHari(isi.kedaluwarsa(), isi.kedaluwarsa() - 1))
        assertEquals(0, sisaHari(isi.kedaluwarsa(), isi.kedaluwarsa() + 5))
    }

    @Test fun pulihTidakMenimpa() {
        val ada = setOf("/d/laporan.pdf", "/d/laporan (1).pdf", "/d/README")
        assertEquals("/d/lain.pdf", jalurPulih("/d/lain.pdf", ada::contains))
        assertEquals("/d/laporan (2).pdf", jalurPulih("/d/laporan.pdf", ada::contains))
        assertEquals("/d/README (1)", jalurPulih("/d/README", ada::contains))
    }

    @Test fun namaAsliMediaSampah() {
        assertEquals("IMG_1.jpg", namaTanpaTrashed(".trashed-1736000000-IMG_1.jpg"))
        assertEquals("biasa.jpg", namaTanpaTrashed("biasa.jpg"))
    }

    @Test fun sampahMasukBarDanSistemBerkurang() {
        val jenis = Jenis.entries.associateWith { 0L } + (Jenis.FOTO to 30L)
        val b = pembagian(terpakai = 100, perJenis = jenis, aplikasi = 40, sampah = 20)
        assertEquals(20L, b.first { it.label == LABEL_SAMPAH }.ukuran)
        assertEquals(10L, b.first { it.label == "Sistem & lainnya" }.ukuran)
        assertEquals(100L, b.sumOf { it.ukuran })
    }
}
