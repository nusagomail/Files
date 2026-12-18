package id.nusago.storage

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.nusago.storage.hitung.*
import id.nusago.storage.sistem.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface StatusPindai {
    data object Belum : StatusPindai
    data class Memindai(val jumlahFile: Int, val folder: String) : StatusPindai
    data class Selesai(val hasil: HasilPindai) : StatusPindai
    data class Gagal(val pesan: String) : StatusPindai
}

data class Keadaan(
    val aksesFile: Boolean = false,
    val aksesPenggunaan: Boolean = false,
    val status: StatusPindai = StatusPindai.Belum,
    val memori: Memori? = null,
    /** Null bila belum dibaca atau izin akses penggunaan belum ada. */
    val aplikasi: List<UkuranAplikasi>? = null,
    val membacaAplikasi: Boolean = false,
    val perbandingan: Perbandingan? = null,
) {
    val hasil: HasilPindai? get() = (status as? StatusPindai.Selesai)?.hasil
}

class PenyimpananViewModel(app: Application) : AndroidViewModel(app) {
    private val _keadaan = MutableStateFlow(Keadaan())
    val keadaan: StateFlow<Keadaan> = _keadaan

    private val berkasRiwayat = File(app.filesDir, "riwayat.json")
    private var tugas: Job? = null

    /** Dipanggil setiap layar tampil lagi (mis. kembali dari Pengaturan izin). */
    fun periksaIzin() {
        val ctx = getApplication<Application>()
        val file = punyaAksesFile()
        val penggunaan = punyaAksesPenggunaan(ctx)
        val sebelum = _keadaan.value
        _keadaan.update { it.copy(aksesFile = file, aksesPenggunaan = penggunaan, memori = bacaMemori(ctx)) }
        if (file && sebelum.status is StatusPindai.Belum) pindaiUlang()
        else if (penggunaan && !sebelum.aksesPenggunaan && sebelum.hasil != null) muatAplikasi(simpan = true)
    }

    fun pindaiUlang() {
        if (tugas?.isActive == true) return
        val ctx = getApplication<Application>()
        tugas = viewModelScope.launch {
            _keadaan.update { it.copy(status = StatusPindai.Memindai(0, ""), memori = bacaMemori(ctx)) }
            try {
                val setahunLalu = System.currentTimeMillis() - 365L * 24 * 3600 * 1000
                val hasil = withContext(Dispatchers.IO) {
                    pindai(
                        akarPenyimpanan(),
                        AturanPindai(batasLama = setahunLalu),
                        kemajuan = { n, folder ->
                            _keadaan.update { it.copy(status = StatusPindai.Memindai(n, folder)) }
                        },
                        dibatalkan = { !isActive },
                    )
                }
                _keadaan.update { it.copy(status = StatusPindai.Selesai(hasil)) }
                muatAplikasi(simpan = true)
            } catch (e: DibatalkanException) {
                _keadaan.update { it.copy(status = StatusPindai.Belum) }
            } catch (e: Exception) {
                _keadaan.update { it.copy(status = StatusPindai.Gagal(e.message ?: e.javaClass.simpleName)) }
            }
        }
    }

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
}
