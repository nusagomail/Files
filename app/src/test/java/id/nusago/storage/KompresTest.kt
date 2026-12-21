package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.*
import org.junit.Test

class KompresTest {
    @Test fun bitrateKameraHpDikompres() {
        // 1080p30 H.264 dari kamera HP sekitar 17 Mbps → tujuan sekitar 6,2 Mbps.
        assertEquals(6_220_800L, bitrateTujuan(1920, 1080, 30f, 17_000_000))
        // 4K30 sekitar 48 Mbps → 24,9 Mbps.
        assertEquals(24_883_200L, bitrateTujuan(3840, 2160, 30f, 48_000_000))
        // fps tidak terbaca dianggap 30, fps di atas 60 dibatasi 60.
        assertEquals(6_220_800L, bitrateTujuan(1920, 1080, 0f, 17_000_000))
        assertEquals(12_441_600L, bitrateTujuan(1920, 1080, 120f, 40_000_000))
    }

    @Test fun videoYangSudahHematTidakDikompres() {
        assertNull(bitrateTujuan(848, 480, 30f, 1_500_000)) // video WhatsApp
        assertNull(bitrateTujuan(1920, 1080, 30f, 7_000_000))
        assertNull(bitrateTujuan(0, 1080, 30f, 17_000_000))
        // Video kecil memakai batas bawah 2 Mbps.
        assertEquals(BITRATE_MIN, bitrateTujuan(640, 360, 30f, 4_000_000))
    }

    @Test fun hasilDisimpanBilaHematMinimal10Persen() {
        assertTrue(layakDisimpan(100, 90))
        assertFalse(layakDisimpan(100, 91))
        assertFalse(layakDisimpan(100, 0))
        assertEquals("59%", persenHemat(1000, 410))
        assertEquals("0%", persenHemat(1000, 1200))
    }

    @Test fun nama() {
        assertEquals("VID_1 (kecil).mp4", namaKecil("VID_1.mp4"))
        assertEquals("film (kecil).mp4", namaKecil("film.mkv"))
    }

    @Test fun hasilTerpotongTidakUtuh() {
        assertTrue(durasiUtuh(60_000, 60_000))
        assertTrue(durasiUtuh(60_000, 59_200))
        assertFalse("terpotong 10 detik", durasiUtuh(60_000, 50_000))
        assertFalse("hasil tidak terbaca", durasiUtuh(60_000, 0))
        assertFalse("tidak bisa dibandingkan", durasiUtuh(0, 60_000))
    }
}
