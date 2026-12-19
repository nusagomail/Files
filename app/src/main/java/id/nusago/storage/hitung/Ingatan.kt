package id.nusago.storage.hitung

import java.io.File

/**
 * Ingatan hasil baca file (sidik foto/video, SHA-256) agar pencarian yang terhenti atau diulang tidak membaca
 * semuanya lagi. Kunci memuat jalur, ukuran, dan waktu ubah: file yang berubah otomatis dibaca ulang.
 * Disimpan sebagai teks "kunci<TAB>nilai" per baris; paling banyak [maks] baris (yang lama dibuang dulu).
 */
class Ingatan(private val berkas: File, private val maks: Int = 300_000) {
    private val peta = LinkedHashMap<String, String>()
    private var berubah = 0

    init {
        runCatching {
            if (berkas.exists()) berkas.forEachLine { b ->
                val i = b.indexOf('\t')
                if (i > 0) peta[b.substring(0, i)] = b.substring(i + 1)
            }
        }
    }

    @Synchronized operator fun get(kunci: String): String? = peta[kunci]

    @Synchronized operator fun set(kunci: String, nilai: String) {
        peta.remove(kunci)
        peta[kunci] = nilai
        berubah++
        while (peta.size > maks) peta.remove(peta.keys.first())
    }

    @Synchronized fun ukuran(): Int = peta.size

    /** Menulis ke berkas bila ada yang berubah sejak simpan terakhir (lewat berkas sementara, lalu diganti). */
    @Synchronized fun simpan() {
        if (berubah == 0) return
        runCatching {
            val tmp = File(berkas.path + ".tmp")
            tmp.bufferedWriter().use { w -> for ((k, v) in peta) { w.write(k); w.write('\t'.code); w.write(v); w.write('\n'.code) } }
            if (!tmp.renameTo(berkas)) { berkas.delete(); tmp.renameTo(berkas) }
            berubah = 0
        }
    }

    companion object {
        /** Kunci satu file; [jenis] membedakan sidik foto/video, SHA-256 awal, dan SHA-256 penuh. */
        fun kunci(jenis: String, f: InfoFile): String = "$jenis|${f.ukuran}|${f.diubah}|${f.jalur.replace('\t', ' ').replace('\n', ' ')}"
    }
}

/** Nilai ingatan untuk file yang gagal dibaca (rusak atau macet), agar tidak dicoba lagi sampai file berubah. */
const val TAK_TERBACA = "x"

/** Sidik foto/video sebagai teks "sidik,lebar,tinggi,durasi" (durasi kosong untuk foto). */
fun simpanSidik(s: SidikMirip): String = "${s.sidik},${s.lebar},${s.tinggi},${s.durasi ?: ""}"

/** Kebalikan [simpanSidik]; null bila teksnya bukan sidik. */
fun bacaSidikTersimpan(f: InfoFile, teks: String): SidikMirip? {
    val b = teks.split(',')
    if (b.size != 4) return null
    return SidikMirip(f, b[0].toLongOrNull() ?: return null, b[1].toIntOrNull() ?: return null, b[2].toIntOrNull() ?: return null, b[3].toLongOrNull())
}
