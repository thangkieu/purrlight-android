package com.thangkieu.purrlight.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import com.thangkieu.purrlight.R
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.core.content.ContextCompat
import com.thangkieu.purrlight.core.BackupData
import com.thangkieu.purrlight.data.DriveAuth
import com.thangkieu.purrlight.data.DriveFile
import com.thangkieu.purrlight.data.plural
import com.thangkieu.purrlight.reminders.Reminders
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private fun whenText(ms: Long): String = if (ms <= 0) "never" else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

@Composable
private fun Section(label: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(label)
        content()
    }
}

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val s = settings ?: return
    val scope = rememberCoroutineScope()
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        vm.setReminder(ok)
        if (!ok) vm.say("Android said no to notifications, so the reminder can’t show. You can allow them in the phone’s settings.")
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch { vm.say(if (vm.exportZip(uri)) "Saved every book as a markdown file." else "Purrlight couldn’t save that file.") }
    }
    // Read again each time you come back, such as from Android's own settings.
    var exact by remember { mutableStateOf(Reminders.canBeExact(context)) }
    LifecycleResumeEffect(Unit) {
        exact = Reminders.canBeExact(context)
        onPauseOrDispose {}
    }
    fun open(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    val locks = s.lockBackups && !s.passphrase.isNullOrEmpty()
    Column(Modifier.fillMaxSize()) {
        TopTitle("Settings")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Section("Daily set") {
                Card {
                    StepRow("New set at") { Stepper(hourLabel(s.hour), { vm.setHour(s.hour - 1) }, { vm.setHour(s.hour + 1) }, "Earlier", "Later") }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                    StepRow("Highlights a day") { Stepper("${s.count}", { vm.setCount(s.count - 1) }, { vm.setCount(s.count + 1) }, "Fewer", "More") }
                }
            }
            Section("Reminder") {
                Card(radius = 16) {
                    SwitchRow(
                        "Daily reminder",
                        if (s.reminder) "Every day at ${hourLabel(s.hour)}, even offline. Tap it to open the highlight." else "Off. Your set still waits in the app.",
                        s.reminder, last = !s.reminder || exact,
                    ) { on ->
                        if (on && Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.setReminder(on)
                    }
                    if (s.reminder && !exact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        CardRow("Keep it on time", "Android may show it a little late. Allow alarms for Purrlight to get it right at ${hourLabel(s.hour)}.", last = true) {
                            Btn("Allow", {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                                }.onFailure { vm.say("Android couldn’t open that setting. Look for Alarms & reminders in the phone’s settings.") }
                            }, style = BtnStyle.ALT, fontSize = 13)
                        }
                    }
                }
            }
            Section("Backup and data") {
                Card {
                    CardRow(
                        "Google Drive backup",
                        listOfNotNull(
                            if (s.driveConnected && s.driveWeekly) "Every week" else if (s.driveConnected) "On demand" else "Not connected",
                            if (s.driveLastAt > 0) "last: ${whenText(s.driveLastAt)}" else null,
                            if (locks) "locked" else null,
                        ).joinToString(" · "),
                        onClick = { vm.go(Screen.Backup) },
                    ) { Chevron() }
                    CardRow("Import highlights", "Kindle clippings, Readwise and .md notes", onClick = { vm.go(Screen.Import) }) { Chevron() }
                    CardRow("Export as Markdown", "One .md file per book", last = true) {
                        Btn("Export", { export.launch("purrlight-books.zip") }, style = BtnStyle.ALT, fontSize = 13)
                    }
                }
            }
            Section("Appearance") {
                Card(padding = PaddingValues(14.dp)) {
                    Text("Theme", color = p.ink)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.line).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for ((key, label) in listOf("system" to "System", "light" to "Light", "dark" to "Dark")) {
                            val on = s.theme == key
                            Box(
                                Modifier.weight(1f).height(40.dp)
                                    .then(if (on) Modifier.shadow(1.dp, RoundedCornerShape(10.dp)) else Modifier)
                                    .clip(RoundedCornerShape(10.dp)).background(if (on) p.card else Color.Transparent)
                                    .selectable(selected = on, role = Role.RadioButton) { vm.setTheme(key) },
                                contentAlignment = Alignment.Center,
                            ) { Text(label, fontSize = 14.sp, color = p.ink, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium) }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("App colour", color = p.ink)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (c in AppColor.entries) {
                            val on = s.color == c.key
                            Box(
                                Modifier.size(44.dp)
                                    .border(if (on) 3.dp else 1.dp, if (on) p.ink else p.line2, CircleShape)
                                    .padding(if (on) 3.dp else 1.dp)
                                    .border(3.dp, p.card, CircleShape)
                                    .clip(CircleShape).background(c.seed)
                                    .selectable(selected = on, role = Role.RadioButton) { vm.setColor(c.key) }
                                    .semantics { contentDescription = c.label },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Tiny("${AppColor.of(s.color).label}, the same six colours as Purrdo")
                }
            }
            Section("About") {
                Card {
                    CardRow("Privacy policy", onClick = { open("https://purrlight.purrspective.uk/privacy") }) { Chevron() }
                    CardRow("Terms of use", last = true, onClick = { open("https://purrlight.purrspective.uk/terms") }) { Chevron() }
                }
            }
            Small("Everything stays on this phone. Nothing leaves it unless you back up or export.", Modifier.fillMaxWidth(), align = TextAlign.Center)
            val version = remember {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
            }
            Tiny(
                "Purrlight $version · Made with ❤️ by thangkieu in Singapore",
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .clickable { open("https://me.purrspective.uk") }
                    .padding(4.dp),
                align = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun StepRow(label: String, control: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f).padding(end = 8.dp), color = LocalPalette.current.ink, maxLines = 2)
        control()
    }
}

/** What a restore would bring and what it would replace, to read before you say yes. */
private fun restoreText(d: BackupData, now: Int) =
    "Saved ${whenText(d.savedAt)}: ${count(d.highlightCount, "highlight")} in ${count(d.books.size, "book")}, with their schedules. " +
        if (now > 0) "This replaces the ${count(now, "highlight")} on this phone." else "This phone has no highlights yet."

/** A backup that's been read and is waiting for you to say yes. */
private data class Pending(val data: BackupData, val fromSafety: Boolean)

@Composable
fun BackupScreen(vm: MainViewModel) {
    val p = LocalPalette.current
    val settings by vm.settings.collectAsState()
    val s = settings ?: return
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<String?>(null) }
    var files by remember { mutableStateOf<List<DriveFile>?>(null) }
    var pending by remember { mutableStateOf<Pending?>(null) }
    var locked by remember { mutableStateOf<String?>(null) }
    var askPass by remember { mutableStateOf(false) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    var safety by remember { mutableStateOf<BackupData?>(null) }
    var refreshSafety by remember { mutableStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(refreshSafety) { safety = vm.readSafetyCopy() }

    // Google's permission screen, when it needs to show.
    var afterGoogle by remember { mutableStateOf<(suspend (String) -> Unit)?>(null) }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        val then = afterGoogle
        afterGoogle = null
        scope.launch {
            when (val a = vm.afterConsent(r.data)) {
                is DriveAuth.Token -> then?.invoke(a.token)
                is DriveAuth.Failed -> { busy = null; vm.say(a.message) }
                is DriveAuth.NeedsYou -> busy = null
            }
        }
    }
    fun withDrive(label: String, then: suspend (String) -> Unit) {
        busy = label
        scope.launch {
            when (val a = vm.driveAuth()) {
                is DriveAuth.Token -> then(a.token)
                is DriveAuth.NeedsYou -> { afterGoogle = then; consent.launch(IntentSenderRequest.Builder(a.intent).build()) }
                is DriveAuth.Failed -> { busy = null; vm.say(a.message) }
            }
        }
    }
    fun handle(o: Opened) {
        when (o) {
            is Opened.Ready -> pending = Pending(o.data, false)
            is Opened.Locked -> { locked = o.text; askPass = true }
            is Opened.Problem -> vm.say(o.message)
        }
    }

    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { vm.say(if (vm.saveBackupTo(uri)) "Backup saved." else "Purrlight couldn’t save that file.") }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { handle(vm.readFile(uri)) }
    }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) scope.launch { vm.say(if (vm.startWeekly(uri)) "Weekly copy is on. The first one is in that folder now." else "Purrlight couldn’t write to that folder.") }
    }
    val locks = s.lockBackups && !s.passphrase.isNullOrEmpty()

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 14.dp, end = 20.dp, top = 12.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BackLink("Settings", { vm.back() })
            Text("Google Drive backup", style = h2, modifier = Modifier.padding(start = 6.dp))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Card(padding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(p.accentSoft), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_cloud), null, tint = p.accent, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Text(if (s.driveConnected) (s.driveEmail ?: "Your Google account") else "Not connected", fontWeight = FontWeight.SemiBold, color = p.ink)
                        Small(
                            "Last Drive backup: ${whenText(s.driveLastAt)}" +
                                if (s.driveCount > 0) " · ${count(s.driveCount, "backup")} from this phone" else "",
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                s.driveProblem?.let {
                    Tiny("The last try didn’t go through. $it", color = p.red)
                    Spacer(Modifier.height(12.dp))
                }
                if (!s.driveConnected) {
                    Btn("Connect Google Drive", {
                        withDrive("Connecting…") { token ->
                            val problem = vm.driveConnect(token)
                            busy = null
                            vm.say(
                                problem ?: if (vm.highlights.value.isEmpty()) "Connected. There’s nothing on this phone to back up yet. To bring in an older backup, tap Show under Restore."
                                else "Connected. Your first backup is in Drive, and a new one saves each week.",
                            )
                        }
                    }, Modifier.fillMaxWidth(), enabled = busy == null)
                } else {
                    Btn("Back up now", {
                        withDrive("Backing up…") { token ->
                            val problem = vm.driveBackupNow(token)
                            if (problem == null && files != null) vm.driveList(token).onSuccess { files = it }
                            busy = null
                            vm.say(problem ?: if (locks) "Backed up to Drive, locked." else "Backed up to Drive.")
                        }
                    }, Modifier.fillMaxWidth(), enabled = busy == null)
                }
                busy?.let {
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(p.accentSoft)) {
                        Box(Modifier.fillMaxWidth(.6f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(p.accent))
                    }
                    Spacer(Modifier.height(4.dp))
                    Tiny(it)
                }
                Spacer(Modifier.height(12.dp))
                Tiny("Saved to a “Purrlight backups” folder. The app can only see the files it makes there, nothing else in your Drive. It goes straight from the phone to Google. Keeps the last 5 from each phone. Connecting turns on the weekly backup, as in Purrdo.")
                if (s.driveConnected) Box(Modifier.padding(top = 4.dp)) { BackLink("Disconnect", { confirmDisconnect = true }, chevron = false) }
            }

            Section("Automatic backup") {
                Card {
                    SwitchRow(
                        "Back up to Drive every week",
                        when {
                            !s.driveConnected -> "Connect Google Drive first."
                            s.driveWeekly -> "When you open Purrlight and a week has passed since the last one. An empty library is skipped. If it doesn’t go through twice, you’ll see a note."
                            else -> "Off. You back up when you tap Back up now."
                        },
                        s.driveWeekly && s.driveConnected, enabled = s.driveConnected,
                    ) { vm.setDriveWeekly(it) }
                    SwitchRow(
                        "Weekly copy to a phone folder",
                        if (s.weeklyFolder != null) "On. Keeps the last five copies there. Works with no Google account." else "Off. Pick a folder to keep a copy on the phone too.",
                        s.weeklyFolder != null, last = true,
                    ) { on -> if (on) pickFolder.launch(null) else scope.launch { vm.stopWeekly() } }
                }
                Tiny("The same weekly backup as Purrdo." + if (locks) " Both copies are locked with your passphrase, which stays saved on this phone." else "")
            }

            Section("Privacy") {
                Card(radius = 14) {
                    SwitchRow(
                        "Lock backups with a passphrase",
                        if (locks) "On. If you forget the passphrase, a backup can’t be opened." else "Off. Anyone with access to your Drive could read the file.",
                        locks, last = true,
                    ) { on -> if (on) { locked = null; askPass = true } else vm.setPassphrase(null) }
                }
                if (locks) BackLink("Change passphrase", { locked = null; askPass = true }, chevron = false)
            }

            Section("Restore") {
                Card {
                    val list = files
                    if (list == null) {
                        CardRow("Backups in your Drive", if (s.driveConnected) "Tap Show to list them." else "Connect Google Drive to see them.", last = false) {
                            if (s.driveConnected) Btn("Show", {
                                withDrive("Looking in Drive…") { token ->
                                    vm.driveList(token).onSuccess { files = it }.onFailure { vm.say(it.message ?: "Purrlight couldn’t reach Google Drive.") }
                                    busy = null
                                }
                            }, style = BtnStyle.PLAIN, fontSize = 13, enabled = busy == null)
                        }
                    } else if (list.isEmpty()) {
                        CardRow("No backups yet.")
                    } else for (f in list) {
                        CardRow(
                            whenText(f.createdAt),
                            listOfNotNull(if (f.here) "This phone" else f.device, f.highlights?.let { count(it, "highlight") }, f.books?.let { count(it, "book") }, if (f.locked) "locked" else null).joinToString(" · ").ifEmpty { f.name },
                        ) {
                            Btn("Restore", { withDrive("Opening backup…") { token -> handle(vm.driveOpen(token, f.id)); busy = null } }, style = BtnStyle.PLAIN, fontSize = 13, enabled = busy == null)
                        }
                    }
                    CardRow("From a file on this phone", "A Purrlight backup you saved before") {
                        Btn("Open", { openFile.launch(arrayOf("application/json", "*/*")) }, style = BtnStyle.PLAIN, fontSize = 13)
                    }
                    CardRow("Save a copy to a file", "Pick where it goes", last = safety == null) {
                        Btn("Save", { saveFile.launch(com.thangkieu.purrlight.core.BackupFormat.fileName(System.currentTimeMillis())) }, style = BtnStyle.PLAIN, fontSize = 13)
                    }
                    safety?.let { d ->
                        CardRow("Go back to before the restore", "Puts back the ${count(d.highlightCount, "highlight")} you had on ${whenText(d.savedAt)}.", last = true) {
                            Btn("Go back", { pending = Pending(d, true) }, style = BtnStyle.PLAIN, fontSize = 13)
                        }
                    }
                }
                Tiny("Restoring replaces what’s on this phone, after you confirm. Purrlight keeps what you had before each of the last 5 restores. Go back again to undo the one before.")
            }
        }
    }

    if (askPass) {
        val opening = locked
        PassphraseDialog(
            title = if (opening != null) "This backup is locked" else "Set a passphrase",
            text = if (opening != null) "Type the passphrase it was locked with." else "New backups are locked with it. Keep it somewhere safe.",
            twice = opening == null,
            onDone = { pass ->
                if (opening != null) scope.launch { handle(vm.open(opening, pass)) } else { vm.setPassphrase(pass); vm.say("Backups are locked from now on.") }
            },
            onDismiss = { askPass = false },
        )
    }
    pending?.let { pd ->
        Confirm(
            if (pd.fromSafety) "Go back to before the restore?" else "Restore this backup?",
            restoreText(pd.data, vm.highlights.value.size) + if (pd.fromSafety) "" else " Purrlight keeps what you have now, so you can go back.",
            "Restore",
            onYes = {
                scope.launch {
                    val ok = vm.restore(pd.data, pd.fromSafety)
                    refreshSafety++
                    vm.say(if (ok) "Restored ${pd.data.highlightCount} ${plural(pd.data.highlightCount, "highlight")}." else "Purrlight couldn’t restore that backup.")
                }
            },
            onDismiss = { pending = null },
        )
    }
    if (confirmDisconnect) Confirm(
        "Disconnect Google Drive?", "Weekly Drive backups stop. The backups already in your Drive stay there.", "Disconnect",
        onYes = { scope.launch { vm.driveDisconnect(); files = null; vm.say("Google Drive disconnected.") } }, onDismiss = { confirmDisconnect = false },
    )
}

