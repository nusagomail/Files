package id.nusago.storage

import id.nusago.storage.hitung.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WhatsAppTest {
    private val baru = "Android/media/com.whatsapp/WhatsApp/Media/"

    @Test fun kategoriDariSubfolder() {
        assertEquals(FileWa(KategoriWa.GAMBAR, false), kenaliWa(baru + "WhatsApp Images/IMG-1.jpg"))
        assertEquals(FileWa(KategoriWa.GAMBAR, true), kenaliWa(baru + "WhatsApp Images/Sent/IMG-2.jpg"))
        assertEquals(FileWa(KategoriWa.VOICE_NOTE, false), kenaliWa(baru + "WhatsApp Voice Notes/202401/PTT-1.opus"))
        assertEquals(FileWa(KategoriWa.STATUS, false), kenaliWa(baru + ".Statuses/abc.mp4"))
        assertEquals(FileWa(KategoriWa.LAINNYA, false), kenaliWa(baru + "WallPaper/x.jpg"))
        assertEquals(FileWa(KategoriWa.LAINNYA, false), kenaliWa(baru + ".nomedia"))
    }

    @Test fun whatsappBusinessDanLokasiLama() {
        assertEquals(
            FileWa(KategoriWa.VIDEO, false),
            kenaliWa("Android/media/com.whatsapp.w4b/WhatsApp Business/Media/WhatsApp Business Video/v.mp4"),
        )
        assertEquals(FileWa(KategoriWa.DOKUMEN, false), kenaliWa("WhatsApp/Media/WhatsApp Documents/a.pdf"))
    }

    @Test fun bukanWhatsapp() {
        assertNull(kenaliWa("DCIM/Camera/IMG.jpg"))
        assertNull(kenaliWa("Android/media/com.whatsapp/WhatsApp/Backups/x.crypt14"))
    }

    @Test fun paketPemilikMedia() {
        assertEquals("com.whatsapp", paketMedia(baru + "WhatsApp Images/a.jpg"))
        assertNull(paketMedia("Android/media/berkas.txt"))
        assertNull(paketMedia("DCIM/a.jpg"))
    }
}
