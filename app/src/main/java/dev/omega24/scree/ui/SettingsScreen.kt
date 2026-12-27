package dev.omega24.scree.ui

import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import dev.omega24.scree.Home
import dev.omega24.scree.Layout
import dev.omega24.scree.LockService
import dev.omega24.scree.Notifications
import dev.omega24.scree.TAG
import dev.omega24.scree.encode
import dev.omega24.scree.iconPacks

private enum class Choice { Icons, Search, Hidden }

@Composable
fun SettingsScreen(home: Home, onDone: () -> Unit) {
    val context = LocalContext.current
    val layout = home.layout
    val packs = remember { iconPacks(context) }
    var choice by remember { mutableStateOf<Choice?>(null) }
    val close = { choice = null }

    fun tell(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    /** Runs a file action and says how it went. */
    fun file(uri: Uri?, done: String, failed: String, action: (Uri) -> Unit) {
        if (uri == null) return
        runCatching { action(uri) }.onSuccess { tell(done) }.onFailure {
            Log.w(TAG, failed, it)
            tell(failed)
        }
    }
    val backUp = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        file(uri, "Backed up", "Backup failed") {
            checkNotNull(context.contentResolver.openOutputStream(it, "wt")).use { out ->
                out.write(encode(home.layout).encodeToByteArray())
            }
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        file(uri, "Restored", "Not a Scree backup") {
            home.restore(
                checkNotNull(context.contentResolver.openInputStream(it)).use { s ->
                    s.readBytes().decodeToString()
                }
            )
        }
    }
    val isHome = context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)

    Page("Settings", onDone) {
        item {
            TextRow("Icons", packs.firstOrNull { it.first == layout.iconPack }?.second ?: "System") {
                choice =
                    Choice.Icons
            }
        }
        item {
            val at = Layout.TEXT_SIZES.indexOf(layout.textSp)
            TextRow("Text size", listOf("Small", "Medium", "Large").getOrElse(at) { "${layout.textSp}" }) {
                home.change { copy(textSp = Layout.TEXT_SIZES[(at + 1) % Layout.TEXT_SIZES.size]) }
            }
        }
        item {
            TextRow("Background", if (layout.black) "Black" else "Wallpaper") { home.change { copy(black = !black) } }
        }
        item {
            val allowed = Notifications.allowed(context)
            TextRow(
                "Notification counts",
                if (!allowed) {
                    "Needs access"
                } else if (layout.counts) {
                    "On"
                } else {
                    "Off"
                }
            ) {
                if (allowed) home.change { copy(counts = !counts) } else context.startActivity(Notifications.settings)
            }
        }
        item {
            TextRow("Double tap to lock", if (LockService.running != null) "On" else "Off") {
                context.startActivity(LockService.settings)
            }
        }
        item {
            TextRow("Web search", Uri.parse(layout.searchUrl).host ?: layout.searchUrl) { choice = Choice.Search }
        }
        item { TextRow("Hidden apps", "${layout.hidden.size}") { choice = Choice.Hidden } }
        item {
            TextRow("Default home app", if (isHome) "Yes" else "No") {
                context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            }
        }
        item { TextRow("Back up") { backUp.launch("scree.json") } }
        item {
            TextRow("Restore") { restore.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
        }
    }

    if (choice != null) BackHandler(onBack = close)
    when (choice) {
        null -> Unit

        Choice.Icons -> Page("Icons", close) {
            item { CheckRow("System", layout.iconPack == null) { home.change { copy(iconPack = null) } } }
            items(packs.size) { i ->
                CheckRow(packs[i].second, layout.iconPack == packs[i].first) {
                    home.change { copy(iconPack = packs[i].first) }
                }
            }
        }

        Choice.Search -> Prompt("Web search, %s is the query", layout.searchUrl, close) {
            home.change { copy(searchUrl = it.trim().ifEmpty { Layout.DEFAULT_SEARCH_URL }) }
            close()
        }

        Choice.Hidden -> Page("Hidden apps", close) {
            items(home.named.size, { home.named[it].key }) { i ->
                val app = home.named[i]
                CheckRow(app.label, app.key in layout.hidden) {
                    home.change { if (app.key in hidden) copy(hidden = hidden - app.key) else hide(app.key) }
                }
            }
        }
    }
}

/** A [TextRow] with a check mark when [on]. */
@Composable
fun CheckRow(text: String, on: Boolean, start: @Composable RowScope.() -> Unit = {}, onTap: () -> Unit) =
    Box(Modifier.semantics(mergeDescendants = true) { toggleableState = ToggleableState(on) }) {
        TextRow(text, start = start, end = { if (on) Mark(Glyph.Check, color = White) }, onTap = onTap)
    }
