package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class IngatanTest {
    @get:Rule val tmp = TemporaryFolder()
    private val foto = InfoFile("/sdcard/DCIM/a.jpg", "a.jpg", 2_000_000, 1_700_000_000_000, Jenis.FOTO)

    @Test fun tersimpanDanTerbacaLagi() {
        val b = tmp.newFile("ingatan.txt")
        Ingatan(b).apply { this["k1"] = "satu"; this["k2"] = "dua"; simpan() }
        val lagi = Ingatan(b)
        assertEquals("satu", lagi["k1"])
        assertEquals("dua", lagi["k2"])
        assertNull(lagi["k3"])
    }

    @Test fun fileYangBerubahPunyaKunciBaru() {
        val k = Ingatan.kunci("foto", foto)
        assertNotEquals(k, Ingatan.kunci("foto", foto.copy(ukuran = 2_000_001)))
        assertNotEquals(k, Ingatan.kunci("foto", foto.copy(diubah = foto.diubah + 1)))
        assertNotEquals(k, Ingatan.kunci("sha", foto))
        assertFalse(Ingatan.kunci("foto", foto.copy(jalur = "/a\tb")).substringAfter('|').contains('\t'))
    }

    @Test fun barisTerlamaDibuangSaatPenuh() {
        val ing = Ingatan(tmp.newFile("i.txt"), maks = 2)
        ing["a"] = "1"; ing["b"] = "2"; ing["c"] = "3"
        assertNull(ing["a"])
        assertEquals(2, ing.ukuran())
    }

    @Test fun berkasRusakTidakMembuatGagal() {
        val b = tmp.newFile("r.txt").apply { writeText("tanpa tab\n\tkosong\nk\tv\n") }
        assertEquals("v", Ingatan(b)["k"])
    }

    @Test fun sidikBolakBalik() {
        val video = SidikMirip(foto.copy(jenis = Jenis.VIDEO), -1234567890123L, 1920, 1080, 15_000)
        assertEquals(video, bacaSidikTersimpan(video.file, simpanSidik(video)))
        val f = SidikMirip(foto, 42L, 4000, 3000)
        assertEquals(f, bacaSidikTersimpan(foto, simpanSidik(f)))
        assertNull(bacaSidikTersimpan(foto, TAK_TERBACA))
    }
}
