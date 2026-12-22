package com.thangkieu.purrlight.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.core.content.ContextCompat
import com.thangkieu.purrlight.core.BackupData
import com.thangkieu.purrlight.data.DriveAuth
import com.thangkieu.purrlight.data.DriveFile
import com.thangkieu.purrlight.data.plural
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private fun whenText(ms: Long): String = if (ms <= 0) "never" else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("Settings")
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionLabel("Daily set")
            Panel {
                RowItem("Highlights a day", "Due ones first, then new ones.") {
                    Stepper("${s.count}", { vm.setCount(s.count - 1) }, { vm.setCount(s.count + 1) }, "highlights")
                }
                Divider()
                RowItem("New set at", "And the reminder, if it’s on.") {
                    Stepper(hourLabel(s.hour), { vm.setHour(s.hour - 1) }, { vm.setHour(s.hour + 1) }, "time")
                }
                Divider()
                SwitchRow("Daily reminder", "Set on the phone, so it comes on time with no internet.", s.reminder) { on ->
                    if (on && Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.setReminder(on)
                }
            }
            SectionLabel("Backup and data")
            Panel {
                RowItem(
                    "Backup",
                    when {
                        s.driveConnected && s.driveWeekly -> "Google Drive, every week" + if (s.driveLastAt > 0) " · last ${whenText(s.driveLastAt)}" else ""
                        s.driveConnected -> "Google Drive, when you tap"
                        else -> "Not backed up yet"
                    },
                    onClick = { vm.go(Screen.Backup) },
                )
                Divider()
                RowItem("Import files", "Markdown notes, Kindle clippings, the bot’s reviews.json", onClick = { vm.go(Screen.Import) })
                Divider()
                RowItem("Export as markdown", "Every book in the bot’s format, in one zip", onClick = { export.launch("purrlight-books.zip") })
            }
            SectionLabel("Appearance")
            Panel {
                Text("Theme", fontWeight = FontWeight.Medium)
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, p.line2, RoundedCornerShape(12.dp))) {
                    for ((key, label) in listOf("system" to "System", "light" to "Light", "dark" to "Dark")) {
                        val on = s.theme == key
                        Box(
                            Modifier.weight(1f).height(44.dp).background(if (on) p.accentSoft else p.card)
                                .clickable(role = Role.RadioButton) { vm.setTheme(key) }
                                .semantics { selected = on },
                            contentAlignment = Alignment.Center,
                        ) { Text(label, color = if (on) p.accentDark else p.ink, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal) }
                    }
                }
                Text("Colour", fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (c in AppColor.entries) {
                        val on = s.color == c.key
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(c.seed)
                                .clickable(role = Role.RadioButton) { vm.setColor(c.key) }
                                .semantics { contentDescription = c.label; selected = on },
                            contentAlignment = Alignment.Center,
                        ) { if (on) Icon(Icons.Filled.Check, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White) }
                    }
                }
            }
            val version = remember {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
            }
            Text(
                "Purrlight $version · Made with ❤ by thangkieu",
                color = p.sub, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .clickable { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://me.purrspective.uk"))) } }
                    .padding(12.dp),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("Backup", onBack = { vm.back() })
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionLabel("Google Drive")
            Panel {
                if (!s.driveConnected) {
                    Text("Back up your highlights and notes to your own Google Drive. Purrlight only sees the files it makes, in a folder called Purrlight backups.", color = p.body2)
                    Button(onClick = {
                        withDrive("Connecting…") { token ->
                            val problem = vm.driveConnect(token)
                            busy = null
                            vm.say(problem ?: "Connected. Your first backup is in Drive, and a new one saves each week.")
                        }
                    }, enabled = busy == null) { Text("Connect Google Drive") }
                } else {
                    RowItem("Connected", s.driveEmail ?: "Google Drive")
                    Text("Last Drive backup: ${whenText(s.driveLastAt)}", color = p.sub, style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            withDrive("Backing up…") { token ->
                                val problem = vm.driveBackupNow(token)
                                busy = null
                                vm.say(problem ?: if (locks) "Backed up to Drive, locked." else "Backed up to Drive.")
                            }
                        }, enabled = busy == null) { Text("Back up now") }
                        TextButton(onClick = { confirmDisconnect = true }, enabled = busy == null) { Text("Disconnect") }
                    }
                }
                busy?.let { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Text(it, color = p.sub) } }
            }

            SectionLabel("Automatic backup")
            Panel {
                SwitchRow(
                    "Back up to Drive every week",
                    if (s.driveConnected) "When you open the app and a week has passed. You’ll see a note if it misses twice." else "Connect Google Drive first.",
                    s.driveWeekly && s.driveConnected, enabled = s.driveConnected,
                ) { vm.setDriveWeekly(it) }
                Divider()
                SwitchRow(
                    "Weekly copy to a phone folder",
                    if (s.weeklyFolder != null) "On. Keeps the last five copies there." else "Pick a folder, like Downloads, and Purrlight saves a copy there each week.",
                    s.weeklyFolder != null,
                ) { on -> if (on) pickFolder.launch(null) else scope.launch { vm.stopWeekly() } }
            }

            SectionLabel("Passphrase")
            Panel {
                SwitchRow(
                    "Lock backups with a passphrase",
                    if (locks) "On. You need it to restore. It’s kept only on this phone." else "Anyone who opens a backup file can read it.",
                    locks,
                ) { on -> if (on) { locked = null; askPass = true } else vm.setPassphrase(null) }
                if (locks) Text("If you forget the passphrase, locked backups can’t be opened. Nobody can reset it.", color = p.sub, style = MaterialTheme.typography.bodySmall)
            }

            SectionLabel("Restore")
            Panel {
                Text("Restoring replaces everything on this phone. Purrlight keeps a safety copy of what you have now, so you can undo it.", color = p.body2)
                if (s.driveConnected) {
                    OutlinedButton(onClick = {
                        withDrive("Looking in Drive…") { token ->
                            vm.driveList(token).onSuccess { files = it }.onFailure { vm.say(it.message ?: "Purrlight couldn’t reach Google Drive.") }
                            busy = null
                        }
                    }, enabled = busy == null) { Text("Show Drive backups") }
                    files?.let { list ->
                        if (list.isEmpty()) Text("No backups in Drive yet.", color = p.sub)
                        for (f in list) {
                            RowItem(
                                whenText(f.createdAt),
                                listOfNotNull(f.highlights?.let { "$it ${plural(it, "highlight")}" }, f.books?.let { "$it ${plural(it, "book")}" }).joinToString(", ").ifEmpty { f.name },
                                onClick = {
                                    withDrive("Opening backup…") { token -> handle(vm.driveOpen(token, f.id)); busy = null }
                                },
                            ) { if (f.locked) Icon(Icons.Filled.Lock, contentDescription = "Locked") }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { openFile.launch(arrayOf("application/json", "*/*")) }) { Text("Restore from a file") }
                    TextButton(onClick = { saveFile.launch(com.thangkieu.purrlight.core.BackupFormat.fileName(System.currentTimeMillis())) }) { Text("Save to a file") }
                }
                safety?.let { d ->
                    Divider()
                    RowItem("Undo the last restore", "Puts back the ${d.highlightCount} ${plural(d.highlightCount, "highlight")} you had before.", onClick = { pending = Pending(d, true) })
                }
            }
            Spacer(Modifier.height(24.dp))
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
            if (pd.fromSafety) "Undo the restore?" else "Restore this backup?",
            "This replaces everything on this phone with ${pd.data.highlightCount} ${plural(pd.data.highlightCount, "highlight")} in ${pd.data.books.size} ${plural(pd.data.books.size, "book")}, with their schedules." +
                if (pd.fromSafety) "" else " Purrlight keeps a safety copy of what you have now.",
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        if (first) Spacer(Modifier.height(24.dp)) else Header("Import files", onBack = { vm.back() })
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Cat(if (first) 190.dp else 140.dp, if (result != null) Mood.HAPPY else Mood.IDLE, bob = first)
            Text(if (first) "Welcome to Purrlight" else "Bring your highlights", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Text(
                "Pick your notes in markdown (.md, the bot’s and Readwise’s format), Kindle’s My Clippings.txt, and the bot’s reviews.json if you want each highlight’s schedule to carry over. You can pick several at once.",
                color = p.body2, textAlign = TextAlign.Center,
            )
            Button(onClick = { pick.launch(arrayOf("*/*")) }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(if (busy) "Importing…" else "Choose files") }
            result?.let { r ->
                Panel { Text(r) }
                if (first) Button(onClick = { vm.tab(Screen.Review) }, modifier = Modifier.fillMaxWidth()) { Text("Start reviewing") }
            }
            if (first) {
                OutlinedButton(onClick = { vm.addSamples() }, modifier = Modifier.fillMaxWidth()) { Text("Try it with a few sample highlights") }
                OutlinedButton(onClick = { openBackup.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Restore a Purrlight backup") }
                TextButton(onClick = { vm.startEmpty() }) { Text("Start with an empty library") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    locked?.let { text ->
        PassphraseDialog("This backup is locked", "Type the passphrase it was locked with.", twice = false,
            onDone = { pass -> scope.launch { handle(vm.open(text, pass)) } }, onDismiss = { locked = null })
    }
    pending?.let { d ->
        Confirm(
            "Restore this backup?", "${d.highlightCount} ${plural(d.highlightCount, "highlight")} in ${d.books.size} ${plural(d.books.size, "book")}, with their schedules.", "Restore",
            onYes = { scope.launch { vm.say(if (vm.restore(d, false)) "Restored ${d.highlightCount} ${plural(d.highlightCount, "highlight")}." else "Purrlight couldn’t restore that backup.") } },
            onDismiss = { pending = null },
        )
    }
}
