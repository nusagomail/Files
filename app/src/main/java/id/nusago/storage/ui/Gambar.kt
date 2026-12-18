package id.nusago.storage.ui

import android.graphics.Bitmap
import android.media.ThumbnailUtils
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.nusago.storage.hitung.InfoFile
import id.nusago.storage.hitung.Jenis
import id.nusago.storage.hitung.Tampilan
import id.nusago.storage.hitung.tampilanDari
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Gambar kecil foto dan video yang sudah dibuat, agar tidak dibuat ulang saat menggulir. Maks 1/8 memori aplikasi. */
private val simpananGambar = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8 / 1024).toInt()) {
    override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
}

fun ikonJenis(jenis: Jenis, folder: Boolean = false): ImageVector = when {
    folder -> Icons.Outlined.Folder
    jenis == Jenis.FOTO -> Icons.Outlined.Image
    jenis == Jenis.VIDEO -> Icons.Outlined.Movie
    jenis == Jenis.AUDIO -> Icons.Outlined.MusicNote
    jenis == Jenis.DOKUMEN -> Icons.Outlined.Description
    jenis == Jenis.ARSIP -> Icons.Outlined.Archive
    else -> Icons.AutoMirrored.Outlined.InsertDriveFile
}

/**
 * Gambar kecil file: pratinjau untuk foto dan video, ikon jenis untuk yang lain (juga selama pratinjau dibuat).
 * [kotak] = ukuran sisi di layar.
 */
@Composable
fun GambarKecil(f: InfoFile, kotak: Dp, modifier: Modifier = Modifier, isi: Boolean = false) {
    val t = tampilanDari(f.nama)
    val pratinjau = !f.folder && (t == Tampilan.GAMBAR || t == Tampilan.VIDEO)
    val bmp by produceState(simpananGambar.get(f.jalur + f.diubah), f.jalur, f.diubah) {
        if (pratinjau && value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val ukuran = Size(256, 256)
                    val b = if (t == Tampilan.VIDEO) {
                        ThumbnailUtils.createVideoThumbnail(File(f.jalur), ukuran, null)
                    } else {
                        ThumbnailUtils.createImageThumbnail(File(f.jalur), ukuran, null)
                    }
                    simpananGambar.put(f.jalur + f.diubah, b)
                    b
                }.getOrNull()
            }
        }
    }
    val warna = if (f.folder) MaterialTheme.colorScheme.primary else warnaKategori(f.jenis.ordinal)
    Box(
        modifier.size(kotak).clip(RoundedCornerShape(if (isi) 4.dp else 8.dp)).background(warna.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        val b = bmp
        if (b != null) {
            Image(b.asImageBitmap(), null, Modifier.size(kotak), contentScale = ContentScale.Crop)
            if (t == Tampilan.VIDEO) {
                Icon(Icons.Outlined.PlayCircle, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(kotak / 3))
            }
        } else {
            Icon(ikonJenis(f.jenis, f.folder), null, tint = warna, modifier = Modifier.size(kotak / 2))
        }
    }
}
