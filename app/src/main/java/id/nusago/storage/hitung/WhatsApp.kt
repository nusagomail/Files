package id.nusago.storage.hitung

/** Kategori media WhatsApp menurut nama subfoldernya di folder Media. */
enum class KategoriWa(val label: String) {
    GAMBAR("Gambar"),
    VIDEO("Video"),
    DOKUMEN("Dokumen"),
    VOICE_NOTE("Voice note"),
    AUDIO("Audio"),
    STATUS("Status tersimpan"),
    GIF("GIF"),
    STIKER("Stiker"),
    VIDEO_NOTE("Video note"),
    LAINNYA("Lainnya"),
}

/** Akar folder media WhatsApp dan WhatsApp Business, relatif terhadap penyimpanan utama. */
val AKAR_WA = listOf(
    "Android/media/com.whatsapp/WhatsApp/Media/",
    "Android/media/com.whatsapp.w4b/WhatsApp Business/Media/",
    "WhatsApp/Media/",
    "WhatsApp Business/Media/",
)

private val SUBFOLDER = mapOf(
    "images" to KategoriWa.GAMBAR,
    "video" to KategoriWa.VIDEO,
    "documents" to KategoriWa.DOKUMEN,
    "voice notes" to KategoriWa.VOICE_NOTE,
    "audio" to KategoriWa.AUDIO,
    ".statuses" to KategoriWa.STATUS,
    "animated gifs" to KategoriWa.GIF,
    "stickers" to KategoriWa.STIKER,
    "video notes" to KategoriWa.VIDEO_NOTE,
)

/** Hasil pengenalan satu file WhatsApp. */
data class FileWa(val kategori: KategoriWa, val terkirim: Boolean)

/**
 * Mengenali file media WhatsApp dari jalur relatifnya (pemisah "/").
 * Mengembalikan null bila file bukan media WhatsApp. "Sent" (WhatsApp lama) atau
 * "Private" tidak dianggap kategori; "Sent" menandai file yang Anda kirim.
 */
fun kenaliWa(jalurRelatif: String): FileWa? {
    val akar = AKAR_WA.firstOrNull { jalurRelatif.startsWith(it) } ?: return null
    val sisa = jalurRelatif.substring(akar.length).split('/')
    if (sisa.size < 2) return FileWa(KategoriWa.LAINNYA, false) // file langsung di folder Media
    val nama = sisa[0].lowercase()
        .removePrefix("whatsapp business ")
        .removePrefix("whatsapp ")
    val kategori = SUBFOLDER[nama] ?: KategoriWa.LAINNYA
    val terkirim = sisa.size > 2 && sisa[1].equals("Sent", ignoreCase = true)
    return FileWa(kategori, terkirim)
}

/** Paket aplikasi pemilik folder Android/media/<paket>/, untuk menghindari hitung ganda. */
fun paketMedia(jalurRelatif: String): String? {
    if (!jalurRelatif.startsWith("Android/media/")) return null
    val sisa = jalurRelatif.substring("Android/media/".length)
    val garis = sisa.indexOf('/')
    return if (garis <= 0) null else sisa.substring(0, garis)
}
