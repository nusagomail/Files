package id.nusago.storage.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Palet kategori: urutan tetap (tidak diputar), sudah divalidasi untuk buta warna di mode terang dan gelap.
private val KATEGORI_TERANG = listOf(
    Color(0xFF257DE0), Color(0xFFF47230), Color(0xFF00B894), Color(0xFFF2A600),
    Color(0xFFEE7FAC), Color(0xFF008A17), Color(0xFF6A4CE2), Color(0xFFEC4647),
)
private val KATEGORI_GELAP = listOf(
    Color(0xFF338CED), Color(0xFFE76624), Color(0xFF00A888), Color(0xFFD28E05),
    Color(0xFFE24D8B), Color(0xFF0AAC23), Color(0xFF9887EF), Color(0xFFEB6263),
)

/** Warna slot kategori; -1 = abu-abu netral (sistem, file di luar folder). */
@Composable
@ReadOnlyComposable
fun warnaKategori(slot: Int): Color {
    val gelap = isSystemInDarkTheme()
    if (slot < 0) return if (gelap) Color(0xFF6B6B6B) else Color(0xFFB4B4B4)
    return (if (gelap) KATEGORI_GELAP else KATEGORI_TERANG)[slot % KATEGORI_TERANG.size]
}

private val Teal = Color(0xFF0F766E)

@Composable
fun TemaAplikasi(isi: @Composable () -> Unit) {
    val gelap = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val skema = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (gelap) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        gelap -> darkColorScheme(primary = Color(0xFF5EEAD4))
        else -> lightColorScheme(primary = Teal)
    }
    MaterialTheme(colorScheme = skema, content = isi)
}
