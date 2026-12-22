package com.thangkieu.purrlight

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.thangkieu.purrlight.data.Repository
import com.thangkieu.purrlight.widgets.SmallWidget
import com.thangkieu.purrlight.widgets.WideWidget
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The widget picker draws each widget's preview layout, so every Purrlight widget must name one that shows
 * something in light and dark. Then each widget is added to a test host to check it still draws real content.
 * Pictures of both go in the app's files folder as wp-*.png, for CI to print.
 */
@RunWith(AndroidJUnit4::class)
class WidgetTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private val modes = listOf("light" to Configuration.UI_MODE_NIGHT_NO, "dark" to Configuration.UI_MODE_NIGHT_YES)

    private fun providers() = AppWidgetManager.getInstance(ctx).installedProviders.filter { it.provider.packageName == ctx.packageName }

    private fun themed(night: Int): Context {
        val conf = Configuration(ctx.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
        }
        return ctx.createConfigurationContext(conf)
    }

    private fun sizeOf(shortName: String) = if (shortName.contains("Wide")) 900 to 420 else 420 to 420

    @Test
    fun everyWidgetHasAPreviewThatShowsSomething() {
        val ps = providers()
        assertTrue("found widgets: ${ps.size}", ps.size == 2)
        for (p in ps) {
            val name = p.provider.shortClassName.substringAfterLast('.')
            val layout = if (Build.VERSION.SDK_INT >= 31) p.previewLayout else 0
            assertTrue("$name has a preview layout", layout != 0)
            assertTrue("$name has a preview image", p.previewImage != 0)
            for ((mode, night) in modes) {
                val (w, h) = sizeOf(name)
                lateinit var root: FrameLayout
                inst.runOnMainSync {
                    val c = themed(night)
                    root = FrameLayout(c)
                    root.addView(RemoteViews(ctx.packageName, layout).apply(c, root), ViewGroup.LayoutParams(w, h))
                    lay(root, w, h)
                }
                val words = texts(root)
                Log.i("WidgetTest", "preview $name $mode: $words")
                save(root, "wp-preview-${name.lowercase()}-$mode", w, h)
                assertTrue("$name preview ($mode) shows words", words.isNotEmpty())
                assertTrue("$name preview ($mode) shows the cat", images(root) > 0)
            }
        }
    }

    @Test
    fun widgetsDrawRealContentOnAHomeScreen() = runBlocking {
        val repo = Repository.get(ctx)
        repo.dao.deleteAllBooks()
        repo.addSamples()
        repo.settingsStore.setSetDay(-1)
        repo.ensureSet()

        val mgr = AppWidgetManager.getInstance(ctx)
        val host = AppWidgetHost(ctx, 4242)
        inst.runOnMainSync { host.startListening() }
        try {
            for (p in providers()) {
                val name = p.provider.shortClassName.substringAfterLast('.')
                val widget: GlanceAppWidget = if (name.contains("Wide")) WideWidget() else SmallWidget()
                val (w, h) = sizeOf(name)
                for ((mode, night) in modes) {
                    val id = host.allocateAppWidgetId()
                    val bound = mgr.bindAppWidgetIdIfAllowed(id, p.provider)
                    assertTrue("allowed to add $name to the test home screen", bound)
                    lateinit var view: AppWidgetHostView
                    lateinit var root: FrameLayout
                    inst.runOnMainSync {
                        val c = themed(night)
                        view = host.createView(c, id, p)
                        if (Build.VERSION.SDK_INT >= 31) {
                            val dp = c.resources.displayMetrics.density
                            view.updateAppWidgetSize(Bundle(), listOf(SizeF(w / dp, h / dp)))
                        }
                        root = FrameLayout(c)
                        root.addView(view, ViewGroup.LayoutParams(w, h))
                        lay(root, w, h)
                    }
                    widget.update(ctx, GlanceAppWidgetManager(ctx).getGlanceIdBy(id))
                    var words = emptyList<String>()
                    for (i in 0 until 40) {
                        Thread.sleep(250)
                        inst.runOnMainSync { lay(root, w, h) }
                        words = texts(root)
                        if (words.isNotEmpty() && images(root) > 0) break
                    }
                    Log.i("WidgetTest", "widget $name $mode: $words")
                    save(root, "wp-widget-${name.lowercase()}-$mode", w, h)
                    assertTrue("$name ($mode) draws words on the home screen: $words", words.isNotEmpty())
                    assertTrue("$name ($mode) draws the cat on the home screen", images(root) > 0)
                    host.deleteAppWidgetId(id)
                }
            }
        } finally {
            inst.runOnMainSync { host.stopListening() }
            host.deleteHost()
            repo.dao.deleteAllBooks()
        }
    }

    private fun lay(v: View, w: Int, h: Int) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
    }

    private fun save(v: View, name: String, w: Int, h: Int) {
        try {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            inst.runOnMainSync { lay(v, w, h); v.draw(Canvas(bmp)) }
            File(ctx.filesDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } catch (e: Exception) {
            Log.w("WidgetTest", "couldn't save $name", e)
        }
    }

    private fun images(v: View): Int = when (v) {
        is ImageView -> if (v.drawable != null && v.visibility == View.VISIBLE) 1 else 0
        is ViewGroup -> (0 until v.childCount).sumOf { images(v.getChildAt(it)) }
        else -> 0
    }

    private fun texts(v: View): List<String> = when (v) {
        is TextView -> listOf(v.text.toString()).filter { it.isNotBlank() && v.visibility == View.VISIBLE }
        is ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else -> emptyList()
    }
}
