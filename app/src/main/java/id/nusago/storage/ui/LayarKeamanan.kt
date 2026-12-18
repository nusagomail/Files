package id.nusago.storage.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.nusago.storage.hitung.*

/** Pemeriksaan keamanan: aplikasi yang perlu diperhatikan, lalu siapa memegang akses khusus dan izin. */
@Composable
fun LayarKeamanan(
    daftar: List<InfoKeamanan>?,
    sekarang: Long,
    paketSendiri: String,
    aksesPenggunaan: Boolean,
    onIzinPenggunaan: () -> Unit,
    onBuka: (String) -> Unit,
) {
    if (daftar == null) {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(12.dp))
            Text("Memeriksa aplikasi…")
        }
        return
    }
    val temuan = remember(daftar, sekarang) { periksaKeamanan(daftar, sekarang, paketSendiri) }
    val akses = remember(daftar) { pemegangAkses(daftar) }
    val izin = remember(daftar) { pemegangIzin(daftar) }
    var terbuka by rememberSaveable { mutableStateOf<String?>(null) }
    val perhatikan = temuan.count { it.tingkat == Tingkat.PERHATIKAN }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        item {
            Kartu {
                Text(
                    when {
                        temuan.isEmpty() -> "Tidak ada yang perlu diperiksa"
                        perhatikan > 0 -> "$perhatikan aplikasi perlu diperhatikan"
                        else -> "${temuan.size} aplikasi perlu diperiksa"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                if (perhatikan > 0 && temuan.size > perhatikan) {
                    Text("${temuan.size - perhatikan} lainnya perlu diperiksa", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Ini bukan antivirus: aplikasi ini tidak punya internet untuk memperbarui daftar virus. Pemeriksaan " +
                        "virus dilakukan Google Play Protect. Di sini Anda melihat aplikasi mana memegang akses dan izin " +
                        "sensitif. Ketuk aplikasi untuk membuka pengaturannya dan mencabut yang tidak perlu. Aplikasi " +
                        "bawaan HP tidak ikut diperiksa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!aksesPenggunaan) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Beri izin akses penggunaan agar aplikasi yang lama tidak dibuka tetapi masih memegang izin ikut terlihat.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = onIzinPenggunaan, contentPadding = PaddingValues(0.dp)) { Text("Beri izin akses penggunaan") }
                }
            }
        }
        if (temuan.isNotEmpty()) {
            item { JudulBagian("Temuan") }
            items(temuan, key = { "t" + it.aplikasi.paket }) { t -> BarisTemuan(t) { onBuka(t.aplikasi.paket) } }
        }
        item { JudulBagian("Akses khusus") }
        AksesKhusus.entries.forEach { k ->
            val apl = akses[k].orEmpty()
            item(key = "k$k") {
                KepalaKelompok(k.label, k.arti, apl.size, terbuka == "k$k") { terbuka = if (terbuka == "k$k") null else "k$k" }
            }
            if (terbuka == "k$k") items(apl, key = { "k$k" + it.paket }) { a -> BarisAplikasi(a) { onBuka(a.paket) } }
        }
        item { JudulBagian("Izin") }
        Izin.entries.forEach { i ->
            val apl = izin[i].orEmpty()
            item(key = "i$i") {
                KepalaKelompok(i.label, null, apl.size, terbuka == "i$i") { terbuka = if (terbuka == "i$i") null else "i$i" }
            }
            if (terbuka == "i$i") items(apl, key = { "i$i" + it.paket }) { a -> BarisAplikasi(a) { onBuka(a.paket) } }
        }
    }
}

@Composable
private fun BarisTemuan(t: Temuan, onKlik: () -> Unit) {
    val warna = if (t.tingkat == Tingkat.PERHATIKAN) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
    val teksWarna = if (t.tingkat == Tingkat.PERHATIKAN) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
    Column(Modifier.fillMaxWidth().clickable(onClick = onKlik).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                t.aplikasi.nama,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Surface(color = warna, contentColor = teksWarna, shape = MaterialTheme.shapes.small) {
                Text(t.tingkat.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
            }
        }
        t.alasan.forEach {
            Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun KepalaKelompok(judul: String, arti: String?, jumlah: Int, terbuka: Boolean, onKlik: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = jumlah > 0, onClick = onKlik).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(judul, style = MaterialTheme.typography.bodyLarge)
            if (arti != null) {
                Text(arti.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            if (jumlah == 0) "Tidak ada" else "$jumlah aplikasi",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (jumlah > 0) Icon(if (terbuka) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
    }
}

@Composable
private fun BarisAplikasi(a: InfoKeamanan, onKlik: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onKlik).padding(start = 32.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)) {
        Text(a.nama, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            if (dariToko(a.pemasang)) "Dari ${a.namaPemasang ?: "toko aplikasi"}" else "Dari luar toko resmi (${a.namaPemasang ?: "file APK"})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