@Composable
fun ImportScreen(vm: MainViewModel, first: Boolean) {
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<BackupData?>(null) }
    var locked by remember { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            busy = true
            val r = vm.importUris(uris)
            result = r
            if (first) vm.say(r)
            busy = false
        }
    }
    fun handle(o: Opened) {
        when (o) {
            is Opened.Ready -> pending = o.data
            is Opened.Locked -> locked = o.text
            is Opened.Problem -> vm.say(o.message)
        }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { handle(vm.readFile(uri)) }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = if (first) 40.dp else 12.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (first) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppIcon(48.dp)
                Text("Purrlight", fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = p.ink)
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Cat(200.dp, if (result != null) Mood.HAPPY else Mood.IDLE, bob = true) }
        } else {
            BackLink("Settings", { vm.back() })
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Bring in your highlights", style = h2, color = p.ink)
            Text("Everything stays on this phone. Pick as many files as you like, in one go.", color = p.body2)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((t, d) in listOf(
                "Kindle clippings" to "My Clippings.txt from the Kindle’s documents folder.",
                "Markdown notes" to "Readwise exports or any .md in the same format.",
            )) Card(padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                Text(t, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.ink)
                Small(d)
            }
        }
        Btn(if (busy) "Importing…" else "Choose files", { pick.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), enabled = !busy)
        result?.let { r ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.accentSoft).padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text("Found in your files", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = p.accentDark)
                Text(r, color = p.ink)
            }
        }
        if (first) {
            Btn("Start with the sample highlights", { vm.addSamples() }, Modifier.fillMaxWidth(), BtnStyle.PLAIN)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                BackLink("Restore a backup", { openBackup.launch(arrayOf("application/json", "*/*")) }, chevron = false)
                BackLink("Start empty", { vm.startEmpty() }, chevron = false)
            }
        }
    }
    locked?.let { text ->
        PassphraseDialog("This backup is locked", "Type the passphrase it was locked with.", twice = false,
            onDone = { pass -> scope.launch { handle(vm.open(text, pass)) } }, onDismiss = { locked = null })
    }
    pending?.let { d ->
        Confirm(
            "Restore this backup?", restoreText(d, vm.highlights.value.size) + " Purrlight keeps what you have now, so you can go back.", "Restore",
            onYes = { scope.launch { vm.say(if (vm.restore(d, false)) "Restored ${d.highlightCount} ${plural(d.highlightCount, "highlight")}." else "Purrlight couldn’t restore that backup.") } },
            onDismiss = { pending = null },
        )
    }
}

/** Purrlight's app icon: the cat with its highlighter, on the icon's yellow. */
@Composable
fun AppIcon(size: androidx.compose.ui.unit.Dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * .25f)).background(Color(0xFFFEF3C9)), contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.widget_cat), contentDescription = null, modifier = Modifier.size(size * .8f))
    }
}
