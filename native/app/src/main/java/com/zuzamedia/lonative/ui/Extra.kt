package com.zuzamedia.lonative.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zuzamedia.lonative.BUILT
import com.zuzamedia.lonative.CalEvent
import com.zuzamedia.lonative.FIELDS
import com.zuzamedia.lonative.GROUPS
import com.zuzamedia.lonative.ISO_DATE
import com.zuzamedia.lonative.Model
import com.zuzamedia.lonative.PERIODS
import com.zuzamedia.lonative.SHOWS
import com.zuzamedia.lonative.SORTS
import com.zuzamedia.lonative.Store
import com.zuzamedia.lonative.addInt
import com.zuzamedia.lonative.allViews
import com.zuzamedia.lonative.b
import com.zuzamedia.lonative.calEvents
import com.zuzamedia.lonative.copy
import com.zuzamedia.lonative.dayDiff
import com.zuzamedia.lonative.goalProg
import com.zuzamedia.lonative.goalsIn
import com.zuzamedia.lonative.grouped
import com.zuzamedia.lonative.i
import com.zuzamedia.lonative.item
import com.zuzamedia.lonative.nextReview
import com.zuzamedia.lonative.normView
import com.zuzamedia.lonative.overdueOn
import com.zuzamedia.lonative.parseDate
import com.zuzamedia.lonative.periodRange
import com.zuzamedia.lonative.prettyDate
import com.zuzamedia.lonative.projects
import com.zuzamedia.lonative.reviewDue
import com.zuzamedia.lonative.rule
import com.zuzamedia.lonative.runView
import com.zuzamedia.lonative.s
import com.zuzamedia.lonative.today
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/* -------------------------------------- More --------------------------------------- */

enum class More(val label: String, val icon: ImageVector, val blurb: String) {
    Dashboard("Dashboard", Icons.Filled.Dashboard, "Where things stand at a glance"),
    Projects("Projects", Icons.Filled.Work, "Progress and next step for each project"),
    Goals("Goals", Icons.Filled.EmojiEvents, "Week, month, quarter and year goals"),
    Views("Views", Icons.Filled.ViewList, "Saved filters, built-in and your own"),
    Review("Review", Icons.Filled.RateReview, "Branches due for a scheduled look-over"),
    Contexts("Contexts", Icons.Filled.Label, "Where or how tasks get done"),
    Settings("Settings", Icons.Filled.Settings, "Account, ranking, reminders")
}

@Composable
fun MoreScreen(m: Model, onPick: (More) -> Unit) {
    val rv = remember(m) { m.tasks.values.count { reviewDue(it) } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        More.entries.forEach { e ->
            Row(Modifier.fillMaxWidth().background(Lo.panel, RoundedCornerShape(14.dp)).clickable { onPick(e) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(e.icon, null, tint = Lo.teal, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) { Text(e.label, color = Lo.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold); Text(e.blurb, color = Lo.muted, fontSize = 13.sp) }
                if (e == More.Review && rv > 0) Badge("$rv due", color = Lo.navy, bg = Lo.yellow)
            }
        }
    }
}

@Composable
fun SubHeader(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = Lo.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        actions()
    }
}

@Composable
fun Bar(pct: Float, height: Int = 8) {
    LinearProgressIndicator(progress = { pct.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(height.dp), color = Lo.teal, trackColor = Lo.line, drawStopIndicator = {})
}

@Composable
fun AddLine(hint: String, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    OutlinedTextField(text, { text = it }, placeholder = { Text(hint) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) { onAdd(text); text = "" } }),
        trailingIcon = { IconButton(onClick = { if (text.isNotBlank()) { onAdd(text); text = "" } }) { Icon(Icons.Filled.Add, "Add") } })
}

/* ------------------------------------ Calendar ------------------------------------- */

private fun d2s(d: LocalDate) = d.format(ISO_DATE)

