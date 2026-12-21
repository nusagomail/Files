package id.nusago.storage.hitung

/** Bit per piksel per frame untuk H.265 yang hasilnya sulit dibedakan dari rekaman kamera HP. */
const val BPP_HEVC = 0.1

/** Batas bawah bitrate video hasil kompres. */
const val BITRATE_MIN = 2_000_000L

/**
 * Bitrate video H.265 tujuan, atau null bila video sudah cukup hemat sehingga kompres ulang akan menurunkan kualitas
 * yang terlihat (mis. video WhatsApp). Tujuan = lebar × tinggi × fps (maks 60) × [BPP_HEVC], minimal [BITRATE_MIN];
 * video dikompres hanya bila bitrate aslinya lebih dari 1,25 kali tujuan.
 */
fun bitrateTujuan(lebar: Int, tinggi: Int, fps: Float, bitrateAsli: Long): Long? {
    if (lebar <= 0 || tinggi <= 0 || bitrateAsli <= 0) return null
    val f = fps.takeIf { it in 1f..240f }?.coerceAtMost(60f) ?: 30f
    val tujuan = maxOf((lebar.toLong() * tinggi * f * BPP_HEVC).toLong(), BITRATE_MIN)
    return if (bitrateAsli > tujuan * 1.25) tujuan else null
}

/** Hasil kompres hanya disimpan bila paling tidak 10% lebih kecil dari aslinya. */
fun layakDisimpan(asli: Long, hasil: Long): Boolean = hasil in 1..(asli * 9 / 10)

/** Video hasil kompres utuh bila durasinya (milidetik) sama dengan aslinya, selisih paling banyak 1 detik. */
fun durasiUtuh(asli: Long, hasil: Long): Boolean =
    asli > 0 && hasil > 0 && kotlin.math.abs(asli - hasil) <= SELISIH_DURASI

/** "VID_1.mp4" → "VID_1 (kecil).mp4". */
fun namaKecil(nama: String): String {
    val dasar = nama.substringBeforeLast('.', nama)
    return "$dasar (kecil).mp4"
}

/** Persentase hemat untuk ditampilkan: "59%". */
fun persenHemat(asli: Long, hasil: Long): String =
    if (asli <= 0) "0%" else "${((asli - hasil) * 100 / asli).coerceIn(0, 100)}%"
