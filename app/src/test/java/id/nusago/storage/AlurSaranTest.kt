package id.nusago.storage

import android.app.Application
import android.app.usage.StorageStatsManager
import android.os.storage.StorageManager
import android.provider.MediaStore
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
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
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowEnvironment
import java.io.File

/** Menekan tombol yang sama seperti pemilik: Saran bersih, pilih salinan, hapus. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h1400dp-xhdpi", shadows = [IzinPenuh::class])
class AlurSaranTest {
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var akar: File

    @Before fun siapkan() {
        val app: Application = RuntimeEnvironment.getApplication()
        akar = tmp.newFolder("penyimpanan")
        ShadowEnvironment.setExternalStorageDirectory(akar.toPath())
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(app.getSystemService(StorageStatsManager::class.java))
            .setStorageDeviceFreeAndTotalBytes(StorageManager.UUID_DEFAULT, 50_000_000_000, 128_000_000_000)
        Robolectric.setupContentProvider(MediaTiruan::class.java, MediaStore.AUTHORITY)
    }

    private fun tulis(j: String, waktu: Long) = File(akar, j).apply {
        parentFile!!.mkdirs(); writeBytes(ByteArray(200_000) { 7 }); setLastModified(waktu)
    }

    private fun tunggu(m: SemanticsMatcher) = compose.waitUntil(8_000) { compose.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() }
    private fun ketuk(m: SemanticsMatcher) { tunggu(m); compose.onAllNodes(m)[0].performClick(); compose.waitForIdle() }
    private fun gulirDanKetuk(teks: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(teks))
        ketuk(hasText(teks))
    }

    private fun bukaSaranDanCari() {
        tunggu(hasText("Saran bersih"))
        compose.onNodeWithText("Saran bersih").performScrollTo().performClick()
        ketuk(hasText("Cari duplikat"))
        tunggu(hasText("Pilih semua salinan"))
    }

    private fun hapusYangDipilih() {
        ketuk(hasContentDescription("Hapus"))
        ketuk(hasText("Pindahkan"))
    }

    @Test fun salinanTerakhirDitahanLewatTombol() {
        val a = tulis("Kerja/a.pdf", 1_600_000_000_000)
        val b = tulis("Kerja/Salinan/a.pdf", 1_700_000_000_000)
        ActivityScenario.launch(MainActivity::class.java).use {
            bukaSaranDanCari()
            a.delete() // lewat Galeri atau aplikasi lain, sementara daftar masih menulis "Disimpan"
            gulirDanKetuk("Pilih semua salinan")
            hapusYangDipilih()
            tunggu(hasText("1 file ditahan", substring = true))
            assertTrue(b.exists())
        }
    }

    @Test fun semuaApkTetapBisaDibuang() {
        val a = tulis("Download/a.apk", 1_600_000_000_000)
        val b = tulis("Download/a (1).apk", 1_700_000_000_000)
        ActivityScenario.launch(MainActivity::class.java).use {
            bukaSaranDanCari()
            gulirDanKetuk("Pilih semua")
            hapusYangDipilih()
            tunggu(hasText("2 file", substring = true) and hasText("tempat sampah", substring = true))
            assertFalse(a.exists() || b.exists())
        }
    }
}
