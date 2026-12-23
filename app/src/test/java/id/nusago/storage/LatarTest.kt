package id.nusago.storage

import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import id.nusago.storage.sistem.LayananLatar
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/**
 * Android menutup paksa aplikasi bila layanan dihentikan sebelum sempat memanggil startForeground(). Di tes ini Android
 * "mengantarkan" setiap permintaan mulai lewat [antar], jadi urutan yang berbahaya bisa ditiru.
 */
@RunWith(RobolectricTestRunner::class)
class LatarTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private val notifikasi get() = shadowOf(app.getSystemService(NotificationManager::class.java))
    private val layanan = Robolectric.buildService(LayananLatar::class.java).create()
    private var nomor = 0

    private fun antar() = shadowOf(app).nextStartedService.let { layanan.withIntent(it).startCommand(0, ++nomor) }
    private fun dihentikanDariLuar(): Intent? = shadowOf(app).nextStoppedService

    @Test fun pekerjaanSelesaiSebelumLayananSempatMulai() {
        LayananLatar.mulai(app, "a", "Mencari…")
        LayananLatar.selesai(app, "a")
        assertNull("stopService sebelum startForeground membuat aplikasi ditutup Android", dihentikanDariLuar())
        antar()
        assertNotNull(shadowOf(layanan.get()).lastForegroundNotification)
        assertTrue("layanan berhenti sendiri setelah startForeground", shadowOf(layanan.get()).isStoppedBySelf)
        layanan.destroy()
    }

    @Test fun pekerjaanKeduaMasihDiantarSaatYangTerakhirSelesai() {
        LayananLatar.mulai(app, "a", "Mencari…")
        antar()
        LayananLatar.mulai(app, "b", "Mengompres…")
        LayananLatar.selesai(app, "a")
        LayananLatar.selesai(app, "b")
        assertNull("permintaan mulai kedua belum diantar", dihentikanDariLuar())
        antar()
        assertTrue(shadowOf(layanan.get()).isStoppedBySelf)
        layanan.destroy()
    }

    @Test fun layananBerhentiSetelahSemuaPekerjaanSelesai() {
        LayananLatar.mulai(app, "a", "Mencari…")
        antar()
        LayananLatar.mulai(app, "b", "Mengompres…")
        antar()
        LayananLatar.selesai(app, "a")
        assertFalse("masih ada pekerjaan b", shadowOf(layanan.get()).isStoppedBySelf)
        LayananLatar.selesai(app, "b")
        assertTrue(shadowOf(layanan.get()).isStoppedBySelf)
        layanan.destroy()
    }

    @Test fun notifikasiKemajuanTidakTertinggal() {
        LayananLatar.mulai(app, "a", "Mencari…")
        antar()
        LayananLatar.kabar(app, "50 dari 100", 50, 100)
        assertEquals(1, notifikasi.size())
        layanan.get().onTimeout(nomor, 1) // Android 15: batas waktu layanan latar habis, pekerjaan masih jalan
        layanan.destroy()
        LayananLatar.kabar(app, "60 dari 100", 60, 100)
        LayananLatar.selesai(app, "a")
        LayananLatar.kabar(app, "terlambat", 100, 100) // kabar dari utas lain setelah selesai
        assertEquals(0, notifikasi.size())
    }

    @Test fun ditolakAndroidTidakMenutupAplikasi() {
        LayananLatar.mulai(app, "a", "Mencari…")
        shadowOf(layanan.get()).setThrowInStartForeground(IllegalStateException("jatah hari ini habis"))
        antar()
        assertTrue(shadowOf(layanan.get()).isStoppedBySelf)
        LayananLatar.selesai(app, "a")
        layanan.destroy()
    }
}
