package id.nusago.storage.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.nusago.storage.Keadaan
import id.nusago.storage.StatusPindai
import id.nusago.storage.hitung.*

@Composable
fun LayarRingkasan(
    k: Keadaan,
    onPindai: () -> Unit,
    onBatal: () -> Unit,
    onIzinAplikasi: () -> Unit,
    onSaran: () -> Unit = {},
    onSampah: () -> Unit = {},
    onCari: () -> Unit = {},
    onKategori: (Kategori) -> Unit = {},
    onKeamanan: () -> Unit = {},
    onRam: () -> Unit = {},
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        val memori = k.memori
        val hasil = k.hasil
        Surface(
            onClick = onCari,
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                Text("Cari file dan folder", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (memori != null) {
            Kartu {
                Text("Penyimpanan internal", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${formatUkuran(memori.terpakai)} terpakai dari ${formatUkuran(memori.total)}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Sisa ${formatUkuran(memori.bebas)} (${formatPersen(memori.bebas.toDouble() / memori.total)})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                val aplikasi = if (hasil != null) k.aplikasi?.let { totalAplikasi(it, hasil.mediaPerPaket) } else null
                val bagian = if (hasil != null) pembagian(memori.terpakai, hasil.ukuranPerJenis, aplikasi, k.ukuranSampah) else emptyList()
                BarPenyimpanan(bagian, memori.total)
                Spacer(Modifier.height(8.dp))
                when (val s = k.status) {
                    is StatusPindai.Memindai -> Kemajuan(s, onBatal)
                    is StatusPindai.Gagal -> Text("Pemindaian gagal: ${s.pesan}", color = MaterialTheme.colorScheme.error)
                    else -> {}
                }
                bagian.filter { it.ukuran > 0 }.forEach { b ->
                    val catatan = when (b.label) {
                        "Aplikasi" -> "Termasuk data dan cache, tanpa media yang sudah terhitung sebagai file"
                        "Sistem & lainnya" -> "Android, file sementara, dan data yang tidak bisa dibaca aplikasi"
                        "Aplikasi & sistem" -> "Beri izin akses penggunaan untuk memisahkan aplikasi"
                        LABEL_SAMPAH -> "Masih memakan ruang sampai dikosongkan atau lewat $HARI_SAMPAH hari"
                        else -> null
                    }
                    BarisLegenda(warnaKategori(b.warna), b.label, b.ukuran, memori.total, catatan)
                }
                if (hasil != null) {
                    BarisLegenda(
                        warnaBebas(),
                        "Sisa ruang", memori.bebas, memori.total,
                    )
                }
            }
        }

        if (hasil != null) {
            JudulBagian("Kategori")
            KisiKategori(hasil, onKategori)
        }

        if (hasil != null) {
            Kartu {
                Text(
                    "${formatAngka(hasil.jumlahFile.toLong())} file di ${formatAngka(hasil.jumlahFolder.toLong())} folder",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    "Dipindai ${formatWaktu(hasil.selesai)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onPindai, enabled = k.status !is StatusPindai.Memindai) { Text("Pindai ulang") }
            }
        } else if (k.status is StatusPindai.Belum || k.status is StatusPindai.Gagal) {
            Kartu { Button(onClick = onPindai) { Text("Pindai penyimpanan") } }
        }

        if (hasil != null) {
            Kartu {
                Text("Bersihkan", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Lihat file duplikat, APK, status WhatsApp, dan folder kosong. Di mana pun, tekan lama file " +
                        "untuk memilih lalu menghapus, menyalin, atau memindahkannya. Yang dihapus masuk tempat sampah dulu.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onSaran) { Text("Saran bersih") }
                    OutlinedButton(onClick = onSampah) { Text("Sampah · ${formatUkuran(k.ukuranSampah)}") }
                }
            }
        }

        Kartu {
            Text("Pemeriksaan HP", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Lihat aplikasi yang memegang akses dan izin sensitif, serta pemakaian RAM dan aplikasi yang terus " +
                    "berjalan di latar belakang.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onKeamanan) { Text("Keamanan") }
                OutlinedButton(onClick = onRam) { Text("RAM") }
            }
        }

        if (hasil != null && !k.aksesPenggunaan) {
            Kartu {
                Text("Ukuran aplikasi", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Untuk melihat berapa besar setiap aplikasi (termasuk data dan cache), Android meminta izin " +
                        "\"Akses penggunaan\". Aplikasi ini hanya membaca ukurannya, tidak membaca isi atau riwayat pemakaian.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = onIzinAplikasi) { Text("Beri izin akses penggunaan") }
            }
        }

        k.perbandingan?.let { Perubahan(it) }

        if (hasil != null && hasil.tidakTerbaca.isNotEmpty()) {
            Kartu {
                Text("Folder yang tidak bisa dibaca", style = MaterialTheme.typography.titleSmall)
                Text(
                    hasil.tidakTerbaca.take(5).joinToString("\n") + if (hasil.tidakTerbaca.size > 5) "\n…" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Asumsi()
    }
}

@Composable
private fun Kemajuan(s: StatusPindai.Memindai, onBatal: () -> Unit) {
    Column(Modifier.padding(vertical = 8.dp)) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Memindai… ${formatAngka(s.jumlahFile.toLong())} file", style = MaterialTheme.typography.bodyMedium)
                Text(
                    s.folder.ifEmpty { " " },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onBatal) { Text("Batal") }
        }
    }
}

@Composable
private fun Perubahan(p: Perbandingan) {
    Kartu {
        Text("Sejak pemindaian ${formatWaktu(p.sejak)}", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        BarisSelisih("Ruang terpakai", p.terpakai.selisih, tebal = true)
        val jenis = p.jenis.filter { it.selisih != 0L }
        if (jenis.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            jenis.forEach { BarisSelisih(it.label, it.selisih) }
        }
        if (p.folder.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Folder yang paling berubah", style = MaterialTheme.typography.labelLarge)
            p.folder.forEach { BarisSelisih(it.label, it.selisih) }
        }
    }
}

@Composable
private fun BarisSelisih(label: String, selisih: Long, tebal: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        val arah = when {
            selisih > 0 -> "bertambah "
            selisih < 0 -> "berkurang "
            else -> ""
        }
        Text(if (selisih == 0L) "tetap" else arah + formatUkuran(kotlin.math.abs(selisih)), fontWeight = if (tebal) FontWeight.SemiBold else FontWeight.Normal)
    }
}

/** Pintasan kategori 3×2: ikon berwarna jenis file, jumlah, dan ukuran. */
@Composable
private fun KisiKategori(hasil: HasilPindai, onKategori: (Kategori) -> Unit) {
    val unduhan = remember(hasil) { hasil.akar.cari(hasil.akar.jalur.trimEnd('/') + "/Download") }
    Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Kategori.entries.chunked(3).forEach { baris ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                baris.forEach { kat ->
                    val j = kat.jenis
                    val jumlah = if (j != null) hasil.jumlahPerJenis[j] ?: 0 else unduhan?.jumlahFile ?: 0
                    val ukuran = if (j != null) hasil.ukuranPerJenis[j] ?: 0 else unduhan?.ukuran ?: 0
                    val warna = warnaKategori(j?.ordinal ?: Jenis.LAINNYA.ordinal)
                    Surface(
                        onClick = { onKategori(kat) },
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Box(
                                Modifier.size(36.dp).background(warna.copy(alpha = 0.16f), MaterialTheme.shapes.medium),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(if (j != null) ikonJenis(j) else Icons.Outlined.Download, null, tint = warna)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(kat.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${formatAngka(jumlah.toLong())} · ${formatUkuran(ukuran)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Asumsi() {
    Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
        Text("Cara menghitung", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val teks = listOf(
            "Ukuran memakai 1 GB = 1.000.000.000 byte, sama dengan Pengaturan Android.",
            "Jenis file ditentukan dari ekstensi namanya.",
            "Folder Android/data dan Android/obb ditutup Android sejak versi 11, jadi isinya tidak dipindai; ukurannya ikut di data aplikasi pemiliknya.",
            "Media di Android/media (mis. WhatsApp) dihitung sebagai file dan dikurangkan dari data aplikasinya agar tidak terhitung dua kali.",
            "\"File lama\" = tidak diubah lebih dari 1 tahun.",
            "Tempat sampah: foto, video, dan audio masuk tempat sampah Android; file lain dipindah ke folder .StorageAnalyzer. Keduanya dihapus permanen setelah $HARI_SAMPAH hari dan tetap memakan ruang sampai saat itu. Isinya tidak dihitung di jenis file, folder, atau WhatsApp.",
            "Duplikat = isi file sama persis (dibandingkan dengan SHA-256), minimal ${formatUkuran(MIN_DUPLIKAT)}. Yang disarankan disimpan adalah file paling lama.",
            "Semua dihitung di HP. Tidak ada file atau daftar file yang dikirim ke mana pun.",
        )
        teks.forEach {
            Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun LayarIzin(onIzin: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Izinkan akses semua file", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Text(
            "Files perlu akses ke semua file untuk menampilkan, memindahkan, dan menghitung isi penyimpanan. " +
                "Semua dihitung di HP ini; tidak ada file yang diunggah atau dikirim ke mana pun.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Di halaman berikutnya, nyalakan \"Izinkan akses untuk mengelola semua file\", lalu kembali ke aplikasi ini.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onIzin, modifier = Modifier.fillMaxWidth()) { Text("Buka pengaturan izin") }
    }
}
