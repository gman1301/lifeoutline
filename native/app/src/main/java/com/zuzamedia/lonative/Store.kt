package com.zuzamedia.lonative

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.time.Instant
import java.util.concurrent.TimeUnit

/** Same project and table the web and wrapped Android apps use. */
object Cfg {
    const val URL = "https://agbvbzsdjwiiekzpovfb.supabase.co"
    const val KEY = "sb_publishable_J5oGGuD8BNQ9O1KpWr6XRw_5q_Bi2yD"
    const val TABLE = "lo_items"
    const val C_TASKS = ""
    const val C_CTX = "lists/contexts"
    const val C_SET = "lists/settings"
    const val C_VIEW = "lists/views"
}

class AuthError(msg: String) : Exception(msg)

/**
 * Holds everything on the phone: the signed-in session, a local copy of tasks, contexts
 * and settings, and an outbox of changes still to send. Works offline; sync() catches up.
 */
object Store {
    private lateinit var app: Context
    private lateinit var prefs: SharedPreferences
    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    private val JSON_T = "application/json".toMediaType()
    private val syncLock = Mutex()

    val rev = mutableIntStateOf(0)                 // bumps whenever data changes, so screens redraw
    val signedIn = mutableStateOf(false)
    val syncing = mutableStateOf(false)
    val lastError = mutableStateOf("")
    val lastSync = mutableStateOf(0L)

    var tasks: MutableMap<String, JSONObject> = HashMap(); private set
    var ctxs: MutableMap<String, JSONObject> = HashMap(); private set
    var views: MutableMap<String, JSONObject> = HashMap(); private set
    var cfg: JSONObject = JSONObject(); private set
    private var outbox: MutableList<JSONObject> = java.util.concurrent.CopyOnWriteArrayList()  // {coll,id,data|null}

    val uid: String get() = prefs.getString("uid", "") ?: ""
    val email: String get() = prefs.getString("email", "") ?: ""

    fun init(c: Context) {
        if (::app.isInitialized) return
        app = c.applicationContext
        prefs = app.getSharedPreferences("lo_auth", Context.MODE_PRIVATE)
        signedIn.value = uid.isNotEmpty() && (prefs.getString("refresh", "") ?: "").isNotEmpty()
        if (signedIn.value) loadLocal()
    }

    /* ----------------------------- local files ----------------------------- */

    private fun dir(): File = File(app.filesDir, "u_" + uid).apply { mkdirs() }
    private fun readJson(name: String): JSONObject? = try { File(dir(), name).takeIf { it.exists() }?.readText()?.let { JSONObject(it) } } catch (e: Exception) { null }
    private fun writeJson(name: String, o: Any) { try { val f = File(dir(), "$name.tmp"); f.writeText(o.toString()); f.renameTo(File(dir(), name)) } catch (_: Exception) { } }

    private fun loadLocal() {
        tasks = HashMap(); ctxs = HashMap(); views = HashMap()
        readJson("tasks.json")?.let { o -> o.keys().forEach { k -> o.optJSONObject(k)?.let { tasks[k] = it } } }
        readJson("contexts.json")?.let { o -> o.keys().forEach { k -> o.optJSONObject(k)?.let { ctxs[k] = it } } }
        readJson("views.json")?.let { o -> o.keys().forEach { k -> o.optJSONObject(k)?.let { views[k] = it } } }
        cfg = readJson("cfg.json") ?: JSONObject()
        outbox = java.util.concurrent.CopyOnWriteArrayList()
        try { File(dir(), "outbox.json").takeIf { it.exists() }?.readText()?.let { val a = JSONArray(it); for (i in 0 until a.length()) outbox.add(a.getJSONObject(i)) } } catch (_: Exception) { }
        rev.intValue++
    }

    private fun saveLocal() {
        writeJson("tasks.json", JSONObject(tasks as Map<*, *>))
        writeJson("contexts.json", JSONObject(ctxs as Map<*, *>))
        writeJson("cfg.json", cfg)
        writeJson("views.json", JSONObject(views as Map<*, *>))
        writeJson("outbox.json", JSONArray(outbox))
    }

    /** Snapshot the current data as a Model for the screens. */
    fun model(): Model = Model(tasks.toMap(), ctxs.toMap(), cfg)

    /* ------------------------------ changes -------------------------------- */

    private fun queue(coll: String, id: String, data: JSONObject?) {
        outbox.removeAll { it.optString("coll") == coll && it.optString("id") == id }
        val op = JSONObject().put("coll", coll).put("id", id)
        if (data != null) op.put("data", data) else op.put("data", JSONObject.NULL)
        outbox.add(op)
    }

