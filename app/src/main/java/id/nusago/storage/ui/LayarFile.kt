package id.nusago.storage.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.nusago.storage.hitung.*
import id.nusago.storage.sistem.bukaFile

@Composable
fun LayarFile(hasil: HasilPindai, pemilih: Pemilih, onFile: (InfoFile) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var saring by rememberSaveable { mutableStateOf<Jenis?>(null) }
    val sumber = if (tab == 0) hasil.terbesar else hasil.lama
    val daftar = remember(sumber, saring) { sumber.filter { saring == null || it.jenis == saring } }
    val maks = daftar.firstOrNull()?.ukuran ?: 0

    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text("Terbesar") })
            Tab(tab == 1, { tab = 1 }, text = { Text("Lama (>1 tahun)") })
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(saring == null, { saring = null }, label = { Text("Semua") })
            Jenis.entries.forEach { j ->
                FilterChip(saring == j, { saring = if (saring == j) null else j }, label = { Text(j.label) })
            }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                if (daftar.isNotEmpty() && !pemilih.aktif) {
                    Text(
                        "Tekan lama sebuah file untuk memilih dan menghapusnya.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                val teks = if (tab == 0) "${daftar.size} file terbesar" else "${daftar.size} file terbesar yang tidak diubah lebih dari 1 tahun"
                Text(
                    "$teks · ${formatUkuran(daftar.sumOf { it.ukuran })}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            items(daftar, key = { it.jalur }) { f -> BarisFile(f, maks, onFile, pemilih) }
            if (daftar.isEmpty()) item { PesanKosong("Tidak ada file") }
        }
    }
}

/** Ketuk = lihat detail (atau pilih saat mode pilih), tekan lama = mulai memilih untuk dihapus. */
@Composable
fun BarisFile(f: InfoFile, maks: Long, onFile: (InfoFile) -> Unit, pemilih: Pemilih, keterangan: String? = null) {
    BarisUkuran(
        judul = f.nama,
        ukuran = f.ukuran,
        maks = maks,
        keterangan = keterangan ?: "${folderInduk(f.jalur)} · ${formatTanggal(f.diubah)}",
        warna = warnaKategori(f.jenis.ordinal),
        onKlik = { if (pemilih.aktif) pemilih.alih(f) else onFile(f) },
        dipilih = pemilih.ada(f),
        modePilih = pemilih.aktif,
        onTekanLama = { pemilih.alih(f) },
    )
}

/** Jalur folder induk tanpa awalan /storage/emulated/0. */
fun folderInduk(jalur: String): String {
    val rel = jalur.substringBeforeLast('/').replace(Regex("^/storage/emulated/\\d+/?"), "")
    // Folder media WhatsApp disingkat: "WhatsApp › WhatsApp Images/Sent".
    for (akar in AKAR_WA) {
        val i = (rel + "/").indexOf(akar)
        if (i >= 0) return "WhatsApp › " + (rel + "/").substring(i + akar.length).trimEnd('/')
    }
    return rel.ifEmpty { "Penyimpanan" }
}

@Composable
fun DialogFile(f: InfoFile, onTutup: () -> Unit, onHapus: ((InfoFile) -> Unit)? = null) {
    val ctx = LocalContext.current
    var gagal by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text(f.nama, maxLines = 3, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                InfoBaris("Ukuran", "${formatUkuran(f.ukuran)} (${formatAngka(f.ukuran)} byte)")
                InfoBaris("Jenis", f.jenis.label)
                InfoBaris("Diubah", formatWaktu(f.diubah))
                InfoBaris("Folder", folderInduk(f.jalur))
                if (gagal) Text("Tidak ada aplikasi untuk membuka file ini.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton(onClick = { gagal = !bukaFile(ctx, f.jalur) }) { Text("Buka") } },
        dismissButton = {
            Row {
                if (onHapus != null) {
                    TextButton(onClick = { onHapus(f) }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onTutup) { Text("Tutup") }
            }
        },
    )
}

@Composable
private fun InfoBaris(label: String, nilai: String) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(nilai, style = MaterialTheme.typography.bodyMedium)
    }
}
