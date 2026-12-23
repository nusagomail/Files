package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BersihTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun tulis(akar: File, jalur: String, isi: ByteArray, diubah: Long = 1_700_000_000_000): File {
        val f = File(akar, jalur)
        f.parentFile!!.mkdirs()
        f.writeBytes(isi)
        f.setLastModified(diubah)
        return f
    }

    private fun bytes(n: Int, isi: Int = 1) = ByteArray(n) { isi.toByte() }

    @Test fun pemindaiMengumpulkanBahanSaran() {
        val akar = tmp.newFolder("0")
        tulis(akar, "Download/a.apk", bytes(10))
        tulis(akar, "Android/media/com.whatsapp/WhatsApp/Media/.Statuses/s.jpg", bytes(5))
        tulis(akar, "Android/media/com.whatsapp/WhatsApp/Media/.Statuses/.nomedia", bytes(0))
        tulis(akar, "DCIM/.trashed-1736000000-IMG.jpg", bytes(700))
        tulis(akar, ".StorageAnalyzer/sampah/1/x.pdf", bytes(900))
        tulis(akar, "DCIM/besar1.jpg", bytes(150_000))
        tulis(akar, "Pictures/besar2.jpg", bytes(150_000))
        tulis(akar, "Pictures/kecil1.jpg", bytes(50))
        tulis(akar, "Pictures/kecil2.jpg", bytes(50))
        val h = pindai(akar, AturanPindai(batasLama = 0))
        assertEquals(listOf("a.apk"), h.apk.map { it.nama })
        assertEquals(listOf("s.jpg"), h.statusWa.map { it.nama })
        assertEquals(700L, h.sampahMedia)
        // File sampah tidak ikut ukuran folder maupun daftar.
        assertEquals(10L + 5 + 300_000 + 100, h.total)
        assertTrue(h.terbesar.none { it.nama.startsWith(".trashed") })
        assertEquals(listOf(listOf("besar1.jpg", "besar2.jpg")), h.ukuranSama.map { k -> k.map { it.nama }.sorted() })
    }

    @Test fun tanpaMengurangiSemuaAngka() {
        val akar = tmp.newFolder("0")
        tulis(akar, "DCIM/Camera/a.jpg", bytes(300))
        tulis(akar, "DCIM/Camera/b.jpg", bytes(200))
        tulis(akar, "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Video/Sent/v.mp4", bytes(1000))
        tulis(akar, "Download/x.apk", bytes(50))
        val h = pindai(akar, AturanPindai(batasLama = Long.MAX_VALUE))
        val hapus = h.terbesar.filter { it.nama == "v.mp4" || it.nama == "a.jpg" || it.nama == "x.apk" }
        val b = h.tanpa(hapus)

        assertEquals(200L, b.total)
        assertEquals(200L, b.ukuranPerJenis[Jenis.FOTO])
        assertEquals(0L, b.ukuranPerJenis[Jenis.VIDEO])
        assertEquals(1, b.jumlahFile)
        assertEquals(0L, b.whatsapp.total)
        assertEquals(0L, b.whatsapp.terkirim[KategoriWa.VIDEO])
        assertEquals(0L, b.mediaPerPaket["com.whatsapp"])
        assertEquals(listOf("b.jpg"), b.terbesar.map { it.nama })
        assertEquals(listOf("b.jpg"), b.lama.map { it.nama })
        assertTrue(b.apk.isEmpty())
        val camera = b.akar.cari(File(akar, "DCIM/Camera").absolutePath)!!
        assertEquals(200L, camera.ukuran)
        assertEquals(1, camera.jumlahFileLangsung)
        // Subfolder terurut ulang: DCIM (200) sekarang di atas Android (0).
        assertEquals("DCIM", b.akar.anak.first().nama)
    }

    @Test fun folderKosongYangAmanDihapus() {
        val akar = tmp.newFolder("0")
        File(akar, "Aplikasi Lama/cache/dalam").mkdirs()
        File(akar, "Pictures/Kosong").mkdirs()
        File(akar, "Music").mkdirs()
        File(akar, ".tersembunyi").mkdirs()
        File(akar, "Android/media/com.x").mkdirs()
        tulis(akar, "Berisi/a.txt", bytes(1))
        File(akar, "Berisi/kosong").mkdirs()
        val h = pindai(akar, AturanPindai(batasLama = 0))
        val k = folderKosong(h.akar).map { it.relatif() }
        assertEquals(listOf("Aplikasi Lama", "Berisi/kosong", "Pictures/Kosong"), k)

        val sesudah = h.tanpaFolder(folderKosong(h.akar))
        assertNull(sesudah.akar.cari(File(akar, "Aplikasi Lama").absolutePath))
        assertEquals(h.jumlahFolder - 5, sesudah.jumlahFolder)
    }

    @Test fun duplikatDibandingkanDariIsi() {
        val akar = tmp.newFolder("0")
        val n = 200_000
        tulis(akar, "WhatsApp/foto.jpg", bytes(n, 7), diubah = 1_700_000_000_000)
        tulis(akar, "DCIM/foto.jpg", bytes(n, 7), diubah = 1_600_000_000_000)
        tulis(akar, "Download/salinan foto.jpg", bytes(n, 7), diubah = 1_700_000_000_000)
        // Ukuran sama, awal sama, tetapi ujungnya beda: bukan duplikat.
        tulis(akar, "Lain/beda.jpg", bytes(n, 7).also { it[n - 1] = 9 })
        val h = pindai(akar, AturanPindai(batasLama = 0))
        val d = cariDuplikat(h.ukuranSama)
        assertEquals(1, d.size)
        assertEquals("DCIM/foto.jpg", d[0].simpan.jalur.substringAfter("/0/"))
        assertEquals(listOf("WhatsApp/foto.jpg", "Download/salinan foto.jpg"), d[0].buang.map { it.jalur.substringAfter("/0/") })
        assertEquals(2L * n, d[0].hemat)
    }

    @Test fun sidikFileSamaUntukIsiSama() {
        val a = tulis(tmp.root, "a", bytes(100, 1))
        val b = tulis(tmp.root, "b", bytes(100, 1))
        assertEquals(sidikFile(a.path), sidikFile(b.path))
        assertNotEquals(sidikFile(a.path), sidikFile(tulis(tmp.root, "c", bytes(100, 2)).path))
        assertNull(sidikFile(File(tmp.root, "tidak-ada").path))
    }

    @Test fun ringkasFileIndonesia() {
        val f = InfoFile("/a", "a", 1_500_000_000, 0, Jenis.VIDEO)
        assertEquals("2 file (3,00 GB)", ringkasFile(listOf(f, f.copy(jalur = "/b"))))
    }

    private fun foto(nama: String) = InfoFile("/s/$nama", nama, 500_000, 1, Jenis.FOTO)
    private fun jaga(dibuang: List<InfoFile>, sama: List<Duplikat>, kembar: List<Duplikat>, ada: Set<InfoFile>) =
        jagaSalinan(dibuang, sama, kembar, sama = { it in ada })

    @Test fun salinanTerakhirDitahanBilaYangDisimpanSudahTidakAda() {
        val (a, b, c) = listOf(foto("a"), foto("b"), foto("c"))
        val grup = listOf(Duplikat(listOf(a, b, c)))
        // Lengkap: semua salinan boleh dibuang.
        assertEquals(PilihanBuang(listOf(b, c), emptyList()), jaga(listOf(b, c), grup, emptyList(), setOf(a, b, c)))
        // a sudah dihapus lewat Galeri: satu salinan ditahan, sisanya tetap boleh.
        assertEquals(PilihanBuang(listOf(c), listOf(b)), jaga(listOf(b, c), grup, emptyList(), setOf(b, c)))
        // File di luar kelompok mana pun tidak ikut diperiksa.
        assertEquals(PilihanBuang(listOf(foto("x")), emptyList()), jaga(listOf(foto("x")), grup, emptyList(), emptySet()))
    }

    @Test fun duaDaftarYangMenyimpanSalinanBerbedaTidakMembuangSemuanya() {
        val (a, b) = listOf(foto("a"), foto("b"))
        val h = jaga(listOf(b, a), listOf(Duplikat(listOf(a, b))), listOf(Duplikat(listOf(b, a))), setOf(a, b))
        assertEquals(PilihanBuang(listOf(a), listOf(b)), h)
    }

    @Test fun salinanSamaPersisBolehHabisBilaVersiTerbaiknyaMasihAda() {
        val (besar, a, b) = listOf(foto("besar"), foto("a"), foto("b"))
        val h = jaga(listOf(b, a), listOf(Duplikat(listOf(a, b))), listOf(Duplikat(listOf(besar, a, b))), setOf(besar, a, b))
        assertEquals(PilihanBuang(listOf(b, a), emptyList()), h)
    }

    @Test fun kembarHanyaDibandingkanDenganYangDisimpan() {
        val (simpan, a, b) = listOf(foto("simpan"), foto("a"), foto("b"))
        val grup = listOf(Duplikat(listOf(simpan, a, b)))
        // Yang disimpan hilang: a dan b belum tentu saling kembar, jadi keduanya ditahan.
        assertEquals(listOf(a, b), jaga(listOf(a, b), emptyList(), grup, setOf(a, b)).ditahan)
        // Yang disimpan dipilih sendiri, salinannya tetap ada.
        assertEquals(PilihanBuang(listOf(simpan), emptyList()), jaga(listOf(simpan), emptyList(), grup, setOf(simpan, a, b)))
    }

    @Test fun fileYangBerubahBukanSalinanLagi() {
        val (a, b) = listOf(foto("a"), foto("b"))
        // b diedit setelah pencarian: isinya tidak ada di tempat lain.
        assertEquals(listOf(b), jaga(listOf(b), listOf(Duplikat(listOf(a, b))), emptyList(), setOf(a)).ditahan)
    }

    @Test fun yangTidakDijagaBolehDibuangSemua() {
        val (a, b) = listOf(foto("a"), foto("b"))
        val h = jagaSalinan(listOf(a, b), listOf(Duplikat(listOf(a, b))), emptyList(), dijaga = { false }, sama = { true })
        assertEquals(PilihanBuang(listOf(a, b), emptyList()), h)
        // a dibuang tanpa dijaga, b dijaga: b tinggal satu-satunya.
        assertEquals(listOf(b), jagaSalinan(listOf(a, b), listOf(Duplikat(listOf(a, b))), emptyList(), dijaga = { it == b }, sama = { true }).ditahan)
    }

    @Test fun kelompokSetelahFileHilang() {
        val (a, b, c) = listOf(foto("a"), foto("b"), foto("c"))
        val grup = listOf(Duplikat(listOf(a, b, c)))
        assertEquals(listOf(Duplikat(listOf(b, c))), sisakan(grup, isiSama = true) { it != a })
        assertEquals(emptyList<Duplikat>(), sisakan(grup, isiSama = false) { it != a })
        assertEquals(listOf(Duplikat(listOf(a, c))), sisakan(grup, isiSama = false) { it != b })
        assertEquals(emptyList<Duplikat>(), sisakan(grup, isiSama = true) { it == a })
    }

    @Test fun masihSamaMembacaDisk() {
        val f = tulis(tmp.root, "a.bin", bytes(100))
        val info = InfoFile(f.path, f.name, f.length(), f.lastModified(), Jenis.LAINNYA)
        assertTrue(masihSama(info))
        f.writeBytes(bytes(101)); f.setLastModified(info.diubah)
        assertFalse(masihSama(info))
        f.delete()
        assertFalse(masihSama(info))
    }
}
