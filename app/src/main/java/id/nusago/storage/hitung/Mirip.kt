package id.nusago.storage.hitung

/** Lebar x tinggi gambar abu-abu untuk sidik dHash: 9 x 8 menghasilkan 64 bit. */
const val LEBAR_SIDIK = 9
const val TINGGI_SIDIK = 8

/** Beda bit maksimal agar dua gambar dianggap mirip (dari 64). */
const val AMBANG_MIRIP = 5

/** Selisih durasi video maksimal agar dianggap video yang sama (milidetik). */
const val SELISIH_DURASI = 1_000L

/**
 * Pemastian (pemilik 2026-12-19: bukti transfer, logo, dan screenshot web sempat dianggap mirip). dHash 64 bit
 * hanya penyaring awal: screenshot dari aplikasi yang sama hampir selalu punya dHash sama. Setiap pasangan calon
 * dibandingkan lagi sebagai gambar abu-abu [SISI_KECIL] x [SISI_KECIL] (rata-rata area). Salinan yang diperkecil
 * atau dikompres ulang berbeda paling banyak sekitar 15 per piksel; screenshot dengan angka atau tanggal lain
 * berbeda puluhan di bagian yang berubah. Satu piksel saja yang lewat [MAKS_BEDA_PIKSEL] berarti bukan kembar.
 */
const val SISI_KECIL = 96
const val MAKS_BEDA_PIKSEL = 28
const val MAKS_BEDA_RATA = 3.0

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
 * Gambar abu-abu [sisi] x [sisi] (0–255) dari piksel ARGB [lebar] x [tinggi], rata-rata area yang tepat (tepi kotak
 * boleh jatuh di tengah piksel), agar gambar yang sama dengan ukuran berbeda menghasilkan nilai yang sama.
 */
fun gambarKecil(argb: IntArray, lebar: Int, tinggi: Int, sisi: Int = SISI_KECIL): ByteArray {
    require(argb.size == lebar * tinggi && lebar > 0 && tinggi > 0)
    // Gambar integral: I[y][x] = jumlah abu-abu piksel di atas-kiri (x, y).
    val w1 = lebar + 1
    val integral = DoubleArray(w1 * (tinggi + 1))
    for (y in 0 until tinggi) {
        var baris = 0.0
        for (x in 0 until lebar) {
            val c = argb[y * lebar + x]
            baris += (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000.0
            integral[(y + 1) * w1 + x + 1] = integral[y * w1 + x + 1] + baris
        }
    }
    fun di(y: Double, x: Double): Double {
        val y0 = y.toInt().coerceAtMost(tinggi - 1); val x0 = x.toInt().coerceAtMost(lebar - 1)
        val fy = y - y0; val fx = x - x0
        val a = integral[y0 * w1 + x0]; val b = integral[y0 * w1 + x0 + 1]
        val c = integral[(y0 + 1) * w1 + x0]; val d = integral[(y0 + 1) * w1 + x0 + 1]
        return a * (1 - fy) * (1 - fx) + b * (1 - fy) * fx + c * fy * (1 - fx) + d * fy * fx
    }
    val hasil = ByteArray(sisi * sisi)
    val sx = lebar.toDouble() / sisi; val sy = tinggi.toDouble() / sisi
    for (j in 0 until sisi) for (i in 0 until sisi) {
        val y0 = j * sy; val y1 = (j + 1) * sy; val x0 = i * sx; val x1 = (i + 1) * sx
        val jumlah = di(y1, x1) - di(y0, x1) - di(y1, x0) + di(y0, x0)
        hasil[j * sisi + i] = Math.round(jumlah / (sx * sy)).toInt().coerceIn(0, 255).toByte()
    }
    return hasil
}

/** Dua gambar kecil sama di mata: tidak ada piksel yang beda lebih dari [MAKS_BEDA_PIKSEL], rata-rata kecil. */
fun gambarSama(a: ByteArray, b: ByteArray): Boolean {
    if (a.size != b.size) return false
    var total = 0L
    for (i in a.indices) {
        val d = kotlin.math.abs((a[i].toInt() and 0xFF) - (b[i].toInt() and 0xFF))
        if (d > MAKS_BEDA_PIKSEL) return false
        total += d
    }
    return total.toDouble() / a.size <= MAKS_BEDA_RATA
}

/** Pasangan (i, j) yang lolos penyaring awal [mirip]; hanya ini yang perlu dipastikan dengan [gambarSama]. */
fun pasanganCalon(daftar: List<SidikMirip>, dibatalkan: () -> Boolean = { false }): List<Pair<Int, Int>> {
    val hasil = ArrayList<Pair<Int, Int>>()
    val perJenis = daftar.indices.groupBy { daftar[it].file.jenis }
    for (idx in perJenis.values) {
        for (p in idx.indices) {
            if (p % 256 == 0 && dibatalkan()) throw DibatalkanException()
            for (q in p + 1 until idx.size) if (mirip(daftar[idx[p]], daftar[idx[q]])) hasil += idx[p] to idx[q]
        }
    }
    return hasil
}

/**
 * Mengelompokkan foto dan video yang mirip. Setiap kelompok diurutkan agar yang pertama disimpan:
 * resolusi terbesar, lalu ukuran file terbesar (kualitas lebih baik), lalu yang paling lama dan jalur terpendek
 * (sama dengan [cariDuplikat], agar kedua daftar tidak menyimpan salinan yang berbeda). Setiap salinan cocok
 * langsung dengan yang disimpan, bukan lewat perantara (A mirip B dan B mirip C belum tentu A mirip C).
 */
fun kelompokMirip(
    daftar: List<SidikMirip>,
    sama: (Int, Int) -> Boolean = { _, _ -> true },
    dibatalkan: () -> Boolean = { false },
): List<Duplikat> {
    val calon = HashMap<Int, MutableList<Int>>()
    for ((i, j) in pasanganCalon(daftar, dibatalkan)) {
        calon.getOrPut(i) { mutableListOf() } += j
        calon.getOrPut(j) { mutableListOf() } += i
    }
    val urutSimpan = compareByDescending<Int> { daftar[it].piksel }.thenByDescending { daftar[it].file.ukuran }
        .thenBy { daftar[it].file.diubah }.thenBy { daftar[it].file.jalur.length }.thenBy { daftar[it].file.jalur }
    val terpakai = BooleanArray(daftar.size)
    val hasil = mutableListOf<Duplikat>()
    for (i in calon.keys.sorted().sortedWith(urutSimpan)) {
        if (dibatalkan()) throw DibatalkanException()
        if (terpakai[i]) continue
        val salinan = calon.getValue(i).filter { !terpakai[it] && sama(minOf(i, it), maxOf(i, it)) }.sortedWith(urutSimpan)
        if (salinan.isEmpty()) continue
        val kelompok = listOf(i) + salinan
        kelompok.forEach { terpakai[it] = true }
        hasil += Duplikat(kelompok.map { daftar[it].file })
    }
    return hasil.sortedByDescending { it.hemat }
}

/** Foto dan video yang perlu diperiksa, dari hasil pindai. */
fun calonMirip(semua: List<InfoFile>): List<InfoFile> = semua.filter {
    !it.folder && when (it.jenis) {
        Jenis.FOTO -> it.ukuran >= MIN_FOTO_MIRIP && !it.nama.endsWith(".svg", true) && "/.thumbnails/" !in it.jalur
        Jenis.VIDEO -> it.ukuran >= MIN_VIDEO_MIRIP
        else -> false
    }
}
