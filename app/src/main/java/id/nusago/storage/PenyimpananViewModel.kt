package id.nusago.storage

import android.app.Application
import android.app.PendingIntent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.nusago.storage.hitung.*
import id.nusago.storage.sistem.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

sealed interface StatusPindai {
    data object Belum : StatusPindai
    data class Memindai(val jumlahFile: Int, val folder: String) : StatusPindai
    data class Selesai(val hasil: HasilPindai) : StatusPindai
    data class Gagal(val pesan: String) : StatusPindai
}

/** Jendela konfirmasi Android yang sedang ditunggu (media di tempat sampah bawaan Android). */
data class Permintaan(val intent: PendingIntent, val kerja: KerjaMedia)

/** Media yang dipindah, dipulihkan, atau dihapus lewat satu atau beberapa jendela konfirmasi Android. */
data class KerjaMedia(
    val jenis: JenisPermintaan,
    /** Kelompok yang belum disetujui, paling banyak [BATAS_MEDIA] per jendela; yang pertama sedang atau akan ditanyakan. */
    val antre: List<List<Uri>>,
    /** Jumlah media yang sudah disetujui. */
    val disetujui: Int = 0,
    /** Isi sampah aplikasi yang sudah dipulihkan atau dihapus sebelum jendela ini. */
    val lain: Int = 0,
    /** File yang diminta dipindah ke sampah (untuk [JenisPermintaan.KE_SAMPAH]). */
    val file: List<InfoFile> = emptyList(),
    /** File yang sudah berhasil dipindah ke sampah aplikasi sebelum jendela ini. */
    val sudah: List<InfoFile> = emptyList(),
    val diminta: Int = 0,
    val ditahan: Int = 0,
)

data class Papan(val file: List<InfoFile>, val pindah: Boolean)

enum class JenisPermintaan { KE_SAMPAH, PULIHKAN, HAPUS_PERMANEN }

data class IsiTempatSampah(val aplikasi: List<IsiSampah>, val media: List<MediaSampah>) {
    val ukuran: Long get() = aplikasi.sumOf { it.ukuran } + media.sumOf { it.ukuran }
    val jumlah: Int get() = aplikasi.size + media.size
}

sealed interface StatusDuplikat {
    data object Belum : StatusDuplikat
    data class Mencari(val dibaca: Long, val total: Long) : StatusDuplikat
    data class Selesai(val kelompok: List<Duplikat>) : StatusDuplikat
}

data class Keadaan(
    val aksesFile: Boolean = false,
    val aksesPenggunaan: Boolean = false,
    val status: StatusPindai = StatusPindai.Belum,
    val memori: Memori? = null,
    /** Null bila belum dibaca atau izin akses penggunaan belum ada. */
    val aplikasi: List<UkuranAplikasi>? = null,
    /** Hasil pemeriksaan keamanan; null selama dibaca. */
    val keamanan: List<InfoKeamanan>? = null,
    val ram: InfoRam? = null,
    /** Aplikasi yang aktif di latar; null selama dibaca atau tanpa akses penggunaan. */
    val latar: List<PakaiLatar>? = null,
    val membacaAplikasi: Boolean = false,
    val perbandingan: Perbandingan? = null,
    val sampah: IsiTempatSampah? = null,
    val duplikat: StatusDuplikat = StatusDuplikat.Belum,
    /** Foto dan video mirip; pada Mencari, dibaca dan total berupa jumlah file. */
    val mirip: StatusDuplikat = StatusDuplikat.Belum,
    val permintaan: Permintaan? = null,
    val sibuk: Boolean = false,
    /** Pesan singkat untuk ditampilkan sekali (snackbar). */
    val pesan: String? = null,
    /** Hasil pindai terakhir; tetap dipakai selama pemindaian ulang berjalan. */
    val hasilTerakhir: HasilPindai? = null,
    /** File yang sedang disalin/dipindah, menunggu ditempel di folder tujuan. */
    val papan: Papan? = null,
    /** Naik setiap ada file yang berubah, agar penjelajah membaca ulang folder. */
    val versiBerkas: Int = 0,
    /** Keterangan pekerjaan yang sedang berjalan (mis. "Menyalin 1,2 GB…"). */
    val proses: String? = null,
    /** Proses yang sedang berjalan bisa dibatalkan (kompres video). */
    val bisaBatal: Boolean = false,
    /** Hasil kompres yang menunggu keputusan: buang file asli ke sampah atau simpan keduanya. */
    val ringkasanKompres: RingkasanKompres? = null,
) {
    /** Ukuran tempat sampah: dari daftar sampah bila sudah dimuat, bila belum dari hasil pindai. */
    val ukuranSampah: Long get() = sampah?.ukuran ?: (hasil?.sampahMedia ?: 0)

    val hasil: HasilPindai? get() = (status as? StatusPindai.Selesai)?.hasil ?: hasilTerakhir
}

data class RingkasanKompres(
    val judul: String,
    /** File asli yang berhasil dikompres (calon dibuang ke sampah). */
    val asli: List<InfoFile>,
    val ukuranAsli: Long,
    val ukuranHasil: Long,
    /** Nama file hasil. */
    val hasil: List<String>,
    /** File yang dilewati beserta alasannya. */
    val catatan: List<String>,
)

