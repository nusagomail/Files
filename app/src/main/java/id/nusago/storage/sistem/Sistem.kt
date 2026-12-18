package id.nusago.storage.sistem

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import id.nusago.storage.hitung.UkuranAplikasi
import id.nusago.storage.hitung.ekstensi
import java.io.File

/** Izin "Akses semua file" (MANAGE_EXTERNAL_STORAGE). */
fun punyaAksesFile(): Boolean = Environment.isExternalStorageManager()

fun bukaPengaturanAksesFile(ctx: Context) {
    val khusus = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, "package:${ctx.packageName}".toUri())
    if (!mulai(ctx, khusus)) mulai(ctx, Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
}

/** Izin "Akses penggunaan" (PACKAGE_USAGE_STATS), dibutuhkan untuk membaca ukuran aplikasi lain. */
@Suppress("DEPRECATION")
fun punyaAksesPenggunaan(ctx: Context): Boolean {
    val ops = ctx.getSystemService(AppOpsManager::class.java)
    val mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
    return mode == AppOpsManager.MODE_ALLOWED
}

fun bukaPengaturanAksesPenggunaan(ctx: Context) {
    val khusus = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, "package:${ctx.packageName}".toUri())
    if (!mulai(ctx, khusus)) mulai(ctx, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
}

fun bukaInfoAplikasi(ctx: Context, paket: String) {
    mulai(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", paket, null)))
}

/** Membuka file dengan aplikasi lain. Mengembalikan false bila tidak ada aplikasi yang bisa membukanya. */
fun bukaFile(ctx: Context, jalur: String): Boolean {
    val f = File(jalur)
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.berkas", f)
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ekstensi(f.name)) ?: "*/*"
    val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return mulai(ctx, Intent.createChooser(i, f.name))
}

private fun mulai(ctx: Context, i: Intent): Boolean = try {
    ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: ActivityNotFoundException) {
    false
} catch (e: SecurityException) {
    false
}

data class Memori(val total: Long, val bebas: Long) {
    val terpakai: Long get() = total - bebas
}

/** Ukuran penyimpanan internal seperti di Pengaturan Android. */
fun bacaMemori(ctx: Context): Memori {
    val ssm = ctx.getSystemService(StorageStatsManager::class.java)
    return Memori(ssm.getTotalBytes(StorageManager.UUID_DEFAULT), ssm.getFreeBytes(StorageManager.UUID_DEFAULT))
}

fun akarPenyimpanan(): File = Environment.getExternalStorageDirectory()

/** Ukuran semua aplikasi terpasang. Butuh akses penggunaan; aplikasi yang gagal dibaca dilewati. */
@Suppress("DEPRECATION")
fun bacaAplikasi(ctx: Context): List<UkuranAplikasi> {
    val pm = ctx.packageManager
    val ssm = ctx.getSystemService(StorageStatsManager::class.java)
    val user = Process.myUserHandle()
    return pm.getInstalledApplications(0).mapNotNull { info ->
        try {
            val s = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, info.packageName, user)
            UkuranAplikasi(
                paket = info.packageName,
                nama = pm.getApplicationLabel(info).toString(),
                aplikasi = s.appBytes,
                data = s.dataBytes,
                cache = s.cacheBytes,
                sistem = info.flags and ApplicationInfo.FLAG_SYSTEM != 0 &&
                    info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP == 0,
            )
        } catch (e: Exception) {
            null
        }
    }
}
