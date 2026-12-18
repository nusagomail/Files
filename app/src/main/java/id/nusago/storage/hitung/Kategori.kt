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

/** Semua folder di hasil pindai yang namanya cocok dengan [kueri], lalu file yang cocok; paling banyak [batas]. */
fun cari(hasil: HasilPindai, kueri: String, batas: Int = 300): List<InfoFile> {
    if (kueri.isBlank()) return emptyList()
    val folder = mutableListOf<InfoFile>()
    val tumpukan = ArrayDeque<Folder>().apply { addAll(hasil.akar.anak) }
    while (tumpukan.isNotEmpty() && folder.size < batas) {
        val f = tumpukan.removeLast()
        if (cocokCari(f.nama, kueri)) folder += InfoFile(f.jalur, f.nama, f.ukuran, 0, Jenis.LAINNYA, folder = true)
        tumpukan.addAll(f.anak)
    }
    val file = hasil.semua.asSequence().filter { cocokCari(it.nama, kueri) }.take(batas - folder.size).toList()
    return folder.sortedBy { it.nama.lowercase() } + file
}
