package com.zuzamedia.lonative

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/* Logic for Views, Calendar, Goals, Projects, Review and the Dashboard — ported from the web app. */

fun addInt(s: String, n: Long, u: String): String {
    val d = if (isDate(s)) parseDate(s) else LocalDate.now()
    return when (u) { "d" -> d.plusDays(n); "w" -> d.plusWeeks(n); "m" -> d.plusMonths(n); "y" -> d.plusYears(n); else -> d }.format(ISO_DATE)
}

/* ------------------------------------- Review ------------------------------------- */

fun reviewDue(t: JSONObject): Boolean = t.i("review") > 0 && !t.b("done") && (t.s("reviewed").isEmpty() || addInt(t.s("reviewed"), t.i("review").toLong(), "d") <= today())
fun nextReview(t: JSONObject): String = addInt(t.s("reviewed"), t.i("review").toLong(), "d")

/* ------------------------------------- Status ------------------------------------- */

fun Model.status(t: JSONObject): String {
    val c = calc[t.s("id")] ?: return ""
    return when {
        t.b("folder") || t.b("isInbox") -> "Folder"
        t.b("done") -> "Done"
        c.parentDone -> "Parent done"
        c.hold -> "Someday"
        hasOpenKids(t.s("id")) -> "Has open subtasks"
        blocked(t).isNotEmpty() -> "Waiting"
        c.start.isNotEmpty() && c.start > today() -> "Scheduled"
        ctxOff(c) -> "Context closed"
        else -> "Next action"
    }
}

fun Model.item(t: JSONObject): Item { val c = calc[t.s("id")]!!; return Item(t, c, score(c, t), c.start.isNotEmpty() && c.start > today()) }

/* -------------------------------------- Views ------------------------------------- */

val SHOWS = linkedMapOf("next" to "Next actions only", "open" to "All open tasks", "waiting" to "Waiting or scheduled", "done" to "Completed tasks", "all" to "Everything")
val SORTS = linkedMapOf("score" to "Score", "due" to "Due date", "start" to "Start date", "rem" to "Reminder", "imp" to "Importance", "title" to "Title", "created" to "Newest", "doneAt" to "Recently completed")
val GROUPS = linkedMapOf("none" to "No grouping", "context" to "Context", "due" to "Due date", "parent" to "Parent task")

class Field(val label: String, val ops: LinkedHashMap<String, String>, val value: (String) -> String = { "" })
val FIELDS: LinkedHashMap<String, Field> = linkedMapOf(
    "ctx" to Field("Context", linkedMapOf("has" to "includes", "not" to "does not include")) { "ctx" },
    "goal" to Field("Goal", linkedMapOf("any" to "is any goal", "w" to "is a week goal", "m" to "is a month goal", "q" to "is a quarter goal", "y" to "is a year goal", "none" to "is not a goal")),
    "tag" to Field("Tag", linkedMapOf("has" to "includes", "not" to "does not include")) { "tag" },
    "due" to Field("Due date", linkedMapOf("overdue" to "is overdue", "today" to "is today", "within" to "is within (days)", "any" to "is set", "none" to "is empty")) { if (it == "within") "num" else "" },
    "start" to Field("Start date", linkedMapOf("started" to "has started", "future" to "is in the future", "none" to "is empty")),
    "flag" to Field("Flagged", linkedMapOf("is" to "is yes", "not" to "is no")),
    "star" to Field("Starred", linkedMapOf("is" to "is yes", "not" to "is no")),
    "project" to Field("Is a project", linkedMapOf("is" to "is yes", "not" to "is no")),
    "hold" to Field("Someday", linkedMapOf("is" to "is yes", "not" to "is no")),
    "repeat" to Field("Repeating", linkedMapOf("is" to "is yes", "not" to "is no")),
    "reminder" to Field("Has reminder", linkedMapOf("is" to "is yes", "not" to "is no")),
    "imp" to Field("Importance", linkedMapOf("gte" to "is at least", "lte" to "is at most")) { "num" },
    "urg" to Field("Urgency", linkedMapOf("gte" to "is at least", "lte" to "is at most")) { "num" },
    "est" to Field("Estimate (min)", linkedMapOf("lte" to "is at most", "gte" to "is at least")) { "num" },
    "text" to Field("Text", linkedMapOf("contains" to "contains")) { "text" },
    "under" to Field("Inside branch", linkedMapOf("in" to "is")) { "task" },
    "doneIn" to Field("Completed", linkedMapOf("within" to "within last (days)")) { "num" }
)

