package id.nusago.storage.hitung

data class InfoRam(val total: Long, val tersedia: Long, val rendah: Boolean) {
    val terpakai: Long get() = total - tersedia
}

/** Pemakaian satu aplikasi dalam beberapa hari terakhir, dari statistik penggunaan Android. */
data class PakaiLatar(
    val paket: String,
    val nama: String,
    val sistem: Boolean,
    /** Lama aplikasi menjalankan layanan latar depan (notifikasi tetap, musik, navigasi, sinkronisasi). */
    val latar: Long,
    /** Lama aplikasi tampil di layar. */
    val tampil: Long,
)

/** Hari yang dihitung untuk aplikasi yang aktif di latar belakang. */
const val HARI_LATAR = 3

/** Aplikasi yang paling lama berjalan di latar belakang (minimal 1 menit), selain aplikasi ini. */
fun aktifLatar(daftar: List<PakaiLatar>, paketSendiri: String, batas: Int = 20): List<PakaiLatar> =
    daftar.filter { it.paket != paketSendiri && it.latar >= 60_000 }
        .sortedByDescending { it.latar }
        .take(batas)
