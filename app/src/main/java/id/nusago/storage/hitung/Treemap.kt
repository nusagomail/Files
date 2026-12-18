package id.nusago.storage.hitung

import kotlin.math.max
import kotlin.math.min

data class Kotak(val x: Float, val y: Float, val lebar: Float, val tinggi: Float)

/**
 * Tata letak treemap "squarified" (Bruls, Huizing & van Wijk 2000).
 * Mengembalikan satu kotak per nilai, dengan urutan yang sama seperti [nilai].
 * Nilai 0 atau negatif mendapat kotak kosong. Luas kotak sebanding dengan nilainya.
 */
fun susunTreemap(nilai: List<Long>, lebar: Float, tinggi: Float): List<Kotak> {
    val hasil = MutableList(nilai.size) { Kotak(0f, 0f, 0f, 0f) }
    val total = nilai.filter { it > 0 }.sum().toDouble()
    if (total <= 0 || lebar <= 0 || tinggi <= 0) return hasil
    val skala = lebar.toDouble() * tinggi / total
    val urut = nilai.indices.filter { nilai[it] > 0 }.sortedByDescending { nilai[it] }
    val luas = urut.associateWith { nilai[it] * skala }

    var x = 0.0
    var y = 0.0
    var w = lebar.toDouble()
    var h = tinggi.toDouble()
    var i = 0
    while (i < urut.size) {
        val sisi = min(w, h)
        val baris = mutableListOf(urut[i])
        var jumlah = luas.getValue(urut[i])
        var j = i + 1
        while (j < urut.size) {
            val calon = jumlah + luas.getValue(urut[j])
            val sekarang = terburuk(baris.map { luas.getValue(it) }, jumlah, sisi)
            val nanti = terburuk(baris.map { luas.getValue(it) } + luas.getValue(urut[j]), calon, sisi)
            if (nanti > sekarang) break
            baris += urut[j]
            jumlah = calon
            j++
        }
        val tebal = jumlah / sisi
        var pos = 0.0
        for (k in baris) {
            val panjang = luas.getValue(k) / tebal
            hasil[k] = if (w >= h) {
                // Baris tegak di sisi kiri.
                Kotak(x.toFloat(), (y + pos).toFloat(), tebal.toFloat(), panjang.toFloat())
            } else {
                Kotak((x + pos).toFloat(), y.toFloat(), panjang.toFloat(), tebal.toFloat())
            }
            pos += panjang
        }
        if (w >= h) {
            x += tebal; w -= tebal
        } else {
            y += tebal; h -= tebal
        }
        i = j
    }
    return hasil
}

/** Rasio sisi terburuk dalam satu baris. */
private fun terburuk(luas: List<Double>, jumlah: Double, sisi: Double): Double {
    val maks = luas.max()
    val minimal = luas.min()
    val s2 = sisi * sisi
    val j2 = jumlah * jumlah
    return max(s2 * maks / j2, j2 / (s2 * minimal))
}
