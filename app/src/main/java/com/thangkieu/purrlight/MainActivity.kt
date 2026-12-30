package com.thangkieu.purrlight

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.thangkieu.purrlight.core.Notes
import com.thangkieu.purrlight.ui.MainViewModel
import com.thangkieu.purrlight.ui.PurrlightRoot
import com.thangkieu.purrlight.ui.Screen

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_OPEN_HIGHLIGHT = "com.thangkieu.purrlight.OPEN_HIGHLIGHT"
        const val EXTRA_HIGHLIGHT_ID = "highlight_id"
    }

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        setContent {
            val settings by vm.settings.collectAsState()
            val system = isSystemInDarkTheme()
            val dark = when (settings?.theme) { "light" -> false; "dark" -> true; else -> system }
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            PurrlightRoot(vm)
        }
    }

    override fun onResume() {
        super.onResume()
        // A new day's set may be due since you last looked.
        vm.refreshSet()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    /** The reminder and the widget open a highlight to rate; text shared from another app opens Add. */
    private fun handle(intent: Intent?) {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) openForCheck(intent)
        when (intent?.action) {
            ACTION_OPEN_HIGHLIGHT -> {
                val id = intent.getLongExtra(EXTRA_HIGHLIGHT_ID, -1L)
                vm.focus.value = id.takeIf { it > 0 }
                vm.tab(Screen.Review)
            }
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() } ?: return
                val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
                val inc = Notes.parseIncoming(text)
                val title = if (inc.title == Notes.INBOX && subject.isNotBlank()) subject else if (inc.title == Notes.INBOX) "" else inc.title
                vm.go(Screen.Add(title = title, author = inc.author, text = inc.quote, note = inc.note))
            }
        }
    }

    /** Lets the emulator check open a screen and take its picture. Debug builds only. */
    private fun openForCheck(intent: Intent?) {
        if (intent?.getBooleanExtra("demo", false) == true) vm.addSamplesIfEmpty()
        when (intent?.getStringExtra("tab")) {
            "review" -> vm.tab(Screen.Review)
            "library" -> vm.tab(Screen.Library)
            "settings" -> vm.tab(Screen.Settings)
            "backup" -> { vm.tab(Screen.Settings); vm.go(Screen.Backup) }
            "import" -> { vm.tab(Screen.Settings); vm.go(Screen.Import) }
            "add" -> { vm.tab(Screen.Library); vm.go(Screen.Add()) }
            "book" -> { vm.tab(Screen.Library); vm.openFirstBook() }
            "edit" -> { vm.tab(Screen.Library); vm.openFirstHighlight() }
        }
    }
}
