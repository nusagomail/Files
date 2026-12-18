package id.nusago.storage.hitung

/** Izin runtime yang menyentuh data pribadi. */
enum class Izin(val label: String) {
    KAMERA("Kamera"), MIKROFON("Mikrofon"), LOKASI("Lokasi"), SMS("SMS"), KONTAK("Kontak"), PANGGILAN("Log panggilan"),
}

/** Akses khusus yang diberikan lewat halaman Pengaturan tersendiri, bukan dialog izin biasa. */
enum class AksesKhusus(val label: String, val arti: String, val berat: Boolean) {
    AKSESIBILITAS("Aksesibilitas", "bisa membaca isi layar dan menekan tombol atas nama Anda", true),
    ADMIN("Admin perangkat", "bisa mengunci atau menghapus isi HP dan sulit dicopot", true),
    NOTIFIKASI("Membaca notifikasi", "bisa membaca semua notifikasi, termasuk isi chat dan kode OTP", true),
    OVERLAY("Tampil di atas aplikasi lain", "bisa menutupi layar aplikasi lain", false),
    PASANG_APLIKASI("Memasang aplikasi", "boleh memasang aplikasi dari file APK", false),
    PENGGUNAAN("Akses penggunaan", "bisa melihat aplikasi apa yang Anda pakai dan kapan", false),
}

data class InfoKeamanan(
    val paket: String,
    val nama: String,
    /** Aplikasi bawaan HP (tidak bisa dicopot biasa); tidak ikut diperiksa. */
    val sistem: Boolean,
    /** Paket aplikasi yang memasangnya (Play Store, browser, file manager, ...); null bila tidak tercatat. */
    val pemasang: String?,
    /** Nama aplikasi pemasang untuk ditampilkan. */
    val namaPemasang: String?,
    val adaIkon: Boolean,
    /** Terakhir dibuka (atau tanggal pasang bila belum pernah dibuka); null bila akses penggunaan belum diberikan. */
    val terakhirDipakai: Long?,
    val izin: Set<Izin>,
    val khusus: Set<AksesKhusus>,
)

enum class Tingkat(val label: String) { PERHATIKAN("Perhatikan"), PERIKSA("Periksa") }

data class Temuan(val aplikasi: InfoKeamanan, val tingkat: Tingkat, val alasan: List<String>)

/** Toko aplikasi resmi (Google dan produsen HP). */
private val TOKO = setOf(
    "com.android.vending", "com.xiaomi.market", "com.xiaomi.mipicks", "com.sec.android.app.samsungapps",
    "com.huawei.appmarket", "com.heytap.market", "com.oppo.market", "com.bbk.appstore", "com.vivo.appstore",
)

fun dariToko(pemasang: String?): Boolean = pemasang in TOKO

/** Aplikasi yang tidak dibuka selama ini tetapi masih memegang izin dianggap perlu diperiksa. */
const val HARI_TIDAK_DIPAKAI = 90

/**
 * Pemeriksaan keamanan tanpa internet: bukan antivirus, hanya mencari aplikasi (selain bawaan HP dan aplikasi ini)
 * yang memegang akses berat, dipasang dari luar toko resmi, tidak punya ikon, atau lama tidak dibuka tetapi masih
 * memegang izin. "Perhatikan" bila akses berat atau izin dipegang aplikasi dari luar toko, atau aplikasi luar toko
 * tanpa ikon; selain itu "Periksa".
 */
fun periksaKeamanan(daftar: List<InfoKeamanan>, sekarang: Long, paketSendiri: String): List<Temuan> =
    daftar.filter { !it.sistem && it.paket != paketSendiri }.mapNotNull { a ->
        val alasan = mutableListOf<String>()
        val luar = !dariToko(a.pemasang)
        var perhatikan = false
        a.khusus.sortedBy { it.ordinal }.forEach { k ->
            alasan += "${k.label}: ${k.arti}"
            if (k.berat) perhatikan = true
        }
        if (luar) {
            alasan += "Dipasang dari luar toko aplikasi resmi" + (a.namaPemasang?.let { " (lewat $it)" } ?: "")
            if (a.izin.isNotEmpty() || a.khusus.isNotEmpty()) perhatikan = true
        }
        if (!a.adaIkon) {
            alasan += "Tidak punya ikon di layar utama"
            if (luar) perhatikan = true
        }
        val terakhir = a.terakhirDipakai
        if (terakhir != null && a.izin.isNotEmpty()) {
            val hari = ((sekarang - terakhir) / (24 * 3600 * 1000L)).toInt()
            if (hari >= HARI_TIDAK_DIPAKAI) {
                alasan += "Tidak dibuka $hari hari, tetapi masih boleh memakai " +
                    a.izin.sortedBy { it.ordinal }.joinToString(", ") { it.label.lowercase() }
            }
        }
        if (alasan.isEmpty()) null else Temuan(a, if (perhatikan) Tingkat.PERHATIKAN else Tingkat.PERIKSA, alasan)
    }.sortedWith(compareBy<Temuan>({ it.tingkat.ordinal }, { -it.alasan.size }, { it.aplikasi.nama.lowercase() }))

/** Aplikasi (selain bawaan HP) yang memegang setiap izin, urut nama. */
fun pemegangIzin(daftar: List<InfoKeamanan>): Map<Izin, List<InfoKeamanan>> {
    val biasa = daftar.filter { !it.sistem }.sortedBy { it.nama.lowercase() }
    return Izin.entries.associateWith { i -> biasa.filter { i in it.izin } }
}

/** Aplikasi (selain bawaan HP) yang memegang setiap akses khusus, urut nama. */
fun pemegangAkses(daftar: List<InfoKeamanan>): Map<AksesKhusus, List<InfoKeamanan>> {
    val biasa = daftar.filter { !it.sistem }.sortedBy { it.nama.lowercase() }
    return AksesKhusus.entries.associateWith { k -> biasa.filter { k in it.khusus } }
}
