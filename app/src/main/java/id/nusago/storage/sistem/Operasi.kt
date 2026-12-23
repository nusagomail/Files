package id.nusago.storage.sistem

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import id.nusago.storage.hitung.*
import java.io.File
import java.io.IOException
import java.nio.file.Files

/** Isi satu folder untuk penjelajah. Null bila folder tidak bisa dibaca. */
fun bacaIsi(folder: File, tersembunyi: Boolean, ukuranFolder: (String) -> Long?): List<ItemJelajah>? {
    val isi = folder.listFiles() ?: return null
    return isi.asSequence()
        .filter { tersembunyi || !it.name.startsWith(".") }
        .filter { !Files.isSymbolicLink(it.toPath()) }
        .map { f ->
            if (f.isDirectory) {
                ItemJelajah(
                    f.absolutePath, f.name, true, ukuranFolder(f.absolutePath), f.lastModified(),
                    jumlahIsi = f.list()?.count { tersembunyi || !it.startsWith(".") },
                )
            } else {
                ItemJelajah(f.absolutePath, f.name, false, f.length(), f.lastModified())
            }
        }
        .toList()
}

class GagalOperasi(pesan: String) : IOException(pesan)

/**
 * Menyalin atau memindah file/folder. [kemajuan] menerima jumlah byte yang sudah disalin.
 * Memindah di penyimpanan yang sama cukup mengganti nama (cepat, tanpa menyalin).
 */
class Pemindah(
    private val ctx: Context,
    private val kemajuan: (Long) -> Unit = {},
    private val dibatalkan: () -> Boolean = { false },
) {
    private var disalin = 0L
    private val berubah = mutableListOf<String>()

    /** Mengembalikan jalur baru di [tujuan]. */
    fun jalankan(sumber: File, tujuan: File, pindah: Boolean): File {
        when (bolehTempel(sumber.absolutePath, tujuan.absolutePath, pindah)) {
            HasilTempel.KE_DALAM_DIRINYA -> throw GagalOperasi("Folder tidak bisa ditempel ke dalam dirinya sendiri")
            HasilTempel.TEMPAT_SAMA -> return sumber
            HasilTempel.BOLEH -> {}
        }
        if (!sumber.exists()) throw GagalOperasi("${sumber.name} sudah tidak ada")
        val target = File(jalurTujuan(tujuan.absolutePath, sumber.name) { File(it).exists() })
        if (pindah && sumber.renameTo(target)) {
            catat(sumber)
            catat(target)
            return target
        }
        try {
            salin(sumber, target)
        } catch (e: Exception) {
            // Target selalu nama baru, jadi yang dibuang hanya salinan yang belum jadi; sumbernya belum disentuh.
            hapusPohon(target)
            throw e
        }
        if (pindah && !sumber.deleteRecursively()) throw GagalOperasi("${sumber.name} sudah disalin, tetapi aslinya gagal dihapus")
        if (pindah) catat(sumber)
        return target
    }

    private fun salin(sumber: File, target: File) {
        if (sumber.isDirectory) {
            if (!target.mkdirs() && !target.isDirectory) throw GagalOperasi("Folder ${target.name} gagal dibuat")
            // Tanpa galat di sini, saat memindah, folder asli akan dihapus padahal isinya belum tersalin.
            val isi = sumber.listFiles() ?: throw GagalOperasi("Isi folder ${sumber.name} tidak bisa dibaca")
            isi.forEach { if (!Files.isSymbolicLink(it.toPath())) salin(it, File(target, it.name)) }
            return
        }
        val buf = ByteArray(1 shl 20)
        try {
            sumber.inputStream().use { masuk ->
                target.outputStream().use { keluar ->
                    while (true) {
                        if (dibatalkan()) throw GagalOperasi("Dibatalkan")
                        val n = masuk.read(buf)
                        if (n < 0) break
                        keluar.write(buf, 0, n)
                        disalin += n
                        kemajuan(disalin)
                    }
                }
            }
        } catch (e: IOException) {
            target.delete()
            throw if (e is GagalOperasi) e else GagalOperasi("Gagal menyalin ${sumber.name}: ${e.message ?: "galat"}")
        }
        target.setLastModified(sumber.lastModified())
        catat(target)
    }

    private fun catat(f: File) {
        if (berubah.size < 2000) berubah += f.absolutePath
    }

    /** Memberi tahu galeri dan aplikasi lain bahwa file di jalur ini berubah. */
    fun beriTahuMedia() = pindaiMedia(ctx, berubah)
}

fun gantiNama(ctx: Context, f: File, nama: String): File {
    periksaNama(nama)?.let { throw GagalOperasi(it) }
    val baru = File(f.parentFile, nama)
    if (nama != f.name && nama.equals(f.name, ignoreCase = true)) return gantiHuruf(ctx, f, baru)
    if (baru.exists()) throw GagalOperasi("Sudah ada file atau folder bernama $nama")
    if (!f.renameTo(baru)) throw GagalOperasi("Gagal mengganti nama")
    pindaiMedia(ctx, listOf(f.absolutePath, baru.absolutePath))
    return baru
}

/**
 * Mengganti huruf besar/kecil saja (foto.jpg menjadi Foto.jpg). Penyimpanan Android menganggap keduanya nama yang sama,
 * jadi "sudah ada" dilihat dari daftar isi folder dan namanya diganti lewat nama sementara.
 */
private fun gantiHuruf(ctx: Context, f: File, baru: File): File {
    val folder = f.parentFile!!
    if (folder.list().orEmpty().any { it == baru.name }) throw GagalOperasi("Sudah ada file atau folder bernama ${baru.name}")
    val sementara = File(jalurTujuan(folder.absolutePath, "ganti nama ${f.name}") { File(it).exists() })
    if (!f.renameTo(sementara)) throw GagalOperasi("Gagal mengganti nama")
    if (!sementara.renameTo(baru)) {
        sementara.renameTo(f)
        throw GagalOperasi("Gagal mengganti nama")
    }
    pindaiMedia(ctx, listOf(sementara.absolutePath, f.absolutePath, baru.absolutePath))
    return baru
}

fun buatFolder(induk: File, nama: String): File {
    periksaNama(nama)?.let { throw GagalOperasi(it) }
    val baru = File(induk, nama)
    if (baru.exists()) throw GagalOperasi("Sudah ada file atau folder bernama $nama")
    if (!baru.mkdir()) throw GagalOperasi("Folder gagal dibuat")
    return baru
}

fun pindaiMedia(ctx: Context, jalur: List<String>) {
    if (jalur.isNotEmpty()) MediaScannerConnection.scanFile(ctx, jalur.toTypedArray(), null, null)
}

/** Membagikan file ke aplikasi lain (WhatsApp, email, Drive, ...). Folder tidak bisa dibagikan. */
fun bagikan(ctx: Context, file: List<File>): Boolean {
    val uri = ArrayList<Uri>(file.map { FileProvider.getUriForFile(ctx, "${ctx.packageName}.berkas", it) })
    if (uri.isEmpty()) return false
    val mime = file.map { MimeTypeMap.getSingleton().getMimeTypeFromExtension(ekstensi(it.name)) ?: "*/*" }.distinct()
    val jenis = mime.singleOrNull() ?: (mime.map { it.substringBefore('/') }.distinct().singleOrNull()?.let { "$it/*" } ?: "*/*")
    val i = if (uri.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uri[0])
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uri)
    }
    i.type = jenis
    i.clipData = ClipData.newRawUri(null, uri[0]).apply { uri.drop(1).forEach { addItem(ClipData.Item(it)) } }
    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return try {
        ctx.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) {
        false
    }
}
