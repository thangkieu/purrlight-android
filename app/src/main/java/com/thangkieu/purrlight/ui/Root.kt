package com.thangkieu.purrlight.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

@Composable
fun PurrlightRoot(vm: MainViewModel) {
    val settings by vm.settings.collectAsState()
    val s = settings ?: return
    val all by vm.highlights.collectAsState()
    PurrlightTheme(s.theme, s.color) {
        val p = LocalPalette.current
        val snack = remember { SnackbarHostState() }
        val msg by vm.message.collectAsState()
        LaunchedEffect(msg) {
            val m = msg ?: return@LaunchedEffect
            vm.message.value = null
            snack.showSnackbar(m)
        }
        LaunchedEffect(Unit) {
            vm.weeklyBackupIfDue()
            if (vm.driveWeeklyIfDue()) vm.say("Your weekly Drive backup missed twice. Open Settings, then Backup, and tap Back up now.")
        }
        val top = vm.stack.last()
        val first = !s.started && all.isEmpty()
        BackHandler(enabled = vm.stack.size > 1) { vm.back() }
        Scaffold(
            containerColor = p.bg,
            snackbarHost = { SnackbarHost(snack) },
            bottomBar = {
                if (vm.stack.size == 1 && !first) {
                    NavigationBar(containerColor = p.card) {
                        val colors = NavigationBarItemDefaults.colors(indicatorColor = p.accentSoft, selectedIconColor = p.accentDark, selectedTextColor = p.ink)
                        NavigationBarItem(top == Screen.Review, { vm.tab(Screen.Review) }, { Icon(Icons.Filled.Home, null) }, label = { Text("Review") }, colors = colors)
                        NavigationBarItem(top == Screen.Library, { vm.tab(Screen.Library) }, { Icon(Icons.AutoMirrored.Filled.List, null) }, label = { Text("Library") }, colors = colors)
                        NavigationBarItem(top == Screen.Settings, { vm.tab(Screen.Settings) }, { Icon(Icons.Filled.Settings, null) }, label = { Text("Settings") }, colors = colors)
                    }
                }
            },
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                if (first && top !is Screen.Backup && top !is Screen.Add) {
                    ImportScreen(vm, first = true)
                } else when (top) {
                    Screen.Review -> ReviewScreen(vm)
                    Screen.Library -> LibraryScreen(vm)
                    Screen.Settings -> SettingsScreen(vm)
                    is Screen.Book -> BookScreen(vm, top.id)
                    is Screen.Edit -> EditScreen(vm, top.id)
                    is Screen.Add -> AddScreen(vm, top)
                    Screen.Backup -> BackupScreen(vm)
                    Screen.Import -> ImportScreen(vm, first = false)
                }
            }
        }
    }
}
