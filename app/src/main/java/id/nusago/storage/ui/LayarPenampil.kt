package id.nusago.storage.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import id.nusago.storage.hitung.*
import id.nusago.storage.sistem.bukaFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Sisi terpanjang gambar yang dimuat; cukup tajam untuk diperbesar 2× di layar HP tanpa menghabiskan memori. */
private const val MAKS_GAMBAR = 2560

/**
 * Melihat foto, memutar video dan audio, membaca PDF dan file teks tanpa pindah aplikasi.
 * Geser kiri/kanan untuk file lain yang bisa ditampilkan di folder yang sama (terbaru dulu, seperti galeri).
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayarPenampil(
    awal: InfoFile,
    onTutup: () -> Unit,
    onHapus: (InfoFile) -> Unit,
    /** Daftar file untuk digeser; null = file lain di folder yang sama. */
    daftar: List<InfoFile>? = null,
) {
    val ctx = LocalContext.current
    BackHandler(onBack = onTutup)
    val file by produceState(daftar ?: listOf(awal), awal) {
        if (daftar == null) value = withContext(Dispatchers.IO) { tetangga(awal) }
    }
    val pager = rememberPagerState(pageCount = { file.size })
    // Saat daftar tetangga selesai dimuat, lompat ke file yang tadi diketuk.
    LaunchedEffect(file) {
        val i = file.indexOfFirst { it.jalur == awal.jalur }
        if (i >= 0 && i != pager.currentPage) pager.scrollToPage(i)
    }
    val sekarang = file.getOrNull(pager.currentPage) ?: awal
    var info by remember { mutableStateOf(false) }
    var gagalBuka by remember { mutableStateOf(false) }
    var diperbesar by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(sekarang.nama, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                        Text(
                            formatUkuran(sekarang.ukuran) + if (file.size > 1) " · ${pager.currentPage + 1} dari ${file.size}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onTutup) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Kembali") } },
                actions = {
                    IconButton(onClick = { info = true }) { Icon(Icons.Outlined.Info, "Info file") }
                    IconButton(onClick = { gagalBuka = !bukaFile(ctx, sekarang.jalur) }) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, "Buka dengan aplikasi lain")
                    }
                    IconButton(onClick = { onHapus(sekarang) }) { Icon(Icons.Outlined.Delete, "Hapus") }
                },
            )
        },
    ) { pad ->
        HorizontalPager(
            state = pager,
            modifier = Modifier.padding(pad).fillMaxSize(),
            userScrollEnabled = !diperbesar,
            key = { file[it].jalur },
        ) { i ->
            val f = file[i]
            val aktif = i == pager.currentPage
            Box(Modifier.fillMaxSize()) {
                when (tampilanDari(f.nama)) {
                    Tampilan.GAMBAR -> HalamanGambar(f) { if (aktif) diperbesar = it }
                    Tampilan.VIDEO -> HalamanPemutar(f, aktif, video = true)
                    Tampilan.AUDIO -> HalamanPemutar(f, aktif, video = false)
                    Tampilan.PDF -> HalamanPdf(f) { if (aktif) diperbesar = it }
                    Tampilan.TEKS -> HalamanTeks(f)
                    Tampilan.LAIN -> PesanTampil("File ini tidak bisa ditampilkan di sini.", f)
                }
            }
        }
    }
    LaunchedEffect(pager.currentPage) { diperbesar = false }
    if (info) DialogFile(sekarang, onTutup = { info = false })
    if (gagalBuka) {
        AlertDialog(
            onDismissRequest = { gagalBuka = false },
            text = { Text("Tidak ada aplikasi lain untuk membuka file ini.") },
            confirmButton = { TextButton(onClick = { gagalBuka = false }) { Text("Tutup") } },
        )
    }
}

/** File lain di folder yang sama yang bisa ditampilkan, terbaru dulu. */
private fun tetangga(f: InfoFile): List<InfoFile> {
    val isi = File(f.jalur).parentFile?.listFiles() ?: return listOf(f)
    val hasil = isi.asSequence()
        .filter { it.isFile && !it.name.startsWith(".") && tampilanDari(it.name) != Tampilan.LAIN }
        .map { InfoFile(it.path, it.name, it.length(), it.lastModified(), jenisDari(it.name)) }
        .sortedWith(compareByDescending<InfoFile> { it.diubah }.thenBy { it.nama })
        .toList()
    return if (hasil.any { it.jalur == f.jalur }) hasil else listOf(f)
}

@Composable
private fun PesanTampil(teks: String, f: InfoFile) {
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(teks, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { bukaFile(ctx, f.jalur) }) { Text("Buka dengan aplikasi lain") }
    }
}