@Composable
fun CalendarScreen(m: Model, onOpen: (String) -> Unit) {
    var mode by rememberSaveable { mutableStateOf("month") }    // day | 7 | 14 | month
    var day by rememberSaveable { mutableStateOf(today()) }
    var from by rememberSaveable { mutableStateOf(today()) }
    var month by rememberSaveable { mutableStateOf(today().substring(0, 7) + "-01") }
    val td = today()

    fun shift(dir: Int) {
        when (mode) {
            "day" -> { day = addInt(day, dir.toLong(), "d") }
            "7", "14" -> { from = addInt(from, dir * mode.toLong(), "d"); day = from }
            else -> { month = addInt(month, dir.toLong(), "m"); day = month }
        }
    }
    val title = when (mode) {
        "day" -> (if (day == td) "Today, " else "") + parseDate(day).format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
        "7", "14" -> prettyDate(from) + " – " + prettyDate(addInt(from, mode.toLong() - 1, "d"))
        else -> parseDate(month).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("day" to "Today", "7" to "7 days", "14" to "14 days", "month" to "Month").forEach { (k, l) ->
                FilterChip(selected = mode == k, border = chipBorder(mode == k), onClick = {
                    mode = k
                    if (k == "day") day = td
                    if (k == "7" || k == "14") { from = td; day = td }
                    if (k == "month") { month = day.substring(0, 7) + "-01" }
                }, label = { Text(l) }, colors = chipColors())
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { shift(-1) }) { Icon(Icons.Filled.ChevronLeft, "Previous") }
            Text(title, Modifier.weight(1f), color = Lo.text, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, textAlign = TextAlign.Center)
            IconButton(onClick = { shift(1) }) { Icon(Icons.Filled.ChevronRight, "Next") }
            TextButton(onClick = { day = td; from = td; month = td.substring(0, 7) + "-01" }) { Text("Today") }
        }

        when (mode) {
            "month" -> MonthGrid(m, month, day) { day = it }
            "7", "14" -> {
                val n = mode.toInt(); val last = addInt(from, n - 1L, "d"); val ev = remember(m, from, n) { m.calEvents(from, last) }
                Column(Modifier.padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0 until n) {
                        val k = addInt(from, i.toLong(), "d"); val e = ev[k] ?: emptyList()
                        Column(Modifier.fillMaxWidth().background(if (k == day) Lo.raised else Lo.panel, RoundedCornerShape(10.dp))
                            .border(1.dp, if (k == td) Lo.teal else Color.Transparent, RoundedCornerShape(10.dp)).clickable { day = k }.padding(10.dp)) {
                            Text(parseDate(k).format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())), color = if (k < td) Lo.muted else Lo.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            if (e.isEmpty()) Text("Nothing", color = Lo.muted, fontSize = 12.sp)
                            e.forEach { x -> EventChip(x) { onOpen(x.t.s("id")) } }
                        }
                    }
                }
            }
            else -> {}
        }

        // the chosen day's list, with quick add
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (mode != "day") Text((if (day == td) "Today, " else "") + parseDate(day).format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())), color = Lo.teal, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            AddLine("Add a task due this day…") { Store.capture(it, null, day) }
        }
        DayList(m, day, onOpen)
        Spacer(Modifier.height(90.dp))
    }
}

@Composable
fun EventChip(x: CalEvent, onClick: () -> Unit) {
    val col = when (x.kind) { "od" -> Lo.red; "done" -> Lo.muted; "rep" -> Lo.blue; "start" -> Lo.teal; "rem" -> Lo.yellow; else -> Lo.text }
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(col, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text((if (x.kind == "rem") x.label + " " else "") + x.t.s("title").ifEmpty { "Untitled" }, color = if (x.kind == "done") Lo.muted else Lo.text, fontSize = 13.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textDecoration = if (x.kind == "done") TextDecoration.LineThrough else null, modifier = Modifier.weight(1f))
        if (x.kind != "rem") Text(x.label, color = Lo.muted, fontSize = 11.sp)
    }
}

