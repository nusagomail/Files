package id.nusago.storage

import id.nusago.storage.sistem.GagalOperasi
import id.nusago.storage.sistem.Pemindah
import id.nusago.storage.sistem.buatFolder
import id.nusago.storage.sistem.gantiNama
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class PemindahTest {
    @get:Rule val tmp = TemporaryFolder()
    private val ctx get() = RuntimeEnvironment.getApplication()

    private fun tulis(akar: File, j: String, isi: String) = File(akar, j).apply { parentFile!!.mkdirs(); writeText(isi) }

    @Test fun salinFolderBesertaIsinyaTanpaMenimpa() {
        val a = tmp.newFolder("a")
        tulis(a, "Foto/1.jpg", "satu")
        tulis(a, "Foto/Liburan/2.jpg", "dua")
        val tujuan = tmp.newFolder("b")
        tulis(tujuan, "Foto/lama.txt", "jangan ditimpa")
        val hasil = Pemindah(ctx).jalankan(File(a, "Foto"), tujuan, pindah = false)
        assertEquals("Foto (1)", hasil.name)
        assertEquals("dua", File(hasil, "Liburan/2.jpg").readText())
        assertTrue(File(a, "Foto/1.jpg").exists())
        assertEquals("jangan ditimpa", File(tujuan, "Foto/lama.txt").readText())
    }

    @Test fun pindahFile() {
        val a = tmp.newFolder("a")
        val f = tulis(a, "catatan.txt", "isi")
        val tujuan = tmp.newFolder("b")
        val hasil = Pemindah(ctx).jalankan(f, tujuan, pindah = true)
        assertFalse(f.exists())
        assertEquals("isi", hasil.readText())
        assertEquals(tujuan.absolutePath, hasil.parentFile!!.absolutePath)
    }

    @Test fun tidakBolehKeDalamDirinyaSendiri() {
        val a = tmp.newFolder("a")
        tulis(a, "Foto/1.jpg", "satu")
        val dalam = File(a, "Foto/Sub").apply { mkdirs() }
        assertThrows(GagalOperasi::class.java) { Pemindah(ctx).jalankan(File(a, "Foto"), dalam, pindah = true) }
        assertTrue(File(a, "Foto/1.jpg").exists())
    }

    @Test fun gantiNamaDanFolderBaru() {
        val a = tmp.newFolder("a")
        val f = tulis(a, "lama.txt", "x")
        tulis(a, "ada.txt", "y")
        assertThrows(GagalOperasi::class.java) { gantiNama(ctx, f, "ada.txt") }
        assertThrows(GagalOperasi::class.java) { gantiNama(ctx, f, "a/b") }
        assertEquals("baru.txt", gantiNama(ctx, f, "baru.txt").name)
        assertTrue(buatFolder(a, "Arsip").isDirectory)
        assertThrows(GagalOperasi::class.java) { buatFolder(a, "Arsip") }
    }

    @Test fun folderYangTidakTerbacaTidakIkutTerhapusSaatDipindah() {
        val a = tmp.newFolder("a")
        val foto = tulis(a, "Foto/1.jpg", "satu")
        // Pindah ke penyimpanan lain (rename gagal), dan isi foldernya sempat tidak bisa dibaca saat disalin.
        var dibaca = 0
        val sumber = object : File(a, "Foto") {
            override fun renameTo(dest: File) = false
            override fun listFiles(): Array<File>? = if (dibaca++ == 0) null else super.listFiles()
        }
        assertThrows(GagalOperasi::class.java) { Pemindah(ctx).jalankan(sumber, tmp.newFolder("b"), pindah = true) }
        assertTrue(foto.exists())
    }
}
