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

/**
 * Tempat sampah milik aplikasi untuk file selain media (APK, dokumen, arsip, atau media yang tidak dikenal
 * MediaStore). File dipindah (rename, tanpa menyalin) ke <penyimpanan>/.StorageAnalyzer/sampah/<id>/, dan
 * daftarnya disimpan di <penyimpanan>/.StorageAnalyzer/sampah.json sehingga tetap ada walau aplikasi dipasang ulang.
 */
class SampahAplikasi(private val ctx: Context, akar: File = akarPenyimpanan()) {
    private val folder = File(akar, FOLDER_APLIKASI)
    private val isiFolder = File(folder, "sampah")
    private val indeks = File(folder, "sampah.json")

    @Synchronized
    fun daftar(): List<IsiSampah> = sampahDariTeks(indeks.takeIf { it.exists() }?.readText())
        .filter { File(it.lokasi).exists() }

    @Synchronized
    private fun simpan(daftar: List<IsiSampah>) {
        folder.mkdirs()
        File(folder, ".nomedia").takeIf { !it.exists() }?.createNewFile()
        indeks.writeText(sampahKeTeks(daftar))
    }

    /** Memindahkan file ke sampah. Mengembalikan file yang berhasil dipindah. */
    @Synchronized
    fun pindahkan(file: List<InfoFile>, sekarang: Long = System.currentTimeMillis()): List<InfoFile> {
        if (file.isEmpty()) return emptyList()
        simpan(daftar())
        val baru = mutableListOf<IsiSampah>()
        val berhasil = mutableListOf<InfoFile>()
        file.forEachIndexed { i, f ->
            val id = "$sekarang-$i"
            val tujuan = File(File(isiFolder, id).apply { mkdirs() }, f.nama)
            if (File(f.jalur).renameTo(tujuan)) {
                baru += IsiSampah(id, f.jalur, tujuan.absolutePath, f.ukuran, sekarang)
                berhasil += f
            } else {
                File(isiFolder, id).delete()
            }
        }
        simpan(daftar() + baru)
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
            if (f.delete() || !f.exists()) {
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
