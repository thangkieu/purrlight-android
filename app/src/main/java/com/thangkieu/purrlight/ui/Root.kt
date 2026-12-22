package com.thangkieu.purrlight.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thangkieu.purrlight.R
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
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
            snackbarHost = { SnackbarHost(snack) { data -> Toast(data.visuals.message) } },
            bottomBar = {
                if (vm.stack.size == 1 && !first) {
                    Column(Modifier.background(p.card).navigationBarsPadding()) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                        Row(Modifier.fillMaxWidth().height(68.dp)) {
                            NavItem("Review", R.drawable.ic_review, top == Screen.Review) { vm.tab(Screen.Review) }
                            NavItem("Library", R.drawable.ic_library, top == Screen.Library) { vm.tab(Screen.Library) }
                            NavItem("Settings", R.drawable.ic_settings, top == Screen.Settings) { vm.tab(Screen.Settings) }
                        }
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

@Composable
private fun RowScope.NavItem(label: String, icon: Int, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val c = if (selected) p.accent else p.sub
    Column(
        Modifier.weight(1f).fillMaxHeight().selectable(selected = selected, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = c, modifier = Modifier.size(22.dp))
        Text(label, fontSize = 12.sp, color = c, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
    }
}