fun rule(f: String = "text", op: String = "", v: String = ""): JSONObject = JSONObject().put("f", f).put("op", op.ifEmpty { FIELDS[f]?.ops?.keys?.first() ?: "" }).put("v", v)

fun normView(o: JSONObject, id: String? = null): JSONObject {
    fun nr(r: JSONObject) = JSONObject().put("f", r.optString("f", "text").ifEmpty { "text" }).put("op", r.optString("op", "")).put("v", if (r.isNull("v")) "" else r.optString("v", ""))
    val rules = JSONArray()
    val src = o.optJSONArray("rules") ?: JSONArray()
    for (i in 0 until minOf(src.length(), 20)) {
        val r = src.optJSONObject(i) ?: continue
        if (r.optBoolean("g")) {
            val sub = JSONArray(); val sr = r.optJSONArray("rules") ?: JSONArray()
            for (j in 0 until minOf(sr.length(), 20)) sr.optJSONObject(j)?.let { sub.put(nr(it)) }
            rules.put(JSONObject().put("g", true).put("match", if (r.optString("match") == "any") "any" else "all").put("rules", sub))
        } else rules.put(nr(r))
    }
    return JSONObject().put("id", id ?: o.optString("id").ifEmpty { newId() }).put("name", o.optString("name", "View").ifEmpty { "View" }.take(60))
        .put("show", if (SHOWS.containsKey(o.optString("show"))) o.optString("show") else "open")
        .put("match", if (o.optString("match") == "any") "any" else "all").put("rules", rules)
        .put("sort", if (SORTS.containsKey(o.optString("sort"))) o.optString("sort") else "score")
        .put("group", if (GROUPS.containsKey(o.optString("group"))) o.optString("group") else "none")
}

private fun bv(id: String, name: String, show: String, sort: String = "score", group: String = "none", vararg rules: JSONObject): JSONObject =
    normView(JSONObject().put("id", id).put("name", name).put("show", show).put("sort", sort).put("group", group).put("rules", JSONArray(rules.toList()))).put("built", true)

val BUILT: List<JSONObject> = listOf(
    bv("b-next", "Next actions", "next"),
    bv("b-all", "All open tasks", "open", "due"),
    bv("b-goals", "Goals", "open", "due", "none", rule("goal", "any")),
    bv("b-star", "Starred", "open", "score", "none", rule("star", "is")),
    bv("b-od", "Overdue", "open", "due", "none", rule("due", "overdue")),
    bv("b-week", "Due in 7 days", "open", "due", "due", rule("due", "within", "7")),
    bv("b-quick", "Quick wins", "next", "score", "none", rule("est", "lte", "15"), rule("est", "gte", "1")),
    bv("b-wait", "Waiting & scheduled", "waiting", "start"),
    bv("b-rem", "Reminders", "open", "rem", "none", rule("reminder", "is")),
    bv("b-done", "Done this week", "done", "doneAt", "none", rule("doneIn", "within", "7"))
)

fun allViews(custom: Collection<JSONObject>): List<JSONObject> = BUILT + custom.map { normView(it) }.sortedBy { it.s("name").lowercase() }

private fun hasTag(t: JSONObject, g: String) = t.list("tags").any { it.equals(g, true) }

fun Model.evalRule(t: JSONObject, c: Calc, r: JSONObject): Boolean {
    if (r.optBoolean("g")) {
        val rs = r.optJSONArray("rules") ?: return true
        if (rs.length() == 0) return true
        val res = (0 until rs.length()).map { evalRule(t, c, rs.getJSONObject(it)) }
        return if (r.optString("match") == "any") res.any { it } else res.all { it }
    }
    val v = r.optString("v", ""); val n = v.toDoubleOrNull() ?: 0.0; val op = r.optString("op")
    return when (r.optString("f")) {
        "ctx" -> if (op == "not") !c.ctx.contains(v) else c.ctx.contains(v)
        "goal" -> when (op) { "any" -> t.s("goal").isNotEmpty(); "none" -> t.s("goal").isEmpty(); else -> t.s("goal") == op }
        "tag" -> if (op == "not") !hasTag(t, v) else hasTag(t, v)
        "flag", "star", "project", "hold" -> if (op == "not") !t.b(r.optString("f")) else t.b(r.optString("f"))
        "repeat" -> if (op == "not") t.i("rn") <= 0 else t.i("rn") > 0
        "reminder" -> if (op == "not") t.s("rem").isEmpty() else t.s("rem").isNotEmpty()
        "due" -> { val d = c.due; if (op == "none") d.isEmpty() else if (d.isEmpty()) false else { val k = dayDiff(d); when (op) { "overdue" -> k < 0; "today" -> k == 0L; "within" -> k <= n; else -> true } } }
        "start" -> { val d = c.start; if (op == "none") d.isEmpty() else if (d.isEmpty()) op == "started" else if (op == "future") d > today() else d <= today() }
        "text" -> (t.s("title") + " " + t.s("note")).contains(v, true)
        "imp" -> if (op == "lte") c.imp <= n else c.imp >= n
        "urg" -> if (op == "lte") c.urg <= n else c.urg >= n
        "est" -> if (op == "lte") t.d("est") <= n else t.d("est") >= n
        "under" -> t.s("id") == v || ancestors(t.s("id")).any { it.s("id") == v }
        "doneIn" -> t.b("done") && t.s("doneAt").isNotEmpty() && dayDiff(t.s("doneAt")) >= -n
        else -> true
    }
}