@Composable
private fun Memuat() = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

/**
 * Cubit dengan dua jari untuk memperbesar (1–5×) dan menggeser. Satu jari dibiarkan untuk menggulir daftar atau
 * menggeser ke file berikutnya, kecuali gambar sedang diperbesar ([satuJariGeser]). Ketuk dua kali untuk kembali.
 */
private fun Modifier.bisaDiperbesar(
    skala: MutableFloatState,
    geser: MutableState<Offset>,
    ukuran: () -> IntSize,
    satuJariGeser: Boolean,
    onBerubah: (Boolean) -> Unit,
): Modifier = this
    .pointerInput(satuJariGeser) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            do {
                val e = awaitPointerEvent()
                val jari = e.changes.count { it.pressed }
                if (jari >= 2 || (satuJariGeser && skala.floatValue > 1f && jari == 1)) {
                    val s = (skala.floatValue * e.calculateZoom()).coerceIn(1f, 5f)
                    val u = ukuran()
                    val batasX = u.width * (s - 1) / 2
                    val batasY = u.height * (s - 1) / 2
                    val g = geser.value + e.calculatePan()
                    skala.floatValue = s
                    geser.value = Offset(g.x.coerceIn(-batasX, batasX), g.y.coerceIn(-batasY, batasY))
                    onBerubah(s > 1f)
                    e.changes.forEach { it.consume() }
                }
            } while (e.changes.any { it.pressed })
        }
    }
    .pointerInput(Unit) {
        detectTapGestures(onDoubleTap = {
            skala.floatValue = 1f
            geser.value = Offset.Zero
            onBerubah(false)
        })
    }
    .graphicsLayer {
        scaleX = skala.floatValue
        scaleY = skala.floatValue
        translationX = geser.value.x
        translationY = geser.value.y
    }

@Composable
private fun HalamanGambar(f: InfoFile, onDiperbesar: (Boolean) -> Unit) {
    val gambar by produceState<Result<Bitmap>?>(null, f.jalur) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(File(f.jalur))) { d, info, _ ->
                    val k = faktorPerkecil(info.size.width, info.size.height, MAKS_GAMBAR)
                    d.setTargetSampleSize(k)
                    d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }
        }
    }
    val skala = remember { mutableFloatStateOf(1f) }
    val geser = remember { mutableStateOf(Offset.Zero) }
    var ukuran by remember { mutableStateOf(IntSize.Zero) }
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        when (val g = gambar) {
            null -> Memuat()
            else -> g.onSuccess { bmp ->
                Image(
                    bmp.asImageBitmap(), f.nama,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                        .onSizeChanged { ukuran = it }
                        .bisaDiperbesar(skala, geser, { ukuran }, satuJariGeser = true, onDiperbesar),
                )
            }.onFailure { PesanTampilGelap("Gambar ini tidak bisa dibuka di sini.", f) }
        }
    }
}

@Composable
private fun PesanTampilGelap(teks: String, f: InfoFile) {
    Surface(Modifier.fillMaxSize()) { PesanTampil(teks, f) }
}

/** Pemutar video atau audio. Hanya halaman yang tampil yang memutar; berhenti saat aplikasi ditinggal. */
@OptIn(UnstableApi::class)
@Composable
private fun HalamanPemutar(f: InfoFile, aktif: Boolean, video: Boolean) {
    val ctx = LocalContext.current
    var galat by remember { mutableStateOf(false) }
    val pemutar = remember(f.jalur) {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(File(f.jalur))))
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    galat = true
                }
            })
            prepare()
        }
    }
    DisposableEffect(pemutar) { onDispose { pemutar.release() } }
    LaunchedEffect(aktif) { if (aktif) pemutar.play() else pemutar.pause() }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { pemutar.pause() }

    if (galat) {
        PesanTampilGelap("File ini tidak bisa diputar di sini.", f)
        return
    }
    val tampilan: @Composable (Modifier) -> Unit = { m ->
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    player = pemutar
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    if (!video) {
                        controllerShowTimeoutMs = 0
                        controllerHideOnTouch = false
                        useArtwork = false
                    }
                }
            },
            modifier = m,
        )
    }
    if (video) {
        Box(Modifier.fillMaxSize().background(Color.Black)) { tampilan(Modifier.fillMaxSize()) }
    } else {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                Icons.Outlined.MusicNote, null,
                modifier = Modifier.size(96.dp),
                tint = warnaKategori(Jenis.AUDIO.ordinal),
            )
            Spacer(Modifier.height(16.dp))
            Text(f.nama, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(
                folderInduk(f.jalur),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            tampilan(Modifier.fillMaxWidth().height(180.dp).background(Color.Black, MaterialTheme.shapes.medium))
        }
    }
}

