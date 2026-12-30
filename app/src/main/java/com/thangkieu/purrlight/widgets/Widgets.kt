package com.thangkieu.purrlight.widgets

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.thangkieu.purrlight.MainActivity
import com.thangkieu.purrlight.R
import com.thangkieu.purrlight.data.BookEntity
import com.thangkieu.purrlight.data.HighlightEntity
import com.thangkieu.purrlight.data.Repository
import com.thangkieu.purrlight.data.Settings
import com.thangkieu.purrlight.data.isRated
import com.thangkieu.purrlight.ui.AppColor
import com.thangkieu.purrlight.ui.palette

/** Keeps the home screen widgets up to date. */
object Widgets {
    /** Changing this in each widget's state makes Glance draw it again with fresh data. */
    private val STAMP = longPreferencesKey("stamp")

    suspend fun refresh(context: Context) {
        try {
            val manager = GlanceAppWidgetManager(context)
            for (widget in listOf<GlanceAppWidget>(WideWidget(), SmallWidget())) {
                for (id in manager.getGlanceIds(widget.javaClass)) {
                    updateAppWidgetState(context, id) { it[STAMP] = System.nanoTime() }
                    widget.update(context, id)
                }
            }
        } catch (e: Exception) {
            // A widget that can't redraw right now isn't worth failing what you were doing.
        }
    }
}

/** The colours of the app's own palette, light and dark. */
private class Colors(seed: Color) {
    private val l = palette(seed, false)
    private val d = palette(seed, true)
    val bg = ColorProvider(l.bg, d.bg)
    val ink = ColorProvider(l.ink, d.ink)
    val sub = ColorProvider(l.sub, d.sub)
    val accentDark = ColorProvider(l.accentDark, d.accentDark)
    val accent = ColorProvider(l.accent, d.accent)
    val onAccent = ColorProvider(l.onAccent, d.onAccent)
    val onAccentSub = ColorProvider(l.onAccentSub, d.onAccentSub)
}

private fun openIntent(context: Context, id: Long?): Intent =
    Intent(context, MainActivity::class.java)
        .setAction(if (id != null) MainActivity.ACTION_OPEN_HIGHLIGHT else Intent.ACTION_MAIN)
        .putExtra(MainActivity.EXTRA_HIGHLIGHT_ID, id ?: -1L)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

private data class Today(val left: List<HighlightEntity>, val total: Int, val book: BookEntity?)

private fun today(set: List<HighlightEntity>, books: List<BookEntity>, s: Settings): Today {
    val left = set.filter { !isRated(it, s.setDay) }
    return Today(left, set.size, left.firstOrNull()?.let { h -> books.firstOrNull { it.id == h.bookId } })
}

/** The wide widget: the next highlight to rate, with the cat peeking over it. */
class WideWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = Repository.get(context)
        val s0: Settings = repo.settingsStore.current()
        val set0 = repo.dao.todaysSetNow()
        val books0 = repo.dao.allBooks()
        provideContent {
            val settings by repo.settingsStore.settings.collectAsState(initial = s0)
            val set by repo.dao.todaysSet().collectAsState(initial = set0)
            val books by repo.dao.books().collectAsState(initial = books0)
            WideContent(context, today(set, books, settings), Colors(AppColor.of(settings.color).seed), settings.hour)
        }
    }
}

@Composable
private fun WideContent(context: Context, t: Today, c: Colors, hour: Int) {
    val h = t.left.firstOrNull()
    Column(
        GlanceModifier.fillMaxSize().background(c.bg).cornerRadius(28.dp).padding(horizontal = 20.dp, vertical = 16.dp)
            .clickable(actionStartActivity(openIntent(context, h?.id))),
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (t.total == 0) "Purrlight" else "Today · ${t.left.size} of ${t.total} left",
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.accentDark),
                modifier = GlanceModifier.defaultWeight(),
            )
            Image(ImageProvider(if (h != null) R.drawable.widget_cat else R.drawable.widget_cat_nap), contentDescription = null, modifier = GlanceModifier.size(width = 56.dp, height = 44.dp))
        }
        Spacer(GlanceModifier.height(6.dp))
        if (h != null) {
            Text("“${h.text}”", style = TextStyle(fontSize = 18.sp, fontFamily = FontFamily.Serif, color = c.ink), maxLines = 4)
            Spacer(GlanceModifier.defaultWeight())
            Text((t.book?.title ?: "") + " · tap to read and rate", style = TextStyle(fontSize = 12.sp, color = c.sub), maxLines = 1)
        } else {
            Text(if (t.total == 0) "No highlights yet." else "All done for today.", style = TextStyle(fontSize = 17.sp, fontFamily = FontFamily.Serif, color = c.ink))
            Spacer(GlanceModifier.defaultWeight())
            Text("The cat’s napping. Next set at ${hour12(hour)}.", style = TextStyle(fontSize = 12.sp, color = c.sub), maxLines = 1)
        }
    }
}

/** The small widget: how many are left today. */
class SmallWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = Repository.get(context)
        val s0: Settings = repo.settingsStore.current()
        val set0 = repo.dao.todaysSetNow()
        provideContent {
            val settings by repo.settingsStore.settings.collectAsState(initial = s0)
            val set by repo.dao.todaysSet().collectAsState(initial = set0)
            SmallContent(context, today(set, emptyList(), settings), Colors(AppColor.of(settings.color).seed))
        }
    }
}

@Composable
private fun SmallContent(context: Context, t: Today, c: Colors) {
    Column(
        GlanceModifier.fillMaxSize().background(c.accent).cornerRadius(28.dp).padding(18.dp)
            .clickable(actionStartActivity(openIntent(context, t.left.firstOrNull()?.id))),
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Text("“", style = TextStyle(fontSize = 28.sp, fontFamily = FontFamily.Serif, color = c.onAccent), modifier = GlanceModifier.defaultWeight())
            Image(ImageProvider(if (t.left.isNotEmpty()) R.drawable.widget_cat else R.drawable.widget_cat_nap), contentDescription = null, modifier = GlanceModifier.size(width = 44.dp, height = 36.dp))
        }
        Spacer(GlanceModifier.defaultWeight())
        Text("${t.left.size}", style = TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Bold, color = c.onAccent))
        Text(
            when { t.total == 0 -> "nothing yet"; t.left.isEmpty() -> "all done today"; else -> "left to rate today" },
            style = TextStyle(fontSize = 13.sp, color = c.onAccentSub), maxLines = 1,
        )
    }
}

private fun hour12(h: Int) = "${if (h % 12 == 0) 12 else h % 12} ${if (h < 12) "AM" else "PM"}"

class WideWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WideWidget()
}

class SmallWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SmallWidget()
}
