package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class SaringTest {
    private val zona = TimeZone.getTimeZone("Asia/Jakarta")
    private val hari = 24 * 3600 * 1000L
    // 19 Des 2026 10.00 WIB
    private val sekarang = 1_797_649_200_000L

    private fun f(nama: String, ukuran: Long, diubah: Long, jenis: Jenis, folder: Boolean = false) =
        InfoFile("/x/$nama", nama, ukuran, diubah, jenis, folder)

    @Test fun waktu() {
        assertTrue(Waktu.HARI_INI.cocok(sekarang - 3_600_000, sekarang, zona))
        assertFalse(Waktu.HARI_INI.cocok(sekarang - 11 * 3_600_000, sekarang, zona)) // kemarin 23.00 WIB
        assertTrue(Waktu.MINGGU.cocok(sekarang - 6 * hari, sekarang, zona))
        assertFalse(Waktu.MINGGU.cocok(sekarang - 8 * hari, sekarang, zona))
        assertTrue(Waktu.BULAN.cocok(sekarang - 29 * hari, sekarang, zona))
        assertTrue(Waktu.TAHUN_INI.cocok(sekarang - 300 * hari, sekarang, zona))
        assertFalse(Waktu.TAHUN_INI.cocok(sekarang - 360 * hari, sekarang, zona))
        assertTrue(Waktu.LAMA.cocok(sekarang - 400 * hari, sekarang, zona))
        assertFalse(Waktu.LAMA.cocok(sekarang - 100 * hari, sekarang, zona))
        assertFalse(Waktu.LAMA.cocok(0, sekarang, zona)) // tanggal tidak diketahui
    }

    @Test fun ukuranBerbasis1000() {
        assertTrue(SaringUkuran.KECIL.cocok(999_999))
        assertFalse(SaringUkuran.KECIL.cocok(1_000_000))
        assertTrue(SaringUkuran.SEDANG.cocok(1_000_000))
        assertTrue(SaringUkuran.RAKSASA.cocok(4_000_000_000))
    }

    @Test fun terapkanMenyaringLaluMengurutkan() {
        val daftar = listOf(
            f("lama.mp4", 2_000_000_000, sekarang - 500 * hari, Jenis.VIDEO),
            f("baru.mp4", 300_000_000, sekarang - hari, Jenis.VIDEO),
            f("Video", 9_000_000_000, 0, Jenis.LAINNYA, folder = true),
            f("foto.jpg", 3_000_000, sekarang - 2 * hari, Jenis.FOTO),
        )
        val video = terapkan(daftar, Saringan(urutan = Urutan.TERLAMA, jenis = Jenis.VIDEO), sekarang, zona)
        assertEquals(listOf("lama.mp4", "baru.mp4"), video.map { it.nama })
        val besar = terapkan(daftar, Saringan(urutan = Urutan.TERKECIL, ukuran = SaringUkuran.BESAR), sekarang, zona)
        assertEquals(listOf("baru.mp4"), besar.map { it.nama })
        val lama = terapkan(daftar, Saringan(waktu = Waktu.LAMA), sekarang, zona)
        assertEquals(listOf("lama.mp4"), lama.map { it.nama })
        assertEquals(listOf("baru.mp4", "foto.jpg", "lama.mp4", "Video"),
            terapkan(daftar, Saringan(urutan = Urutan.NAMA), sekarang, zona).map { it.nama })
        assertFalse(Saringan(urutan = Urutan.TERLAMA).aktif)
        assertTrue(Saringan(waktu = Waktu.MINGGU).aktif)
    }
}