@Composable
fun MonthGrid(m: Model, month: String, day: String, onPick: (String) -> Unit) {
    val first = parseDate(month)
    val start = first.minusDays((first.dayOfWeek.value % 7).toLong())   // Sunday first, like the web app
    var days = (0 until 42).map { start.plusDays(it.toLong()) }
    while (days.size > 35 && days[days.size - 7].monthValue != first.monthValue) days = days.dropLast(7)
    val ev = remember(m, month) { m.calEvents(d2s(days.first()), d2s(days.last())) }
    val td = today()
    Column(Modifier.padding(horizontal = 6.dp)) {
        Row {
            (0 until 7).forEach { i -> Text(DayOfWeek.of(if (i == 0) 7 else i).getDisplayName(TextStyle.SHORT, Locale.getDefault()), Modifier.weight(1f), color = Lo.muted, fontSize = 11.sp, textAlign = TextAlign.Center) }
        }
        days.chunked(7).forEach { week ->
            Row {
                week.forEach { d ->
                    val k = d2s(d); val e = ev[k] ?: emptyList(); val other = d.monthValue != first.monthValue
                    Column(Modifier.weight(1f).aspectRatio(.78f).padding(1.5.dp)
                        .background(if (k == day) Lo.raised else Lo.panel, RoundedCornerShape(6.dp))
                        .border(1.dp, if (k == td) Lo.teal else Color.Transparent, RoundedCornerShape(6.dp))
                        .clickable { onPick(k) }.padding(3.dp)) {
                        Text("${d.dayOfMonth}", color = if (other) Lo.line else if (k == td) Lo.teal else Lo.text, fontSize = 12.sp, fontWeight = if (k == td) FontWeight.Bold else FontWeight.Normal)
                        e.take(2).forEach { x ->
                            val col = when (x.kind) { "od" -> Lo.red; "done" -> Lo.line; "rep" -> Lo.blue; "start" -> Lo.teal; "rem" -> Lo.yellow; else -> Lo.muted }
                            Text(x.t.s("title").ifEmpty { "Untitled" }, color = Lo.navy, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Clip, lineHeight = 9.sp,
                                modifier = Modifier.fillMaxWidth().padding(top = 1.dp).background(col, RoundedCornerShape(3.dp)).padding(horizontal = 2.dp))
                        }
                        if (e.size > 2) Text("+${e.size - 2}", color = Lo.muted, fontSize = 8.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun DayList(m: Model, day: String, onOpen: (String) -> Unit) {
    val de = remember(m, day) { m.calEvents(day, day)[day] ?: emptyList() }
    val od = remember(m, day) { if (day == today()) m.overdueOn() else emptyList() }
    Column {
        if (od.isNotEmpty()) { GroupHead("Overdue · ${od.size}"); od.forEach { TaskRow(m, it, true, onOpen); HorizontalDivider(color = Lo.line.copy(alpha = .4f)) } }
        if (od.isNotEmpty() && de.isNotEmpty()) GroupHead("Today")
        de.forEach { x ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(x.label, color = Lo.muted, fontSize = 11.sp, modifier = Modifier.padding(start = 12.dp).width(60.dp))
                Box(Modifier.weight(1f)) { TaskRow(m, x.t, true, onOpen) }
            }
            HorizontalDivider(color = Lo.line.copy(alpha = .4f))
        }
        if (od.isEmpty() && de.isEmpty()) Empty("Nothing on this day.")
    }
}

@Composable
fun GroupHead(text: String) {
    Text(text, color = Lo.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.fillMaxWidth().background(Lo.navy).padding(horizontal = 18.dp, vertical = 10.dp))
}

/* ------------------------------------- Projects ------------------------------------ */

@Composable
fun ProjectsScreen(m: Model, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val ps = remember(m) { m.projects() }
    Column(Modifier.fillMaxSize()) {
        SubHeader("Projects", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ps.isEmpty()) Empty("No projects yet. Open any task and switch on “Project”.")
            ps.forEach { p ->
                Column(Modifier.fillMaxWidth().background(Lo.panel, RoundedCornerShape(12.dp)).clickable { onOpen(p.t.s("id")) }.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.t.s("title").ifEmpty { "Untitled" }, color = if (p.t.b("done")) Lo.muted else Lo.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f),
                            textDecoration = if (p.t.b("done")) TextDecoration.LineThrough else null)
                        if (p.t.s("due").isNotEmpty() && !p.t.b("done")) DueBadge(p.t.s("due"))
                    }
                    Text(when {
                        p.t.b("done") -> "Completed"
                        p.next != null -> "Next: " + p.next.s("title").ifEmpty { "Untitled" }
                        p.total > 0 && p.total == p.done -> "All steps done — ready to close"
                        else -> "No available next action — add one"
                    }, color = if (p.next == null && !p.t.b("done")) Lo.yellow else Lo.muted, fontSize = 13.sp)
                    Bar(p.pct / 100f)
                    Text("${p.pct}% · ${p.done}/${p.total} steps", color = Lo.muted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(80.dp))
        }
    }
}

@Composable
fun DueBadge(due: String) {
    val d = dayDiff(due)
    Badge(com.zuzamedia.lonative.dueLabel(due), color = if (d < 0) Lo.text else if (d == 0L) Lo.navy else Lo.muted, bg = if (d < 0) Lo.red else if (d == 0L) Lo.yellow else Lo.raised)
}

/* --------------------------------------- Goals ------------------------------------- */

@Composable
fun GoalsSection(m: Model, p: String, label: String, onOpen: (String) -> Unit, allowAdd: Boolean = true) {
    val (a, b) = periodRange(p)
    val gs = m.goalsIn(p); val dn = gs.count { it.b("done") }
    Column(Modifier.fillMaxWidth().background(Lo.panel, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Lo.text, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, modifier = Modifier.weight(1f))
            Text(prettyDate(a) + " – " + prettyDate(b), color = Lo.muted, fontSize = 12.sp)
        }
        Bar(if (gs.isEmpty()) 0f else dn.toFloat() / gs.size)
        Text("$dn of ${gs.size} done", color = Lo.muted, fontSize = 12.sp)
        gs.forEach { t ->
            val kids = m.kidsOf(t.s("id")).isNotEmpty(); val pr = Math.round(m.goalProg(t) * 100).toInt()
            val old = t.s("goalAt").isNotEmpty() && t.s("goalAt") < a && !t.b("done")
            Row(Modifier.fillMaxWidth().clickable { onOpen(t.s("id")) }, verticalAlignment = Alignment.CenterVertically) {
                DoneBox(t)
                Column(Modifier.weight(1f)) {
                    Text(t.s("title").ifEmpty { "Untitled" }, color = titleColor(m, t), textDecoration = if (t.b("done")) TextDecoration.LineThrough else null)
                    val sub = listOfNotNull(if (kids) "$pr% of steps done" else null, if (old) "carried over from " + prettyDate(t.s("goalAt")) else null).joinToString(" · ")
                    if (sub.isNotEmpty()) Text(sub, color = Lo.muted, fontSize = 12.sp)
                    if (kids) Bar(pr / 100f, 5)
                }
                if (!t.b("done") && t.s("due").isNotEmpty()) DueBadge(t.s("due"))
            }
        }
        if (gs.isEmpty()) Text("No goals yet.", color = Lo.muted, fontSize = 13.sp)
        if (allowAdd) AddLine("Add a goal for ${label.lowercase()}…") { Store.addGoal(it, p) }
    }
}

@Composable
fun GoalsScreen(m: Model, onBack: () -> Unit, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        SubHeader("Goals", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PERIODS.forEach { (p, l) -> GoalsSection(m, p, l, onOpen) }
            Text("Turn any task into a goal from its details (“Goal for”). Unfinished goals stay until you finish them or change the period.", color = Lo.muted, fontSize = 12.sp)
            Spacer(Modifier.height(80.dp))
        }
    }
}

/* -------------------------------------- Review ------------------------------------- */

@Composable
fun ReviewScreen(m: Model, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val due = m.tasks.values.filter { reviewDue(it) }.sortedBy { it.s("title").lowercase() }
    val sched = m.tasks.values.filter { it.i("review") > 0 && !it.b("done") && !reviewDue(it) }.sortedBy { nextReview(it) }
    @Composable fun row(t: JSONObject, btn: Boolean) {
        Row(Modifier.fillMaxWidth().background(Lo.panel, RoundedCornerShape(10.dp)).clickable { onOpen(t.s("id")) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t.s("title").ifEmpty { "Untitled" }, color = Lo.text, fontSize = 15.sp)
                val r = t.i("review")
                Text("Every $r day" + (if (r > 1) "s" else "") + " · " + (if (t.s("reviewed").isNotEmpty()) "last reviewed " + prettyDate(t.s("reviewed")) else "never reviewed") + if (btn) "" else " · next " + prettyDate(nextReview(t)),
                    color = Lo.muted, fontSize = 12.sp)
            }
            if (btn) Button(onClick = { Store.putTask(t.copy().put("reviewed", today())) }) { Text("Reviewed") }
        }
    }
    Column(Modifier.fillMaxSize()) {
        SubHeader("Review", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Branches you asked to look over on a schedule. Open each, add next steps or re-prioritize, then mark it reviewed.", color = Lo.muted, fontSize = 13.sp)
            if (due.isEmpty()) Empty("You're all caught up. Set “Review every” on any task to schedule it here.")
            due.forEach { row(it, true) }
            if (sched.isNotEmpty()) { Text("Coming up", color = Lo.teal, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp)); sched.forEach { row(it, false) } }
            Spacer(Modifier.height(80.dp))
        }
    }
}

