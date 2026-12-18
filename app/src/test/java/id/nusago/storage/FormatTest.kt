package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

class FormatTest {
    @Test fun ukuranBerbasis1000DenganKomaDesimal() {
        assertEquals("0 B", formatUkuran(0))
        assertEquals("999 B", formatUkuran(999))
        assertEquals("1,00 KB", formatUkuran(1000))
        assertEquals("1,50 MB", formatUkuran(1_500_000))
        assertEquals("12,3 GB", formatUkuran(12_340_000_000))
        assertEquals("128 GB", formatUkuran(128_000_000_000))
        assertEquals("1,00 TB", formatUkuran(999_600_000_000))
    }

    @Test fun selisihBertanda() {
        assertEquals("+2,00 MB", formatSelisih(2_000_000))
        assertEquals("−300 KB", formatSelisih(-300_000))
        assertEquals("0 B", formatSelisih(0))
    }

    @Test fun angkaDanPersenGayaIndonesia() {
        assertEquals("1.234.567", formatAngka(1_234_567))
        assertEquals("25,3%", formatPersen(0.253))
    }

    @Test fun tanggalIndonesia() {
        val wib = TimeZone.getTimeZone("Asia/Jakarta")
        // 2025-03-05 07:07 UTC = 14.07 WIB
        assertEquals("5 Mar 2025 14.07", formatWaktu(1741158420000, wib))
        assertEquals("5 Mar 2025", formatTanggal(1741158420000, wib))
    }
}
