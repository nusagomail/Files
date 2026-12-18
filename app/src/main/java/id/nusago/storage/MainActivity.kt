package id.nusago.storage

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import id.nusago.storage.hitung.Tampilan
import id.nusago.storage.hitung.tampilanDari
import id.nusago.storage.hitung.ringkasFile
import id.nusago.storage.hitung.HARI_SAMPAH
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

/** Halaman tambahan yang dibuka dari Ringkasan, menutupi tab. */
private enum class Halaman(val judul: String) { SARAN("Saran bersih"), SAMPAH("Tempat sampah") }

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
    var halaman by rememberSaveable { mutableStateOf<Halaman?>(null) }
    var jalurFolder by rememberSaveable { mutableStateOf<String?>(null) }
    var fileDipilih by remember { mutableStateOf<InfoFile?>(null) }
    var penampil by remember { mutableStateOf<InfoFile?>(null) }
    // Ketuk file: tampilkan di dalam aplikasi bila bisa, selain itu info file.
    val ketukFile: (InfoFile) -> Unit = {
        if (tampilanDari(it.nama) != Tampilan.LAIN) penampil = it else fileDipilih = it
    }
    var pilihan by remember { mutableStateOf<Map<String, InfoFile>>(emptyMap()) }
    var konfirmasi by remember { mutableStateOf<List<InfoFile>?>(null) }
    val hasil = k.hasil
    val folder = hasil?.let { h -> jalurFolder?.let { h.akar.cari(it) } ?: h.akar }

    val pemilih = Pemilih(
        pilihan,
        alih = { f -> pilihan = if (f.jalur in pilihan) pilihan - f.jalur else pilihan + (f.jalur to f) },
        tambah = { daftar -> pilihan = pilihan + daftar.associateBy { it.jalur } },
    )
    // Pilihan dibuang bila pindah tab/halaman atau file sudah tidak ada di hasil pindai.
    LaunchedEffect(tab, halaman) { pilihan = emptyMap() }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(k.pesan) {
        k.pesan?.let { snackbar.showSnackbar(it, withDismissAction = true); vm.pesanDibaca() }
    }
    val peluncur = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        vm.hasilPermintaan(it.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(k.permintaan) {
        k.permintaan?.let { peluncur.launch(IntentSenderRequest.Builder(it.intent.intentSender).build()) }
    }

    BackHandler(enabled = pilihan.isNotEmpty()) { pilihan = emptyMap() }
    BackHandler(enabled = pilihan.isEmpty() && halaman != null) { halaman = null }
    BackHandler(enabled = pilihan.isEmpty() && halaman == null && tab == Tab.FOLDER && folder?.induk != null) {
        jalurFolder = folder?.induk?.jalur
    }
    BackHandler(
        enabled = pilihan.isEmpty() && halaman == null && tab != Tab.RINGKASAN && !(tab == Tab.FOLDER && folder?.induk != null),
    ) { tab = Tab.RINGKASAN }

    Scaffold(
        topBar = {
            if (pilihan.isNotEmpty()) {
                TopAppBar(
                    title = { Text("${pilihan.size} dipilih · ${id.nusago.storage.hitung.formatUkuran(pilihan.values.sumOf { it.ukuran })}") },
                    navigationIcon = { IconButton(onClick = { pilihan = emptyMap() }) { Icon(Icons.Outlined.Close, "Batal pilih") } },
                    actions = {
                        IconButton(onClick = { konfirmasi = pilihan.values.toList() }, enabled = !k.sibuk) {
                            Icon(Icons.Outlined.Delete, "Hapus")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                )
            } else {
                TopAppBar(
                    title = { Text(halaman?.judul ?: if (tab == Tab.RINGKASAN) "Storage Analyzer" else tab.label) },
                    navigationIcon = {
                        if (halaman != null) {
                            IconButton(onClick = { halaman = null }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Kembali") }
                        }
                    },
                    actions = {
                        if (k.aksesFile && halaman == null) {
                            IconButton(onClick = { halaman = Halaman.SAMPAH; vm.muatSampah() }) {
                                Icon(Icons.Outlined.DeleteOutline, "Tempat sampah")
                            }
                        }
                    },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (k.aksesFile && halaman == null) {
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
                halaman == Halaman.SAMPAH -> LayarSampah(
                    k.sampah, System.currentTimeMillis(),
                    onPulihkan = vm::pulihkan,
                    onHapusPermanen = vm::hapusPermanen,
                    onKosongkan = vm::kosongkanSampah,
                )
                halaman == Halaman.SARAN && hasil != null -> LayarSaran(
                    hasil, k.duplikat, pemilih,
                    onCariDuplikat = vm::cariDuplikat,
                    onBatalDuplikat = vm::batalkanDuplikat,
                    onHapusFolder = vm::hapusFolder,
                    onFile = ketukFile,
                )
                tab == Tab.RINGKASAN || halaman == Halaman.SARAN -> LayarRingkasan(
                    k,
                    onPindai = vm::pindaiUlang,
                    onBatal = vm::batalkan,
                    onIzinAplikasi = { bukaPengaturanAksesPenggunaan(ctx) },
                    onSaran = { halaman = Halaman.SARAN },
                    onSampah = { halaman = Halaman.SAMPAH; vm.muatSampah() },
                )
                hasil == null -> MenungguPindai(k)
                tab == Tab.FOLDER -> LayarFolder(folder!!, pemilih, onMasuk = { jalurFolder = it.jalur }, onFile = ketukFile)
                tab == Tab.FILE -> LayarFile(hasil, pemilih, ketukFile)
                tab == Tab.WHATSAPP -> LayarWhatsApp(hasil.whatsapp, pemilih, ketukFile)
                tab == Tab.APLIKASI -> LayarAplikasi(
                    k.aksesPenggunaan, k.membacaAplikasi, k.aplikasi, hasil.mediaPerPaket,
                    onIzin = { bukaPengaturanAksesPenggunaan(ctx) },
                )
            }
            if (k.sibuk) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
    fileDipilih?.let { f -> DialogFile(f, onTutup = { fileDipilih = null }, onHapus = { konfirmasi = listOf(it); fileDipilih = null }) }
    penampil?.let { f ->
        Surface(Modifier.fillMaxSize()) {
            LayarPenampil(f, onTutup = { penampil = null }, onHapus = { konfirmasi = listOf(it) })
        }
    }
    konfirmasi?.let { daftar ->
        AlertDialog(
            onDismissRequest = { konfirmasi = null },
            title = { Text("Pindahkan ${ringkasFile(daftar)} ke tempat sampah?") },
            text = {
                Text(
                    "Bisa dipulihkan selama $HARI_SAMPAH hari dari menu Tempat sampah. " +
                        "Untuk foto, video, dan audio, Android akan meminta konfirmasi sekali lagi.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.hapus(daftar)
                    konfirmasi = null
                    if (penampil != null) penampil = null
                    pilihan = emptyMap()
                }) { Text("Pindahkan") }
            },
            dismissButton = { TextButton(onClick = { konfirmasi = null }) { Text("Batal") } },
        )
    }
}

@Composable
private fun MenungguPindai(k: Keadaan) {
    val s = k.status
    PesanKosong(
        if (s is StatusPindai.Memindai) "Sedang memindai… ${id.nusago.storage.hitung.formatAngka(s.jumlahFile.toLong())} file"
        else "Belum ada hasil pindai. Buka Ringkasan untuk memindai.",
    )
}
