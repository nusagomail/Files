package id.nusago.storage.hitung

import java.io.File
import java.nio.file.Files

/** Satu folder dalam hasil pindai. Ukuran sudah termasuk semua isinya. */
class Folder(val nama: String, val jalur: String, val induk: Folder?) {
    var ukuran: Long = 0
        internal set
    var jumlahFile: Int = 0
        internal set
    /** Ukuran file yang langsung ada di folder ini (bukan di subfolder). */
    var ukuranFileLangsung: Long = 0
        internal set
    var jumlahFileLangsung: Int = 0
        internal set
    /** False bila isi folder tidak bisa dibaca (jangan dianggap kosong). */
    var terbaca: Boolean = true
        internal set
    val anak: MutableList<Folder> = mutableListOf()
}

data class InfoFile(
    val jalur: String,
    val nama: String,
    val ukuran: Long,
    val diubah: Long,
    val jenis: Jenis,
    /** True untuk folder (dipilih di penjelajah). Ukurannya dari hasil pindai. */
    val folder: Boolean = false,
)

data class RingkasanWa(
    val ukuran: Map<KategoriWa, Long>,
    val jumlah: Map<KategoriWa, Int>,
    val terkirim: Map<KategoriWa, Long>,
    val terbesar: List<InfoFile>,
) {
    val total: Long get() = ukuran.values.sum()
}

data class HasilPindai(
    val akar: Folder,
    val ukuranPerJenis: Map<Jenis, Long>,
    val jumlahPerJenis: Map<Jenis, Int>,
    val terbesar: List<InfoFile>,
    val lama: List<InfoFile>,
    val whatsapp: RingkasanWa,
    /** Ukuran Android/media/<paket>, yang juga terhitung di data aplikasi itu. */
    val mediaPerPaket: Map<String, Long>,
    val jumlahFile: Int,
    val jumlahFolder: Int,
    /** Folder yang tidak bisa dibuka (relatif terhadap akar). */
    val tidakTerbaca: List<String>,
    val selesai: Long,
    /** Semua file APK (bahan saran bersih). */
    val apk: List<InfoFile> = emptyList(),
    /** Status WhatsApp yang tersimpan di folder .Statuses. */
    val statusWa: List<InfoFile> = emptyList(),
    /** Kelompok file berukuran sama persis (calon duplikat, belum dibandingkan isinya). */
    val ukuranSama: List<List<InfoFile>> = emptyList(),
    /** File media yang sudah ada di tempat sampah Android (nama berawalan ".trashed-"). */
    val sampahMedia: Long = 0,
    /** Semua file, terbaru dulu (bahan kategori dan pencarian). */
    val semua: List<InfoFile> = emptyList(),
) {
    val total: Long get() = akar.ukuran
}

/** Folder sampah milik aplikasi ini, relatif terhadap akar penyimpanan. Tidak ikut dipindai. */
const val FOLDER_APLIKASI = ".StorageAnalyzer"

/** Calon duplikat hanya file sebesar ini ke atas; file kecil tidak sepadan dengan waktu membandingkannya. */
const val MIN_DUPLIKAT = 100_000L

private val EKSTENSI_APK = setOf("apk", "apks", "xapk", "apkm")

data class AturanPindai(
    /** File yang terakhir diubah sebelum waktu ini masuk daftar "lama". */
    val batasLama: Long,
    val batasTerbesar: Int = 500,
    val batasLamaJumlah: Int = 300,
    val batasWa: Int = 200,
    /** Folder yang tidak dipindai, relatif terhadap akar (Android/data dan Android/obb tertutup sejak Android 11). */
    val lewati: Set<String> = setOf("Android/data", "Android/obb", FOLDER_APLIKASI),
)

/**
 * Memindai semua file di bawah [akar]. Tautan simbolik tidak diikuti.
 * File di tempat sampah Android (".trashed-...") hanya dijumlahkan ke [HasilPindai.sampahMedia].
 * [kemajuan] dipanggil setiap 500 file dengan jumlah file dan folder yang sedang dibaca.
 */
