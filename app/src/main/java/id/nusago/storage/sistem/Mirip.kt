package id.nusago.storage.sistem

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import id.nusago.storage.hitung.InfoFile
import id.nusago.storage.hitung.Jenis
import id.nusago.storage.hitung.LEBAR_SIDIK
import id.nusago.storage.hitung.SidikMirip
import id.nusago.storage.hitung.TINGGI_SIDIK
import id.nusago.storage.hitung.dHash

/** Membaca sidik foto atau video; null bila file tidak bisa dibaca. Hanya gambar kecil yang dimuat ke memori. */
fun bacaSidik(f: InfoFile): SidikMirip? = runCatching {
    when (f.jenis) {
        Jenis.FOTO -> sidikFoto(f)
        Jenis.VIDEO -> sidikVideo(f)
        else -> null
    }
}.getOrNull()

private fun sidikFoto(f: InfoFile): SidikMirip? {
    val batas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.jalur, batas)
    if (batas.outWidth <= 0 || batas.outHeight <= 0) return null
    var sampel = 1
    while (minOf(batas.outWidth, batas.outHeight) / (sampel * 2) >= 64) sampel *= 2
    val bmp = BitmapFactory.decodeFile(f.jalur, BitmapFactory.Options().apply { inSampleSize = sampel }) ?: return null
    return SidikMirip(f, sidikBitmap(bmp), batas.outWidth, batas.outHeight)
}

private fun sidikVideo(f: InfoFile): SidikMirip? {
    val r = MediaMetadataRetriever()
    try {
        r.setDataSource(f.jalur)
        val durasi = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: return null
        val lebar = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        val tinggi = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        // Bingkai di tengah video: bingkai pertama sering hitam pada banyak video.
        val bmp = r.getScaledFrameAtTime(durasi * 500, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 64, 64) ?: return null
        return SidikMirip(f, sidikBitmap(bmp), lebar, tinggi, durasi)
    } finally {
        r.release()
    }
}

private fun sidikBitmap(bmp: Bitmap): Long {
    val kecil = Bitmap.createScaledBitmap(bmp, LEBAR_SIDIK, TINGGI_SIDIK, true)
    val px = IntArray(LEBAR_SIDIK * TINGGI_SIDIK)
    kecil.getPixels(px, 0, LEBAR_SIDIK, 0, 0, LEBAR_SIDIK, TINGGI_SIDIK)
    if (kecil !== bmp) kecil.recycle()
    bmp.recycle()
    val abu = IntArray(px.size) { i ->
        val c = px[i]
        (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
    }
    return dHash(abu)
}
