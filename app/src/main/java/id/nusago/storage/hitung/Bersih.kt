package id.nusago.storage.hitung

import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** "12 file (3,40 GB)". */
fun ringkasFile(daftar: Collection<InfoFile>): String =
    "${formatAngka(daftar.size.toLong())} ${if (daftar.any { it.folder }) "item" else "file"} (${formatUkuran(daftar.sumOf { it.ukuran })})"

/**
 * Hasil pindai setelah [hilang] tidak ada lagi di tempatnya (dipindah ke tempat sampah atau dihapus).
 * Ukuran folder (sampai ke akar), jenis, WhatsApp, dan semua daftar ikut dikurangi tanpa memindai ulang.
 * Pohon folder diubah di tempat; daftar dan peta dibuat baru.
 */
fun HasilPindai.tanpa(hilang: Collection<InfoFile>): HasilPindai {
    if (hilang.isEmpty()) return this
    val jalur = hilang.mapTo(HashSet()) { it.jalur }
    val awalan = akar.jalur.trimEnd('/') + "/"
    val jenis = ukuranPerJenis.toMutableMap()
    val jumlahJenis = jumlahPerJenis.toMutableMap()
    val waUkuran = whatsapp.ukuran.toMutableMap()
    val waJumlah = whatsapp.jumlah.toMutableMap()
    val waTerkirim = whatsapp.terkirim.toMutableMap()
    val media = mediaPerPaket.toMutableMap()
    val tersentuh = LinkedHashSet<Folder>()

    for (f in hilang) {
        jenis[f.jenis] = (jenis[f.jenis] ?: 0) - f.ukuran
        jumlahJenis[f.jenis] = (jumlahJenis[f.jenis] ?: 0) - 1
        val rel = f.jalur.removePrefix(awalan)
        kenaliWa(rel)?.let { wa ->
            waUkuran[wa.kategori] = (waUkuran[wa.kategori] ?: 0) - f.ukuran
            waJumlah[wa.kategori] = (waJumlah[wa.kategori] ?: 0) - 1
            if (wa.terkirim) waTerkirim[wa.kategori] = (waTerkirim[wa.kategori] ?: 0) - f.ukuran
        }
        paketMedia(rel)?.let { p -> media[p] = ((media[p] ?: 0) - f.ukuran).coerceAtLeast(0) }
        val induk = akar.cari(f.jalur.substringBeforeLast('/')) ?: continue
        induk.ukuranFileLangsung -= f.ukuran
        induk.jumlahFileLangsung -= 1
        var n: Folder? = induk
        while (n != null) {
            n.ukuran -= f.ukuran
            n.jumlahFile -= 1
            tersentuh += n
            n = n.induk
        }
    }
    tersentuh.forEach { it.anak.sortByDescending { a -> a.ukuran } }

    fun List<InfoFile>.saring() = filter { it.jalur !in jalur }
    return copy(
        ukuranPerJenis = jenis,
        jumlahPerJenis = jumlahJenis,
        terbesar = terbesar.saring(),
        lama = lama.saring(),
        semua = semua.saring(),
        whatsapp = RingkasanWa(waUkuran, waJumlah, waTerkirim, whatsapp.terbesar.saring()),
        mediaPerPaket = media,
        jumlahFile = jumlahFile - hilang.size,
        apk = apk.saring(),
        statusWa = statusWa.saring(),
        ukuranSama = ukuranSama.map { it.saring() }.filter { it.size >= 2 },
    )
}

/** Hasil pindai setelah folder kosong [dibuang] dihapus dari pohon. */
fun HasilPindai.tanpaFolder(dibuang: Collection<Folder>): HasilPindai {
    var jumlah = 0
    for (f in dibuang) {
        jumlah += hitungFolder(f)
        f.induk?.anak?.remove(f)
    }
    return copy(jumlahFolder = jumlahFolder - jumlah)
}

private fun hitungFolder(f: Folder): Int = 1 + f.anak.sumOf { hitungFolder(it) }