    private fun changed() { saveLocal(); rev.intValue++; Platform.afterChange(app) }

    fun putTask(t: JSONObject) { val c = t.copy(); tasks[c.s("id")] = c; queue(Cfg.C_TASKS, c.s("id"), c); changed() }
    fun putTasks(list: List<JSONObject>) { for (t in list) { val c = t.copy(); tasks[c.s("id")] = c; queue(Cfg.C_TASKS, c.s("id"), c) }; changed() }
    fun deleteTasks(ids: List<String>) { for (id in ids) { tasks.remove(id); queue(Cfg.C_TASKS, id, null) }; changed() }
    fun putCtx(c: JSONObject) { val x = c.copy(); ctxs[x.s("id")] = x; queue(Cfg.C_CTX, x.s("id"), x); changed() }
    fun deleteCtx(id: String) {
        ctxs.remove(id); queue(Cfg.C_CTX, id, null)
        val hit = tasks.values.filter { it.list("ctx").contains(id) }
        for (t in hit) { val n = t.copy().setList("ctx", t.list("ctx") - id); tasks[n.s("id")] = n; queue(Cfg.C_TASKS, n.s("id"), n) }
        changed()
    }
    fun putView(v: JSONObject) { val x = normView(v); views[x.s("id")] = x; queue(Cfg.C_VIEW, x.s("id"), x); changed() }
    fun deleteView(id: String) { views.remove(id); queue(Cfg.C_VIEW, id, null); changed() }
    fun putCfg(c: JSONObject) { cfg = c.copy(); queue(Cfg.C_SET, "cfg", cfg); changed() }

    fun pendingCount() = outbox.size

    /** Makes sure the special Inbox task exists, as the web app does. */
    fun ensureInbox(): JSONObject {
        val m = model()
        m.inbox()?.let { if (!it.b("isInbox")) { val n = it.copy().put("isInbox", true); putTask(n); return n }; return it }
        val first = m.kidsOf(null).firstOrNull()?.d("ord") ?: 1024.0
        val ib = newTask("Inbox", null, first - 1024).put("isInbox", true)
        putTask(ib); return ib
    }

    /** The "Goals" folder new goals go into, made if missing (same as the web app). */
    fun goalsRoot(): String {
        val m = model()
        m.kidsOf(null).firstOrNull { it.s("title") == "Goals" && !it.b("done") }?.let { return it.s("id") }
        val g = newTask("Goals", null, m.ordEnd(null)).put("folder", true).put("note", "Goals you set for the week, month, quarter and year. Break each one down into steps.")
        putTask(g); return g.s("id")
    }

    fun addGoal(title: String, period: String) {
        val p = goalsRoot()
        putTask(newTask(title.trim(), p, model().ordEnd(p)).put("goal", period).put("goalAt", today()))
    }

    /** Quick capture: "Call Sam @phone #work !" → Inbox task with context, tag and star. */
    fun capture(raw: String, parent: String? = null, due: String = ""): JSONObject? {
        var text = raw.trim(); if (text.isEmpty()) return null
        val tags = mutableListOf<String>(); val cids = mutableListOf<String>(); var star = false
        val words = text.split(Regex("\\s+")).filter { w ->
            when {
                w.length > 1 && w.startsWith("#") -> { tags.add(w.substring(1)); false }
                w.length > 1 && w.startsWith("@") -> {
                    val name = "@" + w.substring(1)
                    val hit = ctxs.values.firstOrNull { it.s("name").equals(name, true) || it.s("name").equals(w.substring(1), true) }
                    if (hit != null) cids.add(hit.s("id")) else {
                        val c = JSONObject().put("id", newId()).put("name", name).put("open", true).put("sched", false).put("days", JSONArray(listOf("1", "2", "3", "4", "5"))).put("from", "09:00").put("to", "17:00")
                        putCtx(c); cids.add(c.s("id"))
                    }
                    false
                }
                w == "!" -> { star = true; false }
                else -> true
            }
        }
        text = words.joinToString(" ").ifEmpty { raw.trim() }
        val p = parent ?: ensureInbox().s("id")
        val t = newTask(text, p, model().ordEnd(p)).setList("tags", tags).setList("ctx", cids).put("star", star).put("due", due)
        putTask(t); return t
    }

    /** Check or uncheck; repeating tasks jump to their next date instead. */
    fun toggleDone(id: String) {
        val t = tasks[id] ?: return
        if (!t.b("done") && t.i("rn") > 0) { putTask(advance(t)); return }
        val n = t.copy().put("done", !t.b("done")).put("doneAt", if (t.b("done")) "" else today())
        putTask(n)
    }

    /* ------------------------------ network -------------------------------- */