/** Halaman PDF digambar satu per satu saat digulir (PdfRenderer bawaan Android). */
@Composable
private fun HalamanPdf(f: InfoFile, onDiperbesar: (Boolean) -> Unit) {
    val kunci = remember { Mutex() }
    val pdf by produceState<Result<PdfRenderer>?>(null, f.jalur) {
        val r = withContext(Dispatchers.IO) {
            runCatching { PdfRenderer(ParcelFileDescriptor.open(File(f.jalur), ParcelFileDescriptor.MODE_READ_ONLY)) }
        }
        value = r
        awaitDispose {
            // Ditutup setelah halaman yang sedang digambar selesai (PdfRenderer menolak ditutup saat halaman terbuka).
            r.getOrNull()?.let { renderer ->
                @Suppress("OPT_IN_USAGE")
                kotlinx.coroutines.GlobalScope.launch(Dispatchers.IO) { kunci.withLock { runCatching { renderer.close() } } }
            }
        }
    }
    val skala = remember { mutableFloatStateOf(1f) }
    val geser = remember { mutableStateOf(Offset.Zero) }
    var ukuran by remember { mutableStateOf(IntSize.Zero) }
    when (val p = pdf) {
        null -> Memuat()
        else -> p.onSuccess { r ->
            BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) {
                // Digambar 2× lebar layar agar tetap tajam saat dicubit.
                val lebarPx = with(LocalDensity.current) { (maxWidth - 16.dp).roundToPx() }
                LazyColumn(
                    Modifier.fillMaxSize()
                        .onSizeChanged { ukuran = it }
                        .bisaDiperbesar(skala, geser, { ukuran }, satuJariGeser = false, onDiperbesar),
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(r.pageCount) { i -> HalamanPdfSatu(r, i, lebarPx, kunci) }
                }
            }
        }.onFailure {
            PesanTampilGelap(
                if (it is SecurityException) "PDF ini dikunci dengan sandi." else "PDF ini tidak bisa dibuka di sini.",
                f,
            )
        }
    }
}

@Composable
private fun HalamanPdfSatu(r: PdfRenderer, i: Int, lebarPx: Int, kunci: Mutex) {
    val dens = LocalDensity.current
    val tinggiAwal = remember(i) { mutableStateOf<Float?>(null) }
    val bmp by produceState<Bitmap?>(null, i, lebarPx) {
        value = withContext(Dispatchers.IO) {
            kunci.withLock {
                runCatching {
                    r.openPage(i).use { hal ->
                        val lebar = (lebarPx * 2).coerceAtMost(2400)
                        val tinggi = (lebar.toFloat() * hal.height / hal.width).toInt().coerceAtLeast(1)
                        tinggiAwal.value = hal.height.toFloat() / hal.width
                        Bitmap.createBitmap(lebar, tinggi, Bitmap.Config.ARGB_8888).also {
                            it.eraseColor(android.graphics.Color.WHITE)
                            hal.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                }.getOrNull()
            }
        }
    }
    val rasio = tinggiAwal.value ?: 1.414f
    val tinggiDp = with(dens) { (lebarPx * rasio).toDp() }
    Box(Modifier.fillMaxWidth().height(tinggiDp).background(Color.White), contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), "Halaman ${i + 1}", Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        else CircularProgressIndicator()
    }
}

@Composable
private fun HalamanTeks(f: InfoFile) {
    val teks by produceState<Result<Pair<String, Boolean>>?>(null, f.jalur) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                File(f.jalur).inputStream().use { s ->
                    // readNBytes baru ada di Android 13; baca manual agar jalan di Android 11.
                    val buf = ByteArray(BATAS_TEKS + 1)
                    var n = 0
                    while (n < buf.size) {
                        val r = s.read(buf, n, buf.size - n)
                        if (r < 0) break
                        n += r
                    }
                    val potong = n > BATAS_TEKS
                    String(buf, 0, minOf(n, BATAS_TEKS), Charsets.UTF_8) to potong
                }
            }
        }
    }
    when (val t = teks) {
        null -> Memuat()
        else -> t.onSuccess { (isi, potong) ->
            SelectionContainer {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    Text(
                        isi.ifEmpty { "(file kosong)" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = if (ekstensi(f.nama) in setOf("txt", "md")) null else FontFamily.Monospace,
                    )
                    if (potong) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Hanya ${formatUkuran(BATAS_TEKS.toLong())} pertama yang ditampilkan. Buka dengan aplikasi lain untuk membaca semuanya.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }.onFailure { PesanTampil("File ini tidak bisa dibaca.", f) }
    }
}
