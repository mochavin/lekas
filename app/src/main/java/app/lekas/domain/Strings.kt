package app.lekas.domain

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import java.util.Locale

/**
 * Akses string resource dari kode non-UI (repository, notifikasi, widget).
 * Selalu membaca resource terbaru, jadi ikut bahasa aplikasi yang aktif.
 */
object Strings {
    private var app: Context? = null

    fun init(context: Context) {
        app = context.applicationContext
    }

    fun get(@StringRes id: Int, vararg args: Any): String = app?.getString(id, *args).orEmpty()

    fun plural(@PluralsRes id: Int, count: Int): String =
        app?.resources?.getQuantityString(id, count, count).orEmpty()

    val locale: Locale
        get() = app?.resources?.configuration?.locales?.get(0) ?: Locale.ENGLISH
}
