package id.nusago.storage.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.nusago.storage.Papan
import id.nusago.storage.hitung.*
import id.nusago.storage.sistem.bacaIsi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Penjelajah file: isi folder [jalur], folder di atas, bisa diurutkan, dipilih, dan menjadi tujuan tempel. */
@Composable
fun LayarJelajah(
    akar: String,
    jalur: String,
    hasil: HasilPindai?,
    versiBerkas: Int,
    pemilih: Pemilih,
    papan: Papan?,
    sibuk: Boolean,
    onMasuk: (String) -> Unit,
    onFile: (InfoFile, List<InfoFile>) -> Unit,
    onTempel: () -> Unit,
    onBatalPapan: () -> Unit,
    onFolderBaru: (String) -> Unit,
) {
    var urutan by rememberSaveable { mutableStateOf(Urutan.NAMA) }
    var tersembunyi by rememberSaveable { mutableStateOf(false) }
    var dialogFolder by remember { mutableStateOf(false) }
    val isi by produceState<List<ItemJelajah>?>(null, jalur, versiBerkas, tersembunyi, hasil) {
        value = withContext(Dispatchers.IO) {
            bacaIsi(File(jalur), tersembunyi) { p -> hasil?.akar?.cari(p)?.ukuran }
        }
    }
    val urut = remember(isi, urutan) { isi?.let { urutkanIsi(it, urutan) } }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = if (papan != null) 96.dp else 88.dp)) {
            item { Jejak(akar, jalur, onMasuk) }
            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Urutan.entries.forEach { u -> FilterChip(urutan == u, { urutan = u }, label = { Text(u.label) }) }
                    FilterChip(
                        tersembunyi, { tersembunyi = !tersembunyi },
                        label = { Text("Tersembunyi") },
                        leadingIcon = { Icon(if (tersembunyi) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff, null) },
                    )
                }
            }
            val daftar = urut
            when {
                daftar == null && isi == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp)) }
                daftar == null -> item { PesanKosong("Folder ini tidak bisa dibuka") }
                daftar.isEmpty() -> item { PesanKosong("Folder kosong") }
                else -> {
                    item {
                        val folder = daftar.count { it.folder }
                        Text(
                            listOfNotNull(
                                folder.takeIf { it > 0 }?.let { "$it folder" },
                                (daftar.size - folder).takeIf { it > 0 }?.let { "$it file" },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    val bisaDilihat = daftar.filter { !it.folder && tampilanDari(it.nama) != Tampilan.LAIN }.map { it.keInfo() }
                    items(daftar, key = { it.jalur }) { it ->
                        val info = it.keInfo()
                        BarisItem(
                            info,
                            keterangan = if (it.folder) {
                                listOfNotNull(it.jumlahIsi?.let { n -> "$n item" }, it.ukuran?.let(::formatUkuran)).joinToString(" · ")
                            } else {
                                "${formatUkuran(it.ukuran ?: 0)} · ${formatTanggal(it.diubah)}"
                            },
                            pemilih = pemilih,
                            onKlik = { if (it.folder) onMasuk(it.jalur) else onFile(info, bisaDilihat) },
                        )
                    }
                }
            }
        }
        if (papan != null) {
            BarPapan(papan, sibuk, onTempel, onBatalPapan, Modifier.align(Alignment.BottomCenter))
        } else if (!pemilih.aktif) {
            ExtendedFloatingActionButton(
                onClick = { dialogFolder = true },
                icon = { Icon(Icons.Outlined.CreateNewFolder, null) },
                text = { Text("Folder baru") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }
    if (dialogFolder) {
        DialogNama(
            judul = "Folder baru",
            awal = "",
            tombol = "Buat",
            onBatal = { dialogFolder = false },
            onOk = { dialogFolder = false; onFolderBaru(it) },
        )
    }
}

@Composable
private fun BarPapan(papan: Papan, sibuk: Boolean, onTempel: () -> Unit, onBatal: () -> Unit, modifier: Modifier) {
    Surface(modifier.fillMaxWidth(), tonalElevation = 6.dp, shadowElevation = 6.dp) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${if (papan.pindah) "Pindahkan" else "Salin"} ${ringkasFile(papan.file)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("Buka folder tujuan, lalu ketuk Tempel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onBatal) { Text("Batal") }
            Button(onClick = onTempel, enabled = !sibuk) { Text("Tempel") }
        }
    }
}

/** Jejak folder dari akar penyimpanan; setiap bagian bisa diketuk. */
@Composable
private fun Jejak(akar: String, jalur: String, onMasuk: (String) -> Unit) {
    val bagian = remember(akar, jalur) {
        val rel = jalur.removePrefix(akar).trim('/')
        val nama = if (rel.isEmpty()) emptyList() else rel.split('/')
        listOf("Penyimpanan" to akar) + nama.mapIndexed { i, n -> n to akar.trimEnd('/') + "/" + nama.take(i + 1).joinToString("/") }
    }
    val gulir = rememberScrollState()
    LaunchedEffect(jalur) { gulir.scrollTo(gulir.maxValue) }
    Row(Modifier.fillMaxWidth().horizontalScroll(gulir).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        bagian.forEachIndexed { i, (nama, j) ->
            if (i > 0) Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            if (i < bagian.lastIndex) {
                TextButton(onClick = { onMasuk(j) }) { Text(nama, maxLines = 1) }
            } else {
                Text(
                    nama,
                    maxLines = 1,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                )
            }
        }
    }
}

/** Baris file/folder dengan gambar kecil; tekan lama untuk memilih. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BarisItem(f: InfoFile, keterangan: String, pemilih: Pemilih, onKlik: () -> Unit) {
    val dipilih = pemilih.ada(f)
    Row(
        Modifier.fillMaxWidth()
            .combinedClickable(onClick = { if (pemilih.aktif) pemilih.alih(f) else onKlik() }, onLongClick = { pemilih.alih(f) })
            .then(if (dipilih) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (pemilih.aktif) {
            Checkbox(checked = dipilih, onCheckedChange = { pemilih.alih(f) })
            Spacer(Modifier.width(4.dp))
        }
        GambarKecil(f, 44.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(f.nama, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            Text(
                keterangan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun DialogNama(judul: String, awal: String, tombol: String, onBatal: () -> Unit, onOk: (String) -> Unit) {
    // Saat mengganti nama file, bagian sebelum ekstensi langsung terpilih.
    val titik = awal.lastIndexOf('.').takeIf { it > 0 } ?: awal.length
    var teks by remember {
        mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(awal, androidx.compose.ui.text.TextRange(0, titik)))
    }
    val galat = periksaNama(teks.text).takeIf { teks.text.isNotEmpty() }
    val fokus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { fokus.requestFocus() }
    AlertDialog(
        onDismissRequest = onBatal,
        title = { Text(judul) },
        text = {
            OutlinedTextField(
                teks, { teks = it },
                singleLine = true,
                isError = galat != null,
                supportingText = galat?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth().focusRequester(fokus),
            )
        },
        confirmButton = {
            TextButton(onClick = { onOk(teks.text) }, enabled = periksaNama(teks.text) == null && teks.text != awal) { Text(tombol) }
        },
        dismissButton = { TextButton(onClick = onBatal) { Text("Batal") } },
    )
}
