/* LifeOutline backend: replaces the claude.ai storage with a Supabase account,
   keeps working offline (local cache + write queue), and wires up Android extras. */
(function () {
  'use strict';
  var CFG = window.LO_CONFIG || {};
  var configured = !!(CFG.url && CFG.key && CFG.url.indexOf('__') !== 0 && window.supabase);
  var Cap = window.Capacitor;
  var isNative = !!(Cap && Cap.isNativePlatform && Cap.isNativePlatform());
  window.LO_BACKEND = true;
  window.LO_NATIVE = isNative;

  var sb = null, uid = null, email = '';
  if (configured) {
    try {
      sb = window.supabase.createClient(CFG.url, CFG.key, {
        auth: { persistSession: true, autoRefreshToken: true, detectSessionInUrl: false, storageKey: 'lo-auth' }
      });
    } catch (e) { sb = null; }
  }

  var LS = {
    get: function (k, d) { try { var v = localStorage.getItem(k); return v ? JSON.parse(v) : d; } catch (e) { return d; } },
    set: function (k, v) { try { localStorage.setItem(k, JSON.stringify(v)); } catch (e) { } },
    del: function (k) { try { localStorage.removeItem(k); } catch (e) { } }
  };

  /* ---------------- sign-in ---------------- */
  var authResolve; var authReady = new Promise(function (r) { authResolve = r; });

  function el(tag, attrs, text) { var e = document.createElement(tag); for (var k in (attrs || {})) e.setAttribute(k, attrs[k]); if (text != null) e.textContent = text; return e; }

  function showAuth() {
    var css = el('style', {}, '#lo-auth{position:fixed;inset:0;z-index:100;background:#0b1433;display:grid;place-items:center;padding:20px;font:16px/1.5 "Red Hat Text",system-ui,sans-serif;color:#eef1ff;overflow:auto}' +
      '#lo-auth form{width:min(400px,100%);background:#111c44;border:1px solid #26367a;border-radius:16px;padding:24px;display:grid;gap:12px}' +
      '#lo-auth h1{font:800 32px/1.05 "Red Hat Display",system-ui,sans-serif;margin:0}#lo-auth h1 span{color:#f7e463}' +
      '#lo-auth p{margin:0;color:#a5b0dc;font-size:14px}#lo-auth p b{color:#eef1ff}#lo-auth label{display:grid;gap:4px;font-size:14px;color:#a5b0dc}' +
      '#lo-auth input{background:#18255a;border:1px solid #26367a;border-radius:8px;padding:11px 12px;font:inherit;font-size:16px;color:#eef1ff}' +
      '#lo-auth input.code{font:700 26px/1.2 ui-monospace,monospace;letter-spacing:.3em;text-align:center}' +
      '#lo-auth input:focus{outline:2px solid #f7e463;outline-offset:1px}' +
      '#lo-auth .row{display:flex;gap:8px;flex-wrap:wrap}#lo-auth button{flex:1;min-height:46px;border-radius:8px;font:700 16px "Red Hat Text",system-ui,sans-serif;cursor:pointer}' +
      '#lo-auth .pri{background:#3b4fd8;border:1px solid #3b4fd8;color:#fff}#lo-auth .sec{background:transparent;border:1px solid #26367a;color:#eef1ff}' +
      '#lo-auth .lnk{flex:none;min-height:36px;background:none;border:0;color:#4fc1c6;font-weight:500;text-decoration:underline;padding:0 2px}' +
      '#lo-auth button:disabled{opacity:.6;cursor:default}#lo-auth .msg{min-height:1.5em;color:#f7e463;font-size:14px}');
    var wrap = el('div', { id: 'lo-auth', role: 'dialog', 'aria-label': 'Sign in to LifeOutline' });
    var f = el('form'); wrap.append(css, f); document.body.append(wrap);
    var st = { step: 'email', email: (LS.get('lo.lastUser', null) || {}).email || '' };
    var msg;
    function say(t) { msg.textContent = t || ''; }
    function friendly(err) {
      var m = String((err && (err.message || err.msg)) || '');
      if ((err && err.status === 429) || /rate|seconds|too many/i.test(m)) return 'Too many sign-in emails in a short time. Wait a minute, then try again.';
      if (/expired|invalid|token/i.test(m)) return 'That code didn’t work — it may have expired. Check the newest email, or send a new code.';
      if (/signups? not allowed|disabled/i.test(m)) return 'New accounts are turned off for this app. Use the email you already sign in with.';
      return 'Something went wrong: ' + m;
    }
    function finish(r) {
      if (r.error || !r.data || !r.data.session) { say(friendly(r.error || { message: 'invalid' })); return false; }
      wrap.remove(); start(r.data.session); return true;
    }
    // A pasted sign-in link: take the one-time token out of it and sign in here.
    function fromLink(text) {
      var m = String(text).match(/[?&#](?:token|token_hash)=([A-Za-z0-9_-]{20,})/);
      if (!m) return null;
      var t = (String(text).match(/[?&#]type=([a-z_]+)/) || [])[1] || 'magiclink';
      if (['magiclink', 'signup', 'invite', 'recovery', 'email', 'email_change'].indexOf(t) < 0) t = 'magiclink';
      return { token_hash: m[1], type: t };
    }
    function draw() {
      f.innerHTML = '';
      var h = el('h1'); h.append('Life'); h.append(el('span', {}, 'Outline'));
      f.append(h);
      msg = el('div', { class: 'msg', role: 'status' });
      if (st.step === 'email') {
        f.append(el('p', {}, 'Sign in with your email. We’ll send you a code — no password needed.'));
        var em = el('input', { type: 'email', autocomplete: 'email', required: '', 'aria-label': 'Email', value: st.email });
        var l1 = el('label', {}, 'Email'); l1.append(em);
        var row = el('div', { class: 'row' }); var go = el('button', { type: 'submit', class: 'pri' }, 'Email me a code'); row.append(go);
        var alt = el('button', { type: 'button', class: 'lnk' }, 'Use a password instead');
        var q4 = el('button', { type: 'button', class: 'lnk' }, 'Use a linking code from Q4 Habits');
        f.append(l1, row, msg, q4, alt); em.focus();
        q4.onclick = function () { st.step = 'pair'; draw(); };
        alt.onclick = function () { st.step = 'password'; st.email = em.value.trim(); draw(); };
        f.onsubmit = function (e) {
          e.preventDefault(); var v = em.value.trim().toLowerCase();
          if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(v)) { say('Enter your email address.'); return; }
          go.disabled = true; say('Sending your code…');
          sb.auth.signInWithOtp({ email: v, options: { shouldCreateUser: true } }).then(function (r) {
            go.disabled = false;
            if (r.error) { say(friendly(r.error)); return; }
            st.email = v; st.step = 'code'; st.sentAt = Date.now(); draw();
          }).catch(function () { go.disabled = false; say('Couldn’t reach the server. Check your connection and try again.'); });
        };
      } else if (st.step === 'code') {
        var p = el('p'); p.append('We emailed '); p.append(el('b', {}, st.email)); p.append('. If the email shows a code, type it below. If it only has a sign-in link, don’t tap it — press and hold the link, choose Copy link, and paste it here.');
        var code = el('input', { class: 'code', autocomplete: 'one-time-code', 'aria-label': 'Sign-in code or link', placeholder: 'Code or link' });
        var row2 = el('div', { class: 'row' }); var ok = el('button', { type: 'submit', class: 'pri' }, 'Sign in'); row2.append(ok);
        var links = el('div', { class: 'row' });
        var resend = el('button', { type: 'button', class: 'lnk' }, 'Send a new code');
        var other = el('button', { type: 'button', class: 'lnk' }, 'Use a different email');
        links.append(resend, other);
        f.append(p, code, row2, msg, links); code.focus();
        code.oninput = function () { code.classList.toggle('code', !/[^\d\s]/.test(code.value)); };
        other.onclick = function () { st.step = 'email'; draw(); };
        resend.onclick = function () {
          if (Date.now() - (st.sentAt || 0) < 60000) { say('Please wait a minute before asking for another code.'); return; }
          resend.disabled = true; say('Sending a new code…');
          sb.auth.signInWithOtp({ email: st.email, options: { shouldCreateUser: true } }).then(function (r) {
            resend.disabled = false; if (r.error) { say(friendly(r.error)); return; } st.sentAt = Date.now(); say('New code sent.');
          }).catch(function () { resend.disabled = false; say('Couldn’t reach the server.'); });
        };
        f.onsubmit = function (e) {
          e.preventDefault(); var raw = code.value.trim(), link = fromLink(raw), t = raw.replace(/\D/g, '');
          if (!link && t.length < 6) { say(/https?:/i.test(raw) ? 'That link doesn’t look like a sign-in link. Copy the link from the newest email.' : 'Enter the code, or paste the sign-in link from the email.'); return; }
          ok.disabled = true; say('Checking…');
          (link ? sb.auth.verifyOtp(link) : sb.auth.verifyOtp({ email: st.email, token: t, type: 'email' })).then(function (r) {
            ok.disabled = false; finish(r);
          }).catch(function () { ok.disabled = false; say('Couldn’t reach the server. Check your connection and try again.'); });
        };
      } else if (st.step === 'pair') {
        f.append(el('p', {}, 'Already signed in to Q4 Habits on another device? There, open Settings › Online storage › Link a phone or computer, and type the 10-character code shown.'));
        var pc = el('input', { class: 'code', autocapitalize: 'characters', autocomplete: 'off', maxlength: '14', 'aria-label': 'Linking code', placeholder: 'ABCDE12345' });
        var row4 = el('div', { class: 'row' }); var bp = el('button', { type: 'submit', class: 'pri' }, 'Link this device'); row4.append(bp);
        var back2 = el('button', { type: 'button', class: 'lnk' }, 'Back to email sign-in');
        f.append(pc, row4, msg, back2); pc.focus();
        back2.onclick = function () { st.step = 'email'; draw(); };
        f.onsubmit = function (e) {
          e.preventDefault(); var c = pc.value.toUpperCase().replace(/[^A-Z0-9]/g, '');
          if (c.length !== 10) { say('A linking code has 10 letters and numbers.'); return; }
          bp.disabled = true; say('Linking…');
          fetch(CFG.url + '/functions/v1/q4-pair', { method: 'POST', cache: 'no-store', headers: { 'content-type': 'application/json', apikey: CFG.key }, body: JSON.stringify({ code: c }) })
            .then(function (r) { return r.json().catch(function () { return {}; }); })
            .then(function (j) {
              if (!j || !j.ok || !j.token_hash) { bp.disabled = false; say(j && j.error === 'invalid' ? 'That code has expired or was already used. Make a new one in Q4 Habits.' : 'Couldn’t link this device. Try again.'); return; }
              return sb.auth.verifyOtp({ token_hash: j.token_hash, type: 'magiclink' }).then(function (r) { bp.disabled = false; finish(r); });
            }).catch(function () { bp.disabled = false; say('Couldn’t reach the server. Check your connection and try again.'); });
        };
      } else {
        f.append(el('p', {}, 'Sign in with your email and password.'));
        var em2 = el('input', { type: 'email', autocomplete: 'email', required: '', 'aria-label': 'Email', value: st.email });
        var pw = el('input', { type: 'password', autocomplete: 'current-password', required: '', 'aria-label': 'Password' });
        var a1 = el('label', {}, 'Email'); a1.append(em2); var a2 = el('label', {}, 'Password'); a2.append(pw);
        var row3 = el('div', { class: 'row' }); var bIn = el('button', { type: 'submit', class: 'pri' }, 'Sign in'); row3.append(bIn);
        var back = el('button', { type: 'button', class: 'lnk' }, 'Email me a code instead');
        f.append(a1, a2, row3, msg, back); (st.email ? pw : em2).focus();
        back.onclick = function () { st.step = 'email'; st.email = em2.value.trim(); draw(); };
        f.onsubmit = function (e) {
          e.preventDefault(); bIn.disabled = true; say('Signing in…');
          sb.auth.signInWithPassword({ email: em2.value.trim(), password: pw.value }).then(function (r) {
            bIn.disabled = false;
            if (r.error) { say('Couldn’t sign in: ' + r.error.message); return; }
            wrap.remove(); start(r.data.session);
          }).catch(function () { bIn.disabled = false; say('Couldn’t reach the server. Check your connection and try again.'); });
        };
      }
    }
    draw();
  }

  function start(session) {
    uid = session.user.id; email = session.user.email || '';
    LS.set('lo.lastUser', { id: uid, email: email });
    authResolve(true);
  }

  function boot() {
    if (!sb) { authResolve(false); return; }
    sb.auth.getSession().then(function (r) {
      var s = r && r.data && r.data.session;
      if (s) start(s);
      else {
        var last = LS.get('lo.lastUser', null);
        // Offline with a previous account on this device: open from the local copy.
        if (last && !navigator.onLine) { uid = last.id; email = last.email; authResolve(true); }
        else showAuth();
      }
    }).catch(function () {
      var last = LS.get('lo.lastUser', null);
      if (last) { uid = last.id; email = last.email; authResolve(true); } else showAuth();
    });
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot); else boot();

  function signOut() {
    var done = function () {
      Object.keys(localStorage).forEach(function (k) { if (k.indexOf('lo.c.') === 0 || k.indexOf('lo.q.') === 0) LS.del(k); });
      LS.del('lo.lastUser'); LS.del('lo.notif'); location.reload();
    };
    flush().then(function () { return sb.auth.signOut(); }).then(done, done);
  }

  /* ---------------- data store ---------------- */
  var TABLE = 'lo_items';
  var cache = {};          // coll -> { id: data }
  var subs = {};           // coll -> [callbacks]
  var queue = [];          // pending writes {coll,id,data}
  var emitT = {};
  var NO_CACHE = { 'lists/backups': 1 };

  function rel(path) {
    var pre = 'data/users/' + uid;
    if (path === pre) return '';
    if (path.indexOf(pre + '/') === 0) return path.slice(pre.length + 1);
    return path;
  }
  function splitDoc(path) { var r = rel(path), i = r.lastIndexOf('/'); return { coll: i < 0 ? '' : r.slice(0, i), id: i < 0 ? r : r.slice(i + 1) }; }
  function qKey() { return 'lo.q.' + uid; }
  function cKey(coll) { return 'lo.c.' + uid + '.' + coll; }
  function loadQueue() { queue = LS.get(qKey(), []); }
  function saveQueue() { LS.set(qKey(), queue); }
  function getColl(coll) {
    if (!cache[coll]) cache[coll] = NO_CACHE[coll] ? {} : LS.get(cKey(coll), null) || {};
    return cache[coll];
  }
  function persist(coll) { if (!NO_CACHE[coll]) LS.set(cKey(coll), cache[coll] || {}); }
  function pendingFor(coll, id) { for (var i = queue.length - 1; i >= 0; i--) if (queue[i].coll === coll && queue[i].id === id) return queue[i]; return null; }
  function snapshot(coll, fromCache) {
    var c = getColl(coll), docs = [];
    Object.keys(c).forEach(function (id) { var d = c[id]; docs.push({ id: id, exists: true, data: function () { return d; } }); });
    return { docs: docs, empty: !docs.length, size: docs.length, metadata: { fromCache: !!fromCache } };
  }
  function emit(coll, fromCache) {
    clearTimeout(emitT[coll]);
    emitT[coll] = setTimeout(function () { (subs[coll] || []).forEach(function (cb) { try { cb(snapshot(coll, fromCache)); } catch (e) { console.error(e); } }); }, 40);
  }

  function fetchColl(coll) {
    if (!sb || !navigator.onLine) return Promise.reject(new Error('offline'));
    var all = [], from = 0, size = 1000;
    function page() {
      return sb.from(TABLE).select('id,data').eq('coll', coll).range(from, from + size - 1).then(function (r) {
        if (r.error) throw r.error;
        all = all.concat(r.data || []);
        if ((r.data || []).length === size) { from += size; return page(); }
        var fresh = {};
        all.forEach(function (row) { fresh[row.id] = row.data; });
        queue.forEach(function (op) { if (op.coll === coll) { if (op.data) fresh[op.id] = op.data; else delete fresh[op.id]; } });
        cache[coll] = fresh; persist(coll);
        return fresh;
      });
    }
    return page();
  }

  var flushing = null;
  function flush() {
    if (flushing) return flushing;
    if (!sb || !queue.length) return Promise.resolve();
    flushing = (function next() {
      if (!queue.length || !navigator.onLine) return Promise.resolve();
      var op = queue[0];
      var p = op.data
        ? sb.from(TABLE).upsert({ user_id: uid, coll: op.coll, id: op.id, data: op.data, updated_at: new Date().toISOString() }, { onConflict: 'user_id,coll,id' })
        : sb.from(TABLE).delete().eq('coll', op.coll).eq('id', op.id);
      return p.then(function (r) {
        if (r.error) {
          var net = !r.status || r.status >= 500 || r.status === 401 || r.status === 408 || r.status === 429;
          if (net) throw r.error;                       // keep it and retry later
          console.warn('LifeOutline: dropped a change the server refused', r.error);
        }
        if (queue[0] === op) queue.shift(); saveQueue();
        return next();
      });
    })().catch(function () { }).then(function () { flushing = null; });
    return flushing;
  }
  setInterval(function () { if (queue.length) flush(); }, 15000);
  window.addEventListener('online', function () { flush().then(refreshAll); });
  document.addEventListener('visibilitychange', function () { if (document.visibilityState === 'visible') flush().then(refreshAll); });

  function refreshAll() {
    Object.keys(subs).forEach(function (coll) { fetchColl(coll).then(function () { emit(coll, false); }, function () { }); });
  }

  var channel = null;
  function listen() {
    if (channel || !sb) return;
    channel = sb.channel('lo-' + uid).on('postgres_changes', { event: '*', schema: 'public', table: TABLE, filter: 'user_id=eq.' + uid }, function (p) {
      var row = (p.eventType === 'DELETE' ? p.old : p.new) || {};
      var coll = row.coll, id = row.id;
      if (coll == null || id == null || !subs[coll]) return;
      if (pendingFor(coll, id)) return;                  // our unsent change is newer
      var c = getColl(coll);
      if (p.eventType === 'DELETE') delete c[id]; else c[id] = p.new.data;
      persist(coll); emit(coll, false);
    }).subscribe(function (status) { if (status === 'SUBSCRIBED') refreshAll(); });
  }

  function makeDb() {
    loadQueue(); flush();
    return {
      collection: function (path) {
        var coll = rel(path);
        return {
          onSnapshot: function (cb, eb) {
            (subs[coll] = subs[coll] || []).push(cb);
            var had = Object.keys(getColl(coll)).length > 0 && !NO_CACHE[coll];
            if (had) setTimeout(function () { cb(snapshot(coll, true)); }, 0);
            fetchColl(coll).then(function () { emit(coll, false); }, function () { if (!had) setTimeout(function () { cb(snapshot(coll, true)); }, 0); });
            listen();
            return function () { subs[coll] = (subs[coll] || []).filter(function (f) { return f !== cb; }); };
          },
          get: function () {
            return fetchColl(coll).then(function () { return snapshot(coll, false); }, function () { return snapshot(coll, true); });
          }
        };
      },
      doc: function (path) {
        var d = splitDoc(path);
        function write(data) {
          var c = getColl(d.coll);
          if (data) c[d.id] = JSON.parse(JSON.stringify(data)); else delete c[d.id];
          persist(d.coll);
          queue = queue.filter(function (op) { return !(op.coll === d.coll && op.id === d.id); });
          queue.push({ coll: d.coll, id: d.id, data: data ? c[d.id] : null });
          saveQueue(); flush();
          return Promise.resolve();
        }
        return {
          set: function (v) { return write(v); },
          update: function (v) { var c = getColl(d.coll); return write(Object.assign({}, c[d.id] || {}, v)); },
          delete: function () { return write(null); },
          get: function () { var c = getColl(d.coll), v = c[d.id]; return Promise.resolve({ id: d.id, exists: v !== undefined, data: function () { return v; } }); }
        };
      }
    };
  }

  var userNs = {
    id: function () { return Promise.resolve(uid); },
    me: function () { return Promise.resolve({ id: uid, name: email }); },
    isOwner: function () { return Promise.resolve(true); },
    canEdit: function () { return Promise.resolve(true); },
    can: function () { return Promise.resolve(true); },
    profiles: function () { return Promise.resolve({}); },
    search: function () { return Promise.resolve([]); }
  };

  var downloadsNs = isNative ? null : {
    save: function (o) {
      var blob = o.data instanceof Blob ? o.data : new Blob([o.data], { type: 'text/calendar' });
      var a = document.createElement('a'); a.href = URL.createObjectURL(blob); a.download = o.filename || 'download';
      document.body.appendChild(a); a.click(); setTimeout(function () { URL.revokeObjectURL(a.href); a.remove(); }, 1000);
      return Promise.resolve({ status: 'saved' });
    }
  };

  window.claude = {
    use: function (name) {
      if (name === 'downloads') return Promise.resolve(downloadsNs);
      return authReady.then(function (ok) {
        if (!ok || !uid) return null;
        if (name === 'db') return makeDb();
        if (name === 'user') return userNs;
        return null;
      });
    }
  };

  /* ---------------- account panel (shown in Settings) ---------------- */
  window.LO_accountHTML = function () {
    var esc = function (s) { return String(s || '').replace(/[&<>"']/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]; }); };
    if (!sb) return '<h3>Account</h3><p class="sm" style="margin:0">Sync isn’t set up in this copy, so tasks stay on this device.</p>';
    var pend = queue.length ? ' · ' + queue.length + ' change' + (queue.length > 1 ? 's' : '') + ' waiting to sync' : ' · all changes synced';
    return '<h3>Account</h3><p class="sm" style="margin:0">Signed in as <b>' + esc(email) + '</b>' + (navigator.onLine ? pend : ' · offline — changes will sync when you reconnect') + '</p>' +
      '<div class="pa">' + (isNative ? '<button class="btn" data-lo-act="exact">Allow exact reminder times</button>' : '') + '<button class="btn danger" data-lo-act="signout">Sign out</button></div>';
  };
  document.addEventListener('click', function (e) {
    var b = e.target.closest && e.target.closest('[data-lo-act]'); if (!b) return;
    if (b.dataset.loAct === 'signout') { b.disabled = true; b.textContent = 'Signing out…'; signOut(); }
    if (b.dataset.loAct === 'exact') { var LN = plugin('LocalNotifications'); if (LN && LN.changeExactNotificationSetting) LN.changeExactNotificationSetting().catch(function () { }); }
  });

  /* ---------------- Android extras ---------------- */
  function plugin(n) { return Cap && Cap.Plugins ? Cap.Plugins[n] : null; }
  if (!isNative) return;

  var LN = plugin('LocalNotifications'), Pref = plugin('Preferences'), WB = plugin('WidgetBridge'), App = plugin('App');
  var hookT = null, lastWidget = '', permAsked = false;

  function nid(id) { var h = 0; for (var i = 0; i < id.length; i++) { h = ((h << 5) - h + id.charCodeAt(i)) | 0; } return Math.abs(h) % 2000000000 + 1; }
  function parseLocal(s) { var a = s.split(/[-T:]/).map(Number); return new Date(a[0], a[1] - 1, a[2], a[3], a[4]); }

  function syncReminders(LO) {
    if (!LN) return;
    var S = LO.S, now = Date.now(), want = {};
    Object.keys(S.W.me.tasks).forEach(function (k) {
      var t = S.W.me.tasks[k];
      if (!t.rem || t.done) return;
      var at = parseLocal(t.rem);
      if (at.getTime() <= now) return;
      want[nid(t.id)] = { at: at, title: t.title || 'Untitled', id: t.id, key: t.rem + '|' + (t.title || '') };
    });
    var ids = Object.keys(want).sort(function (a, b) { return want[a].at - want[b].at; }).slice(0, 60);
    var keep = {}; ids.forEach(function (i) { keep[i] = want[i]; });
    var prev = LS.get('lo.notif', {}), cancel = [], add = [];
    Object.keys(prev).forEach(function (i) { if (!keep[i] || keep[i].key !== prev[i]) cancel.push({ id: Number(i) }); });
    Object.keys(keep).forEach(function (i) { if (prev[i] !== keep[i].key) add.push(keep[i]); });
    if (!cancel.length && !add.length) return;
    var next = {}; Object.keys(keep).forEach(function (i) { next[i] = keep[i].key; });
    var go = function () {
      var p = cancel.length ? LN.cancel({ notifications: cancel }) : Promise.resolve();
      p.catch(function () { }).then(function () {
        if (!add.length) { LS.set('lo.notif', next); return; }
        return LN.schedule({ notifications: add.map(function (x) {
          return { id: nid(x.id), title: x.title, body: 'LifeOutline reminder', schedule: { at: x.at, allowWhileIdle: true }, extra: { taskId: x.id }, smallIcon: 'ic_stat_lo', iconColor: '#4FC1C6' };
        }) }).then(function () { LS.set('lo.notif', next); });
      }).catch(function (e) { console.warn('reminders', e); });
    };
    if (add.length && !permAsked) {
      permAsked = true;
      LN.checkPermissions().then(function (r) { return r.display === 'granted' ? r : LN.requestPermissions(); }).then(go, go);
    } else go();
  }

  function dueLabel(LO, d) {
    if (!d) return ''; var td = LO.today(); if (d < td) return 'Overdue'; if (d === td) return 'Today';
    var dt = new Date(d + 'T12:00:00'); return dt.toLocaleDateString(undefined, { month: 'short', day: 'numeric' });
  }
  function syncWidget(LO) {
    if (!Pref || !WB) return;
    var S = LO.S;
    if (S.ws !== 'me') return;
    var list = LO.nextActions().filter(function (x) { return !x.t.done; });
    var data = JSON.stringify({ count: list.length, items: list.slice(0, 5).map(function (x) { return { title: x.t.title || 'Untitled', due: dueLabel(LO, x.c.due) }; }) });
    if (data === lastWidget) return; lastWidget = data;
    Pref.set({ key: 'widget', value: data }).then(function () { return WB.refresh(); }).catch(function () { });
  }

  window.LO_hook = function () {
    clearTimeout(hookT);
    hookT = setTimeout(function () {
      var LO = window.LO; if (!LO || !LO.ready()) return;
      try { syncReminders(LO); } catch (e) { console.warn(e); }
      try { syncWidget(LO); } catch (e) { console.warn(e); }
      takePending();
    }, 1200);
  };

  function takePending() {
    if (!WB || !window.LO || !window.LO.ready()) return;
    WB.takePending().then(function (r) {
      if (!r || !r.kind) return;
      if (r.kind === 'share' && r.text) window.LO.capture(r.text);
      if (r.kind === 'quickadd') window.LO.openCapture();
    }).catch(function () { });
  }
  if (WB) WB.addListener('pending', function () { takePending(); });
  if (App) App.addListener('resume', function () { takePending(); });
  if (LN) LN.addListener('localNotificationActionPerformed', function (a) {
    var id = a && a.notification && a.notification.extra && a.notification.extra.taskId;
    var tryOpen = function (n) { if (window.LO && window.LO.ready()) window.LO.openTask(id); else if (n < 20) setTimeout(function () { tryOpen(n + 1); }, 500); };
    if (id) tryOpen(0);
  });
})();
