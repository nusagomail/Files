package id.nusago.storage.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.nusago.storage.hitung.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Satu kotak di treemap: subfolder, atau semua file langsung di folder ini (abu-abu). */
private data class Petak(val label: String, val ukuran: Long, val folder: Folder?)

@Composable
fun LayarFolder(folder: Folder, pemilih: Pemilih, onMasuk: (Folder) -> Unit, onFile: (InfoFile) -> Unit) {
    // File langsung di folder ini dibaca saat folder dibuka (hasil pindai hanya menyimpan ukurannya).
    // Dibaca ulang juga saat ukuran folder berubah (mis. setelah file dihapus).
    val file by produceState<List<InfoFile>?>(null, folder.jalur, folder.ukuran, folder.jumlahFileLangsung) {
        value = withContext(Dispatchers.IO) {
            File(folder.jalur).listFiles()?.filter { it.isFile }
                ?.map { InfoFile(it.absolutePath, it.name, it.length(), it.lastModified(), jenisDari(it.name)) }
                ?.sortedByDescending { it.ukuran }
                ?: emptyList()
        }
    }
    val petak = remember(folder, folder.ukuran, folder.anak.size) {
        val p = folder.anak.filter { it.ukuran > 0 }.map { Petak(it.nama, it.ukuran, it) }.toMutableList()
        if (folder.ukuranFileLangsung > 0) p += Petak("File di sini", folder.ukuranFileLangsung, null)
        p.sortedByDescending { it.ukuran }
    }
    val maks = maxOf(folder.anak.firstOrNull()?.ukuran ?: 0, file?.firstOrNull()?.ukuran ?: 0)

    LazyColumn(Modifier.fillMaxSize()) {
        item { JejakFolder(folder, onMasuk) }
        item {
            Text(
                "${formatUkuran(folder.ukuran)} · ${formatAngka(folder.jumlahFile.toLong())} file",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        if (petak.size > 1) item { Treemap(petak, onMasuk) }
        if (folder.anak.isNotEmpty()) item { JudulBagian("Folder") }
        items(folder.anak, key = { it.jalur }) { sub ->
            BarisUkuran(
                judul = sub.nama,
                ukuran = sub.ukuran,
                maks = maks,
                keterangan = "${formatAngka(sub.jumlahFile.toLong())} file · ${formatPersen(if (folder.ukuran > 0) sub.ukuran.toDouble() / folder.ukuran else 0.0)}",
                onKlik = { onMasuk(sub) },
                awal = { Icon(Icons.Outlined.Folder, null, tint = MaterialTheme.colorScheme.primary) },
            )
        }
        val daftar = file
        if (daftar == null) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp)) }
        } else if (daftar.isNotEmpty()) {
            item { JudulBagian("File di folder ini") }
            items(daftar, key = { it.jalur }) { f ->
                BarisUkuran(
                    judul = f.nama,
                    ukuran = f.ukuran,
                    maks = maks,
                    keterangan = "${f.jenis.label} · ${formatTanggal(f.diubah)}",
                    warna = warnaKategori(f.jenis.ordinal),
                    onKlik = { if (pemilih.aktif) pemilih.alih(f) else onFile(f) },
                    dipilih = pemilih.ada(f),
                    modePilih = pemilih.aktif,
                    onTekanLama = { pemilih.alih(f) },
                    awal = { Icon(Icons.Outlined.Description, null, tint = warnaKategori(f.jenis.ordinal)) },
                )
            }
        }
        if (folder.anak.isEmpty() && daftar?.isEmpty() == true) item { PesanKosong("Folder kosong") }
    }
}

@Composable
private fun JejakFolder(folder: Folder, onMasuk: (Folder) -> Unit) {
    val rantai = folder.rantai()
    val gulir = rememberScrollState()
    LaunchedEffect(folder) { gulir.scrollTo(gulir.maxValue) }
    Row(Modifier.fillMaxWidth().horizontalScroll(gulir).padding(horizontal = 8.dp, vertical = 4.dp)) {
        rantai.forEachIndexed { i, f ->
            if (i > 0) Icon(Icons.Default.ChevronRight, null, Modifier.align(androidx.compose.ui.Alignment.CenterVertically))
            TextButton(onClick = { onMasuk(f) }, enabled = f !== folder) {
                Text(if (i == 0) "Penyimpanan" else f.nama, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Treemap(petak: List<Petak>, onMasuk: (Folder) -> Unit) {
    val ukur = rememberTextMeasurer()
    val warnaFolder = warnaKategori(0)
    val warnaFile = warnaKategori(-1)
    val teks = TextStyle(color = Color.White, fontSize = 12.sp)
    val teksFile = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
    var kotak by remember { mutableStateOf<List<Kotak>>(emptyList()) }

    Canvas(
        Modifier.fillMaxWidth().padding(16.dp).height(220.dp)
            .pointerInput(petak) {
                detectTapGestures { pos ->
                    val i = kotak.indexOfFirst { pos.x >= it.x && pos.x < it.x + it.lebar && pos.y >= it.y && pos.y < it.y + it.tinggi }
                    petak.getOrNull(i)?.folder?.let(onMasuk)
                }
            },
    ) {
        val susunan = susunTreemap(petak.map { it.ukuran }, size.width, size.height)
        kotak = susunan
        val celah = 2.dp.toPx()
        val pad = 6.dp.toPx()
        susunan.forEachIndexed { i, k ->
            val w = k.lebar - celah
            val h = k.tinggi - celah
            if (w <= 0 || h <= 0) return@forEachIndexed
            val p = petak[i]
            drawRoundRect(
                if (p.folder != null) warnaFolder else warnaFile,
                topLeft = Offset(k.x, k.y),
                size = Size(w, h),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
            // Label hanya bila kotak cukup besar untuk dibaca.
            if (w > 56.dp.toPx() && h > 36.dp.toPx()) {
                val gaya = if (p.folder != null) teks else teksFile
                val batas = Constraints(maxWidth = (w - 2 * pad).toInt().coerceAtLeast(1))
                val nama = ukur.measure(p.label, gaya, overflow = TextOverflow.Ellipsis, softWrap = false, maxLines = 1, constraints = batas)
                val besar = ukur.measure(formatUkuran(p.ukuran), gaya, overflow = TextOverflow.Ellipsis, softWrap = false, maxLines = 1, constraints = batas)
                drawText(nama, topLeft = Offset(k.x + pad, k.y + pad))
                drawText(besar, topLeft = Offset(k.x + pad, k.y + pad + nama.size.height))
            }
        }
    }
}
