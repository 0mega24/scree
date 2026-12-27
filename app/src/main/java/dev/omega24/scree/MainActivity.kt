package dev.omega24.scree

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.runtime.CompositionLocalProvider
import dev.omega24.scree.ui.Root
import kotlinx.coroutines.flow.MutableSharedFlow

class MainActivity : ComponentActivity() {
    private val home get() = (application as ScreeApp).home
    private val homePressed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** The widget id that waits for the user's permission or for its setup screen. */
    private var pending = AppWidgetManager.INVALID_APPWIDGET_ID

    private val askToBind = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) setUpWidget() else dropWidget()
    }

    @OptIn(ExperimentalFoundationApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        window.isNavigationBarContrastEnforced = false
        // Compose 1.7 crashes when a list goes away during a long screenshot.
        window.decorView.scrollCaptureHint = View.SCROLL_CAPTURE_HINT_EXCLUDE_DESCENDANTS
        savedInstanceState?.let { pending = it.getInt(PENDING, pending) }
        setContent {
            // The stretch effect would take the drags that open search and the shade.
            CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                Root(home, homePressed, ::addWidget)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        home.widgets.host.startListening()
    }

    override fun onStop() {
        super.onStop()
        home.widgets.host.stopListening()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) homePressed.tryEmit(Unit)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(PENDING, pending)
    }

    private fun addWidget(provider: AppWidgetProviderInfo) {
        pending = home.widgets.host.allocateAppWidgetId()
        if (home.widgets.bind(pending, provider)) return setUpWidget()
        askToBind.launch(
            Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, provider.profile)
        )
    }

    private fun setUpWidget() {
        if (!home.widgets.needsSetup(pending)) return keepWidget()
        runCatching { home.widgets.host.startAppWidgetConfigureActivityForResult(this, pending, 0, SETUP, null) }
            .onFailure {
                Log.w(TAG, "widget setup did not open", it)
                keepWidget()
            }
    }

    // The widget host can start setup screens only through this older result call.
    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == SETUP) if (resultCode == RESULT_OK) keepWidget() else dropWidget()
    }

    private fun keepWidget() {
        val widget = Item.Widget(pending, home.widgets.defaultHeight(pending))
        home.change { copy(items = listOf(widget) + items) }
        pending = AppWidgetManager.INVALID_APPWIDGET_ID
    }

    private fun dropWidget() {
        home.widgets.delete(pending)
        pending = AppWidgetManager.INVALID_APPWIDGET_ID
    }

    private companion object {
        const val SETUP = 1
        const val PENDING = "pending_widget"
    }
}
