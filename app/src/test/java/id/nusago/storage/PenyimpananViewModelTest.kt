package id.nusago.storage

import android.app.Application
import android.app.PendingIntent
import android.app.usage.StorageStatsManager
import android.content.ClipData
import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Looper
import android.os.storage.StorageManager
import android.provider.MediaStore
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import id.nusago.storage.hitung.InfoFile
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowEnvironment
import java.io.File

/** MediaStore tiruan: mengenal file .jpg, dan menolak permintaan lebih dari 2.000 media seperti Android 16. */
class MediaTiruan : ContentProvider() {
    val permintaan = mutableListOf<Int>()
    var tolakSemua = false

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        @Suppress("DEPRECATION")
        val n = extras!!.getParcelable<ClipData>("clip_data")!!.itemCount
        require(!tolakSemua) { "media tidak dikenal" }
        require(n <= 2000) { "Attempting to send more than 2000 uris" }
        permintaan += n
        val i = PendingIntent.getActivity(context, permintaan.size, Intent("minta"), PendingIntent.FLAG_IMMUTABLE)
        return Bundle().apply { putParcelable("result", i) }
    }

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, sort: String?): Cursor {
        val c = MatrixCursor(projection!!)
        if (MediaStore.Files.FileColumns.MEDIA_TYPE in projection) args.orEmpty().filter { it.endsWith(".jpg") }.forEach {
            c.addRow(arrayOf<Any>(it.hashCode().toLong() and 0xFFFFFF, it, MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE))
        }
        return c
    }

    override fun onCreate() = true
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0
}

/** Robolectric belum meniru izin "akses semua file"; di tes ini selalu diberikan. */
@Implements(Environment::class)
class IzinPenuh : ShadowEnvironment() {
    companion object {
        @JvmStatic @Implementation fun isExternalStorageManager() = true
    }
}

