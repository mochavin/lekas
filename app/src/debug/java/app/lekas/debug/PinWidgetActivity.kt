package app.lekas.debug

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import app.lekas.widget.LekasWidgetReceiver

/** Debug only: asks the launcher to pin the Lekas widget, so screenshots can be taken in CI. */
class PinWidgetActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        getSystemService(AppWidgetManager::class.java)
            .requestPinAppWidget(ComponentName(this, LekasWidgetReceiver::class.java), null, null)
        finish()
    }
}
