package id.nusago.storage.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.nusago.storage.hitung.*

/** RAM terpakai dan aplikasi yang paling lama aktif di latar belakang; tanpa tombol "bersihkan". */
@Composable
fun LayarRam(
    ram: InfoRam?,
    latar: List<PakaiLatar>?,
    aksesPenggunaan: Boolean,
    paketSendiri: String,
    onIzinPenggunaan: () -> Unit,
    onBuka: (String) -> Unit,
) {
    val daftar = remember(latar) { latar?.let { aktifLatar(it, paketSendiri) } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        item {
            Kartu {
                if (ram == null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    Text("RAM", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${formatUkuran(ram.terpakai)} terpakai dari ${formatUkuran(ram.total)}",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        "Tersedia ${formatUkuran(ram.tersedia)} (${formatPersen(ram.tersedia.toDouble() / ram.total)})" +
                            if (ram.rendah) " · RAM sedang hampir habis" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (ram.terpakai.toFloat() / ram.total).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(10.dp),
                        strokeCap = StrokeCap.Round,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "RAM yang terisi itu normal: Android menyimpan aplikasi yang baru dipakai di RAM agar cepat dibuka lagi, " +
                        "dan mengosongkannya sendiri bila perlu. Karena itu tidak ada tombol \"bersihkan RAM\": aplikasi yang " +
                        "ditutup paksa biasanya hidup lagi dan malah memboroskan baterai. Yang bisa Anda atur adalah aplikasi " +
                        "yang terus berjalan di latar belakang.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item { JudulBagian("Aktif di latar belakang ($HARI_LATAR hari terakhir)") }
        when {
            !aksesPenggunaan -> item {
                Kartu {
                    Text(
                        "Untuk melihat aplikasi yang terus berjalan di latar belakang, beri izin akses penggunaan.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onIzinPenggunaan) { Text("Beri izin akses penggunaan") }
                }
            }
            daftar == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp)) }
            daftar.isEmpty() -> item { PesanKosong("Tidak ada aplikasi yang lama berjalan di latar belakang") }
            else -> {
                item {
                    Text(
                        "Berjalan di latar artinya aplikasi tetap bekerja walau tidak dibuka (musik, navigasi, sinkronisasi, " +
                            "notifikasi tetap). Ketuk aplikasi untuk membuka pengaturannya: Paksa berhenti, atau batasi " +
                            "baterainya bila tidak perlu berjalan terus.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
                val maks = daftar.first().latar
                items(daftar, key = { it.paket }) { p ->
                    Column(Modifier.fillMaxWidth().clickable { onBuka(p.paket) }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row {
                            Text(
                                p.nama + if (p.sistem) " (bawaan)" else "",
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(formatDurasi(p.latar), style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            "Dibuka di layar ${formatDurasi(p.tampil)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (p.latar.toFloat() / maks).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            strokeCap = StrokeCap.Round,
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                        )
                    }
                }
            }
        }
    }
}
