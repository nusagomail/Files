package id.nusago.storage.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.nusago.storage.StatusDuplikat
import id.nusago.storage.hitung.*

private const val TAMPIL_AWAL = 5
private const val FILE_PER_GRUP = 3

/** Saran bersih: duplikat, APK, status WhatsApp, dan folder kosong. File dipilih lalu dihapus lewat bar atas. */
@Composable
fun LayarSaran(
    hasil: HasilPindai,
    duplikat: StatusDuplikat,
    pemilih: Pemilih,
    onCariDuplikat: () -> Unit,
    onBatalDuplikat: () -> Unit,
    mirip: StatusDuplikat,
    onCariMirip: () -> Unit,
    onBatalMirip: () -> Unit,
    onHapusFolder: (List<Folder>) -> Unit,
    onFile: (InfoFile) -> Unit,
    /** Pemilih untuk APK dan status WhatsApp, yang boleh dibuang semua tanpa menyisakan satu salinan. */
    pemilihBebas: Pemilih = pemilih,
) {
    val kosong = remember(hasil) { folderKosong(hasil.akar) }
    var konfirmasiFolder by remember { mutableStateOf(false) }
    val terbuka = rememberSaveable { mutableStateOf(setOf<String>()) }
    val jenisDup = rememberSaveable { mutableStateOf<Jenis?>(null) }
    val jenisMirip = rememberSaveable { mutableStateOf<Jenis?>(null) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Text(
                "Pilih file yang ingin dibuang, lalu ketuk ikon tempat sampah di atas. File bisa dipulihkan selama $HARI_SAMPAH hari. " +
                    "Salinan yang ternyata tinggal satu-satunya di HP tidak ikut dibuang.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        bagianDuplikat(
            kunci = "dup",
            judul = "File duplikat (isi sama persis)",
            penjelasan = "Membandingkan isi ${formatAngka(hasil.ukuranSama.sumOf { it.size }.toLong())} file yang ukurannya sama persis " +
                "(minimal ${formatUkuran(MIN_DUPLIKAT)}): foto, video, audio, dokumen, dan lainnya. Bisa makan waktu bila filenya besar. " +
                "Tetap jalan saat layar mati, dan yang sudah dibaca diingat, jadi mencari lagi tidak mulai dari nol.",
            tombol = "Cari duplikat",
            bisaMulai = hasil.ukuranSama.isNotEmpty(),
            status = duplikat,
            teksMencari = { "Membaca ${formatUkuran(it.dibaca)}…" },
            teksSimpan = "Yang disimpan: file paling lama di setiap kelompok.",
            labelGrup = "file sama",
            onMulai = onCariDuplikat, onBatal = onBatalDuplikat,
            pemilih = pemilih, onFile = onFile, terbuka = terbuka, jenisDipilih = jenisDup,
        )
        bagianDuplikat(
            kunci = "mirip",
            judul = "Foto & video kembar",
            penjelasan = "Mencari foto dan video yang sama persis di mata walau ukuran filenya berbeda, misalnya yang dikirim ulang lewat " +
                "WhatsApp, diunduh lagi, atau dikompres. Setiap pasangan dibandingkan piksel demi piksel: screenshot, bukti " +
                "transfer, atau logo yang isinya berbeda tidak dianggap kembar. Tetap periksa sebelum membuang. Tetap jalan saat " +
                "layar mati; yang sudah diperiksa diingat, dan file yang rusak dilewati.",
            tombol = "Cari foto & video kembar",
            bisaMulai = true,
            status = mirip,
            teksMencari = { "Memeriksa ${formatAngka(it.dibaca)} dari ${formatAngka(it.total)} foto & video…" },
            teksSimpan = "Yang disimpan: resolusi paling besar, lalu file paling besar (kualitas paling baik).",
            labelGrup = "file kembar",
            onMulai = onCariMirip, onBatal = onBatalMirip,
            pemilih = pemilih, onFile = onFile, terbuka = terbuka, jenisDipilih = jenisMirip,
        )

        bagianFile("apk", "File APK", "Berkas pemasang aplikasi. Setelah aplikasinya terpasang, berkas ini biasanya tidak dibutuhkan lagi.", hasil.apk, pemilihBebas, onFile, terbuka)
        bagianFile(
            "status", "Status WhatsApp tersimpan",
            "Salinan status yang pernah Anda lihat. WhatsApp mengunduhnya lagi bila dibuka.",
            hasil.statusWa, pemilihBebas, onFile, terbuka,
        )

        // Folder kosong
        item {
            Kartu {
                Text("Folder kosong", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                if (kosong.isEmpty()) {
                    Text("Tidak ada folder kosong.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(
                        "${kosong.size} folder tanpa file sama sekali (folder bawaan Android dan folder tersembunyi tidak termasuk). " +
                            "Langsung dihapus, tidak lewat tempat sampah, karena tidak ada isinya.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    val semua = "folder" in terbuka.value
                    (if (semua) kosong else kosong.take(TAMPIL_AWAL)).forEach {
                        Text("• " + it.relatif(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!semua && kosong.size > TAMPIL_AWAL) {
                        TextButton(onClick = { terbuka.value += "folder" }) { Text("Lihat semua (${kosong.size})") }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { konfirmasiFolder = true }) { Text("Hapus ${kosong.size} folder kosong") }
                }
            }
        }
    }

    if (konfirmasiFolder) {
        AlertDialog(
            onDismissRequest = { konfirmasiFolder = false },
            title = { Text("Hapus ${kosong.size} folder kosong?") },
            text = { Text("Folder yang ternyata berisi file tidak akan dihapus.") },
            confirmButton = {
                TextButton(onClick = { konfirmasiFolder = false; onHapusFolder(kosong) }) { Text("Hapus") }
            },
            dismissButton = { TextButton(onClick = { konfirmasiFolder = false }) { Text("Batal") } },
        )
    }
}

private fun LazyListScope.bagianDuplikat(
    kunci: String,
    judul: String,
    penjelasan: String,
    tombol: String,
    bisaMulai: Boolean,
    status: StatusDuplikat,
    teksMencari: (StatusDuplikat.Mencari) -> String,
    teksSimpan: String,
    labelGrup: String,
    onMulai: () -> Unit,
    onBatal: () -> Unit,
    pemilih: Pemilih,
    onFile: (InfoFile) -> Unit,
    terbuka: MutableState<Set<String>>,
    jenisDipilih: MutableState<Jenis?>,
) {
    val semuaKelompok = (status as? StatusDuplikat.Selesai)?.kelompok.orEmpty()
    val adaJenis = semuaKelompok.map { it.simpan.jenis }.distinct().sortedBy { it.ordinal }
    val jenis = jenisDipilih.value?.takeIf { it in adaJenis }
    val kelompok = if (jenis == null) semuaKelompok else semuaKelompok.filter { it.simpan.jenis == jenis }
    item(key = "kartu:$kunci") {
        Kartu {
            Text(judul, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            when (status) {
                StatusDuplikat.Belum -> {
                    Text(penjelasan, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onMulai, enabled = bisaMulai) { Text(tombol) }
                }
                is StatusDuplikat.Mencari -> {
                    LinearProgressIndicator(
                        progress = { if (status.total > 0) (status.dibaca.toFloat() / status.total).coerceIn(0f, 1f) else 0f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(4.dp))
                    Row {
                        Text(teksMencari(status), Modifier.weight(1f).align(Alignment.CenterVertically))
                        TextButton(onClick = onBatal) { Text("Batal") }
                    }
                }
                is StatusDuplikat.Selesai -> {
                    val buang = kelompok.flatMap { it.buang }
                    if (semuaKelompok.isEmpty()) {
                        Text("Tidak ditemukan.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        if (adaJenis.size > 1) {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(jenis == null, { jenisDipilih.value = null }, label = { Text("Semua") })
                                adaJenis.forEach { j ->
                                    FilterChip(jenis == j, { jenisDipilih.value = j }, label = { Text(j.label) })
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(
                            "${kelompok.size} kelompok. Membuang salinannya menghemat ${formatUkuran(buang.sumOf { it.ukuran })}. $teksSimpan",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { pemilih.tambah(buang) }) { Text("Pilih semua salinan") }
                    }
                }
            }
        }
    }
    val semua = kunci in terbuka.value
    items(if (semua) kelompok else kelompok.take(TAMPIL_AWAL), key = { "$kunci:" + it.simpan.jalur }) { d ->
        Column(Modifier.padding(vertical = 4.dp)) {
            Text(
                "${d.file.size} $labelGrup · hemat ${formatUkuran(d.hemat)}",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            val kunciGrup = "grup:$kunci:" + d.simpan.jalur
            val lengkap = kunciGrup in terbuka.value
            (if (lengkap) d.file else d.file.take(FILE_PER_GRUP)).forEach { f ->
                BarisFile(
                    f, d.simpan.ukuran, onFile, pemilih,
                    keterangan = (if (f === d.simpan) "Disimpan · " else "") + folderInduk(f.jalur),
                )
            }
            if (!lengkap && d.file.size > FILE_PER_GRUP) {
                TextButton(onClick = { terbuka.value += kunciGrup }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text("Lihat ${d.file.size - FILE_PER_GRUP} salinan lainnya")
                }
            }
        }
    }
    tombolLihatSemua(kelompok.size, semua) { terbuka.value += kunci }
}

private fun LazyListScope.bagianFile(
    kunci: String,
    judul: String,
    penjelasan: String,
    daftar: List<InfoFile>,
    pemilih: Pemilih,
    onFile: (InfoFile) -> Unit,
    terbuka: MutableState<Set<String>>,
) {
    item(key = "judul:$kunci") {
        Kartu {
            Row {
                Text(judul, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(formatUkuran(daftar.sumOf { it.ukuran }), fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (daftar.isEmpty()) "Tidak ada." else "${daftar.size} file. $penjelasan",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (daftar.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { pemilih.tambah(daftar) }) { Text("Pilih semua") }
            }
        }
    }
    val semua = kunci in terbuka.value
    val maks = daftar.firstOrNull()?.ukuran ?: 0
    items(if (semua) daftar else daftar.take(TAMPIL_AWAL), key = { "$kunci:" + it.jalur }) { f -> BarisFile(f, maks, onFile, pemilih) }
    tombolLihatSemua(daftar.size, semua) { terbuka.value += kunci }
}

private fun LazyListScope.tombolLihatSemua(jumlah: Int, semua: Boolean, onKlik: () -> Unit) {
    if (!semua && jumlah > TAMPIL_AWAL) {
        item { TextButton(onClick = onKlik, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Lihat semua ($jumlah)") } }
    }
}
