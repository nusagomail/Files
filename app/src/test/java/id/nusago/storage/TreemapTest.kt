package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TreemapTest {
    private fun luas(k: Kotak) = k.lebar * k.tinggi

    @Test fun luasSebandingDanDalamBatas() {
        val nilai = listOf(6L, 6, 4, 3, 2, 2, 1)
        val k = susunTreemap(nilai, 600f, 400f)
        val skala = 600f * 400f / nilai.sum()
        nilai.forEachIndexed { i, v -> assertEquals(v * skala, luas(k[i]), 0.5f) }
        k.forEach {
            assertTrue(it.x >= -0.01f && it.y >= -0.01f)
            assertTrue(it.x + it.lebar <= 600.01f && it.y + it.tinggi <= 400.01f)
        }
    }

    @Test fun tidakTumpangTindih() {
        val k = susunTreemap(listOf(50L, 30, 10, 5, 3, 1, 1), 300f, 300f)
        for (a in k.indices) for (b in k.indices) if (a < b) {
            val x = minOf(k[a].x + k[a].lebar, k[b].x + k[b].lebar) - maxOf(k[a].x, k[b].x)
            val y = minOf(k[a].y + k[a].tinggi, k[b].y + k[b].tinggi) - maxOf(k[a].y, k[b].y)
            assertTrue("kotak $a dan $b bertumpuk", x <= 0.01f || y <= 0.01f)
        }
    }

    @Test fun urutanMasukanDipertahankanDanNolKosong() {
        val k = susunTreemap(listOf(1L, 0, 9), 100f, 100f)
        assertTrue(luas(k[2]) > luas(k[0]))
        assertEquals(0f, luas(k[1]))
        assertTrue(susunTreemap(emptyList(), 10f, 10f).isEmpty())
    }
}
