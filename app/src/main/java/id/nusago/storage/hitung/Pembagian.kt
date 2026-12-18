package id.nusago.storage.hitung

/** Satu bagian di bar penyimpanan. [warna] adalah slot warna kategori (0..6) atau -1 untuk abu-abu. */
data class Bagian(val label: String, val ukuran: Long, val warna: Int)

/** Ukuran aplikasi menurut Android (StorageStatsManager). */
data class UkuranAplikasi(
    val paket: String,
    val nama: String,
    /** File APK dan library. */
    val aplikasi: Long,
    /** Data, termasuk cache dan folder aplikasi di penyimpanan bersama (Android/data, Android/media). */
    val data: Long,
    val cache: Long,
    val sistem: Boolean,
) {
    val total: Long get() = aplikasi + data
}

/**
 * Data aplikasi dikurangi Android/media/<paket> yang sudah terhitung sebagai file
 * (mis. media WhatsApp), agar tidak terhitung dua kali.
 */
fun dataTanpaMedia(a: UkuranAplikasi, mediaPerPaket: Map<String, Long>): Long =
    (a.data - (mediaPerPaket[a.paket] ?: 0)).coerceAtLeast(0)

fun totalAplikasi(daftar: List<UkuranAplikasi>, mediaPerPaket: Map<String, Long>): Long =
    daftar.sumOf { it.aplikasi + dataTanpaMedia(it, mediaPerPaket) }

/**
 * Membagi ruang terpakai menjadi jenis file, aplikasi, dan sistem.
 * [sampah] = isi tempat sampah (aplikasi ini dan Android) yang masih memakan ruang.
 * Tanpa izin akses penggunaan ([aplikasi] null), aplikasi dan sistem digabung.
 * Sisa yang tidak terhitung (sistem Android, file aplikasi lain yang tidak terbaca) masuk "Sistem & lainnya";
 * bila hasil pindai lebih besar dari terpakai (selisih pembulatan blok), sisa dianggap 0.
 */
fun pembagian(terpakai: Long, perJenis: Map<Jenis, Long>, aplikasi: Long?, sampah: Long = 0): List<Bagian> {
    val hasil = mutableListOf<Bagian>()
    Jenis.entries.forEachIndexed { i, j -> hasil += Bagian(j.label, perJenis[j] ?: 0, i) }
    hasil += Bagian(LABEL_SAMPAH, sampah, Jenis.entries.size + 1)
    val file = perJenis.values.sum() + sampah
    if (aplikasi != null) {
        hasil += Bagian("Aplikasi", aplikasi, Jenis.entries.size)
        hasil += Bagian("Sistem & lainnya", (terpakai - file - aplikasi).coerceAtLeast(0), -1)
    } else {
        hasil += Bagian("Aplikasi & sistem", (terpakai - file).coerceAtLeast(0), -1)
    }
    return hasil
}

const val LABEL_SAMPAH = "Tempat sampah"