    private fun reqBuilder(path: String, auth: Boolean = true): Request.Builder {
        val b = Request.Builder().url(Cfg.URL + path).header("apikey", Cfg.KEY)
        if (auth) b.header("Authorization", "Bearer " + (prefs.getString("access", "") ?: ""))
        return b
    }
    private fun exec(r: Request): Pair<Int, String> = http.newCall(r).execute().use { res: Response -> res.code to (res.body?.string() ?: "") }
    private fun errText(body: String): String = try { val o = JSONObject(body); o.optString("msg").ifEmpty { o.optString("error_description").ifEmpty { o.optString("message").ifEmpty { o.optString("error") } } } } catch (e: Exception) { body.take(160) }

    private fun saveSession(o: JSONObject, emailHint: String = "") {
        val user = o.optJSONObject("user")
        val ed = prefs.edit()
            .putString("access", o.optString("access_token"))
            .putString("refresh", o.optString("refresh_token"))
            .putLong("exp", System.currentTimeMillis() + o.optLong("expires_in", 3600) * 1000)
        if (user != null) { ed.putString("uid", user.optString("id")); ed.putString("email", user.optString("email").ifEmpty { emailHint }) }
        ed.apply()
    }

    suspend fun sendCode(email: String) = withContext(Dispatchers.IO) {
        val body = JSONObject().put("email", email.trim()).put("create_user", true).toString().toRequestBody(JSON_T)
        val (code, txt) = exec(reqBuilder("/auth/v1/otp", false).post(body).build())
        if (code !in 200..299) throw AuthError(errText(txt).ifEmpty { "Could not send the email ($code)" })
    }

    private suspend fun verify(payload: JSONObject, emailHint: String) = withContext(Dispatchers.IO) {
        val (code, txt) = exec(reqBuilder("/auth/v1/verify", false).post(payload.toString().toRequestBody(JSON_T)).build())
        if (code !in 200..299) throw AuthError(errText(txt).ifEmpty { "That didn't work ($code)" })
        val o = JSONObject(txt)
        if (o.optString("access_token").isEmpty()) throw AuthError("No session came back — try a new code")
        saveSession(o, emailHint)
    }

    /** Accepts the 6-digit code, or the whole sign-in link pasted from the email. */
    suspend fun verifyCodeOrLink(email: String, input: String) {
        val v = input.trim()
        if (v.contains("http") || v.contains("token")) {
            val hash = Regex("token_hash=([^&#\\s]+)").find(v)?.groupValues?.get(1)
            val tok = Regex("[?&#]token=([^&#\\s]+)").find(v)?.groupValues?.get(1)
            val type = Regex("type=([^&#\\s]+)").find(v)?.groupValues?.get(1) ?: "magiclink"
            when {
                hash != null -> verify(JSONObject().put("token_hash", java.net.URLDecoder.decode(hash, "UTF-8")).put("type", type), email)
                tok != null -> verify(JSONObject().put("token_hash", java.net.URLDecoder.decode(tok, "UTF-8")).put("type", type), email)
                else -> throw AuthError("Couldn't find a sign-in token in that link")
            }
        } else {
            val digits = v.filter { it.isDigit() }
            if (digits.length < 6) throw AuthError("Enter the code from the email")
            verify(JSONObject().put("email", email.trim()).put("token", digits).put("type", "email"), email)
        }
        afterSignIn()
    }

