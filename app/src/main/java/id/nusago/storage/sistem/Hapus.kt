package id.nusago.storage.sistem

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import id.nusago.storage.hitung.*
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

/**
 * Tempat sampah milik aplikasi untuk file selain media (APK, dokumen, arsip, atau media yang tidak dikenal
 * MediaStore). File dipindah (rename, tanpa menyalin) ke <penyimpanan>/.StorageAnalyzer/sampah/<id>/, dan
 * daftarnya disimpan di <penyimpanan>/.StorageAnalyzer/sampah.json sehingga tetap ada walau aplikasi dipasang ulang.
 * Isi folder sampah yang tidak ada di daftar (daftar rusak atau hilang) tetap ditampilkan dan dipulihkan ke Download.
 */
class SampahAplikasi(
    private val ctx: Context,
    private val akar: File = akarPenyimpanan(),
    private val pindah: (File, File) -> Boolean = File::renameTo,
) {
    private val folder = File(akar, FOLDER_APLIKASI)
    private val isiFolder = File(folder, "sampah")
    private val indeks = File(folder, "sampah.json")

    @Synchronized
    fun daftar(): List<IsiSampah> {
        val tercatat = sampahDariTeks(indeks.takeIf { it.exists() }?.readText())
            .filter { diFolderSampah(it.lokasi) && File(it.lokasi).exists() }
        val dikenal = tercatat.mapTo(HashSet()) { it.id }
        val tanpaCatatan = isiFolder.listFiles().orEmpty()
            .filter { it.isDirectory && it.name !in dikenal }
            .sortedBy { it.name }
            .mapNotNull { d ->
                val f = d.listFiles()?.firstOrNull() ?: return@mapNotNull null
                IsiSampah(
                    id = d.name,
                    asal = File(akar, "Download/${f.name}").absolutePath,
                    lokasi = f.absolutePath,
                    ukuran = f.walkTopDown().filter { it.isFile }.sumOf { it.length() },
                    // Nama folder = "<waktu dihapus>-<urutan>".
                    dihapus = d.name.substringBefore('-').toLongOrNull() ?: d.lastModified(),
                )
            }
        return tercatat + tanpaCatatan
    }

    /** Daftar bisa diubah aplikasi lain, jadi yang di luar folder sampah tidak pernah disentuh. */
    private fun diFolderSampah(lokasi: String): Boolean {
        val f = File(lokasi).normalize()
        return f.startsWith(isiFolder) && f != isiFolder
    }

    @Synchronized
    private fun simpan(daftar: List<IsiSampah>) {
        folder.mkdirs()
        File(folder, ".nomedia").takeIf { !it.exists() }?.createNewFile()
        // Ditulis ke file baru lalu ditukar, agar daftar tidak terpotong bila aplikasi mati di tengah penulisan.
        val teks = sampahKeTeks(daftar)
        val baru = File(folder, "sampah.json.baru")
        FileOutputStream(baru).use { it.write(teks.toByteArray()); it.fd.sync() }
        if (!baru.renameTo(indeks)) {
            indeks.writeText(teks)
            baru.delete()
        }
    }

    /** Memindahkan file ke sampah. Mengembalikan file yang berhasil dipindah. */
    @Synchronized
    fun pindahkan(file: List<InfoFile>, sekarang: Long = System.currentTimeMillis()): List<InfoFile> {
        if (file.isEmpty()) return emptyList()
        val lama = daftar()
        val rencana = file.mapIndexed { i, f ->
            val id = "$sekarang-$i"
            f to IsiSampah(id, f.jalur, File(File(isiFolder, id), f.nama).absolutePath, f.ukuran, sekarang)
        }
        // Dicatat sebelum dipindah: bila aplikasi mati di tengah jalan, folder asalnya tetap diketahui.
        simpan(lama + rencana.map { it.second })
        val berhasil = mutableListOf<InfoFile>()
        for ((f, isi) in rencana) {
            val tujuan = File(isi.lokasi)
            tujuan.parentFile!!.mkdirs()
            if (pindah(File(f.jalur), tujuan)) berhasil += f else tujuan.parentFile!!.delete()
        }
        simpan(daftar())
        pindaiMedia(berhasil.map { it.jalur })
        return berhasil
    }

    /** Mengembalikan file ke folder asalnya (tanpa menimpa file lain). Mengembalikan jumlah yang berhasil. */
    @Synchronized
    fun pulihkan(id: Set<String>): Int {
        val semua = daftar()
        val pulih = mutableListOf<String>()
        val sisa = semua.filter { isi ->
            if (isi.id !in id) return@filter true
            val tujuan = File(jalurPulih(isi.asal) { File(it).exists() })
            tujuan.parentFile?.mkdirs()
            if (File(isi.lokasi).renameTo(tujuan)) {
                File(isi.lokasi).parentFile?.delete()
                pulih += tujuan.absolutePath
                false
            } else {
                true
            }
        }
        simpan(sisa)
        pindaiMedia(pulih)
        return pulih.size
    }

    /** Menghapus permanen. Mengembalikan jumlah byte yang dibebaskan. */
    @Synchronized
    fun hapusPermanen(id: Set<String>): Long {
        var bebas = 0L
        val sisa = daftar().filter { isi ->
            if (isi.id !in id) return@filter true
            val f = File(isi.lokasi)
            if (hapusPohon(f)) {
                f.parentFile?.delete()
                bebas += isi.ukuran
                false
            } else {
                true
            }
        }
        simpan(sisa)
        return bebas
    }

    /** Menghapus permanen isi yang sudah lebih dari 30 hari. */
    fun bersihkanKedaluwarsa(sekarang: Long = System.currentTimeMillis()): Long =
        hapusPermanen(daftar().filter { it.kedaluwarsa() <= sekarang }.mapTo(HashSet()) { it.id })

    /** Memberi tahu MediaStore bahwa file di jalur ini berubah (hilang atau kembali). */
    private fun pindaiMedia(jalur: List<String>) {
        if (jalur.isNotEmpty()) MediaScannerConnection.scanFile(ctx, jalur.toTypedArray(), null, null)
    }
}

