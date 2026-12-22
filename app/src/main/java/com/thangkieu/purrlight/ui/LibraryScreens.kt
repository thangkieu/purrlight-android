@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.thangkieu.purrlight.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thangkieu.purrlight.R
import com.thangkieu.purrlight.core.Notes
import com.thangkieu.purrlight.data.HighlightEntity
import kotlinx.coroutines.launch

private enum class Filter(val label: String) { ALL("All books"), FAV("Favourites"), DUE("Due today") }

fun dueLabel(h: HighlightEntity, today: Long): String {
    val d = h.dueDay ?: return "new"
    return when {
        d == today -> "due today"
        d < today -> "due ${count((today - d).toInt(), "day")} ago"
        d - today == 1L -> "back tomorrow"
        else -> "back in ${d - today} days"
    }
}

/** The quote style for lists: Source Serif 16. */
private val listQuote = TextStyle(fontFamily = QuoteFont, fontSize = 16.sp, lineHeight = 23.sp)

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

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Library", style = h2, modifier = Modifier.weight(1f))
                RoundButton(R.drawable.ic_plus, "Add a highlight", { vm.go(Screen.Add()) }, filled = true)
            }
            OutlinedTextField(
                value = q, onValueChange = { q = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Search highlights and notes", color = p.sub) },
                textStyle = TextStyle(fontFamily = Inter, fontSize = 16.sp, color = p.ink),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = p.line2, focusedBorderColor = p.accent, unfocusedContainerColor = p.card, focusedContainerColor = p.card, cursorColor = p.accent),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (f in Filter.entries) Pill(f.label, filter == f) { filter = f }
            }
        }
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            if (showBooks) {
                item { Small("${count(all.size, "highlight")} in ${count(rows.size, "book")}", Modifier.padding(top = 4.dp)) }
                if (rows.isEmpty()) item { EmptyCat("No highlights yet", "The cat is waiting for your first one.") }
                itemsIndexed(rows, key = { _, b -> "b" + b.id }) { i, b ->
                    Card(onClick = { vm.go(Screen.Book(b.id)) }) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BookTile(b.title, i)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(b.title, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, color = p.ink)
                                if (b.author.isNotBlank()) Small(b.author)
                                Tiny("${count(b.count, "highlight")} · ${count(b.notes, "note")}")
                            }
                            Chevron()
                        }
                    }
                }
            } else {
                val hits = all.filter { h ->
                    val b = byId[h.bookId]
                    (filter != Filter.FAV || h.fav) && (filter != Filter.DUE || (h.dueDay != null && h.dueDay <= today)) &&
                        Notes.matches(q, h.text, h.note, b?.title ?: "", b?.author ?: "")
                }
                if (hits.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Cat(96.dp, Mood.SQUINT)
                        Text("The cat looked everywhere.", fontWeight = FontWeight.Bold, color = p.ink, fontSize = 13.sp)
                        Small(if (q.isNotBlank()) "Nothing matches. Accents don’t matter, and every word must match." else "Nothing here yet.", align = TextAlign.Center)
                    }
                } else item { Small(count(hits.size, "highlight"), Modifier.padding(top = 4.dp)) }
                itemsIndexed(hits, key = { _, h -> "h" + h.id }) { _, h ->
                    Card(onClick = { vm.go(Screen.Edit(h.id)) }) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("“${h.text}”", style = listQuote, color = p.ink)
                            Tiny(listOfNotNull(byId[h.bookId]?.title, dueLabel(h, today), if (h.fav) "favourite" else null).joinToString(" · "))
                        }
                    }
                }
            }
        }
    }
}

/** The coloured book spine with the title's first letter, as in the prototype. */
@Composable
private fun BookTile(title: String, i: Int) {
    val p = LocalPalette.current
    Box(
        Modifier.size(40.dp, 52.dp).clip(RoundedCornerShape(6.dp)).background(if (p.dark) Tints[i % Tints.size].copy(alpha = .22f) else Tints[i % Tints.size]).padding(bottom = 6.dp),
        contentAlignment = Alignment.BottomCenter,
    ) { Text(title.take(1).uppercase(), fontFamily = QuoteFont, fontSize = 18.sp, color = p.ink) }
}

