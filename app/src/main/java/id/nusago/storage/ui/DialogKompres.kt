package id.nusago.storage.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.nusago.storage.RingkasanKompres
import id.nusago.storage.hitung.*

/** Hasil kompres: ukuran sebelum dan sesudah, lalu pilihan membuang file asli ke sampah atau menyimpan keduanya. */
@Composable
fun DialogKompres(r: RingkasanKompres, onBuang: () -> Unit, onSimpan: () -> Unit) {
    AlertDialog(
        onDismissRequest = onSimpan,
        title = { Text(r.judul) },
        text = {
            Column {
                Text(
                    "${formatUkuran(r.ukuranAsli)} → ${formatUkuran(r.ukuranHasil)}",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    "Hemat ${formatUkuran(r.ukuranAsli - r.ukuranHasil)} (${persenHemat(r.ukuranAsli, r.ukuranHasil)})",
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Hasil disimpan di sebelah aslinya: " + r.hasil.take(3).joinToString(", ") +
                        (if (r.hasil.size > 3) ", …" else "") + ". File asli masih ada. Putar hasilnya dulu bila ingin " +
                        "memastikan, lalu buang yang asli dari sini atau nanti lewat Hapus.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (r.catatan.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Tidak dikompres:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    r.catatan.take(5).forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    if (r.catatan.size > 5) Text("• dan ${r.catatan.size - 5} lainnya", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { TextButton(onClick = onBuang) { Text("Buang asli ke sampah") } },
        dismissButton = { TextButton(onClick = onSimpan) { Text("Simpan keduanya") } },
    )
}
