package app.lekas.ui.theme

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import app.lekas.R

/**
 * Satu-satunya tempat warna aksen didefinisikan: [light] untuk tema terang, [dark] untuk tema gelap.
 * Menambah atau mengubah warna cukup di sini; pilihan di Pengaturan, aplikasi, dan widget
 * otomatis ikut.
 */
enum class AccentColor(@StringRes val label: Int, val light: Color, val dark: Color) {
    Brass(R.string.accent_brass, Color(0xFF9C7A45), Color(0xFFCDAA70)),
    Sage(R.string.accent_sage, Color(0xFF5F7A5B), Color(0xFF9DB894)),
    Navy(R.string.accent_navy, Color(0xFF3E5C86), Color(0xFF8FA9D4)),
    Terracotta(R.string.accent_terracotta, Color(0xFFB05A3C), Color(0xFFE0917A)),
    Plum(R.string.accent_plum, Color(0xFF7A4E73), Color(0xFFC49ABC)),
    Mono(R.string.accent_mono, Color(0xFF1B1B1A), Color(0xFFEDEBE6)),
}
