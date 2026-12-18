package id.nusago.storage.hitung

import org.json.JSONArray
import org.json.JSONObject

/** Lama file disimpan di tempat sampah sebelum dihapus permanen (sama dengan tempat sampah Android). */
const val HARI_SAMPAH = 30
const val MS_HARI = 24L * 3600 * 1000

/** Satu file di tempat sampah aplikasi. [lokasi] = jalur file di folder sampah, [asal] = jalur sebelum dihapus. */
data class IsiSampah(
    val id: String,
    val asal: String,
    val lokasi: String,
    val ukuran: Long,
    val dihapus: Long,
) {
    val nama: String get() = asal.substringAfterLast('/')
    fun kedaluwarsa(): Long = dihapus + HARI_SAMPAH * MS_HARI
}

/** Sisa hari sebelum dihapus permanen, dibulatkan ke atas, minimal 0. */
fun sisaHari(kedaluwarsa: Long, sekarang: Long): Int =
    ((kedaluwarsa - sekarang + MS_HARI - 1) / MS_HARI).toInt().coerceAtLeast(0)

fun sampahKeTeks(daftar: List<IsiSampah>): String = JSONArray().apply {
    daftar.forEach {
        put(JSONObject().put("id", it.id).put("asal", it.asal).put("lokasi", it.lokasi).put("ukuran", it.ukuran).put("dihapus", it.dihapus))
    }
}.toString(1)

/** Teks rusak atau kosong menghasilkan daftar kosong. */
fun sampahDariTeks(teks: String?): List<IsiSampah> {
    if (teks.isNullOrBlank()) return emptyList()
    return try {
        val a = JSONArray(teks)
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            IsiSampah(o.getString("id"), o.getString("asal"), o.getString("lokasi"), o.getLong("ukuran"), o.getLong("dihapus"))
        }
    } catch (e: Exception) {
        emptyList()
    }
}

/**
 * Jalur untuk memulihkan file ke [asal]. Bila sudah ada file lain di sana, diberi akhiran
 * " (1)", " (2)", ... sebelum ekstensi, agar tidak menimpa apa pun.
 */
fun jalurPulih(asal: String, ada: (String) -> Boolean): String {
    if (!ada(asal)) return asal
    val folder = asal.substringBeforeLast('/')
    val nama = asal.substringAfterLast('/')
    val titik = nama.lastIndexOf('.')
    val dasar = if (titik > 0) nama.substring(0, titik) else nama
    val ext = if (titik > 0) nama.substring(titik) else ""
    var i = 1
    while (true) {
        val calon = "$folder/$dasar ($i)$ext"
        if (!ada(calon)) return calon
        i++
    }
}

/** Nama asli dari nama file di tempat sampah Android: ".trashed-1736000000-IMG_1.jpg" → "IMG_1.jpg". */
fun namaTanpaTrashed(nama: String): String = nama.replace(Regex("^\\.trashed-\\d+-"), "")
