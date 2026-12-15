package com.zuzamedia.lonative

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/* ---------------------------------------------------------------------------------
   Tasks are kept as JSON objects exactly as the web app stores them, so editing a task
   on the phone never drops a field the web app uses. These helpers read and write them.
   --------------------------------------------------------------------------------- */

fun JSONObject.s(k: String): String = if (isNull(k)) "" else optString(k, "")
fun JSONObject.b(k: String): Boolean = optBoolean(k, false)
fun JSONObject.i(k: String, d: Int = 0): Int = if (has(k) && !isNull(k)) optDouble(k, d.toDouble()).let { if (it.isNaN()) d else it.toInt() } else d
fun JSONObject.d(k: String, def: Double = 0.0): Double = if (has(k) && !isNull(k)) optDouble(k, def).let { if (it.isNaN()) def else it } else def
fun JSONObject.list(k: String): List<String> {
    val a = optJSONArray(k) ?: return emptyList()
    return (0 until a.length()).map { a.optString(it) }.filter { it.isNotEmpty() }
}
fun JSONObject.setList(k: String, v: List<String>): JSONObject { put(k, JSONArray(v)); return this }
fun JSONObject.copy(): JSONObject = JSONObject(toString())
fun JSONObject.parentId(): String? = if (isNull("parent")) null else optString("parent", "").ifEmpty { null }

val ISO_DATE: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
fun today(): String = LocalDate.now().format(ISO_DATE)
fun isDate(s: String) = Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(s)
fun isDateTime(s: String) = Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}$").matches(s)
fun parseDate(s: String): LocalDate = LocalDate.parse(s, ISO_DATE)
fun addDays(s: String, n: Long): String = (if (isDate(s)) parseDate(s) else LocalDate.now()).plusDays(n).format(ISO_DATE)
fun dayDiff(s: String): Long = ChronoUnit.DAYS.between(LocalDate.now(), parseDate(s))
fun maxDate(a: String, b: String) = if (a.isEmpty()) b else if (b.isEmpty()) a else if (a > b) a else b
fun minDate(a: String, b: String) = if (a.isEmpty()) b else if (b.isEmpty()) a else if (a < b) a else b
fun nowLocal(): String = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"))

fun prettyDate(s: String): String {
    if (!isDate(s)) return ""
    val d = parseDate(s)
    val f = if (d.year == LocalDate.now().year) "MMM d" else "MMM d, yyyy"
    return d.format(DateTimeFormatter.ofPattern(f, Locale.getDefault()))
}
fun prettyReminder(s: String): String {
    if (!isDateTime(s)) return ""
    val dt = LocalDateTime.parse(s)
    val day = if (dt.toLocalDate() == LocalDate.now()) "Today" else prettyDate(dt.toLocalDate().format(ISO_DATE))
    return day + " " + dt.toLocalTime().format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
}
fun dueLabel(s: String): String {
    if (s.isEmpty()) return ""
    val d = dayDiff(s)
    return when {
        d < 0 -> "Overdue ${-d}d"
        d == 0L -> "Today"
        d == 1L -> "Tomorrow"
        d < 7 -> parseDate(s).format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))
        else -> prettyDate(s)
    }
}

fun newId(): String = java.lang.Long.toString(System.currentTimeMillis(), 36) + UUID.randomUUID().toString().replace("-", "").take(6)

/** A brand-new task with the same defaults the web app uses. */
fun newTask(title: String = "", parent: String? = null, ord: Double = 1024.0): JSONObject {
    val t = JSONObject()
    t.put("id", newId()); t.put("parent", parent ?: JSONObject.NULL); t.put("ord", ord)
    t.put("title", title); t.put("note", ""); t.put("done", false); t.put("doneAt", "")
    t.put("imp", 100); t.put("urg", 100); t.put("start", ""); t.put("due", ""); t.put("rem", "")
    t.put("lead", 0); t.put("rafter", false); t.put("rdays", JSONArray()); t.put("rmon", "date")
    t.put("isInbox", false); t.put("folder", false); t.put("tags", JSONArray()); t.put("goal", ""); t.put("goalAt", "")
    t.put("deps", JSONArray()); t.put("ctx", JSONArray()); t.put("flag", false); t.put("star", false)
    t.put("project", false); t.put("seq", false); t.put("hold", false); t.put("dep", "")
    t.put("rn", 0); t.put("ru", "w"); t.put("review", 0); t.put("reviewed", ""); t.put("est", 0)
    t.put("who", ""); t.put("by", ""); t.put("ext", ""); t.put("created", today())
    return t
}

/* ------------------------------------ the model -------------------------------------- */

