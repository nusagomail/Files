package id.nusago.storage.hitung

import org.json.JSONArray
import org.json.JSONObject

/** Ringkasan satu pemindaian, disimpan di HP untuk dibandingkan dengan pemindaian berikutnya. */
data class Catatan(
    val waktu: Long,
    val total: Long,
    val terpakai: Long,
    val perJenis: Map<Jenis, Long>,
    /** Ukuran folder di tingkat teratas penyimpanan (nama → byte). */
    val folderAtas: Map<String, Long>,
    val whatsapp: Long,
    /** Null bila izin akses penggunaan belum diberikan. */
    val aplikasi: Long?,
)

fun catatanDari(hasil: HasilPindai, total: Long, terpakai: Long, aplikasi: Long?): Catatan = Catatan(
    waktu = hasil.selesai,
    total = total,
    terpakai = terpakai,
    perJenis = hasil.ukuranPerJenis,
    folderAtas = hasil.akar.anak.associate { it.nama to it.ukuran } +
        (if (hasil.akar.ukuranFileLangsung > 0) mapOf(FILE_LANGSUNG to hasil.akar.ukuranFileLangsung) else emptyMap()),
    whatsapp = hasil.whatsapp.total,
    aplikasi = aplikasi,
)

const val FILE_LANGSUNG = "(file di luar folder)"

fun Catatan.keJson(): JSONObject = JSONObject().apply {
    put("waktu", waktu)
    put("total", total)
    put("terpakai", terpakai)
    put("jenis", JSONObject().apply { perJenis.forEach { (k, v) -> put(k.name, v) } })
    put("folder", JSONObject().apply { folderAtas.forEach { (k, v) -> put(k, v) } })
    put("whatsapp", whatsapp)
    if (aplikasi != null) put("aplikasi", aplikasi)
}

fun catatanDariJson(o: JSONObject): Catatan {
    val jenis = o.getJSONObject("jenis")
    val folder = o.getJSONObject("folder")
    return Catatan(
        waktu = o.getLong("waktu"),
        total = o.getLong("total"),
        terpakai = o.getLong("terpakai"),
        // Jenis yang tidak dikenal (versi lama/baru) dilewati.
        perJenis = Jenis.entries.associateWith { jenis.optLong(it.name, 0) },
        folderAtas = folder.keys().asSequence().associateWith { folder.getLong(it) },
        whatsapp = o.optLong("whatsapp", 0),
        aplikasi = if (o.has("aplikasi")) o.getLong("aplikasi") else null,
    )
}

/** Riwayat paling banyak [BATAS_RIWAYAT] catatan, terbaru di akhir. */
const val BATAS_RIWAYAT = 30

fun riwayatKeTeks(daftar: List<Catatan>): String =
    JSONArray().apply { daftar.takeLast(BATAS_RIWAYAT).forEach { put(it.keJson()) } }.toString()

/** Teks rusak atau kosong menghasilkan riwayat kosong. */
fun riwayatDariTeks(teks: String?): List<Catatan> {
    if (teks.isNullOrBlank()) return emptyList()
    return try {
        val a = JSONArray(teks)
        (0 until a.length()).map { catatanDariJson(a.getJSONObject(it)) }
    } catch (e: Exception) {
        emptyList()
    }
}

data class Perubahan(val label: String, val sebelum: Long, val sesudah: Long) {
    val selisih: Long get() = sesudah - sebelum
}

data class Perbandingan(
    val sejak: Long,
    val terpakai: Perubahan,
    val jenis: List<Perubahan>,
    /** Folder teratas yang berubah, urut dari perubahan terbesar (naik atau turun). */
    val folder: List<Perubahan>,
)

/** Membandingkan dua catatan. Perubahan folder di bawah [ambang] byte tidak ditampilkan. */
fun bandingkan(lama: Catatan, baru: Catatan, ambang: Long = 1_000_000, batas: Int = 8): Perbandingan {
    val namaFolder = lama.folderAtas.keys + baru.folderAtas.keys
    val folder = namaFolder
        .map { Perubahan(it, lama.folderAtas[it] ?: 0, baru.folderAtas[it] ?: 0) }
        .filter { kotlin.math.abs(it.selisih) >= ambang }
        .sortedByDescending { kotlin.math.abs(it.selisih) }
        .take(batas)
    return Perbandingan(
        sejak = lama.waktu,
        terpakai = Perubahan("Terpakai", lama.terpakai, baru.terpakai),
        jenis = Jenis.entries.map { Perubahan(it.label, lama.perJenis[it] ?: 0, baru.perJenis[it] ?: 0) },
        folder = folder,
    )
}
