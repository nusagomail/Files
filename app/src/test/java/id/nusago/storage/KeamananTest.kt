package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.*
import org.junit.Test

class KeamananTest {
    private val hari = 24 * 3600 * 1000L
    private val sekarang = 1000 * hari

    private fun apl(
        nama: String,
        pemasang: String? = "com.android.vending",
        izin: Set<Izin> = emptySet(),
        khusus: Set<AksesKhusus> = emptySet(),
        ikon: Boolean = true,
        terakhir: Long? = sekarang,
        sistem: Boolean = false,
    ) = InfoKeamanan("p.$nama", nama, sistem, pemasang, pemasang?.let { "Toko" }, ikon, terakhir, izin, khusus)

    @Test fun aplikasiBiasaDariPlayStoreTidakDitandai() {
        val t = periksaKeamanan(listOf(apl("Kamera", izin = setOf(Izin.KAMERA))), sekarang, "saya")
        assertTrue(t.isEmpty())
    }

    @Test fun aksesBeratDanLuarTokoDiperhatikan() {
        val t = periksaKeamanan(
            listOf(
                apl("Senter", khusus = setOf(AksesKhusus.AKSESIBILITAS)),
                apl("Mod", pemasang = "com.android.chrome", izin = setOf(Izin.SMS)),
                apl("Game", pemasang = null),
                apl("Peluncur", khusus = setOf(AksesKhusus.OVERLAY)),
                apl("Bawaan", khusus = setOf(AksesKhusus.ADMIN), sistem = true),
                apl("Saya", khusus = setOf(AksesKhusus.PENGGUNAAN)),
            ),
            sekarang, "p.Saya",
        )
        assertEquals(listOf("Mod", "Senter", "Game", "Peluncur"), t.map { it.aplikasi.nama })
        assertEquals(listOf(Tingkat.PERHATIKAN, Tingkat.PERHATIKAN, Tingkat.PERIKSA, Tingkat.PERIKSA), t.map { it.tingkat })
        assertTrue(t[0].alasan.any { "luar toko" in it })
    }

    @Test fun tanpaIkonDariLuarTokoDiperhatikan() {
        val t = periksaKeamanan(listOf(apl("Siluman", pemasang = null, ikon = false)), sekarang, "saya")
        assertEquals(Tingkat.PERHATIKAN, t.single().tingkat)
    }

    @Test fun lamaTidakDibukaTetapiMemegangIzin() {
        val t = periksaKeamanan(
            listOf(
                apl("Ojek", izin = setOf(Izin.LOKASI, Izin.KAMERA), terakhir = sekarang - 120 * hari),
                apl("Baru", izin = setOf(Izin.LOKASI), terakhir = sekarang - 10 * hari),
                apl("Tanpa izin", terakhir = sekarang - 300 * hari),
                apl("Tidak diketahui", izin = setOf(Izin.LOKASI), terakhir = null),
            ),
            sekarang, "saya",
        )
        assertEquals("Tidak dibuka 120 hari, tetapi masih boleh memakai kamera, lokasi", t.single().alasan.single())
    }

    @Test fun pemegangIzinTanpaAplikasiBawaan() {
        val m = pemegangIzin(listOf(apl("b", izin = setOf(Izin.KAMERA)), apl("A", izin = setOf(Izin.KAMERA)), apl("s", izin = setOf(Izin.KAMERA), sistem = true)))
        assertEquals(listOf("A", "b"), m[Izin.KAMERA]!!.map { it.nama })
        assertEquals(emptyList<InfoKeamanan>(), m[Izin.SMS])
    }

    @Test fun aktifLatarUrutDanTanpaDiriSendiri() {
        val d = listOf(
            PakaiLatar("a", "A", false, 30_000, 0),
            PakaiLatar("b", "B", false, 7_200_000, 0),
            PakaiLatar("c", "C", true, 600_000, 0),
            PakaiLatar("saya", "Saya", false, 9_000_000, 0),
        )
        assertEquals(listOf("b", "c"), aktifLatar(d, "saya").map { it.paket })
    }

    @Test fun durasi() {
        assertEquals("kurang dari 1 menit", formatDurasi(30_000))
        assertEquals("45 menit", formatDurasi(45 * 60_000L))
        assertEquals("2 jam", formatDurasi(120 * 60_000L))
        assertEquals("2 jam 5 menit", formatDurasi(125 * 60_000L))
    }
}
