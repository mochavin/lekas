package app.lekas.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Satu-satunya tempat warna aksen didefinisikan: [light] untuk tema terang, [dark] untuk tema gelap.
 * Menambah atau mengubah warna cukup di sini; pilihan di Pengaturan, aplikasi, dan widget
 * otomatis ikut.
 */
enum class AccentColor(val label: String, val light: Color, val dark: Color) {
    Brass("Kuningan", Color(0xFF9C7A45), Color(0xFFCDAA70)),
    Sage("Sage", Color(0xFF5F7A5B), Color(0xFF9DB894)),
    Navy("Biru tua", Color(0xFF3E5C86), Color(0xFF8FA9D4)),
    Terracotta("Terakota", Color(0xFFB05A3C), Color(0xFFE0917A)),
    Plum("Plum", Color(0xFF7A4E73), Color(0xFFC49ABC)),
    Mono("Monokrom", Color(0xFF1B1B1A), Color(0xFFEDEBE6)),
}