data class Calc(
    val imp: Double, val urg: Double, val start: String, val due: String,
    val ctx: List<String>, val inherited: Boolean, val parentDone: Boolean, val hold: Boolean,
    val path: List<String>
)

data class Item(val t: JSONObject, val c: Calc, val score: Int, val future: Boolean)

class Model(val tasks: Map<String, JSONObject>, val ctxs: Map<String, JSONObject>, val cfg: JSONObject) {
    val kids: Map<String, List<JSONObject>>
    val calc: Map<String, Calc>

    init {
        val k = HashMap<String, MutableList<JSONObject>>()
        for (t in tasks.values) {
            val p = t.parentId()?.takeIf { tasks.containsKey(it) } ?: ROOT
            k.getOrPut(p) { mutableListOf() }.add(t)
        }
        for (l in k.values) l.sortBy { it.d("ord") }
        k[ROOT]?.let { top -> val i = top.indexOfFirst { it.b("isInbox") && !it.b("done") }; if (i > 0) top.add(0, top.removeAt(i)) }
        kids = k
        val out = HashMap<String, Calc>()
        fun get(t: JSONObject, depth: Int): Calc {
            out[t.s("id")]?.let { return it }
            out[t.s("id")] = Calc(t.d("imp", 100.0), t.d("urg", 100.0), t.s("start"), t.s("due"), t.list("ctx"), false, false, t.b("hold"), emptyList())
            val pt = t.parentId()?.let { tasks[it] }
            val p = if (pt != null && depth < 200) get(pt, depth + 1) else null
            val lead = t.i("lead")
            val ts = if (lead > 0 && t.s("due").isNotEmpty()) maxDate(t.s("start"), addDays(t.s("due"), -lead.toLong())) else t.s("start")
            val own = t.list("ctx")
            val c = Calc(
                imp = (p?.imp ?: 100.0) * t.d("imp", 100.0) / 100.0,
                urg = (p?.urg ?: 100.0) * t.d("urg", 100.0) / 100.0,
                start = maxDate(p?.start ?: "", ts),
                due = minDate(p?.due ?: "", t.s("due")),
                ctx = if (own.isNotEmpty()) own else (p?.ctx ?: emptyList()),
                inherited = own.isEmpty() && (p?.ctx?.isNotEmpty() == true),
                parentDone = if (p != null && pt != null) (p.parentDone || pt.b("done")) else false,
                hold = t.b("hold") || (p?.hold ?: false),
                path = if (p != null && pt != null) p.path + (pt.s("title").ifEmpty { "Untitled" }) else emptyList()
            )
            out[t.s("id")] = c
            return c
        }
        for (t in tasks.values) get(t, 0)
        calc = out
    }

    fun kidsOf(id: String?): List<JSONObject> = kids[id ?: ROOT] ?: emptyList()
    fun hasOpenKids(id: String) = kidsOf(id).any { !it.b("done") }
    fun descendants(id: String): List<String> {
        val out = mutableListOf<String>()
        fun walk(i: String) { for (k in kidsOf(i)) { out.add(k.s("id")); if (out.size < 5000) walk(k.s("id")) } }
        walk(id); return out
    }
    fun ancestors(id: String): List<JSONObject> {
        val out = mutableListOf<JSONObject>()
        var c = tasks[id]; var g = 0
        while (c != null && g++ < 200) { val p = c.parentId()?.let { tasks[it] } ?: break; out.add(0, p); c = p }
        return out
    }
    fun inbox(): JSONObject? = tasks.values.firstOrNull { it.b("isInbox") && !it.b("done") }
        ?: kidsOf(null).firstOrNull { it.s("title") == "Inbox" && !it.b("done") }
    fun inInbox(t: JSONObject): Boolean = ancestors(t.s("id")).any { it.b("isInbox") }

    fun ctxOpen(c: JSONObject?): Boolean {
        if (c == null) return true
        if (c.has("open") && !c.optBoolean("open", true)) return false
        if (!c.b("sched")) return true
        val now = LocalDateTime.now()
        val hm = now.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
        val days = c.list("days")
        val from = c.s("from").ifEmpty { "09:00" }; val to = c.s("to").ifEmpty { "17:00" }
        val dow = (now.dayOfWeek.value % 7).toString()          // Sunday = 0, like the web app
        return if (from <= to) days.contains(dow) && hm >= from && hm < to
        else (days.contains(dow) && hm >= from) || (days.contains(((now.dayOfWeek.value + 6) % 7).toString()) && hm < to)
    }
    fun ctxOff(c: Calc): Boolean = c.ctx.isNotEmpty() && c.ctx.all { id -> ctxs[id]?.let { !ctxOpen(it) } ?: false }

