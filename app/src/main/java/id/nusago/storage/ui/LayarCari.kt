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
    val hasilCari by produceState<List<InfoFile>?>(emptyList(), kueri, hasil) {
        if (kueri.isBlank()) {
            value = emptyList()
            return@produceState
        }
        delay(200)
        value = null
        value = withContext(Dispatchers.Default) { cari(hasil, kueri) }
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
        val r = hasilCari
        when {
            r == null -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
            kueri.isBlank() -> PesanKosong("Ketik sebagian nama. Semua kata harus ada di nama.")
            r.isEmpty() -> PesanKosong("Tidak ditemukan")
            else -> {
                val bisaDilihat = remember(r) { r.filter { !it.folder && tampilanDari(it.nama) != Tampilan.LAIN } }
                LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        Text(
                            if (r.size >= 300) "300 hasil pertama" else "${r.size} hasil",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    items(r, key = { it.jalur }) { f ->
                        BarisItem(
                            f,
                            keterangan = if (f.folder) "Folder · ${formatUkuran(f.ukuran)} · ${folderInduk(f.jalur)}"
                            else "${formatUkuran(f.ukuran)} · ${folderInduk(f.jalur)}",
                            pemilih = pemilih,
                            onKlik = { if (f.folder) onFolder(f.jalur) else onFile(f, bisaDilihat) },
                        )
                    }
                }
            }
        }
    }
}