@Composable
fun EmptyCat(title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Cat(110.dp, Mood.SLEEP)
        Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = LocalPalette.current.ink, textAlign = TextAlign.Center)
        Small(text, align = TextAlign.Center)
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
    if (book == null) { Column(Modifier.padding(16.dp)) { BackLink("Library", { vm.back() }) }; return }
    val today = vm.today()
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().background(p.card).padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.padding(start = 0.dp)) { BackLink("Library", { vm.back() }) }
            Text(book.title, style = h2, color = p.ink)
            Small(listOfNotNull(book.author.takeIf { it.isNotBlank() }, count(hs.size, "highlight"), count(hs.count { it.note.isNotBlank() }, "note")).joinToString(" · "))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("Add highlight", { vm.go(Screen.Add(bookId = id)) }, Modifier.weight(1f))
                Btn("Delete book", { confirm = true }, style = BtnStyle.DANGER_ALT)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            if (hs.isEmpty()) item { EmptyCat("No highlights yet", "The cat is waiting for your first one.") }
            itemsIndexed(hs, key = { _, h -> h.id }) { i, h ->
                Card(onClick = { vm.go(Screen.Edit(h.id)) }) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("${i + 1}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.sub, modifier = Modifier.width(24.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(h.text, style = listQuote, color = p.ink)
                            if (h.note.isNotBlank()) Text("Note: ${h.note}", fontSize = 13.sp, lineHeight = 19.sp, color = p.body2)
                            Tiny(listOfNotNull(h.location.takeIf { it.isNotBlank() }, dueLabel(h, today), if (h.fav) "favourite" else null).joinToString(" · "))
                        }
                    }
                }
            }
        }
    }
    if (confirm) Confirm(
        "Delete this book?",
        "All ${count(hs.size, "highlight")} and notes in it go, with their review history. This can’t be undone.",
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
    if (h == null) { Column(Modifier.padding(16.dp)) { BackLink("Library", { vm.back() }) }; return }
    var text by rememberSaveable(id) { mutableStateOf(h.text) }
    var note by rememberSaveable(id) { mutableStateOf(h.note) }
    var confirm by remember { mutableStateOf(false) }
    val today = vm.today()
    val b = books.firstOrNull { it.id == h.bookId }
    Column(Modifier.fillMaxSize().imePadding()) {
        EditBar("Edit highlight", onCancel = { vm.back() }, onSave = { vm.updateHighlight(id, text, note); vm.back(); vm.say("Saved.") }, saveEnabled = text.isNotBlank())
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Small(listOfNotNull(b?.title, b?.author?.takeIf { it.isNotBlank() }, h.location.takeIf { it.isNotBlank() }).joinToString(" · "))
            Field("Highlight", text, { text = it }, minLines = 6, serif = true, fontSize = 17)
            Field("Your note", note, { note = it }, minLines = 3, fontSize = 15, hint = "Leave it empty to remove the note.")
            Card(radius = 12, onClick = { vm.setFav(id, !h.fav) }) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(if (h.fav) R.drawable.ic_heart_fill else R.drawable.ic_heart), null, tint = p.heart, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Favourite", modifier = Modifier.weight(1f), color = p.ink)
                    Small(if (h.fav) "Back at least monthly" else "Off")
                }
            }
            Card(radius = 12, padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                Row { Fact("Next review", when { h.dueDay == null -> "Not seen yet"; h.dueDay <= today -> "Today"; else -> "In ${h.dueDay - today} days" }, Modifier.weight(1f)); Fact("Current gap", if (h.interval == 0) "—" else count(h.interval, "day"), Modifier.weight(1f)) }
                Spacer(Modifier.height(12.dp))
                Row { Fact("Last rating", com.thangkieu.purrlight.core.Grade.of(h.lastGrade)?.label ?: "—", Modifier.weight(1f)); Fact("Times rated", "${h.reps}", Modifier.weight(1f)) }
                Spacer(Modifier.height(12.dp))
                Tiny("Editing the text keeps this schedule.")
            }
            Btn("Delete highlight", { confirm = true }, Modifier.fillMaxWidth(), BtnStyle.DANGER_ALT)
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
        Tiny(label)
        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = LocalPalette.current.ink)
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
    fun save() {
        val target = if (bookId == -1L) match?.id else bookId
        vm.addHighlight(target, title, author, text, note)
        vm.back()
        vm.say("Saved to ${if (target != null) books.firstOrNull { it.id == target }?.title ?: "your book" else title.ifBlank { Notes.INBOX }}.")
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        EditBar("New highlight", onCancel = { vm.back() }, onSave = { save() }, saveEnabled = text.isNotBlank() && !busy, cancelChevron = false)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Book", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (b in books) Pill(b.title, bookId == b.id) { chosen = b.id }
                    Pill("+ New book", bookId == -1L) { chosen = -1L }
                }
                if (bookId == -1L) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Field("Title", title, { title = it }, Modifier.weight(1f), placeholder = "Book title", singleLine = true, labelSmall = true)
                        Field("Author", author, { author = it }, Modifier.weight(1f), placeholder = "Author", singleLine = true, labelSmall = true)
                    }
                    if (match != null) Tiny("This goes into ${match.title}, which you already have.")
                }
            }
            Field("Highlight", text, { text = it }, placeholder = "Paste or type the passage", minLines = 5, serif = true, fontSize = 17)
            Field("Your note (optional)", note, { note = it }, placeholder = "What it means to you", singleLine = true)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f).height(1.dp).background(p.line))
                Tiny("or upload a file")
                Box(Modifier.weight(1f).height(1.dp).background(p.line))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("Markdown note", { pick.launch(arrayOf("*/*")) }, Modifier.weight(1f).height(64.dp), BtnStyle.PLAIN, enabled = !busy, fontSize = 14, sub = ".md, saved as a book")
                Btn("Kindle clippings", { pick.launch(arrayOf("text/plain")) }, Modifier.weight(1f).height(64.dp), BtnStyle.PLAIN, enabled = !busy, fontSize = 14, sub = "My Clippings.txt")
            }
            Tiny("Same rules as the bot: a .md with the same name replaces that book, and Kindle highlights already saved are skipped. You can also share text to Purrlight from any other app, with “Title | Author” on the first line and “Note:” on the last, like you do with the bot.")
        }
    }
}

