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
