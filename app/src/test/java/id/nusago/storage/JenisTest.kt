package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.assertEquals
import org.junit.Test

class JenisTest {
    @Test fun jenisDariEkstensi() {
        assertEquals(Jenis.FOTO, jenisDari("IMG_2024.JPG"))
        assertEquals(Jenis.VIDEO, jenisDari("VID-20240101-WA0001.mp4"))
        assertEquals(Jenis.AUDIO, jenisDari("PTT-20240101-WA0001.opus"))
        assertEquals(Jenis.DOKUMEN, jenisDari("laporan.final.pdf"))
        assertEquals(Jenis.ARSIP, jenisDari("app-release.apk"))
        assertEquals(Jenis.LAINNYA, jenisDari("tanpa_ekstensi"))
        assertEquals(Jenis.LAINNYA, jenisDari(".nomedia"))
        assertEquals(Jenis.LAINNYA, jenisDari("berkas."))
    }
}
