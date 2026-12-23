package id.nusago.storage.hitung

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Hasil pindai disimpan di HP (pemilik 2026-12-19: "kalau sudah scan jangan scan otomatis lagi") agar saat aplikasi
 * dibuka lagi hasil terakhir langsung tampil; pindai ulang hanya bila pemilik menekan "Pindai ulang".
 * Format biner bergzip; bila versinya beda atau berkas rusak, [bacaHasil] mengembalikan null dan aplikasi memindai.
 */
private const val VERSI_SIMPANAN = 1

fun simpanHasil(h: HasilPindai, keluar: OutputStream) {
    DataOutputStream(GZIPOutputStream(keluar.buffered())).use { o ->
        o.writeInt(VERSI_SIMPANAN)
        o.writeInt(Jenis.entries.size); o.writeInt(KategoriWa.entries.size)
        // Pohon folder, pra-urut.
        val tumpukan = ArrayDeque<Folder>().apply { addLast(h.akar) }
        o.writeUTF(h.akar.jalur)
        while (tumpukan.isNotEmpty()) {
            val f = tumpukan.removeLast()
            o.writeUTF(f.nama)
            o.writeLong(f.ukuran); o.writeInt(f.jumlahFile)
            o.writeLong(f.ukuranFileLangsung); o.writeInt(f.jumlahFileLangsung)
            o.writeBoolean(f.terbaca)
            o.writeInt(f.anak.size)
            for (a in f.anak.asReversed()) tumpukan.addLast(a)
        }
        // Semua file; daftar lain menunjuk ke sini.
        val indeks = HashMap<String, Int>(h.semua.size * 2)
        o.writeInt(h.semua.size)
        h.semua.forEachIndexed { i, f ->
            indeks[f.jalur] = i
            o.writeUTF(f.jalur); o.writeUTF(f.nama); o.writeLong(f.ukuran); o.writeLong(f.diubah); o.writeInt(f.jenis.ordinal)
        }
        fun daftar(d: List<InfoFile>) {
            val ada = d.mapNotNull { indeks[it.jalur] }
            o.writeInt(ada.size); ada.forEach(o::writeInt)
        }
        daftar(h.terbesar); daftar(h.lama); daftar(h.whatsapp.terbesar); daftar(h.apk); daftar(h.statusWa)
        o.writeInt(h.ukuranSama.size); h.ukuranSama.forEach(::daftar)
        for (j in Jenis.entries) { o.writeLong(h.ukuranPerJenis[j] ?: 0); o.writeInt(h.jumlahPerJenis[j] ?: 0) }
        for (k in KategoriWa.entries) {
            o.writeLong(h.whatsapp.ukuran[k] ?: 0); o.writeInt(h.whatsapp.jumlah[k] ?: 0); o.writeLong(h.whatsapp.terkirim[k] ?: 0)
        }
        o.writeInt(h.mediaPerPaket.size); h.mediaPerPaket.forEach { (p, u) -> o.writeUTF(p); o.writeLong(u) }
        o.writeInt(h.jumlahFile); o.writeInt(h.jumlahFolder)
        o.writeInt(h.tidakTerbaca.size); h.tidakTerbaca.forEach(o::writeUTF)
        o.writeLong(h.selesai); o.writeLong(h.sampahMedia)
    }
}

fun bacaHasil(masuk: InputStream): HasilPindai? = runCatching {
    DataInputStream(GZIPInputStream(masuk.buffered())).use { i ->
        if (i.readInt() != VERSI_SIMPANAN || i.readInt() != Jenis.entries.size || i.readInt() != KategoriWa.entries.size) return null
        val jalurAkar = i.readUTF()
        lateinit var akar: Folder
        // (folder, sisa anak yang belum dibaca)
        val tumpukan = ArrayDeque<Pair<Folder, IntArray>>()
        var pertama = true
        do {
            val induk = tumpukan.lastOrNull()?.first
            val nama = i.readUTF()
            val f = Folder(nama, if (induk == null) jalurAkar else induk.jalur.trimEnd('/') + "/" + nama, induk)
            f.ukuran = i.readLong(); f.jumlahFile = i.readInt()
            f.ukuranFileLangsung = i.readLong(); f.jumlahFileLangsung = i.readInt()
            f.terbaca = i.readBoolean()
            val n = i.readInt()
            if (pertama) { akar = f; pertama = false } else {
                induk!!.anak += f
                tumpukan.last().second[0]--
            }
            if (n > 0) tumpukan.addLast(f to intArrayOf(n))
            while (tumpukan.isNotEmpty() && tumpukan.last().second[0] == 0) tumpukan.removeLast()
        } while (tumpukan.isNotEmpty())
        val semua = List(i.readInt()) {
            InfoFile(i.readUTF(), i.readUTF(), i.readLong(), i.readLong(), Jenis.entries[i.readInt()])
        }
        fun daftar() = List(i.readInt()) { semua[i.readInt()] }
        val terbesar = daftar(); val lama = daftar(); val waTerbesar = daftar(); val apk = daftar(); val status = daftar()
        val ukuranSama = List(i.readInt()) { daftar() }
        val uj = HashMap<Jenis, Long>(); val jj = HashMap<Jenis, Int>()
        for (j in Jenis.entries) { uj[j] = i.readLong(); jj[j] = i.readInt() }
        val wu = HashMap<KategoriWa, Long>(); val wj = HashMap<KategoriWa, Int>(); val wt = HashMap<KategoriWa, Long>()
        for (k in KategoriWa.entries) { wu[k] = i.readLong(); wj[k] = i.readInt(); wt[k] = i.readLong() }
        val media = HashMap<String, Long>().apply { repeat(i.readInt()) { put(i.readUTF(), i.readLong()) } }
        val jumlahFile = i.readInt(); val jumlahFolder = i.readInt()
        val tidakTerbaca = List(i.readInt()) { i.readUTF() }
        val selesai = i.readLong(); val sampahMedia = i.readLong()
        HasilPindai(
            akar = akar, ukuranPerJenis = uj, jumlahPerJenis = jj, terbesar = terbesar, lama = lama,
            whatsapp = RingkasanWa(wu, wj, wt, waTerbesar), mediaPerPaket = media,
            jumlahFile = jumlahFile, jumlahFolder = jumlahFolder, tidakTerbaca = tidakTerbaca, selesai = selesai,
            apk = apk, statusWa = status, ukuranSama = ukuranSama, sampahMedia = sampahMedia, semua = semua,
        )
    }
}.getOrNull()

/** Hasil cari duplikat dan foto & video kembar: satu kelompok per baris, jalur dipisah tab, urutan tetap. */
fun kelompokKeTeks(kelompok: List<Duplikat>): String =
    kelompok.joinToString("\n") { d -> d.file.joinToString("\t") { it.jalur } }

/**
 * Kebalikan [kelompokKeTeks]; file yang tidak ada lagi di [semua] dibuang, kelompok tersisa satu file ikut dibuang.
 * Kelompok kembar (bukan [isiSama]) yang kehilangan file yang disimpan dibuang seluruhnya, seperti [sisakan].
 */
fun kelompokDariTeks(teks: String, semua: List<InfoFile>, isiSama: Boolean = true): List<Duplikat> {
    val peta = semua.associateBy { it.jalur }
    return teks.lineSequence().filter { it.isNotBlank() }
        .map { it.split('\t') }
        .filter { isiSama || it.first() in peta }
        .map { jalur -> Duplikat(jalur.mapNotNull { peta[it] }) }
        .filter { it.file.size >= 2 }
        .toList()
}
