package dev.omega24.scree.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Paint
import android.os.BatteryManager
import android.provider.AlarmClock
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import dev.omega24.scree.App
import dev.omega24.scree.Home
import dev.omega24.scree.Item
import dev.omega24.scree.Notifications
import dev.omega24.scree.WIDGET_HEIGHTS
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(
    home: Home,
    onOpen: (App) -> Unit,
    onHold: (App, Float) -> Unit,
    onHoldFree: (Float) -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit
) = Column(Modifier.fillMaxSize().safeDrawingPadding()) {
    var openGroup by remember { mutableStateOf<String?>(null) }
    LazyColumn(
        Modifier.weight(1f).nestedScroll(rememberPull(onUp, onDown)).fadeEnds(),
        contentPadding = PaddingValues(vertical = 20.dp)
    ) {
        itemsIndexed(home.layout.items, { _, item -> item.id }) { _, item ->
            when (item) {
                Item.Clock -> Clock()

                is Item.Widget -> WidgetBox(home, item)

                is Item.Pin -> home.byKey[item.key]?.let { app ->
                    AppRow(home, app, { onOpen(app) }) { onHold(app, it) }
                }

                is Item.Group -> {
                    val open = openGroup == item.uid
                    val apps = item.apps.mapNotNull(home.byKey::get)
                    Column {
                        GroupRow(home, item, apps, open, onHoldFree) { openGroup = if (open) null else item.uid }
                        if (open) {
                            apps.forEach {
                                AppRow(home, it, { onOpen(it) }, inGroup = true) { y -> onHold(it, y) }
                            }
                        }
                    }
                }
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().height(RowHeight).padding(horizontal = Inset).press(onHoldFree, onUp).padding(
            start =
                Side - Inset + 12.dp
        ),
        Arrangement.spacedBy(IconGap + 12.dp),
        Alignment.CenterVertically
    ) {
        Mark(Glyph.Search)
        Label("Search all apps", color = Grey)
    }
}

/** An app to tap. The row always ends at the strip, however short the name is. */
@Composable
fun AppRow(home: Home, app: App, onOpen: () -> Unit, inGroup: Boolean = false, onHold: (Float) -> Unit) = Row(
    Modifier.fillMaxWidth().padding(end = StripWidth).heightIn(min = if (inGroup) 48.dp else RowHeight)
        .padding(start = Inset).press(onHold, onOpen)
        .padding(start = if (inGroup) Side + IconSize + IconGap - Inset else Side - Inset),
    Arrangement.spacedBy(if (inGroup) 16.dp else IconGap),
    Alignment.CenterVertically
) {
    AppIcon(home.apps, app, if (inGroup) 30.dp else IconSize)
    Row(Modifier.weight(1f), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Label(app.label, Modifier.weight(1f, fill = false))
        Count(if (home.layout.counts) countOf(app) else 0)
    }
}

private fun countOf(app: App) = Notifications.counts[app.component.packageName to app.user] ?: 0

@Composable
private fun Count(count: Int) {
    if (count > 0) Label("$count", Modifier.semantics { contentDescription = "$count notifications" }, Grey, 0.85f)
}

@Composable
private fun GroupRow(
    home: Home,
    group: Item.Group,
    apps: List<App>,
    open: Boolean,
    onHold: (Float) -> Unit,
    onTap: () -> Unit
) = Row(
    Modifier.fillMaxWidth().padding(end = StripWidth).heightIn(min = RowHeight).padding(start = Inset)
        .press(onHold, onTap).padding(start = Side - Inset),
    Arrangement.spacedBy(IconGap),
    Alignment.CenterVertically
) {
    GroupIcon(home, apps)
    Row(Modifier.weight(1f), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Label(group.name, Modifier.weight(1f, fill = false))
        if (!open && home.layout.counts) Count(apps.sumOf(::countOf))
        Mark(if (open) Glyph.Opened else Glyph.Open, 14.dp)
    }
}

/** The first four apps of a group, in the space of one icon. */
@Composable
private fun GroupIcon(home: Home, apps: List<App>) = Column(
    Modifier.size(IconSize).background(Pressed, CircleShape),
    Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    Alignment.CenterHorizontally
) {
    apps.take(4).chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { pair.forEach { AppIcon(home.apps, it, 13.dp) } }
    }
}

/** Swipes that the list does not use itself: up past its end and down past its start. */
@Composable
fun rememberPull(onUp: () -> Unit, onDown: () -> Unit): NestedScrollConnection {
    val up by rememberUpdatedState(onUp)
    val down by rememberUpdatedState(onDown)
    val enough = with(LocalDensity.current) { 56.dp.toPx() }
    return remember(enough) {
        object : NestedScrollConnection {
            private var pulled = 0f

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) pulled += available.y
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val distance = pulled
                pulled = 0f
                if (distance < -enough) up()
                if (distance > enough) down()
                return Velocity.Zero
            }
        }
    }
}

