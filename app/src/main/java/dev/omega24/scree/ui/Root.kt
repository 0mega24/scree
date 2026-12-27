package dev.omega24.scree.ui

import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import dev.omega24.scree.App
import dev.omega24.scree.Home
import dev.omega24.scree.Item
import dev.omega24.scree.LockService
import dev.omega24.scree.openShade
import dev.omega24.scree.searchUrl
import dev.omega24.scree.toggle
import kotlinx.coroutines.flow.Flow

private sealed interface Screen {
    data object Home : Screen
    data object Edit : Screen
    data object Apps : Screen
    data object Settings : Screen
}

/** What is open over a [Screen]. */
private sealed interface Over {
    data class AppMenu(val app: App, val y: Float) : Over
    data class HomeMenu(val y: Float) : Over
    data class Rename(val app: App) : Over
    data class ChooseGroup(val app: App) : Over
    data class NewGroup(val first: App?) : Over
    data class EditGroup(val uid: String) : Over
    data class NameGroup(val group: Item.Group) : Over
    data object AddApp : Over
    data object AddWidget : Over
}

@Composable
fun Root(home: Home, homePressed: Flow<Unit>, onAddWidget: (AppWidgetProviderInfo) -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var over by remember { mutableStateOf<Over?>(null) }
    var query by remember { mutableStateOf("") }
    var typing by remember { mutableStateOf(false) }
    var letter by remember { mutableStateOf<Char?>(null) }
    val list = rememberLazyListState()
    val entries = remember(home.visible) { entries(home.visible) }
    val letters = remember(entries) { entries.filterIsInstance<Entry.Header>().map { it.letter } }

    fun show(next: Screen) {
        focus.clearFocus()
        screen = next
        over = null
        query = ""
        typing = false
    }

    fun openApps() {
        show(Screen.Apps)
        list.requestScrollToItem(0)
        typing = true
    }

    fun open(app: App) {
        home.apps.open(app)
        show(Screen.Home)
    }

    fun openWeb() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(searchUrl(home.layout.searchUrl, query)))
        runCatching { context.startActivity(intent) }
        show(Screen.Home)
    }

    LaunchedEffect(homePressed) { homePressed.collect { show(Screen.Home) } }
    // On the home screen itself, back does nothing.
    BackHandler { if (over != null) over = null else show(Screen.Home) }

    CompositionLocalProvider(LocalTextSp provides home.layout.textSp) {
        val black = home.layout.black || screen != Screen.Home
        BoxWithConstraints(Modifier.fillMaxSize().background(if (black) Color.Black else Color.Transparent)) {
            when (screen) {
                Screen.Home -> HomeScreen(
                    home,
                    ::open,
                    onHold = { app, y -> over = Over.AppMenu(app, y) },
                    onHoldFree = { over = Over.HomeMenu(it) },
                    onUp = ::openApps,
                    onDown = { openShade(context) }
                )

                Screen.Edit -> EditScreen(
                    home,
                    onDone = { show(Screen.Home) },
                    onAddApp = { over = Over.AddApp },
                    onAddGroup = { over = Over.NewGroup(null) },
                    onAddWidget = { over = Over.AddWidget },
                    onOpenGroup = { over = Over.EditGroup(it.uid) }
                )

                Screen.Apps -> AppsScreen(
                    home,
                    entries,
                    list,
                    { letter },
                    query,
                    typing,
                    { query = it },
                    ::open,
                    onHold = { app, y ->
                        focus.clearFocus()
                        over = Over.AppMenu(app, y)
                    },
                    ::openWeb,
                    onClose = { show(Screen.Home) }
                )

                Screen.Settings -> SettingsScreen(home) { show(Screen.Home) }
            }
            if (screen == Screen.Home || (screen == Screen.Apps && query.isEmpty())) {
                val density = LocalDensity.current
                // Without the keyboard, which a touch on the strip closes.
                val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                val listHeight = constraints.maxHeight - bars.getTop(density) - bars.getBottom(density) -
                    with(density) { RowHeight.roundToPx() }
                // One strip over both screens, so a drag that starts on home goes on in the app list.
                Box(Modifier.fillMaxSize().safeDrawingPadding().padding(bottom = RowHeight), Alignment.BottomEnd) {
                    Strip(
                        letters,
                        onLetter = { next ->
                            letter = next
                            if (next != null) {
                                if (screen != Screen.Apps) show(Screen.Apps)
                                focus.clearFocus()
                                val rows = entries.count { it.letter == next } - 1
                                val free = listHeight - with(density) { (HeaderHeight + RowHeight * rows).roundToPx() }
                                // A negative offset leaves space above. A section taller than the screen starts at its top.
                                list.requestScrollToItem(
                                    entries.indexOfFirst { it.letter == next }.coerceAtLeast(0),
                                    -(free / 2).coerceAtLeast(0)
                                )
                            }
                        },
                        onDoubleTap = {
                            if (LockService.running != null) {
                                LockService.lock()
                            } else {
                                context.startActivity(LockService.settings)
                            }
                        },
                        onHold = { over = Over.HomeMenu(it) },
                        Modifier.width(StripWidth).fillMaxHeight()
                    )
                }
            }
            when (val top = over) {
                null -> Unit

                is Over.AppMenu -> Menu(
                    appActions(home, top.app, { over = it }) { show(Screen.Edit) },
                    top.y,
                    top.app.label
                ) { over = null }

                is Over.HomeMenu -> Menu(
                    listOf(
                        Action("Edit home") { show(Screen.Edit) },
                        Action("Wallpaper") {
                            runCatching {
                                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), null))
                            }
                        },
                        Action("Settings") { show(Screen.Settings) }
                    ),
                    top.y
                ) { over = null }

                is Over.Rename -> Prompt("Rename", top.app.label, { over = null }) {
                    home.change { rename(top.app.key, it) }
                    over = null
                }

                is Over.ChooseGroup -> Page("Groups", { over = null }) {
                    val groups = home.layout.items.filterIsInstance<Item.Group>()
                    items(groups.size) { i ->
                        val group = groups[i]
                        CheckRow(group.name, top.app.key in group.apps) {
                            home.change { replace(group.toggle(top.app.key)) }
                        }
                    }
                    item { TextRow("New group") { over = Over.NewGroup(top.app) } }
                }

                is Over.NewGroup -> Prompt("New group", "", { over = null }) { name ->
                    val group = Item.Group(
                        System.currentTimeMillis().toString(36),
                        name.trim(),
                        listOfNotNull(top.first?.key)
                    )
                    if (name.isNotBlank()) home.change { toggle(group) }
                    over = if (name.isBlank() || top.first != null) null else Over.EditGroup(group.uid)
                }

                is Over.EditGroup -> {
                    val group = home.layout.items.firstOrNull { it is Item.Group && it.uid == top.uid } as? Item.Group
                    if (group != null) {
                        Page(group.name, { over = null }) {
                            item { TextRow("Rename group") { over = Over.NameGroup(group) } }
                            items(home.visible.size, { home.visible[it].key }) { i ->
                                val app = home.visible[i]
                                CheckRow(app.label, app.key in group.apps, { AppIcon(home.apps, app, IconSize) }) {
                                    home.change { replace(group.toggle(app.key)) }
                                }
                            }
                        }
                    }
                }

                is Over.NameGroup -> Prompt("Rename group", top.group.name, { over = Over.EditGroup(top.group.uid) }) {
                    if (it.isNotBlank()) home.change { replace(top.group.copy(name = it.trim())) }
                    over = Over.EditGroup(top.group.uid)
                }

                Over.AddApp -> Page("Apps on home", { over = null }) {
                    items(home.visible.size, { home.visible[it].key }) { i ->
                        val app = home.visible[i]
                        val pin = Item.Pin(app.key)
                        CheckRow(app.label, pin in home.layout.items, { AppIcon(home.apps, app, IconSize) }) {
                            home.change { toggle(pin) }
                        }
                    }
                }

                Over.AddWidget -> {
                    val widgets = remember { home.widgets.available() }
                    Page("Add widget", { over = null }) {
                        if (Item.Clock !in home.layout.items) {
                            item {
                                TextRow("Scree: Clock") {
                                    home.change { copy(items = listOf(Item.Clock) + items) }
                                    over = null
                                }
                            }
                        }
                        items(widgets.size) { i ->
                            TextRow(widgets[i].first) {
                                over = null
                                onAddWidget(widgets[i].second)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun appActions(home: Home, app: App, open: (Over) -> Unit, onEdit: () -> Unit): List<Action> {
    val pin = Item.Pin(app.key)
    val shortcuts = home.apps.shortcuts(app).map { s ->
        Action((s.shortLabel ?: s.id).toString()) { home.apps.open(s) }
    }
    val pinned = pin in home.layout.items
    return shortcuts + listOfNotNull(
        Action(if (pinned) "Remove from home" else "Add to home") { home.change { toggle(pin) } },
        Action("Edit home", onEdit).takeIf { pinned },
        Action("Groups") { open(Over.ChooseGroup(app)) },
        Action("Rename") { open(Over.Rename(app)) },
        Action("Hide") { home.change { hide(app.key) } },
        Action("App info") { home.apps.openInfo(app) },
        Action("Uninstall") { home.apps.uninstall(app) }
    )
}