/** Folder bawaan Android di tingkat teratas; tetap disimpan walau kosong. */
val FOLDER_BAWAAN = setOf(
    "Alarms", "Audiobooks", "DCIM", "Documents", "Download", "Movies", "Music", "Notifications",
    "Pictures", "Podcasts", "Recordings", "Ringtones", "Android",
)

/**
 * Folder kosong yang aman dihapus: tanpa file sama sekali (subfolder kosong ikut), bisa dibaca,
 * bukan folder tersembunyi, bukan di dalam Android/, dan bukan folder bawaan di tingkat teratas.
 * Hanya folder kosong paling atas yang dikembalikan (isinya ikut terhapus bersamanya).
 */
fun folderKosong(akar: Folder): List<Folder> {
    val hasil = mutableListOf<Folder>()
    val tumpukan = ArrayDeque<Folder>()
    akar.anak.forEach(tumpukan::addLast)
    while (tumpukan.isNotEmpty()) {
        val f = tumpukan.removeLast()
        if (f.nama.startsWith(".")) continue
        if (f.induk === akar && f.nama in FOLDER_BAWAAN) {
            if (f.nama != "Android") f.anak.forEach(tumpukan::addLast)
            continue
        }
        if (f.jumlahFile == 0 && semuaTerbaca(f)) hasil += f else f.anak.forEach(tumpukan::addLast)
    }
    return hasil.sortedBy { it.jalur }
}

private fun semuaTerbaca(f: Folder): Boolean = f.terbaca && f.anak.all { semuaTerbaca(it) }

/** Sidik SHA-256 dari [batas] byte pertama file (null = seluruh file). Null bila file tidak bisa dibaca. */
fun sidikFile(jalur: String, batas: Long? = null): String? = try {
    val md = MessageDigest.getInstance("SHA-256")
    File(jalur).inputStream().buffered(1 shl 16).use { s ->
        val buf = ByteArray(1 shl 16)
        var sisa = batas ?: Long.MAX_VALUE
        while (sisa > 0) {
            val n = s.read(buf, 0, minOf(buf.size.toLong(), sisa).toInt())
            if (n < 0) break
            md.update(buf, 0, n)
            sisa -= n
        }
    }
    md.digest().joinToString("") { "%02x".format(it) }
} catch (e: IOException) {
    null
}

/** Satu kelompok file yang isinya sama persis. File pertama yang disarankan disimpan. */
data class Duplikat(val file: List<InfoFile>) {
    val simpan: InfoFile get() = file.first()
    val buang: List<InfoFile> get() = file.drop(1)
    val hemat: Long get() = buang.sumOf { it.ukuran }
}

/** File masih ada dan belum berubah sejak dibaca, jadi hasil pencocokannya masih berlaku. */
fun masihSama(f: InfoFile): Boolean = File(f.jalur).let { it.isFile && it.length() == f.ukuran && it.lastModified() == f.diubah }

/**
 * Kelompok setelah file yang tidak lolos [ada] dikeluarkan. File yang isinya sama persis ([isiSama]) tetap saling sama
 * walau yang disimpan hilang. Foto & video kembar hanya dicocokkan dengan yang disimpan, jadi tanpa file itu
 * kelompoknya bubar.
 */
fun sisakan(kelompok: List<Duplikat>, isiSama: Boolean, ada: (InfoFile) -> Boolean): List<Duplikat> =
    kelompok.mapNotNull { d ->
        if (!isiSama && !ada(d.simpan)) null else Duplikat(d.file.filter(ada)).takeIf { it.file.size >= 2 }
    }

data class PilihanBuang(val buang: List<InfoFile>, val ditahan: List<InfoFile>)

/**
 * Memastikan setiap salinan yang dibuang masih punya salinan lain yang tetap ada di HP. Yang tidak punya (yang disimpan
 * sudah dihapus lewat aplikasi lain, berubah isinya, atau ikut dipilih di daftar lain) ditahan. Hanya file yang
 * [dijaga] dan ada di salah satu kelompok yang diperiksa.
 */
