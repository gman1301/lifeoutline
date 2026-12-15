package com.zuzamedia.lonative.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zuzamedia.lonative.AuthError
import com.zuzamedia.lonative.Incoming
import com.zuzamedia.lonative.Store
import kotlinx.coroutines.launch

enum class Tab(val label: String, val icon: ImageVector) {
    Inbox("Inbox", Icons.Filled.Inbox), Todo("To-Do", Icons.Filled.CheckCircle), Outline("Outline", Icons.Filled.AccountTree),
    Calendar("Calendar", Icons.Filled.CalendarMonth), More("More", Icons.Filled.Menu)
}

@Composable
fun LoApp() {
    val signedIn by Store.signedIn
    if (!signedIn) SignInScreen() else MainShell()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainShell() {
    var tab by rememberSaveable { mutableStateOf(Tab.Todo) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var capture by remember { mutableStateOf<String?>(null) }   // null = closed, else prefilled text
    var sub by rememberSaveable { mutableStateOf<More?>(null) }     // a screen opened from More
    var viewId by rememberSaveable { mutableStateOf<String?>(null) }
    val rev by Store.rev
    val syncing by Store.syncing
    val err by Store.lastError
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }

    // shared text, the quick-add shortcut/widget and reminder taps
    val share by Incoming.share
    val quick by Incoming.quickAdd
    val openReq by Incoming.openTask
    LaunchedEffect(share) { share?.let { Store.capture(it); Incoming.share.value = null; tab = Tab.Inbox; snack.showSnackbar("Added to Inbox") } }
    LaunchedEffect(quick) { if (quick) { capture = ""; Incoming.quickAdd.value = false } }
    LaunchedEffect(openReq) { openReq?.let { if (Store.tasks.containsKey(it)) openId = it; Incoming.openTask.value = null } }
    LaunchedEffect(Unit) { if (Store.tasks.isEmpty()) Store.sync(); Store.ensureInbox() }

    val model = remember(rev) { Store.model() }

    val oid = openId
    if (oid != null && model.tasks.containsKey(oid)) {
        BackHandler { openId = null }
        TaskDetails(model, oid, onClose = { openId = null }, onOpen = { openId = it })
        return
    } else if (oid != null) openId = null

    if (viewId != null) BackHandler { viewId = null } else if (sub != null) BackHandler { sub = null } else if (tab != Tab.Todo) BackHandler { tab = Tab.Todo }
    fun go(k: String) { viewId = null; when (k) {
        "todo" -> { sub = null; tab = Tab.Todo }; "calendar" -> { sub = null; tab = Tab.Calendar }
        "projects" -> { tab = Tab.More; sub = More.Projects }; "review" -> { tab = Tab.More; sub = More.Review }; "goals" -> { tab = Tab.More; sub = More.Goals }
    } }
    val showBar = !(tab == Tab.More && (sub != null || viewId != null))

    Scaffold(
        containerColor = Lo.navy,
        topBar = {
            if (showBar) Row(Modifier.fillMaxWidth().background(Lo.navy).statusBarsPadding().padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMM d", java.util.Locale.getDefault())), color = Lo.muted, fontSize = 12.sp)
                    Text(tab.label, style = MaterialTheme.typography.headlineSmall, color = Lo.text)
                }
                if (syncing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Lo.blue)
                IconButton(onClick = { scope.launch { Store.sync() } }) { Icon(Icons.Filled.Refresh, "Sync now", tint = Lo.muted) }
            }
        },
        bottomBar = {
            Column { HorizontalDivider(color = Lo.line, thickness = 0.5.dp)
            NavigationBar(containerColor = Lo.navy, tonalElevation = 0.dp) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t, onClick = { if (tab == t && t == Tab.More) { sub = null; viewId = null }; tab = t },
                        icon = { Icon(t.icon, t.label) }, label = { Text(t.label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Lo.blue, selectedTextColor = Lo.blue, indicatorColor = Color.Transparent, unselectedIconColor = Lo.muted, unselectedTextColor = Lo.muted)
                    )
                }
            } }
        },
        floatingActionButton = {
            if (tab != Tab.More || sub == More.Projects || sub == More.Dashboard)
                FloatingActionButton(onClick = { capture = "" }, containerColor = Lo.blue, contentColor = Lo.onAccent, shape = androidx.compose.foundation.shape.CircleShape) { Icon(Icons.Filled.Add, "Quick add", modifier = Modifier.size(28.dp)) }
        },
        snackbarHost = { SnackbarHost(snack) }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (err.isNotEmpty()) Text(err, color = Color(0xFF5A3B00), fontSize = 12.sp, modifier = Modifier.fillMaxWidth().background(Lo.yellow).padding(horizontal = 12.dp, vertical = 6.dp))
            when (tab) {
                Tab.Inbox -> InboxScreen(model, onOpen = { openId = it })
                Tab.Todo -> TodoScreen(model, onOpen = { openId = it })
                Tab.Outline -> OutlineScreen(model, onOpen = { openId = it })
                Tab.Calendar -> CalendarScreen(model, onOpen = { openId = it })
                Tab.More -> {
                    val vid = viewId
                    if (vid != null) ViewResult(model, vid, onBack = { viewId = null }, onOpen = { openId = it })
                    else when (sub) {
                        null -> MoreScreen(model) { sub = it }
                        More.Dashboard -> DashboardScreen(model, onBack = { sub = null }, onOpen = { openId = it }, onView = { viewId = it }, onGo = { go(it) })
                        More.Projects -> ProjectsScreen(model, onBack = { sub = null }, onOpen = { openId = it })
                        More.Goals -> GoalsScreen(model, onBack = { sub = null }, onOpen = { openId = it })
                        More.Views -> ViewsScreen(model, onBack = { sub = null }, onPick = { viewId = it })
                        More.Review -> ReviewScreen(model, onBack = { sub = null }, onOpen = { openId = it })
                        More.Contexts -> Column { SubHeader("Contexts", { sub = null }); ContextsScreen(model) }
                        More.Settings -> Column { SubHeader("Settings", { sub = null }); SettingsScreen() }
                    }
                }
            }
        }
    }

    capture?.let { pre ->
        CaptureDialog(pre, onDismiss = { capture = null }, onAdd = { text, again ->
            Store.capture(text)
            scope.launch { snack.showSnackbar("Added to Inbox") }
            if (!again) capture = null else capture = ""
        })
    }
}

