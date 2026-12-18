package id.nusago.storage.hitung

/** Satu baris di penjelajah file: folder atau file. */
data class ItemJelajah(
    val jalur: String,
    val nama: String,
    val folder: Boolean,
    /** Ukuran file, atau ukuran isi folder dari hasil pindai (null bila belum diketahui). */
    val ukuran: Long?,
    val diubah: Long,
    /** Jumlah isi langsung untuk folder (null bila tidak terbaca). */
    val jumlahIsi: Int? = null,
) {
    fun keInfo(): InfoFile = InfoFile(jalur, nama, ukuran ?: 0, diubah, jenisDari(nama), folder)
}

enum class Urutan(val label: String) { NAMA("Nama"), UKURAN("Ukuran"), TANGGAL("Terbaru") }

/** Folder selalu di atas, lalu menurut [urutan]. Nama dibandingkan tanpa huruf besar/kecil dan angka secara wajar (2 < 10). */
fun urutkanIsi(isi: List<ItemJelajah>, urutan: Urutan): List<ItemJelajah> {
    val pembanding: Comparator<ItemJelajah> = when (urutan) {
        Urutan.NAMA -> Comparator { a, b -> bandingNama(a.nama, b.nama) }
        Urutan.UKURAN -> compareByDescending<ItemJelajah> { it.ukuran ?: -1 }.then { a, b -> bandingNama(a.nama, b.nama) }
        Urutan.TANGGAL -> compareByDescending<ItemJelajah> { it.diubah }.then { a, b -> bandingNama(a.nama, b.nama) }
    }
    return isi.sortedWith(compareByDescending<ItemJelajah> { it.folder }.then(pembanding))
}

/** Perbandingan nama "alami": IMG_2 sebelum IMG_10, tanpa membedakan huruf besar/kecil. */
fun bandingNama(a: String, b: String): Int {
    var i = 0
    var j = 0
    while (i < a.length && j < b.length) {
        val ca = a[i]
        val cb = b[j]
        if (ca.isDigit() && cb.isDigit()) {
            val ai = i
            val bj = j
            while (i < a.length && a[i].isDigit()) i++
            while (j < b.length && b[j].isDigit()) j++
            val na = a.substring(ai, i).trimStart('0')
            val nb = b.substring(bj, j).trimStart('0')
            if (na.length != nb.length) return na.length - nb.length
            val c = na.compareTo(nb)
            if (c != 0) return c
        } else {
            val c = ca.lowercaseChar().compareTo(cb.lowercaseChar())
            if (c != 0) return c
            i++
            j++
        }
    }
    return (a.length - i) - (b.length - j)
}

/** Pesan galat untuk nama file/folder baru, atau null bila boleh. */
fun periksaNama(nama: String): String? = when {
    nama.isBlank() -> "Nama tidak boleh kosong"
    nama != nama.trim() -> "Nama tidak boleh diawali atau diakhiri spasi"
    '/' in nama || '\u0000' in nama -> "Nama tidak boleh berisi tanda /"
    nama == "." || nama == ".." -> "Nama tidak boleh hanya titik"
    nama.toByteArray().size > 255 -> "Nama terlalu panjang"
    else -> null
}

enum class HasilTempel { BOLEH, KE_DALAM_DIRINYA, TEMPAT_SAMA }

/** Apakah [sumber] boleh disalin/dipindah ke dalam folder [tujuan]. */
fun bolehTempel(sumber: String, tujuan: String, pindah: Boolean): HasilTempel {
    val s = sumber.trimEnd('/')
    val t = tujuan.trimEnd('/')
    return when {
        t == s || t.startsWith("$s/") -> HasilTempel.KE_DALAM_DIRINYA
        pindah && s.substringBeforeLast('/') == t -> HasilTempel.TEMPAT_SAMA
        else -> HasilTempel.BOLEH
    }
}

/** Nama yang sama di folder tujuan diberi akhiran " (1)", " (2)", dst., agar tidak menimpa file lain. */
fun jalurTujuan(tujuan: String, nama: String, ada: (String) -> Boolean): String =
    jalurPulih(tujuan.trimEnd('/') + "/" + nama, ada)

/** Cocok bila semua kata di [kueri] ada di [nama] (tanpa membedakan huruf besar/kecil). */
fun cocokCari(nama: String, kueri: String): Boolean {
    val kata = kueri.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (kata.isEmpty()) return false
    val n = nama.lowercase()
    return kata.all { it in n }
}
