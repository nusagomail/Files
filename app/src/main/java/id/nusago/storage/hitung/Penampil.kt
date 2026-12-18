package id.nusago.storage.hitung

/** Cara file ditampilkan di dalam aplikasi. [LAIN] = dibuka dengan aplikasi lain. */
enum class Tampilan { GAMBAR, VIDEO, AUDIO, PDF, TEKS, LAIN }

/** Gambar yang bisa dibaca BitmapFactory/ImageDecoder Android (RAW, SVG, TIFF tidak). */
private val GAMBAR = setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "avif")

/** Video dan audio yang umumnya bisa diputar pemutar bawaan (Media3). WMV, FLV, AVI, WMA, MIDI tidak dijamin. */
private val VIDEO = setOf("mp4", "mkv", "3gp", "webm", "mov", "m4v", "ts", "mpg", "mpeg")
private val AUDIO = setOf("mp3", "m4a", "aac", "opus", "ogg", "oga", "wav", "flac", "amr", "3ga")

/** File teks biasa: ditampilkan apa adanya. */
private val TEKS = setOf("txt", "csv", "log", "md", "json", "xml", "html", "htm", "srt", "vtt", "ini", "conf", "yml", "yaml")

/** Batas teks yang dibaca (sisanya ditandai terpotong) agar file log besar tidak menghabiskan memori. */
const val BATAS_TEKS = 512_000

fun tampilanDari(nama: String): Tampilan = when (ekstensi(nama)) {
    in GAMBAR -> Tampilan.GAMBAR
    in VIDEO -> Tampilan.VIDEO
    in AUDIO -> Tampilan.AUDIO
    "pdf" -> Tampilan.PDF
    in TEKS -> Tampilan.TEKS
    else -> Tampilan.LAIN
}

/**
 * Faktor perkecilan (pangkat 2) agar gambar berukuran [lebar]×[tinggi] tidak lebih besar dari [maks] piksel di sisi
 * terpanjangnya, seperti `inSampleSize` BitmapFactory.
 */
fun faktorPerkecil(lebar: Int, tinggi: Int, maks: Int): Int {
    var f = 1
    while (maxOf(lebar, tinggi) / (f * 2) >= maks) f *= 2
    return f
}