/* ------------------------------------- Dashboard ----------------------------------- */

@Composable
fun DashboardScreen(m: Model, onBack: () -> Unit, onOpen: (String) -> Unit, onView: (String) -> Unit, onGo: (String) -> Unit) {
    val td = today()
    val naAll = remember(m) { m.nextActions() }
    val na = naAll.filter { !it.t.b("done") }
    val leafOpen = remember(m) { m.tasks.values.filter { t -> val c = m.calc[t.s("id")]!!; !t.b("done") && !t.b("folder") && !t.b("isInbox") && !c.parentDone && !c.hold && !m.hasOpenKids(t.s("id")) } }
    val dueT = leafOpen.count { m.calc[it.s("id")]!!.due == td }
    val od = leafOpen.count { val d = m.calc[it.s("id")]!!.due; d.isNotEmpty() && d < td }
    val days = (0 until 7).map { addInt(td, it - 6L, "d") }
    val dc = days.map { d -> m.tasks.values.count { it.s("doneAt") == d } }
    val wk = dc.sum(); val mx = maxOf(1, dc.maxOrNull() ?: 1)
    val up = remember(m) { val ev = m.calEvents(addInt(td, 1, "d"), addInt(td, 7, "d")); ev.keys.sorted().flatMap { d -> ev[d]!!.filter { it.kind != "start" }.map { d to it } }.take(8) }
    val ps = remember(m) { m.projects().filter { !it.t.b("done") }.take(5) }
    val rv = m.tasks.values.count { reviewDue(it) }

    @Composable fun Tile(title: String, action: String? = null, onAction: () -> Unit = {}, content: @Composable () -> Unit) {
        Column(Modifier.fillMaxWidth().background(Lo.panel, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Lo.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                if (action != null) TextButton(onClick = onAction) { Text(action) }
            }
            content()
        }
    }
    @Composable fun Kpi(n: Int, label: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
        Column(modifier.background(bg, RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(10.dp)) {
            Text("$n", color = fg, fontSize = 26.sp, fontWeight = FontWeight.Bold); Text(label, color = fg, fontSize = 12.sp)
        }
    }

    Column(Modifier.fillMaxSize()) {
        SubHeader("Dashboard", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())) + " — where things stand.", color = Lo.muted, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Kpi(dueT, "Due today", if (dueT > 0) Lo.yellow else Lo.panel, if (dueT > 0) Lo.navy else Lo.text, Modifier.weight(1f)) { onView("b-week") }
                Kpi(od, "Overdue", if (od > 0) Lo.red else Lo.panel, Lo.text, Modifier.weight(1f)) { onView("b-od") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Kpi(na.size, "Next actions", Lo.panel, Lo.text, Modifier.weight(1f)) { onGo("todo") }
                Kpi(wk, "Done in 7 days", Lo.panel, Lo.text, Modifier.weight(1f)) { onView("b-done") }
            }
            Tile("Top next actions", "Open To-Do", { onGo("todo") }) {
                if (naAll.isEmpty()) Text("Nothing to do right now.", color = Lo.muted, fontSize = 13.sp)
                naAll.take(6).forEach { TaskRow(m, it.t, false, onOpen) }
            }
            Tile("Done, last 7 days") {
                Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                    dc.forEachIndexed { i, n ->
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            if (n > 0) Text("$n", color = Lo.text, fontSize = 11.sp)
                            Box(Modifier.fillMaxWidth().height((70f * n / mx).coerceAtLeast(2f).dp).background(if (n > 0) Lo.teal else Lo.line, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)))
                            Text(parseDate(days[i]).dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), color = Lo.muted, fontSize = 11.sp)
                        }
                    }
                }
                Text("$wk total", color = Lo.muted, fontSize = 12.sp)
            }
            Tile("Coming up this week", "Calendar", { onGo("calendar") }) {
                if (up.isEmpty()) Text("Nothing due in the next 7 days.", color = Lo.muted, fontSize = 13.sp)
                up.forEach { (d, x) ->
                    Row(Modifier.fillMaxWidth().clickable { onOpen(x.t.s("id")) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(parseDate(d).format(DateTimeFormatter.ofPattern("EEE d", Locale.getDefault())), color = Lo.muted, fontSize = 12.sp, modifier = Modifier.width(56.dp))
                        Text(x.t.s("title").ifEmpty { "Untitled" }, color = Lo.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(x.label, color = Lo.muted, fontSize = 11.sp)
                    }
                }
            }
            Tile("Projects", "All projects", { onGo("projects") }) {
                if (ps.isEmpty()) Text("No open projects.", color = Lo.muted, fontSize = 13.sp)
                ps.forEach { p ->
                    Column(Modifier.fillMaxWidth().clickable { onOpen(p.t.s("id")) }.padding(vertical = 3.dp)) {
                        Row { Text(p.t.s("title").ifEmpty { "Untitled" }, color = Lo.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${p.pct}%" + if (p.t.s("due").isNotEmpty()) " · " + prettyDate(p.t.s("due")) else "", color = Lo.muted, fontSize = 12.sp) }
                        Bar(p.pct / 100f, 6)
                    }
                }
            }
            Tile("Review", "Open", { onGo("review") }) {
                Text("$rv " + (if (rv == 1) "branch is" else "branches are") + " due for review", color = Lo.text)
            }
            Tile("Goals", "All goals", { onGo("goals") }) {
                PERIODS.forEach { (p, l) -> val gs = m.goalsIn(p); val dn = gs.count { it.b("done") }
                    Row { Text(l, color = Lo.text, modifier = Modifier.weight(1f)); Text("$dn of ${gs.size} done", color = Lo.muted, fontSize = 12.sp) }
                    Bar(if (gs.isEmpty()) 0f else dn.toFloat() / gs.size, 6)
                }
            }
            Spacer(Modifier.height(80.dp))
        }
    }
}

/* --------------------------------------- Views ------------------------------------- */

@Composable
fun ViewsScreen(m: Model, onBack: () -> Unit, onPick: (String) -> Unit) {
    var edit by remember { mutableStateOf<JSONObject?>(null) }
    val views = allViews(Store.views.values)
    Column(Modifier.fillMaxSize()) {
        SubHeader("Views", onBack) { IconButton(onClick = { edit = normView(JSONObject().put("name", "New view")) }) { Icon(Icons.Filled.Add, "New view") } }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Built-in", color = Lo.teal, fontWeight = FontWeight.SemiBold)
            views.filter { it.optBoolean("built") }.forEach { v -> ViewRow(m, v, onPick) }
            Text("Your views", color = Lo.teal, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
            val mine = views.filter { !it.optBoolean("built") }
            if (mine.isEmpty()) Text("None yet. Tap + to make one, or copy a built-in view and change it.", color = Lo.muted, fontSize = 13.sp)
            mine.forEach { v -> ViewRow(m, v, onPick) }
            OutlinedButton(onClick = { edit = normView(JSONObject().put("name", "New view")) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("New view") }
            Spacer(Modifier.height(80.dp))
        }
    }
    edit?.let { v -> ViewEditor(m, v, onDone = { edit = null }) }
}

@Composable
private fun ViewRow(m: Model, v: JSONObject, onPick: (String) -> Unit) {
    val n = remember(m, v.toString()) { m.runView(v).size }
    Row(Modifier.fillMaxWidth().background(Lo.panel, RoundedCornerShape(10.dp)).clickable { onPick(v.s("id")) }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(v.s("name"), color = Lo.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text("$n", color = Lo.muted, fontSize = 13.sp)
    }
}

@Composable
fun ViewResult(m: Model, id: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val v = allViews(Store.views.values).firstOrNull { it.s("id") == id } ?: run { onBack(); return }
    var edit by remember { mutableStateOf<JSONObject?>(null) }
    val list = remember(m, v.toString()) { m.runView(v) }
    val groups = remember(list, v.s("group")) { m.grouped(list, v.s("group")) }
    Column(Modifier.fillMaxSize()) {
        SubHeader(v.s("name"), onBack) {
            IconButton(onClick = {
                edit = if (v.optBoolean("built")) normView(v.copy().put("id", com.zuzamedia.lonative.newId()).put("name", v.s("name") + " (copy)")) else v
            }) { Icon(Icons.Filled.Edit, if (v.optBoolean("built")) "Copy and edit" else "Edit view") }
        }
        Text("${list.size} task" + (if (list.size == 1) "" else "s") + " · " + (SHOWS[v.s("show")] ?: "") + " · sorted by " + (SORTS[v.s("sort")] ?: "").lowercase(), color = Lo.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 14.dp))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            if (list.isEmpty()) Empty("No tasks match this view.")
            groups.forEach { (label, items) ->
                if (label.isNotEmpty()) GroupHead("$label · ${items.size}")
                items.forEach { x -> TaskRow(m, x.t, true, onOpen) }
            }
            Spacer(Modifier.height(80.dp))
        }
    }
    edit?.let { e -> ViewEditor(m, e, onDone = { edit = null }) }
}

/** Editor for a saved view: what to show, rules (with one level of groups), sort and grouping. */
@Composable
fun ViewEditor(m: Model, v0: JSONObject, onDone: () -> Unit) {
    var v by remember { mutableStateOf(normView(v0)) }
    var confirmDel by remember { mutableStateOf(false) }
    val exists = Store.views.containsKey(v0.s("id"))
    fun upd(f: (JSONObject) -> Unit) { val n = JSONObject(v.toString()); f(n); v = n }

    AlertDialog(
        onDismissRequest = onDone, containerColor = Lo.dialog,
        title = { Text(if (exists) "Edit view" else "New view") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(v.s("name"), { s -> upd { it.put("name", s.take(60)) } }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Pick("Show", SHOWS, v.s("show")) { k -> upd { it.put("show", k) } }
                Pick("Tasks must match", linkedMapOf("all" to "all rules", "any" to "any rule"), v.s("match")) { k -> upd { it.put("match", k) } }
                RulesEditor(m, v.getJSONArray("rules"), allowGroups = true) { arr -> upd { it.put("rules", arr) } }
                Pick("Sort by", SORTS, v.s("sort")) { k -> upd { it.put("sort", k) } }
                Pick("Group by", GROUPS, v.s("group")) { k -> upd { it.put("group", k) } }
                Text("Matching now: ${m.runView(v).size} tasks", color = Lo.muted, fontSize = 12.sp)
                if (exists) TextButton(onClick = { confirmDel = !confirmDel }) { Text(if (confirmDel) "Tap Delete below to confirm" else "Delete this view", color = Lo.red) }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (confirmDel) Store.deleteView(v0.s("id")) else Store.putView(v)
                onDone()
            }) { Text(if (confirmDel) "Delete" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } }
    )
}

@Composable
fun Pick(label: String, options: Map<String, String>, value: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Lo.muted, fontSize = 13.sp, modifier = Modifier.width(110.dp))
        Box {
            OutlinedButton(onClick = { open = true }) { Text(options[value] ?: value.ifEmpty { "Choose" }, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            DropdownMenu(open, { open = false }) { options.forEach { (k, l) -> DropdownMenuItem(text = { Text(l) }, onClick = { open = false; onPick(k) }) } }
        }
    }
}

@Composable
fun RulesEditor(m: Model, rules: JSONArray, allowGroups: Boolean, onChange: (JSONArray) -> Unit) {
    fun copyArr(): JSONArray = JSONArray(rules.toString())
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Rules", color = Lo.teal, fontWeight = FontWeight.SemiBold)
        for (i in 0 until rules.length()) {
            val r = rules.getJSONObject(i)
            Column(Modifier.fillMaxWidth().border(1.dp, Lo.line, RoundedCornerShape(8.dp)).padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (r.optBoolean("g")) "Group" else "Rule ${i + 1}", color = Lo.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = { val a = copyArr(); a.remove(i); onChange(a) }, modifier = Modifier.size(32.dp)) { Icon(Icons.Filled.Close, "Remove rule", tint = Lo.muted) }
                }
                if (r.optBoolean("g")) {
                    Pick("Match", linkedMapOf("all" to "all of these", "any" to "any of these"), r.optString("match", "all")) { k -> val a = copyArr(); a.getJSONObject(i).put("match", k); onChange(a) }
                    RulesEditor(m, r.optJSONArray("rules") ?: JSONArray(), allowGroups = false) { sub -> val a = copyArr(); a.getJSONObject(i).put("rules", sub); onChange(a) }
                } else RuleRow(m, r) { nr -> val a = copyArr(); a.put(i, nr); onChange(a) }
            }
        }
        Row {
            TextButton(onClick = { val a = copyArr(); a.put(rule("due", "overdue")); onChange(a) }) { Icon(Icons.Filled.Add, null); Text("Rule") }
            if (allowGroups) TextButton(onClick = { val a = copyArr(); a.put(JSONObject().put("g", true).put("match", "any").put("rules", JSONArray().put(rule("star", "is")))); onChange(a) }) { Icon(Icons.Filled.Add, null); Text("Group (any/all)") }
        }
    }
}

