package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.assertEquals
import org.junit.Test

class PembagianTest {
    private val jenis = Jenis.entries.associateWith { 0L } + mapOf(Jenis.FOTO to 30L, Jenis.VIDEO to 20L)

    @Test fun denganAplikasi() {
        val b = pembagian(terpakai = 100, perJenis = jenis, aplikasi = 40)
        assertEquals(40L, b.first { it.label == "Aplikasi" }.ukuran)
        assertEquals(10L, b.first { it.label == "Sistem & lainnya" }.ukuran)
        assertEquals(100L, b.sumOf { it.ukuran })
    }

    @Test fun tanpaIzinAplikasiDigabungSistem() {
        val b = pembagian(terpakai = 100, perJenis = jenis, aplikasi = null)
        assertEquals(50L, b.first { it.label == "Aplikasi & sistem" }.ukuran)
    }

    @Test fun sisaTidakNegatif() {
        val b = pembagian(terpakai = 60, perJenis = jenis, aplikasi = 40)
        assertEquals(0L, b.first { it.label == "Sistem & lainnya" }.ukuran)
    }

    @Test fun mediaAplikasiTidakDihitungDuaKali() {
        val wa = UkuranAplikasi("com.whatsapp", "WhatsApp", aplikasi = 100, data = 1000, cache = 50, sistem = false)
        val lain = UkuranAplikasi("com.lain", "Lain", aplikasi = 10, data = 5, cache = 0, sistem = false)
        val media = mapOf("com.whatsapp" to 800L, "com.lain" to 999L)
        assertEquals(200L, dataTanpaMedia(wa, media))
        assertEquals(0L, dataTanpaMedia(lain, media))
        assertEquals(310L, totalAplikasi(listOf(wa, lain), media))
    }
}
