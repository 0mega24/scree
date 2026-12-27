package dev.omega24.scree.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.omega24.scree.App
import dev.omega24.scree.Apps

val White = Color.White
val Grey = Color(0xFFA8A8A8)
val Line = Color(0xFF4A4A4A)
val Faint = Color(0xFF262626)
val Pressed = Color(0xFF1C1C1C)

/** Left edge of icons and text. */
val Side = 36.dp

/** Width of the right strip. App rows end where it starts. */
val StripWidth = 112.dp

/** Space beside the ground of a pressed row. */
val Inset = 20.dp
val RowHeight = 60.dp
val IconSize = 42.dp

/** Between an icon and its name. */
val IconGap = 26.dp
private val Corner = RoundedCornerShape(14.dp)

// Phones without this family use their default font.
private val Sans = FontFamily(
    Font(DeviceFontFamilyName("google-sans"), FontWeight.Light),
    Font(DeviceFontFamilyName("google-sans"), FontWeight.Normal)
)

/** App name size from the settings. Other text scales from it. */
val LocalTextSp = compositionLocalOf { 17 }

@Composable
fun Label(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = White,
    scale: Float = 1f,
    light: Boolean = false
) = BasicText(text, modifier, labelStyle(color, scale, light), overflow = TextOverflow.Ellipsis, maxLines = 1)

@Composable
fun labelStyle(color: Color = White, scale: Float = 1f, light: Boolean = false) = TextStyle(
    color = color,
    fontSize = (LocalTextSp.current * scale).sp,
    fontFamily = Sans,
    fontWeight = if (light) FontWeight.Light else FontWeight.Normal
)

/** Taps with a dark ground while pressed, so you see what you hit. [onHold] gets the top of the row in the window. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.press(onHold: ((Float) -> Unit)? = null, onTap: () -> Unit): Modifier = composed {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    onGloballyPositioned { place[0] = it }
        .background(if (pressed) Pressed else Color.Transparent, Corner)
        .combinedClickable(
            interactionSource = touches,
            indication = null,
            role = Role.Button,
            onLongClick = onHold?.let { hold -> { hold(place[0]?.positionInRoot()?.y ?: 0f) } },
            onClick = onTap
        )
}

@Composable
fun AppIcon(apps: Apps, app: App, size: Dp) {
    val px = with(LocalDensity.current) { size.roundToPx() }
    val icon by produceState(apps.cachedIcon(app, px), app, px, apps.iconEpoch) { value = apps.icon(app, px) }
    Box(Modifier.size(size)) { icon?.let { Image(it, null, Modifier.fillMaxSize()) } }
}

/** Small line drawings on a 20 x 20 grid. */
enum class Glyph(val draw: DrawScope.(line: (Float, Float, Float, Float) -> Unit) -> Unit) {
    Close({ line ->
        line(5f, 5f, 15f, 15f)
        line(15f, 5f, 5f, 15f)
    }),
    Handle({ line ->
        line(3f, 7f, 17f, 7f)
        line(3f, 13f, 17f, 13f)
    }),
    Open({ line ->
        line(4f, 8f, 10f, 14f)
        line(10f, 14f, 16f, 8f)
    }),
    Opened({ line ->
        line(4f, 13f, 10f, 7f)
        line(10f, 7f, 16f, 13f)
    }),
    Check({ line ->
        line(3f, 10f, 8f, 15f)
        line(8f, 15f, 17f, 5f)
    }),
    Search({ line ->
        val unit = size.width / 20
        drawCircle(Grey, 5.5f * unit, Offset(8.5f * unit, 8.5f * unit), style = Stroke(1.6f * unit))
        line(12.5f, 12.5f, 17.5f, 17.5f)
    })
}

@Composable
fun Mark(glyph: Glyph, size: Dp = 18.dp, color: Color = Grey) = Canvas(Modifier.size(size)) {
    val unit = this.size.width / 20
    glyph.draw(this) { x1, y1, x2, y2 ->
        drawLine(color, Offset(x1 * unit, y1 * unit), Offset(x2 * unit, y2 * unit), 1.6f * unit, StrokeCap.Round)
    }
}

