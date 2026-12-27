package dev.omega24.scree

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** An app that can be started. [key] stays the same over updates and tells work and personal copies apart. */
class App(val key: String, val label: String, val info: LauncherActivityInfo) {
    val component: ComponentName get() = info.componentName
    val user: UserHandle get() = info.user
    val folded = fold(label)
    val letter = letterOf(folded)

    fun named(name: String) = App(key, name, info)
}

/** The installed apps, their icons and what you can do with them. */
class Apps(private val context: Context, private val scope: CoroutineScope) {
    private val launcher = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val icons = LruCache<String, ImageBitmap>(400)

    // One reload at a time, so an old result never replaces a newer one.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val loader = Dispatchers.IO.limitedParallelism(1)
    private var pack: IconPack? = null

    var installed by mutableStateOf<List<App>>(emptyList())
        private set

    /** Goes up when icons can look different, so that rows load them again. */
    var iconEpoch by mutableIntStateOf(0)
        private set

    init {
        launcher.registerCallback(object : LauncherApps.Callback() {
            override fun onPackageAdded(name: String, user: UserHandle) = reload()
            override fun onPackageRemoved(name: String, user: UserHandle) = reload()
            override fun onPackageChanged(name: String, user: UserHandle) = reload()
            override fun onPackagesAvailable(names: Array<String>, user: UserHandle, replacing: Boolean) = reload()
            override fun onPackagesUnavailable(names: Array<String>, user: UserHandle, replacing: Boolean) = reload()
        })
    }

    fun reload() {
        scope.launch {
            installed = withContext(loader) {
                users.userProfiles.flatMap { user ->
                    val serial = users.getSerialNumberForUser(user)
                    launcher.getActivityList(null, user).map {
                        App("${it.componentName.flattenToString()}#$serial", it.label.toString(), it)
                    }
                }.filter { it.component.packageName != context.packageName }
            }
            refreshIcons()
        }
    }

    fun usePack(packageName: String?) {
        scope.launch {
            pack = withContext(loader) {
                packageName?.let { name ->
                    runCatching { IconPack(context, name) }
                        .onFailure { Log.w(TAG, "icon pack $name cannot be read", it) }.getOrNull()
                }
            }
            refreshIcons()
        }
    }

    private fun refreshIcons() {
        icons.evictAll()
        iconEpoch++
    }

    fun cachedIcon(app: App, px: Int): ImageBitmap? = icons["${app.key}@$px"]

    suspend fun icon(app: App, px: Int): ImageBitmap {
        cachedIcon(app, px)?.let { return it }
        val pack = pack
        val bitmap = withContext(Dispatchers.IO) {
            val drawable = pack?.icon(app.component)
                ?.let { context.packageManager.getUserBadgedIcon(it, app.user) } ?: app.info.getBadgedIcon(0)
            Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also {
                drawable.setBounds(0, 0, px, px)
                drawable.draw(Canvas(it))
            }.asImageBitmap()
        }
        if (pack === this.pack) icons.put("${app.key}@$px", bitmap)
        return bitmap
    }

    fun open(app: App) = attempt {
        launcher.startMainActivity(app.component, app.user, null, instant())
    }

    fun openInfo(app: App) = attempt { launcher.startAppDetailsActivity(app.component, app.user, null, null) }

    fun uninstall(app: App) = attempt {
        context.startActivity(
            Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.component.packageName, null))
                .putExtra(Intent.EXTRA_USER, app.user)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /** The app's own actions. Android gives them to the default home app only. */
    fun shortcuts(app: App): List<ShortcutInfo> {
        if (!launcher.hasShortcutHostPermission()) return emptyList()
        val query = LauncherApps.ShortcutQuery().setActivity(app.component).setQueryFlags(
            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
        )
        // Throws while the phone or the work profile is locked.
        return runCatching { launcher.getShortcuts(query, app.user) }.getOrNull().orEmpty()
            .filter { it.isEnabled }.sortedBy { it.rank }.take(4)
    }

    fun open(shortcut: ShortcutInfo) = attempt { launcher.startShortcut(shortcut, null, instant()) }

    private fun instant() = ActivityOptions.makeCustomAnimation(context, 0, 0).toBundle()

    // An app can be gone or suspended between the tap and the start.
    private fun attempt(start: () -> Unit) {
        runCatching(start).onFailure { Log.w(TAG, "start failed", it) }
    }
}

const val TAG = "scree"
