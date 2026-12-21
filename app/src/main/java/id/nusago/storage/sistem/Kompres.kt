package id.nusago.storage.sistem

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EncoderUtil
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import id.nusago.storage.hitung.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File

/** Hasil kompres satu video. [hasil] null bila tidak disimpan; [alasan] menjelaskan kenapa. */
data class KompresVideo(val asli: File, val hasil: File?, val alasan: String? = null)

@OptIn(UnstableApi::class)
fun bisaH265(): Boolean = EncoderUtil.getSupportedEncoders(MimeTypes.VIDEO_H265).isNotEmpty()

private data class InfoVideo(val lebar: Int, val tinggi: Int, val fps: Float, val bitrate: Long, val durasi: Long)

private fun bacaInfoVideo(f: File): InfoVideo? {
    val r = MediaMetadataRetriever()
    return try {
        r.setDataSource(f.absolutePath)
        fun angka(k: Int) = r.extractMetadata(k)?.toDoubleOrNull()
        val durasi = angka(MediaMetadataRetriever.METADATA_KEY_DURATION) ?: 0.0
        val frame = angka(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT) ?: 0.0
        val fps = angka(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloat()
            ?: if (durasi > 0 && frame > 0) (frame * 1000 / durasi).toFloat() else 0f
        val bitrate = angka(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLong()
            ?: if (durasi > 0) (f.length() * 8 * 1000 / durasi).toLong() else 0L
        InfoVideo(
            angka(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt() ?: 0,
            angka(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt() ?: 0,
            fps,
            bitrate,
            durasi.toLong(),
        )
    } catch (e: Exception) {
        null
    } finally {
        r.release()
    }
}

/**
 * Mengompres satu video ke H.265 dengan resolusi tetap; suara disalin apa adanya. Hasil disimpan di sebelah aslinya
 * ("<nama> (kecil).mp4", tanggal ubah ikut aslinya); file asli tidak disentuh. Hasil yang tidak cukup kecil dibuang.
 */
@OptIn(UnstableApi::class)
suspend fun kompresVideo(ctx: Context, asli: File, kemajuan: (Int) -> Unit): KompresVideo {
    val info = withContext(Dispatchers.IO) { bacaInfoVideo(asli) }
        ?: return KompresVideo(asli, null, "tidak bisa dibaca")
    val bitrate = bitrateTujuan(info.lebar, info.tinggi, info.fps, info.bitrate)
        ?: return KompresVideo(asli, null, "sudah hemat, tidak bisa lebih kecil tanpa turun kualitas")
    val tujuan = File(jalurTujuan(asli.parent!!, namaKecil(asli.name)) { File(it).exists() })
    try {
        withContext(Dispatchers.Main) { jalankanTransformer(ctx, asli, tujuan, bitrate, kemajuan) }
    } catch (e: Throwable) {
        // Dibatalkan atau gagal: jangan tinggalkan file setengah jadi.
        tujuan.delete()
        throw e
    }
    if (!layakDisimpan(asli.length(), tujuan.length())) {
        tujuan.delete()
        return KompresVideo(asli, null, "hasilnya tidak lebih kecil")
    }
    // File asli nanti ditawarkan untuk dibuang, jadi hasil yang terpotong tidak boleh lolos.
    val hasil = withContext(Dispatchers.IO) { bacaInfoVideo(tujuan) }
    if (!durasiUtuh(info.durasi, hasil?.durasi ?: 0)) {
        tujuan.delete()
        return KompresVideo(asli, null, "hasilnya tidak utuh")
    }
    tujuan.setLastModified(asli.lastModified())
    pindaiMedia(ctx, listOf(tujuan.absolutePath))
    return KompresVideo(asli, tujuan)
}

@OptIn(UnstableApi::class)
private suspend fun jalankanTransformer(ctx: Context, asli: File, tujuan: File, bitrate: Long, kemajuan: (Int) -> Unit) =
    coroutineScope {
        val selesai = CompletableDeferred<Unit>()
        val encoder = DefaultEncoderFactory.Builder(ctx)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(bitrate.toInt()).build())
            .build()
        val t = Transformer.Builder(ctx)
            .setVideoMimeType(MimeTypes.VIDEO_H265)
            .setEncoderFactory(encoder)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    selesai.complete(Unit)
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    selesai.completeExceptionally(GagalOperasi("Video ${asli.name} gagal dikompres"))
                }
            })
            .build()
        t.start(EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(asli))).build(), tujuan.absolutePath)
        val pantau = launch {
            val p = ProgressHolder()
            while (true) {
                if (t.getProgress(p) == Transformer.PROGRESS_STATE_AVAILABLE) kemajuan(p.progress)
                delay(500)
            }
        }
        try {
            selesai.await()
        } catch (e: CancellationException) {
            t.cancel()
            throw e
        } finally {
            pantau.cancel()
        }
    }

