package id.nusago.storage.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import id.nusago.storage.hitung.*

/** Saringan yang bertahan saat layar diputar atau kembali dari halaman lain. */
@Composable
fun rememberSaringan(awal: Saringan = Saringan()): MutableState<Saringan> =
    rememberSaveable(
        saver = listSaver(
            save = { listOf(it.value.urutan.ordinal, it.value.waktu.ordinal, it.value.ukuran.ordinal, it.value.jenis?.ordinal ?: -1) },
            restore = {
                mutableStateOf(
                    Saringan(
                        Urutan.entries[it[0]], Waktu.entries[it[1]], SaringUkuran.entries[it[2]],
                        it[3].takeIf { j -> j >= 0 }?.let { j -> Jenis.entries[j] },
                    ),
                )
            },
        ),
    ) { mutableStateOf(awal) }

/**
 * Baris pilihan urutan dan saringan (waktu, ukuran, jenis) berupa tombol yang membuka menu.
 * [awal] dipakai untuk tombol "Hapus saringan" dan menandai pilihan yang berbeda dari bawaan.
 */
@Composable
fun BarSaring(
    s: Saringan,
    onUbah: (Saringan) -> Unit,
    awal: Saringan = Saringan(),
    pakaiJenis: Boolean = false,
    pakaiSaring: Boolean = true,
    tambahan: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ChipMenu("Urut: ${s.urutan.label}", s.urutan != awal.urutan, Urutan.entries, s.urutan, { it.label }) { onUbah(s.copy(urutan = it)) }
        if (pakaiJenis) {
            val opsi = listOf<Jenis?>(null) + Jenis.entries
            ChipMenu(s.jenis?.label ?: "Semua jenis", s.jenis != awal.jenis, opsi, s.jenis, { it?.label ?: "Semua jenis" }) {
                onUbah(s.copy(jenis = it))
            }
        }
        if (pakaiSaring) {
            ChipMenu(s.waktu.label, s.waktu != awal.waktu, Waktu.entries, s.waktu, { it.label }) { onUbah(s.copy(waktu = it)) }
            ChipMenu(s.ukuran.label, s.ukuran != awal.ukuran, SaringUkuran.entries, s.ukuran, { it.label }) { onUbah(s.copy(ukuran = it)) }
        }
        tambahan()
        if (s.copy(urutan = awal.urutan) != awal) {
            AssistChip(
                onClick = { onUbah(awal.copy(urutan = s.urutan)) },
                label = { Text("Hapus saringan") },
                leadingIcon = { Icon(Icons.Outlined.Close, null, Modifier.size(18.dp)) },
            )
        }
    }
}

@Composable
private fun <T> ChipMenu(label: String, berbeda: Boolean, opsi: List<T>, terpilih: T, nama: (T) -> String, onPilih: (T) -> Unit) {
    var buka by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = berbeda,
            onClick = { buka = true },
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, null, Modifier.size(18.dp)) },
        )
        DropdownMenu(buka, { buka = false }) {
            opsi.forEach { o ->
                DropdownMenuItem(
                    text = { Text(nama(o)) },
                    leadingIcon = { if (o == terpilih) Icon(Icons.Outlined.Check, null) else Spacer(Modifier.size(24.dp)) },
                    onClick = { buka = false; onPilih(o) },
                )
            }
        }
    }
}