fun Model.runView(v: JSONObject): List<Item> {
    val all = tasks.values; val td = today()
    val show = v.optString("show")
    var r: List<JSONObject> = when (show) {
        "next" -> nextActions().map { it.t }
        "open" -> all.filter { !it.b("done") && !it.b("folder") && !it.b("isInbox") && calc[it.s("id")]?.parentDone != true }
        "waiting" -> all.filter { t -> val c = calc[t.s("id")]!!
            !t.b("done") && !t.b("folder") && !t.b("isInbox") && !c.parentDone && !hasOpenKids(t.s("id")) && (blocked(t).isNotEmpty() || (c.start.isNotEmpty() && c.start > td)) }
        "done" -> all.filter { it.b("done") }
        else -> all.toList()
    }
    val rules = v.optJSONArray("rules") ?: JSONArray()
    if (rules.length() > 0) {
        val any = v.optString("match") == "any"
        r = r.filter { t -> val c = calc[t.s("id")] ?: return@filter false
            val res = (0 until rules.length()).map { evalRule(t, c, rules.getJSONObject(it)) }
            if (any) res.any { it } else res.all { it } }
    }
    val items = r.mapNotNull { t -> if (calc.containsKey(t.s("id"))) item(t) else null }
    fun z(s: String) = s.ifEmpty { "9999" }
    val cmp: Comparator<Item> = when (v.optString("sort")) {
        "due" -> compareBy<Item> { z(it.c.due) }.thenByDescending { it.score }
        "start" -> compareBy { z(it.c.start) }
        "rem" -> compareBy { z(it.t.s("rem")) }
        "imp" -> compareByDescending { it.c.imp }
        "title" -> compareBy { it.t.s("title").lowercase() }
        "created" -> compareByDescending { it.t.s("created") }
        "doneAt" -> compareByDescending { it.t.s("doneAt") }
        else -> compareByDescending { it.score }
    }
    return items.sortedWith(cmp)
}

/** Splits a list into labelled groups the way the web app does. */
fun Model.grouped(list: List<Item>, group: String): List<Pair<String, List<Item>>> {
    when (group) {
        "context" -> {
            val g = LinkedHashMap<String, MutableList<Item>>()
            for (x in list) { val k = x.c.ctx.filter { ctxs.containsKey(it) }.ifEmpty { listOf("_") }; for (key in k) g.getOrPut(key) { mutableListOf() }.add(x) }
            return g.entries.sortedWith(compareBy<Map.Entry<String, MutableList<Item>>> { it.key == "_" }.thenBy { ctxs[it.key]?.s("name")?.lowercase() ?: "" })
                .map { (if (it.key == "_") "No context" else ctxs[it.key]!!.s("name")) to it.value }
        }
        "parent" -> {
            val g = LinkedHashMap<String, MutableList<Item>>()
            for (x in list) { val p = x.t.parentId()?.takeIf { tasks.containsKey(it) } ?: "_"; g.getOrPut(p) { mutableListOf() }.add(x) }
            return g.map { (k, v) -> (if (k == "_") "Top level" else tasks[k]!!.s("title").ifEmpty { "Untitled" }) to v }
        }
        "due" -> {
            val used = HashSet<Item>(); val out = mutableListOf<Pair<String, List<Item>>>()
            val bk: List<Pair<String, (Item) -> Boolean>> = listOf(
                "Overdue" to { x -> x.c.due.isNotEmpty() && dayDiff(x.c.due) < 0 },
                "Today" to { x -> x.c.due.isNotEmpty() && dayDiff(x.c.due) == 0L },
                "Next 7 days" to { x -> x.c.due.isNotEmpty() && dayDiff(x.c.due) <= 7 },
                "Later" to { x -> x.c.due.isNotEmpty() },
                "No due date" to { _ -> true })
            for ((name, f) in bk) { val it = list.filter { x -> x !in used && f(x) }; used.addAll(it); if (it.isNotEmpty()) out.add(name to it) }
            return out
        }
        else -> return listOf("" to list)
    }
}

