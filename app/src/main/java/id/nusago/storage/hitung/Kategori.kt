package id.nusago.storage.hitung

/** Pintasan di Beranda. Warna mengikuti jenis file (Unduhan memakai warna "lainnya"). */
enum class Kategori(val label: String, val jenis: Jenis?) {
    FOTO("Foto", Jenis.FOTO),
    VIDEO("Video", Jenis.VIDEO),
    AUDIO("Audio", Jenis.AUDIO),
    DOKUMEN("Dokumen", Jenis.DOKUMEN),
    ARSIP("APK & arsip", Jenis.ARSIP),
    UNDUHAN("Unduhan", null),
}

/** File satu kategori dari hasil pindai, urutan tetap seperti [HasilPindai.semua] (terbaru dulu). */
fun isiKategori(hasil: HasilPindai, k: Kategori): List<InfoFile> {
    val unduhan = hasil.akar.jalur.trimEnd('/') + "/Download/"
    return when (val j = k.jenis) {
        null -> hasil.semua.filter { it.jalur.startsWith(unduhan) }
        else -> hasil.semua.filter { it.jenis == j }
    }
}

/** Hasil pencarian: [daftar] paling banyak sesuai batas, [total] semua yang cocok. */
data class HasilCari(val daftar: List<InfoFile>, val total: Int)

/**
 * Cari dari hasil pindai: folder dan file yang namanya memuat semua kata di [kueri], lalu disaring dan diurutkan.
 * Tanpa kata tetapi dengan saringan aktif, semua file yang lolos saringan ditampilkan (mis. "dokumen terlama").
 */
fun cari(hasil: HasilPindai, kueri: String, saringan: Saringan, sekarang: Long, batas: Int = 500): HasilCari {
    val adaKata = kueri.isNotBlank()
    if (!adaKata && !saringan.aktif) return HasilCari(emptyList(), 0)
    val calon = ArrayList<InfoFile>()
    if (adaKata) {
        val tumpukan = ArrayDeque<Folder>().apply { addAll(hasil.akar.anak) }
        while (tumpukan.isNotEmpty()) {
            val f = tumpukan.removeLast()
            if (cocokCari(f.nama, kueri)) calon += InfoFile(f.jalur, f.nama, f.ukuran, 0, Jenis.LAINNYA, folder = true)
            tumpukan.addAll(f.anak)
        }
        hasil.semua.filterTo(calon) { cocokCari(it.nama, kueri) }
    } else {
        calon.addAll(hasil.semua)
    }
    val urut = terapkan(calon, saringan, sekarang)
    // Folder tetap di atas daftar agar mudah ditemukan.
    val (folder, file) = urut.partition { it.folder }
    val semua = folder + file
    return HasilCari(semua.take(batas), semua.size)
}