    /** Q4 Habits linking code. */
    suspend fun pairCode(input: String) {
        val c = input.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }
        val hash = withContext(Dispatchers.IO) {
            val body = JSONObject().put("code", c).toString().toRequestBody(JSON_T)
            val (code, txt) = exec(reqBuilder("/functions/v1/q4-pair", false).post(body).build())
            val o = try { JSONObject(txt) } catch (e: Exception) { JSONObject() }
            if (code !in 200..299 || o.optString("token_hash").isEmpty()) throw AuthError(if (o.optString("error") == "invalid") "That code has expired or was already used. Make a new one in Q4 Habits." else "Couldn't link this phone. Try again.")
            o.optString("token_hash")
        }
        verify(JSONObject().put("token_hash", hash).put("type", "magiclink"), "")
        afterSignIn()
    }

    private fun afterSignIn() { signedIn.value = true; loadLocal() }

    fun signOut() {
        val keepUid = uid
        prefs.edit().clear().apply()
        tasks = HashMap(); ctxs = HashMap(); views = HashMap(); cfg = JSONObject(); outbox = java.util.concurrent.CopyOnWriteArrayList()
        try { File(app.filesDir, "u_$keepUid").deleteRecursively() } catch (_: Exception) { }
        signedIn.value = false; rev.intValue++
        Platform.afterChange(app)
    }

    private fun refreshSession(): Boolean {
        val rt = prefs.getString("refresh", "") ?: ""; if (rt.isEmpty()) return false
        val body = JSONObject().put("refresh_token", rt).toString().toRequestBody(JSON_T)
        val (code, txt) = exec(reqBuilder("/auth/v1/token?grant_type=refresh_token", false).post(body).build())
        if (code in 200..299) { saveSession(JSONObject(txt)); return true }
        if (code == 400 || code == 401) throw AuthError("Your sign-in expired — please sign in again")
        return false
    }

    private fun ensureFresh() { if (System.currentTimeMillis() > prefs.getLong("exp", 0) - 60_000) refreshSession() }

    /** Runs a call; on 401 refreshes the session once and retries. */
    private fun call(build: () -> Request): Pair<Int, String> {
        ensureFresh()
        var r = exec(build())
        if (r.first == 401) { if (refreshSession()) r = exec(build()) }
        return r
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun fetchColl(coll: String): Map<String, JSONObject> {
        val out = HashMap<String, JSONObject>()
        var from = 0; val size = 1000
        while (true) {
            val (code, txt) = call { reqBuilder("/rest/v1/${Cfg.TABLE}?select=id,data&coll=eq.${enc(coll)}&order=id").header("Range-Unit", "items").header("Range", "$from-${from + size - 1}").get().build() }
            if (code !in 200..299) throw Exception("Download failed ($code) " + errText(txt))
            val a = JSONArray(txt)
            for (i in 0 until a.length()) { val row = a.getJSONObject(i); row.optJSONObject("data")?.let { out[row.getString("id")] = it } }
            if (a.length() < size) break
            from += size
        }
        return out
    }

    private fun flush() {
        while (outbox.isNotEmpty()) {
            val op = outbox.first()
            val coll = op.optString("coll"); val id = op.optString("id"); val data = op.optJSONObject("data")
            val (code, txt) = if (data != null) {
                val row = JSONObject().put("user_id", uid).put("coll", coll).put("id", id).put("data", data).put("updated_at", Instant.now().toString())
                call { reqBuilder("/rest/v1/${Cfg.TABLE}?on_conflict=user_id,coll,id").header("Prefer", "resolution=merge-duplicates,return=minimal").post(JSONArray().put(row).toString().toRequestBody(JSON_T)).build() }
            } else {
                call { reqBuilder("/rest/v1/${Cfg.TABLE}?coll=eq.${enc(coll)}&id=eq.${enc(id)}").delete().build() }
            }
            if (code !in 200..299) throw Exception("Upload failed ($code) " + errText(txt))
            outbox.remove(op)
            writeJson("outbox.json", JSONArray(outbox))
        }
    }

    /** Send local changes, then download the latest from the cloud. */
    suspend fun sync(): Boolean = withContext(Dispatchers.IO) {
        if (!signedIn.value) return@withContext false
        if (!syncLock.tryLock()) return@withContext false
        syncing.value = true
        try {
            flush()
            val t = fetchColl(Cfg.C_TASKS); val c = fetchColl(Cfg.C_CTX); val s = fetchColl(Cfg.C_SET); val v = fetchColl(Cfg.C_VIEW)
            withContext(Dispatchers.Main) {
                // anything changed on the phone while downloading wins until it's sent
                val nt = HashMap(t); val nc = HashMap(c); val nv = HashMap(v); var ncfg = s["cfg"] ?: cfg
                for (op in outbox) {
                    val d = op.optJSONObject("data"); val id = op.optString("id")
                    when (op.optString("coll")) {
                        Cfg.C_TASKS -> if (d != null) nt[id] = d else nt.remove(id)
                        Cfg.C_CTX -> if (d != null) nc[id] = d else nc.remove(id)
                        Cfg.C_SET -> if (d != null) ncfg = d
                        Cfg.C_VIEW -> if (d != null) nv[id] = d else nv.remove(id)
                    }
                }
                tasks = nt; ctxs = nc; views = nv; cfg = ncfg
                saveLocal(); rev.intValue++
                lastError.value = ""; lastSync.value = System.currentTimeMillis()
                Platform.afterChange(app)
            }
            if (outbox.isNotEmpty()) flush()
            true
        } catch (e: AuthError) {
            withContext(Dispatchers.Main) { lastError.value = e.message ?: "Sign in again"; signOut() }
            false
        } catch (e: Exception) {
            withContext(Dispatchers.Main) { lastError.value = "Offline — changes are saved on this phone and will sync later" }
            false
        } finally {
            syncing.value = false
            syncLock.unlock()
        }
    }
}
