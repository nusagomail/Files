package id.nusago.storage.hitung

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val SIMBOL = DecimalFormatSymbols(Locale.ROOT).apply {
    groupingSeparator = '.'
    decimalSeparator = ','
}

private fun pola(p: String) = DecimalFormat(p, SIMBOL)

/** Angka gaya Indonesia: titik ribuan. */
fun formatAngka(n: Long): String = pola("#,##0").format(n)

private val SATUAN = listOf("B", "KB", "MB", "GB", "TB")

/**
 * Ukuran berbasis 1000 (1 GB = 1.000.000.000 byte), sama dengan Pengaturan Android.
 * Dua desimal di bawah 10, satu desimal di bawah 100, selebihnya bulat; koma desimal.
 */
fun formatUkuran(byte: Long): String {
    if (byte < 0) return "-" + formatUkuran(-byte)
    if (byte < 1000) return "$byte B"
    var nilai = byte.toDouble()
    var i = 0
    while (nilai >= 999.5 && i < SATUAN.lastIndex) {
        nilai /= 1000.0
        i++
    }
    val teks = when {
        nilai < 9.995 -> pola("0.00").format(nilai)
        nilai < 99.95 -> pola("0.0").format(nilai)
        else -> pola("0").format(nilai)
    }
    return "$teks ${SATUAN[i]}"
}

/** Selisih bertanda: "+1,20 GB", "−300 MB", "0 B". */
fun formatSelisih(byte: Long): String = when {
    byte > 0 -> "+" + formatUkuran(byte)
    byte < 0 -> "−" + formatUkuran(-byte)
    else -> "0 B"
}

/** Persen dengan satu desimal: 0,253 → "25,3%". */
fun formatPersen(bagian: Double): String = pola("0.0").format(bagian * 100) + "%"

private val BULAN = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

/** Tanggal pendek: "5 Mar 2025". */
fun formatTanggal(ms: Long, zona: TimeZone = TimeZone.getDefault()): String {
    val c = java.util.Calendar.getInstance(zona).apply { timeInMillis = ms }
    return "${c.get(java.util.Calendar.DAY_OF_MONTH)} ${BULAN[c.get(java.util.Calendar.MONTH)]} ${c.get(java.util.Calendar.YEAR)}"
}

/** Tanggal dan jam: "5 Mar 2025 14.07". */
fun formatWaktu(ms: Long, zona: TimeZone = TimeZone.getDefault()): String {
    val jam = SimpleDateFormat("HH.mm", Locale.ROOT).apply { timeZone = zona }.format(Date(ms))
    return formatTanggal(ms, zona) + " " + jam
}

/** Lama waktu: "2 jam 5 menit", "45 menit", "kurang dari 1 menit". */
fun formatDurasi(ms: Long): String {
    val menit = ms / 60_000
    val jam = menit / 60
    val sisa = menit % 60
    return when {
        menit < 1 -> "kurang dari 1 menit"
        jam == 0L -> "$menit menit"
        sisa == 0L -> "$jam jam"
        else -> "$jam jam $sisa menit"
    }
}