/** Alur aplikasi dari pindai sampai tempat sampah, dengan file sungguhan di folder sementara. */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [IzinPenuh::class])
class PenyimpananViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private val simpanan = ViewModelStore()
    private lateinit var akar: File
    private lateinit var media: MediaTiruan
    private lateinit var vm: PenyimpananViewModel
    private val k get() = vm.keadaan.value

    @Before fun siapkan() {
        akar = tmp.newFolder("penyimpanan")
        ShadowEnvironment.setExternalStorageDirectory(akar.toPath())
        shadowOf(app.getSystemService(StorageStatsManager::class.java))
            .setStorageDeviceFreeAndTotalBytes(StorageManager.UUID_DEFAULT, 50_000_000_000, 128_000_000_000)
        media = Robolectric.setupContentProvider(MediaTiruan::class.java, MediaStore.AUTHORITY)
    }

    @After fun bereskan() {
        simpanan.clear()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun tunggu(apa: String, sampai: () -> Boolean) {
        repeat(1000) {
            shadowOf(Looper.getMainLooper()).idle()
            if (sampai()) return
            Thread.sleep(5)
        }
        fail("Tidak tercapai: $apa. Pesan terakhir: ${k.pesan}")
    }

    private fun tulis(j: String, isi: Int = 7, waktu: Long = 1_700_000_000_000) = File(akar, j).apply {
        parentFile!!.mkdirs(); writeBytes(ByteArray(200_000) { isi.toByte() }); setLastModified(waktu)
    }

    private fun mulai() {
        vm = ViewModelProvider(simpanan, ViewModelProvider.AndroidViewModelFactory(app))[PenyimpananViewModel::class.java]
        vm.periksaIzin()
        tunggu("pindai pertama") { k.status is StatusPindai.Selesai }
    }

    private fun info(f: File): InfoFile = k.hasil!!.semua.single { it.jalur == f.absolutePath }
    private fun kelompok() = (k.duplikat as? StatusDuplikat.Selesai)?.kelompok
    private fun cari() { vm.cariDuplikat(); tunggu("cari duplikat") { k.duplikat is StatusDuplikat.Selesai } }
    private fun uri(n: Int) = List(n) { ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, it + 1L) }
    private fun pesan(): String { tunggu("ada pesan") { k.pesan != null }; return k.pesan!!.also { vm.pesanDibaca() } }

    /** Membuang file ke sampah aplikasi, lalu mengembalikan id-nya di daftar sampah. */
    private fun buang(f: File): Set<String> {
        vm.hapus(listOf(info(f)))
        tunggu("masuk sampah") { k.sampah?.aplikasi?.size == 1 && !k.sibuk }
        vm.pesanDibaca()
        return k.sampah!!.aplikasi.mapTo(HashSet()) { it.id }
    }

    @Test fun memulihkanTidakMembuangHasilCari() {
        tulis("Kerja/a.pdf"); tulis("Kerja/a (1).pdf")
        val c = tulis("Kerja/lain.pdf", isi = 9)
        mulai(); cari()
        assertEquals(1, kelompok()!!.size)
        val id = buang(c)
        var memindai = false
        vm.pulihkan(id, emptyList())
        tunggu("hasil memuat file yang dipulihkan") {
            memindai = memindai || k.status is StatusPindai.Memindai
            k.hasil!!.semua.any { it.jalur == c.absolutePath }
        }
        assertFalse("tidak tampil memindai ulang", memindai)
        assertEquals("hasil cari duplikat tetap ada", 1, kelompok()?.size)
    }

    @Test fun mediaBanyakDipulihkanLewatBeberapaJendela() {
        mulai()
        vm.pulihkan(emptySet(), uri(4500))
        repeat(3) { i ->
            tunggu("jendela ${i + 1}") { media.permintaan.size == i + 1 && k.permintaan != null }
            vm.hasilPermintaan(true)
        }
        assertEquals("4.500 file dipulihkan", pesan())
        assertEquals(listOf(2000, 2000, 500), media.permintaan)
        assertNull(k.permintaan)
    }

    @Test fun jendelaKeduaDitolak() {
        mulai()
        vm.hapusPermanen(emptySet(), uri(4500))
        tunggu("jendela 1") { k.permintaan != null }
        vm.hasilPermintaan(true)
        tunggu("jendela 2") { media.permintaan.size == 2 && k.permintaan != null }
        vm.hasilPermintaan(false)
        assertEquals("2.000 file dihapus permanen. 2.500 file dibatalkan", pesan())
        assertEquals("jendela ketiga tidak dibuka", 2, media.permintaan.size)
    }

    @Test fun permintaanDitolakAndroidTidakMenutupAplikasi() {
        mulai()
        media.tolakSemua = true
        vm.pulihkan(emptySet(), uri(1))
        assertTrue(pesan().startsWith("Gagal memulihkan"))
        vm.hapusPermanen(emptySet(), uri(1))
        assertTrue(pesan().startsWith("Gagal menghapus"))
    }

    @Test fun mediaDitolakTetapiFileLainSudahDipulihkan() {
        val a = tulis("Kerja/a.pdf")
        mulai()
        val id = buang(a)
        vm.pulihkan(id, uri(3))
        tunggu("jendela") { k.permintaan != null }
        vm.hasilPermintaan(false)
        assertEquals("1 file dipulihkan. 3 file dibatalkan", pesan())
        tunggu("hasil memuat file yang dipulihkan") { k.hasil!!.semua.any { it.jalur == a.absolutePath } }
    }

    @Test fun salinanTerakhirTidakIkutTerbuang() {
        val a = tulis("Kerja/a.pdf", waktu = 1_600_000_000_000)
        val b = tulis("Kerja/Salinan/a.pdf")
        mulai(); cari()
        assertEquals(a.absolutePath, kelompok()!!.single().simpan.jalur)
        val salinan = kelompok()!!.single().buang
        a.delete() // lewat Galeri atau aplikasi lain
        vm.hapus(salinan, dijaga = { true })
        val p = pesan()
        assertTrue(p, "1 file ditahan" in p)
        assertTrue("satu-satunya salinan tetap di tempatnya", b.exists())
        // Kembali ke Saran bersih: kelompok yang tinggal satu file tidak tampil lagi, tetapi tetap dijaga.
        vm.periksaKelompok()
        tunggu("kelompok hilang dari daftar") { kelompok()!!.isEmpty() }
        vm.hapus(salinan, dijaga = { true })
        pesan()
        assertTrue(b.exists())
        // Dipilih sendiri lewat Jelajah: tetap bisa dibuang.
        vm.hapus(salinan)
        assertTrue(pesan().startsWith("1 file"))
        assertFalse(b.exists())
    }

    @Test fun salinanDibuangBilaYangDisimpanMasihAda() {
        val a = tulis("Kerja/a.pdf", waktu = 1_600_000_000_000)
        val b = tulis("Kerja/Salinan/a.pdf")
        mulai(); cari()
        vm.hapus(kelompok()!!.single().buang, dijaga = { true })
        assertFalse("ditahan" in pesan())
        assertTrue(a.exists()); assertFalse(b.exists())
    }

    @Test fun hasilCariTersimpanDisaringSaatAplikasiDibukaLagi() {
        val a = tulis("Kerja/a.pdf", waktu = 1_600_000_000_000); tulis("Kerja/a (1).pdf"); tulis("Kerja/a (2).pdf")
        mulai(); cari()
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(3)) // hasil disimpan ke HP setelah tenang 2 detik
        tunggu("hasil tersimpan") { File(app.filesDir, "hasil-cari.txt").let { it.exists() && "a (2).pdf" in it.readText() } }
        simpanan.clear()
        a.delete()
        mulai()
        assertEquals(listOf("a (1).pdf", "a (2).pdf"), kelompok()!!.single().file.map { it.nama })
    }
}