class PenyimpananViewModel(app: Application) : AndroidViewModel(app) {
    private val _keadaan = MutableStateFlow(Keadaan())
    val keadaan: StateFlow<Keadaan> = _keadaan

    private val berkasRiwayat = File(app.filesDir, "riwayat.json")
    /** Hasil pindai terakhir dan hasil cari duplikat/kembar, agar tidak dipindai ulang setiap aplikasi dibuka. */
    private val berkasHasil = File(app.filesDir, "hasil-pindai.bin")
    private val berkasCari = File(app.filesDir, "hasil-cari.txt")
    private var sudahMuat = false
    private val sampahAplikasi by lazy { SampahAplikasi(app) }
    private var tugas: Job? = null
    private var tugasDuplikat: Job? = null
    private var tugasMirip: Job? = null
    private var sampahDibersihkan = false
    /**
     * Hasil cari terakhir apa adanya (tidak ikut disaring seperti yang tampil), untuk memastikan salinan terakhir tidak
     * ikut terbuang walau file yang disimpan sudah hilang dari daftar.
     */
    private var asalDuplikat: List<Duplikat> = emptyList()
    private var asalKembar: List<Duplikat> = emptyList()
    /** Sidik dan SHA-256 yang sudah dihitung, agar pencarian yang terhenti atau diulang melanjutkan, bukan mulai dari nol. */
    /** Gambar kecil pemastian foto & video kembar, satu berkas per file (kunci: jalur, ukuran, waktu ubah). */
    private val folderKecil by lazy { File(getApplication<Application>().cacheDir, "kembar") }

    private val ingatan by lazy { Ingatan(File(app.filesDir, "ingatan-sidik.txt")) }

    init {
        // Setiap hasil pindai atau hasil cari berubah (pindai, hapus, salin, cari), simpan ke HP setelah tenang 2 detik.
        @OptIn(kotlinx.coroutines.FlowPreview::class)
        viewModelScope.launch {
            _keadaan.map { Triple(it.hasil, it.duplikat, it.mirip) }
                .distinctUntilChanged { a, b -> a.first === b.first && a.second === b.second && a.third === b.third }
                .debounce(2_000)
                .collect { (h, dup, mirip) -> if (h != null && sudahMuat) withContext(Dispatchers.IO) { simpanKeHp(h, dup, mirip) } }
        }
    }

    private fun simpanKeHp(h: HasilPindai, dup: StatusDuplikat, mirip: StatusDuplikat) {
        runCatching {
            val sementara = File(berkasHasil.path + ".tmp")
            sementara.outputStream().use { simpanHasil(h, it) }
            sementara.renameTo(berkasHasil)
            val teks = buildString {
                (dup as? StatusDuplikat.Selesai)?.let { append("#duplikat\n").append(kelompokKeTeks(it.kelompok)).append('\n') }
                (mirip as? StatusDuplikat.Selesai)?.let { append("#kembar\n").append(kelompokKeTeks(it.kelompok)).append('\n') }
            }
            File(berkasCari.path + ".tmp").apply { writeText(teks); renameTo(berkasCari) }
        }
    }

    /** Membuka hasil pindai terakhir dari HP; bila tidak ada atau rusak, memindai. */
    private fun muatAtauPindai() {
        viewModelScope.launch {
            _keadaan.update { it.copy(status = StatusPindai.Memindai(0, "")) }
            val muat = withContext(Dispatchers.IO) {
                val h = berkasHasil.takeIf { it.exists() }?.inputStream()?.use { bacaHasil(it) } ?: return@withContext null
                val cari = berkasCari.takeIf { it.exists() }?.readText().orEmpty()
                // File bisa sudah dihapus lewat Galeri atau aplikasi lain sejak pencarian terakhir.
                fun bagian(nama: String, isiSama: Boolean) = cari.substringAfter("#$nama\n", "").substringBefore("\n#")
                    .takeIf { "#$nama\n" in cari }
                    ?.let { StatusDuplikat.Selesai(sisakan(kelompokDariTeks(it, h.semua, isiSama), isiSama, ::masihSama)) }
                Triple(h, bagian("duplikat", true), bagian("kembar", false))
            }
            sudahMuat = true
            if (muat == null) {
                _keadaan.update { it.copy(status = StatusPindai.Belum) }
                pindaiUlang()
                return@launch
            }
            val (h, dup, mirip) = muat
            asalDuplikat = dup?.kelompok.orEmpty()
            asalKembar = mirip?.kelompok.orEmpty()
            _keadaan.update {
                it.copy(status = StatusPindai.Selesai(h), hasilTerakhir = h, duplikat = dup ?: StatusDuplikat.Belum, mirip = mirip ?: StatusDuplikat.Belum)
            }
            muatAplikasi(simpan = false)
        }
    }

