package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.assertEquals
import org.junit.Test

class PenampilTest {
    @Test fun tampilanMenurutEkstensi() {
        assertEquals(Tampilan.GAMBAR, tampilanDari("IMG_1.JPG"))
        assertEquals(Tampilan.VIDEO, tampilanDari("film.mkv"))
        assertEquals(Tampilan.AUDIO, tampilanDari("PTT-20251110-WA0001.opus"))
        assertEquals(Tampilan.PDF, tampilanDari("Laporan.pdf"))
        assertEquals(Tampilan.TEKS, tampilanDari("catatan.txt"))
        assertEquals(Tampilan.LAIN, tampilanDari("Kontrak.docx"))
        assertEquals(Tampilan.LAIN, tampilanDari("foto.dng"))
        assertEquals(Tampilan.LAIN, tampilanDari("tanpa-ekstensi"))
    }

    @Test fun faktorPerkecilPangkatDua() {
        assertEquals(1, faktorPerkecil(1000, 800, 2048))
        assertEquals(2, faktorPerkecil(4096, 3072, 2048))
        assertEquals(4, faktorPerkecil(9000, 6000, 2048))
        assertEquals(1, faktorPerkecil(2047, 100, 2048))
    }
}
