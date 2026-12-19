package id.nusago.storage.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import id.nusago.storage.hitung.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Cari file dan folder menurut nama, dari hasil pindai terakhir (tanpa membaca ulang penyimpanan). */
@Composable
fun LayarCari(hasil: HasilPindai, pemilih: Pemilih, onFolder: (String) -> Unit, onFile: (InfoFile, List<InfoFile>) -> Unit) {
    var kueri by rememberSaveable { mutableStateOf("") }
    val fokus = remember { FocusRequester() }
    LaunchedEffect(Unit) { fokus.requestFocus() }
    var saringan by rememberSaringan()
    val hasilCari by produceState<HasilCari?>(HasilCari(emptyList(), 0), kueri, saringan, hasil) {
        if (kueri.isBlank() && !saringan.aktif) {
            value = HasilCari(emptyList(), 0)
            return@produceState
        }
        delay(200)
        value = null
        value = withContext(Dispatchers.Default) { cari(hasil, kueri, saringan, System.currentTimeMillis()) }
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            kueri, { kueri = it },
            placeholder = { Text("Cari nama file atau folder") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            trailingIcon = {
                if (kueri.isNotEmpty()) IconButton(onClick = { kueri = "" }) { Icon(Icons.Outlined.Close, "Hapus teks") }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(fokus),
        )
        BarSaring(saringan, { saringan = it }, pakaiJenis = true)
        val hc = hasilCari
        when {
            hc == null -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
            kueri.isBlank() && !saringan.aktif -> PesanKosong("Ketik sebagian nama, atau pilih jenis, waktu, atau ukuran.")
            hc.daftar.isEmpty() -> PesanKosong("Tidak ditemukan")
            else -> {
                val r = hc.daftar
                val bisaDilihat = remember(r) { r.filter { !it.folder && tampilanDari(it.nama) != Tampilan.LAIN } }
                LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        Text(
                            (if (hc.total > r.size) "${formatAngka(r.size.toLong())} dari ${formatAngka(hc.total.toLong())} hasil"
                            else "${formatAngka(hc.total.toLong())} hasil") +
                                " · ${formatUkuran(r.filter { !it.folder }.sumOf { it.ukuran })}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    items(r, key = { it.jalur }) { f ->
                        BarisItem(
                            f,
                            keterangan = if (f.folder) "Folder · ${formatUkuran(f.ukuran)} · ${folderInduk(f.jalur)}"
                            else "${formatUkuran(f.ukuran)} · ${formatTanggal(f.diubah)} · ${folderInduk(f.jalur)}",
                            pemilih = pemilih,
                            onKlik = { if (f.folder) onFolder(f.jalur) else onFile(f, bisaDilihat) },
                        )
                    }
                }
            }
        }
    }
}
