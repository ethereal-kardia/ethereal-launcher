package jp.kirin.ethereal

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    private val appsState = mutableStateOf<List<AppEntry>>(emptyList())
    private var homeResetState by mutableStateOf(0)
    private lateinit var widgetManager: WidgetHostManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetManager = WidgetHostManager(this)
        widgetManager.start()
        widgetManager.restore()
        enableEdgeToEdge()
        setContent {
            EtherealApp(
                apps = appsState.value,
                homeReset = homeResetState,
                activity = this,
                widgetManager = widgetManager
            )
        }
    }

    override fun onDestroy() {
        widgetManager.stop()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        appsState.value = AppRepository.load(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        homeResetState++
    }
}