    fun blocked(t: JSONObject): String {
        var c = t; var g = 0
        while (g++ < 200) {
            val p = c.parentId()?.let { tasks[it] } ?: break
            if (p.b("seq")) { val f = kidsOf(p.s("id")).firstOrNull { !it.b("done") }; if (f != null && f.s("id") != c.s("id")) return "waiting on an earlier step in “${p.s("title").ifEmpty { "Untitled" }}”" }
            c = p
        }
        var cur: JSONObject? = t; g = 0
        while (cur != null && g++ < 200) {
            val waiting = cur.list("deps").mapNotNull { tasks[it] }.filter { !it.b("done") }
            if (waiting.isNotEmpty()) return "waiting for “${waiting[0].s("title").ifEmpty { "Untitled" }}”" + if (waiting.size > 1) " and ${waiting.size - 1} more" else ""
            cur = cur.parentId()?.let { tasks[it] }
        }
        return ""
    }

    /** Current step of a branch done “in order”: "now", "later" or "". */
    fun stepState(t: JSONObject): String {
        if (t.b("done")) return ""
        val p = t.parentId()?.let { tasks[it] } ?: return ""
        if (!p.b("seq")) return ""
        val f = kidsOf(p.s("id")).firstOrNull { !it.b("done") }
        return if (f != null && f.s("id") == t.s("id")) "now" else "later"
    }

    fun score(c: Calc, t: JSONObject?): Int {
        val wi = cfg.d("wi", 1.0); val wu = cfg.d("wu", 1.0); val wd = cfg.d("wd", 1.0)
        var f = 1.0
        if (c.due.isNotEmpty()) { val d = dayDiff(c.due); f = if (d < 0) 3.0 else if (d == 0L) 2.6 else 1 + 1.6 / (1 + d / 3.0) }
        f = 1 + (f - 1) * wd
        var s = 100 * (max(c.imp, 1.0) / 100).pow(wi) * (max(c.urg, 1.0) / 100).pow(wu) * f
        if (t != null) {
            if (t.b("star")) s *= 1 + cfg.d("ws", 0.0) / 100
            if (t.b("flag")) s *= 1 + cfg.d("wf", 0.0) / 100
            if (t.s("goal").isNotEmpty()) s *= 1 + cfg.d("wg", 0.0) / 100
        }
        return s.roundToInt()
    }

    /** The To-Do list: everything actionable now, ranked. Tasks done today stay (crossed out). */
    fun nextActions(ctxFilter: Set<String> = emptySet(), includeFuture: Boolean = false): List<Item> {
        val td = today()
        val out = mutableListOf<Item>()
        val ibHide = cfg.optBoolean("ibHide", false)
        for (t in tasks.values) {
            if (t.b("folder") || t.b("isInbox")) continue
            val c = calc[t.s("id")] ?: continue
            if (c.parentDone) continue
            if (ibHide && inInbox(t)) continue
            if (t.b("done")) { if (t.s("doneAt") != td || hasOpenKids(t.s("id"))) continue }
            else { if (c.hold || hasOpenKids(t.s("id")) || blocked(t).isNotEmpty() || ctxOff(c)) continue }
            val fut = !t.b("done") && c.start.isNotEmpty() && c.start > td
            if (fut && !includeFuture) continue
            if (ctxFilter.isNotEmpty() && c.ctx.none { it in ctxFilter }) continue
            out.add(Item(t, c, score(c, t), fut))
        }
        return out.sortedWith(compareByDescending<Item> { it.score }.thenBy { it.t.s("title") })
    }

    fun why(t: JSONObject): String {
        val c = calc[t.s("id")] ?: return ""
        if (t.b("isInbox")) return "Inbox — pinned to the top of the outline"
        if (t.b("folder")) return "Folder — never shows in To-Do itself; the tasks inside it do"
        if (t.b("done")) return "Completed" + if (t.s("doneAt").isNotEmpty()) " " + prettyDate(t.s("doneAt")) else ""
        if (c.parentDone) return "Hidden — a parent task is completed"
        if (c.hold) return "Someday — kept out of To-Do"
        val open = kidsOf(t.s("id")).count { !it.b("done") }
        if (open > 0) return "Container — its $open open subtask${if (open > 1) "s" else ""} show in To-Do instead"
        val b = blocked(t); if (b.isNotEmpty()) return "Not in To-Do: $b"
        if (c.start.isNotEmpty() && c.start > today()) return "Appears in To-Do on " + prettyDate(c.start)
        if (ctxOff(c)) return "Hidden — its contexts are switched off or closed"
        return "In your To-Do list · score " + score(c, t)
    }