/** File media di tempat sampah bawaan Android. */
data class MediaSampah(val uri: Uri, val nama: String, val folder: String, val ukuran: Long, val kedaluwarsa: Long)

private val KOLEKSI = listOf(
    MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE to MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
    MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO to MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
    MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO to MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
)

/**
 * Alamat MediaStore untuk file foto, video, dan audio di [jalur]. File yang tidak dikenal MediaStore
 * (mis. di folder .nomedia) atau bukan media tidak ada di hasil; file itu masuk tempat sampah aplikasi.
 */
@Suppress("DEPRECATION") // Kolom DATA masih bisa dibaca dengan izin akses semua file.
fun uriMedia(ctx: Context, jalur: List<String>): Map<String, Uri> {
    val hasil = HashMap<String, Uri>()
    val koleksi = KOLEKSI.toMap()
    jalur.chunked(200).forEach { potong ->
        val tanya = potong.joinToString(",") { "?" }
        ctx.contentResolver.query(
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
            arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.DATA, MediaStore.Files.FileColumns.MEDIA_TYPE),
            "${MediaStore.Files.FileColumns.DATA} IN ($tanya)",
            potong.toTypedArray(),
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                val dasar = koleksi[c.getInt(2)] ?: continue
                hasil[c.getString(1)] = ContentUris.withAppendedId(dasar, c.getLong(0))
            }
        }
    }
    return hasil
}

/** Android 16 menolak permintaan untuk lebih dari 2.000 media sekaligus; selebihnya dibagi ke jendela berikutnya. */
const val BATAS_MEDIA = 2000

/** Permintaan Android (dengan jendela konfirmasinya) untuk memindah media ke / dari tempat sampah. */
fun mintaSampahMedia(ctx: Context, uri: Collection<Uri>, keSampah: Boolean): PendingIntent =
    MediaStore.createTrashRequest(ctx.contentResolver, uri, keSampah)

/** Permintaan Android untuk menghapus media secara permanen. */
fun mintaHapusMedia(ctx: Context, uri: Collection<Uri>): PendingIntent =
    MediaStore.createDeleteRequest(ctx.contentResolver, uri)

/** Isi tempat sampah bawaan Android (foto, video, audio). */
@Suppress("DEPRECATION")
fun daftarMediaSampah(ctx: Context): List<MediaSampah> {
    val hasil = mutableListOf<MediaSampah>()
    for ((_, dasar) in KOLEKSI) {
        val argumen = Bundle().apply { putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY) }
        ctx.contentResolver.query(
            dasar,
            arrayOf(
                MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATA,
                MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_EXPIRES,
            ),
            argumen,
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                val data = c.getString(2) ?: ""
                hasil += MediaSampah(
                    uri = ContentUris.withAppendedId(dasar, c.getLong(0)),
                    nama = namaTanpaTrashed(c.getString(1) ?: data.substringAfterLast('/')),
                    folder = data.substringBeforeLast('/'),
                    ukuran = c.getLong(3),
                    kedaluwarsa = c.getLong(4) * 1000,
                )
            }
        }
    }
    return hasil.sortedBy { it.kedaluwarsa }
}

/** Menghapus folder yang berisi folder kosong saja. Folder yang ternyata berisi file dibiarkan. */
fun hapusFolderKosong(jalur: String): Boolean {
    val akar = File(jalur)
    if (akar.walkTopDown().any { it.isFile }) return false
    akar.walkBottomUp().forEach { it.delete() }
    return !akar.exists()
}

/**
 * Menghapus file atau folder beserta isinya, tanpa rekursi. Tautan simbolik hanya dihapus tautannya, bukan isi yang
 * ditunjuknya. Mengembalikan true bila tidak ada yang tersisa.
 */
fun hapusPohon(f: File): Boolean {
    val akar = f.toPath()
    if (!Files.exists(akar, LinkOption.NOFOLLOW_LINKS)) return true
    Files.walkFileTree(akar, object : SimpleFileVisitor<Path>() {
        override fun visitFile(p: Path, a: BasicFileAttributes) = buang(p)
        override fun visitFileFailed(p: Path, e: IOException) = FileVisitResult.CONTINUE
        override fun postVisitDirectory(p: Path, e: IOException?) = buang(p)
        private fun buang(p: Path): FileVisitResult {
            p.toFile().delete()
            return FileVisitResult.CONTINUE
        }
    })
    return !Files.exists(akar, LinkOption.NOFOLLOW_LINKS)
}