@Composable
private fun Clock() {
    val context = LocalContext.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var battery by remember { mutableIntStateOf(0) }
    var charging by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                now = LocalDateTime.now()
                if (intent.action == Intent.ACTION_BATTERY_CHANGED) {
                    val full = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    battery = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / full
                    charging = intent.getIntExtra(BatteryManager.EXTRA_STATUS, 0) ==
                        BatteryManager.BATTERY_STATUS_CHARGING
                }
            }
        }
        val events = listOf(
            Intent.ACTION_TIME_TICK,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_BATTERY_CHANGED
        )
        context.registerReceiver(receiver, IntentFilter().apply { events.forEach(::addAction) })
        onDispose { context.unregisterReceiver(receiver) }
    }
    val timeFormat = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    val dateFormat = remember {
        DateFormat.getBestDateTimePattern(context.resources.configuration.locales[0], "EEEEMMMd")
    }
    val time = now.format(DateTimeFormatter.ofPattern(timeFormat))
    val date = now.format(DateTimeFormatter.ofPattern(dateFormat))
    val text = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }

    fun open(action: String) = runCatching { context.startActivity(Intent(action)) }

    Box(Modifier.fillMaxWidth().height(190.dp), Alignment.Center) {
        Canvas(Modifier.size(174.dp)) {
            // The battery level grows from the top down both sides, and brightens on its way.
            rotate(-90f) {
                val width = 3.8.dp.toPx()
                drawArc(
                    Brush.sweepGradient(0f to Color.Black, 0.28f to White, 0.72f to White, 1f to Color.Black),
                    -1.8f * battery,
                    3.6f * battery,
                    false,
                    Offset(width / 2, width / 2),
                    Size(size.width - width, size.height - width),
                    style = Stroke(width)
                )
            }
            text.color = android.graphics.Color.WHITE
            text.setShadowLayer(1.5.dp.toPx(), 0f, 0f, android.graphics.Color.WHITE)
            val canvas = drawContext.canvas.nativeCanvas

            fun write(line: String, height: Dp, baseline: Dp) {
                text.textSize = height.toPx()
                canvas.drawText(line, center.x, center.y + baseline.toPx(), text)
            }
            write(time, 42.2.dp, 0.dp)
            write(date, 15.8.dp, 18.3.dp)
            write("$battery%", 20.2.dp, 58.5.dp)
            if (charging) {
                val bolt = android.graphics.Path()
                Bolt.forEachIndexed { i, (x, y) ->
                    val to = Offset(center.x + x.dp.toPx(), center.y + y.dp.toPx())
                    if (i == 0) bolt.moveTo(to.x, to.y) else bolt.lineTo(to.x, to.y)
                }
                bolt.close()
                canvas.drawPath(bolt, text)
            }
        }
        Column(Modifier.size(174.dp).clip(CircleShape)) {
            val state = if (charging) "Battery $battery%, charging" else "Battery $battery%"
            ClockHalf("$time, $date", 1.1f) { open(AlarmClock.ACTION_SHOW_ALARMS) }
            ClockHalf(state, 0.9f) { open(Intent.ACTION_POWER_USAGE_SUMMARY) }
        }
    }
}

/** Corners of the charging mark, in dp from the center of the clock. */
private val Bolt = listOf(
    -1.9f to -65f,
    6.3f to -65f,
    2.7f to -56.4f,
    6.7f to -56.4f,
    -6.3f to -42.1f,
    -1.9f to -53.7f,
    -6.3f to -53.7f
)

@Composable
private fun ColumnScope.ClockHalf(label: String, weight: Float, onTap: () -> Unit) = Box(
    Modifier.fillMaxWidth().weight(weight).clickable(null, null, role = Role.Button, onClick = onTap)
        .semantics { contentDescription = label }
)

@Composable
private fun WidgetBox(home: Home, item: Item.Widget) =
    BoxWithConstraints(Modifier.fillMaxWidth().height(item.heightDp.dp).padding(horizontal = 12.dp)) {
        val width = maxWidth.value
        val view = remember(item.widgetId) { home.widgets.view(item.widgetId) }
        if (view == null) {
            Label("This widget's app is gone", Modifier.align(Alignment.Center), Grey)
        } else {
            AndroidView({ view }, Modifier.fillMaxSize()) { home.widgets.resize(it, width, item.heightDp.toFloat()) }
        }
    }

