package id.nusago.storage.sistem

import android.Manifest
import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.provider.Settings
import id.nusago.storage.hitung.*

private val PETA_IZIN = mapOf(
    Manifest.permission.CAMERA to Izin.KAMERA,
    Manifest.permission.RECORD_AUDIO to Izin.MIKROFON,
    Manifest.permission.ACCESS_FINE_LOCATION to Izin.LOKASI,
    Manifest.permission.ACCESS_COARSE_LOCATION to Izin.LOKASI,
    Manifest.permission.ACCESS_BACKGROUND_LOCATION to Izin.LOKASI,
    Manifest.permission.READ_SMS to Izin.SMS,
    Manifest.permission.RECEIVE_SMS to Izin.SMS,
    Manifest.permission.SEND_SMS to Izin.SMS,
    Manifest.permission.READ_CONTACTS to Izin.KONTAK,
    Manifest.permission.READ_CALL_LOG to Izin.PANGGILAN,
)

/** Paket dari daftar komponen "paket/kelas:paket/kelas" di Settings.Secure. */
private fun paketDiSetelan(ctx: Context, kunci: String): Set<String> = try {
    Settings.Secure.getString(ctx.contentResolver, kunci).orEmpty()
        .split(':').mapNotNull { it.substringBefore('/').takeIf(String::isNotBlank) }.toSet()
} catch (e: Exception) {
    emptySet()
}

/** Izin, akses khusus, sumber pemasangan, dan waktu terakhir dibuka setiap aplikasi terpasang. */
@Suppress("DEPRECATION")
fun bacaKeamanan(ctx: Context): List<InfoKeamanan> {
    val pm = ctx.packageManager
    val ops = ctx.getSystemService(AppOpsManager::class.java)
    val aksesibilitas = paketDiSetelan(ctx, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    val notifikasi = paketDiSetelan(ctx, "enabled_notification_listeners")
    val admin = try {
        ctx.getSystemService(DevicePolicyManager::class.java).activeAdmins.orEmpty().map { it.packageName }.toSet()
    } catch (e: Exception) {
        emptySet()
    }
    val sekarang = System.currentTimeMillis()
    val pakai: Map<String, Long>? = if (punyaAksesPenggunaan(ctx)) {
        try {
            ctx.getSystemService(UsageStatsManager::class.java)
                .queryAndAggregateUsageStats(sekarang - 400L * 24 * 3600 * 1000, sekarang)
                .mapValues { it.value.lastTimeUsed }
        } catch (e: Exception) {
            null
        }
    } else null

    fun bolehOp(op: String, info: PackageInfo, izin: String, diberi: Set<String>): Boolean {
        if (info.requestedPermissions?.contains(izin) != true) return false
        val mode = try {
            ops.unsafeCheckOpNoThrow(op, info.applicationInfo!!.uid, info.packageName)
        } catch (e: Exception) {
            return false
        }
        return mode == AppOpsManager.MODE_ALLOWED || (mode == AppOpsManager.MODE_DEFAULT && izin in diberi)
    }

    return pm.getInstalledPackages(PackageManager.GET_PERMISSIONS).mapNotNull { info ->
        val app = info.applicationInfo ?: return@mapNotNull null
        try {
            val minta = info.requestedPermissions.orEmpty()
            val flag = info.requestedPermissionsFlags ?: IntArray(0)
            val diberi = minta.indices
                .filter { it < flag.size && flag[it] and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0 }
                .map { minta[it] }.toSet()
            val khusus = buildSet {
                if (info.packageName in aksesibilitas) add(AksesKhusus.AKSESIBILITAS)
                if (info.packageName in admin) add(AksesKhusus.ADMIN)
                if (info.packageName in notifikasi) add(AksesKhusus.NOTIFIKASI)
                if (bolehOp(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, info, Manifest.permission.SYSTEM_ALERT_WINDOW, diberi)) {
                    add(AksesKhusus.OVERLAY)
                }
                if (bolehOp("android:request_install_packages", info, Manifest.permission.REQUEST_INSTALL_PACKAGES, diberi)) {
                    add(AksesKhusus.PASANG_APLIKASI)
                }
                if (bolehOp(AppOpsManager.OPSTR_GET_USAGE_STATS, info, Manifest.permission.PACKAGE_USAGE_STATS, diberi)) {
                    add(AksesKhusus.PENGGUNAAN)
                }
            }
            val pemasang = try {
                pm.getInstallSourceInfo(info.packageName).installingPackageName
            } catch (e: Exception) {
                null
            }
            val namaPemasang = pemasang?.let { p ->
                try {
                    pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString()
                } catch (e: Exception) {
                    p
                }
            } ?: "file APK"
            InfoKeamanan(
                paket = info.packageName,
                nama = pm.getApplicationLabel(app).toString(),
                sistem = app.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                pemasang = pemasang,
                namaPemasang = namaPemasang,
                adaIkon = pm.getLaunchIntentForPackage(info.packageName) != null,
                terakhirDipakai = pakai?.let { maxOf(it[info.packageName] ?: 0L, info.firstInstallTime) },
                izin = diberi.mapNotNull { PETA_IZIN[it] }.toSet(),
                khusus = khusus,
            )
        } catch (e: Exception) {
            null
        }
    }
}

fun bacaRam(ctx: Context): InfoRam {
    val mi = ActivityManager.MemoryInfo()
    ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(mi)
    return InfoRam(mi.totalMem, mi.availMem, mi.lowMemory)
}

/** Lama setiap aplikasi berjalan di latar dan tampil di layar dalam [HARI_LATAR] hari terakhir. Butuh akses penggunaan. */
fun bacaPakaiLatar(ctx: Context): List<PakaiLatar> {
    val pm = ctx.packageManager
    val sekarang = System.currentTimeMillis()
    val statistik = ctx.getSystemService(UsageStatsManager::class.java)
        .queryAndAggregateUsageStats(sekarang - HARI_LATAR * 24L * 3600 * 1000, sekarang)
    return statistik.values.mapNotNull { s ->
        try {
            val app = pm.getApplicationInfo(s.packageName, 0)
            PakaiLatar(
                paket = s.packageName,
                nama = pm.getApplicationLabel(app).toString(),
                sistem = app.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                latar = s.totalTimeForegroundServiceUsed,
                tampil = s.totalTimeVisible,
            )
        } catch (e: Exception) {
            null
        }
    }
}
