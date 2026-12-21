package id.nusago.storage

import id.nusago.storage.hitung.*
import id.nusago.storage.sistem.SampahAplikasi
import id.nusago.storage.sistem.hapusPohon
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.nio.file.Files

/** Tempat sampah aplikasi dengan file sungguhan di folder sementara. */
@RunWith(RobolectricTestRunner::class)
class SampahAplikasiTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var akar: File
    private val indeks get() = File(akar, ".StorageAnalyzer/sampah.json")
    private val sampah get() = SampahAplikasi(RuntimeEnvironment.getApplication(), akar)

    @Before fun siapkan() { akar = tmp.newFolder("penyimpanan") }

    private fun tulis(j: String, isi: String = "halo") = File(akar, j).apply { parentFile!!.mkdirs(); writeText(isi) }
    private fun info(f: File) = InfoFile(f.absolutePath, f.name, 4, 1L, jenisDari(f.name), f.isDirectory)

    @Test fun folderBerisiTerhapusPermanenSetelah30Hari() {
        tulis("Dokumen/2026/a.pdf"); tulis("Dokumen/b.pdf")
        assertEquals(1, sampah.pindahkan(listOf(info(File(akar, "Dokumen"))), 0).size)
        sampah.bersihkanKedaluwarsa(29 * MS_HARI)
        assertEquals(1, sampah.daftar().size)
        assertEquals(4, sampah.bersihkanKedaluwarsa(30 * MS_HARI))
        assertEquals(emptyList<IsiSampah>(), sampah.daftar())
        assertEquals("tidak ada sisa di disk", 0, File(akar, ".StorageAnalyzer/sampah").list()!!.size)
    }

    @Test fun folderDipulihkanBesertaIsinya() {
        tulis("Dokumen/2026/a.pdf", "isi a")
        sampah.pindahkan(listOf(info(File(akar, "Dokumen"))), 0)
        assertFalse(File(akar, "Dokumen").exists())
        assertEquals(1, sampah.pulihkan(sampah.daftar().map { it.id }.toSet()))
        assertEquals("isi a", File(akar, "Dokumen/2026/a.pdf").readText())
    }

    @Test fun daftarRusakTidakMenghilangkanIsiSampah() {
        sampah.pindahkan(listOf(info(tulis("Kerja/a.pdf", "isi a"))), 5 * MS_HARI)
        indeks.writeText(indeks.readText().dropLast(5))
        val a = sampah.daftar().single()
        assertEquals("a.pdf", a.nama)
        assertEquals("batas 30 hari tetap dari saat dihapus", 5 * MS_HARI, a.dihapus)
        sampah.pindahkan(listOf(info(tulis("b.pdf"))), 6 * MS_HARI)
        assertEquals(setOf("a.pdf", "b.pdf"), sampah.daftar().map { it.nama }.toSet())
        // Asalnya tidak diketahui lagi, jadi dipulihkan ke Download.
        assertEquals(1, sampah.pulihkan(setOf(a.id)))
        assertEquals("isi a", File(akar, "Download/a.pdf").readText())
    }

    @Test fun aplikasiMatiDiTengahMemindahkanTetapIngatFolderAsal() {
        val file = listOf(info(tulis("Kerja/a.pdf")), info(tulis("Kerja/b.pdf")))
        var ke = 0
        val mati = SampahAplikasi(RuntimeEnvironment.getApplication(), akar) { dari, tujuan ->
            if (++ke == 2) throw IllegalStateException("aplikasi mati")
            dari.renameTo(tujuan)
        }
        assertThrows(IllegalStateException::class.java) { mati.pindahkan(file, 0) }
        assertEquals(listOf(file[0].jalur), sampah.daftar().map { it.asal })
        assertTrue(File(file[1].jalur).exists())
    }

    @Test fun jalurDiLuarFolderSampahDiDaftarDiabaikan() {
        val foto = tulis("DCIM/foto.jpg")
        for (lokasi in listOf(foto.parent!!, "${akar.absolutePath}/.StorageAnalyzer/sampah/../../DCIM")) {
            indeks.parentFile!!.mkdirs()
            indeks.writeText(sampahKeTeks(listOf(IsiSampah("0-0", foto.parent!!, lokasi, 4, 0))))
            sampah.bersihkanKedaluwarsa(100 * MS_HARI)
            assertTrue(foto.exists())
        }
    }

    @Test fun hapusPohonTidakMengikutiTautan() {
        val foto = tulis("DCIM/foto.jpg")
        val d = File(akar, "Buang").apply { mkdirs() }
        Files.createSymbolicLink(File(d, "tautan").toPath(), foto.parentFile!!.toPath())
        assertTrue(hapusPohon(d))
        assertFalse(d.exists())
        assertTrue(foto.exists())
    }
}
