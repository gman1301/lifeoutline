package com.zuzamedia.lonative.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zuzamedia.lonative.Model
import com.zuzamedia.lonative.Store
import com.zuzamedia.lonative.b
import com.zuzamedia.lonative.copy
import com.zuzamedia.lonative.d
import com.zuzamedia.lonative.i
import com.zuzamedia.lonative.isDate
import com.zuzamedia.lonative.isDateTime
import com.zuzamedia.lonative.list
import com.zuzamedia.lonative.newTask
import com.zuzamedia.lonative.parentId
import com.zuzamedia.lonative.prettyDate
import com.zuzamedia.lonative.prettyReminder
import com.zuzamedia.lonative.repeatText
import com.zuzamedia.lonative.s
import com.zuzamedia.lonative.setList
import com.zuzamedia.lonative.today
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

/** Full-screen task details, grouped in collapsible sections like the web app. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskDetails(m: Model, id: String, onClose: () -> Unit, onOpen: (String) -> Unit) {
    val t = m.tasks[id] ?: return
    fun save(f: (JSONObject) -> Unit) { val cur = Store.tasks[id] ?: return; val n = cur.copy(); f(n); Store.putTask(n) }

    // title and notes are saved shortly after typing stops, and when leaving
    var title by remember(id) { mutableStateOf(t.s("title")) }
    var note by remember(id) { mutableStateOf(t.s("note")) }
    LaunchedEffect(id, title) { delay(600); if (title != Store.tasks[id]?.s("title")) save { it.put("title", title) } }
    LaunchedEffect(id, note) { delay(800); if (note != Store.tasks[id]?.s("note")) save { it.put("note", note) } }
    DisposableEffect(id) { onDispose {
        val cur = Store.tasks[id]
        if (cur != null && (cur.s("title") != title || cur.s("note") != note)) Store.putTask(cur.copy().put("title", title).put("note", note))
    } }

    var picker by remember { mutableStateOf<String?>(null) }   // "move" | "dep"
    var confirmDel by remember { mutableStateOf(false) }
    var newSub by remember { mutableStateOf("") }
    val open = remember { mutableStateOf(setOf("Basics", "Dates", "Subtasks")) }
    val ctx = LocalContext.current
    val c = m.calc[id]

    Column(Modifier.fillMaxSize().background(Lo.navy).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Task", fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = { save { it.put("star", !it.b("star")) } }) { Icon(if (t.b("star")) Icons.Filled.Star else Icons.Outlined.StarOutline, "Star", tint = if (t.b("star")) Lo.yellow else Lo.muted) }
            IconButton(onClick = { save { it.put("flag", !it.b("flag")) } }) { Icon(if (t.b("flag")) Icons.Filled.Flag else Icons.Outlined.Flag, "Flag", tint = if (t.b("flag")) Lo.red else Lo.muted) }
            if (!t.b("isInbox")) IconButton(onClick = { confirmDel = true }) { Icon(Icons.Filled.Delete, "Delete", tint = Lo.muted) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // location breadcrumb — tap any part to open it
            val anc = m.ancestors(id)
            Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                Text("Outline", color = Lo.muted, fontSize = 13.sp)
                for (a in anc) { Text("  ›  ", color = Lo.muted, fontSize = 13.sp); Text(a.s("title").ifEmpty { "Untitled" }, color = Lo.teal, fontSize = 13.sp, modifier = Modifier.clickable { onOpen(a.s("id")) }) }
                if (!t.b("isInbox")) TextButton(onClick = { picker = "move" }) { Text("Move…", fontSize = 13.sp) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!t.b("folder") && !t.b("isInbox")) DoneBox(t)
                OutlinedTextField(title, { title = it }, modifier = Modifier.weight(1f), placeholder = { Text("Title") },
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 18.sp, color = Lo.text, textDecoration = if (t.b("done")) TextDecoration.LineThrough else null))
            }
            Text(m.why(t), color = Lo.muted, fontSize = 12.sp)

            Sec("Basics", open) {
                OutlinedTextField(note, { note = it }, label = { Text("Notes (Markdown)") }, modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp))
                Toggle("Folder (just for organizing)", t.b("folder")) { v -> save { it.put("folder", v); if (v) { it.put("done", false); it.put("doneAt", ""); it.put("project", false) } } }
                Toggle("Project", t.b("project")) { v -> save { it.put("project", v) } }
                Toggle("Do subtasks in order", t.b("seq")) { v -> save { it.put("seq", v) } }
                Toggle("Someday (keep out of To-Do)", t.b("hold")) { v -> save { it.put("hold", v) } }
                Pick("Goal for", linkedMapOf("" to "Not a goal") + com.zuzamedia.lonative.PERIODS, t.s("goal")) { k -> save { it.put("goal", k).put("goalAt", if (k.isEmpty()) "" else today()) } }
                Weight("Importance", t.i("imp", 100)) { v -> save { it.put("imp", v) } }
                Weight("Urgency", t.i("urg", 100)) { v -> save { it.put("urg", v) } }
                if (c != null) Text("Effective: importance ${c.imp.toInt()} · urgency ${c.urg.toInt()} · score ${m.score(c, t)}", color = Lo.muted, fontSize = 12.sp)
            }

            Sec("Dates", open) {
                DateRow("Start", t.s("start"), ctx) { v -> save { it.put("start", v) } }
                DateRow("Due", t.s("due"), ctx) { v -> save { it.put("due", v) } }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Reminder", Modifier.width(90.dp), color = Lo.muted)
                    TextButton(onClick = {
                        val base = if (isDateTime(t.s("rem"))) t.s("rem") else (t.s("due").ifEmpty { today() } + "T09:00")
                        val d = LocalDate.parse(base.substring(0, 10)); val tm = LocalTime.parse(base.substring(11))
                        DatePickerDialog(ctx, { _, y, mo, dd ->
                            TimePickerDialog(ctx, { _, h, mi ->
                                val v = "%04d-%02d-%02dT%02d:%02d".format(y, mo + 1, dd, h, mi); save { it.put("rem", v) }
                            }, tm.hour, tm.minute, android.text.format.DateFormat.is24HourFormat(ctx)).show()
                        }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                    }) { Text(if (isDateTime(t.s("rem"))) prettyReminder(t.s("rem")) else "Set reminder") }
                    if (t.s("rem").isNotEmpty()) IconButton(onClick = { save { it.put("rem", "") } }) { Icon(Icons.Filled.Close, "Clear", tint = Lo.muted) }
                }
                NumberRow("Show this many days before due", t.i("lead")) { v -> save { it.put("lead", v) } }
                if (c != null && (c.start != t.s("start") || c.due != t.s("due"))) Text("From parent tasks: " + listOfNotNull(c.start.takeIf { it.isNotEmpty() }?.let { "starts " + prettyDate(it) }, c.due.takeIf { it.isNotEmpty() }?.let { "due " + prettyDate(it) }).joinToString(" · "), color = Lo.muted, fontSize = 12.sp)
            }

            Sec("Repeat", open) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Every", color = Lo.muted)
                    OutlinedTextField(if (t.i("rn") > 0) t.i("rn").toString() else "", { v -> save { it.put("rn", v.filter { ch -> ch.isDigit() }.take(3).toIntOrNull() ?: 0) } },
                        modifier = Modifier.width(80.dp), singleLine = true, placeholder = { Text("off") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    var unitMenu by remember { mutableStateOf(false) }
                    val units = listOf("d" to "days", "w" to "weeks", "m" to "months", "y" to "years")
                    OutlinedButton(onClick = { unitMenu = true }) { Text(units.firstOrNull { it.first == t.s("ru").ifEmpty { "w" } }?.second ?: "weeks") }
                    DropdownMenu(unitMenu, { unitMenu = false }) { units.forEach { (k, l) -> DropdownMenuItem(text = { Text(l) }, onClick = { unitMenu = false; save { it.put("ru", k) } }) } }
                }
                if (t.i("rn") > 0) {
                    Toggle("Count from when I finish it", t.b("rafter")) { v -> save { it.put("rafter", v) } }
                    if (t.s("ru") == "w" && !t.b("rafter")) FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        DAY_NAMES.forEachIndexed { i, dn -> val k = i.toString(); val on = t.list("rdays").contains(k)
                            FilterChip(selected = on, border = chipBorder(on), onClick = { save { it.setList("rdays", if (on) it.list("rdays") - k else it.list("rdays") + k) } }, label = { Text(dn) }, colors = chipColors()) }
                    }
                    if (t.s("ru") == "m" && !t.b("rafter")) Toggle("Same weekday of the month (e.g. 2nd Tuesday)", t.s("rmon") == "nth") { v -> save { it.put("rmon", if (v) "nth" else "date") } }
                    Text(repeatText(t) + if (t.s("due").isEmpty() && t.s("start").isEmpty()) " — set a due date so it knows where to start" else "", color = Lo.muted, fontSize = 12.sp)
                }
            }

            Sec("Review & estimate", open) {
                NumberRow("Review every (days)", t.i("review")) { v -> save { it.put("review", minOf(v, 999)) } }
                if (t.i("review") > 0) Text(if (t.s("reviewed").isNotEmpty()) "Last reviewed " + prettyDate(t.s("reviewed")) + " · next " + prettyDate(com.zuzamedia.lonative.nextReview(t)) else "Not reviewed yet — it shows in Review now", color = Lo.muted, fontSize = 12.sp)
                if (com.zuzamedia.lonative.reviewDue(t)) OutlinedButton(onClick = { save { it.put("reviewed", today()) } }) { Text("Mark reviewed") }
                NumberRow("Estimate (minutes)", t.i("est")) { v -> save { it.put("est", v) } }
            }

            Sec("Contexts & tags", open) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    m.ctxs.values.sortedBy { it.s("name").lowercase() }.forEach { cx -> val cid = cx.s("id"); val on = t.list("ctx").contains(cid)
                        FilterChip(selected = on, border = chipBorder(on), onClick = { save { it.setList("ctx", if (on) it.list("ctx") - cid else it.list("ctx") + cid) } }, label = { Text(cx.s("name")) }, colors = chipColors()) }
                }
                if (m.ctxs.isEmpty()) Text("No contexts yet — add them in the Contexts tab, or type @name when capturing.", color = Lo.muted, fontSize = 12.sp)
                if (c != null && c.inherited) Text("Using its parent's contexts: " + c.ctx.mapNotNull { m.ctxs[it]?.s("name") }.joinToString(", "), color = Lo.muted, fontSize = 12.sp)
                var tags by remember(id) { mutableStateOf(t.list("tags").joinToString(", ")) }
                OutlinedTextField(tags, { tags = it }, label = { Text("Tags (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LaunchedEffect(tags) { delay(700); val l = tags.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }.distinct(); if (l != Store.tasks[id]?.list("tags")) save { it.setList("tags", l) } }
            }

            Sec("Waiting for", open) {
                val deps = t.list("deps")
                for (did in deps) { val dt = m.tasks[did]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text((dt?.s("title")?.ifEmpty { "Untitled" } ?: "(deleted task)") + if (dt?.b("done") == true) "  ✓" else "", color = if (dt?.b("done") == true) Lo.muted else Lo.text,
                            modifier = Modifier.weight(1f).clickable { if (dt != null) onOpen(did) })
                        IconButton(onClick = { save { it.setList("deps", it.list("deps") - did) } }) { Icon(Icons.Filled.Close, "Remove", tint = Lo.muted) }
                    }
                }
                TextButton(onClick = { picker = "dep" }) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(4.dp)); Text("This task waits for…") }
            }

            Sec("Subtasks", open) {
                val kids = m.kidsOf(id)
                for (k in kids) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onOpen(k.s("id")) }) {
                        DoneBox(k)
                        Text(k.s("title").ifEmpty { "Untitled" }, color = titleColor(m, k), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            textDecoration = if (k.b("done")) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f))
                        if (m.kidsOf(k.s("id")).isNotEmpty()) Text("${m.kidsOf(k.s("id")).size}", color = Lo.muted, fontSize = 12.sp)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(newSub, { newSub = it }, placeholder = { Text("Add a subtask") }, singleLine = true, modifier = Modifier.weight(1f))
                    IconButton(onClick = { if (newSub.isNotBlank()) { Store.putTask(newTask(newSub.trim(), id, m.ordEnd(id))); newSub = "" } }) { Icon(Icons.Filled.Add, "Add") }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (confirmDel) DeleteDialog(m, id, onDone = { confirmDel = false }, afterDelete = onClose)
    when (picker) {
        "move" -> TaskPicker(m, "Move to…", exclude = setOf(id) + m.descendants(id), allowTop = true, onDismiss = { picker = null }) { target ->
            picker = null
            moveTask(Store.model(), id, target, null)
        }
        "dep" -> TaskPicker(m, "Waits for which task?", exclude = setOf(id) + t.list("deps"), allowTop = false, onDismiss = { picker = null }) { target ->
            picker = null
            if (target != null) save { it.setList("deps", it.list("deps") + target); it.put("dep", "") }
        }
    }
}

@Composable
fun Sec(title: String, open: androidx.compose.runtime.MutableState<Set<String>>, content: @Composable () -> Unit) {
    val isOpen = title in open.value
    Column(Modifier.fillMaxWidth().background(Lo.panel, RoundedCornerShape(12.dp))) {
        Row(Modifier.fillMaxWidth().clickable { open.value = if (isOpen) open.value - title else open.value + title }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Lo.teal, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Icon(if (isOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = Lo.muted)
        }
        if (isOpen) Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

@Composable
fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) { Text(label, Modifier.weight(1f), color = Lo.text, fontSize = 14.sp); Switch(value, onChange) }
}

@Composable
fun Weight(label: String, value: Int, onChange: (Int) -> Unit) {
    var v by remember(value) { mutableStateOf(value.toFloat()) }
    Column {
        Text("$label  ${v.toInt()}", color = Lo.text, fontSize = 14.sp)
        Slider(value = v, onValueChange = { v = (it / 10).toInt() * 10f }, onValueChangeFinished = { onChange(v.toInt()) }, valueRange = 0f..200f, steps = 19,
            colors = SliderDefaults.colors(thumbColor = Lo.teal, activeTrackColor = Lo.blue, inactiveTrackColor = Lo.line))
    }
}

@Composable
fun DateRow(label: String, value: String, ctx: android.content.Context, onChange: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(90.dp), color = Lo.muted)
        TextButton(onClick = {
            val d = if (isDate(value)) LocalDate.parse(value) else LocalDate.now()
            DatePickerDialog(ctx, { _, y, mo, dd -> onChange("%04d-%02d-%02d".format(y, mo + 1, dd)) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
        }) { Text(if (isDate(value)) prettyDate(value) else "None") }
        if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Filled.Close, "Clear", tint = Lo.muted) }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = { onChange(today()) }) { Text("Today", fontSize = 12.sp) }
    }
}

@Composable
fun NumberRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Lo.text, fontSize = 14.sp)
        OutlinedTextField(if (value > 0) value.toString() else "", { s -> onChange(s.filter { it.isDigit() }.take(3).toIntOrNull() ?: 0) },
            modifier = Modifier.width(80.dp), singleLine = true, placeholder = { Text("0") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
    }
}

/** Searchable list of tasks for moving a task or picking a dependency. */
@Composable
fun TaskPicker(m: Model, title: String, exclude: Set<String>, allowTop: Boolean, onDismiss: () -> Unit, onPick: (String?) -> Unit) {
    var q by rememberSaveable { mutableStateOf("") }
    val all = remember(m) {
        val out = mutableListOf<Pair<JSONObject, Int>>()
        fun walk(p: String?, depth: Int) { for (k in m.kidsOf(p)) { out.add(k to depth); walk(k.s("id"), depth + 1) } }
        walk(null, 0); out
    }
    val shown = all.filter { (t, _) -> t.s("id") !in exclude && !t.b("done") && (q.isBlank() || t.s("title").contains(q, true)) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Lo.dialog,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, placeholder = { Text("Search") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    if (allowTop && q.isBlank()) item { Text("Top level of the outline", color = Lo.teal, modifier = Modifier.fillMaxWidth().clickable { onPick(null) }.padding(10.dp)) }
                    items(shown, key = { it.first.s("id") }) { (t, depth) ->
                        Text(t.s("title").ifEmpty { "Untitled" }, color = Lo.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().clickable { onPick(t.s("id")) }.padding(start = (10 + (if (q.isBlank()) depth * 14 else 0)).dp, top = 9.dp, bottom = 9.dp, end = 8.dp))
                        HorizontalDivider(color = Lo.line.copy(alpha = .4f))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
