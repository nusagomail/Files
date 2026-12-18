package id.nusago.storage.hitung

/** Jenis file menurut ekstensinya. Urutan ini juga urutan warna di grafik. */
enum class Jenis(val label: String) {
    FOTO("Foto"),
    VIDEO("Video"),
    AUDIO("Audio"),
    DOKUMEN("Dokumen"),
    ARSIP("APK & arsip"),
    LAINNYA("File lainnya"),
}

private val EKSTENSI: Map<String, Jenis> = buildMap {
    listOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "dng", "raw", "avif", "svg", "tif", "tiff")
        .forEach { put(it, Jenis.FOTO) }
    listOf("mp4", "mkv", "3gp", "webm", "mov", "avi", "m4v", "ts", "flv", "wmv", "mpg", "mpeg")
        .forEach { put(it, Jenis.VIDEO) }
    listOf("mp3", "m4a", "aac", "opus", "ogg", "wav", "flac", "amr", "wma", "mid", "midi", "3ga", "oga")
        .forEach { put(it, Jenis.AUDIO) }
    listOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "txt", "rtf", "csv",
        "epub", "md", "json", "xml", "html", "htm",
    ).forEach { put(it, Jenis.DOKUMEN) }
    listOf("apk", "apks", "xapk", "apkm", "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "obb")
        .forEach { put(it, Jenis.ARSIP) }
}

fun ekstensi(nama: String): String {
    val titik = nama.lastIndexOf('.')
    return if (titik <= 0 || titik == nama.length - 1) "" else nama.substring(titik + 1).lowercase()
}

fun jenisDari(nama: String): Jenis = EKSTENSI[ekstensi(nama)] ?: Jenis.LAINNYA
