package id.nusago.storage

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.nusago.storage.hitung.*
import id.nusago.storage.sistem.akarPenyimpanan
import id.nusago.storage.sistem.bagikan
import id.nusago.storage.sistem.bukaPengaturanAksesFile
import id.nusago.storage.sistem.bukaPengaturanAksesPenggunaan
import id.nusago.storage.sistem.bukaInfoAplikasi
import id.nusago.storage.ui.*
import java.io.File

private enum class Tab(val label: String, val ikon: ImageVector) {
    BERANDA("Beranda", Icons.Outlined.Home),
    JELAJAH("Jelajah", Icons.Outlined.Folder),
    ANALISIS("Analisis", Icons.Outlined.PieChart),
    APLIKASI("Aplikasi", Icons.Outlined.Apps),
}

/** Halaman yang dibuka di atas tab, dengan tombol kembali. */
private enum class Halaman(val judul: String) {
    SARAN("Saran bersih"), SAMPAH("Tempat sampah"), CARI("Cari"), KATEGORI("Kategori"),
    KEAMANAN("Pemeriksaan keamanan"), RAM("RAM")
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
    val akar = remember { akarPenyimpanan().absolutePath }
    // Pekerjaan panjang tetap jalan di latar dengan notifikasi kemajuan; Android 13+ meminta izin notifikasi dulu.
    // Ditolak pun pekerjaan tetap jalan, hanya notifikasinya tidak terlihat.
    val izinNotifikasi = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val sebelumKerjaPanjang = {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) izinNotifikasi.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    var tab by rememberSaveable { mutableStateOf(Tab.BERANDA) }
    var halaman by rememberSaveable { mutableStateOf<Halaman?>(null) }
    // Kembali dari pengaturan aplikasi lain: izin bisa sudah dicabut, jadi baca ulang.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (halaman == Halaman.KEAMANAN) vm.muatKeamanan()
        if (halaman == Halaman.RAM) vm.muatRam()
        // File bisa sudah dihapus lewat Galeri selama aplikasi ditinggal.
        if (halaman == Halaman.SARAN) vm.periksaKelompok()
    }
    var kategori by rememberSaveable { mutableStateOf(Kategori.FOTO) }
    var jalurJelajah by rememberSaveable { mutableStateOf(akar) }
    var jalurPeta by rememberSaveable { mutableStateOf<String?>(null) }
    var fileDipilih by remember { mutableStateOf<InfoFile?>(null) }
    var penampil by remember { mutableStateOf<Pair<InfoFile, List<InfoFile>?>?>(null) }
    var pilihan by remember { mutableStateOf<Map<String, InfoFile>>(emptyMap()) }
    /** Pilihan dari daftar APK dan status WhatsApp: boleh dibuang semua, tidak perlu menyisakan satu salinan. */
    var bebas by remember { mutableStateOf<Set<String>>(emptySet()) }
    var konfirmasi by remember { mutableStateOf<List<InfoFile>?>(null) }
    var gantiNama by remember { mutableStateOf<InfoFile?>(null) }
    var menuLain by remember { mutableStateOf(false) }
    val hasil = k.hasil
    val peta = hasil?.let { h -> jalurPeta?.let { h.akar.cari(it) } ?: h.akar }

    // Ketuk file: tampilkan di dalam aplikasi bila bisa, selain itu info file.
    val bukaFile: (InfoFile, List<InfoFile>?) -> Unit = { f, daftar ->
        if (tampilanDari(f.nama) != Tampilan.LAIN) penampil = f to daftar else fileDipilih = f
    }
    val ketukFile: (InfoFile) -> Unit = { bukaFile(it, null) }
    val ketukDiDaftar: (InfoFile, List<InfoFile>) -> Unit = { f, d -> bukaFile(f, d) }

    val pemilih = Pemilih(
        pilihan,
        alih = { f ->
            pilihan = if (f.jalur in pilihan) pilihan - f.jalur else pilihan + (f.jalur to f)
            bebas = bebas - f.jalur
        },
        tambah = { daftar ->
            pilihan = pilihan + daftar.associateBy { it.jalur }
            bebas = bebas - daftar.mapTo(HashSet()) { it.jalur }
        },
    )
    val pemilihBebas = Pemilih(
        pilihan,
        alih = { f -> pemilih.alih(f); bebas = bebas + f.jalur },
        tambah = { daftar -> pemilih.tambah(daftar); bebas = bebas + daftar.map { it.jalur } },
    )
    LaunchedEffect(tab, halaman, jalurJelajah) { pilihan = emptyMap() }
    // Daftar salinan diganti (cari ulang atau pindai ulang): yang tadi dipilih tidak tampil lagi, jadi pilihannya dilepas.
    LaunchedEffect(k.duplikat is StatusDuplikat.Selesai, k.mirip is StatusDuplikat.Selesai) {
        if (halaman == Halaman.SARAN) pilihan = emptyMap()
    }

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

    val dalamJelajah = halaman == null && tab == Tab.JELAJAH && jalurJelajah != akar
    val dalamPeta = halaman == null && tab == Tab.ANALISIS && peta?.induk != null
    BackHandler(enabled = pilihan.isNotEmpty()) { pilihan = emptyMap() }
    BackHandler(enabled = pilihan.isEmpty() && halaman != null) { halaman = null }
    BackHandler(enabled = pilihan.isEmpty() && dalamJelajah) {
        jalurJelajah = File(jalurJelajah).parent?.takeIf { it.startsWith(akar) } ?: akar
    }
    BackHandler(enabled = pilihan.isEmpty() && dalamPeta) { jalurPeta = peta?.induk?.jalur }
    BackHandler(enabled = pilihan.isEmpty() && halaman == null && !dalamJelajah && !dalamPeta && tab != Tab.BERANDA) {
        tab = Tab.BERANDA
    }

    fun keJelajah(jalur: String) {
        jalurJelajah = jalur
        halaman = null
        tab = Tab.JELAJAH
    }

    Scaffold(
        topBar = {
            Column {
                if (pilihan.isNotEmpty()) {
                    val daftar = pilihan.values.toList()
                    TopAppBar(
                        title = { Text("${daftar.size} · ${formatUkuran(daftar.sumOf { it.ukuran })}") },
                        navigationIcon = { IconButton(onClick = { pilihan = emptyMap() }) { Icon(Icons.Outlined.Close, "Batal pilih") } },
                        actions = {
                            IconButton(onClick = { vm.kePapan(daftar, false); pilihan = emptyMap(); keJelajah(jalurJelajah) }) {
                                Icon(Icons.Outlined.ContentCopy, "Salin")
                            }
                            IconButton(onClick = { vm.kePapan(daftar, true); pilihan = emptyMap(); keJelajah(jalurJelajah) }) {
                                Icon(Icons.AutoMirrored.Outlined.DriveFileMove, "Pindahkan")
                            }
                            IconButton(onClick = { konfirmasi = daftar }, enabled = !k.sibuk) { Icon(Icons.Outlined.Delete, "Hapus") }
                            Box {
                                IconButton(onClick = { menuLain = true }) { Icon(Icons.Outlined.MoreVert, "Lainnya") }
                                DropdownMenu(menuLain, { menuLain = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Ganti nama") },
                                        leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                        enabled = daftar.size == 1,
                                        onClick = { menuLain = false; gantiNama = daftar.single() },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Kompres video") },
                                        leadingIcon = { Icon(Icons.Outlined.Compress, null) },
                                        enabled = !k.sibuk && daftar.all { !it.folder && it.jenis == Jenis.VIDEO },
                                        onClick = { menuLain = false; sebelumKerjaPanjang(); vm.kompresVideo(daftar); pilihan = emptyMap() },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Bagikan") },
                                        leadingIcon = { Icon(Icons.Outlined.Share, null) },
                                        enabled = daftar.none { it.folder },
                                        onClick = { menuLain = false; bagikan(ctx, daftar.map { File(it.jalur) }) },
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    )
                } else {
                    TopAppBar(
                        title = {
                            Text(
                                when {
                                    halaman == Halaman.KATEGORI -> kategori.label
                                    halaman != null -> halaman!!.judul
                                    tab == Tab.BERANDA -> "Files"
                                    tab == Tab.JELAJAH -> if (jalurJelajah == akar) "Penyimpanan" else File(jalurJelajah).name
                                    else -> tab.label
                                },
                                maxLines = 1,
                            )
                        },
                        navigationIcon = {
                            if (halaman != null) {
                                IconButton(onClick = { halaman = null }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Kembali") }
                            }
                        },
                        actions = {
                            if (k.aksesFile && halaman != Halaman.CARI) {
                                IconButton(onClick = { halaman = Halaman.CARI }) { Icon(Icons.Outlined.Search, "Cari") }
                            }
                            if (k.aksesFile && halaman != Halaman.SAMPAH) {
                                IconButton(onClick = { halaman = Halaman.SAMPAH; vm.muatSampah() }) {
                                    Icon(Icons.Outlined.DeleteOutline, "Tempat sampah")
                                }
                            }
                        },
                    )
                }
                k.proses?.let { p ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(p, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            if (k.bisaBatal) TextButton(onClick = vm::batalProses) { Text("Batal") }
                        }
                        LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (k.aksesFile && halaman == null) {
                NavigationBar {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = {
                                if (tab == t && t == Tab.JELAJAH) jalurJelajah = akar
                                if (tab == t && t == Tab.ANALISIS) jalurPeta = null
                                tab = t
                            },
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
                halaman == Halaman.KEAMANAN -> LayarKeamanan(
                    k.keamanan, System.currentTimeMillis(), ctx.packageName, k.aksesPenggunaan,
                    onIzinPenggunaan = { bukaPengaturanAksesPenggunaan(ctx) },
                    onBuka = { bukaInfoAplikasi(ctx, it) },
                )
                halaman == Halaman.RAM -> LayarRam(
                    k.ram, k.latar, k.aksesPenggunaan, ctx.packageName,
                    onIzinPenggunaan = { bukaPengaturanAksesPenggunaan(ctx) },
                    onBuka = { bukaInfoAplikasi(ctx, it) },
                )
                halaman != null && hasil == null -> MenungguPindai(k)
                halaman == Halaman.SARAN -> LayarSaran(
                    hasil!!, k.duplikat, pemilih,
                    onCariDuplikat = { sebelumKerjaPanjang(); vm.cariDuplikat() },
                    onBatalDuplikat = vm::batalkanDuplikat,
                    mirip = k.mirip,
                    onCariMirip = { sebelumKerjaPanjang(); vm.cariMirip() },
                    onBatalMirip = vm::batalkanMirip,
                    onHapusFolder = vm::hapusFolder,
                    onFile = ketukFile,
                    pemilihBebas = pemilihBebas,
                )
                halaman == Halaman.CARI -> LayarCari(hasil!!, pemilih, onFolder = ::keJelajah, onFile = ketukDiDaftar)
                halaman == Halaman.KATEGORI -> LayarKategori(hasil!!, kategori, pemilih, ketukDiDaftar)
                tab == Tab.BERANDA -> LayarRingkasan(
                    k,
                    onPindai = { vm.pindaiUlang() },
                    onBatal = vm::batalkan,
                    onIzinAplikasi = { bukaPengaturanAksesPenggunaan(ctx) },
                    onSaran = { halaman = Halaman.SARAN; vm.periksaKelompok() },
                    onSampah = { halaman = Halaman.SAMPAH; vm.muatSampah() },
                    onCari = { halaman = Halaman.CARI },
                    onKategori = { kategori = it; halaman = Halaman.KATEGORI },
                    onKeamanan = { halaman = Halaman.KEAMANAN; vm.muatKeamanan() },
                    onRam = { halaman = Halaman.RAM; vm.muatRam() },
                )
                tab == Tab.JELAJAH -> LayarJelajah(
                    akar, jalurJelajah, hasil, k.versiBerkas, pemilih, k.papan, k.sibuk,
                    onMasuk = { jalurJelajah = it },
                    onFile = ketukDiDaftar,
                    onTempel = { vm.tempel(jalurJelajah) },
                    onBatalPapan = vm::batalPapan,
                    onFolderBaru = { vm.buatFolder(jalurJelajah, it) },
                )
                hasil == null -> MenungguPindai(k)
                tab == Tab.ANALISIS -> LayarAnalisis(hasil, peta!!, pemilih, onMasuk = { jalurPeta = it.jalur }, onFile = ketukFile)
                tab == Tab.APLIKASI -> LayarAplikasi(
                    k.aksesPenggunaan, k.membacaAplikasi, k.aplikasi, hasil.mediaPerPaket,
                    onIzin = { bukaPengaturanAksesPenggunaan(ctx) },
                )
            }
        }
    }
    fileDipilih?.let { f -> DialogFile(f, onTutup = { fileDipilih = null }, onHapus = { konfirmasi = listOf(it); fileDipilih = null }) }
    penampil?.let { (f, daftar) ->
        Surface(Modifier.fillMaxSize()) {
            LayarPenampil(f, onTutup = { penampil = null }, onHapus = { konfirmasi = listOf(it) }, daftar = daftar)
        }
    }
    gantiNama?.let { f ->
        DialogNama(
            judul = "Ganti nama",
            awal = f.nama,
            tombol = "Simpan",
            onBatal = { gantiNama = null },
            onOk = { vm.gantiNama(f, it); gantiNama = null; pilihan = emptyMap() },
        )
    }
    k.ringkasanKompres?.let { r -> DialogKompres(r, onBuang = { vm.selesaiKompres(true) }, onSimpan = { vm.selesaiKompres(false) }) }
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
                    val lepas = bebas
                    val dariSaran = halaman == Halaman.SARAN
                    vm.hapus(daftar, dijaga = { dariSaran && it.jalur !in lepas })
                    konfirmasi = null
                    pilihan = emptyMap()
                    penampil = null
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
        if (s is StatusPindai.Memindai) "Sedang memindai… ${formatAngka(s.jumlahFile.toLong())} file"
        else "Belum ada hasil pindai. Buka Beranda untuk memindai.",
    )
}
