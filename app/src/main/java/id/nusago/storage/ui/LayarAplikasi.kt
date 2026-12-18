package id.nusago.storage.ui

import android.graphics.Bitmap
import android.graphics.Canvas as KanvasAndroid
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.nusago.storage.hitung.*
import id.nusago.storage.sistem.bukaInfoAplikasi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class UrutAplikasi(val label: String) { TOTAL("Total"), DATA("Data"), CACHE("Cache"), APLIKASI("Aplikasi") }

@Composable
fun LayarAplikasi(
    aksesPenggunaan: Boolean,
    memuat: Boolean,
    aplikasi: List<UkuranAplikasi>?,
    mediaPerPaket: Map<String, Long>,
    onIzin: () -> Unit,
) {
    if (!aksesPenggunaan) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            Text("Izin akses penggunaan", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                "Android hanya memberi ukuran aplikasi lain kepada aplikasi yang punya izin \"Akses penggunaan\". " +
                    "Storage Analyzer hanya membaca ukurannya (aplikasi, data, cache).",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onIzin) { Text("Buka pengaturan izin") }
        }
        return
    }
    if (memuat || aplikasi == null) {
        Box(Modifier.fillMaxSize().padding(32.dp)) { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        return
    }
    var urut by rememberSaveable { mutableStateOf(UrutAplikasi.TOTAL) }
    var sistem by rememberSaveable { mutableStateOf(false) }
    fun nilai(a: UkuranAplikasi) = when (urut) {
        UrutAplikasi.TOTAL -> a.aplikasi + dataTanpaMedia(a, mediaPerPaket)
        UrutAplikasi.DATA -> dataTanpaMedia(a, mediaPerPaket)
        UrutAplikasi.CACHE -> a.cache
        UrutAplikasi.APLIKASI -> a.aplikasi
    }
    val daftar = remember(aplikasi, urut, sistem) {
        aplikasi.filter { sistem || !it.sistem }.sortedByDescending(::nilai)
    }
    val maks = daftar.firstOrNull()?.let(::nilai) ?: 0
    val ctx = LocalContext.current

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                UrutAplikasi.entries.forEach { u -> FilterChip(urut == u, { urut = u }, label = { Text(u.label) }) }
                FilterChip(sistem, { sistem = !sistem }, label = { Text("Aplikasi sistem") })
            }
        }
        item {
            Text(
                "${daftar.size} aplikasi · total ${formatUkuran(daftar.sumOf(::nilai))} · cache ${formatUkuran(daftar.sumOf { it.cache })}. " +
                    "Ketuk aplikasi untuk membuka pengaturannya (hapus cache di sana).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        items(daftar, key = { it.paket }) { a ->
            val data = dataTanpaMedia(a, mediaPerPaket)
            val media = a.data - data
            BarisUkuran(
                judul = a.nama,
                ukuran = nilai(a),
                maks = maks,
                keterangan = "Aplikasi ${formatUkuran(a.aplikasi)} · data ${formatUkuran(data)} · cache ${formatUkuran(a.cache)}" +
                    if (media > 0) " · media ${formatUkuran(media)} di tab File" else "",
                barisKeterangan = 2,
                onKlik = { bukaInfoAplikasi(ctx, a.paket) },
                awal = { IkonAplikasi(a.paket) },
            )
        }
    }
}

@Composable
private fun IkonAplikasi(paket: String) {
    val ctx = LocalContext.current
    val ikon by produceState<ImageBitmap?>(null, paket) {
        value = withContext(Dispatchers.IO) {
            try {
                val d = ctx.packageManager.getApplicationIcon(paket)
                val sisi = 96
                val bmp = Bitmap.createBitmap(sisi, sisi, Bitmap.Config.ARGB_8888)
                d.setBounds(0, 0, sisi, sisi)
                d.draw(KanvasAndroid(bmp))
                bmp.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
    }
    Box(Modifier.size(36.dp)) { ikon?.let { Image(it, null, Modifier.fillMaxSize()) } }
}