/** The home screen with handles. Everything on it can be moved and removed here. */
@Composable
fun EditScreen(
    home: Home,
    onDone: () -> Unit,
    onAddApp: () -> Unit,
    onAddGroup: () -> Unit,
    onAddWidget: () -> Unit,
    onOpenGroup: (Item.Group) -> Unit
) = Column(Modifier.fillMaxSize().safeDrawingPadding()) {
    val list = rememberLazyListState()
    TitleBar("Edit home", onDone)
    LazyColumn(Modifier.weight(1f), list) {
        itemsIndexed(home.layout.items, { _, item -> item.id }) { _, item ->
            EditRow(home, list, item, onOpenGroup)
        }
    }
    Row(Modifier.fillMaxWidth().height(RowHeight).padding(horizontal = Inset), Arrangement.SpaceBetween) {
        listOf("+ App" to onAddApp, "+ Group" to onAddGroup, "+ Widget" to onAddWidget).forEach { (name, add) ->
            Box(Modifier.heightIn(min = 48.dp).press(onTap = add).padding(horizontal = 16.dp), Alignment.Center) {
                Label(name)
            }
        }
    }
}

@Composable
private fun EditRow(home: Home, list: LazyListState, item: Item, onOpenGroup: (Item.Group) -> Unit) {
    var offset by remember { mutableFloatStateOf(0f) }
    var dragged by remember { mutableStateOf(false) }

    fun step(by: Int): Boolean {
        val from = home.layout.items.indexOfFirst { it.id == item.id }
        val to = from + by
        if (to !in home.layout.items.indices) return false
        // The list follows its first visible row by key. Hold the position, not the row.
        list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        home.change { move(from, to) }
        return true
    }

    fun drag(by: Float) {
        offset += by
        val rows = list.layoutInfo.visibleItemsInfo
        val me = rows.firstOrNull { it.key == item.id } ?: return
        val next = rows.firstOrNull { it.index == me.index + 1 }
        val previous = rows.firstOrNull { it.index == me.index - 1 }
        if (next != null && offset > next.size / 2f && step(1)) {
            offset -= next.size
        } else if (previous != null && -offset > previous.size / 2f && step(-1)) {
            offset += previous.size
        }
    }

    val app = (item as? Item.Pin)?.let { home.byKey[it.key] }
    val name = when (item) {
        Item.Clock -> "Clock"

        is Item.Pin -> app?.label ?: "Hidden or removed app"

        is Item.Group -> item.name

        is Item.Widget -> remember(item.widgetId) {
            home.widgets.info(item.widgetId)?.loadLabel(home.packages) ?: "Widget without an app"
        }
    }
    Row(
        Modifier.zIndex(if (dragged) 1f else 0f).graphicsLayer { translationY = offset }.fillMaxWidth()
            .heightIn(min = RowHeight).padding(horizontal = Inset),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(48.dp)
                .semantics {
                    contentDescription = "Move $name"
                    customActions = listOf(
                        CustomAccessibilityAction("Move up") { step(-1) },
                        CustomAccessibilityAction("Move down") { step(1) }
                    )
                }
                .pointerInput(item.id) {
                    detectDragGestures(
                        onDragStart = { dragged = true },
                        onDragEnd = {
                            dragged = false
                            offset = 0f
                        },
                        onDragCancel = {
                            dragged = false
                            offset = 0f
                        }
                    ) { change, by ->
                        change.consume()
                        drag(by.y)
                    }
                },
            Alignment.Center
        ) { Mark(Glyph.Handle) }
        Row(
            (if (item is Item.Group) Modifier.press { onOpenGroup(item) } else Modifier).weight(1f)
                .heightIn(min = RowHeight).padding(start = 8.dp),
            Arrangement.spacedBy(20.dp),
            Alignment.CenterVertically
        ) {
            if (app != null) AppIcon(home.apps, app, IconSize)
            if (item is Item.Group) GroupIcon(home, item.apps.mapNotNull(home.byKey::get))
            Label(name, Modifier.weight(1f, fill = false))
            if (item is Item.Group) Label("Edit", color = Grey, scale = 0.85f)
        }
        if (item is Item.Widget) {
            ResizeButton("-", "Make $name lower") { home.resize(item, -RESIZE_STEP) }
            Label("${item.heightDp}", color = Grey, scale = 0.85f)
            ResizeButton("+", "Make $name higher") { home.resize(item, RESIZE_STEP) }
        }
        MarkButton(Glyph.Close, "Remove $name") { home.change { remove(item.id) } }
    }
}

private const val RESIZE_STEP = 16

private fun Home.resize(item: Item.Widget, by: Int) =
    change { replace(item.copy(heightDp = (item.heightDp + by).coerceIn(WIDGET_HEIGHTS))) }

@Composable
private fun ResizeButton(sign: String, label: String, onTap: () -> Unit) = Box(
    Modifier.width(40.dp).height(48.dp).press(onTap = onTap).semantics {
        contentDescription = label
    },
    Alignment.Center
) {
    Label(sign)
}
