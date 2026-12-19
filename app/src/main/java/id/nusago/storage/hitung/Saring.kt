package id.nusago.storage.hitung

import java.util.Calendar
import java.util.TimeZone

/** Saringan waktu terakhir diubah. */
enum class Waktu(val label: String) {
    SEMUA("Semua waktu"), HARI_INI("Hari ini"), MINGGU("7 hari terakhir"), BULAN("30 hari terakhir"),
    TAHUN_INI("Tahun ini"), LAMA("Lebih dari 1 tahun");

    fun cocok(diubah: Long, sekarang: Long, zona: TimeZone = TimeZone.getDefault()): Boolean {
        val hari = 24 * 3600 * 1000L
        fun awal(bidang: Int): Long = Calendar.getInstance(zona).apply {
            timeInMillis = sekarang
            if (bidang == Calendar.YEAR) set(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return when (this) {
            SEMUA -> true
            HARI_INI -> diubah >= awal(Calendar.DAY_OF_MONTH)
            MINGGU -> diubah >= sekarang - 7 * hari
            BULAN -> diubah >= sekarang - 30 * hari
            TAHUN_INI -> diubah >= awal(Calendar.YEAR)
            LAMA -> diubah in 1 until sekarang - SETAHUN
        }
    }
}

/** Saringan ukuran (berbasis 1000 seperti di seluruh aplikasi). */
enum class SaringUkuran(val label: String, val min: Long, val maks: Long) {
    SEMUA("Semua ukuran", 0, Long.MAX_VALUE),
    KECIL("Di bawah 1 MB", 0, 1_000_000),
    SEDANG("1–100 MB", 1_000_000, 100_000_000),
    BESAR("100 MB–1 GB", 100_000_000, 1_000_000_000),
    RAKSASA("Di atas 1 GB", 1_000_000_000, Long.MAX_VALUE);

    fun cocok(ukuran: Long): Boolean = ukuran >= min && ukuran < maks
}

data class Saringan(
    val urutan: Urutan = Urutan.TERBARU,
    val waktu: Waktu = Waktu.SEMUA,
    val ukuran: SaringUkuran = SaringUkuran.SEMUA,
    /** null = semua jenis. */
    val jenis: Jenis? = null,
) {
    /** Ada saringan selain urutan. */
    val aktif: Boolean get() = waktu != Waktu.SEMUA || ukuran != SaringUkuran.SEMUA || jenis != null
}

/** Menyaring lalu mengurutkan. Saringan jenis tidak meloloskan folder. */
fun terapkan(file: List<InfoFile>, s: Saringan, sekarang: Long, zona: TimeZone = TimeZone.getDefault()): List<InfoFile> =
    file.filter {
        (s.jenis == null || (!it.folder && it.jenis == s.jenis)) &&
            s.waktu.cocok(it.diubah, sekarang, zona) && s.ukuran.cocok(it.ukuran)
    }.sortedWith(pembanding(s.urutan, { it.nama }, { it.ukuran }, { it.diubah }))
