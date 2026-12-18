package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RiwayatTest {
    private fun catatan(waktu: Long, foto: Long, folder: Map<String, Long>, aplikasi: Long? = null) = Catatan(
        waktu = waktu, total = 1000, terpakai = 500 + foto,
        perJenis = Jenis.entries.associateWith { 0L } + (Jenis.FOTO to foto),
        folderAtas = folder, whatsapp = 7, aplikasi = aplikasi,
    )

    @Test fun simpanDanBacaUlang() {
        val a = catatan(1, 100, mapOf("DCIM" to 100L), aplikasi = 42)
        val b = catatan(2, 200, mapOf("DCIM" to 200L))
        assertEquals(listOf(a, b), riwayatDariTeks(riwayatKeTeks(listOf(a, b))))
    }

    @Test fun teksRusakJadiKosong() {
        assertTrue(riwayatDariTeks(null).isEmpty())
        assertTrue(riwayatDariTeks("bukan json").isEmpty())
    }

    @Test fun riwayatDibatasi() {
        val daftar = (1..40L).map { catatan(it, 0, emptyMap()) }
        val baca = riwayatDariTeks(riwayatKeTeks(daftar))
        assertEquals(BATAS_RIWAYAT, baca.size)
        assertEquals(40L, baca.last().waktu)
    }

    @Test fun bandingkanFolderUrutPerubahanTerbesar() {
        val lama = catatan(1, 100_000_000, mapOf("DCIM" to 100_000_000L, "Download" to 50_000_000L, "Kecil" to 10L))
        val baru = catatan(2, 300_000_000, mapOf("DCIM" to 300_000_000L, "Movies" to 80_000_000L, "Kecil" to 900L))
        val p = bandingkan(lama, baru)
        assertEquals(200_000_000L, p.terpakai.selisih)
        assertEquals(listOf("DCIM", "Movies", "Download"), p.folder.map { it.label })
        assertEquals(-50_000_000L, p.folder.last().selisih)
        assertEquals(200_000_000L, p.jenis.first { it.label == "Foto" }.selisih)
    }
}
