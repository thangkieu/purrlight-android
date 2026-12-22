@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.thangkieu.purrlight.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.thangkieu.purrlight.core.Notes
import com.thangkieu.purrlight.core.Schedule
import com.thangkieu.purrlight.data.HighlightEntity
import com.thangkieu.purrlight.data.plural
import kotlinx.coroutines.launch

private enum class Filter(val label: String) { ALL("All books"), FAV("Favourites"), DUE("Due today") }

fun dueLabel(h: HighlightEntity, today: Long): String {
    val d = h.dueDay ?: return "new"
    return when {
        d == today -> "due today"
        d < today -> "due ${today - d} ${plural((today - d).toInt(), "day")} ago"
        d - today == 1L -> "back tomorrow"
        else -> "back in ${d - today} days"
    }
}

@Composable
fun LibraryScreen(vm: MainViewModel) {
    val p = LocalPalette.current
    val rows by vm.bookRows.collectAsState()
    val all by vm.highlights.collectAsState()
    val books by vm.books.collectAsState()
    var q by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    val today = vm.today()
    val byId = books.associateBy { it.id }
    val showBooks = q.isBlank() && filter == Filter.ALL

    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Header("Library") { Text("${all.size} ${plural(all.size, "highlight")}", color = p.sub) } }
            item {
                OutlinedTextField(
                    value = q, onValueChange = { q = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text("Search highlights and notes") },
                    shape = RoundedCornerShape(16.dp),
                )
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (f in Filter.entries) FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) })
                }
            }
            if (showBooks) {
                if (rows.isEmpty()) item { EmptyCat("No highlights yet", "The cat is waiting for your first one.") }
                items(rows, key = { "b" + it.id }) { b ->
                    Surface(onClick = { vm.go(Screen.Book(b.id)) }, shape = RoundedCornerShape(18.dp), color = p.card, border = BorderStroke(1.dp, p.line), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(b.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                listOfNotNull(b.author.takeIf { it.isNotBlank() }, "${b.count} ${plural(b.count, "highlight")}", if (b.notes > 0) "${b.notes} ${plural(b.notes, "note")}" else null).joinToString(" · "),
                                color = p.sub, style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            } else {
                val hits = all.filter { h ->
                    val b = byId[h.bookId]
                    (filter != Filter.FAV || h.fav) && (filter != Filter.DUE || (h.dueDay != null && h.dueDay <= today)) &&
                        Notes.matches(q, h.text, h.note, b?.title ?: "", b?.author ?: "")
                }
                item { Text(if (hits.isEmpty()) "" else "${hits.size} ${plural(hits.size, "highlight")}", color = p.sub) }
                if (hits.isEmpty()) item {
                    EmptyCat(
                        "The cat looked everywhere.",
                        if (q.isNotBlank()) "Nothing matches. Accents don’t matter, and every word must match." else "Nothing here yet.",
                        squint = true,
                    )
                }
                items(hits, key = { "h" + it.id }) { h -> HighlightRow(h, byId[h.bookId]?.title, today) { vm.go(Screen.Edit(h.id)) } }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { vm.go(Screen.Add()) },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Add") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }
}

@Composable
fun EmptyCat(title: String, text: String, squint: Boolean = false) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (squint) Cat(96.dp, Mood.SQUINT, book = false) else Cat(110.dp, Mood.SLEEP)
        Text(title, fontWeight = FontWeight.SemiBold, color = p.ink, textAlign = TextAlign.Center)
        Text(text, color = p.sub, textAlign = TextAlign.Center)
    }
}

@Composable
private fun HighlightRow(h: HighlightEntity, book: String?, today: Long, onClick: () -> Unit) {
    val p = LocalPalette.current
    Surface(onClick = onClick, shape = RoundedCornerShape(18.dp), color = p.card, border = BorderStroke(1.dp, p.line), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(h.text, style = quoteStyle.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize, lineHeight = MaterialTheme.typography.bodyLarge.lineHeight), maxLines = 4, overflow = TextOverflow.Ellipsis)
            if (h.note.isNotBlank()) Text("Note: ${h.note}", color = p.body2, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    listOfNotNull(book, h.location.takeIf { it.isNotBlank() }, dueLabel(h, today)).joinToString(" · "),
                    color = p.sub, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
                )
                if (h.fav) Icon(Icons.Filled.Favorite, contentDescription = "Favourite", tint = Color(0xFFD9466F), modifier = Modifier.heightIn(max = 16.dp))
            }
        }
    }
}

@Composable
fun BookScreen(vm: MainViewModel, id: Long) {
    val p = LocalPalette.current
    val books by vm.books.collectAsState()
    val all by vm.highlights.collectAsState()
    val book = books.firstOrNull { it.id == id }
    val hs = all.filter { it.bookId == id }.sortedBy { it.position }
    var confirm by remember { mutableStateOf(false) }
    if (book == null) { Header("Book", onBack = { vm.back() }); return }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Header(book.title, onBack = { vm.back() }) {
                IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, contentDescription = "Delete book") }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(listOfNotNull(book.author.takeIf { it.isNotBlank() }, "${hs.size} ${plural(hs.size, "highlight")}").joinToString(" · "), color = p.sub, modifier = Modifier.weight(1f))
                Button(onClick = { vm.go(Screen.Add(bookId = id)) }) { Text("Add") }
            }
        }
        if (hs.isEmpty()) item { EmptyCat("No highlights in this book yet", "Add one, or import a note with the same name.") }
        items(hs, key = { it.id }) { h -> HighlightRow(h, null, vm.today()) { vm.go(Screen.Edit(h.id)) } }
    }
    if (confirm) Confirm(
        "Delete this book?",
        "All ${hs.size} ${plural(hs.size, "highlight")} and notes in it go, with their review history. This can’t be undone.",
        "Delete book", danger = true,
        onYes = { vm.deleteBook(id); vm.back(); vm.say("Book deleted.") }, onDismiss = { confirm = false },
    )
}