@Composable
fun CaptureDialog(initial: String, onDismiss: () -> Unit, onAdd: (String, Boolean) -> Unit) {
    var text by remember(initial) { mutableStateOf(initial) }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { try { fr.requestFocus() } catch (_: Exception) { } }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Lo.dialog,
        title = { Text("Add to Inbox") },
        text = {
            Column {
                OutlinedTextField(
                    value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().focusRequester(fr),
                    placeholder = { Text("What needs doing?") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) { onAdd(text, true); text = "" } })
                )
                Spacer(Modifier.height(6.dp))
                Text("Tip: @context  #tag  ! = star", color = Lo.muted, fontSize = 12.sp)
            }
        },
        confirmButton = { Button(onClick = { if (text.isNotBlank()) onAdd(text, false) }) { Text("Add") } },
        dismissButton = {
            Row {
                TextButton(onClick = { if (text.isNotBlank()) { onAdd(text, true); text = "" } }) { Text("Add another") }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

/* ------------------------------------ sign in ------------------------------------ */

@Composable
fun SignInScreen() {
    var step by rememberSaveable { mutableStateOf("email") }   // email | code | pair
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val err by Store.lastError

    fun run(block: suspend () -> Unit) {
        busy = true; msg = ""
        scope.launch {
            try { block() } catch (e: AuthError) { msg = e.message ?: "That didn't work" } catch (e: Exception) { msg = "Couldn't reach the server — check your connection" }
            busy = false
        }
    }

    Box(Modifier.fillMaxSize().background(Lo.panel).statusBarsPadding().imePadding(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(24.dp).width(420.dp).background(Lo.navy, RoundedCornerShape(18.dp)).padding(22.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("LifeOutline", style = MaterialTheme.typography.headlineSmall, color = Lo.text)
            Text("Sign in to see the same tasks as on the web.", color = Lo.muted)
            if (err.isNotEmpty() && msg.isEmpty()) Text(err, color = Lo.yellow, fontSize = 13.sp)
            when (step) {
                "email" -> {
                    OutlinedTextField(email, { email = it.trim() }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Go))
                    Button(enabled = !busy && email.contains("@"), onClick = { run { Store.sendCode(email); step = "code"; code = "" } }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Sending…" else "Email me a sign-in code") }
                    TextButton(onClick = { step = "pair"; code = ""; msg = "" }) { Text("Use a linking code from Q4 Habits instead") }
                }
                "code" -> {
                    Text("We emailed $email. Enter the code — or if the email has a link instead, long-press the link, copy it and paste it here.", color = Lo.muted, fontSize = 14.sp)
                    OutlinedTextField(code, { code = it }, label = { Text("Code or link") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
                    Button(enabled = !busy && code.isNotBlank(), onClick = { run { Store.verifyCodeOrLink(email, code) } }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Checking…" else "Sign in") }
                    Row {
                        TextButton(onClick = { run { Store.sendCode(email); msg = "Sent another email" } }) { Text("Send again") }
                        TextButton(onClick = { step = "email"; msg = "" }) { Text("Different email") }
                    }
                }
                else -> {
                    Text("Already signed in to Q4 Habits on another device? There, open Settings › Online storage › Link a phone or computer, and type the 10-character code shown.", color = Lo.muted, fontSize = 14.sp)
                    OutlinedTextField(code, { code = it.uppercase() }, label = { Text("Linking code") }, placeholder = { Text("ABCDE-FGHJK") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(enabled = !busy && code.filter { it.isLetterOrDigit() }.length == 10, onClick = { run { Store.pairCode(code) } }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Checking…" else "Link this phone") }
                    TextButton(onClick = { step = "email"; msg = "" }) { Text("Use an email code instead") }
                }
            }
            if (msg.isNotEmpty()) Text(msg, color = Lo.yellow, fontSize = 13.sp)
            Text("Note: this is LifeOutline Native, a separate app from the first Android version. Both share the same account and tasks.", color = Lo.muted, fontSize = 12.sp)
        }
    }
}