/** Lets rows fade out at the top and bottom instead of being cut. */
fun Modifier.fadeEnds(): Modifier = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
    drawContent()
    val end = 20.dp.toPx() / size.height
    drawRect(
        Brush.verticalGradient(
            0f to Color.Transparent,
            end to Color.Black,
            1f - end to Color.Black,
            1f to Color.Transparent
        ),
        blendMode = BlendMode.DstIn
    )
}

/** A mark you can tap, with a full size target. */
@Composable
fun MarkButton(glyph: Glyph, label: String, onTap: () -> Unit) = Box(
    Modifier.size(48.dp).press(onTap = onTap).semantics { contentDescription = label },
    Alignment.Center
) { Mark(glyph) }

/** A row of text with an optional grey value at its end. */
@Composable
fun TextRow(
    text: String,
    value: String = "",
    start: @Composable RowScope.() -> Unit = {},
    end: @Composable RowScope.() -> Unit = {},
    onTap: () -> Unit
) = Row(
    Modifier.fillMaxWidth().heightIn(min = RowHeight).padding(horizontal = Inset)
        .press(onTap = onTap).padding(horizontal = Side - Inset),
    Arrangement.spacedBy(IconGap),
    Alignment.CenterVertically
) {
    start()
    Label(text, Modifier.weight(1f))
    if (value.isNotEmpty()) Label(value, Modifier.widthIn(max = 180.dp), Grey, 0.9f)
    end()
}

@Composable
fun TitleBar(title: String, onDone: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(start = Side, end = Inset),
    verticalAlignment = Alignment.CenterVertically
) {
    Label(title, Modifier.weight(1f).semantics { heading() }, Grey)
    Box(Modifier.heightIn(min = 48.dp).press(onTap = onDone).padding(horizontal = 16.dp), Alignment.Center) {
        Label("Done")
    }
}

/** A full screen list on black. */
@Composable
fun Page(title: String, onDone: () -> Unit, rows: LazyListScope.() -> Unit) = Column(
    Modifier.fillMaxSize().background(Color.Black).clickable(null, null, enabled = false) {}.safeDrawingPadding()
) {
    TitleBar(title, onDone)
    LazyColumn(Modifier.weight(1f), content = rows)
}

/** One entry of a [Menu]. */
class Action(val name: String, val run: () -> Unit)

/** A thin box of [actions] with its top near [y]. A tap beside it closes it. */
@Composable
fun Menu(actions: List<Action>, y: Float, title: String? = null, onClose: () -> Unit) = Box(
    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f))
        .clickable(null, null, onClickLabel = "Close menu", onClick = onClose)
        .safeDrawingPadding()
        .layout { measurable, limits ->
            val box = measurable.measure(limits.copy(minWidth = 0, minHeight = 0))
            layout(limits.maxWidth, limits.maxHeight) {
                box.place(90.dp.roundToPx(), y.toInt().coerceIn(0, (limits.maxHeight - box.height).coerceAtLeast(0)))
            }
        }
) {
    LazyColumn(Modifier.width(240.dp).background(Color.Black, Corner).border(1.dp, Line, Corner).padding(6.dp)) {
        if (title != null) {
            item { Label(title, Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp), Grey, 0.85f) }
        }
        items(actions.size) { i ->
            Box(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).press {
                    onClose()
                    actions[i].run()
                }.padding(horizontal = 16.dp),
                Alignment.CenterStart
            ) { Label(actions[i].name) }
        }
    }
}

/** Asks for one line of text. */
@Composable
fun Prompt(title: String, initial: String, onCancel: () -> Unit, onDone: (String) -> Unit) = Column(
    Modifier.fillMaxSize().background(Color.Black).clickable(null, null, enabled = false) {}.safeDrawingPadding()
) {
    var text by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    TitleBar(title) { onDone(text.text) }
    BasicTextField(
        text,
        { text = it },
        Modifier.fillMaxWidth().focusRequester(focus).padding(horizontal = Side, vertical = 16.dp),
        textStyle = labelStyle(scale = 1.3f),
        singleLine = true,
        cursorBrush = SolidColor(White),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone(text.text) })
    )
    Box(Modifier.press(onTap = onCancel).padding(horizontal = Side, vertical = 14.dp)) { Label("Cancel", color = Grey) }
    LaunchedEffect(Unit) { focus.requestFocus() }
}
