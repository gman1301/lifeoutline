package com.zuzamedia.lonative.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.zuzamedia.lonative.Model
import com.zuzamedia.lonative.Platform
import com.zuzamedia.lonative.Store
import com.zuzamedia.lonative.b
import com.zuzamedia.lonative.copy
import com.zuzamedia.lonative.d
import com.zuzamedia.lonative.dayDiff
import com.zuzamedia.lonative.dueLabel
import com.zuzamedia.lonative.list
import com.zuzamedia.lonative.newId
import com.zuzamedia.lonative.newTask
import com.zuzamedia.lonative.parentId
import com.zuzamedia.lonative.prettyReminder
import com.zuzamedia.lonative.s
import com.zuzamedia.lonative.today
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/* ------------------------------------ shared row ------------------------------------ */

@Composable
fun Badge(text: String, color: Color = Lo.muted, bg: Color = Lo.raised) {
    Text(text, color = color, fontSize = 11.sp, modifier = Modifier.background(bg, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
}

/** Little line of badges under a task: due date, reminder, contexts, tags. */
@Composable
fun TaskMeta(m: Model, t: JSONObject, showPath: Boolean) {
    val c = m.calc[t.s("id")] ?: return
    val bits = mutableListOf<String>()
    if (showPath && c.path.isNotEmpty()) bits.add(c.path.last())
    for (cid in c.ctx) m.ctxs[cid]?.let { bits.add(it.s("name")) }
    for (tag in t.list("tags")) bits.add("#$tag")
    val rem = t.s("rem").isNotEmpty() && !t.b("done")
    if (bits.isEmpty() && !rem) return
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 1.dp)) {
        if (rem) { Icon(Icons.Filled.Notifications, null, Modifier.size(12.dp), tint = Lo.muted); Spacer(Modifier.width(3.dp)) }
        Text(bits.joinToString("  ·  ").ifEmpty { prettyReminder(t.s("rem")) }, color = Lo.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Priority colour, TickTick-style: high red, medium amber, low blue, none grey. */
fun prioColor(imp: Double): Color = when { imp >= 150 -> Lo.red; imp >= 115 -> Lo.yellow; imp <= 70 -> Lo.blue; else -> Lo.muted }

@Composable
fun DoneBox(t: JSONObject, imp: Double = t.d("imp", 100.0)) {
    val col = prioColor(imp); val done = t.b("done")
    Box(Modifier.size(44.dp).clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { Store.toggleDone(t.s("id")) }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(19.dp).clip(RoundedCornerShape(5.dp))
            .background(if (done) Lo.muted.copy(alpha = .55f) else if (col == Lo.muted) Color.Transparent else col.copy(alpha = .10f))
            .border(1.6.dp, if (done) Color.Transparent else col, RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
            if (done) Icon(Icons.Filled.Check, "Done", tint = Color.White, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
fun DueText(m: Model, t: JSONObject) {
    val c = m.calc[t.s("id")] ?: return
    if (c.due.isEmpty() || t.b("done")) return
    val d = dayDiff(c.due)
    Text(dueLabel(c.due).removePrefix("Overdue ").let { if (d < 0) com.zuzamedia.lonative.prettyDate(c.due) else it }, fontSize = 12.sp,
        color = if (d < 0) Lo.red else if (d <= 1) Lo.blue else Lo.muted, modifier = Modifier.padding(start = 8.dp))
}

@Composable
fun titleColor(m: Model, t: JSONObject): Color = when {
    t.b("done") -> Lo.muted
    m.stepState(t) == "now" -> Lo.green
    m.stepState(t) == "later" -> Lo.muted
    else -> Lo.text
}

@Composable
fun TaskRow(m: Model, t: JSONObject, showPath: Boolean, onOpen: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().combinedClickableCompat { onOpen(t.s("id")) }.padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        DoneBox(t, m.calc[t.s("id")]?.imp ?: 100.0)
        Column(Modifier.weight(1f)) {
            Text(
                t.s("title").ifEmpty { "Untitled" }, color = titleColor(m, t), fontSize = 16.sp,
                textDecoration = if (t.b("done")) TextDecoration.LineThrough else null, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            TaskMeta(m, t, showPath)
        }
        if (t.b("flag")) Icon(Icons.Filled.Flag, "Flagged", tint = Lo.red, modifier = Modifier.padding(start = 6.dp).size(15.dp))
        if (t.b("star")) Icon(Icons.Filled.Star, "Starred", tint = Lo.yellow, modifier = Modifier.padding(start = 6.dp).size(15.dp))
        DueText(m, t)
    }
}

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.combinedClickableCompat(onLong: (() -> Unit)? = null, onClick: () -> Unit): Modifier = this.combinedClickable(onClick = onClick, onLongClick = onLong)

@Composable
fun Empty(text: String) {
    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { Text(text, color = Lo.muted) }
}

/* -------------------------------------- Inbox --------------------------------------- */

@Composable
fun InboxScreen(m: Model, onOpen: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val ib = m.inbox()
    val items = if (ib == null) emptyList() else m.kidsOf(ib.s("id"))
    Column(Modifier.fillMaxSize()) {
        androidx.compose.material3.TextField(
            value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            placeholder = { Text("+ Add task to Inbox", color = Lo.muted) }, singleLine = true, shape = RoundedCornerShape(10.dp),
            colors = androidx.compose.material3.TextFieldDefaults.colors(focusedContainerColor = Lo.panel, unfocusedContainerColor = Lo.panel, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) { Store.capture(text); text = "" } }),
            trailingIcon = { IconButton(onClick = { if (text.isNotBlank()) { Store.capture(text); text = "" } }) { Icon(Icons.Filled.Add, "Add") } }
        )
        if (items.isEmpty()) Empty("Inbox is empty. Capture ideas here, then sort them into your outline.")
        LazyColumn(Modifier.fillMaxSize()) {
            items(items, key = { it.s("id") }) { t ->
                TaskRow(m, t, false, onOpen)
            }
        }
    }
}

/* -------------------------------------- To-Do --------------------------------------- */

@Composable
fun TodoScreen(m: Model, onOpen: (String) -> Unit) {
    var filter by rememberSaveable { mutableStateOf(setOf<String>()) }
    var future by rememberSaveable { mutableStateOf(false) }
    val list = remember(m, filter, future) { m.nextActions(filter, future) }
    val usedCtx = m.ctxs.values.sortedBy { it.s("name").lowercase() }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = filter.isEmpty(), border = chipBorder(filter.isEmpty()), onClick = { filter = emptySet() }, label = { Text("All") }, colors = chipColors())
            for (c in usedCtx) {
                val id = c.s("id"); val closed = !m.ctxOpen(c)
                FilterChip(selected = id in filter, border = chipBorder(id in filter), onClick = { filter = if (id in filter) filter - id else filter + id },
                    label = { Text(c.s("name") + if (closed) " (closed)" else "") }, colors = chipColors())
            }
            FilterChip(selected = future, border = chipBorder(future), onClick = { future = !future }, label = { Text("Show upcoming") }, colors = chipColors())
        }
        val openItems = list.filter { !it.t.b("done") }
        val doneItems = list.filter { it.t.b("done") }
        var showDone by rememberSaveable { mutableStateOf(false) }
        Text("${openItems.size} next action" + (if (openItems.size == 1) "" else "s") + " · ranked", color = Lo.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
        if (list.isEmpty()) Empty("All clear. Nothing needs doing right now.")
        LazyColumn(Modifier.fillMaxSize()) {
            items(openItems, key = { it.t.s("id") }) { item ->
                Box(Modifier.graphicsLayer { alpha = if (item.future) .5f else 1f }) { TaskRow(m, item.t, true, onOpen) }
            }
            if (doneItems.isNotEmpty()) item(key = "_done") {
                Row(Modifier.fillMaxWidth().clickable { showDone = !showDone }.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Completed", color = Lo.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text("  ${doneItems.size}", color = Lo.muted, fontSize = 13.sp)
                    Spacer(Modifier.weight(1f))
                    Icon(if (showDone) Icons.Filled.ExpandMore else Icons.Filled.ChevronRight, null, tint = Lo.muted, modifier = Modifier.size(18.dp))
                }
            }
            if (showDone) items(doneItems, key = { "d" + it.t.s("id") }) { item -> TaskRow(m, item.t, true, onOpen) }
            item { Spacer(Modifier.height(96.dp)) }
        }
    }
}

@Composable
fun chipColors() = FilterChipDefaults.filterChipColors(
    containerColor = Lo.dialog, labelColor = Lo.muted, selectedContainerColor = Lo.tint, selectedLabelColor = Lo.blue
)

@Composable
fun chipBorder(selected: Boolean) = FilterChipDefaults.filterChipBorder(enabled = true, selected = selected, borderColor = Color.Transparent, selectedBorderColor = Color.Transparent)

/* ------------------------------------- Outline -------------------------------------- */

private data class Row1(val t: JSONObject, val depth: Int)

/** Moves a task to a new parent and position, keeping the Inbox pinned first. */
fun moveTask(m: Model, id: String, newParent: String?, beforeId: String?) {
    val t = m.tasks[id] ?: return
    if (t.b("isInbox")) return
    if (newParent != null && (newParent == id || m.descendants(id).contains(newParent))) return
    val sibs = m.kidsOf(newParent).filter { it.s("id") != id }
    var idx = if (beforeId == null) sibs.size else sibs.indexOfFirst { it.s("id") == beforeId }.let { if (it < 0) sibs.size else it }
    if (newParent == null && idx == 0 && sibs.firstOrNull()?.b("isInbox") == true) idx = 1
    val prev = sibs.getOrNull(idx - 1)?.d("ord"); val next = sibs.getOrNull(idx)?.d("ord")
    val ord = when { prev == null && next == null -> 1024.0; prev == null -> next!! - 1024; next == null -> prev + 1024; else -> (prev + next) / 2 }
    Store.putTask(t.copy().put("parent", newParent ?: JSONObject.NULL).put("ord", ord))
}

@Composable
fun OutlineScreen(m: Model, onOpen: (String) -> Unit) {
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    var hideDone by rememberSaveable { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf<Pair<String?, String?>?>(null) }  // parent, afterId
    var confirmDelete by remember { mutableStateOf<String?>(null) }

    val rows = remember(m, expanded.toMap(), hideDone) {
        val out = mutableListOf<Row1>()
        fun walk(p: String?, depth: Int) {
            for (k in m.kidsOf(p)) {
                if (hideDone && k.b("done")) continue
                out.add(Row1(k, depth))
                if (expanded[k.s("id")] == true) walk(k.s("id"), depth + 1)
            }
        }
        walk(null, 0); out
    }

    // drag state
    val rowH = 52.dp
    val rowPx = with(LocalDensity.current) { rowH.toPx() }
    val indentPx = with(LocalDensity.current) { 32.dp.toPx() }
    var dragId by remember { mutableStateOf<String?>(null) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    var dragDx by remember { mutableFloatStateOf(0f) }

    fun drop() {
        val id = dragId ?: return
        val from = rows.indexOfFirst { it.t.s("id") == id }
        dragId = null
        if (from < 0) return
        val shift = (dragDy / rowPx).roundToInt()
        val target = (from + shift).coerceIn(0, rows.size - 1)
        val moving = rows[from]
        val indent = (dragDx / indentPx).roundToInt()
        if (shift == 0) {
            // sideways only: right = make it a subtask of the row above, left = move it out a level
            if (indent > 0) { val above = rows.getOrNull(from - 1)?.takeIf { it.depth >= moving.depth } ?: return
                val newParent = if (above.depth == moving.depth) above.t.s("id") else m.ancestors(above.t.s("id")).getOrNull(moving.depth)?.s("id") ?: return
                expanded[newParent] = true; moveTask(m, id, newParent, null) }
            else if (indent < 0) { val p = moving.t.parentId() ?: return; val gp = m.tasks[p]?.parentId()
                val after = m.kidsOf(gp).let { s -> s.getOrNull(s.indexOfFirst { it.s("id") == p } + 1)?.s("id") }
                moveTask(m, id, gp, after) }
            return
        }
        val tgt = rows[target]
        if (tgt.t.s("id") == id || m.descendants(id).contains(tgt.t.s("id"))) return
        if (indent > 0 && shift > 0) { expanded[tgt.t.s("id")] = true; moveTask(m, id, tgt.t.s("id"), null); return }
        val p = tgt.t.parentId()
        if (shift < 0) moveTask(m, id, p, tgt.t.s("id"))
        else { val s = m.kidsOf(p); val after = s.getOrNull(s.indexOfFirst { it.s("id") == tgt.t.s("id") } + 1)?.s("id"); moveTask(m, id, p, after) }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Drag ⋮⋮ up/down to move · drag right to make a subtask", color = Lo.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { hideDone = !hideDone }) { Text(if (hideDone) "Show done" else "Hide done") }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(rows, key = { it.t.s("id") }) { r ->
                val t = r.t; val id = t.s("id")
                val hasKids = m.kidsOf(id).isNotEmpty()
                val isDrag = dragId == id
                Box {
                    Row(
                        Modifier.fillMaxWidth().height(rowH)
                            .zIndex(if (isDrag) 1f else 0f)
                            .graphicsLayer { if (isDrag) { translationY = dragDy; translationX = dragDx.coerceIn(-indentPx * 2, indentPx * 2); shadowElevation = 12f } }
                            .background(if (isDrag) Lo.raised else Color.Transparent)
                            .combinedClickableCompat(onLong = { menuFor = id }) { onOpen(id) }
                            .padding(start = (8 + r.depth * 18).dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                            if (hasKids) IconButton(onClick = { expanded[id] = !(expanded[id] ?: false) }, modifier = Modifier.size(28.dp)) {
                                Icon(if (expanded[id] == true) Icons.Filled.ExpandMore else Icons.Filled.ChevronRight, "Expand", tint = Lo.muted)
                            }
                        }
                        if (t.b("isInbox")) Icon(Icons.Filled.Inbox, null, tint = Lo.teal, modifier = Modifier.padding(horizontal = 12.dp).size(20.dp))
                        else if (t.b("folder")) Icon(Icons.Filled.Folder, null, tint = Lo.yellow, modifier = Modifier.padding(horizontal = 12.dp).size(20.dp))
                        else DoneBox(t)
                        Column(Modifier.weight(1f)) {
                            Text(t.s("title").ifEmpty { "Untitled" }, color = titleColor(m, t), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                fontWeight = if (hasKids || t.b("folder") || t.b("isInbox")) FontWeight.SemiBold else FontWeight.Normal,
                                textDecoration = if (t.b("done")) TextDecoration.LineThrough else null)
                            if (hasKids) { val (d, n) = m.leaves(id); if (n > 0) Text("$d/$n done" + if (t.b("seq")) " · in order" else "", color = Lo.muted, fontSize = 11.sp) }
                        }
                        if (t.b("star")) Icon(Icons.Filled.Star, null, tint = Lo.yellow, modifier = Modifier.size(16.dp))
                        IconButton(onClick = { adding = id to null; expanded[id] = true }) { Icon(Icons.Filled.Add, "Add subtask", tint = Lo.muted) }
                        if (!t.b("isInbox")) Icon(Icons.Filled.DragIndicator, "Drag to move", tint = Lo.muted, modifier = Modifier.size(40.dp).padding(8.dp)
                            .pointerInput(id, rows) {
                                detectDragGestures(
                                    onDragStart = { dragId = id; dragDy = 0f; dragDx = 0f },
                                    onDragEnd = { drop(); dragDy = 0f; dragDx = 0f },
                                    onDragCancel = { dragId = null; dragDy = 0f; dragDx = 0f },
                                    onDrag = { ch, amt -> ch.consume(); dragDy += amt.y; dragDx += amt.x }
                                )
                            })
                    }
                    DropdownMenu(expanded = menuFor == id, onDismissRequest = { menuFor = null }) {
                        DropdownMenuItem(text = { Text("Open") }, onClick = { menuFor = null; onOpen(id) })
                        DropdownMenuItem(text = { Text("Add subtask") }, onClick = { menuFor = null; expanded[id] = true; adding = id to null })
                        if (!t.b("isInbox")) {
                            DropdownMenuItem(text = { Text("Add task below") }, onClick = { menuFor = null; adding = t.parentId() to id })
                            DropdownMenuItem(text = { Text("Move up") }, onClick = { menuFor = null
                                val s = m.kidsOf(t.parentId()); val i = s.indexOfFirst { it.s("id") == id }; if (i > 0) moveTask(m, id, t.parentId(), s[i - 1].s("id")) })
                            DropdownMenuItem(text = { Text("Move down") }, onClick = { menuFor = null
                                val s = m.kidsOf(t.parentId()); val i = s.indexOfFirst { it.s("id") == id }; if (i >= 0 && i < s.size - 1) moveTask(m, id, t.parentId(), s.getOrNull(i + 2)?.s("id")) })
                            DropdownMenuItem(text = { Text("Make subtask of task above") }, onClick = { menuFor = null
                                val s = m.kidsOf(t.parentId()); val i = s.indexOfFirst { it.s("id") == id }; if (i > 0) { expanded[s[i - 1].s("id")] = true; moveTask(m, id, s[i - 1].s("id"), null) } })
                            if (t.parentId() != null) DropdownMenuItem(text = { Text("Move out one level") }, onClick = { menuFor = null
                                val p = t.parentId(); val gp = m.tasks[p]?.parentId(); val s = m.kidsOf(gp); moveTask(m, id, gp, s.getOrNull(s.indexOfFirst { it.s("id") == p } + 1)?.s("id")) })
                            DropdownMenuItem(text = { Text("Delete", color = Lo.red) }, leadingIcon = { Icon(Icons.Filled.Delete, null, tint = Lo.red) }, onClick = { menuFor = null; confirmDelete = id })
                        }
                    }
                }
                HorizontalDivider(color = Lo.line.copy(alpha = .35f))
            }
            item {
                TextButton(onClick = { adding = null to null }, modifier = Modifier.padding(8.dp)) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("Add top-level task") }
                Spacer(Modifier.height(80.dp))
            }
        }
    }

    adding?.let { (parent, after) ->
        var text by remember(adding) { mutableStateOf("") }
        fun add(keep: Boolean) {
            if (text.isBlank()) return
            val ord = if (after != null) m.ordAfter(parent, after) else Store.model().ordEnd(parent)
            Store.putTask(newTask(text.trim(), parent, ord)); text = ""
            if (!keep) adding = null
        }
        AlertDialog(
            onDismissRequest = { adding = null }, containerColor = Lo.dialog,
            title = { Text(if (parent == null) "New task" else "New task in “" + (m.tasks[parent]?.s("title") ?: "") + "”") },
            text = { OutlinedTextField(text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Title") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add(true) })) },
            confirmButton = { Button(onClick = { add(false) }) { Text("Add") } },
            dismissButton = { Row { TextButton(onClick = { add(true) }) { Text("Add another") }; TextButton(onClick = { adding = null }) { Text("Close") } } }
        )
    }
    confirmDelete?.let { id -> DeleteDialog(m, id, onDone = { confirmDelete = null }) }
}

@Composable
fun DeleteDialog(m: Model, id: String, onDone: () -> Unit, afterDelete: () -> Unit = {}) {
    val n = m.descendants(id).size
    AlertDialog(
        onDismissRequest = onDone, containerColor = Lo.dialog,
        title = { Text("Delete “" + (m.tasks[id]?.s("title")?.ifEmpty { "Untitled" } ?: "") + "”?") },
        text = { Text(if (n > 0) "This also deletes its $n subtask" + (if (n > 1) "s" else "") + ". The web app's daily backups can bring it back." else "The web app's daily backups can bring it back.") },
        confirmButton = { Button(onClick = { Store.deleteTasks(listOf(id) + m.descendants(id)); onDone(); afterDelete() }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } }
    )
}

/* ------------------------------------- Contexts ------------------------------------- */

val DAY_NAMES = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

@Composable
fun ContextsScreen(m: Model) {
    var edit by remember { mutableStateOf<JSONObject?>(null) }
    val list = m.ctxs.values.sortedBy { it.s("name").lowercase() }
    Column(Modifier.fillMaxSize()) {
        Text("Contexts are where or how you can do a task (@phone, @computer, @errands). Switch one off to hide its tasks from To-Do.", color = Lo.muted, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
        LazyColumn(Modifier.weight(1f)) {
            items(list, key = { it.s("id") }) { c ->
                val count = m.tasks.values.count { t -> !t.b("done") && t.list("ctx").contains(c.s("id")) }
                Row(Modifier.fillMaxWidth().combinedClickableCompat { edit = c }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.s("name"), color = Lo.text, fontSize = 16.sp)
                        val sched = if (c.b("sched")) "Open " + c.list("days").mapNotNull { it.toIntOrNull() }.sorted().joinToString(" ") { DAY_NAMES[it] } + " " + c.s("from") + "–" + c.s("to") else "Always available"
                        Text("$count open task" + (if (count == 1) "" else "s") + " · " + sched + if (c.b("sched") && !m.ctxOpen(c)) " · closed now" else "", color = Lo.muted, fontSize = 12.sp)
                    }
                    Switch(checked = c.optBoolean("open", true), onCheckedChange = { Store.putCtx(c.copy().put("open", it)) })
                }
                HorizontalDivider(color = Lo.line.copy(alpha = .5f))
            }
        }
        OutlinedButton(onClick = { edit = JSONObject().put("id", "").put("name", "@").put("open", true).put("sched", false).put("days", JSONArray(listOf("1", "2", "3", "4", "5"))).put("from", "09:00").put("to", "17:00") },
            modifier = Modifier.fillMaxWidth().padding(14.dp)) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("New context") }
    }
    edit?.let { c0 -> ContextDialog(c0, onDone = { edit = null }) }
}

@Composable
fun ContextDialog(c0: JSONObject, onDone: () -> Unit) {
    var name by remember { mutableStateOf(c0.s("name")) }
    var sched by remember { mutableStateOf(c0.b("sched")) }
    var days by remember { mutableStateOf(c0.list("days").toSet()) }
    var from by remember { mutableStateOf(c0.s("from").ifEmpty { "09:00" }) }
    var to by remember { mutableStateOf(c0.s("to").ifEmpty { "17:00" }) }
    var confirmDel by remember { mutableStateOf(false) }
    val isNew = c0.s("id").isEmpty()
    AlertDialog(
        onDismissRequest = onDone, containerColor = Lo.dialog,
        title = { Text(if (isNew) "New context" else "Edit context") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Only open at certain hours", Modifier.weight(1f)); Switch(sched, { sched = it }) }
                if (sched) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        DAY_NAMES.forEachIndexed { i, dn -> val k = i.toString()
                            FilterChip(selected = k in days, border = chipBorder(k in days), onClick = { days = if (k in days) days - k else days + k }, label = { Text(dn) }, colors = chipColors()) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(from, { from = it }, label = { Text("From (HH:MM)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(to, { to = it }, label = { Text("To (HH:MM)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                if (!isNew) TextButton(onClick = { confirmDel = true }) { Text("Delete context", color = Lo.red) }
                if (confirmDel) Text("Tap Delete again to remove it from all tasks.", color = Lo.yellow, fontSize = 12.sp)
            }
        },
        confirmButton = {
            Button(onClick = {
                val n = name.trim()
                val ok = Regex("^\\d{2}:\\d{2}$")
                if (confirmDel) { Store.deleteCtx(c0.s("id")); onDone() }
                else if (n.isNotEmpty() && n != "@") {
                    Store.putCtx(c0.copy().put("id", c0.s("id").ifEmpty { newId() }).put("name", n).put("sched", sched)
                        .put("days", JSONArray(days.sortedBy { it.toIntOrNull() ?: 0 })).put("from", if (ok.matches(from)) from else "09:00").put("to", if (ok.matches(to)) to else "17:00"))
                    onDone()
                }
            }) { Text(if (confirmDel) "Delete" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } }
    )
}

/* ------------------------------------- Settings ------------------------------------- */

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val rev by Store.rev
    val last by Store.lastSync
    val syncing by Store.syncing
    val cfg = remember(rev) { Store.cfg }
    var confirmOut by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Section("Account") {
            Text("Signed in as " + Store.email.ifEmpty { "your account" }, color = Lo.text)
            Text(
                (if (last > 0) "Last synced " + android.text.format.DateUtils.getRelativeTimeSpanString(last) else "Not synced yet") +
                    (if (Store.pendingCount() > 0) " · ${Store.pendingCount()} change(s) waiting to upload" else ""), color = Lo.muted, fontSize = 13.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !syncing, onClick = { scope.launch { Store.sync() } }) { Text(if (syncing) "Syncing…" else "Sync now") }
                OutlinedButton(onClick = { confirmOut = true }) { Text("Sign out") }
            }
        }
        Section("To-Do") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Hide Inbox items from To-Do", color = Lo.text); Text("Keep unsorted ideas out of your next actions", color = Lo.muted, fontSize = 12.sp) }
                Switch(cfg.optBoolean("ibHide", false), { Store.putCfg(cfg.copy().put("ibHide", it)) })
            }
            Text("How To-Do is ranked: importance × urgency × a due-date boost, plus bonuses. Set a weight to 0 to ignore it.", color = Lo.muted, fontSize = 12.sp)
            CfgSlider("Importance weight", "wi", 3f, 12, cfg) { "×" + fmtW(it) }
            CfgSlider("Urgency weight", "wu", 3f, 12, cfg) { "×" + fmtW(it) }
            CfgSlider("Due-date boost", "wd", 3f, 12, cfg) { "×" + fmtW(it) }
            CfgSlider("Star bonus", "ws", 200f, 20, cfg) { "+" + it.toInt() + "%" }
            CfgSlider("Flag bonus", "wf", 200f, 20, cfg) { "+" + it.toInt() + "%" }
            CfgSlider("Goal bonus", "wg", 200f, 20, cfg) { "+" + it.toInt() + "%" }
        }
        Section("Reminders") {
            val exact = Platform.canExact(ctx)
            Text(if (exact) "Reminders ring at the exact time." else "Reminders may arrive a few minutes late. Allow exact alarms to fix this.", color = Lo.muted, fontSize = 13.sp)
            if (!exact && Build.VERSION.SDK_INT >= 31) OutlinedButton(onClick = {
                ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName)))
            }) { Text("Allow exact alarms") }
            OutlinedButton(onClick = {
                val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                ctx.startActivity(i)
            }) { Text("Notification settings") }
        }
        Section("Phone extras") {
            Text("• Home-screen widget: long-press your home screen › Widgets › LifeOutline Native.\n• Share any text or link to “Add to LifeOutline Inbox”.\n• Long-press the app icon for Quick add.", color = Lo.muted, fontSize = 13.sp)
        }
        Section("About") {
            Text("LifeOutline Native " + versionName(ctx) + ". The table view, templates, multi-select editing, undo, calendar file import/export and backups are in the web app — your tasks are the same in both.", color = Lo.muted, fontSize = 13.sp)
        }
    }
    if (confirmOut) AlertDialog(
        onDismissRequest = { confirmOut = false }, containerColor = Lo.dialog,
        title = { Text("Sign out?") },
        text = { Text(if (Store.pendingCount() > 0) "${Store.pendingCount()} change(s) haven't uploaded yet and will be lost. Sync first if you're online." else "Your tasks stay safe in your account.") },
        confirmButton = { Button(onClick = { confirmOut = false; Store.signOut() }) { Text("Sign out") } },
        dismissButton = { TextButton(onClick = { confirmOut = false }) { Text("Cancel") } }
    )
}

fun versionName(ctx: android.content.Context): String = try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" } catch (e: Exception) { "" }

@Composable
fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Lo.panel, RoundedCornerShape(14.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = Lo.teal, fontWeight = FontWeight.SemiBold)
        content()
    }
}


fun fmtW(v: Float): String = ("%.2f".format(java.util.Locale.US, v)).trimEnd('0').trimEnd('.')

@Composable
fun CfgSlider(label: String, key: String, max: Float, steps: Int, cfg: JSONObject, fmt: (Float) -> String) {
    val def = if (key in listOf("wi", "wu", "wd")) 1.0 else 0.0
    var v by remember(cfg.toString(), key) { mutableStateOf(cfg.optDouble(key, def).let { if (it.isNaN()) def else it }.toFloat()) }
    Column {
        Text(label + "  " + fmt(v), color = Lo.text, fontSize = 14.sp)
        androidx.compose.material3.Slider(value = v, onValueChange = { x -> val step = max / steps; v = Math.round(x / step) * step },
            onValueChangeFinished = { Store.putCfg(Store.cfg.copy().put(key, v.toDouble())) }, valueRange = 0f..max, steps = steps - 1)
    }
}
