'use strict';

/* ================= helpers ================= */
const $ = (s) => document.querySelector(s);
const OM = ['ראשון', 'שני', 'שלישי', 'רביעי', 'חמישי', 'שישי', 'שביעי', 'שמיני', 'תשיעי', 'עשירי'];
const OF = ['ראשונה', 'שנייה', 'שלישית', 'רביעית', 'חמישית', 'שישית', 'שביעית', 'שמינית', 'תשיעית', 'עשירית'];
const ordM = (n) => OM[n - 1] || String(n);
const ordF = (n) => OF[n - 1] || String(n);
const uid = () => Math.random().toString(36).slice(2, 9);
const clone = (o) => JSON.parse(JSON.stringify(o));
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const mmss = (sec) => { sec = Math.max(0, Math.round(sec)); return Math.floor(sec / 60) + ':' + String(sec % 60).padStart(2, '0'); };
const fmtMs = (ms) => (ms == null || isNaN(ms) ? '—' : mmss(ms / 1000));
const fmtCount = (ms) => mmss(Math.ceil(Math.max(0, ms) / 1000));
const kgStr = (v) => (v == null || v === '' || isNaN(v) ? '—' : String(Math.round(v * 100) / 100));
const topRep = (r) => { const m = String(r).match(/\d+/g); return m ? +m[m.length - 1] : 10; };
const dur = (min, sec) => (min ? min + ' דק׳' : '') + (min && sec ? ' ' : '') + (sec ? sec + ' שנ׳' : '');
function human(sec) { sec = Math.round(sec); if (sec < 60) return sec + ' שנ׳'; const m = Math.floor(sec / 60), s = sec % 60; return dur(m, s); }
function dateStr(ts) { const d = new Date(ts); return d.toLocaleDateString('he-IL', { weekday: 'short', day: 'numeric', month: 'numeric', year: '2-digit' }) + ' · ' + d.toLocaleTimeString('he-IL', { hour: '2-digit', minute: '2-digit' }); }
function hms(ms) { const t = Math.max(0, Math.round(ms / 1000)); const h = Math.floor(t / 3600), m = Math.floor(t % 3600 / 60), s = t % 60; return (h ? h + ':' + String(m).padStart(2, '0') : m) + ':' + String(s).padStart(2, '0'); }
function fullDate(ts) { const d = new Date(ts); return d.toLocaleDateString('he-IL', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' }) + ' · ' + d.toLocaleTimeString('he-IL', { hour: '2-digit', minute: '2-digit' }); }

const ICON = {
  gear: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z"/></svg>',
  back: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M9 6l6 6-6 6"/></svg>',
  up: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><path d="M6 15l6-6 6 6"/></svg>',
  down: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><path d="M6 9l6 6 6-6"/></svg>',
  trash: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3"/></svg>',
  play: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M8 5.5v13a1 1 0 0 0 1.5.9l10.2-6.5a1 1 0 0 0 0-1.7L9.5 4.6A1 1 0 0 0 8 5.5z"/></svg>',
  pause: '<svg viewBox="0 0 24 24" fill="currentColor"><rect x="6" y="5" width="4" height="14" rx="1.3"/><rect x="14" y="5" width="4" height="14" rx="1.3"/></svg>',
  skip: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M18 6.5v11a1 1 0 0 1-1.5.9L8 13v4.5a1 1 0 0 1-2 0v-11a1 1 0 0 1 2 0V11l8.5-5.4A1 1 0 0 1 18 6.5z"/></svg>',
  check: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12.5l4.5 4.5L19 7.5"/></svg>',
  stop: '<svg viewBox="0 0 24 24" fill="currentColor"><rect x="6" y="6" width="12" height="12" rx="2.5"/></svg>',
  share: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3v12M7 8l5-5 5 5M5 14v5a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-5"/></svg>',
};

const COLORS = ['#e5483b', '#3b6bff', '#8b3cf0', '#f0a23a', '#c0709a', '#3fbf8f', '#6b6577'];
const [RED, BLUE, PURPLE, ORANGE, PINK, GREEN, GRAY] = COLORS;

/* ================= native bridge (with browser mock) ================= */
function mockBridge() {
  let st = null;
  const now = () => Date.now();
  const el = () => { const t = now() - st.ps - st.pa - (st.paused ? now() - st.pst : 0); return Math.max(0, t); };
  function begin() { st.ps = now(); st.pa = 0; st.dur = (st.plan[st.idx].dur || 0) * 1000; st.rec[st.idx] = [now(), 0, 0]; }
  function end() {
    if (st.paused) { st.pa += now() - st.pst; st.paused = false; }
    st.rec[st.idx][1] = now(); st.rec[st.idx][2] = st.pa; st.idx++;
    if (st.idx >= st.plan.length) { st.running = false; st.finished = true; } else begin();
  }
  setInterval(() => {
    if (!st || !st.running) return;
    if (st.paused) { /* no time limit */ }
    else if (st.dur > 0 && st.dur - el() <= 0 && !st.ringing) {
      if (DB && DB.settings.ringLoop) { st.ringing = true; st.rs = now(); } else end();
    }
  }, 100);
  return {
    mock: true,
    start(p) { this.startAt(p, 0); },
    startAt(p, k) { const plan = JSON.parse(p); st = { plan, idx: k > 0 && k < plan.length ? k : 0, running: true, finished: false, paused: false, rec: plan.map(() => [0, 0, 0]) }; begin(); },
    pause() { if (st && st.running && !st.paused && !st.ringing) { st.paused = true; st.pst = now(); } },
    resume() { if (st && st.paused) { st.pa += now() - st.pst; st.paused = false; } },
    skip() { if (st && st.running) { st.ringing = false; end(); } },
    addTime(s) {
      if (!st || !st.running || st.dur <= 0) return;
      if (st.ringing) { if (s > 0) { st.ringing = false; st.dur = el() + s * 1000; } return; }
      st.dur = Math.max(el() + 1000, st.dur + s * 1000);
    },
    setRemaining(ms) { if (!st || !st.running || st.dur <= 0) return; st.ringing = false; st.dur = el() + Math.max(1000, ms); },
    stop() { if (st && st.running) { st.rec[st.idx][1] = now(); st.rec[st.idx][2] = st.pa; st.running = false; } },
    getState() {
      if (!st) return JSON.stringify({ running: false, finished: false, idx: -1, n: 0, records: [] });
      const e = st.running ? el() : 0;
      return JSON.stringify({ running: st.running, finished: st.finished, idx: st.idx, n: st.plan.length, paused: st.paused, ringing: !!st.ringing, overMs: st.ringing ? now() - st.rs : 0, durMs: st.dur, elapsedMs: e, remainingMs: st.dur > 0 ? st.dur - e : 0, pausedForMs: st.paused ? now() - st.pst : 0, records: st.rec });
    },
    shareBackup(c) { toast('חלון שיתוף (דמו)'); return true; },
    _t: '', backupTarget() { return this._t; }, writeBackup(c) { setTimeout(() => window.onExportDone(true, true, false), 100); }, forgetBackupTarget() { this._t = ''; },
    exportFile(name, c) { this._t = name; const a = document.createElement('a'); a.href = URL.createObjectURL(new Blob([c], { type: 'application/json' })); a.download = name; a.click(); setTimeout(() => window.onExportDone(true, true), 100); },
    importFile() { const i = document.createElement('input'); i.type = 'file'; i.onchange = async () => window.onImportFile(await i.files[0].text()); i.click(); },
    saveSettings() {}, keepScreenOn() {}, exit() {}, testBeep() { toast('צפצוף (דמו)'); },
    share(t) { console.log(t); toast('הועתק ללוג'); }, previewSound(n) { toast('▶ ' + n); }, pickRingtone(slot) { setTimeout(() => window.onRingtonePicked(slot, 'content://demo', 'Ringtone demo'), 200); }, islandInfo() { return 'browser mock'; },
    openBattery() {}, openNotifications() {}, openAppInfo() {},
  };
}
const N = window.Android || mockBridge();
const nState = () => { try { return JSON.parse(N.getState()); } catch (e) { return { running: false, finished: false, records: [] }; } };

/* ================= data ================= */
function mkEx(name, reps, sets, color, rest) {
  return { id: uid(), name, reps, sets, color, work: 45, rest: rest || 90, prep: 10, restPerSet: [], transition: 120,
    warmup: { on: false, reps: '10', work: 45, rest: 60 }, weights: [], warmKg: null };
}
function defaultStore() {
  return {
    v: 1,
    workouts: [
      { id: 'A', name: 'אימון A', exercises: [
        mkEx('לחיצת חזה - בנץ\' פרס', '6-8', 3, RED, 150),
        mkEx('פרפר במכונה', '10-12', 3, RED),
        mkEx('לחיצת כתפיים משקולות יד', '8-10', 3, BLUE, 120),
        mkEx('הרחקת כתפיים', '10-12', 3, BLUE),
        mkEx('פשיטת מרפק בV פולי עליון', '8-10', 2, PURPLE),
        mkEx('פשיטת מרפק יד יד פולי עליון', '10-12', 2, PURPLE),
        mkEx('כפיפות בטן', '15', 3, GRAY, 60),
      ] },
      { id: 'B', name: 'אימון B', exercises: [
        mkEx('פולי עליון במשולש', '8-10', 3, GREEN, 120),
        mkEx('חתירה יד יד במכונה', '10-12', 2, GREEN),
        mkEx('חתירה באחיזה רחבה', '8-10', 2, GREEN, 120),
        mkEx('יד קדמית בפריצר במכונה', '8-10', 2, ORANGE),
        mkEx('יד קדמית בפולי תחתון בחבל', '10-12', 2, ORANGE),
        mkEx('האק סקוואט', '6-9', 3, PINK, 150),
        mkEx('כפיפת ברך בישיבה', '10-12', 2, PINK),
      ] },
    ],
    history: [],
    settings: { resumeMusic: true, ticks: true, vibrate: true, ringLoop: true, cameraLast: false, liveSeconds: true, soundWork: 'beep', soundRest: 'beep', uriWork: '', uriRest: '', nameWork: '', nameRest: '', gh: { token: '', repo: '', path: 'interval-timer-data.json', auto: true, last: 0 } },
  };
}

/* durable storage: native file (survives app kill), localStorage as fallback */
const hasNative = !!(window.Android && window.Android.saveData);
const store = {
  get(k) {
    if (hasNative) { try { const v = N.loadData(k); if (v) return v; } catch (e) {} }
    return localStorage.getItem(k);
  },
  set(k, v) {
    if (hasNative) { try { N.saveData(k, v == null ? '' : v); } catch (e) {} }
    try { if (v == null) localStorage.removeItem(k); else localStorage.setItem(k, v); } catch (e) {}
  },
};

let DB;
function load() {
  try { DB = JSON.parse(store.get('it.db')); } catch (e) { DB = null; }
  if (!DB || !DB.workouts) DB = defaultStore();
  const d = defaultStore().settings;
  DB.settings = Object.assign({}, d, DB.settings || {});
  DB.settings.gh = Object.assign({}, d.gh, DB.settings.gh || {});
  DB.history = DB.history || [];
  syncSettings();
}
let backupTimer = null;
function save(noBackup) {
  if (!noBackup) DB.updatedAt = Date.now();
  store.set('it.db', JSON.stringify(DB));
  if (!noBackup && backupReady()) {
    backupDirty = true;
    clearTimeout(backupTimer);
    backupTimer = setTimeout(() => ghBackup(true), 3000);
  }
}
let backupDirty = false;
const backupReady = () => DB.settings.gh.auto && DB.settings.gh.token && DB.settings.gh.repo;
function flushBackup() {
  if (backupDirty && backupReady()) { clearTimeout(backupTimer); ghBackup(true); }
}
window.onAppPause = flushBackup;
document.addEventListener('visibilitychange', () => { if (document.hidden) flushBackup(); });
window.addEventListener('pagehide', flushBackup);
function syncSettings() {
  const s = DB.settings;
  try { N.saveSettings(JSON.stringify({ resumeMusic: s.resumeMusic, ticks: s.ticks, vibrate: s.vibrate, ringLoop: s.ringLoop, liveSeconds: s.liveSeconds, soundWork: s.soundWork, soundRest: s.soundRest, uriWork: s.uriWork, uriRest: s.uriRest })); } catch (e) {}
}
const W = (id) => DB.workouts.find((w) => w.id === id);

/* ================= GitHub backup ================= */
const b64e = (s) => btoa(unescape(encodeURIComponent(s)));
const b64d = (s) => decodeURIComponent(escape(atob(s.replace(/\s/g, ''))));
async function gh(method, path, body) {
  const g = DB.settings.gh;
  const r = await fetch('https://api.github.com' + path, {
    method,
    headers: { Authorization: 'Bearer ' + g.token.trim(), Accept: 'application/vnd.github+json', 'Content-Type': 'application/json' },
    body: body ? JSON.stringify(body) : undefined,
  });
  let j = null; try { j = await r.json(); } catch (e) {}
  return { status: r.status, json: j };
}
function backupPayload() {
  const d = clone(DB);
  d.settings.gh = { path: d.settings.gh.path, repo: d.settings.gh.repo, auto: d.settings.gh.auto };
  d.savedAt = new Date().toISOString();
  return JSON.stringify(d, null, 1);
}
async function ghEnsureRepo() {
  const g = DB.settings.gh;
  const repo = g.repo.trim();
  const r = await gh('GET', '/repos/' + repo);
  if (r.status === 200) return true;
  if (r.status === 404) {
    const name = repo.split('/')[1];
    const c = await gh('POST', '/user/repos', { name, private: true, description: 'Interval Timer backup', auto_init: true });
    return c.status === 201;
  }
  throw new Error('GitHub ' + r.status + (r.json && r.json.message ? ': ' + r.json.message : ''));
}
let ghSilent = true;
window.onGhResult = function (ok, msg) {
  if (ok) { DB.settings.gh.last = Date.now(); backupDirty = false; save(true); if (!ghSilent) toast('גובה ל-GitHub ✓'); }
  else if (!ghSilent) toast('הגיבוי נכשל: ' + msg);
  if (view.name === 'settings') render();
};
async function ghBackup(silent) {
  const g = DB.settings.gh;
  if (!g.token || !g.repo) { if (!silent) toast('צריך טוקן ושם ריפו'); return; }
  if (N.githubBackup) {
    ghSilent = !!silent;
    if (!silent) toast('מגבה…');
    N.githubBackup(g.token.trim(), g.repo.trim(), g.path || 'interval-timer-data.json', backupPayload());
    return;
  }
  try {
    await ghEnsureRepo();
    const p = '/repos/' + g.repo.trim() + '/contents/' + encodeURIComponent(g.path || 'interval-timer-data.json');
    const cur = await gh('GET', p);
    const body = { message: 'backup ' + new Date().toISOString(), content: b64e(backupPayload()) };
    if (cur.status === 200 && cur.json && cur.json.sha) body.sha = cur.json.sha;
    const r = await gh('PUT', p, body);
    if (r.status !== 200 && r.status !== 201) throw new Error('GitHub ' + r.status + (r.json && r.json.message ? ': ' + r.json.message : ''));
    DB.settings.gh.last = Date.now(); backupDirty = false; save(true);
    if (!silent) toast('גובה ל-GitHub ✓');
    if (view.name === 'settings') render();
  } catch (e) {
    if (!silent) toast('הגיבוי נכשל: ' + e.message);
  }
}
/* auto=true: silent, and only if the GitHub copy is newer than what's on the phone */
async function ghRestore(auto) {
  const g = DB.settings.gh;
  if (!g.token || !g.repo) { if (!auto) toast('צריך טוקן ושם ריפו'); return; }
  try {
    const url = 'https://api.github.com/repos/' + g.repo.trim() + '/contents/' + encodeURIComponent(g.path || 'interval-timer-data.json');
    const res = await fetch(url, { headers: { Authorization: 'Bearer ' + g.token.trim(), Accept: 'application/vnd.github.raw+json' }, cache: 'no-store' });
    if (res.status !== 200) {
      if (auto) { if (res.status === 404 && backupReady()) ghBackup(true); return; }
      throw new Error(res.status === 404 ? 'לא נמצא גיבוי' : 'GitHub ' + res.status);
    }
    const data = JSON.parse(await res.text());
    if (!data.workouts) throw new Error('קובץ לא תקין');
    if (auto && !((data.updatedAt || 0) > (DB.updatedAt || 0))) {
      // phone is newer (e.g. a backup that failed offline) -> push it now
      if ((DB.updatedAt || 0) > (data.updatedAt || 0) && backupReady()) ghBackup(true);
      return;
    }
    if (auto && S) return; // never replace data in the middle of a workout
    const keep = DB.settings.gh;
    DB = data;
    DB.settings = Object.assign(defaultStore().settings, DB.settings || {});
    DB.settings.gh = Object.assign({}, keep);
    DB.history = DB.history || [];
    DB.updatedAt = data.updatedAt || Date.now();
    save(true); syncSettings();
    toast(auto ? 'הנתונים שוחזרו מהגיבוי ✓' : 'שוחזר מ-GitHub ✓');
    if (view.name !== 'run') render();
  } catch (e) { if (!auto) toast('שחזור נכשל: ' + e.message); }
}

/* ================= file backup (Drive / any folder) ================= */
const BACKUP_NAME = 'Interval-Timer-backup.json';
async function exportBackup(newPlace) {
  const target = !newPlace && N.backupTarget ? N.backupTarget() : '';
  if (target) {
    if (!(await confirmBox('להחליף את קובץ הגיבוי?', `הקובץ "${target}" יוחלף בגיבוי חדש.`, 'כן, החלף'))) return;
    N.writeBackup(backupPayload());
  } else {
    N.exportFile(BACKUP_NAME, backupPayload());
  }
}
function shareBackup() {
  if (!N.shareBackup) return toast('לא נתמך');
  if (N.shareBackup(backupPayload())) { DB.settings.fileBackupAt = Date.now(); save(true); }
  else toast('יצירת הקובץ נכשלה');
}
window.onExportDone = function (ok, chosen, lost) {
  if (ok) { DB.settings.fileBackupAt = Date.now(); save(true); toast('קובץ הגיבוי נשמר ✓'); if (view.name === 'settings') render(); }
  else if (lost) { toast('הקובץ הקודם לא נמצא, בחר מיקום'); if (N.forgetBackupTarget) N.forgetBackupTarget(); N.exportFile(BACKUP_NAME, backupPayload()); }
  else if (chosen) toast('השמירה נכשלה');
};
window.onImportFile = async function (text) {
  let data;
  try { data = JSON.parse(text); } catch (e) { data = null; }
  if (!data || !Array.isArray(data.workouts)) { toast('זה לא קובץ גיבוי של טיימר אימון'); return; }
  const when = data.savedAt ? dateStr(Date.parse(data.savedAt)) : '';
  const n = (data.history || []).length;
  if (!(await confirmBox('לשחזר מהקובץ?', `${data.workouts.length} אימונים · ${n} דוחות${when ? ' · נשמר ' + when : ''}. הנתונים הנוכחיים בטלפון יוחלפו.`, 'שחזר'))) return;
  const keep = DB.settings.gh;
  DB = data;
  DB.settings = Object.assign(defaultStore().settings, DB.settings || {});
  DB.settings.gh = Object.assign({}, defaultStore().settings.gh, keep);
  DB.history = DB.history || [];
  save(); syncSettings();
  toast('שוחזר מהקובץ ✓');
  go('home');
};

/* ================= session / plan ================= */
let S = null; // active session (persisted)
function saveSession() { store.set('it.session', S ? JSON.stringify(S) : null); }
function loadSession() { try { S = JSON.parse(store.get('it.session')); } catch (e) { S = null; } }

function workFor(ex) { return ex.work > 0 && ex.long ? ex.work + (ex.longAdd != null ? ex.longAdd : 15) : ex.work; } // a "long exercise" gets extra seconds on its work timer
function prepFor(ex) { return ex.prep != null ? ex.prep : 10; } // "get ready" seconds before each set (0 = off)
function restFor(ex, s) { const v = ex.restPerSet && ex.restPerSet[s]; return v != null ? v : ex.rest; }

function buildPlan(w) {
  const ph = [];
  w.exercises.forEach((ex, i) => {
    const last = i === w.exercises.length - 1;
    const next = last ? null : w.exercises[i + 1];
    if (ex.warmup && ex.warmup.on) {
      ph.push({ kind: 'warm', ex: i, set: -1, title: ex.name, label: 'חימום', dur: ex.warmup.work });
      ph.push({ kind: 'rest', ex: i, set: -1, title: ex.name, label: 'הפסקה', dur: ex.warmup.rest });
    }
    for (let s = 0; s < ex.sets; s++) {
      ph.push({ kind: 'work', ex: i, set: s, title: ex.name, label: 'סט ' + ordM(s + 1) + (s === ex.sets - 1 ? ' ואחרון' : ''), lastSet: s === ex.sets - 1, dur: workFor(ex) });
      if (s < ex.sets - 1) ph.push({ kind: 'rest', ex: i, set: s, title: ex.name, label: 'הפסקה ' + ordF(s + 1), dur: restFor(ex, s) });
      else if (!last) ph.push({ kind: 'rest', ex: i, set: s, trans: true, title: next.name, label: 'הפסקה', next: next.name, dur: ex.transition }); // the rest between exercises belongs to the next exercise
    }
  });
  // optional 📷 on the rest right before each exercise's last set (reminder to set up the tripod)
  if (DB.settings.cameraLast) {
    ph.forEach((p, k) => { const prev = ph[k - 1]; if (p.lastSet && prev && prev.kind === 'rest') prev.label += ' 📷'; });
  }
  // "get ready for the set": its own countdown between every rest and the set that follows
  const out = [];
  ph.forEach((p) => {
    const prev = out[out.length - 1];
    if (p.kind !== 'rest' && ((prev && prev.kind === 'rest') || !prev)) {
      const d = prepFor(w.exercises[p.ex]);
      if (d > 0) out.push({ kind: 'rest', prep: true, ex: p.ex, set: p.set, title: p.title, label: prev ? 'להתכונן לסט' : 'להתכונן לסט הראשון', dur: d }); // the very first one opens the workout
    }
    out.push(p);
  });
  return out;
}
function estimate(w) { return buildPlan(w).reduce((a, p) => a + (p.dur || 0), 0); }
function totalSets(w) { return w.exercises.reduce((a, e) => a + (+e.sets || 0), 0); }

/* ================= view / router ================= */
let view = { name: 'home' };
function go(name, extra) { view = Object.assign({ name }, extra || {}); render(); window.scrollTo(0, 0); }

function render() {
  const app = $('#app');
  stopLoop();
  const v = view.name;
  if (v === 'home') app.innerHTML = vHome();
  else if (v === 'edit') app.innerHTML = vEdit();
  else if (v === 'exercise') app.innerHTML = vExercise();
  else if (v === 'prep') app.innerHTML = vPrep();
  else if (v === 'run') { app.innerHTML = vRun(); startLoop(); }
  else if (v === 'finish') app.innerHTML = vFinish();
  else if (v === 'report') app.innerHTML = vReport();
  else if (v === 'history') app.innerHTML = vHistory();
  else if (v === 'settings') app.innerHTML = vSettings();
}

window.onAndroidBack = function () {
  if (!$('#modal').classList.contains('hidden')) { closeModal(); return; }
  const v = view.name;
  if (v === 'home') N.exit();
  else if (v === 'exercise') go('edit', { wid: view.wid });
  else if (v === 'run' || v === 'finish') go('home');
  else go('home');
};
window.onAppResume = function () {
  if (view.name === 'settings') { render(); return; }
  const st = nState();
  if (S && view.name === 'home' && (st.running || st.finished)) render();
};

/* ================= UI bits ================= */
function toast(msg) {
  const t = $('#toast'); t.textContent = msg; t.classList.add('show');
  clearTimeout(toast._t); toast._t = setTimeout(() => t.classList.remove('show'), 2400);
}
function closeModal() { $('#modal').classList.add('hidden'); $('#modal').innerHTML = ''; }
function confirmBox(title, text, okLabel, danger, cancelLabel) {
  return new Promise((res) => {
    const m = $('#modal');
    m.innerHTML = `<div class="sheet"><h3>${esc(title)}</h3>${text ? `<p>${esc(text)}</p>` : ''}
      <div class="btns"><button class="btn ${danger ? 'danger' : 'pri'}" id="m-ok">${esc(okLabel || 'אישור')}</button><button class="btn" id="m-no">${esc(cancelLabel || 'ביטול')}</button></div></div>`;
    m.classList.remove('hidden');
    m.onclick = (e) => { if (e.target === m) { closeModal(); res(null); } };
    $('#m-ok').onclick = () => { closeModal(); res(true); };
    $('#m-no').onclick = () => { closeModal(); res(false); };
  });
}
const hdr = (title, back, extra) => `<div class="top">${back ? `<button class="ib" onclick="${back}">${ICON.back}</button>` : ''}<h2>${esc(title)}</h2>${extra || ''}</div>`;
function stepper(fn, val, display, custom) {
  return `<div class="step ${custom ? 'custom' : ''}"><button onclick="(${fn})(1)">+</button><div class="v num">${display != null ? display : esc(val)}</div><button onclick="(${fn})(-1)">−</button></div>`;
}
const sw = (on, fn) => `<button class="sw ${on ? 'on' : ''}" onclick="${fn}"></button>`;

/* ================= HOME ================= */
function vHome() {
  const st = nState();
  let banner = '';
  if (S && (st.running || st.finished)) {
    banner = `<button class="banner full" style="width:100%;text-align:right" onclick="go('${st.finished ? 'finish' : 'run'}')">
      <span class="pulse"></span><div class="grow"><b>${st.finished ? 'אימון הסתיים' : 'אימון פעיל'}</b><div class="small mut">${esc(S.name)} · הקש לחזרה</div></div>${ICON.back.replace('M9 6l6 6-6 6', 'M15 6l-6 6 6 6')}</button>`;
  }
  const cards = DB.workouts.map((w) => {
    const dots = w.exercises.map((e) => `<i class="dot" style="background:${e.color}"></i>`).join('');
    return `<div class="card">
      <div class="row"><div class="grow"><div class="wname">${esc(w.name)}</div>
      <div class="small mut">${w.exercises.length} תרגילים · ${totalSets(w)} סטים · ~${Math.round(estimate(w) / 60)} דק׳</div></div></div>
      <div class="dots">${dots}</div>
      <div class="btns"><button class="btn pri" onclick="go('prep',{wid:'${w.id}'})">${ICON.play.replace('<svg', '<svg width="18" height="18"')} התחל</button>
      <button class="btn" onclick="go('edit',{wid:'${w.id}'})">עריכה</button></div></div>`;
  }).join('');
  const hist = DB.history.slice(0, 4).map(histItem).join('');
  return `<div class="page">
    <div class="top"><h1>אימונים</h1><button class="ib" onclick="go('settings')">${ICON.gear}</button></div>
    ${banner}${cards}
    ${false ? `<button class="card tap" style="width:100%;text-align:right;display:flex;gap:10px;align-items:center" onclick="go('settings')"><div class="grow"><b>הגדר גיבוי אוטומטי ל-GitHub</b><div class="small mut">כדי שהתבניות, המשקלים וההיסטוריה יישמרו גם אם הטלפון יתאפס</div></div><span class="mut">${ICON.gear.replace('<svg', '<svg width="22" height="22"')}</span></button>` : ''}
    <button class="btn ghost full" onclick="addWorkout()">+ אימון חדש</button>
    <div class="sec">היסטוריה</div>
    <div class="card list" style="padding:4px 14px">${hist || '<div class="empty">עוד לא נשמרו אימונים</div>'}</div>
    ${DB.history.length > 4 ? `<button class="btn ghost full" onclick="go('history')">כל ההיסטוריה (${DB.history.length})</button>` : ''}
  </div>`;
}
function histItem(h) {
  const sets = h.exercises.reduce((a, e) => a + e.rows.filter((r) => !r.warm && !r.skip).length, 0);
  return `<button class="item" style="width:100%;text-align:right" onclick="go('report',{hid:'${h.id}'})">
    <div class="grow"><div class="t">${esc(h.name)}</div><div class="s">${dateStr(h.start)} · ${human((h.end - h.start) / 1000)} · ${sets} סטים</div></div>
    <span class="dim">${ICON.back.replace('<svg', '<svg width="18" height="18"').replace('M9 6l6 6-6 6', 'M15 6l-6 6 6 6')}</span></button>`;
}
function vHistory() {
  return `<div class="page">${hdr('היסטוריה', "go('home')")}
    <div class="card list" style="padding:4px 14px">${DB.history.map(histItem).join('') || '<div class="empty">ריק</div>'}</div></div>`;
}
function addWorkout() {
  const w = { id: uid(), name: 'אימון ' + String.fromCharCode(65 + DB.workouts.length), exercises: [] };
  DB.workouts.push(w); save(); go('edit', { wid: w.id });
}

/* ================= EDIT WORKOUT ================= */
function vEdit() {
  const w = W(view.wid);
  if (!w) return vHome();
  const items = w.exercises.map((e, i) => `<div class="item">
      <i class="dot" style="background:${e.color}"></i>
      <button class="grow" style="text-align:right;min-width:0" onclick="go('exercise',{wid:'${w.id}',eid:'${e.id}'})">
        <div class="t">${esc(e.name)}</div>
        <div class="s"><span class="num">${e.sets} × ${esc(e.reps)}</span> · עבודה ${mmss(workFor(e))}${e.long ? ' (ארוך)' : ''} · הפסקה ${mmss(e.rest)}${prepFor(e) ? ' · התכוננות ' + mmss(prepFor(e)) : ''}${e.warmup.on ? ' · חימום' : ''}</div>
      </button>
      <button class="mini" onclick="moveEx(${i},-1)">${ICON.up}</button>
      <button class="mini" onclick="moveEx(${i},1)">${ICON.down}</button>
    </div>`).join('');
  return `<div class="page">
    ${hdr('עריכת אימון', "go('home')")}
    <div class="field"><label>שם האימון</label><input class="inp" value="${esc(w.name)}" oninput="W('${w.id}').name=this.value;save()"></div>
    <div class="sec">תרגילים</div>
    <div class="card list" style="padding:4px 14px">${items || '<div class="empty">אין תרגילים</div>'}</div>
    <button class="btn full" onclick="addEx()">+ הוסף תרגיל</button>
    <div class="sec">החלה מהירה על כל התרגילים</div>
    <div class="card">
      <div class="set-line"><div class="lab">זמן עבודה</div>${stepper('bulkWork', null, mmss(bulk().work))}</div>
      <div class="set-line"><div class="lab">הפסקה בין סטים</div>${stepper('bulkRest', null, mmss(bulk().rest))}</div>
      <div class="set-line"><div class="lab">הפסקה בין תרגילים</div>${stepper('bulkTrans', null, mmss(bulk().trans))}</div>
      <div class="set-line"><div class="lab">להתכונן לסט<small>0 = כבוי</small></div>${stepper('bulkPrep', null, bulk().prep ? mmss(bulk().prep) : 'כבוי')}</div>
      <div class="set-line"><div class="lab">זמן חימום<small>0 = עצירה ידנית</small></div>${stepper('bulkWarmWork', null, bulk().warmWork ? mmss(bulk().warmWork) : 'ידני')}</div>
      <div class="set-line"><div class="lab">הפסקה<small>אחרי החימום</small></div>${stepper('bulkWarmRest', null, mmss(bulk().warmRest))}</div>
      <button class="btn full sm" style="margin-top:12px" onclick="applyBulk()">החל על כל התרגילים</button>
    </div>
    <button class="btn danger full" style="margin-top:20px" onclick="delWorkout()">מחק אימון</button>
  </div>`;
}
/* quick-apply values are remembered (and backed up) as your last choice */
function bulk() {
  const b = DB.settings.bulk || (DB.settings.bulk = {});
  if (b.work == null) b.work = 45; if (b.rest == null) b.rest = 90; if (b.trans == null) b.trans = 120; if (b.prep == null) b.prep = 10;
  const L = DB.settings.lastWarm || {};
  if (b.warmWork == null) b.warmWork = L.work != null ? L.work : 45; if (b.warmRest == null) b.warmRest = L.rest != null ? L.rest : 60;
  return b;
}
function bulkWork(d) { bulk().work = Math.max(0, bulk().work + d * 5); save(); render(); }
function bulkRest(d) { bulk().rest = Math.max(0, bulk().rest + d * 15); save(); render(); }
function bulkPrep(d) { bulk().prep = Math.max(0, bulk().prep + d * 5); save(); render(); }
function bulkTrans(d) { bulk().trans = Math.max(0, bulk().trans + d * 15); save(); render(); }
function bulkWarmWork(d) { bulk().warmWork = Math.max(0, bulk().warmWork + d * 5); save(); render(); }
function bulkWarmRest(d) { bulk().warmRest = Math.max(0, bulk().warmRest + d * 15); save(); render(); }
async function applyBulk() {
  if (!(await confirmBox('להחיל על כל התרגילים?', 'ההגדרות האישיות של הפסקות לכל סט יימחקו.', 'החל'))) return;
  const b = bulk();
  // warm-up times go to every exercise (whether its warm-up is on or off), and become the default for new warm-ups
  W(view.wid).exercises.forEach((e) => { e.work = b.work; e.rest = b.rest; e.transition = b.trans; e.prep = b.prep; e.restPerSet = []; e.warmup.work = b.warmWork; e.warmup.rest = b.warmRest; e.warmup.touched = true; });
  DB.settings.lastWarm = Object.assign({ reps: '10' }, DB.settings.lastWarm, { work: b.warmWork, rest: b.warmRest });
  save(); render(); toast('עודכן');
}
function moveEx(i, d) {
  const ex = W(view.wid).exercises; const j = i + d;
  if (j < 0 || j >= ex.length) return;
  [ex[i], ex[j]] = [ex[j], ex[i]]; save(); render();
}
function addEx() {
  const e = mkEx('תרגיל חדש', '8-10', 3, COLORS[6]);
  W(view.wid).exercises.push(e); save(); go('exercise', { wid: view.wid, eid: e.id });
}
async function delWorkout() {
  if (!(await confirmBox('למחוק את האימון?', 'אי אפשר לבטל.', 'מחק', true))) return;
  DB.workouts = DB.workouts.filter((w) => w.id !== view.wid); save(); go('home');
}

/* ================= EXERCISE EDITOR ================= */
const curEx = () => W(view.wid).exercises.find((e) => e.id === view.eid);
function vExercise() {
  const e = curEx();
  if (!e) return vEdit();
  const sw_ = COLORS.map((c) => `<button class="swatch ${c === e.color ? 'sel' : ''}" style="background:${c}" onclick="exSet('color','${c}')"></button>`).join('');
  let perSet = '';
  for (let s = 0; s < e.sets - 1; s++) {
    const custom = e.restPerSet[s] != null;
    perSet += `<div class="set-line"><div class="lab">הפסקה ${ordF(s + 1)}<small>אחרי סט ${ordM(s + 1)}</small></div>${stepper(`(d)=>exRestSet(${s},d)`, null, mmss(restFor(e, s)), custom)}</div>`;
  }
  return `<div class="page">
    ${hdr('עריכת תרגיל', `go('edit',{wid:'${view.wid}'})`)}
    <div class="field"><label>שם התרגיל</label><input class="inp" value="${esc(e.name)}" oninput="exSet('name',this.value,true)"></div>
    <div class="field"><label>צבע</label><div class="swatches">${sw_}</div></div>
    <div class="card">
      <div class="set-line"><div class="lab">סטים</div>${stepper('exSets', e.sets)}</div>
      <div class="set-line"><div class="lab">טווח חזרות</div><div class="step"><input class="v num" value="${esc(e.reps)}" oninput="exSet('reps',this.value,true)"></div></div>
      <div class="set-line"><div class="lab">זמן עבודה לסט<small>0 = עצירה ידנית</small></div>${stepper('exWork', null, e.work ? mmss(e.work) : 'ידני')}</div>
      <div class="set-line"><div class="lab">תרגיל ארוך<small>מוסיף זמן לטיימר העבודה של התרגיל הזה</small></div>${sw(!!e.long, "exSet('long',!curEx().long)")}</div>
      ${e.long ? `<div class="set-line"><div class="lab">זמן להוסיף<small>סה״כ ${e.work ? mmss(workFor(e)) : 'ידני'}</small></div>${stepper('exLongAdd', null, '+' + mmss(e.longAdd != null ? e.longAdd : 15))}</div>` : ''}
      <div class="set-line"><div class="lab">הפסקה בין סטים</div>${stepper('exRest', null, mmss(e.rest))}</div>
      <div class="set-line"><div class="lab">הפסקה אחרי התרגיל<small>מעבר לתרגיל הבא</small></div>${stepper('exTrans', null, mmss(e.transition))}</div>
      <div class="set-line"><div class="lab">להתכונן לסט<small>אחרי כל הפסקה · 0 = כבוי</small></div>${stepper('exPrep', null, prepFor(e) ? mmss(prepFor(e)) : 'כבוי')}</div>
    </div>
    ${e.sets > 1 ? `<div class="sec">הפסקה מותאמת לכל סט</div><div class="card">${perSet}
      ${e.restPerSet.some((x) => x != null) ? `<button class="btn ghost full sm" onclick="exSet('restPerSet',[])">אפס להפסקה הרגילה</button>` : ''}</div>` : ''}
    <div class="sec">חימום</div>
    <div class="card">
      <div class="set-line"><div class="lab">הוסף חימום</div>${sw(e.warmup.on, "exWarm('on',!curEx().warmup.on)")}</div>
      ${e.warmup.on ? `
      <div class="set-line"><div class="lab">חזרות חימום</div><div class="step"><input class="v num" value="${esc(e.warmup.reps)}" oninput="exWarm('reps',this.value,true)"></div></div>
      <div class="set-line"><div class="lab">זמן עבודה</div>${stepper('(d)=>exWarm(\'work\',Math.max(0,curEx().warmup.work+d*5))', null, e.warmup.work ? mmss(e.warmup.work) : 'ידני')}</div>
      <div class="set-line"><div class="lab">הפסקה</div>${stepper('(d)=>exWarm(\'rest\',Math.max(0,curEx().warmup.rest+d*15))', null, mmss(e.warmup.rest))}</div>` : ''}
    </div>
    <button class="btn danger full" style="margin-top:20px" onclick="delEx()">מחק תרגיל</button>
  </div>`;
}
function exSet(k, v, quiet) { curEx()[k] = v; save(); if (!quiet) render(); }
/* warm-up: remember the last values you set, and use them when adding a warm-up to another exercise */
function exWarm(k, v, quiet) {
  const w = curEx().warmup;
  if (k === 'on' && v && !w.touched && DB.settings.lastWarm) {
    const L = DB.settings.lastWarm;
    w.reps = L.reps; w.work = L.work; w.rest = L.rest;
  }
  w[k] = v;
  if (k !== 'on') { w.touched = true; DB.settings.lastWarm = { reps: w.reps, work: w.work, rest: w.rest }; }
  else if (v && !DB.settings.lastWarm) DB.settings.lastWarm = { reps: w.reps, work: w.work, rest: w.rest };
  save(); if (!quiet) render();
}
function exSets(d) { const e = curEx(); e.sets = Math.min(10, Math.max(1, e.sets + d)); e.restPerSet = e.restPerSet.slice(0, e.sets - 1); save(); render(); }
function exWork(d) { const e = curEx(); e.work = Math.max(0, e.work + d * 5); save(); render(); }
function exRest(d) { const e = curEx(); e.rest = Math.max(0, e.rest + d * 15); save(); render(); }
function exLongAdd(d) { const e = curEx(); e.longAdd = Math.max(5, (e.longAdd != null ? e.longAdd : 15) + d * 5); save(); render(); }
function exPrep(d) { const e = curEx(); e.prep = Math.max(0, prepFor(e) + d * 5); save(); render(); }
function exTrans(d) { const e = curEx(); e.transition = Math.max(0, e.transition + d * 15); save(); render(); }
function exRestSet(s, d) {
  const e = curEx(); const v = Math.max(0, restFor(e, s) + d * 15);
  while (e.restPerSet.length < s) e.restPerSet.push(null);
  e.restPerSet[s] = v === e.rest ? null : v; save(); render();
}
async function delEx() {
  if (!(await confirmBox('למחוק את התרגיל?', '', 'מחק', true))) return;
  const w = W(view.wid); w.exercises = w.exercises.filter((e) => e.id !== view.eid); save(); go('edit', { wid: w.id });
}

/* ================= PREP (weights) ================= */
function vPrep() {
  const w = W(view.wid);
  if (!view.kg) {
    view.kg = w.exercises.map((e) => ({ warm: e.warmKg ?? '', sets: Array.from({ length: e.sets }, (_, s) => e.weights[s] ?? e.weights[e.weights.length - 1] ?? '') }));
  }
  const cards = w.exercises.map((e, i) => {
    const k = view.kg[i];
    const cells = k.sets.map((v, s) => `<div class="kg"><span>סט ${s + 1}</span><input inputmode="decimal" value="${esc(v)}" placeholder="—" oninput="prepKg(${i},${s},this.value)" id="kg-${i}-${s}"></div>`).join('');
    const warm = e.warmup.on ? `<div class="kg w"><span>חימום</span><input inputmode="decimal" value="${esc(k.warm)}" placeholder="—" oninput="view.kg[${i}].warm=this.value;persistPrep()"></div>` : '';
    return `<div class="card"><div class="row"><i class="dot" style="background:${e.color}"></i><div class="grow" style="font-weight:650">${esc(e.name)}</div>
      <span class="chip num">${e.sets} × ${esc(e.reps)}</span></div><div class="kg-grid">${warm}${cells}</div></div>`;
  }).join('');
  return `<div class="page">
    ${hdr('משקלים · ' + w.name, "go('home')")}
    <p class="mut small" style="margin:-6px 4px 10px">בק״ג. שינוי בסט 1 מעדכן גם סטים זהים אחריו. נשמר אוטומטית לפעם הבאה.</p>
    <button class="btn full sm" style="margin-bottom:14px" onclick="importShot()">📷 ייבוא משקלים מצילום מסך</button>
    ${w.exercises.length ? cards : '<div class="empty">אין תרגילים באימון</div>'}
  </div>
  <div class="bottom"><button class="btn pri full" onclick="startWorkout()" ${w.exercises.length ? '' : 'disabled'}>${ICON.play.replace('<svg', '<svg width="18" height="18"')} התחל אימון</button></div>`;
}
function prepKg(i, s, val) {
  const k = view.kg[i];
  const old = k.sets[s];
  k.sets[s] = val;
  if (s === 0) for (let j = 1; j < k.sets.length; j++) if (String(k.sets[j]) === String(old)) { k.sets[j] = val; const el = $('#kg-' + i + '-' + j); if (el) el.value = val; }
  persistPrep();
}
function persistPrep() {
  const w = W(view.wid); if (!w || !view.kg) return;
  w.exercises.forEach((e, i) => { const k = view.kg[i]; if (!k) return; e.weights = k.sets.map(num); e.warmKg = num(k.warm); });
  save();
}
const num = (v) => { if (v === '' || v == null) return null; const n = parseFloat(String(v).replace(',', '.')); return isNaN(n) ? null : n; };

/* "start workout" first asks where in the workout to begin */
function startWorkout() {
  const w = W(view.wid);
  const plan = buildPlan(w);
  let rows = '', lastEx = -1;
  plan.forEach((p, k) => {
    if (p.kind === 'rest') return;
    const e = w.exercises[p.ex];
    if (p.ex !== lastEx) {
      rows += `<div class="sec" style="margin:14px 4px 6px;display:flex;align-items:center;gap:8px"><i class="dot" style="background:${e.color}"></i>${esc(e.name)}</div>`;
      lastEx = p.ex;
    }
    rows += `<button class="item" style="width:100%;text-align:right" onclick="closeModal();doStart(${k})"><div class="grow t">${esc(p.label)}</div><span class="mut small">התחל מכאן ▸</span></button>`;
  });
  const md = $('#modal');
  md.innerHTML = `<div class="sheet"><h3>מאיפה להתחיל?</h3>
    <button class="btn pri full" style="margin:6px 0 4px" onclick="closeModal();doStart(0)">${ICON.play.replace('<svg', '<svg width="18" height="18"')} מההתחלה</button>
    <div class="list" style="max-height:55vh;overflow:auto">${rows}</div>
    <button class="btn full" style="margin-top:10px" onclick="closeModal()">ביטול</button></div>`;
  md.classList.remove('hidden');
  md.onclick = (ev) => { if (ev.target === md) closeModal(); };
}
function doStart(startIdx) {
  const w = W(view.wid);
  const kg = view.kg.map((k) => ({ warm: num(k.warm), sets: k.sets.map(num) }));
  w.exercises.forEach((e, i) => { e.weights = kg[i].sets.slice(); e.warmKg = kg[i].warm; });
  save();
  const plan = buildPlan(w);
  S = { wid: w.id, name: w.name, ex: clone(w.exercises), plan, kg, logs: {}, start: Date.now(), startIdx: startIdx || 0 };
  saveSession();
  const nplan = JSON.stringify(plan.map((p) => ({ title: p.title, label: p.label, dur: p.dur, kind: p.kind, prep: !!p.prep, set: p.set, kg: p.kind === 'rest' ? null : plannedKg(p), reps: p.kind === 'rest' ? null : String(targetReps(p)) })));
  if (N.startAt) N.startAt(nplan, startIdx || 0); else N.start(nplan);
  N.keepScreenOn(true);
  setTimeout(() => go('run'), 120);
}

/* ==== OCR -> weights parser (BEGIN) ==== */
function ocrParse(o) {
  const W = o.w || 1;
  const els = (o.els || []).map((e) => ({
    t: String(e.t).trim().replace(/,/g, '.').replace(/[–—]/g, '-').replace(/×/g, 'x'),
    cx: (e.l + e.r) / 2, cy: (e.t0 + e.b) / 2, h: Math.max(1, e.b - e.t0), r: e.r,
  })).filter((e) => e.t);
  // spreadsheet row numbers on the far left edge
  const isRowNo = (e) => e.r < W * 0.08 && /^\d{1,3}$/.test(e.t);
  const toks = els.filter((e) => !isRowNo(e));
  // group into rows
  toks.sort((a, b) => a.cy - b.cy);
  const hs = toks.map((e) => e.h).sort((a, b) => a - b);
  const mh = hs.length ? hs[Math.floor(hs.length / 2)] : 20;
  const rows = [];
  for (const e of toks) {
    const row = rows[rows.length - 1];
    if (row && Math.abs(e.cy - row.cy) < mh * 0.6) { row.items.push(e); row.cy = (row.cy * (row.items.length - 1) + e.cy) / row.items.length; }
    else rows.push({ cy: e.cy, items: [e] });
  }
  const RANGE = /^(\d{1,2})-(\d{1,2})$/;
  const NUM = /^\d{1,3}(\.\d{1,2})?$/;
  const blocks = [];
  let cur = null;
  for (const row of rows) {
    const items = row.items.slice().sort((a, b) => b.cx - a.cx); // right-to-left (Hebrew layout)
    const rng = items.find((e) => RANGE.test(e.t));
    const nums = items.filter((e) => e !== rng && NUM.test(e.t) && !e.t.includes(':')).map((e) => ({ v: parseFloat(e.t), cx: e.cx, int: /^\d+$/.test(e.t) }));
    const hasTime = items.some((e) => /^\d{1,2}:\d{2}$/.test(e.t));
    // weights-screen chip: "3x 6-8", "3x6-8", "3x15", "3 x 6-8"
    let chip = null;
    const merged = items.find((e) => /^(\d{1,2})[xX*](\d{1,2}(-\d{1,2})?)$/.test(e.t));
    if (merged) { const m = merged.t.match(/^(\d{1,2})[xX*](.+)$/); chip = { sets: +m[1], range: m[2] }; }
    else {
      const xs = items.find((e) => /^(\d{1,2})?[xX*]$/.test(e.t));
      if (xs) {
        const before = /^\d/.test(xs.t) ? +xs.t.replace(/[xX*]/, '') : (() => { const n = items.find((e) => /^\d{1,2}$/.test(e.t) && e.cx < xs.cx && xs.cx - e.cx < W * 0.08); return n ? +n.t : null; })();
        const after = items.find((e) => e !== xs && e.cx > xs.cx && e.cx - xs.cx < W * 0.15 && /^\d{1,2}(-\d{1,2})?$/.test(e.t));
        if (before && after) chip = { sets: before, range: after.t };
      }
    }
    if (chip) { cur = { range: RANGE.test(chip.range) ? chip.range : null, reps: chip.range, chipSets: chip.sets, raw: [], rowNums: [], sets: [] }; blocks.push(cur); continue; }
    if (cur && cur.chipSets) { cur.raw.push(items); continue; } // rows under a chip belong to that exercise
    if (rng) { cur = { range: rng.t, rngX: rng.cx, rowNums: nums.filter((n) => n.cx < rng.cx), sets: [] }; blocks.push(cur); continue; }
    if (hasTime) { if (cur && nums.length >= 1) cur.sets.push(nums); continue; }
    // a row with words but no times = an exercise header without a rep range (e.g. "15")
    const words = items.filter((e) => !NUM.test(e.t) && /[^\d\s.:\-]{2,}/.test(e.t));
    if (words.length) { cur = { range: null, rowNums: [], sets: [] }; blocks.push(cur); }
  }
  for (const b of blocks) {
    b.weights = []; b.warm = null;
    if (b.chipSets) {
      // weights screen: the row with the biggest numbers holds the weights (labels like "סט 3" are small)
      let best = null, bestH = 0;
      for (const items of b.raw) {
        const ns = items.filter((e) => NUM.test(e.t));
        if (!ns.length) continue;
        const hh = ns.map((e) => e.h).sort((a, c) => a - c)[Math.floor(ns.length / 2)];
        if (hh > bestH * 1.15 || (Math.abs(hh - bestH) <= bestH * 0.15 && ns.length > best.length)) { best = ns; bestH = hh; }
      }
      if (best) {
        const vals = best.slice().sort((a, c) => c.cx - a.cx).map((e) => parseFloat(e.t)); // right-to-left
        if (vals.length >= b.chipSets + 1) { b.warm = vals[0]; b.weights = vals.slice(1, b.chipSets + 1); }
        else b.weights = vals.slice(0, b.chipSets);
      }
      continue;
    }
    if (b.sets.length) {
      // report style: find the kg column from complete rows (set, kg, reps, rir)
      const full = b.sets.filter((r) => r.length >= 4);
      const all = blocks.flatMap((x) => x.sets.filter((r) => r.length >= 4));
      const src = full.length ? full : all;
      const xs = src.map((r) => r[1].cx).sort((a, c) => a - c);
      const kgX = xs.length ? xs[Math.floor(xs.length / 2)] : null;
      const setXs = src.map((r) => r[0].cx).sort((a, c) => a - c);
      const setX = setXs.length ? setXs[Math.floor(setXs.length / 2)] : null;
      for (const r of b.sets) {
        let kg = null;
        if (kgX != null) { const c = r.find((n) => Math.abs(n.cx - kgX) < W * 0.06); if (c) kg = c.v; }
        else if (r.length >= 2) kg = r[1].v;
        const isSet = setX != null ? r.some((n) => n.int && n.v >= 1 && n.v <= 10 && Math.abs(n.cx - setX) < W * 0.05) : (r[0].int && r[0].v <= 10);
        if (isSet) b.weights.push(kg); else b.warm = kg;
      }
    } else if (b.rowNums.length) {
      // sheet style: [sets, w1, w2, ...] right-to-left after the rep range
      let n = b.rowNums.slice();
      if (n[0].int && n[0].v >= 1 && n[0].v <= 10) n = n.slice(1);
      b.weights = n.map((x) => x.v).filter((v) => v > 0 && v <= 500);
    }
  }
  return blocks.map((b) => ({ range: b.range || b.reps || null, weights: b.weights, warm: b.warm }));
}
function normRange(r) { return String(r || '').replace(/\s/g, '').replace(/[–—]/g, '-'); }
/* align screenshot blocks to the workout's exercises in order; same rep range scores highest */
function ocrMatch(blocks, exercises) {
  blocks = blocks.filter((b) => b.weights.some((w) => w != null) || b.warm != null);
  const n = exercises.length, m = blocks.length;
  const sc = (e, b) => (b.range == null ? 1 : normRange(b.range) === normRange(e.reps) ? 3 : 0.4);
  const dp = Array.from({ length: n + 1 }, () => new Array(m + 1).fill(0));
  for (let i = n - 1; i >= 0; i--) for (let j = m - 1; j >= 0; j--)
    dp[i][j] = Math.max(dp[i + 1][j], dp[i][j + 1], sc(exercises[i], blocks[j]) + dp[i + 1][j + 1]);
  const out = new Array(n).fill(null);
  let i = 0, j = 0;
  while (i < n && j < m) {
    const pair = sc(exercises[i], blocks[j]) + dp[i + 1][j + 1];
    if (pair >= dp[i + 1][j] && pair >= dp[i][j + 1] && pair > dp[i + 1][j + 1]) {
      out[i] = Object.assign({ exact: blocks[j].range != null && normRange(blocks[j].range) === normRange(exercises[i].reps) }, blocks[j]); i++; j++;
    } else if (dp[i + 1][j] >= dp[i][j + 1]) i++; else j++;
  }
  return out;
}
/* ==== OCR -> weights parser (END) ==== */

/* screenshot import on the weights screen */
function importShot() {
  if (!N.pickScreenshot) return toast('לא נתמך');
  N.pickScreenshot();
}
window.onOcr = function (jsonStr, cancelled) {
  if (cancelled) return;
  let o = null; try { o = typeof jsonStr === 'string' ? JSON.parse(jsonStr) : jsonStr; } catch (e) {}
  if (!o || !o.els) return toast('לא הצלחתי לקרוא את התמונה');
  const w = W(view.wid); if (!w || view.name !== 'prep') return;
  const match = ocrMatch(ocrParse(o), w.exercises);
  if (!match.some((m) => m)) return toast('לא זוהו משקלים בתמונה');
  view.ocr = match.map((m, i) => (m ? { on: true, weights: m.weights.slice(), warm: m.warm, exact: m.exact } : null));
  ocrSheet();
};
function ocrSheet() {
  const w = W(view.wid);
  const rows = w.exercises.map((e, i) => {
    const m = view.ocr[i];
    if (!m) return `<div class="item"><span class="radio"></span><div class="grow"><div class="t">${esc(e.name)}</div><div class="s">לא זוהה</div></div></div>`;
    const ws = m.weights.map((x) => kgStr(x)).join(' · ');
    return `<button class="item" style="width:100%;text-align:right" onclick="view.ocr[${i}].on=!view.ocr[${i}].on;ocrSheet()">
      <span class="radio ${m.on ? 'on' : ''}"></span><div class="grow"><div class="t">${esc(e.name)}</div>
      <div class="s">${m.warm != null && e.warmup.on ? 'חימום ' + kgStr(m.warm) + ' · ' : ''}${ws || '—'} ק״ג${m.exact ? '' : ' · בדוק'}</div></div></button>`;
  }).join('');
  const md = $('#modal');
  md.innerHTML = `<div class="sheet"><h3>משקלים מהצילום</h3><p class="small">בחר אילו להחיל. אפשר לתקן ידנית אחרי זה.</p>
    <div class="list" style="max-height:55vh;overflow:auto">${rows}</div>
    <div class="btns"><button class="btn pri" onclick="applyOcr()">החל</button><button class="btn" onclick="closeModal()">ביטול</button></div></div>`;
  md.classList.remove('hidden');
  md.onclick = (ev) => { if (ev.target === md) closeModal(); };
}
function applyOcr() {
  const w = W(view.wid); let n = 0;
  w.exercises.forEach((e, i) => {
    const m = view.ocr[i]; if (!m || !m.on) return;
    const k = view.kg[i]; const got = m.weights.filter((x) => x != null);
    if (!got.length && m.warm == null) return;
    for (let s = 0; s < k.sets.length; s++) {
      const v = m.weights[s] != null ? m.weights[s] : got[got.length - 1];
      if (v != null) k.sets[s] = String(v);
    }
    if (m.warm != null && e.warmup.on) k.warm = String(m.warm);
    n++;
  });
  closeModal(); persistPrep(); render();
  toast(n ? `עודכנו ${n} תרגילים ✓` : 'לא עודכן כלום');
}

/* ================= RUN ================= */
let loopT = null, lastIdx = -2, lastPaused = null, lastRing = null;
function startLoop() { stopLoop(); lastIdx = -2; tickRun(); loopT = setInterval(tickRun, 250); }
function stopLoop() { if (loopT) clearInterval(loopT); loopT = null; }

function plannedKg(p) {
  if (!S) return null;
  const k = S.kg[p.ex]; if (!k) return null;
  return p.set < 0 ? k.warm : k.sets[p.set];
}
function targetReps(p) { const e = S.ex[p.ex]; return p.set < 0 ? e.warmup.reps : e.reps; }
function ensureLog(i) {
  const p = S.plan[i];
  if (!p || p.kind === 'rest') return null;
  if (!S.logs[i]) { S.logs[i] = { reps: null, rir: null, t: 0 }; saveSession(); }
  return S.logs[i];
}

/* our own copy of the timing records survives the native service being killed (battery saver) */
function jsRecsOk() { return !!(S && S.records && S.records.length === S.plan.length && S.records.some((r) => r && r[0])); }
function syncRecords(st) {
  if (!S || !st || !st.records || st.records.length !== S.plan.length || !st.records.some((r) => r && r[0])) return;
  if (st.records[0] && st.records[0][0] && st.records[0][0] < S.start - 3000) return; // an older workout
  const j = JSON.stringify(st.records);
  if (j !== S._recj) { S._recj = j; S.records = st.records; saveSession(); }
}
function stale(st) { const r = st.records; return !S || !r || !r.length || r.length !== S.plan.length || !r[0][0] || r[0][0] < S.start - 3000; }
function vRun() { return `<div class="run" id="run"></div>`; }

function tickRun() {
  if (!S) { go('home'); return; }
  const st = nState();
  if (!st.running) {
    if (stale(st)) {
      if (jsRecsOk()) { stopLoop(); go('finish'); return; } // service was killed: keep our own records
      if (Date.now() - S.start < 10000) return; stopLoop(); go('home'); return;
    }
    if (st.finished || (st.records && st.records.length)) { stopLoop(); S.records = st.records; saveSession(); go('finish'); }
    else { stopLoop(); go('home'); }
    return;
  }
  mergeNativeLogs(st);
  syncRecords(st);
  if (st.idx !== lastIdx || st.paused !== lastPaused || !!st.ringing !== lastRing) { lastIdx = st.idx; lastPaused = st.paused; lastRing = !!st.ringing; drawRun(st); }
  updRun(st);
}

function drawRun(st) {
  const p = S.plan[st.idx]; if (!p) return;
  const e = S.ex[p.ex];
  const isRest = p.kind === 'rest';
  const cls = isRest ? 'rest' : p.kind === 'warm' ? 'warm' : '';
  const prog = S.plan.map((q, i) => `<i class="${q.kind === 'rest' ? 'r' : 'w'} ${i < st.idx ? 'done' : ''} ${i === st.idx ? 'cur' : ''}"></i>`).join('');
  let body = '';
  if (isRest) {
    let prevI = st.idx - 1;
    while (prevI > 0 && S.plan[prevI] && S.plan[prevI].kind === 'rest') prevI--; // "get ready" phase: log the set before the rest
    let nextI = st.idx + 1;
    while (S.plan[nextI] && S.plan[nextI].kind === 'rest') nextI++; // skip the "get ready" phase to show the coming set
    const log = ensureLog(prevI);
    const np = S.plan[nextI];
    if (log) body += logCard(prevI, log, 'איך היה ' + S.plan[prevI].label + '?');
    if (np && np.kind !== 'rest') {
      const ne = S.ex[np.ex];
      const nkg = plannedKg(np);
      body += `<div class="card"><div class="ctitle">${np.ex !== p.ex ? '<span class="next-tag">תרגיל הבא</span>' : '<span class="next-tag">הסט הבא</span>'}</div>
        <div class="row"><i class="dot" style="background:${ne.color}"></i><div class="grow"><b>${esc(ne.name)}</b><div class="small mut">${esc(np.label)} · יעד <span class="num">${esc(targetReps(np))}</span> חזרות</div></div></div>
        <div class="set-line"><div class="lab">משקל לסט הבא<small>ק״ג</small></div>${stepper(`(d)=>nextKg(${nextI},d)`, null, `<span id="nkg">${kgStr(nkg)}</span>`)}</div></div>`;
    }
  }
  const tgt = !isRest ? `<div class="target">יעד <b class="num">${esc(targetReps(p))}</b> חזרות${plannedKg(p) != null ? ` · <b class="num">${kgStr(plannedKg(p))}</b> ק״ג` : ''}</div>` : '';
  const skipLbl = isRest ? 'דלג' : 'סיימתי';
  $('#run').innerHTML = `
    <div class="row"><button class="ib" onclick="go('home')">${ICON.back}</button><div class="grow"></div>
      <button class="btn ghost sm" onclick="endEarly()">סיום אימון</button></div>
    <div class="prog">${prog}</div>
    <div class="ex-name">${isRest && p.trans ? esc(p.next) : esc(e.name)}</div>
    <div class="ph-label ${cls}">${esc(p.label)}</div>
    <div class="ring ${cls} ${st.paused ? 'paused' : ''} ${st.ringing ? 'ringing' : ''} ${st.durMs > 0 ? 'drag' : ''}" id="ring" onpointerdown="ringDown(event)">
      ${st.durMs > 0 ? '<div class="knob" id="knob"></div>' : ''}
      <svg viewBox="0 0 100 100"><circle class="bg" cx="50" cy="50" r="45" fill="none" stroke-width="5"/>
      <circle class="fg" id="fg" cx="50" cy="50" r="45" fill="none" stroke-width="5" stroke-dasharray="282.74" stroke-dashoffset="0"/></svg>
      <div class="c"><div class="time num" id="tm">0:00</div><div class="sub" id="sub"></div></div>
    </div>
    <div class="pause-note ${st.paused ? '' : 'hidden'}" id="pn"></div>
    ${tgt}
    ${st.paused ? `<button class="btn pri full next-big" style="animation:none" onclick="togglePause()">${ICON.play.replace('<svg', '<svg width="22" height="22"')} חזור לאימון</button>`
    : st.ringing ? `<button class="btn pri full next-big" onclick="N.skip()">הבא ${ICON.skip.replace('<svg', '<svg width="22" height="22"')}</button>`
    : `<div class="ctrls"><button class="cbtn big" onclick="togglePause()">${ICON.pause}</button></div>
      ${st.durMs > 0 ? '' : `<button class="btn full" onclick="N.skip()" style="margin-bottom:16px">${ICON.check.replace('<svg', '<svg width="18" height="18"')} סיימתי</button>`}`}
    ${body}`;
}
function updRun(st) {
  const tm = $('#tm'); if (!tm) return;
  const fg = $('#fg'); const sub = $('#sub');
  const C = 282.74;
  if (RD && st.durMs > 0) st = Object.assign({}, st, { ringing: false, remainingMs: RD.rem });
  if (st.ringing) {
    tm.textContent = '-' + mmss(Math.max(1, Math.ceil(st.overMs / 1000)));
    fg.style.strokeDashoffset = '0';
    sub.textContent = 'הזמן נגמר · לחץ הבא';
    placeKnob(0);
  } else if (st.durMs > 0) {
    // the ring is measured against the planned time (or the time left, when you dragged past it)
    const rem = Math.max(0, st.remainingMs), D = RD ? Math.max(RD.scale, rem) : Math.max(planMs(st), rem), f = RD ? (RD.turns > 0 ? 1 : RD.f) : rem / D;
    tm.textContent = fmtCount(rem);
    fg.style.strokeDashoffset = String(C * (1 - (RD ? f : rem / D)));
    placeKnob(RD ? (RD.turns > 0 ? RD.f : RD.f) : rem / D);
    sub.textContent = RD && RD.turns > 0 ? 'סיבוב ' + (RD.turns + 1) : 'מתוך ' + mmss(D / 1000);
  } else {
    tm.textContent = fmtMs(st.elapsedMs);
    fg.style.strokeDashoffset = '0';
    sub.textContent = 'זמן חופשי';
  }
  const pn = $('#pn');
  if (st.paused) { pn.classList.remove('hidden'); pn.textContent = 'מושהה · ' + fmtMs(st.pausedForMs); }
  else pn.classList.add('hidden');
}
/* drag the ring's end around the circle to set the time left (also while paused). The finger's angle IS the time:
   the whole circle = the planned timer, and going round again adds more. Works with the finger off the ring too.
   While dragging, the countdown on screen is frozen at the dragged value, so the ring doesn't move under the finger. */
let RD = null;
const TAU = Math.PI * 2;
function planMs(st) { const p = S && S.plan && S.plan[st.idx]; return p && p.dur > 0 ? p.dur * 1000 : st.durMs; }
function ringFrac(e) {
  const b = $('#ring').getBoundingClientRect(), dx = e.clientX - (b.left + b.width / 2), dy = e.clientY - (b.top + b.height / 2);
  return { f: (((TAU - Math.atan2(dx, -dy)) % TAU) + TAU) % TAU / TAU, d: Math.hypot(dx, dy) / b.width }; // counter-clockwise from the top, like the ring
}
function ringDown(e) {
  const st = nState(); if (!st.running || !(st.durMs > 0)) return;
  const p = ringFrac(e); if (p.d < 0.22) return; // the time in the middle is not a handle
  e.preventDefault();
  try { e.target.setPointerCapture && e.target.setPointerCapture(e.pointerId); } catch (x) {}
  const scale = planMs(st), cur = st.ringing ? 0 : Math.max(0, st.remainingMs);
  RD = { f: p.f, turns: Math.floor(cur / scale), scale, rem: cur, sent: 0 };
  if (RD.turns > 0 && p.f * scale + RD.turns * scale > cur + scale / 2) RD.turns--;   // stay on the turn you are on
  $('#ring').classList.add('dragging');
  window.addEventListener('pointermove', ringMove); window.addEventListener('pointerup', ringUp); window.addEventListener('pointercancel', ringUp);
  ringMove(e);
}
function ringMove(e) {
  if (!RD) return;
  e.preventDefault && e.preventDefault();
  const p = ringFrac(e);
  if (RD.f > 0.75 && p.f < 0.25) RD.turns++;          // passed the top going round (more time)
  else if (RD.f < 0.25 && p.f > 0.75) RD.turns--;     // passed the top going back (less time)
  if (RD.turns < 0) { RD.turns = 0; RD.f = 0; RD.rem = 1000; }
  else { RD.f = p.f; RD.rem = Math.max(1000, Math.round(((RD.turns + p.f) * RD.scale) / 1000) * 1000); }
  updRun(nState());
  if (Date.now() - RD.sent > 200) { RD.sent = Date.now(); try { N.setRemaining(RD.rem); } catch (x) {} }
}
function ringUp() {
  if (!RD) return;
  try { N.setRemaining(RD.rem); } catch (x) {}
  RD = null; const r = $('#ring'); if (r) r.classList.remove('dragging');
  window.removeEventListener('pointermove', ringMove); window.removeEventListener('pointerup', ringUp); window.removeEventListener('pointercancel', ringUp);
  setTimeout(tickRun, 80);
}
function placeKnob(f) {
  const k = $('#knob'); if (!k) return;
  if (RD) $('#ring').classList.add('dragging');
  const a = Math.min(1, Math.max(0, f)) * TAU;
  k.style.left = (50 - 45 * Math.sin(a)) + '%'; k.style.top = (50 - 45 * Math.cos(a)) + '%';
}
function togglePause() { const st = nState(); if (st.paused) N.resume(); else N.pause(); setTimeout(tickRun, 60); }

function logCard(i, log, title) {
  const v = (x) => (x == null ? '' : x);
  return `<div class="card" id="log-${i}"><div class="ctitle">${esc(title)}</div>
    <div class="log-grid">
      <label class="lf"><span>חזרות שביצעתי</span><input id="lr-${i}" inputmode="numeric" placeholder="${esc(targetReps(S.plan[i]))}" value="${v(log.reps)}" oninput="setLog(${i},'reps',this.value)"></label>
      <label class="lf"><span>RIR</span><input id="li-${i}" inputmode="numeric" placeholder="0–5" value="${v(log.rir)}" oninput="setLog(${i},'rir',this.value)"></label>
    </div></div>`;
}
function setLog(i, k, raw) {
  const l = S.logs[i]; if (!l) return;
  const d = String(raw).replace(/[^0-9]/g, '');
  l[k] = d === '' ? null : (k === 'rir' ? Math.min(5, +d) : +d);
  l.t = Date.now();
  saveSession();
  try { if (N.setLog) N.setLog(+i, l.reps ?? -1, l.rir ?? -1); } catch (e) {}
  const row = $('#frow-' + i);
  if (row) { row.classList.toggle('miss', l.reps == null || l.rir == null); updMissing(); }
}
/* values typed into the notification during the rest */
function mergeNativeLogs(st) {
  if (!st.nlogs || !S) return;
  let changed = false;
  for (const k of Object.keys(st.nlogs)) {
    const e = st.nlogs[k], l = S.logs[k] || (S.logs[k] = { reps: null, rir: null, t: 0 });
    if ((e.t || 0) <= (l.nt || 0)) continue;
    l.reps = e.reps != null ? e.reps : null;
    l.rir = e.rir != null ? e.rir : null;
    if (e.kg != null) { const p = S.plan[k], kk = p && S.kg[p.ex]; if (kk) { if (p.set < 0) kk.warm = e.kg; else kk.sets[p.set] = e.kg; } }
    l.nt = e.t; changed = true;
    const ri = $('#lr-' + k), ii = $('#li-' + k);
    if (ri && document.activeElement !== ri) ri.value = l.reps ?? '';
    if (ii && document.activeElement !== ii) ii.value = l.rir ?? '';
  }
  if (changed) { saveSession(); lastIdx = -2; } // redraw so weights/fields show the popup's edits
}
function nextKg(i, d) {
  const p = S.plan[i]; const k = S.kg[p.ex];
  const cur = (p.set < 0 ? k.warm : k.sets[p.set]) || 0;
  const v = Math.max(0, Math.round((cur + d * 2.5) * 100) / 100);
  if (p.set < 0) k.warm = v; else k.sets[p.set] = v;
  saveSession(); $('#nkg').textContent = kgStr(v);
  try { if (N.setKg) N.setKg(i, v); } catch (e) {}
}
async function endEarly() {
  if (!(await confirmBox('לסיים את האימון עכשיו?', 'הדוח יכלול את מה שבוצע עד עכשיו.', 'סיים'))) return;
  const st = nState();
  syncRecords(st); if (!jsRecsOk()) S.records = st.records; S.stoppedAt = st.idx; S.endedAt = Date.now(); saveSession(); // phone clock at the "end workout" tap
  N.stop(); stopLoop(); go('finish');
}

/* ================= FINISH ================= */
function lastWorkIndex() {
  const upto = S.stoppedAt != null ? S.stoppedAt : S.plan.length - 1;
  for (let i = upto; i >= 0; i--) { const p = S.plan[i]; if (p.kind !== 'rest' && S.records && S.records[i] && S.records[i][0]) return i; }
  return -1;
}
/* sets that were actually done (from the chosen start point on) */
function doneSets() {
  const out = [];
  S.plan.forEach((p, i) => {
    if (p.kind === 'rest' || i < (S.startIdx || 0)) return;
    const r = S.records && S.records[i];
    const l = S.logs[i] || {};
    if ((r && r[0]) || l.reps != null || l.rir != null) out.push(i);
  });
  return out;
}
function missingSets() { return doneSets().filter((i) => { const l = S.logs[i] || {}; return l.reps == null || l.rir == null; }); }
function updMissing() {
  const n = missingSets().length, el = $('#missN');
  if (el) el.textContent = n ? `חסרים נתונים ב-${n} סטים (מסומנים)` : 'כל הסטים מלאים ✓';
  if (el) el.classList.toggle('ok', !n);
}
function vFinish() {
  if (!S) return vHome();
  N.keepScreenOn(false);
  const ended = !!S.endedAt;
  setTimeout(finishClock, 0);
  let rows = '', lastEx = -1;
  for (const i of doneSets()) {
    const p = S.plan[i], l = ensureLog(i) || {};
    if (p.ex !== lastEx) { rows += `<div class="fgroup"><i class="dot" style="background:${S.ex[p.ex].color}"></i>${esc(S.ex[p.ex].name)}</div>`; lastEx = p.ex; }
    const v = (x) => (x == null ? '' : x);
    rows += `<div class="frow ${l.reps == null || l.rir == null ? 'miss' : ''}" id="frow-${i}">
      <div class="flab">${p.set < 0 ? 'חימום' : 'סט ' + (p.set + 1)}</div>
      <input id="lr-${i}" inputmode="numeric" placeholder="${esc(targetReps(p))}" value="${v(l.reps)}" oninput="setLog(${i},'reps',this.value)">
      <input id="li-${i}" inputmode="numeric" placeholder="RIR" value="${v(l.rir)}" oninput="setLog(${i},'rir',this.value)">
    </div>`;
  }
  const n = missingSets().length;
  return `<div class="page">
    <div class="top"><h1>כל הכבוד 💪</h1></div>
    <p class="mut" style="margin:-8px 4px 6px">${ended ? 'האימון הסתיים. השלם חזרות ו-RIR שחסרים ותקבל דוח.' : 'כל הטיימרים הסתיימו. השלם את הנתונים ואשר סיום אימון.'}</p>
    <p class="mut small" style="margin:0 4px 12px">זמן אימון: <b class="num" id="fclock">${hms((S.endedAt || Date.now()) - S.start)}</b>${ended ? ' · נעצר' : ' · עדיין רץ עד אישור הסיום'}</p>
    <div class="fhead"><span></span><span>חזרות</span><span>RIR</span></div>
    <div class="card" style="padding:6px 12px 10px">${rows || '<div class="empty">לא בוצעו סטים</div>'}</div>
    <p class="small fmiss ${n ? '' : 'ok'}" id="missN">${n ? `חסרים נתונים ב-${n} סטים (מסומנים)` : 'כל הסטים מלאים ✓'}</p>
  </div>
  <div class="bottom"><button class="btn pri full" onclick="confirmEnd()">${ended ? 'הצג דוח אימון' : 'סיום אימון'}</button></div>`;
}
/* the workout clock keeps running on the finish screen until the end is confirmed */
let fclockT = null;
function finishClock() {
  clearInterval(fclockT);
  fclockT = setInterval(() => {
    const el = $('#fclock');
    if (!el || !S || view.name !== 'finish') { clearInterval(fclockT); return; }
    el.textContent = hms((S.endedAt || Date.now()) - S.start);
  }, 1000);
}
/* all timers finished = same as tapping "end workout": confirm, record the phone time, then the report */
async function confirmEnd() {
  if (!S) return;
  if (!S.endedAt) {
    if (!(await confirmBox('לסיים את האימון?', 'זמן האימון ייעצר עכשיו ויישמר בדוח.', 'סיים'))) return;
    S.endedAt = Date.now(); saveSession(); // the workout time stops here
    if (missingSets().length) { render(); focusMissing(); return; } // complete the missing data first
  }
  const miss = missingSets();
  if (miss.length) {
    const r = await confirmBox(`חסרים נתונים ב-${miss.length} סטים`, 'יש סטים בלי מספר חזרות או RIR. להשלים לפני הדוח?', 'השלם', false, 'הצג דוח בכל זאת');
    if (r === null) return;
    if (r) { focusMissing(); return; }
  }
  finalize();
}
function focusMissing() {
  const i = missingSets()[0]; if (i == null) return;
  const l = S.logs[i] || {}, el = $(l.reps == null ? '#lr-' + i : '#li-' + i);
  if (el) { el.scrollIntoView({ block: 'center' }); el.focus(); }
}
function finalize() {
  const rec = S.records || [];
  const now = Date.now();
  const durOf = (i) => { const r = rec[i]; if (!r || !r[0]) return null; const end = r[1] || now; return Math.max(0, end - r[0] - (r[2] || 0)); };
  const exercises = S.ex.map((e) => ({ name: e.name, color: e.color, reps: e.reps, rows: [] }));
  let paused = 0, first = null, last = null;
  S.plan.forEach((p, i) => {
    const r = rec[i];
    if (r && r[0]) { first = first ?? r[0]; last = Math.max(last || 0, r[1] || now); paused += r[2] || 0; }
    if (p.kind === 'rest') return;
    if (i < (S.startIdx || 0)) return; // before the chosen starting point
    const next = S.plan[i + 1];
    const log = S.logs[i] || {};
    const done = !!(r && r[0]) || log.reps != null || log.rir != null;
    exercises[p.ex].rows.push({
      set: p.set < 0 ? 'ח' : String(p.set + 1), warm: p.kind === 'warm', skip: !done,
      kg: done ? plannedKg(p) : null, reps: done ? log.reps ?? null : null, rir: done ? log.rir ?? null : null,
      dur: durOf(i), rest: next && next.kind === 'rest' ? durOf(i + 1) : null,
    });
  });
  // total time = phone clock from the "start workout" tap to the "end workout" tap
  const h = { id: uid(), wid: S.wid, name: S.name, start: S.start || first, end: S.endedAt || now, paused, exercises };
  DB.history.unshift(h);
  // remember what was actually lifted for next time
  const w = W(S.wid);
  if (w) w.exercises.forEach((e, ei) => {
    const ex = exercises[ei]; if (!ex || ex.name !== e.name) return;
    const sets = ex.rows.filter((r) => !r.warm);
    sets.forEach((r, s) => { if (r.kg != null) e.weights[s] = r.kg; });
    const wr = ex.rows.find((r) => r.warm); if (wr && wr.kg != null) e.warmKg = wr.kg;
  });
  save();
  S = null; saveSession(); N.stop();
  go('report', { hid: h.id });
}

/* ================= REPORT ================= */
function vReport() {
  const h = DB.history.find((x) => x.id === view.hid);
  if (!h) return vHome();
  let vol = 0, sets = 0, work = 0, rest = 0;
  h.exercises.forEach((e) => e.rows.forEach((r) => {
    if (r.skip) return;
    if (!r.warm) { sets++; if (r.kg != null && r.reps != null) vol += r.kg * r.reps; }
    work += r.dur || 0; rest += r.rest || 0;
  }));
  const rows = h.exercises.filter((e) => e.rows.length).map((e) => `<tr class="g"><td colspan="6"><span class="dot" style="display:inline-block;background:${e.color};margin-inline-end:8px"></span>${esc(e.name)} <small class="num">${esc(e.reps)}</small></td></tr>` +
    e.rows.map((r) => `<tr class="${r.warm ? 'warm' : ''} ${r.skip ? 'skip' : ''}"><td>${r.warm ? 'חימום' : r.set}</td><td>${kgStr(r.kg)}</td><td>${r.reps ?? '—'}</td><td>${r.rir == null ? '—' : r.rir === 5 ? '5+' : r.rir}</td><td>${fmtMs(r.dur)}</td><td>${r.rest == null ? '—' : fmtMs(r.rest)}</td></tr>`).join('')).join('');
  return `<div class="page">
    ${hdr(h.name, "go('home')", `<button class="ib" onclick="shareReport('${h.id}')">${ICON.share}</button>`)}
    <p class="mut" style="margin:-8px 4px 14px">${fullDate(h.start)}</p>
    <div class="sum">
      <div class="hero"><span>זמן האימון הכולל</span><b class="num">${hms(h.end - h.start)}</b>
        <span>${h.paused > 1000 ? `כולל ${hms(h.paused)} השהיות · בלי השהיות ${hms(h.end - h.start - h.paused)}` : 'בלי השהיות'}</span></div>
      <div><b class="num">${sets}</b><span>סטים</span></div>
      <div><b class="num">${Math.round(vol).toLocaleString('he-IL')}</b><span>נפח (ק״ג × חזרות)</span></div>
      <div class="wide"><b class="num">${hms(work)}</b><span>זמן בסטים · מנוחה ${hms(rest)}</span></div>
    </div>
    <div class="card" style="padding:6px 10px 10px">
      <table class="rep"><colgroup><col class="c1"><col class="c2"><col class="c3"><col class="c4"><col class="c5"><col class="c6"></colgroup>
      <thead><tr><th>סט</th><th>ק״ג</th><th>חזרות</th><th>RIR</th><th>זמן סט</th><th>מנוחה</th></tr></thead>
      <tbody>${rows}</tbody></table>
    </div>
    <button class="btn danger full" onclick="delHist('${h.id}')">מחק מההיסטוריה</button>
  </div>`;
}
function shareReport(id) {
  const h = DB.history.find((x) => x.id === id);
  let t = `${h.name} · ${fullDate(h.start)}\nזמן אימון כולל: ${hms(h.end - h.start)}${h.paused > 1000 ? ` (כולל ${hms(h.paused)} השהיות)` : ''}\n`;
  h.exercises.forEach((e) => {
    if (!e.rows.length) return;
    t += `\n${e.name} (${e.reps})\n`;
    e.rows.forEach((r) => {
      if (r.skip) { t += `  ${r.set}: דולג\n`; return; }
      t += `  ${r.warm || r.set === 'ח' ? 'חימום' : 'סט ' + r.set}: ${kgStr(r.kg)} ק״ג × ${r.reps ?? '—'}${r.rir != null ? ' · RIR ' + (r.rir === 5 ? '5+' : r.rir) : ''} · ${fmtMs(r.dur)}${r.rest != null ? ' · מנוחה ' + fmtMs(r.rest) : ''}\n`;
    });
  });
  N.share(t);
}
async function delHist(id) {
  if (!(await confirmBox('למחוק את הדוח?', '', 'מחק', true))) return;
  DB.history = DB.history.filter((x) => x.id !== id); save(); go('home');
}

/* ================= SOUNDS ================= */
const SOUNDS = [
  ['beep', 'צפצוף'], ['gong', 'גונג'], ['bell', 'פעמון'], ['electronic', 'אלקטרוני'],
  ['piano', 'פסנתר'], ['marimba', 'מרימבה'], ['guitar', 'גיטרה'], ['harp', 'נבל'], ['alarm', 'שעון מעורר'],
];
function soundName(slot) {
  const s = DB.settings, id = s['sound' + slot];
  if (id === 'system') return s['name' + slot] || 'צלצול מהטלפון';
  const f = SOUNDS.find((x) => x[0] === id); return f ? f[1] : 'צפצוף';
}
function soundSheet(slot) {
  const s = DB.settings, cur = s['sound' + slot];
  const rows = SOUNDS.map(([id, name]) => `<button class="item" style="width:100%;text-align:right" onclick="pickSound('${slot}','${id}')">
      <span class="radio ${cur === id ? 'on' : ''}"></span><div class="grow t">${name}</div><span class="mut small">▶</span></button>`).join('');
  const sys = `<button class="item" style="width:100%;text-align:right" onclick="N.pickRingtone('${slot}', DB.settings.uri${slot} || '')">
      <span class="radio ${cur === 'system' ? 'on' : ''}"></span><div class="grow"><div class="t">צלצולים מהטלפון…</div>${cur === 'system' && s['name' + slot] ? `<div class="s">${esc(s['name' + slot])}</div>` : ''}</div><span class="mut">${ICON.back.replace('<svg', '<svg width="18" height="18"').replace('M9 6l6 6-6 6', 'M15 6l-6 6 6 6')}</span></button>`;
  const m = $('#modal');
  m.innerHTML = `<div class="sheet"><h3>${slot === 'Work' ? 'צליל סוף סט' : 'צליל סוף הפסקה'}</h3><p class="small">הקש על צליל כדי לשמוע ולבחור</p>
    <div class="list" style="max-height:60vh;overflow:auto">${rows}${sys}</div>
    <button class="btn full" style="margin-top:12px" onclick="closeModal();render()">סיום</button></div>`;
  m.classList.remove('hidden');
  m.onclick = (e) => { if (e.target === m) { closeModal(); render(); } };
}
function pickSound(slot, id) {
  DB.settings['sound' + slot] = id; save(); syncSettings();
  N.previewSound(id, '');
  soundSheet(slot);
}
window.onRingtonePicked = function (slot, uri, title) {
  const s = DB.settings;
  s['sound' + slot] = 'system'; s['uri' + slot] = uri; s['name' + slot] = title || 'צלצול מהטלפון';
  save(); syncSettings();
  if (!$('#modal').classList.contains('hidden')) soundSheet(slot); else render();
};

/* ================= SETTINGS ================= */
function vSettings() {
  const s = DB.settings, g = s.gh;
  let bt = ''; try { bt = N.backupTarget ? N.backupTarget() : ''; } catch (e) {}
  return `<div class="page">
    ${hdr('הגדרות', "go('home')")}
    <div class="sec">צליל והתראות</div>
    <div class="card">
      <button class="set-line" style="width:100%;text-align:right" onclick="soundSheet('Work')"><div class="lab">צליל סוף סט</div><span class="chip">${esc(soundName('Work'))}</span></button>
      <button class="set-line" style="width:100%;text-align:right" onclick="soundSheet('Rest')"><div class="lab">צליל סוף הפסקה</div><span class="chip">${esc(soundName('Rest'))}</span></button>
      <div class="set-line"><div class="lab">המוזיקה חוזרת אחרי הצפצוף<small>כבוי = המוזיקה נשארת עצורה</small></div>${sw(s.resumeMusic, "setS('resumeMusic')")}</div>
      <div class="set-line"><div class="lab">צלצול בלופ עד לחיצה על "הבא"<small>כבוי = צלצול אחד ומעבר אוטומטי</small></div>${sw(s.ringLoop, "setS('ringLoop')")}</div>
      <div class="set-line"><div class="lab">צפצופי 3-2-1 לפני סוף</div>${sw(s.ticks, "setS('ticks')")}</div>
      <div class="set-line"><div class="lab">רטט</div>${sw(s.vibrate, "setS('vibrate')")}</div>
      <div class="set-line"><div class="lab">📷 בהפסקה שלפני הסט האחרון<small>תזכורת להכין חצובה לצילום הסט האחרון</small></div>${sw(s.cameraLast, "setS('cameraLast')")}</div>
      <div class="btns"><button class="btn sm" onclick="N.testBeep()">בדיקת צפצוף</button><button class="btn sm" onclick="N.openNotifications()">הגדרות התראות</button></div>
    </div>
    <div class="sec">גיבוי לקובץ (Google Drive)</div>
    <div class="card">
      <p class="small mut" style="margin:0 4px 10px">שומר קובץ עם כל התבניות, המשקלים, ההיסטוריה וההגדרות. בחלון שנפתח בוחרים ☰ ← Drive ותיקייה. עדכוני גרסה לא מוחקים נתונים, אז צריך את זה רק לפני מחיקת האפליקציה או החלפת טלפון.</p>
      <p class="small dim" style="margin:0 4px 0">${DB.settings.fileBackupAt ? 'נשמר לאחרונה: ' + dateStr(DB.settings.fileBackupAt) : 'עוד לא נשמר קובץ'}</p>
      ${bt ? `<p class="small dim" style="margin:4px 4px 0">קובץ: ${esc(bt)}</p>` : ''}
      <div class="btns"><button class="btn sm pri" onclick="exportBackup()">שמור קובץ גיבוי</button><button class="btn sm" onclick="shareBackup()">${ICON.share.replace('<svg', '<svg width="16" height="16"')} שתף גיבוי</button></div>
      <button class="btn full sm" style="margin-top:10px" onclick="N.importFile()">שחזר מקובץ</button>
      ${bt ? `<button class="btn ghost full sm" style="margin-top:6px" onclick="exportBackup(true)">שמור למיקום אחר</button>` : ''}
    </div>
    <div class="sec">גיבוי ל-GitHub (לא חובה)</div>
    <div class="card">
      <div class="field"><label>Personal access token (הרשאת repo)</label><input class="inp num" type="password" value="${esc(g.token)}" placeholder="ghp_…" oninput="DB.settings.gh.token=this.value.trim();save(true)" onchange="ghRestore(true)"></div>
      <div class="field"><label>ריפו לגיבוי (נוצר אוטומטית כפרטי)</label><input class="inp num" value="${esc(g.repo)}" placeholder="nadavubenari-droid/workout-data" oninput="DB.settings.gh.repo=this.value.trim();save(true)" onchange="ghRestore(true)"></div>
      <div class="set-line"><div class="lab">גיבוי אוטומטי אחרי כל שינוי</div>${sw(g.auto, "DB.settings.gh.auto=!DB.settings.gh.auto;save();render()")}</div>
      <p class="small dim" style="margin:8px 4px 0">${g.last ? 'גיבוי אחרון: ' + dateStr(g.last) : 'עוד לא גובה'}</p>
      <div class="btns"><button class="btn sm pri" onclick="ghBackup()">גבה עכשיו</button><button class="btn sm" onclick="restoreAsk()">שחזר</button></div>
    </div>
    <div class="sec">אי דינמי ורקע</div>
    <div class="card">
      <div class="set-line"><div class="lab">שניות באי מתעדכנות כל שנייה<small>כבוי = כפתורי ההתראה מגיבים גם ללחיצה איטית, והטיימר בהתראה סופר לבד. ייתכן שהאי יציג פחות פרטים.</small></div>${sw(s.liveSeconds, "setS('liveSeconds')")}</div>
      <p class="small mut" style="margin:0 4px 10px">אם הטיימר לא מופיע באי: "הגדרות התראות" למטה ← לוודא ש-<b>Notification spotlight</b> ו-<b>Live updates</b> דלוקים. כדי שהטיימר לא ייעצר עם מסך כבוי: "סוללה ללא הגבלה".</p>
      <div class="btns"><button class="btn sm" onclick="N.openNotifications()">הגדרות התראות</button><button class="btn sm" onclick="N.openBattery()">סוללה ללא הגבלה</button></div>
      <button class="btn ghost full sm" style="margin-top:8px" onclick="diag()">בדיקת תמיכה</button>
      <pre class="diag" id="diag"></pre>
    </div>
    <div class="sec">נתונים</div>
    <div class="card"><button class="btn danger full sm" onclick="resetAll()">איפוס לתבניות A ו-B</button></div>
  </div>`;
}
function setS(k) { DB.settings[k] = !DB.settings[k]; save(); syncSettings(); render(); }
function diag() { $('#diag').textContent = N.islandInfo(); }
async function restoreAsk() { if (await confirmBox('לשחזר מ-GitHub?', 'הנתונים בטלפון יוחלפו בגיבוי.', 'שחזר')) ghRestore(); }
async function resetAll() {
  if (!(await confirmBox('לאפס הכול?', 'התבניות וההיסטוריה יימחקו (הגיבוי ב-GitHub לא נמחק).', 'אפס', true))) return;
  const gh_ = DB.settings.gh; DB = defaultStore(); DB.settings.gh = gh_; save(); syncSettings(); go('home');
}

/* ================= boot ================= */
load();
loadSession();
(function boot() {
  const st = nState();
  if (S && st.running) go('run');
  else if (S && !stale(st)) { S.records = st.records; saveSession(); go('finish'); }
  else if (S && jsRecsOk()) go('finish'); // native service was killed after the last set
  else { if (S) { S = null; saveSession(); } go('home'); }
  // after a reinstall: pull the newer copy from GitHub automatically
  setTimeout(() => ghRestore(true), 600);
})();