    fun leaves(id: String): Pair<Int, Int> {
        var n = 0; var d = 0
        fun w(i: String) { for (k in kidsOf(i)) { if (kidsOf(k.s("id")).isNotEmpty()) w(k.s("id")) else if (!k.b("folder") && !k.b("isInbox")) { n++; if (k.b("done")) d++ } } }
        w(id); return d to n
    }

    fun ordEnd(parent: String?): Double = (kidsOf(parent).lastOrNull()?.d("ord") ?: 0.0) + 1024
    fun ordAfter(parent: String?, afterId: String): Double {
        val s = kidsOf(parent); val i = s.indexOfFirst { it.s("id") == afterId }
        if (i < 0) return ordEnd(parent)
        val a = s[i].d("ord"); val b = if (i + 1 < s.size) s[i + 1].d("ord") else a + 2048
        return (a + b) / 2
    }

    companion object { const val ROOT = "_" }
}

/* ------------------------------------ repeats ---------------------------------------- */

private fun nthInfo(s: String): Pair<Int, Int> { val d = parseDate(s); return min(5, (d.dayOfMonth + 6) / 7) to (d.dayOfWeek.value % 7) }
private fun nthOf(y: Int, m: Int, w: Int, k: Int): LocalDate {
    val dow = DayOfWeek.of(if (w == 0) 7 else w)
    val first = LocalDate.of(y, m, 1)
    return if (k == 5) first.with(TemporalAdjusters.lastInMonth(dow)) else first.with(TemporalAdjusters.dayOfWeekInMonth(k, dow))
}

fun nextDate(s: String, t: JSONObject): String {
    val n = max(1, t.i("rn")).toLong(); val u = t.s("ru").ifEmpty { "w" }; val rafter = t.b("rafter")
    val base = if (isDate(s)) parseDate(s) else LocalDate.now()
    if (!rafter && u == "w" && t.list("rdays").isNotEmpty()) {
        val days = t.list("rdays").mapNotNull { it.toIntOrNull() }.sorted()
        val wd = base.dayOfWeek.value % 7
        val nx = days.firstOrNull { it > wd }
        return if (nx != null) base.plusDays((nx - wd).toLong()).format(ISO_DATE)
        else base.minusDays(wd.toLong()).plusDays(7 * n + days[0]).format(ISO_DATE)
    }
    if (!rafter && u == "m" && t.s("rmon") == "nth") {
        val (k, w) = nthInfo(base.format(ISO_DATE)); val g = base.withDayOfMonth(1).plusMonths(n)
        return nthOf(g.year, g.monthValue, w, k).format(ISO_DATE)
    }
    return when (u) { "d" -> base.plusDays(n); "w" -> base.plusWeeks(n); "m" -> base.plusMonths(n); else -> base.plusYears(n) }.format(ISO_DATE)
}

/** Moves a repeating task to its next occurrence, keeping start/reminder spacing. */
fun advance(t: JSONObject): JSONObject {
    val n = t.copy()
    val anchor = t.s("due").ifEmpty { t.s("start") }
    val nd = nextDate(if (t.b("rafter") || anchor.isEmpty()) today() else anchor, t)
    n.put("doneAt", today())
    if (anchor.isEmpty()) { n.put("due", nd); if (t.s("rem").isNotEmpty()) n.put("rem", nd + t.s("rem").substring(10)); return n }
    val delta = ChronoUnit.DAYS.between(parseDate(anchor), parseDate(nd))
    fun sh(x: String) = if (x.isEmpty()) "" else addDays(x, delta)
    if (t.s("due").isNotEmpty()) { n.put("due", nd); n.put("start", sh(t.s("start"))) } else n.put("start", nd)
    if (isDateTime(t.s("rem"))) n.put("rem", sh(t.s("rem").substring(0, 10)) + t.s("rem").substring(10))
    return n
}

fun repeatText(t: JSONObject): String {
    val rn = t.i("rn"); if (rn <= 0) return ""
    val u = mapOf("d" to "day", "w" to "week", "m" to "month", "y" to "year")[t.s("ru")] ?: "week"
    var s = "Every " + if (rn > 1) "$rn ${u}s" else u
    if (t.b("rafter")) return "$s after done"
    if (t.s("ru") == "w" && t.list("rdays").isNotEmpty()) {
        val names = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        s += " on " + t.list("rdays").mapNotNull { it.toIntOrNull() }.sorted().joinToString(", ") { names[it] }
    }
    return s
}

fun reminderTime(s: String): Long? = if (isDateTime(s)) LocalDateTime.of(LocalDate.parse(s.substring(0, 10)), LocalTime.parse(s.substring(11))).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() else null