@Composable
fun RuleRow(m: Model, r: JSONObject, onChange: (JSONObject) -> Unit) {
    val f = r.optString("f"); val fd = FIELDS[f] ?: FIELDS["text"]!!
    val op = r.optString("op").takeIf { fd.ops.containsKey(it) } ?: fd.ops.keys.first()
    Pick("Field", FIELDS.mapValues { it.value.label }, f) { k -> onChange(rule(k)) }
    Pick("Condition", fd.ops, op) { k -> onChange(JSONObject(r.toString()).put("op", k)) }
    when (fd.value(op)) {
        "num", "text", "tag" -> OutlinedTextField(r.optString("v"), { s -> onChange(JSONObject(r.toString()).put("op", op).put("v", s)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(if (fd.value(op) == "num") "Number" else if (fd.value(op) == "tag") "Tag name" else "Text") },
            keyboardOptions = KeyboardOptions(keyboardType = if (fd.value(op) == "num") KeyboardType.Number else KeyboardType.Text))
        "ctx" -> Pick("Context", m.ctxs.values.sortedBy { it.s("name").lowercase() }.associate { it.s("id") to it.s("name") }, r.optString("v")) { k -> onChange(JSONObject(r.toString()).put("op", op).put("v", k)) }
        "task" -> {
            var pick by remember { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Branch", color = Lo.muted, fontSize = 13.sp, modifier = Modifier.width(110.dp))
                OutlinedButton(onClick = { pick = true }) { Text(m.tasks[r.optString("v")]?.s("title")?.ifEmpty { "Untitled" } ?: "Choose a task", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            if (pick) TaskPicker(m, "Inside which branch?", exclude = emptySet(), allowTop = false, onDismiss = { pick = false }) { id -> pick = false; if (id != null) onChange(JSONObject(r.toString()).put("op", op).put("v", id)) }
        }
        else -> {}
    }
}
