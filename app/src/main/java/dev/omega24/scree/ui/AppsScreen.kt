package dev.omega24.scree.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.omega24.scree.App
import dev.omega24.scree.Home
import dev.omega24.scree.find

/** About the height of a letter over its apps: the text sets the real one. */
val HeaderHeight = 32.dp

/** A row of the A to Z list. */
sealed interface Entry {
    val letter: Char

    data class Header(override val letter: Char) : Entry
    data class Row(val app: App) : Entry {
        override val letter get() = app.letter
    }
}

fun entries(apps: List<App>): List<Entry> = buildList {
    apps.forEachIndexed { i, app ->
        if (i == 0 || apps[i - 1].letter != app.letter) add(Entry.Header(app.letter))
        add(Entry.Row(app))
    }
}

/** [letter] is the one under the finger on the strip. The apps of the others go dim. */
@Composable
fun AppsScreen(
    home: Home,
    entries: List<Entry>,
    list: LazyListState,
    letter: () -> Char?,
    query: String,
    typing: Boolean,
    onQuery: (String) -> Unit,
    onOpen: (App) -> Unit,
    onHold: (App, Float) -> Unit,
    onWeb: () -> Unit,
    onClose: () -> Unit
) = Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
    val pull = rememberPull(onUp = {}, onDown = onClose)
    val found = remember(home.visible, query) {
        if (query.isBlank()) emptyList() else find(home.visible, query) { it.folded }
    }
    if (query.isBlank()) {
        LazyColumn(Modifier.weight(1f).nestedScroll(pull).fadeEnds(), list) {
            items(entries, { if (it is Entry.Row) it.app.key else it.letter.toString() }, { it::class }) { entry ->
                Box(
                    Modifier.graphicsLayer {
                        alpha =
                            letter().let { if (it == null || it == entry.letter) 1f else 0.35f }
                    }
                ) {
                    when (entry) {
                        is Entry.Header -> Label(
                            entry.letter.toString(),
                            Modifier.padding(start = Side, top = 14.dp).semantics { heading() },
                            Grey,
                            0.85f
                        )

                        is Entry.Row -> AppRow(home, entry.app, { onOpen(entry.app) }) { onHold(entry.app, it) }
                    }
                }
            }
        }
    } else {
        LazyColumn(Modifier.weight(1f).nestedScroll(pull).fadeEnds()) {
            items(found, { it.key }) { app -> AppRow(home, app, { onOpen(app) }) { onHold(app, it) } }
            item {
                TextRow("Search the web", start = {
                    Box(Modifier.size(IconSize), Alignment.Center) { Mark(Glyph.Search) }
                }, onTap = onWeb)
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().height(RowHeight).padding(start = Side + 12.dp, end = 12.dp),
        Arrangement.spacedBy(IconGap + 12.dp),
        Alignment.CenterVertically
    ) {
        val focus = remember { FocusRequester() }
        Mark(Glyph.Search)
        BasicTextField(
            query,
            onQuery,
            Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = "Search all apps" },
            textStyle = labelStyle(),
            singleLine = true,
            cursorBrush = SolidColor(White),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = {
                if (query.isNotBlank()) found.firstOrNull()?.let(onOpen) ?: onWeb()
            })
        ) { field ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) Label("Search all apps", color = Grey)
                field()
            }
        }
        MarkButton(Glyph.Close, "Close", onClose)
        LaunchedEffect(typing) { if (typing) focus.requestFocus() }
    }
}
