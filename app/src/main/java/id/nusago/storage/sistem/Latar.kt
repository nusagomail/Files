package id.nusago.storage.sistem

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import id.nusago.storage.MainActivity
import id.nusago.storage.R

/**
 * Menjaga pekerjaan panjang (cari duplikat, foto & video kembar, kompres video) tetap jalan saat layar mati atau
 * pindah aplikasi. Tanpa ini Android membekukan atau menutup aplikasi di latar, dan pencarian berhenti di tengah.
 * Pekerjaannya sendiri tetap di ViewModel; layanan ini hanya menandai aplikasi sedang bekerja (notifikasi berjalan)
 * dan menahan CPU tetap hidup. Tidak ada yang dikirim ke luar HP.
 */
class LayananLatar : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            startForeground(ID, notifikasi(this, intent?.getStringExtra(TEKS) ?: "Sedang bekerja…", 0, 0), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } catch (e: IllegalStateException) {
            // Ditolak Android (mis. jatah layanan latar hari ini habis): pekerjaan tetap jalan selama aplikasi terbuka.
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (!tampil { stopSelf(startId) }) return START_NOT_STICKY
        if (kunci == null) {
            kunci = (getSystemService(POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "files:latar")
                .apply { acquire(3 * 60 * 60 * 1000L) } // paling lama 3 jam
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        kunci?.takeIf { it.isHeld }?.release()
        kunci = null
        lupakan()
        super.onDestroy()
    }

    // Android 15+: batas waktu layanan sinkronisasi data habis; berhenti dengan rapi.
    override fun onTimeout(startId: Int, fgsType: Int) {
        lupakan()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        private const val ID = 7
        private const val KANAL = "latar"
        private const val TEKS = "teks"
        private var kunci: PowerManager.WakeLock? = null
        private val aktif = mutableSetOf<String>()

        /**
         * Menghentikan layanan yang sedang tampil; null selama layanan belum sempat (atau tidak lagi) tampil. Memakai
         * stopSelf(startId), bukan stopService: Android menutup paksa aplikasi yang menghentikan layanannya sebelum
         * startForeground() dipanggil, dan stopSelf(startId) diabaikan bila masih ada permintaan mulai yang lebih baru.
         */
        private var hentikan: (() -> Unit)? = null

        /** Dipanggil setelah startForeground(). Bila semua pekerjaan sudah selesai duluan, langsung berhenti (false). */
        @Synchronized private fun tampil(henti: () -> Unit): Boolean {
            if (aktif.isEmpty()) henti() else hentikan = henti
            return aktif.isNotEmpty()
        }

        @Synchronized private fun lupakan() {
            hentikan = null
        }

        /** Mulai pekerjaan [nama]; layanan berjalan selama masih ada pekerjaan yang aktif. */
        @Synchronized fun mulai(ctx: Context, nama: String, teks: String) {
            aktif += nama
            runCatching {
                ctx.startForegroundService(Intent(ctx, LayananLatar::class.java).putExtra(TEKS, teks))
            }
        }

        /** Memperbarui teks dan kemajuan di notifikasi, hanya selama layanannya tampil agar notifikasi tidak tertinggal. */
        @Synchronized fun kabar(ctx: Context, teks: String, n: Long, total: Long) {
            if (hentikan == null) return
            runCatching { ctx.getSystemService(NotificationManager::class.java).notify(ID, notifikasi(ctx, teks, n, total)) }
        }

        @Synchronized fun selesai(ctx: Context, nama: String) {
            aktif -= nama
            if (aktif.isNotEmpty()) return
            hentikan?.invoke()
            hentikan = null
            runCatching { ctx.getSystemService(NotificationManager::class.java).cancel(ID) }
        }

        private fun notifikasi(ctx: Context, teks: String, n: Long, total: Long): Notification {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(KANAL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(KANAL, "Pekerjaan berjalan", NotificationManager.IMPORTANCE_LOW).apply {
                        description = "Cari duplikat dan kompres video tetap jalan saat layar mati"
                        setShowBadge(false)
                    },
                )
            }
            val buka = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val skala = if (total > Int.MAX_VALUE) total / Int.MAX_VALUE + 1 else 1
            return Notification.Builder(ctx, KANAL)
                .setSmallIcon(R.drawable.ikon_notifikasi)
                .setContentTitle("Files")
                .setContentText(teks)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(buka)
                .apply { if (total > 0) setProgress((total / skala).toInt(), (n / skala).toInt(), false) }
                .build()
        }
    }
}