    /** Dipanggil setiap layar tampil lagi (mis. kembali dari Pengaturan izin). */
    fun periksaIzin() {
        val ctx = getApplication<Application>()
        val file = punyaAksesFile()
        val penggunaan = punyaAksesPenggunaan(ctx)
        val sebelum = _keadaan.value
        _keadaan.update { it.copy(aksesFile = file, aksesPenggunaan = penggunaan, memori = bacaMemori(ctx)) }
        if (file && !sampahDibersihkan) {
            sampahDibersihkan = true
            viewModelScope.launch {
                withContext(Dispatchers.IO) { runCatching { sampahAplikasi.bersihkanKedaluwarsa() } }
                muatSampah()
            }
        }
        if (file && sebelum.status is StatusPindai.Belum && !sudahMuat) muatAtauPindai()
        else if (penggunaan && !sebelum.aksesPenggunaan && sebelum.hasil != null) muatAplikasi(simpan = true)
    }

    /** [diam] = pembaruan setelah file berubah: tidak dicatat di riwayat dan hasil lama tetap tampil. */
    fun pindaiUlang(diam: Boolean = false) {
        if (tugas?.isActive == true) return
        val ctx = getApplication<Application>()
        val sebelumnya = _keadaan.value.status.takeIf { it is StatusPindai.Selesai } ?: StatusPindai.Belum
        tugas = viewModelScope.launch {
            // Pembaruan diam-diam: hasil lama tetap tampil tanpa tanda memindai.
            if (!diam || sebelumnya !is StatusPindai.Selesai) _keadaan.update { it.copy(status = StatusPindai.Memindai(0, ""), memori = bacaMemori(ctx)) }
            try {
                val setahunLalu = System.currentTimeMillis() - SETAHUN
                val hasil = withContext(Dispatchers.IO) {
                    pindai(
                        akarPenyimpanan(),
                        AturanPindai(batasLama = setahunLalu),
                        kemajuan = { n, folder ->
                            if (!diam || sebelumnya !is StatusPindai.Selesai) _keadaan.update { it.copy(status = StatusPindai.Memindai(n, folder)) }
                        },
                        dibatalkan = { !isActive },
                    )
                }
                sudahMuat = true
                if (diam) {
                    // Setelah salin, pindah, ganti nama, atau hapus: hasil cari tetap ada, hanya file yang tidak ada lagi
                    // dibuang. Pencarian yang sedang jalan dibiarkan selesai.
                    val ada = hasil.semua.associateBy { it.jalur }
                    _keadaan.update { k ->
                        saringKelompok(k) { f -> ada[f.jalur]?.let { it.ukuran == f.ukuran && it.diubah == f.diubah } == true }
                            .copy(status = StatusPindai.Selesai(hasil), hasilTerakhir = hasil)
                    }
                    muatAplikasi(simpan = false)
                    return@launch
                }
                // Pencarian yang sedang jalan memakai hasil lama: hentikan, lalu ulang dengan hasil baru
                // (cepat, karena yang sudah dibaca tersimpan di ingatan).
                val ulangDuplikat = tugasDuplikat?.isActive == true
                val ulangMirip = tugasMirip?.isActive == true
                tugasDuplikat?.cancelAndJoin()
                tugasMirip?.cancelAndJoin()
                _keadaan.update {
                    it.copy(status = StatusPindai.Selesai(hasil), hasilTerakhir = hasil, duplikat = StatusDuplikat.Belum, mirip = StatusDuplikat.Belum)
                }
                if (ulangDuplikat) cariDuplikat()
                if (ulangMirip) cariMirip()
                muatAplikasi(simpan = !diam)
            } catch (e: CancellationException) {
                // Dibatalkan: hasil pindai sebelumnya (bila ada) tetap dipakai.
                _keadaan.update { it.copy(status = sebelumnya) }
                throw e
            } catch (e: DibatalkanException) {
                _keadaan.update { it.copy(status = sebelumnya) }
            } catch (e: Exception) {
                _keadaan.update { it.copy(status = StatusPindai.Gagal(e.message ?: e.javaClass.simpleName)) }
            }
        }
    }

    /** Memindai ulang diam-diam setelah file disalin, dipindah, diganti nama, atau dihapus. */
    fun segarkan() {
        viewModelScope.launch {
            tugas?.cancelAndJoin()
            pindaiUlang(diam = true)
        }
    }

    /** Mengeluarkan file yang tidak lolos [ada] dari hasil cari yang tampil. */
    private fun saringKelompok(k: Keadaan, ada: (InfoFile) -> Boolean): Keadaan {
        fun saring(st: StatusDuplikat, isiSama: Boolean) =
            if (st is StatusDuplikat.Selesai) StatusDuplikat.Selesai(sisakan(st.kelompok, isiSama, ada)) else st
        return k.copy(duplikat = saring(k.duplikat, true), mirip = saring(k.mirip, false))
    }

    /** Membuang dari hasil cari file yang sudah dihapus atau diubah lewat aplikasi lain (mis. Galeri). */
    fun periksaKelompok() {
        val k = _keadaan.value
        val file = listOf(k.duplikat, k.mirip).filterIsInstance<StatusDuplikat.Selesai>().flatMap { s -> s.kelompok.flatMap { it.file } }
        if (file.isEmpty()) return
        viewModelScope.launch {
            val berubah = withContext(Dispatchers.IO) { file.distinct().filterNot(::masihSama).toSet() }
            if (berubah.isNotEmpty()) _keadaan.update { saringKelompok(it) { f -> f !in berubah } }
        }
    }

    private fun gantiHasil(k: Keadaan, h: HasilPindai): Keadaan =
        k.copy(status = if (k.status is StatusPindai.Selesai) StatusPindai.Selesai(h) else k.status, hasilTerakhir = h)

