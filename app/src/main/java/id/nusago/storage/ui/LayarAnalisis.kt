package id.nusago.storage.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import id.nusago.storage.hitung.Folder
import id.nusago.storage.hitung.HasilPindai
import id.nusago.storage.hitung.InfoFile

/** Analisis penyimpanan: file terbesar/lama, peta ukuran folder, dan media WhatsApp. */
@Composable
fun LayarAnalisis(hasil: HasilPindai, folder: Folder, pemilih: Pemilih, onMasuk: (Folder) -> Unit, onFile: (InfoFile) -> Unit) {
    var bagian by rememberSaveable { mutableIntStateOf(0) }
    val label = listOf("File besar", "Peta folder", "WhatsApp")
    Column(Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            label.forEachIndexed { i, l ->
                SegmentedButton(
                    selected = bagian == i,
                    onClick = { bagian = i },
                    shape = SegmentedButtonDefaults.itemShape(i, label.size),
                ) { Text(l, maxLines = 1) }
            }
        }
        when (bagian) {
            0 -> LayarFile(hasil, pemilih, onFile)
            1 -> LayarFolder(folder, pemilih, onMasuk, onFile)
            else -> LayarWhatsApp(hasil.whatsapp, pemilih, onFile)
        }
    }
}
