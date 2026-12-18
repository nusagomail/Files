package id.nusago.storage.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.nusago.storage.hitung.Bagian
import id.nusago.storage.hitung.formatPersen
import id.nusago.storage.hitung.formatUkuran

/** Bar bertumpuk: setiap bagian sebanding ukurannya, celah 2 dp antarbagian, sisa ruang bebas abu-abu muda. */
@Composable
fun BarPenyimpanan(bagian: List<Bagian>, total: Long, modifier: Modifier = Modifier) {
    val warna = bagian.map { warnaKategori(it.warna) }
    val latar = warnaBebas()
    Canvas(modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(6.dp))) {
        drawRect(latar)
        if (total <= 0) return@Canvas
        val celah = 2.dp.toPx()
        var x = 0f
        bagian.forEachIndexed { i, b ->
            if (b.ukuran <= 0) return@forEachIndexed
            val w = size.width * b.ukuran / total
            val lebar = (w - celah).coerceAtLeast(1f)
            drawRect(warna[i], Offset(x, 0f), Size(lebar, size.height))
            x += w
        }
    }
}

/** Warna ruang bebas di bar dan legendanya. */
@Composable
fun warnaBebas(): Color = MaterialTheme.colorScheme.surface

/** Satu baris legenda: titik warna, label, ukuran, persen. */
@Composable
fun BarisLegenda(warna: Color, label: String, ukuran: Long, total: Long, catatan: String? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(12.dp).clip(CircleShape).background(warna)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (catatan != null) Text(catatan, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(formatUkuran(ukuran), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (total > 0) Text(formatPersen(ukuran.toDouble() / total), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
/** Baris daftar dengan bar tipis sebanding ukuran terhadap [maks]. */
@Composable
fun BarisUkuran(
    judul: String,
    ukuran: Long,
    maks: Long,
    keterangan: String? = null,
    warna: Color = MaterialTheme.colorScheme.primary,
    barisKeterangan: Int = 1,
    onKlik: (() -> Unit)? = null,
    /** Null = tidak bisa dipilih; selain itu menampilkan kotak centang saat [modePilih]. */
    dipilih: Boolean? = null,
    modePilih: Boolean = false,
    onTekanLama: (() -> Unit)? = null,
    awal: (@Composable () -> Unit)? = null,
) {
    val trek = MaterialTheme.colorScheme.surfaceVariant
    Row(
        Modifier.fillMaxWidth()
            .then(
                if (onKlik != null || onTekanLama != null) {
                    Modifier.combinedClickable(onClick = { onKlik?.invoke() }, onLongClick = onTekanLama)
                } else {
                    Modifier
                },
            )
            .then(if (dipilih == true) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (modePilih && dipilih != null) {
            Checkbox(checked = dipilih, onCheckedChange = { onKlik?.invoke() })
            Spacer(Modifier.width(4.dp))
        }
        if (awal != null) {
            awal()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(judul, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.width(8.dp))
                Text(formatUkuran(ukuran), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            }
            if (keterangan != null) {
                Text(keterangan, maxLines = barisKeterangan, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(trek, cornerRadius = r)
                if (maks > 0 && ukuran > 0) {
                    val w = (size.width * ukuran / maks).coerceAtLeast(size.height)
                    drawRoundRect(warna, size = Size(w, size.height), cornerRadius = r)
                }
            }
        }
    }
}

@Composable
fun Kartu(modifier: Modifier = Modifier, isi: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column(Modifier.padding(16.dp), content = isi)
    }
}

@Composable
fun JudulBagian(teks: String) {
    Text(
        teks,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
fun PesanKosong(teks: String) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(teks, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** File yang sedang dipilih untuk dihapus, dibagi ke semua layar. */
class Pemilih(
    val dipilih: Map<String, id.nusago.storage.hitung.InfoFile>,
    val alih: (id.nusago.storage.hitung.InfoFile) -> Unit,
    val tambah: (List<id.nusago.storage.hitung.InfoFile>) -> Unit,
) {
    val aktif: Boolean get() = dipilih.isNotEmpty()
    fun ada(f: id.nusago.storage.hitung.InfoFile): Boolean = f.jalur in dipilih

    companion object {
        val KOSONG = Pemilih(emptyMap(), {}, {})
    }
}
