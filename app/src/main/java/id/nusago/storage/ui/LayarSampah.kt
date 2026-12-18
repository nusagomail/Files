package id.nusago.storage.ui

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.nusago.storage.IsiTempatSampah
import id.nusago.storage.hitung.*

/** Satu baris tempat sampah, dari aplikasi ini atau dari tempat sampah Android. */
private data class BarisSampah(
    val kunci: String,
    val nama: String,
    val folder: String,
    val ukuran: Long,
    val kedaluwarsa: Long,
    val idAplikasi: String?,
    val uri: Uri?,
)

@Composable
fun LayarSampah(
    sampah: IsiTempatSampah?,
    sekarang: Long,
    onPulihkan: (Set<String>, List<Uri>) -> Unit,
    onHapusPermanen: (Set<String>, List<Uri>) -> Unit,
    onKosongkan: () -> Unit,
) {
    if (sampah == null) {
        Box(Modifier.fillMaxSize().padding(32.dp)) { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        return
    }
    val baris = remember(sampah) {
        sampah.aplikasi.map { BarisSampah("a:" + it.id, it.nama, folderInduk(it.asal), it.ukuran, it.kedaluwarsa(), it.id, null) } +
            sampah.media.map { BarisSampah("m:" + it.uri, it.nama, folderInduk(it.folder + "/x"), it.ukuran, it.kedaluwarsa, null, it.uri) }
    }.sortedBy { it.kedaluwarsa }
    var dipilih by remember { mutableStateOf<BarisSampah?>(null) }
    var konfirmasiKosong by remember { mutableStateOf(false) }
    val maks = baris.maxOfOrNull { it.ukuran } ?: 0

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Kartu {
                Text("Tempat sampah", style = MaterialTheme.typography.titleMedium)
                Text(formatUkuran(sampah.ukuran), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "${sampah.jumlah} file. Dihapus permanen otomatis setelah $HARI_SAMPAH hari. Selama itu masih memakan ruang; " +
                        "kosongkan untuk langsung membebaskannya.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (sampah.media.isNotEmpty()) {
                    Text(
                        "Foto, video, dan audio ada di tempat sampah Android: Android akan meminta konfirmasi saat memulihkan atau menghapusnya.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (baris.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            onPulihkan(sampah.aplikasi.mapTo(HashSet()) { it.id }, sampah.media.map { it.uri })
                        }) { Text("Pulihkan semua") }
                        Button(
                            onClick = { konfirmasiKosong = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        ) { Text("Kosongkan") }
                    }
                }
            }
        }
        if (baris.isEmpty()) item { PesanKosong("Tempat sampah kosong") }
        items(baris, key = { it.kunci }) { b ->
            BarisUkuran(
                judul = b.nama,
                ukuran = b.ukuran,
                maks = maks,
                keterangan = "${b.folder} · ${teksSisa(sisaHari(b.kedaluwarsa, sekarang))}",
                warna = warnaKategori(jenisDari(b.nama).ordinal),
                onKlik = { dipilih = b },
            )
        }
    }

    dipilih?.let { b ->
        AlertDialog(
            onDismissRequest = { dipilih = null },
            title = { Text(b.nama, maxLines = 3, overflow = TextOverflow.Ellipsis) },
            text = { Text("${formatUkuran(b.ukuran)} · dari ${b.folder} · ${teksSisa(sisaHari(b.kedaluwarsa, sekarang))}") },
            confirmButton = {
                TextButton(onClick = {
                    dipilih = null
                    onPulihkan(setOfNotNull(b.idAplikasi), listOfNotNull(b.uri))
                }) { Text("Pulihkan") }
            },
            dismissButton = {
                TextButton(onClick = {
                    dipilih = null
                    onHapusPermanen(setOfNotNull(b.idAplikasi), listOfNotNull(b.uri))
                }) { Text("Hapus permanen", color = MaterialTheme.colorScheme.error) }
            },
        )
    }

    if (konfirmasiKosong) {
        AlertDialog(
            onDismissRequest = { konfirmasiKosong = false },
            title = { Text("Kosongkan tempat sampah?") },
            text = { Text("${sampah.jumlah} file (${formatUkuran(sampah.ukuran)}) dihapus permanen dan tidak bisa dipulihkan.") },
            confirmButton = {
                TextButton(onClick = { konfirmasiKosong = false; onKosongkan() }) {
                    Text("Hapus permanen", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { konfirmasiKosong = false }) { Text("Batal") } },
        )
    }
}

private fun teksSisa(hari: Int): String = if (hari <= 0) "dihapus hari ini" else "sisa $hari hari"