/* ------------------------------------ Calendar ------------------------------------ */

data class CalEvent(val t: JSONObject, val kind: String, val label: String, val time: String = "")

fun Model.calEvents(a: String, b: String): Map<String, List<CalEvent>> {
    val ev = HashMap<String, MutableList<CalEvent>>()
    fun add(d: String, e: CalEvent) { if (d >= a && d <= b) ev.getOrPut(d) { mutableListOf() }.add(e) }
    val td = today()
    for (t in tasks.values) {
        val due = t.s("due")
        if (isDate(due)) {
            add(due, CalEvent(t, if (t.b("done")) "done" else if (due < td) "od" else "due", "Due"))
            if (t.i("rn") > 0 && !t.b("done") && !t.b("rafter")) { var d = due; var n = 0; while (n++ < 400) { d = nextDate(d, t); if (d > b) break; add(d, CalEvent(t, "rep", "Repeats")) } }
        }
        if (isDate(t.s("start")) && !t.b("done") && t.s("start") != due) add(t.s("start"), CalEvent(t, "start", "Starts"))
        if (isDateTime(t.s("rem")) && !t.b("done")) add(t.s("rem").substring(0, 10), CalEvent(t, "rem", prettyReminder(t.s("rem")).substringAfter(" ", ""), t.s("rem").substring(11)))
    }
    return ev.mapValues { (_, l) -> l.sortedBy { it.time.ifEmpty { "99" } } }
}

fun Model.overdueOn(): List<JSONObject> = tasks.values.filter { t -> val c = calc[t.s("id")]
    c != null && !t.b("done") && !c.parentDone && !c.hold && c.due.isNotEmpty() && c.due < today() && !hasOpenKids(t.s("id")) }

/* -------------------------------------- Goals ------------------------------------- */

val PERIODS = linkedMapOf("w" to "This week", "m" to "This month", "q" to "This quarter", "y" to "This year")

fun periodRange(p: String): Pair<String, String> {
    val d = LocalDate.now()
    val (a, b) = when (p) {
        "w" -> { val a = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)); a to a.plusDays(6) }
        "m" -> d.withDayOfMonth(1) to d.with(TemporalAdjusters.lastDayOfMonth())
        "q" -> { val a = LocalDate.of(d.year, (d.monthValue - 1) / 3 * 3 + 1, 1); a to a.plusMonths(3).minusDays(1) }
        else -> LocalDate.of(d.year, 1, 1) to LocalDate.of(d.year, 12, 31)
    }
    return a.format(ISO_DATE) to b.format(ISO_DATE)
}

fun Model.goalsIn(p: String): List<JSONObject> {
    val (a, _) = periodRange(p)
    return tasks.values.filter { it.s("goal") == p && (!it.b("done") || it.s("doneAt") >= a) }
        .sortedWith(compareBy<JSONObject> { it.b("done") }.thenBy { it.s("due").ifEmpty { "9" } })
}

fun Model.goalProg(t: JSONObject): Double { if (t.b("done")) return 1.0; val (d, n) = leaves(t.s("id")); return if (n > 0) d.toDouble() / n else 0.0 }

/* ------------------------------------ Projects ------------------------------------ */

data class ProjectInfo(val t: JSONObject, val done: Int, val total: Int, val next: JSONObject?, val pct: Int)

fun Model.projects(): List<ProjectInfo> {
    val open = nextActions().filter { !it.t.b("done") }
    return tasks.values.filter { it.b("project") }.map { t ->
        val (d, n) = leaves(t.s("id")); val dd = descendants(t.s("id")).toHashSet()
        ProjectInfo(t, d, n, open.firstOrNull { it.t.s("id") in dd }?.t, if (n > 0) Math.round(d * 100.0 / n).toInt() else if (t.b("done")) 100 else 0)
    }.sortedWith(compareBy<ProjectInfo> { it.t.b("done") }.thenBy { it.t.s("due").ifEmpty { "9" } })
}
