package id.nusago.storage.hitung

import java.util.PriorityQueue

/** Menyimpan paling banyak [batas] item dengan nilai terbesar menurut [nilai]. */
class Teratas<T>(private val batas: Int, private val nilai: (T) -> Long) {
    private val antrean = PriorityQueue<T>(compareBy(nilai))

    fun tambah(item: T) {
        if (antrean.size < batas) {
            antrean.add(item)
        } else if (nilai(item) > nilai(antrean.peek()!!)) {
            antrean.poll()
            antrean.add(item)
        }
    }

    /** Hasil urut dari yang terbesar. */
    fun hasil(): List<T> = antrean.sortedByDescending(nilai)
}

/** Satu tahun, batas file "lama". */
const val SETAHUN = 365L * 24 * 3600 * 1000

/**
 * Daftar file terbesar (atau terbesar yang lama) untuk satu jenis. [HasilPindai.terbesar] hanya menyimpan 500 file
 * terbesar dari semua jenis, jadi jenis yang filenya kecil (foto, audio) bisa tidak kebagian; untuk satu jenis,
 * daftar diambil dari semua file.
 */
fun fileTerbesar(hasil: HasilPindai, jenis: Jenis?, lama: Boolean, batas: Int = 500): List<InfoFile> {
    if (jenis == null || hasil.semua.isEmpty()) {
        val sumber = if (lama) hasil.lama else hasil.terbesar
        return if (jenis == null) sumber else sumber.filter { it.jenis == jenis }
    }
    val batasLama = hasil.selesai - SETAHUN
    val t = Teratas<InfoFile>(batas) { it.ukuran }
    for (f in hasil.semua) {
        if (f.folder || f.jenis != jenis) continue
        if (lama && f.diubah !in 1 until batasLama) continue
        t.tambah(f)
    }
    return t.hasil()
}
