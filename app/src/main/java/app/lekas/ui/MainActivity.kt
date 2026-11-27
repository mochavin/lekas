package app.lekas.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.lekas.ui.theme.AccentColor
import app.lekas.ui.theme.Lekas
import app.lekas.ui.theme.LekasTheme
import app.lekas.ui.theme.SerifTitle
import app.lekas.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LekasTheme(ThemeMode.System, AccentColor.Brass) {
                Box(Modifier.fillMaxSize().background(Lekas.colors.bg), contentAlignment = Alignment.Center) {
                    Text("Lekas", style = SerifTitle, color = Lekas.colors.ink)
                }
            }
        }
    }
}