fun jagaSalinan(
    dibuang: List<InfoFile>,
    duplikat: List<Duplikat>,
    kembar: List<Duplikat>,
    dijaga: (InfoFile) -> Boolean = { true },
    sama: (InfoFile) -> Boolean = ::masihSama,
): PilihanBuang {
    val hilang = dibuang.mapTo(HashSet()) { it.jalur }
    val grupSama = HashMap<String, Duplikat>()
    val grupKembar = HashMap<String, Duplikat>()
    duplikat.forEach { d -> d.file.forEach { grupSama[it.jalur] = d } }
    kembar.forEach { d -> d.file.forEach { grupKembar[it.jalur] = d } }
    val pernah = HashMap<String, Boolean>()
    fun utuh(f: InfoFile) = pernah.getOrPut(f.jalur) { sama(f) }
    fun bertahan(f: InfoFile) = f.jalur !in hilang && utuh(f)
    fun aman(f: InfoFile): Boolean {
        if (!utuh(f)) return false // isinya sudah berubah, jadi bukan salinan lagi
        if (grupSama[f.jalur]?.file?.any { it.jalur != f.jalur && bertahan(it) } == true) return true
        val g = grupKembar[f.jalur] ?: return false
        return if (g.simpan.jalur == f.jalur) g.buang.any(::bertahan) else bertahan(g.simpan)
    }
    // Yang disimpan diperiksa lebih dulu, agar yang ditahan versi terbaiknya.
    val urut = dibuang.filter { dijaga(it) && (it.jalur in grupSama || it.jalur in grupKembar) }.sortedBy { f ->
        when (f.jalur) {
            grupKembar[f.jalur]?.simpan?.jalur -> 0
            grupSama[f.jalur]?.simpan?.jalur -> 1
            else -> 2
        }
    }
    val ditahan = urut.filter { f -> !aman(f).also { if (!it) hilang -= f.jalur } }
    return PilihanBuang(dibuang.filter { it.jalur in hilang }, ditahan)
}

/** Bytes awal yang dibandingkan dulu sebelum membaca seluruh file. */
const val BATAS_SIDIK_AWAL = 64L * 1024

/**
 * Mencari file yang isinya sama persis dari kelompok berukuran sama: dibandingkan dulu 64 KB awal,
 * lalu seluruh isi untuk yang masih sama. Yang disimpan: file paling lama (asli), lalu jalur terpendek.
 * [kemajuan] menerima jumlah byte yang sudah dibaca.
 */
fun cariDuplikat(
    ukuranSama: List<List<InfoFile>>,
    sidik: (InfoFile, Long?) -> String? = { f, b -> sidikFile(f.jalur, b) },
    kemajuan: (Long) -> Unit = {},
    dibatalkan: () -> Boolean = { false },
): List<Duplikat> {
    var dibaca = 0L
    fun kelompokkan(daftar: List<InfoFile>, batas: Long?): List<List<InfoFile>> =
        daftar.mapNotNull { f ->
            if (dibatalkan()) throw DibatalkanException()
            val s = sidik(f, batas)
            dibaca += if (batas == null) f.ukuran else minOf(batas, f.ukuran)
            kemajuan(dibaca)
            s?.let { it to f }
        }.groupBy({ it.first }, { it.second }).values.filter { it.size >= 2 }

    return ukuranSama
        .flatMap { kelompokkan(it, BATAS_SIDIK_AWAL) }
        .flatMap { if (it.first().ukuran <= BATAS_SIDIK_AWAL) listOf(it) else kelompokkan(it, null) }
        .map { k -> Duplikat(k.sortedWith(compareBy<InfoFile> { it.diubah }.thenBy { it.jalur.length }.thenBy { it.jalur })) }
        .sortedByDescending { it.hemat }
}
