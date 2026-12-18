package id.nusago.storage.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.nusago.storage.hitung.*

@Composable
fun LayarWhatsApp(wa: RingkasanWa, pemilih: Pemilih, onFile: (InfoFile) -> Unit) {
    if (wa.total == 0L) {
        PesanKosong("Tidak ada folder media WhatsApp di HP ini.")
        return
    }
    val kategori = KategoriWa.entries.filter { (wa.ukuran[it] ?: 0) > 0 }.sortedByDescending { wa.ukuran[it] }
    val maksKategori = kategori.maxOf { wa.ukuran[it] ?: 0 }
    val maksFile = wa.terbesar.firstOrNull()?.ukuran ?: 0
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Kartu {
                Text("Media WhatsApp", style = MaterialTheme.typography.titleMedium)
                Text(formatUkuran(wa.total), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                val terkirim = wa.terkirim.values.sum()
                if (terkirim > 0) {
                    Text(
                        "${formatUkuran(terkirim)} di antaranya file yang Anda kirim (folder Sent)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "Hanya folder Media. Database chat dan cadangan WhatsApp tersimpan di data aplikasinya (lihat tab Aplikasi).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item { JudulBagian("Per kategori") }
        items(kategori) { k ->
            val terkirim = wa.terkirim[k] ?: 0
            BarisUkuran(
                judul = k.label,
                ukuran = wa.ukuran[k] ?: 0,
                maks = maksKategori,
                keterangan = formatAngka((wa.jumlah[k] ?: 0).toLong()) + " file" +
                    if (terkirim > 0) " · terkirim ${formatUkuran(terkirim)}" else "",
            )
        }
        item { JudulBagian("File WhatsApp terbesar") }
        items(wa.terbesar, key = { it.jalur }) { f -> BarisFile(f, maksFile, onFile, pemilih) }
    }
}
