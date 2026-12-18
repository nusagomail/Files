package id.nusago.storage.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import id.nusago.storage.hitung.*

/** Semua file satu kategori. Foto dan video tampil sebagai kisi gambar kecil, lainnya sebagai daftar. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LayarKategori(hasil: HasilPindai, kategori: Kategori, pemilih: Pemilih, onFile: (InfoFile, List<InfoFile>) -> Unit) {
    var urutan by rememberSaveable { mutableStateOf(Urutan.TANGGAL) }
    val semua = remember(hasil, kategori) { isiKategori(hasil, kategori) }
    val daftar = remember(semua, urutan) {
        when (urutan) {
            Urutan.TANGGAL -> semua
            Urutan.UKURAN -> semua.sortedByDescending { it.ukuran }
            Urutan.NAMA -> semua.sortedWith { a, b -> bandingNama(a.nama, b.nama) }
        }
    }
    val bisaDilihat = remember(daftar) { daftar.filter { tampilanDari(it.nama) != Tampilan.LAIN } }
    val kisi = kategori == Kategori.FOTO || kategori == Kategori.VIDEO

    val kepala: @Composable () -> Unit = {
        Column {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Urutan.entries.forEach { u -> FilterChip(urutan == u, { urutan = u }, label = { Text(u.label) }) }
            }
            Text(
                "${formatAngka(daftar.size.toLong())} file · ${formatUkuran(daftar.sumOf { it.ukuran })}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }
    if (daftar.isEmpty()) {
        Column { kepala(); PesanKosong("Belum ada file ${kategori.label.lowercase()}") }
        return
    }
    if (kisi) {
        LazyVerticalGrid(
            GridCells.Adaptive(112.dp),
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 4.dp, end = 4.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { kepala() }
            items(daftar, key = { it.jalur }) { f ->
                val dipilih = pemilih.ada(f)
                BoxWithConstraints(
                    Modifier.aspectRatio(1f).combinedClickable(
                        onClick = { if (pemilih.aktif) pemilih.alih(f) else onFile(f, bisaDilihat) },
                        onLongClick = { pemilih.alih(f) },
                    ),
                ) {
                    GambarKecil(
                        f, maxWidth, isi = true,
                        modifier = if (dipilih) Modifier.border(3.dp, MaterialTheme.colorScheme.primary) else Modifier,
                    )
                    if (dipilih) {
                        Icon(
                            Icons.Filled.CheckCircle, "Dipilih",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                        )
                    }
                    if (kategori == Kategori.VIDEO) {
                        Text(
                            formatUkuran(f.ukuran),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.align(Alignment.BottomStart).padding(4.dp),
                        )
                    }
                }
            }
        }
    } else {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            item { kepala() }
            items(daftar, key = { it.jalur }) { f ->
                BarisItem(
                    f,
                    keterangan = "${formatUkuran(f.ukuran)} · ${formatTanggal(f.diubah)} · ${folderInduk(f.jalur)}",
                    pemilih = pemilih,
                    onKlik = { onFile(f, bisaDilihat) },
                )
            }
        }
    }
}