    fun batalkan() {
        tugas?.cancel()
    }

    private fun muatAplikasi(simpan: Boolean) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val boleh = punyaAksesPenggunaan(ctx)
            _keadaan.update { it.copy(aksesPenggunaan = boleh, membacaAplikasi = boleh) }
            val aplikasi = if (boleh) withContext(Dispatchers.IO) { bacaAplikasi(ctx) } else null
            _keadaan.update { it.copy(aplikasi = aplikasi, membacaAplikasi = false) }
            if (simpan) catatHasil()
        }
    }

    /** Menyimpan ringkasan pindai ke riwayat dan membandingkannya dengan pemindaian sebelumnya. */
    private suspend fun catatHasil() {
        val k = _keadaan.value
        val hasil = k.hasil ?: return
        val memori = k.memori ?: return
        val aplikasi = k.aplikasi?.let { totalAplikasi(it, hasil.mediaPerPaket) }
        val baru = catatanDari(hasil, memori.total, memori.terpakai, aplikasi)
        val perbandingan = withContext(Dispatchers.IO) {
            val riwayat = riwayatDariTeks(berkasRiwayat.takeIf { it.exists() }?.readText())
            // Pemindaian ulang untuk hasil yang sama (mis. setelah izin aplikasi) mengganti catatan terakhir.
            val lama = riwayat.filter { it.waktu < baru.waktu }
            berkasRiwayat.writeText(riwayatKeTeks(lama + baru))
            lama.lastOrNull()?.let { bandingkan(it, baru) }
        }
        _keadaan.update { it.copy(perbandingan = perbandingan) }
    }

    fun pesanDibaca() = _keadaan.update { it.copy(pesan = null) }

    private fun pesan(teks: String) = _keadaan.update { it.copy(pesan = teks) }

    /** Memperbarui angka setelah file hilang dari tempatnya, tanpa memindai ulang. */
    private fun terapkanHilang(hilang: List<InfoFile>) {
        if (hilang.isEmpty()) return
        val jalur = hilang.mapTo(HashSet()) { it.jalur }
        _keadaan.update { k ->
            val hasil = k.hasil ?: return@update k
            saringKelompok(gantiHasil(k, hasil.tanpa(hilang))) { it.jalur !in jalur }.copy(versiBerkas = k.versiBerkas + 1)
        }
    }

    private fun pesanSampah(pindah: List<InfoFile>, diminta: Int, dibatalkan: Boolean = false, ditahan: Int = 0): String {
        val gagal = diminta - pindah.size
        val teks = if (pindah.isEmpty()) "Tidak ada file yang dipindah" else "${ringkasFile(pindah)} dipindah ke tempat sampah"
        return teks + when {
            dibatalkan && gagal > 0 -> ". ${formatAngka(gagal.toLong())} file dibatalkan"
            gagal > 0 -> ". ${formatAngka(gagal.toLong())} file gagal dipindah"
            else -> ""
        } + if (ditahan > 0) {
            ". ${formatAngka(ditahan.toLong())} file ditahan agar satu salinannya tetap ada. Bila memang ingin dibuang, hapus lewat Jelajah"
        } else {
            ""
        }
    }

    private fun galat(e: Exception): String = e.message ?: e.javaClass.simpleName

    /**
     * Memindah file ke tempat sampah. Foto, video, dan audio yang dikenal MediaStore masuk tempat sampah
     * Android (butuh konfirmasi Android lewat [Keadaan.permintaan]); file lain ke tempat sampah aplikasi.
     * [dijaga] = dipilih sebagai salinan di Saran bersih: ditahan bila tidak ada salinan lain yang tersisa.
     */
    fun hapus(file: List<InfoFile>, dijaga: (InfoFile) -> Boolean = { false }) {
        if (file.isEmpty() || _keadaan.value.sibuk) return
        val ctx = getApplication<Application>()
        val duplikat = asalDuplikat
        val kembar = asalKembar
        viewModelScope.launch {
            _keadaan.update { it.copy(sibuk = true) }
            try {
                val pilihan = withContext(Dispatchers.IO) {
                    jagaSalinan(file, duplikat, kembar, dijaga = { dijaga(it) && File(it.jalur).exists() })
                }
                val dibuang = pilihan.buang
                val ditahan = pilihan.ditahan.size
                val (uri, pindah) = withContext(Dispatchers.IO) {
                    val uri = uriMedia(ctx, dibuang.map { it.jalur })
                    uri to sampahAplikasi.pindahkan(dibuang.filter { it.jalur !in uri })
                }
                // Folder: ukuran semua isinya berubah, jadi dipindai ulang.
                if (pindah.any { it.folder }) {
                    _keadaan.update { it.copy(versiBerkas = it.versiBerkas + 1) }
                    segarkan()
                } else {
                    terapkanHilang(pindah)
                }
                val media = dibuang.filter { it.jalur in uri }
                if (media.isNotEmpty()) {
                    val antre = media.map { uri.getValue(it.jalur) }.chunked(BATAS_MEDIA)
                    minta(KerjaMedia(JenisPermintaan.KE_SAMPAH, antre, file = media, sudah = pindah, diminta = dibuang.size, ditahan = ditahan))
                } else {
                    pesan(pesanSampah(pindah, dibuang.size, ditahan = ditahan))
                    muatSampah()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                pesan("Gagal menghapus: ${galat(e)}")
            } finally {
                _keadaan.update { it.copy(sibuk = false) }
            }
        }
    }

    /** Membuka jendela konfirmasi Android untuk kelompok pertama yang antre; sisanya menyusul setelah disetujui. */
    private suspend fun minta(kerja: KerjaMedia) {
        val ctx = getApplication<Application>()
        val uri = kerja.antre.first()
        val intent = withContext(Dispatchers.IO) {
            when (kerja.jenis) {
                JenisPermintaan.KE_SAMPAH -> mintaSampahMedia(ctx, uri, true)
                JenisPermintaan.PULIHKAN -> mintaSampahMedia(ctx, uri, false)
                JenisPermintaan.HAPUS_PERMANEN -> mintaHapusMedia(ctx, uri)
            }
        }
        _keadaan.update { it.copy(permintaan = Permintaan(intent, kerja)) }
    }

    /** Dipanggil setelah jendela konfirmasi Android ditutup. */
    fun hasilPermintaan(disetujui: Boolean) {
        val p = _keadaan.value.permintaan ?: return
        _keadaan.update { it.copy(permintaan = null) }
        viewModelScope.launch {
            if (!disetujui) return@launch laporkan(p.kerja, "dibatalkan")
            val kerja = p.kerja.copy(disetujui = p.kerja.disetujui + p.kerja.antre.first().size, antre = p.kerja.antre.drop(1))
            if (kerja.antre.isEmpty()) return@launch laporkan(kerja, "")
            try {
                minta(kerja)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                laporkan(kerja, "gagal")
            }
        }
    }

    /** Pesan dan pembaruan angka setelah jendela terakhir; [sisa] = nasib media yang belum disetujui. */
    private suspend fun laporkan(kerja: KerjaMedia, sisa: String) {
        val belum = kerja.antre.sumOf { it.size }
        val n = kerja.lain + kerja.disetujui
        fun teks(kata: String) = (if (n == 0) "Tidak ada file yang $kata" else "${formatAngka(n.toLong())} file $kata") +
            if (belum > 0) ". ${formatAngka(belum.toLong())} file $sisa" else ""
        when (kerja.jenis) {
            JenisPermintaan.KE_SAMPAH -> {
                val hilang = if (kerja.disetujui == 0) emptyList() else withContext(Dispatchers.IO) { kerja.file.filter { !File(it.jalur).exists() } }
                terapkanHilang(hilang)
                pesan(pesanSampah(kerja.sudah + hilang, kerja.diminta, dibatalkan = sisa == "dibatalkan", ditahan = kerja.ditahan))
            }
            JenisPermintaan.PULIHKAN -> {
                pesan(teks("dipulihkan"))
                if (n > 0) adaYangKembali()
            }
            JenisPermintaan.HAPUS_PERMANEN -> pesan(teks("dihapus permanen"))
        }
        muatSampah()
    }

    /** File kembali dari sampah: angka diperbarui diam-diam, hasil cari duplikat dan kembar tetap ada. */
    private fun adaYangKembali() {
        _keadaan.update { it.copy(versiBerkas = it.versiBerkas + 1) }
        segarkan()
    }

    fun muatSampah() {
        val ctx = getApplication<Application>()
        if (!punyaAksesFile()) return
        viewModelScope.launch {
            val isi = withContext(Dispatchers.IO) {
                IsiTempatSampah(
                    runCatching { sampahAplikasi.daftar() }.getOrDefault(emptyList()),
                    runCatching { daftarMediaSampah(ctx) }.getOrDefault(emptyList()),
                )
            }
            _keadaan.update { it.copy(sampah = isi) }
        }
    }

    /** Memulihkan isi sampah. Media butuh konfirmasi Android. */
    fun pulihkan(aplikasi: Set<String>, media: List<Uri>) {
        viewModelScope.launch {
            var n = 0
            try {
                if (aplikasi.isNotEmpty()) n = withContext(Dispatchers.IO) { sampahAplikasi.pulihkan(aplikasi) }
                if (media.isNotEmpty()) {
                    minta(KerjaMedia(JenisPermintaan.PULIHKAN, media.chunked(BATAS_MEDIA), lain = n))
                } else {
                    pesan("${formatAngka(n.toLong())} file dipulihkan")
                    if (n > 0) adaYangKembali()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                pesan("Gagal memulihkan: ${galat(e)}")
                if (n > 0) adaYangKembali()
            }
            muatSampah()
        }
    }

    /** Menghapus permanen isi sampah. Media butuh konfirmasi Android. */
    fun hapusPermanen(aplikasi: Set<String>, media: List<Uri>) {
        viewModelScope.launch {
            try {
                val bebas = if (aplikasi.isEmpty()) 0L else withContext(Dispatchers.IO) { sampahAplikasi.hapusPermanen(aplikasi) }
                if (media.isNotEmpty()) {
                    minta(KerjaMedia(JenisPermintaan.HAPUS_PERMANEN, media.chunked(BATAS_MEDIA), lain = aplikasi.size))
                } else {
                    pesan("${formatUkuran(bebas)} dibebaskan")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                pesan("Gagal menghapus: ${galat(e)}")
            }
            muatSampah()
        }
    }

    fun kosongkanSampah() {
        val s = _keadaan.value.sampah ?: return
        hapusPermanen(s.aplikasi.mapTo(HashSet()) { it.id }, s.media.map { it.uri })
    }

    fun hapusFolder(folder: List<Folder>) {
        viewModelScope.launch {
            val terhapus = withContext(Dispatchers.IO) { folder.filter { hapusFolderKosong(it.jalur) } }
            _keadaan.update { k -> k.hasil?.let { gantiHasil(k, it.tanpaFolder(terhapus)).copy(versiBerkas = k.versiBerkas + 1) } ?: k }
            pesan("${terhapus.size} folder kosong dihapus" + if (terhapus.size < folder.size) ", ${folder.size - terhapus.size} ternyata berisi file" else "")
        }
    }

    fun cariDuplikat() {
        val hasil = _keadaan.value.hasil ?: return
        if (tugasDuplikat?.isActive == true) return
        val ctx = getApplication<Application>()
        val total = hasil.ukuranSama.sumOf { k -> k.sumOf { minOf(it.ukuran, BATAS_SIDIK_AWAL) } }
        tugasDuplikat = viewModelScope.launch {
            _keadaan.update { it.copy(duplikat = StatusDuplikat.Mencari(0, total)) }
            LayananLatar.mulai(ctx, "duplikat", "Mencari file duplikat…")
            try {
                val d = withContext(Dispatchers.IO) {
                    val jam = Jam()
                    cariDuplikat(
                        hasil.ukuranSama,
                        sidik = { f, batas ->
                            val k = Ingatan.kunci(if (batas == null) "sha" else "sha$batas", f)
                            when (val lama = ingatan[k]) {
                                null -> sidikFile(f.jalur, batas).also { ingatan[k] = it ?: TAK_TERBACA }
                                TAK_TERBACA -> null
                                else -> lama
                            }
                        },
                        kemajuan = { n ->
                            // Total awal hanya 64 KB pertama; pembacaan penuh membuatnya bertambah.
                            if (jam.sudah(400)) {
                                val t = maxOf(total, n)
                                _keadaan.update { it.copy(duplikat = StatusDuplikat.Mencari(n, t)) }
                                LayananLatar.kabar(ctx, "Mencari duplikat: ${formatUkuran(n)} dibaca", n, t)
                            }
                            if (jam.simpan(20_000)) ingatan.simpan()
                        },
                        dibatalkan = { !isActive },
                    ).let { sisakan(it, isiSama = true, ::masihSama) } // file bisa dihapus selama mencari
                }
                asalDuplikat = d
                _keadaan.update { it.copy(duplikat = StatusDuplikat.Selesai(d)) }
            } catch (e: CancellationException) {
                _keadaan.update { it.copy(duplikat = StatusDuplikat.Belum) }
                throw e
            } catch (e: DibatalkanException) {
                _keadaan.update { it.copy(duplikat = StatusDuplikat.Belum) }
            } finally {
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { ingatan.simpan() }
                LayananLatar.selesai(ctx, "duplikat")
            }
        }
    }

    fun cariMirip() {
        val hasil = _keadaan.value.hasil ?: return
        if (tugasMirip?.isActive == true) return
        val ctx = getApplication<Application>()
        val calon = calonMirip(hasil.semua)
        val total = calon.size.toLong()
        tugasMirip = viewModelScope.launch {
            _keadaan.update { it.copy(mirip = StatusDuplikat.Mencari(0, total)) }
            LayananLatar.mulai(ctx, "mirip", "Mencari foto & video kembar…")
            // Pembacaan file berjalan di luar tugas ini: bila satu video macet di dalam pembaca Android, tugas tidak
            // ikut menunggu (dilewati setelah BATAS_BACA_MIRIP) dan pencarian jalan terus.
            val pembaca = CoroutineScope(Dispatchers.IO + SupervisorJob())
            try {
                val d = withContext(Dispatchers.IO) {
                    val sidik = arrayOfNulls<SidikMirip>(calon.size)
                    val selesai = AtomicInteger()
                    val jam = Jam()
                    val sekaligus = Semaphore(SEKALIGUS_MIRIP)
                    coroutineScope {
                        calon.forEachIndexed { i, f ->
                            launch {
                                sekaligus.withPermit {
                                    ensureActive()
                                    val k = Ingatan.kunci("mirip", f)
                                    val lama = ingatan[k]
                                    sidik[i] = if (lama != null) bacaSidikTersimpan(f, lama) else {
                                        val baca = pembaca.async { bacaSidik(f) }
                                        val s = withTimeoutOrNull(BATAS_BACA_MIRIP) { baca.await() }
                                        if (s == null && baca.isActive) baca.cancel()
                                        ingatan[k] = s?.let(::simpanSidik) ?: TAK_TERBACA
                                        s
                                    }
                                }
                                val n = selesai.incrementAndGet().toLong()
                                if (jam.sudah(400) || n == total) {
                                    _keadaan.update { it.copy(mirip = StatusDuplikat.Mencari(n, total)) }
                                    LayananLatar.kabar(ctx, "Memeriksa foto & video: ${formatAngka(n)} dari ${formatAngka(total)}", n, total)
                                }
                                if (jam.simpan(20_000)) ingatan.simpan()
                            }
                        }
                    }
                    // Tahap 2: setiap pasangan calon dipastikan dengan gambar kecil yang lebih rinci.
                    val daftar = sidik.filterNotNull()
                    val pasangan = pasanganCalon(daftar, dibatalkan = { !isActive })
                    val perlu = pasangan.flatMap { listOf(it.first, it.second) }.distinct()
                    val kecil = arrayOfNulls<ByteArray>(daftar.size)
                    val totalPasti = perlu.size.toLong()
                    val sudah = AtomicInteger()
                    coroutineScope {
                        for (i in perlu) launch {
                            sekaligus.withPermit {
                                ensureActive()
                                val f = daftar[i].file
                                val berkas = File(folderKecil, Ingatan.kunci("kecil", f).sha1() + ".bin")
                                kecil[i] = berkas.takeIf { it.length() == (SISI_KECIL * SISI_KECIL).toLong() }?.readBytes() ?: run {
                                    val baca = pembaca.async { bacaGambarKecil(f) }
                                    val g = withTimeoutOrNull(BATAS_BACA_MIRIP) { baca.await() }
                                    if (g == null && baca.isActive) baca.cancel()
                                    g?.also { runCatching { folderKecil.mkdirs(); berkas.writeBytes(it) } }
                                }
                            }
                            val n = sudah.incrementAndGet().toLong()
                            if (jam.sudah(400) || n == totalPasti) {
                                _keadaan.update { it.copy(mirip = StatusDuplikat.Mencari(n, totalPasti)) }
                                LayananLatar.kabar(ctx, "Memastikan yang kembar: ${formatAngka(n)} dari ${formatAngka(totalPasti)}", n, totalPasti)
                            }
                        }
                    }
                    kelompokMirip(daftar, sama = { i, j ->
                        val a = kecil[i]; val b = kecil[j]
                        a != null && b != null && gambarSama(a, b)
                    }, dibatalkan = { !isActive }).let { sisakan(it, isiSama = false, ::masihSama) }
                }
                asalKembar = d
                _keadaan.update { it.copy(mirip = StatusDuplikat.Selesai(d)) }
            } catch (e: CancellationException) {
                _keadaan.update { it.copy(mirip = StatusDuplikat.Belum) }
                throw e
            } catch (e: DibatalkanException) {
                _keadaan.update { it.copy(mirip = StatusDuplikat.Belum) }
            } finally {
                pembaca.cancel()
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { ingatan.simpan() }
                LayananLatar.selesai(ctx, "mirip")
            }
        }
    }

    fun batalkanMirip() {
        tugasMirip?.cancel()
    }

    fun batalkanDuplikat() {
        tugasDuplikat?.cancel()
    }

    // ---------- Operasi file (penjelajah) ----------

    fun muatKeamanan() {
        val ctx = getApplication<Application>()
        _keadaan.update { it.copy(keamanan = null, aksesPenggunaan = punyaAksesPenggunaan(ctx)) }
        viewModelScope.launch {
            val d = withContext(Dispatchers.IO) { bacaKeamanan(ctx) }
            _keadaan.update { it.copy(keamanan = d) }
        }
    }

    fun muatRam() {
        val ctx = getApplication<Application>()
        val boleh = punyaAksesPenggunaan(ctx)
        _keadaan.update { it.copy(ram = bacaRam(ctx), latar = null, aksesPenggunaan = boleh) }
        if (!boleh) return
        viewModelScope.launch {
            val d = withContext(Dispatchers.IO) { runCatching { bacaPakaiLatar(ctx) }.getOrDefault(emptyList()) }
            _keadaan.update { it.copy(latar = d) }
        }
    }

    fun kePapan(file: List<InfoFile>, pindah: Boolean) = _keadaan.update { it.copy(papan = Papan(file, pindah)) }

    fun batalPapan() = _keadaan.update { it.copy(papan = null) }

    /** Menjalankan pekerjaan file di latar, lalu memberi pesan dan memindai ulang diam-diam. */
    private var tugasProses: Job? = null

    private fun kerjakan(proses: String, bisaBatal: Boolean = false, kerja: suspend () -> String?) {
        if (_keadaan.value.sibuk) return
        tugasProses = viewModelScope.launch {
            _keadaan.update { it.copy(sibuk = true, proses = proses, bisaBatal = bisaBatal) }
            val teks = try {
                kerja()
            } catch (e: CancellationException) {
                "Dibatalkan"
            } catch (e: Exception) {
                e.message ?: e.javaClass.simpleName
            } finally {
                _keadaan.update { it.copy(sibuk = false, proses = null, bisaBatal = false, versiBerkas = it.versiBerkas + 1) }
            }
            teks?.let(::pesan)
            segarkan()
        }
    }

    fun batalProses() {
        tugasProses?.cancel()
    }

    private fun prosesTeks(teks: String) = _keadaan.update { it.copy(proses = teks) }

    /** Mengompres video satu per satu ke H.265; file asli tetap ada sampai pemilik memutuskan. */
    fun kompresVideo(file: List<InfoFile>) {
        val ctx = getApplication<Application>()
        val video = file.filter { !it.folder && it.jenis == Jenis.VIDEO }
        if (video.isEmpty()) return
        kerjakan("Menyiapkan kompres video…", bisaBatal = true) {
            if (!bisaH265()) return@kerjakan "HP ini tidak punya encoder H.265, jadi video tidak bisa dikompres"
            LayananLatar.mulai(ctx, "kompres", "Menyiapkan kompres video…")
            try {
                val berhasil = mutableListOf<Pair<InfoFile, File>>()
                val catatan = mutableListOf<String>()
                video.forEachIndexed { i, f ->
                    val awal = "Mengompres ${i + 1} dari ${video.size}: ${f.nama}"
                    prosesTeks(awal)
                    try {
                        val h = kompresVideo(ctx, File(f.jalur)) { persen ->
                            prosesTeks("$awal ($persen%)")
                            LayananLatar.kabar(ctx, "$awal ($persen%)", persen.toLong(), 100)
                        }
                        if (h.hasil != null) berhasil += f to h.hasil else catatan += "${f.nama}: ${h.alasan}"
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        catatan += "${f.nama}: ${e.message ?: "gagal"}"
                    }
                }
                if (berhasil.isEmpty()) return@kerjakan catatan.joinToString("\n").ifEmpty { "Tidak ada video yang dikompres" }
                _keadaan.update {
                    it.copy(
                        ringkasanKompres = RingkasanKompres(
                            judul = "${berhasil.size} video dikompres",
                            asli = berhasil.map { it.first },
                            ukuranAsli = berhasil.sumOf { it.first.ukuran },
                            ukuranHasil = berhasil.sumOf { it.second.length() },
                            hasil = berhasil.map { it.second.name },
                            catatan = catatan,
                        ),
                    )
                }
                null
            } finally {
                LayananLatar.selesai(ctx, "kompres")
            }
        }
    }

    /** Keputusan setelah kompres: buang file asli ke tempat sampah atau simpan keduanya. */
    fun selesaiKompres(buangAsli: Boolean) {
        val r = _keadaan.value.ringkasanKompres ?: return
        _keadaan.update { it.copy(ringkasanKompres = null) }
        if (buangAsli) hapus(r.asli)
    }

    fun tempel(tujuan: String) {
        val papan = _keadaan.value.papan ?: return
        val ctx = getApplication<Application>()
        val total = papan.file.sumOf { it.ukuran }
        val kata = if (papan.pindah) "Memindah" else "Menyalin"
        kerjakan("$kata ${ringkasFile(papan.file)}…") {
            val hasil = withContext(Dispatchers.IO) {
                var terakhir = 0L
                val p = Pemindah(ctx, kemajuan = { n ->
                    if (n - terakhir > 20_000_000) {
                        terakhir = n
                        _keadaan.update { it.copy(proses = "$kata ${formatUkuran(n)} dari ${formatUkuran(total)}…") }
                    }
                })
                val gagal = mutableListOf<String>()
                var berhasil = 0
                for (f in papan.file) {
                    try {
                        p.jalankan(File(f.jalur), File(tujuan), papan.pindah)
                        berhasil++
                    } catch (e: Exception) {
                        gagal += e.message ?: f.nama
                    }
                }
                p.beriTahuMedia()
                berhasil to gagal
            }
            _keadaan.update { it.copy(papan = null) }
            val (berhasil, gagal) = hasil
            "$berhasil item ${if (papan.pindah) "dipindah" else "disalin"}" + if (gagal.isNotEmpty()) ". Gagal: ${gagal.first()}" else ""
        }
    }

    fun gantiNama(f: InfoFile, nama: String) {
        val ctx = getApplication<Application>()
        kerjakan("Mengganti nama…") {
            withContext(Dispatchers.IO) { gantiNama(ctx, File(f.jalur), nama) }
            "Nama diganti menjadi $nama"
        }
    }

    fun buatFolder(induk: String, nama: String) {
        kerjakan("Membuat folder…") {
            withContext(Dispatchers.IO) { buatFolder(File(induk), nama) }
            "Folder $nama dibuat"
        }
    }
}

/** Foto/video yang dibaca bersamaan saat mencari yang mirip. */
private const val SEKALIGUS_MIRIP = 4

/** Satu foto/video yang belum terbaca setelah selama ini dilewati (file rusak membuat pembaca Android macet). */
private const val BATAS_BACA_MIRIP = 15_000L

/** Pengatur jeda kabar kemajuan dan simpan ingatan, aman dipanggil dari banyak utas. */
private class Jam {
    private val kabarTerakhir = AtomicLong(0)
    private val simpanTerakhir = AtomicLong(System.currentTimeMillis())

    fun sudah(ms: Long): Boolean = lewat(kabarTerakhir, ms)
    fun simpan(ms: Long): Boolean = lewat(simpanTerakhir, ms)

    private fun lewat(a: AtomicLong, ms: Long): Boolean {
        val kini = System.currentTimeMillis()
        val lalu = a.get()
        return kini - lalu >= ms && a.compareAndSet(lalu, kini)
    }
}

private fun String.sha1(): String =
    java.security.MessageDigest.getInstance("SHA-1").digest(toByteArray()).joinToString("") { "%02x".format(it) }
