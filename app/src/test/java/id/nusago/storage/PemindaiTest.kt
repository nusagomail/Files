package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class PemindaiTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun tulis(akar: File, jalur: String, ukuran: Int, diubah: Long = 2_000_000_000_000): File {
        val f = File(akar, jalur)
        f.parentFile.mkdirs()
        f.writeBytes(ByteArray(ukuran))
        f.setLastModified(diubah)
        return f
    }

    @Test fun menjumlahkanFolderJenisDanWhatsapp() {
        val akar = tmp.newFolder("emulated0")
        tulis(akar, "DCIM/Camera/a.jpg", 3000)
        tulis(akar, "DCIM/Camera/b.mp4", 5000)
        tulis(akar, "Download/lama.apk", 7000, diubah = 1_000_000_000_000)
        tulis(akar, "catatan.txt", 10)
        tulis(akar, "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/Sent/x.jpg", 400)
        tulis(akar, "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Video/y.mp4", 600)
        tulis(akar, "Android/data/com.contoh/rahasia.bin", 99999)

        val h = pindai(akar, AturanPindai(batasLama = 1_500_000_000_000))

        assertEquals(16010L, h.total)
        assertEquals(6, h.jumlahFile)
        assertEquals(3400L, h.ukuranPerJenis[Jenis.FOTO])
        assertEquals(5600L, h.ukuranPerJenis[Jenis.VIDEO])
        assertEquals(7000L, h.ukuranPerJenis[Jenis.ARSIP])
        assertEquals(10L, h.ukuranPerJenis[Jenis.DOKUMEN])

        // Subfolder urut dari yang terbesar; Android/data dilewati.
        assertEquals(listOf("DCIM", "Download", "Android"), h.akar.anak.map { it.nama })
        assertEquals(1000L, h.akar.anak.first { it.nama == "Android" }.ukuran)
        assertEquals(10L, h.akar.ukuranFileLangsung)

        assertEquals(listOf("lama.apk", "b.mp4", "a.jpg"), h.terbesar.take(3).map { it.nama })
        assertEquals(listOf("lama.apk"), h.lama.map { it.nama })

        assertEquals(1000L, h.whatsapp.total)
        assertEquals(400L, h.whatsapp.terkirim[KategoriWa.GAMBAR])
        assertEquals(1, h.whatsapp.jumlah[KategoriWa.VIDEO])
        assertEquals(mapOf("com.whatsapp" to 1000L), h.mediaPerPaket)
    }

    @Test fun tautanSimbolikTidakDiikuti() {
        val akar = tmp.newFolder("akar")
        tulis(akar, "asli/a.bin", 100)
        Files.createSymbolicLink(File(akar, "tautan").toPath(), File(akar, "asli").toPath())
        val h = pindai(akar, AturanPindai(batasLama = 0))
        assertEquals(100L, h.total)
    }

    @Test fun mencariFolderDanRantai() {
        val akar = tmp.newFolder("akar")
        tulis(akar, "a/b/c/d.bin", 5)
        val h = pindai(akar, AturanPindai(batasLama = 0))
        val c = h.akar.cari(File(akar, "a/b/c").absolutePath)!!
        assertEquals(listOf("akar", "a", "b", "c"), c.rantai().map { it.nama })
        assertEquals(5L, h.akar.ukuran)
    }

    @Test(expected = DibatalkanException::class)
    fun bisaDibatalkan() {
        val akar = tmp.newFolder("akar")
        tulis(akar, "a.bin", 1)
        pindai(akar, AturanPindai(batasLama = 0), dibatalkan = { true })
    }

    @Test fun teratasMenyimpanYangTerbesar() {
        val t = Teratas<Long>(3) { it }
        listOf(5L, 1, 9, 3, 7, 2).forEach(t::tambah)
        assertEquals(listOf(9L, 7, 5), t.hasil())
        assertTrue(Teratas<Long>(3) { it }.hasil().isEmpty())
    }
}
