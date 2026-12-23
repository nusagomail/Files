package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

class SimpananTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun tulis(akar: File, jalur: String, ukuran: Int, diubah: Long = 2_000_000_000_000) {
        val f = File(akar, jalur)
        f.parentFile.mkdirs()
        f.writeBytes(ByteArray(ukuran))
        f.setLastModified(diubah)
    }

    private fun pohon(f: Folder): String =
        "${f.nama}:${f.jalur}:${f.ukuran}:${f.jumlahFile}:${f.ukuranFileLangsung}:${f.terbaca}[" + f.anak.joinToString(",") { pohon(it) } + "]"

    @Test fun hasilPindaiTersimpanDanTerbacaSama() {
        val akar = tmp.newFolder("emulated0")
        tulis(akar, "DCIM/Camera/a.jpg", 300_000)
        tulis(akar, "DCIM/Camera/b.jpg", 300_000)
        tulis(akar, "Download/lama.apk", 7000, diubah = 1_000_000_000_000)
        tulis(akar, "Android/media/com.whatsapp/WhatsApp/Media/.Statuses/s.mp4", 600)
        tulis(akar, "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/Sent/x.jpg", 400)
        File(akar, "Kosong/Dalam").mkdirs()
        val h = pindai(akar, AturanPindai(batasLama = 1_500_000_000_000))

        val b = ByteArrayOutputStream().also { simpanHasil(h, it) }.toByteArray()
        val m = bacaHasil(ByteArrayInputStream(b))!!

        assertEquals(pohon(h.akar), pohon(m.akar))
        assertEquals(h.copy(akar = m.akar), m)
    }

    @Test fun berkasRusakDibacaNull() {
        assertNull(bacaHasil(ByteArrayInputStream(byteArrayOf(1, 2, 3))))
    }

    @Test fun hasilCariMembuangFileYangSudahTidakAda() {
        fun f(n: String) = InfoFile("/x/$n", n, 100_000, 1, Jenis.FOTO)
        val teks = kelompokKeTeks(listOf(Duplikat(listOf(f("a.jpg"), f("a (1).jpg"))), Duplikat(listOf(f("b.jpg"), f("b2.jpg"), f("b3.jpg")))))
        val sekarang = listOf(f("a.jpg"), f("b.jpg"), f("b3.jpg"))
        assertEquals(listOf(Duplikat(listOf(f("b.jpg"), f("b3.jpg")))), kelompokDariTeks(teks, sekarang))
        // Kembar: tanpa b.jpg (yang disimpan), b2 dan b3 belum tentu saling kembar.
        assertEquals(1, kelompokDariTeks(teks, listOf(f("b2.jpg"), f("b3.jpg"))).size)
        assertEquals(0, kelompokDariTeks(teks, listOf(f("b2.jpg"), f("b3.jpg")), isiSama = false).size)
    }
}