fun pindai(
    akar: File,
    aturan: AturanPindai,
    kemajuan: (jumlahFile: Int, folder: String) -> Unit = { _, _ -> },
    dibatalkan: () -> Boolean = { false },
    sekarang: () -> Long = System::currentTimeMillis,
): HasilPindai {
    val ukuranJenis = LongArray(Jenis.entries.size)
    val jumlahJenis = IntArray(Jenis.entries.size)
    val terbesar = Teratas<InfoFile>(aturan.batasTerbesar) { it.ukuran }
    val lama = Teratas<InfoFile>(aturan.batasLamaJumlah) { it.ukuran }
    val waUkuran = LongArray(KategoriWa.entries.size)
    val waJumlah = IntArray(KategoriWa.entries.size)
    val waTerkirim = LongArray(KategoriWa.entries.size)
    val waTerbesar = Teratas<InfoFile>(aturan.batasWa) { it.ukuran }
    val media = HashMap<String, Long>()
    val apk = mutableListOf<InfoFile>()
    val status = mutableListOf<InfoFile>()
    val perUkuran = HashMap<Long, MutableList<InfoFile>>()
    val semua = ArrayList<InfoFile>()
    var sampahMedia = 0L
    val tidakTerbaca = mutableListOf<String>()
    var jumlahFile = 0
    var jumlahFolder = 0
    val awalan = akar.absolutePath.trimEnd('/') + "/"

    fun relatif(f: File): String = f.absolutePath.removePrefix(awalan)

    val pohon = Folder(akar.name.ifEmpty { "/" }, akar.absolutePath, null)

    // Penelusuran tanpa rekursi agar folder yang sangat dalam tidak menghabiskan stack.
    val tumpukan = ArrayDeque<Pair<File, Folder>>()
    tumpukan.addLast(akar to pohon)
    while (tumpukan.isNotEmpty()) {
        if (dibatalkan()) throw DibatalkanException()
        val (dir, node) = tumpukan.removeLast()
        jumlahFolder++
        val isi = dir.listFiles()
        if (isi == null) {
            tidakTerbaca += relatif(dir)
            node.terbaca = false
            continue
        }
        for (f in isi) {
            if (Files.isSymbolicLink(f.toPath())) continue
            val rel = relatif(f)
            if (f.isDirectory) {
                if (rel in aturan.lewati) continue
                val sub = Folder(f.name, f.absolutePath, node)
                node.anak += sub
                tumpukan.addLast(f to sub)
                continue
            }
            val ukuran = f.length()
            if (f.name.startsWith(".trashed-")) {
                sampahMedia += ukuran
                continue
            }
            val jenis = jenisDari(f.name)
            ukuranJenis[jenis.ordinal] += ukuran
            jumlahJenis[jenis.ordinal]++
            node.ukuranFileLangsung += ukuran
            node.jumlahFileLangsung++
            jumlahFile++
            val info = InfoFile(f.absolutePath, f.name, ukuran, f.lastModified(), jenis)
            terbesar.tambah(info)
            semua += info
            if (info.diubah in 1 until aturan.batasLama) lama.tambah(info)
            kenaliWa(rel)?.let { wa ->
                waUkuran[wa.kategori.ordinal] += ukuran
                waJumlah[wa.kategori.ordinal]++
                if (wa.terkirim) waTerkirim[wa.kategori.ordinal] += ukuran
                waTerbesar.tambah(info)
                if (wa.kategori == KategoriWa.STATUS && f.name != ".nomedia") status += info
            }
            paketMedia(rel)?.let { media.merge(it, ukuran, Long::plus) }
            if (ekstensi(f.name) in EKSTENSI_APK) apk += info
            if (ukuran >= MIN_DUPLIKAT) perUkuran.getOrPut(ukuran) { mutableListOf() } += info
            if (jumlahFile % 500 == 0) kemajuan(jumlahFile, rel.substringBeforeLast('/', ""))
        }
    }
    jumlahkan(pohon)

    fun <K> peta(kunci: List<K>, nilai: (Int) -> Long) = kunci.withIndex().associate { (i, k) -> k to nilai(i) }
    return HasilPindai(
        akar = pohon,
        ukuranPerJenis = peta(Jenis.entries) { ukuranJenis[it] },
        jumlahPerJenis = Jenis.entries.withIndex().associate { (i, k) -> k to jumlahJenis[i] },
        terbesar = terbesar.hasil(),
        lama = lama.hasil(),
        whatsapp = RingkasanWa(
            ukuran = peta(KategoriWa.entries) { waUkuran[it] },
            jumlah = KategoriWa.entries.withIndex().associate { (i, k) -> k to waJumlah[i] },
            terkirim = peta(KategoriWa.entries) { waTerkirim[it] },
            terbesar = waTerbesar.hasil(),
        ),
        mediaPerPaket = media,
        jumlahFile = jumlahFile,
        jumlahFolder = jumlahFolder,
        tidakTerbaca = tidakTerbaca,
        selesai = sekarang(),
        apk = apk.sortedByDescending { it.ukuran },
        statusWa = status.sortedByDescending { it.ukuran },
        ukuranSama = perUkuran.values.filter { it.size >= 2 }.sortedByDescending { it.first().ukuran },
        sampahMedia = sampahMedia,
        semua = semua.sortedByDescending { it.diubah },
    )
}

class DibatalkanException : RuntimeException("Pemindaian dibatalkan")

/** Menjumlahkan ukuran dari bawah ke atas lalu mengurutkan subfolder dari yang terbesar. */
private fun jumlahkan(akar: Folder) {
    // Urutan pasca-order tanpa rekursi.
    val urutan = ArrayList<Folder>()
    val tumpukan = ArrayDeque<Folder>()
    tumpukan.addLast(akar)
    while (tumpukan.isNotEmpty()) {
        val f = tumpukan.removeLast()
        urutan += f
        f.anak.forEach(tumpukan::addLast)
    }
    for (f in urutan.asReversed()) {
        f.ukuran = f.ukuranFileLangsung + f.anak.sumOf { it.ukuran }
        f.jumlahFile = f.jumlahFileLangsung + f.anak.sumOf { it.jumlahFile }
        f.anak.sortByDescending { it.ukuran }
    }
}

/** Mencari folder dengan jalur absolut tertentu di pohon. */
fun Folder.cari(jalur: String): Folder? {
    if (this.jalur == jalur) return this
    if (!jalur.startsWith(this.jalur.trimEnd('/') + "/")) return null
    return anak.firstNotNullOfOrNull { it.cari(jalur) }
}

/** Rantai folder dari akar sampai folder ini. */
fun Folder.rantai(): List<Folder> = generateSequence(this) { it.induk }.toList().asReversed()

/** Jalur relatif terhadap akar pohon ("" untuk akar). */
fun Folder.relatif(): String = rantai().drop(1).joinToString("/") { it.nama }
