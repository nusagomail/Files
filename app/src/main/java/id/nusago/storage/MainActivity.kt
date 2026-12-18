package id.nusago.storage

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.nusago.storage.hitung.InfoFile
import id.nusago.storage.hitung.cari
import id.nusago.storage.sistem.bukaPengaturanAksesFile
import id.nusago.storage.sistem.bukaPengaturanAksesPenggunaan
import id.nusago.storage.ui.*

private enum class Tab(val label: String, val ikon: ImageVector) {
    RINGKASAN("Ringkasan", Icons.Outlined.PieChart),
    FOLDER("Folder", Icons.Outlined.Folder),
    FILE("File", Icons.Outlined.Description),
    WHATSAPP("WhatsApp", Icons.AutoMirrored.Outlined.Chat),
    APLIKASI("Aplikasi", Icons.Outlined.Apps),
}

class MainActivity : ComponentActivity() {
    private val vm: PenyimpananViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { TemaAplikasi { Aplikasi(vm) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Aplikasi(vm: PenyimpananViewModel) {
    val k by vm.keadaan.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.periksaIzin() }

    var tab by rememberSaveable { mutableStateOf(Tab.RINGKASAN) }
    var jalurFolder by rememberSaveable { mutableStateOf<String?>(null) }
    var fileDipilih by remember { mutableStateOf<InfoFile?>(null) }
    val hasil = k.hasil
    val folder = hasil?.let { h -> jalurFolder?.let { h.akar.cari(it) } ?: h.akar }

    BackHandler(enabled = tab == Tab.FOLDER && folder?.induk != null) { jalurFolder = folder?.induk?.jalur }
    BackHandler(enabled = tab != Tab.RINGKASAN && !(tab == Tab.FOLDER && folder?.induk != null)) { tab = Tab.RINGKASAN }

    Scaffold(
        topBar = { TopAppBar(title = { Text(if (tab == Tab.RINGKASAN) "Storage Analyzer" else tab.label) }) },
        bottomBar = {
            if (k.aksesFile) {
                NavigationBar {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { if (tab == t && t == Tab.FOLDER) jalurFolder = null else tab = t },
                            icon = { Icon(t.ikon, null) },
                            label = { Text(t.label, maxLines = 1) },
                        )
                    }
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when {
                !k.aksesFile -> LayarIzin { bukaPengaturanAksesFile(ctx) }
                tab == Tab.RINGKASAN -> LayarRingkasan(
                    k,
                    onPindai = vm::pindaiUlang,
                    onBatal = vm::batalkan,
                    onIzinAplikasi = { bukaPengaturanAksesPenggunaan(ctx) },
                )
                hasil == null -> MenungguPindai(k)
                tab == Tab.FOLDER -> LayarFolder(folder!!, onMasuk = { jalurFolder = it.jalur }, onFile = { fileDipilih = it })
                tab == Tab.FILE -> LayarFile(hasil) { fileDipilih = it }
                tab == Tab.WHATSAPP -> LayarWhatsApp(hasil.whatsapp) { fileDipilih = it }
                tab == Tab.APLIKASI -> LayarAplikasi(
                    k.aksesPenggunaan, k.membacaAplikasi, k.aplikasi, hasil.mediaPerPaket,
                    onIzin = { bukaPengaturanAksesPenggunaan(ctx) },
                )
            }
        }
    }
    fileDipilih?.let { DialogFile(it) { fileDipilih = null } }
}

@Composable
private fun MenungguPindai(k: Keadaan) {
    val s = k.status
    PesanKosong(
        if (s is StatusPindai.Memindai) "Sedang memindai… ${id.nusago.storage.hitung.formatAngka(s.jumlahFile.toLong())} file"
        else "Belum ada hasil pindai. Buka Ringkasan untuk memindai.",
    )
}
