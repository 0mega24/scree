package dev.omega24.scree

import android.app.Application
import android.content.pm.PackageManager
import android.util.AtomicFile
import android.util.Log
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ScreeApp : Application() {
    /** Lives as long as the process, so the home screen is ready when the activity is made again. */
    val home by lazy { Home(this, MainScope()) }
}

/** The state of the home screen. Use it on the main thread. */
class Home(private val app: Application, scope: CoroutineScope) {
    private val file = AtomicFile(File(app.filesDir, "layout.json"))
    private val unreadable = File(app.filesDir, "layout.bad.json")
    private val saves = Channel<Layout>(Channel.CONFLATED)

    val apps = Apps(app, scope)
    val widgets = Widgets(app)
    val packages: PackageManager = app.packageManager

    var layout by mutableStateOf(Layout())
        private set

    /** Visible apps with their custom names, A to Z. */
    val visible: List<App> by derivedStateOf { named.filter { it.key !in layout.hidden } }

    /** All apps with their custom names, A to Z. */
    val named: List<App> by derivedStateOf {
        apps.installed.map { a -> layout.names[a.key]?.let(a::named) ?: a }
            .sortedWith(compareBy({ it.letter != '#' }, { it.folded }))
    }
    val byKey: Map<String, App> by derivedStateOf { visible.associateBy { it.key } }

    init {
        load()
        apps.reload()
        apps.usePack(layout.iconPack)
        scope.launch { for (next in saves) withContext(Dispatchers.IO) { save(next) } }
    }

    fun change(edit: Layout.() -> Layout) {
        val old = layout
        layout = old.edit()
        (old.widgetIds - layout.widgetIds).forEach(widgets::delete)
        if (old.iconPack != layout.iconPack) apps.usePack(layout.iconPack)
        saves.trySend(layout)
    }

    /** Replaces the layout with a backup. Widgets that this install does not have are left out. */
    fun restore(text: String) {
        val backup = decode(text)
        val mine = widgets.host.appWidgetIds.toSet()
        change { backup.copy(items = backup.items.filter { it !is Item.Widget || it.widgetId in mine }) }
    }

    private fun load() {
        if (!file.baseFile.exists()) return
        runCatching { decode(file.readFully().decodeToString()) }
            .onSuccess {
                layout = it
                // An unreadable layout still names its widgets, so nothing is freed until the user deals with it.
                if (!unreadable.exists()) widgets.deleteExcept(it.widgetIds)
            }
            .onFailure {
                // Keep the file and the widgets: the user's setup must survive a bug here.
                Log.e(TAG, "layout.json cannot be read, moved to layout.bad.json", it)
                file.baseFile.renameTo(unreadable)
            }
    }

    private fun save(layout: Layout) {
        val out = file.startWrite()
        runCatching { out.write(encode(layout).encodeToByteArray()) }
            .onSuccess { file.finishWrite(out) }
            .onFailure {
                file.failWrite(out)
                Log.e(TAG, "layout not saved", it)
            }
    }
}
