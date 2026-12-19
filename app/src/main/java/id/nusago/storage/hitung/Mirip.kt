package id.nusago.storage.hitung

/** Lebar x tinggi gambar abu-abu untuk sidik dHash: 9 x 8 menghasilkan 64 bit. */
const val LEBAR_SIDIK = 9
const val TINGGI_SIDIK = 8

/** Beda bit maksimal agar dua gambar dianggap mirip (dari 64). */
const val AMBANG_MIRIP = 5

/** Selisih durasi video maksimal agar dianggap video yang sama (milidetik). */
const val SELISIH_DURASI = 1_500L

/** Foto lebih kecil dari ini (ikon, stiker, gambar kecil) tidak diperiksa. */
const val MIN_FOTO_MIRIP = 50_000L
const val MIN_VIDEO_MIRIP = 500_000L

/**
 * Sidik dHash dari gambar abu-abu 9 x 8 (baris demi baris, nilai 0–255):
 * setiap bit = apakah piksel lebih terang dari tetangga kanannya. Tahan terhadap perubahan ukuran, kompres ulang,
 * dan sedikit perubahan warna, tetapi tidak terhadap potong (crop) atau putar.
 */
fun dHash(abu: IntArray): Long {
    require(abu.size == LEBAR_SIDIK * TINGGI_SIDIK)
    var h = 0L
    var bit = 0
    for (y in 0 until TINGGI_SIDIK) for (x in 0 until LEBAR_SIDIK - 1) {
        val i = y * LEBAR_SIDIK + x
        if (abu[i] > abu[i + 1]) h = h or (1L shl bit)
        bit++
    }
    return h
}

fun jarakSidik(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

/** Sidik satu foto atau video. [durasi] hanya untuk video. */
data class SidikMirip(
    val file: InfoFile,
    val sidik: Long,
    val lebar: Int,
    val tinggi: Int,
    val durasi: Long? = null,
) {
    val piksel: Long get() = lebar.toLong() * tinggi
}

/** Rasio sisi panjang : sisi pendek, agar foto yang diputar 90° tetap dibandingkan sama. */
private fun rasio(s: SidikMirip): Double {
    val a = maxOf(s.lebar, s.tinggi).toDouble()
    val b = minOf(s.lebar, s.tinggi).coerceAtLeast(1).toDouble()
    return a / b
}

/** Dua sidik dianggap foto/video yang sama: jenis sama, bentuk sama, gambar hampir sama, durasi sama untuk video. */
fun mirip(a: SidikMirip, b: SidikMirip): Boolean {
    if (a.file.jenis != b.file.jenis) return false
    // Dicek lebih dulu karena paling murah dan paling sering menolak.
    if (jarakSidik(a.sidik, b.sidik) > AMBANG_MIRIP) return false
    if (a.lebar > 0 && b.lebar > 0 && kotlin.math.abs(rasio(a) - rasio(b)) > 0.03) return false
    if (a.durasi != null || b.durasi != null) {
        val da = a.durasi ?: return false
        val db = b.durasi ?: return false
        if (kotlin.math.abs(da - db) > SELISIH_DURASI) return false
    }
    return true
}

/**
 * Mengelompokkan foto dan video yang mirip. Setiap kelompok diurutkan agar yang pertama disimpan:
 * resolusi terbesar, lalu ukuran file terbesar (kualitas lebih baik), lalu yang paling lama.
 */
fun kelompokMirip(daftar: List<SidikMirip>, dibatalkan: () -> Boolean = { false }): List<Duplikat> {
    val induk = IntArray(daftar.size) { it }
    fun akar(i: Int): Int {
        var x = i
        while (induk[x] != x) { induk[x] = induk[induk[x]]; x = induk[x] }
        return x
    }
    // Dibandingkan per jenis saja agar foto tidak dibandingkan dengan video.
    val perJenis = daftar.indices.groupBy { daftar[it].file.jenis }
    for (idx in perJenis.values) {
        for (p in idx.indices) {
            if (p % 256 == 0 && dibatalkan()) throw DibatalkanException()
            val i = idx[p]
            for (q in p + 1 until idx.size) {
                val j = idx[q]
                if (mirip(daftar[i], daftar[j])) induk[akar(i)] = akar(j)
            }
        }
    }
    return daftar.indices.groupBy { akar(it) }.values
        .filter { it.size >= 2 }
        .map { g ->
            Duplikat(
                g.map { daftar[it] }
                    .sortedWith(compareByDescending<SidikMirip> { it.piksel }.thenByDescending { it.file.ukuran }.thenBy { it.file.diubah })
                    .map { it.file },
            )
        }
        .sortedByDescending { it.hemat }
}

/** Foto dan video yang perlu diperiksa, dari hasil pindai. */
fun calonMirip(semua: List<InfoFile>): List<InfoFile> = semua.filter {
    !it.folder && when (it.jenis) {
        Jenis.FOTO -> it.ukuran >= MIN_FOTO_MIRIP && !it.nama.endsWith(".svg", true) && "/.thumbnails/" !in it.jalur
        Jenis.VIDEO -> it.ukuran >= MIN_VIDEO_MIRIP
        else -> false
    }
}