@Composable
fun EditScreen(vm: MainViewModel, id: Long) {
    val p = LocalPalette.current
    val all by vm.highlights.collectAsState()
    val books by vm.books.collectAsState()
    val h = all.firstOrNull { it.id == id }
    if (h == null) { Header("Highlight", onBack = { vm.back() }); return }
    var text by rememberSaveable(id) { mutableStateOf(h.text) }
    var note by rememberSaveable(id) { mutableStateOf(h.note) }
    var confirm by remember { mutableStateOf(false) }
    val today = vm.today()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("Highlight", onBack = { vm.back() }) {
            IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, contentDescription = "Delete highlight") }
        }
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(books.firstOrNull { it.id == h.bookId }?.title ?: "", color = p.sub)
            OutlinedTextField(text, { text = it }, label = { Text("Highlight") }, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp), textStyle = quoteStyle.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize))
            OutlinedTextField(note, { note = it }, label = { Text("Your note") }, modifier = Modifier.fillMaxWidth())
            Panel {
                SwitchRow("Favourite", "Comes back at least once a month.", h.fav) { vm.setFav(id, it) }
                Divider()
                SectionLabel("Schedule")
                Row {
                    Fact("Next", dueLabel(h, today).replaceFirstChar { it.uppercase() }, Modifier.weight(1f))
                    Fact("Gap", if (h.interval == 0) "—" else "${h.interval} ${plural(h.interval, "day")}", Modifier.weight(1f))
                }
                Row {
                    Fact("Ease", "%.2f".format(h.ease), Modifier.weight(1f))
                    Fact("Times rated", "${h.reps}", Modifier.weight(1f))
                }
                Text("Editing keeps the schedule.", color = p.sub, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = { vm.updateHighlight(id, text, note); vm.back(); vm.say("Saved.") },
                enabled = text.isNotBlank(), modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Save") }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (confirm) Confirm(
        "Delete this highlight?", "Its note and review history go too. This can’t be undone.", "Delete", danger = true,
        onYes = { vm.deleteHighlight(id); vm.back(); vm.say("Highlight deleted.") }, onDismiss = { confirm = false },
    )
}

@Composable
private fun Fact(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, color = LocalPalette.current.sub, style = MaterialTheme.typography.labelMedium)
        Text(value, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun AddScreen(vm: MainViewModel, start: Screen.Add) {
    val p = LocalPalette.current
    val books by vm.books.collectAsState()
    var chosen by rememberSaveable { mutableStateOf(start.bookId) }
    val bookId = chosen ?: if (start.title.isNotBlank()) -1L else books.firstOrNull()?.id ?: -1L
    var title by rememberSaveable { mutableStateOf(start.title) }
    var author by rememberSaveable { mutableStateOf(start.author) }
    var text by rememberSaveable { mutableStateOf(start.text) }
    var note by rememberSaveable { mutableStateOf(start.note) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) scope.launch {
            busy = true
            vm.say(vm.importUris(uris))
            busy = false
        }
    }
    // A shared title that matches a book you have files it there.
    val match = books.firstOrNull { it.title.equals(title.trim(), ignoreCase = true) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("Add", onBack = { vm.back() })
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionLabel("Book")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (b in books) FilterChip(selected = bookId == b.id, onClick = { chosen = b.id }, label = { Text(b.title, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                FilterChip(selected = bookId == -1L, onClick = { chosen = -1L }, label = { Text("New book") }, leadingIcon = { Icon(Icons.Filled.Add, null) })
            }
            if (bookId == -1L) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, placeholder = { Text("Leave empty for Inbox") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(author, { author = it }, label = { Text("Author") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (match != null) Text("This goes into ${match.title}, which you already have.", color = p.sub, style = MaterialTheme.typography.bodySmall)
            }
            SectionLabel("Highlight")
            OutlinedTextField(text, { text = it }, label = { Text("Type or paste a highlight") }, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp))
            OutlinedTextField(note, { note = it }, label = { Text("Your note (optional)") }, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    val target = if (bookId == -1L) match?.id else bookId
                    vm.addHighlight(target, title, author, text, note)
                    vm.back()
                    vm.say("Saved to ${if (target != null) books.firstOrNull { it.id == target }?.title ?: "your book" else title.ifBlank { Notes.INBOX }}.")
                },
                enabled = text.isNotBlank() && !busy, modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Save highlight") }
            Spacer(Modifier.height(8.dp))
            Panel {
                Text("Upload files", fontWeight = FontWeight.SemiBold)
                Text(
                    "Notes in markdown (.md, like the bot and Readwise), Kindle’s My Clippings.txt, or the bot’s reviews.json to keep each highlight’s schedule. A note with the same name replaces that book.",
                    color = p.sub, style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(onClick = { pick.launch(arrayOf("*/*")) }, enabled = !busy) { Text(if (busy) "Importing…" else "Choose files") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
