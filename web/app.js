/* LittleSteps Daycare Connect — UI layer (screens).
   Data and rules live in the service layer; every change goes through Api.call (see api.js).
   Originally the clickable Figma Make mockup
   Roles: Parent (incl. pick-up person), Teacher, Director.
   Story IDs and Nielsen heuristics for each screen are shown in the side panel. */

// ---------- helpers ----------
const $ = (id) => document.getElementById(id);
// ES2017 only: older Android WebViews (Android 8/9 without updates) lack ?? , ?. , object spread and Array.flatMap.
const flatMap = (arr, fn) => arr.reduce((all, x) => all.concat(fn(x)), []);
const esc = (s) => String(s == null ? '' : s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const pad = (n) => String(n).padStart(2, '0');
function nowT() { const d = new Date(); return fmt(d.getHours(), d.getMinutes()); }
function fmt(h, m) { const ap = h >= 12 ? 'PM' : 'AM'; const hh = h % 12 || 12; return `${hh}:${pad(m)} ${ap}`; }
function nowHHMM() { const d = new Date(); return `${pad(d.getHours())}:${pad(d.getMinutes())}`; }
function hhmmToLabel(v) { if (!v) return ''; const [h, m] = v.split(':').map(Number); return fmt(h, m); }
let TODAY = (() => { const d = new Date(); return d.toLocaleDateString('en-US', { weekday: 'short', month: 'short', day: 'numeric' }); })();
let ISO_TODAY = (() => { const d = new Date(); return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`; })();

const I = {
  home: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/></svg>',
  clock: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></svg>',
  bell: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M6 8a6 6 0 1 1 12 0c0 7 3 8 3 8H3s3-1 3-8"/><path d="M10 21a2 2 0 0 0 4 0"/></svg>',
  user: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="8" r="4"/><path d="M4 21c1-4 4-6 8-6s7 2 8 6"/></svg>',
  users: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="9" cy="8" r="3.5"/><path d="M2 20c.8-3.5 3.5-5 7-5s6.2 1.5 7 5"/><circle cx="17" cy="9" r="2.5"/><path d="M17 14c2.6 0 4.3 1.3 5 4"/></svg>',
  pen: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 20h4L19 9l-4-4L4 16z"/><path d="M14 6l4 4"/></svg>',
  pill: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><rect x="3" y="8" width="18" height="8" rx="4" transform="rotate(-35 12 12)"/><path d="M9.5 8.5l5 7"/></svg>',
  door: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14 3H6v18h8"/><path d="M10 12h11M18 9l3 3-3 3"/></svg>',
  more: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="5" cy="12" r="1.5"/><circle cx="12" cy="12" r="1.5"/><circle cx="19" cy="12" r="1.5"/></svg>',
  alert: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3l10 18H2z"/><path d="M12 10v4M12 17.5v.5"/></svg>',
  mega: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 10v4h4l7 5V5L7 10z"/><path d="M18 9a4 4 0 0 1 0 6"/></svg>',
  card: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><rect x="2" y="5" width="20" height="14" rx="2"/><path d="M2 10h20"/></svg>',
  file: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14 3H6v18h12V7z"/><path d="M14 3v4h4M9 13h6M9 17h6"/></svg>',
  back: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 5l-7 7 7 7"/></svg>',
  help: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="12" r="9"/><path d="M9.5 9.5a2.5 2.5 0 1 1 3.5 2.3c-.7.3-1 .9-1 1.7M12 17v.5"/></svg>',
};


// ---------- state (read model from the service layer + UI-only state) ----------
const kid = (id) => S.kids.find((k) => k.id === String(id));
const initials = (n) => esc(String(n || '').split(' ').filter(Boolean).map((w) => w[0]).join('').slice(0, 2));
const av = (k, cls = '') => `<div class="av ${cls}" style="background:${k.color}">${initials(k.name)}</div>`;
const money = (v) => '$' + Number(v).toLocaleString('en-US', { minimumFractionDigits: Number(v) % 1 ? 2 : 0, maximumFractionDigits: 2 });
const money2 = (v) => '$' + Number(v).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

const S = {
  role: 'parent',
  stack: { parent: ['p_home'], teacher: ['t_dash'], director: ['d_alerts'] },
  kids: [], meds: [], timeline: [], incidents: [], pickups: [], news: [], alerts: [], families: [], users: [], supplies: [], naps: {}, notif: {},
  f: {}, ui: {}, toast: null, modal: null, errs: {},
};
let domainKeys = [];
function applySnapshot(d) {
  domainKeys.forEach((k) => { delete S[k]; });
  domainKeys = Object.keys(d);
  Object.assign(S, d);
  TODAY = S.todayLabel || TODAY; ISO_TODAY = S.todayIso || ISO_TODAY;
  if (S.me && S.role !== S.me.role) { S.role = S.me.role; }
}
function refresh() { applySnapshot(Api.call('state')); }

/** Calls the service layer, refreshes the read model and re-renders. Field errors land in S.errs. */
function run(method, args, o = {}) {
  let data;
  try { data = Api.call(method, args || {}); } catch (e) {
    if (o.onErr && o.onErr(e) === true) return null;
    try { refresh(); } catch (_) { /* keep last state */ }
    if (e.fields && Object.keys(e.fields).length) { S.errs = e.fields; render(); if (o.top) $('body').scrollTop = 0; return null; }
    render(); toast(e.message); return null;
  }
  S.errs = {};
  refresh();
  if (o.then) o.then(data);
  render();
  if (o.ok) toast(typeof o.ok === 'function' ? o.ok(data) : o.ok, o.undo ? () => o.undo(data) : null);
  return { data };
}
/** Fire-and-refresh used by Undo buttons. */
function quiet(method, args) { try { Api.call(method, args || {}); } catch (e) { setTimeout(() => toast(e.message), 0); } refresh(); }

// ---------- core ----------
const cur = () => S.stack[S.role][S.stack[S.role].length - 1];
function go(scr, reset) { if (reset) S.stack[S.role] = [scr]; else S.stack[S.role].push(scr); S.f = {}; S.errs = {}; render(); $('body').scrollTop = 0; }
function back() { if (S.stack[S.role].length > 1) S.stack[S.role].pop(); S.f = {}; S.errs = {}; render(); }
let toastTimer;
function toast(msg, undo) { S.toast = { msg, undo }; clearTimeout(toastTimer); toastTimer = setTimeout(() => { S.toast = null; renderLayer(); }, 5000); renderLayer(); }
function modal(m) { S.modal = m; renderLayer(); }
function closeModal() { S.modal = null; renderLayer(); }
function inRoom() { return S.inRoom; }
function overRatio() { return S.overRatio; }
const openAlerts = () => (S.alerts || []).filter((a) => !a.resolved).length;
const unsignedFor = (k) => S.incidents.filter((w) => w.kid === String(k) && !w.signedAt);
const MID = () => S.me.childId;
const mia = () => kid(MID());
const todayMenu = () => { const d = new Date().getDay(); const row = (S.menu || [])[Math.min(4, Math.max(0, d - 1))]; return row ? row[1] : 'Lunch'; };

// ---------- screen notes (stories + heuristics) ----------
const H = {
  H1: 'Visibility of system status', H2: 'Match between system and the real world', H3: 'User control and freedom', H4: 'Consistency and standards', H5: 'Error prevention',
  H6: 'Recognition rather than recall', H7: 'Flexibility and efficiency of use', H8: 'Aesthetic and minimalist design', H9: 'Help users recognize, diagnose, and recover from errors', H10: 'Help and documentation',
};

// ---------- screens ----------
const SCREENS = {};

/* ===================== PARENT ===================== */
SCREENS.p_home = () => {
  const k = mia(); const uns = unsignedFor(MID()); const T = S.tuition || {};
  const st = { out: ['Not checked in', ''], pending: ['Waiting for teacher to confirm', 'warn'], in: ['Checked in · ' + k.checkin, 'ok'], gone: ['Checked out · ' + k.checkout, 'info'] }[k.status];
  const cr = S.checkoutReq;
  let primary = '';
  if (k.status === 'out') primary = `<button class="btn" data-a="go" data-v="p_checkin">${I.door} Check in Mia</button>`;
  else if (k.status === 'pending') primary = `<button class="btn sec2" data-a="cancelCheckin">Cancel check-in</button><p class="tiny" style="text-align:center;margin:6px 0 0">Ms. Rivera will confirm when Mia is in the room.</p>`;
  else if (k.status === 'in') primary = cr && !['done'].includes(cr.stage) ? `<button class="btn" data-a="go" data-v="p_checkout">Continue pick-up</button>` : `<button class="btn" data-a="go" data-v="p_checkout">${I.door} Start pick-up</button>`;
  else primary = `<div class="banner ok"><span class="ic">✓</span><div><b>Mia is home</b>The daily report is in her timeline.</div></div>`;
  const morningDone = !!S.morning;
  return {
    title: 'Hi, ' + S.me.first, crumb: TODAY,
    body: `
    ${S.closureToday ? `<div class="banner err"><span class="ic">⛔</span><div><b>Center closed today</b>${esc(S.closureNote || '')}</div></div>` : ''}
    ${uns.length ? `<div class="banner err tap" data-a="go" data-v="p_incident:${uns[0].id}"><span class="ic">🩹</span><div><b>Whoops Report needs your signature</b>${esc(uns[0].location)} · ${uns[0].time}. Tap to read and sign.</div></div>` : ''}
    ${T.month && !T.paid ? (T.overdue ? `<div class="banner err tap" data-a="go" data-v="p_tuition"><span class="ic">💳</span><div><b>${T.monthShort} tuition is overdue</b>${money(T.balance)} incl. ${money(T.lateFee)} late fee. The grace period ended ${T.graceEnd}.</div></div>` : `<div class="banner warn tap" data-a="go" data-v="p_tuition"><span class="ic">💳</span><div><b>${T.monthShort} tuition is due</b>${money(T.balance)} · Pay by ${T.graceEnd} to avoid a late fee.</div></div>`) : ''}
    <div class="card">
      <div class="row">${av(k, 'lg')}<div class="grow" style="flex:1"><h3 style="margin:0">${esc(k.name)}</h3><div class="muted">${esc(S.me.roomName)} · ${esc(S.me.leadTeacher)}</div><span class="pill ${st[1]}" style="margin-top:6px">${st[0]}</span></div></div>
      <div style="margin-top:14px">${primary}</div>
    </div>
    <div class="sec">Before drop-off</div>
    <div class="card list">
      <div class="item tap" data-a="go" data-v="p_morning"><div class="dotc" style="width:34px;height:34px;border-radius:50%;background:var(--brand2);display:grid;place-items:center">☀️</div><div class="grow"><div class="t">Morning log</div><div class="tiny">${morningDone ? `Woke ${hhmmToLabel(S.morning.wake)} · ${esc(S.morning.food)}` : 'Wake time and breakfast'}</div></div><span class="pill ${morningDone ? 'ok' : 'warn'}">${morningDone ? 'Done' : 'To do'}</span></div>
      <div class="item tap" data-a="go" data-v="p_meds"><div style="width:34px;height:34px;border-radius:50%;background:var(--brand2);display:grid;place-items:center">💊</div><div class="grow"><div class="t">Medication</div><div class="tiny">${S.meds.length ? S.meds.map((m) => esc(m.name)).join(', ') : 'Nothing for today'}</div></div><span class="pill">${S.meds.length || 'Add'}</span></div>
    </div>
    <div class="sec">Shortcuts</div>
    <div class="grid2">
      <button class="tile" data-a="tab" data-v="p_timeline"><span class="em">🕒</span><b>Mia's day</b><span class="tiny">Naps, meals, photos</span></button>
      <button class="tile" data-a="go" data-v="p_pickups"><span class="em">🧑‍🤝‍🧑</span><b>Pick-up people</b><span class="tiny">${S.pickups.length} approved</span></button>
      <button class="tile" data-a="tab" data-v="p_inbox"><span class="em">📣</span><b>News & menu</b><span class="tiny">${S.news.length} updates</span></button>
      <button class="tile" data-a="go" data-v="p_snack"><span class="em">🍎</span><b>Snack duty</b><span class="tiny">${S.snack.saved ? esc(S.snack.saved.date) : 'Pick your date'}</span></button>
    </div>`,
    help: 'Home shows Mia\'s status at the top and only the things that need you today. Red cards need action, yellow cards are reminders.',
    notes: { stories: ['P-E2 (status)', 'P-E5.US1 (unsigned report banner)', 'P-E8.US1.AC1 (tuition notice)', 'A-E1.US3.AC1 (closure banner)'], h: { H1: 'Status pill always shows where Mia is (not in, waiting, checked in, checked out).', H8: 'Only today\'s tasks are shown; everything else is one tap away.', H6: 'Shortcut tiles show the choices instead of making parents remember menus.', H4: 'Red = needs action, yellow = reminder, green = done, used the same everywhere.' } },
  };
};

SCREENS.p_morning = () => {
  const k = mia(); const locked = k.status === 'gone'; const f = S.f; const e = S.errs || {};
  if (f.wake === undefined) Object.assign(f, S.morning || { wake: '', food: '', notes: '' });
  const foods = ['Cereal with milk', 'Toast', 'Banana', 'Yogurt', 'Oatmeal', 'Nothing yet'];
  return {
    title: 'Morning log', crumb: 'Home ›', back: true,
    body: locked ? `<div class="banner info"><span class="ic">🔒</span><div><b>Locked for today</b>Mia was checked out, so this log can't be changed.</div></div>${S.morning ? `<div class="card"><dl class="kv"><dt>Woke up</dt><dd>${hhmmToLabel(S.morning.wake)}</dd><dt>Breakfast</dt><dd>${esc(S.morning.food)}</dd><dt>Notes</dt><dd>${esc(S.morning.notes || '—')}</dd></dl></div>` : ''}` : `
    <div class="card">
      <div class="row between"><b>For ${TODAY}</b><span class="pill info">Today only</span></div>
      <label class="f" for="wake">Wake-up time <span class="req">*</span></label>
      <input id="wake" type="time" class="in ${e.wake ? 'bad' : ''}" data-f="wake" value="${esc(f.wake)}" />
      ${e.wake ? `<div class="err-t">⚠ ${esc(e.wake)}</div>` : '<div class="help-t">Helps Ms. Rivera plan Mia\'s nap.</div>'}
      <label class="f">What did Mia eat? <span class="req">*</span></label>
      <div class="chips">${foods.map((x) => `<button class="chip ${f.food === x ? 'on' : ''}" data-a="setf" data-k="food" data-v="${x}">${x}</button>`).join('')}</div>
      <input class="in ${e.food ? 'bad' : ''}" style="margin-top:8px" placeholder="Or type it (e.g., pancakes)" data-f="food" value="${esc(f.food)}" />
      ${e.food ? `<div class="err-t">⚠ ${esc(e.food)}</div>` : ''}
      <label class="f" for="mnotes">Notes for the teacher</label>
      <textarea id="mnotes" class="in" data-f="notes" placeholder="e.g., Slept badly, may be tired">${esc(f.notes)}</textarea>
    </div>
    <div class="banner info"><span class="ic">ℹ️</span><div>Ms. Rivera sees this on her class screen as soon as Mia is checked in.</div></div>
    <button class="btn" data-a="saveMorning">Save morning log</button>`,
    help: 'Fill this in before you leave home. It is only for today and locks after pick-up. Wake-up time can\'t be later than now.',
    notes: { stories: ['P-E1.US1', 'P-E1.US1.AC1', 'P-E1.US1.AC2', 'P-E1.US1.AC4', 'P-E1.US1.AC5'], h: { H5: 'Time picker and date fixed to today prevent wrong-day entries; future wake times are blocked.', H9: 'Plain error under the field says what is wrong and how to fix it.', H6: 'Common breakfasts are one-tap chips.', H2: 'Words parents use ("wake-up time", "what did Mia eat").' } },
  };
};

SCREENS.p_meds = () => {
  const f = S.f; const e = S.errs || {};
  if (!f.times) f.times = [];
  const list = S.meds.map((m) => {
    const st = { handover: ['Hand to teacher at drop-off', 'warn'], accepted: ['Accepted · scheduled', 'ok'], returned: ['Returned: label didn\'t match', 'err'] }[m.status];
    const given = Object.entries(m.doses || {}).map(([t, d]) => `<div class="tiny">✓ ${t} dose given at ${d.at} · ${esc(d.amt)} · ${esc(d.ini)}</div>`).join('');
    return `<div class="item"><div class="grow"><div class="t">${esc(m.name)} · ${esc(m.dose)}</div><div class="tiny">${m.times.join(', ')} · ${esc(m.reason)}</div>${given}</div><span class="pill ${st[1]}">${st[0]}</span></div>`;
  }).join('');
  return {
    title: 'Medication', crumb: 'Home ›', back: true,
    body: `
    ${S.meds.length ? `<div class="card list">${list}</div>` : ''}
    ${!S.medConsent ? `<div class="banner warn"><span class="ic">✍️</span><div><b>Consent form needed</b>You'll sign it once before this entry is saved.</div></div>` : `<div class="banner ok"><span class="ic">✓</span><div>Medication consent is on file (signed today).</div></div>`}
    <div class="card">
      <h3>Add medicine for today</h3>
      <label class="f">Medicine name <span class="req">*</span></label>
      <input class="in ${e.name ? 'bad' : ''}" data-f="name" value="${esc(f.name)}" placeholder="As printed on the label, e.g., Children's Zyrtec" />
      ${e.name ? `<div class="err-t">⚠ ${esc(e.name)}</div>` : ''}
      <label class="f">Dose <span class="req">*</span></label>
      <input class="in ${e.dose ? 'bad' : ''}" data-f="dose" value="${esc(f.dose)}" placeholder="e.g., 2.5 mL" />
      ${e.dose ? `<div class="err-t">⚠ ${esc(e.dose)}</div>` : ''}
      <label class="f">Time(s) to give <span class="req">*</span></label>
      <div class="chips">${['9:00 AM', '12:00 PM', '3:00 PM'].map((t) => `<button class="chip ${f.times.includes(t) ? 'on' : ''}" data-a="toggleTime" data-v="${t}">${t}</button>`).join('')}</div>
      ${e.times ? `<div class="err-t">⚠ ${esc(e.times)}</div>` : ''}
      <label class="f">Reason <span class="req">*</span></label>
      <input class="in ${e.reason ? 'bad' : ''}" data-f="reason" value="${esc(f.reason)}" placeholder="e.g., Hay fever" />
      ${e.reason ? `<div class="err-t">⚠ ${esc(e.reason)}</div>` : ''}
    </div>
    <div class="banner info"><span class="ic">📦</span><div><b>At drop-off</b>Hand the medicine to the teacher in its <b>original labeled container</b>. If the label doesn't match this form, it will be returned and no dose given.</div></div>
    <button class="btn" data-a="saveMed">${S.medConsent ? 'Save medicine' : 'Continue to consent'}</button>`,
    help: 'Type the name and dose exactly as on the pharmacy label. Teachers compare the label with this form before giving any dose.',
    notes: { stories: ['P-E1.US2', 'P-E1.US2.AC1', 'P-E1.US2.AC2', 'P-E1.US2.AC3', 'P-E1.US2.AC7 (status shown)'], h: { H5: 'Consent is required before saving; hand-over rule stated up front so the label matches.', H1: 'Each entry shows its state: hand to teacher, accepted, returned, doses given.', H2: '"Original labeled container" is the term used on real daycare forms.', H9: 'Each missing field gets its own message.' } },
  };
};

SCREENS.p_checkin = () => {
  const k = mia(); const u = S.ui; u.ci = u.ci || { mode: 'qr', err: '', tries: pinTries() };
  if (k.status !== 'out') {
    return {
      title: 'Check in', crumb: 'Home ›', back: true,
      body: `<div class="card big-ok"><div class="circle ${k.status === 'pending' ? 'wait' : ''}">${k.status === 'pending' ? '⏳' : '✓'}</div><h2>${k.status === 'pending' ? 'Checked in at ' + k.checkin : 'Mia is checked in'}</h2><p class="muted">${k.status === 'pending' ? 'Waiting for Ms. Rivera to confirm Mia is in the room. You\'ll get a notice when she does.' : 'Ms. Rivera confirmed Mia is in the room.'}</p>
      <div class="steps"><div class="on"></div><div class="on"></div><div class="${k.status === 'in' ? 'on' : ''}"></div></div><div class="tiny">Verified · Checked in · Teacher confirmed</div></div>
      ${k.status === 'pending' ? '<button class="btn sec2" data-a="cancelCheckin">Cancel check-in</button>' : ''}
      <button class="btn ghost" data-a="go" data-v="p_home" style="margin-top:8px">Back to home</button>`,
      help: 'Check-in is done when the teacher confirms. You can cancel until then.',
      notes: { stories: ['P-E2.US1.AC1', 'T-E1.US1.AC2'], h: { H1: 'Three-step progress shows exactly which step is done.', H3: 'Cancel is available until the teacher confirms.' } },
    };
  }
  return {
    title: 'Check in Mia', crumb: 'Home ›', back: true,
    body: `
    <div class="steps"><div class="on"></div><div></div><div></div></div><div class="stepcap">Step 1 of 3 · Verify you're at the center</div>
    ${S.closureToday ? `<div class="banner err"><span class="ic">⛔</span><div><b>Check-in is off today</b>The center is closed: ${esc(S.closureNote || '')}</div></div>` : ''}
    ${u.ci.err ? `<div class="banner err"><span class="ic">⚠</span><div><b>Check-in refused</b>${esc(u.ci.err)}</div></div>` : ''}
    <div class="seg"><button class="${u.ci.mode === 'qr' ? 'on' : ''}" data-a="ciMode" data-v="qr">Scan QR code</button><button class="${u.ci.mode === 'pin' ? 'on' : ''}" data-a="ciMode" data-v="pin">Enter PIN</button></div>
    ${u.ci.mode === 'qr' ? `
      <div class="cam"><div class="frame"></div><div style="position:absolute;bottom:12px">Point at the QR code by the Sunflowers Room door</div></div>
      <button class="btn" data-a="ciScan" data-v="ok" ${S.closureToday ? 'disabled' : ''}>Simulate scan at the center</button>
      <button class="btn ghost" data-a="ciScan" data-v="away">Demo: scan from home (refused)</button>` : `
      <div class="card"><label class="f" style="margin-top:0">Family PIN</label><div class="pin ${u.ci.err ? 'bad' : ''}">${[0, 1, 2, 3].map((i) => `<input inputmode="numeric" maxlength="1" data-pin="${i}" value="${esc((S.f.pin || '')[i] || '')}" aria-label="PIN digit ${i + 1}"/>`).join('')}</div>
      <div class="help-t" style="text-align:center">Demo PIN: 2468 · ${u.ci.tries} tries left</div></div>
      <button class="btn" data-a="ciPin" ${S.closureToday ? 'disabled' : ''}>Check in</button>`}
    <div class="lock">🔒 Your family PIN and location are checked so only ${esc(k.first)}'s guardians can check them in.</div>`,
    help: 'Scan the code on the classroom door, or type your 4-digit family PIN. Check-in only works at the center.',
    notes: { stories: ['P-E2.US1', 'P-E2.US1.AC1', 'P-E2.US1.AC2 (morning log prompt)', 'P-E2.US1.AC3', 'P-E2.US1.AC4 / A-E1.US3.AC1'], h: { H1: 'Step indicator and tries-left counter.', H7: 'QR scan for speed, PIN as a backup.', H9: 'Refusals say why (wrong PIN, not at the center, closure) and what to do.', H2: 'The QR code is placed "by the classroom door", like a real sign-in sheet.' } },
  };
};

SCREENS.p_timeline = () => {
  const u = S.ui; u.tf = u.tf || 'All';
  const map = { All: null, Naps: '😴', Meals: '🍽️', Diapers: '🧷', Mood: '🙂', Photos: '📷', Meds: '💊' };
  const items = S.timeline.filter((e) => e.kid === MID() && (!map[u.tf] || e.icon === map[u.tf] || (u.tf === 'Mood' && e.cat === 'mood')));
  return {
    title: "Mia's day", crumb: TODAY,
    body: `
    <div class="chips" style="margin-bottom:12px">${Object.keys(map).map((c) => `<button class="chip ${u.tf === c ? 'on' : ''}" data-a="tf" data-v="${c}">${c}</button>`).join('')}</div>
    <div class="card timeline">${items.length ? items.map((e) => `<div class="ev"><div class="when">${e.t}</div><div class="dotc">${e.icon}</div><div style="flex:1"><div class="t" style="font-weight:600">${esc(e.title)}</div><div class="tiny">${esc(e.sub || '')}</div>${e.photo ? `<div class="photo">📷 ${esc(e.photo)}<span style="position:absolute;bottom:8px;right:10px;font-size:11px">🔒 Private</span></div>` : ''}</div></div>`).join('') : '<div class="empty"><span class="em">🌤️</span>No entries yet. They appear here the moment a teacher saves them.</div>'}</div>
    <div class="lock">🔒 Only Mia's guardians can see this timeline and her photos.</div>`,
    help: 'New entries appear live as teachers save them. Use the chips to show only one kind of entry.',
    notes: { stories: ['P-E4.US1', 'P-E4.US1.AC1', 'P-E4.US2.AC2', 'P-E2 / T-E1 (check-in events)'], h: { H1: 'Entries are time-stamped and appear live.', H2: 'Familiar icons for nap, meal, diaper and mood.', H8: 'Filter chips keep the list short.', H4: 'Same timeline layout as the end-of-day report.' } },
  };
};

SCREENS.p_inbox = () => {
  const u = S.ui; u.ib = u.ib || 'Alerts';
  const incs = S.incidents.filter((w) => w.kid === MID()); const T = S.tuition || {};
  const doseN = S.meds.reduce((all, m) => all.concat(Object.entries(m.doses || {}).map(([t, d]) => ({ m, t, d }))), []);
  let body = '';
  if (u.ib === 'Alerts') {
    body = `<div class="card list">${incs.map((w) => `<div class="item tap" data-a="go" data-v="p_incident:${w.id}"><div style="font-size:22px">🩹</div><div class="grow"><div class="t">Whoops Report: ${esc(w.location)}</div><div class="tiny">${w.time} · ${esc(w.desc.slice(0, 48))}…</div></div><span class="pill ${w.signedAt ? 'ok' : 'err'}">${w.signedAt ? 'Signed' : 'Sign'}</span></div>`).join('')}
      ${doseN.map(({ m, t, d }) => `<div class="item"><div style="font-size:22px">💊</div><div class="grow"><div class="t">${esc(m.name)} given</div><div class="tiny">${d.at} · ${esc(d.amt)} · by ${esc(d.ini)}</div></div></div>`).join('')}
      ${S.meds.filter((m) => m.status === 'returned').map((m) => `<div class="item"><div style="font-size:22px">↩️</div><div class="grow"><div class="t">${esc(m.name)} returned</div><div class="tiny">Label didn't match the consent form. No dose will be given.</div></div></div>`).join('')}
      ${T.month && !T.paid ? `<div class="item tap" data-a="go" data-v="p_tuition"><div style="font-size:22px">💳</div><div class="grow"><div class="t">Tuition ${T.overdue ? 'overdue' : 'due'}: ${T.monthShort}</div><div class="tiny">Sent ${T.notice} · ${money(T.balance)}</div></div></div>` : ''}
      ${!incs.length && !doseN.length && (!T.month || T.paid) ? '<div class="empty"><span class="em">📭</span>No alerts right now.</div>' : ''}</div>`;
  } else if (u.ib === 'News') {
    body = S.news.map((n) => `<div class="card"><div class="row between"><span class="pill ${n.type === 'Closure' ? 'err' : 'info'}">${n.type}</span><span class="tiny">${n.at}</span></div><h3 style="margin-top:8px">${esc(n.title)}</h3><div class="muted">${esc(n.body)}</div></div>`).join('');
  } else {
    const menu = S.menu || []; const mine = mia().allergies;
    body = `<div class="card list">${menu.map(([d, m, a]) => `<div class="item"><b style="width:36px">${d}</b><div class="grow"><div class="t">${m}</div><div class="chips" style="margin-top:4px">${a.length ? a.map((x) => `<span class="pill ${mine.includes(x) ? 'err' : 'warn'}">${x}</span>`).join('') : '<span class="pill ok">No major allergens</span>'}</div></div></div>`).join('')}</div>`;
  }
  return {
    title: 'Inbox', crumb: 'Alerts, news and menu',
    body: `<div class="seg">${['Alerts', 'News', 'Menu'].map((x) => `<button class="${u.ib === x ? 'on' : ''}" data-a="ib" data-v="${x}">${x}</button>`).join('')}</div>${body}`,
    help: 'Alerts are about Mia. News is for the whole center or her room. Incident and pick-up alerts always come through, even in quiet hours.',
    notes: { stories: ['P-E5.US1 (report in inbox)', 'P-E6.US1', 'P-E6.US1.AC1', 'P-E1.US2.AC4', 'P-E8.US1.AC1'], h: { H4: 'Segmented control follows mobile conventions.', H6: 'Unsigned reports carry a red "Sign" label, so nothing has to be remembered.', H8: 'Alerts, news and menu are separated, not one long feed.' } },
  };
};

SCREENS.p_incident = (id) => {
  const w = S.incidents.find((x) => x.id === id) || S.incidents[0];
  return {
    title: 'Whoops Report', crumb: 'Inbox ›', back: true,
    body: `
    ${w.serious ? '<div class="banner err"><span class="ic">📞</span><div><b>Serious injury</b>The director is also calling you directly.</div></div>' : ''}
    <div class="card">
      <div class="row between"><b>${esc(kid(w.kid).name)}</b><span class="pill ${w.signedAt ? 'ok' : 'err'}">${w.signedAt ? 'Signed ' + w.signedAt : 'Needs signature'}</span></div>
      <dl class="kv" style="margin-top:10px">
        <dt>Time</dt><dd>${w.time}</dd><dt>Where</dt><dd>${esc(w.location)}</dd><dt>What happened</dt><dd>${esc(w.desc)}</dd>
        <dt>Treatment</dt><dd>${esc(w.treat)}</dd><dt>Witnesses</dt><dd>${esc(w.wit)}</dd><dt>Reported by</dt><dd>${esc(w.reportedBy)} · ${w.sentAt}</dd>
      </dl>
      ${w.photo ? '<div class="photo">📷 Photo of treated injury</div>' : ''}
    </div>
    ${w.signedAt ? `<div class="card"><div class="tiny">Signed by</div><div class="sig">${esc(w.signer)}</div><div class="tiny">${w.signedAt} · Stored for the state licensing retention period.</div></div>` : `<button class="btn" data-a="signIncident" data-v="${w.id}">Acknowledge and sign</button><p class="tiny" style="text-align:center">If you don't sign now, you'll be asked at pick-up.</p>`}`,
    help: 'Signing means you have read the report. It does not mean you agree with it. Questions? Tap Call center on the Profile tab.',
    notes: { stories: ['P-E5.US1', 'P-E5.US1.AC1', 'P-E5.US1.AC2', 'P-E5.US1.AC4 (serious banner)'], h: { H2: 'Laid out like the paper "Whoops Report" form.', H1: 'Signature state and time are shown.', H10: 'Explains what signing means and that it is stored.' } },
  };
};

SCREENS.p_checkout = () => {
  const k = mia(); const cr = S.checkoutReq; const u = S.ui;
  if (k.status === 'gone') return { title: 'Pick-up', back: true, body: `<div class="card big-ok"><div class="circle">✓</div><h2>Checked out at ${k.checkout}</h2><p class="muted">by ${esc(cr ? cr.person.name : 'guardian')}. The daily report was sent to your timeline.</p></div>${S.supplies.some((s) => s.kind === 'bring') ? `<div class="banner info"><span class="ic">🌙</span><div><b>Reminder set for 7:00 PM</b>Bring tomorrow: ${S.supplies.filter((s) => s.kind === 'bring').map((s) => esc(s.label)).join(', ')}.</div></div>` : ''}<button class="btn ghost" data-a="go" data-v="p_home">Back to home</button>`, help: 'Check-out is complete.', notes: { stories: ['P-E3.US3.AC3', 'T-E6.US2.AC1'], h: { H1: 'Clear confirmation with time and who picked up.' } } };
  if (k.status !== 'in') return { title: 'Pick-up', back: true, body: '<div class="empty"><span class="em">🏠</span>Mia isn\'t checked in, so there is nothing to pick up.</div>', notes: { stories: [], h: {} } };
  if (cr && ['requested', 'verify'].includes(cr.stage)) return {
    title: 'Pick-up', crumb: 'Home ›', back: true,
    body: `<div class="steps"><div class="on"></div><div class="on"></div><div class="on"></div><div></div></div><div class="stepcap">Step 4 of 4 · Hand-over</div><div class="card big-ok"><div class="circle wait">⏳</div><h2>${esc(S.me.leadTeacher)} is bringing ${esc(k.first)}</h2><p class="muted">${cr.stage === 'verify' ? `First pick-up for ${esc(cr.person.name)}: please show your photo ID to the teacher.` : 'Please wait at the Sunflowers Room door.'}</p></div><button class="btn sec2" data-a="cancelPickup">Cancel pick-up</button>`,
    help: 'The teacher confirms the hand-over in her app. First-time pick-up people show a photo ID once.',
    notes: { stories: ['P-E3.US2.AC2', 'T-E6.US1'], h: { H1: 'Shows what is happening and what to do (show ID, wait at door).', H3: 'Pick-up can be cancelled.' } },
  };
  if (cr && ['refused', 'blocked'].includes(cr.stage)) return {
    title: 'Pick-up', back: true,
    body: `<div class="card big-ok"><div class="circle err">✋</div><h2>Check-out not allowed</h2><p class="muted">${cr.stage === 'blocked' ? esc(cr.reason) : 'The photo ID did not match the pick-up profile.'}</p><p class="muted"><b>${esc(k.first)} is safe and staying in care.</b> The director has been alerted and will call ${esc(k.first)}'s parents.</p></div><button class="btn sec2" data-a="cancelPickup">Start over</button>`,
    help: 'For safety, children are released only to approved, verified adults.',
    notes: { stories: ['P-E3.US2.AC3', 'P-E3.US2.AC4', 'A-E6.US1.AC4', 'A-E5.US3'], h: { H9: 'States the reason, that the child is safe, and who is acting next.', H2: 'Plain, calm language for a stressful moment.' } },
  };
  // step flow
  u.co = u.co || { step: 1, person: null, mode: 'qr' };
  const people = [
    ...S.pickups.map((p) => Object.assign({}, p, { sub: `${p.rel} · ${p.verified ? 'ID verified' : 'First pick-up: bring photo ID'}` })),
    ...(S.restricted ? [{ id: S.restricted.id, name: S.restricted.name, rel: 'Guardian', color: '#8D6E63', sub: 'Demo: restricted by court order', demo: true }] : []),
    { id: 'stranger', name: 'Unlisted adult', rel: '', color: '#9E9E9E', sub: 'Demo: not on Mia\'s list', demo: true },
  ];
  let body = '';
  if (u.co.step === 1) {
    body = `<div class="steps"><div class="on"></div><div></div><div></div><div></div></div><div class="stepcap">Step 1 of 4 · Who is picking up?</div>
    <div class="card list">${[{ id: 'me', name: S.me.name + ' (me)', rel: 'Parent', color: '#EF6C00', sub: 'Parent · ID verified', verified: true }, ...people].map((p) => `<div class="item tap" data-a="coPerson" data-v="${p.id}"><div class="av sm" style="background:${p.color}">${initials(p.name)}</div><div class="grow"><div class="t">${esc(p.name)}</div><div class="tiny">${esc(p.sub)}</div></div><span class="pill ${u.co.person === p.id ? 'ok' : ''}">${u.co.person === p.id ? 'Selected' : 'Select'}</span></div>`).join('')}</div>
    <button class="btn" data-a="coNext" ${u.co.person ? '' : 'disabled'}>Next</button>`;
  } else if (u.co.step === 2) {
    body = `<div class="steps"><div class="on"></div><div class="on"></div><div></div><div></div></div><div class="stepcap">Step 2 of 4 · Verify with QR or PIN</div>
    <div class="seg"><button class="${u.co.mode === 'qr' ? 'on' : ''}" data-a="coMode" data-v="qr">Scan QR code</button><button class="${u.co.mode === 'pin' ? 'on' : ''}" data-a="coMode" data-v="pin">Enter PIN</button></div>
    ${u.co.mode === 'qr' ? '<div class="cam"><div class="frame"></div><div style="position:absolute;bottom:12px">Scan the code by the classroom door</div></div><button class="btn" data-a="coVerify">Simulate scan</button>' : `<div class="card"><div class="pin">${[0, 1, 2, 3].map((i) => `<input inputmode="numeric" maxlength="1" data-pin="${i}" aria-label="PIN digit ${i + 1}"/>`).join('')}</div><div class="help-t" style="text-align:center">Pick-up people get their own PIN by text when added.</div></div><button class="btn" data-a="coVerify">Verify</button>`}
    <button class="btn ghost" data-a="coBack">Back</button>`;
  } else {
    const uns = unsignedFor(MID());
    const take = S.supplies.filter((s) => s.kind === 'take'); const bring = S.supplies.filter((s) => s.kind === 'bring');
    u.co.got = u.co.got || {};
    const ready = !uns.length;
    body = `<div class="steps"><div class="on"></div><div class="on"></div><div class="on"></div><div></div></div><div class="stepcap">Step 3 of 4 · Pick-up checklist</div>
    <div class="card"><h3>Before you go</h3>
      ${uns.length ? uns.map((w) => `<div class="banner err" style="margin:8px 0"><span class="ic">🩹</span><div style="flex:1"><b>Sign Whoops Report</b>${esc(w.location)} · ${w.time}. Required before check-out.<div style="margin-top:8px"><button class="btn sm" data-a="go" data-v="p_incident:${w.id}">Read and sign</button></div></div></div>`).join('') : '<div class="check on"><span class="box">✓</span><div>Incident reports signed</div></div>'}
      ${take.map((s) => `<div class="check ${u.co.got[s.id] ? 'on' : ''}" data-a="coGot" data-v="${s.id}"><span class="box">${u.co.got[s.id] ? '✓' : ''}</span><div><b>Take home:</b> ${esc(s.label)}</div></div>`).join('')}
      ${bring.map((s) => `<div class="check on" style="cursor:default"><span class="box" style="background:var(--accent);border-color:var(--accent)">!</span><div><b>Bring tomorrow:</b> ${esc(s.label)}<div class="tiny">We'll remind you tonight at 7:00 PM.</div></div></div>`).join('')}
    </div>
    <button class="btn" data-a="coRequest" ${ready ? '' : 'disabled'}>Request hand-over</button>
    ${!ready ? '<p class="tiny" style="text-align:center">Sign the report above to continue.</p>' : ''}
    <button class="btn ghost" data-a="coBack">Back</button>`;
  }
  return {
    title: 'Pick-up Mia', crumb: 'Home ›', back: true, body,
    help: 'Pick who is collecting Mia, verify with the door QR code or a PIN, check the list, then the teacher hands Mia over.',
    notes: { stories: ['P-E3.US2', 'P-E3.US2.AC1', 'P-E3.US3', 'P-E3.US3.AC1', 'P-E3.US3.AC2', 'P-E5.US1.AC3'], h: { H1: 'Four-step progress bar.', H5: 'Hand-over is disabled until the incident report is signed.', H6: 'Approved people are listed with photos; no names to type.', H3: 'Back on every step.' } },
  };
};

SCREENS.p_pickups = () => {
  const f = S.f; const e = S.errs || {}; const u = S.ui;
  return {
    title: 'Pick-up people', crumb: 'Profile ›', back: true,
    body: `
    <div class="card list">
      ${S.pickups.map((p) => `<div class="item"><div class="av" style="background:${p.color}">${p.photo ? '📷' : initials(p.name)}</div><div class="grow"><div class="t">${esc(p.name)}</div><div class="tiny">${esc(p.rel)} · ${esc(p.phone)}${p.once ? ' · Only ' + esc(p.once) : ''}</div><span class="pill ${p.verified ? 'ok' : 'warn'}" style="margin-top:4px">${p.verified ? 'ID verified' : 'Photo ID checked at first pick-up'}</span></div><button class="btn sm sec2" data-a="rmPickup" data-v="${p.id}">Remove</button></div>`).join('')}
      ${S.restricted ? `<div class="item"><div class="av" style="background:#8D6E63">${initials(S.restricted.name)}</div><div class="grow"><div class="t">${esc(S.restricted.name)}</div><div class="tiny">${esc(S.restricted.note)}</div><span class="pill err" style="margin-top:4px">Cannot pick up</span></div></div>` : ''}
    </div>
    ${u.addOpen ? `<div class="card"><h3>Add a pick-up person</h3>
      <label class="f">Full name <span class="req">*</span></label><input class="in ${e.name ? 'bad' : ''}" data-f="name" value="${esc(f.name)}" placeholder="As shown on their photo ID"/>${e.name ? `<div class="err-t">⚠ ${esc(e.name)}</div>` : ''}
      <label class="f">Relationship <span class="req">*</span></label><div class="chips">${['Grandparent', 'Aunt/Uncle', 'Family friend', 'Nanny', 'Neighbor'].map((r) => `<button class="chip ${f.rel === r ? 'on' : ''}" data-a="setf" data-k="rel" data-v="${r}">${r}</button>`).join('')}</div>${e.rel ? `<div class="err-t">⚠ ${esc(e.rel)}</div>` : ''}
      <label class="f">Mobile phone <span class="req">*</span></label><input class="in ${e.phone ? 'bad' : ''}" type="tel" data-f="phone" value="${esc(f.phone)}" placeholder="(310) 555-0100"/>${e.phone ? `<div class="err-t">⚠ ${esc(e.phone)}</div>` : '<div class="help-t">We text them their own pick-up PIN.</div>'}
      <label class="f">Photo <span class="req">*</span></label><button class="btn sec2" data-a="setf" data-k="photo" data-v="1">${f.photo ? '✓ Photo added' : '📷 Take or upload photo'}</button>${e.photo ? `<div class="err-t">⚠ ${esc(e.photo)}</div>` : ''}
      <div class="btns"><button class="btn sec2" data-a="addToggle">Cancel</button><button class="btn" data-a="savePickup">Save</button></div></div>`
      : '<button class="btn" data-a="addToggle">+ Add pick-up person</button>'}
    <div class="lock">🔒 Only people on this list can check Mia out. Teachers check photo ID the first time.</div>`,
    help: 'Add anyone who may collect Mia. Their photo lets the teacher recognize them, and they show photo ID on their first pick-up.',
    notes: { stories: ['P-E3.US1', 'P-E3.US1.AC1', 'A-E6.US1.AC4 (court order shown)'], h: { H3: 'Cancel when adding, Remove with Undo.', H5: 'Required fields and phone format checked before saving.', H1: 'Each person shows verified or not verified.', H6: 'Relationship chips instead of free typing.' } },
  };
};

SCREENS.p_snack = () => {
  const f = S.f; const e = S.errs || {};
  const dates = S.snack.options;
  return {
    title: 'Snack duty', crumb: 'Home ›', back: true,
    body: `${S.snack.saved ? `<div class="banner ok"><span class="ic">✓</span><div><b>You're bringing ${esc(S.snack.saved.item)}</b>${esc(S.snack.saved.date)}. Reminders 7 days and 1 day before.</div></div>` : ''}
    <div class="banner warn"><span class="ic">⚠️</span><div><b>${esc(S.me.roomName)} allergy list</b>${esc(S.snack.allergyList)}</div></div>
    <div class="card"><label class="f" style="margin-top:0">Pick an open date</label>
    <div class="chips">${dates.map(([d, taken, iso]) => `<button class="chip ${f.date === iso ? 'on' : ''}" data-a="setf" data-k="date" data-v="${iso}" ${taken ? 'disabled' : ''}>${d}${taken ? ' · taken' : ''}</button>`).join('')}</div>${e.date ? `<div class="err-t">⚠ ${esc(e.date)}</div>` : ''}
    <label class="f">Snack you'll bring</label><input class="in ${e.item ? 'bad' : ''}" data-f="item" value="${esc(f.item)}" placeholder="e.g., Fruit cups"/>${e.item ? `<div class="err-t">⚠ ${esc(e.item)}</div>` : '<div class="help-t">Ideas: fruit cups, veggie sticks, rice cakes</div>'}</div>
    <button class="btn" data-a="saveSnack">Sign up</button>`,
    help: 'Taken dates are greyed out. Snacks are checked against the class allergy list.',
    notes: { stories: ['P-E7.US1.AC2 (MH)', 'P-E7.US1.AC1', 'P-E7.US1.AC3'], h: { H5: 'Taken dates are disabled; the allergy list is shown before typing.', H9: 'Rejection names the allergen and suggests safe snacks.' } },
  };
};

SCREENS.p_tuition = () => {
  const T = S.tuition || {};
  return {
  title: 'Tuition', crumb: 'Profile ›', back: true,
  body: `<div class="card"><div class="row between"><b>${esc(T.month)}</b><span class="pill ${T.paid ? 'ok' : T.overdue ? 'err' : 'warn'}">${T.paid ? 'Paid' : T.overdue ? 'Overdue' : 'Due'}</span></div>
  <dl class="kv" style="margin-top:10px"><dt>Tuition</dt><dd>${money2(T.amount)}</dd><dt>Payments</dt><dd>${T.paidAmount ? '−' + money2(T.paidAmount) : '$0.00'}</dd><dt>Late fees</dt><dd>${money2(T.lateFee)}</dd><dt><b>Balance</b></dt><dd><b>${money2(Math.max(0, T.balance))}</b></dd></dl>
  <div class="tiny" style="margin-top:8px">Notice sent ${esc(T.notice)} · Grace period ends ${esc(T.graceEnd)}${T.overdue ? ' · a late fee was added after the grace period' : ''}</div></div>
  ${T.paid ? '<div class="banner ok"><span class="ic">🧾</span><div>Receipt sent to your email.</div></div>' : `<button class="btn" data-a="payTuition">Pay ${money(T.balance)} securely</button><div class="lock">🔒 Card payments go through a PCI-compliant processor (simulated in this demo).</div>`}`,
  help: 'Tuition is billed on the 1st. Pay by the 10th to avoid a late fee.',
  notes: { stories: ['P-E8.US1', 'P-E8.US1.AC1', 'A-E4.US1.AC2 (balance updates)'], h: { H2: 'Statement layout matches a paper bill.', H1: 'Due/Paid status and balance.' } },
  };
};

SCREENS.p_profile = () => ({
  title: 'Profile', crumb: `${S.me.name} · Parent`,
  body: `
  <div class="sec">${esc(mia().first)}</div>
  <div class="card list">
    <div class="item tap" data-a="go" data-v="p_pickups"><div style="font-size:20px">🧑‍🤝‍🧑</div><div class="grow"><div class="t">Pick-up people</div><div class="tiny">${S.pickups.length} approved</div></div>›</div>
    <div class="item"><div style="font-size:20px">📷</div><div class="grow"><div class="t">Photo & video consent</div><div class="tiny">${S.mediaConsent ? `Allowed: teachers can share photos of ${esc(mia().first)} with you` : `Not allowed: photos showing ${esc(mia().first)} are blocked`}</div></div><button class="switch ${S.mediaConsent ? 'on' : ''}" data-a="toggleConsent" aria-label="Photo consent"></button></div>
    <div class="item tap" data-a="go" data-v="p_tuition"><div style="font-size:20px">💳</div><div class="grow"><div class="t">Tuition & statement</div><div class="tiny">${S.tuition && S.tuition.paid ? 'Paid' : S.tuition ? `${S.tuition.monthShort} ${S.tuition.overdue ? 'overdue' : 'due'} · ${money(S.tuition.balance)}` : ''}</div></div>›</div>
  </div>
  <div class="sec">Notifications</div>
  <div class="card list">
    ${[['incident', 'Incident (Whoops) reports', true], ['pickup', 'Pick-up and check-out alerts', true], ['dose', 'Medication given', false], ['media', 'New photos and videos', false], ['news', 'News and reminders', false]].map(([k, l, locked]) => `<div class="item"><div class="grow"><div class="t">${l}</div>${locked ? '<div class="tiny">🔒 Always on for safety, even in quiet hours</div>' : ''}</div><button class="switch ${S.notif[k] ? 'on' : ''} ${locked ? 'locked' : ''}" data-a="notif" data-v="${k}" ${locked ? 'aria-disabled="true"' : ''}></button></div>`).join('')}
  </div>
  <button class="btn sec2" data-a="callCenter">📞 Call the center</button>
  <button class="btn ghost" data-a="signout" style="margin-top:8px">Switch demo account</button>`,
  help: 'Change consent or alerts any time. Safety alerts can\'t be turned off.',
  notes: { stories: ['P-E4.US3', 'P-E4.US3.AC1', 'P-E4.US3.AC2', 'P-E6.US3.AC2 (MH)', 'P-E3.US1'], h: { H3: 'Consent can be changed any time, with a confirm step.', H5: 'Safety alerts are locked on so they can\'t be turned off by mistake.', H4: 'Standard iOS/Android toggle switches.' } },
});

/* ===================== TEACHER ===================== */
function ratioCard() {
  const n = inRoom(); const r = S.staff ? n / S.staff : Infinity; const over = overRatio();
  const pct = Math.min(100, S.staff ? (r / S.limit) * 100 : 100);
  return `<div class="card"><div class="row between"><div><b>Ratio 1:${S.staff ? r.toFixed(1).replace('.0', '') : '—'}</b> <span class="tiny">state limit 1:${S.limit}</span></div><span class="pill ${over ? 'err' : pct > 85 ? 'warn' : 'ok'}">${over ? 'Over limit' : 'Within limit'}</span></div>
  <div class="ratio"><div style="width:${pct}%;background:${over ? 'var(--err)' : pct > 85 ? 'var(--accent)' : 'var(--ok)'}"></div></div>
  <div class="row between"><span class="tiny">${n} ${n === 1 ? 'child' : 'children'} in room · ${S.staff} staff clocked in</span><span class="row" style="gap:6px"><button class="btn sm sec2" data-a="staff" data-v="-1" aria-label="Staff clock out">− Staff</button><button class="btn sm sec2" data-a="staff" data-v="1" aria-label="Staff clock in">+ Staff</button></span></div>
  ${over ? `<div class="banner err" style="margin:10px 0 0"><span class="ic">⚠</span><div><b>Over the state limit</b>${S.floatAssigned ? `Float teacher ${esc(S.floatAssigned)} is on the way.` : 'The director has been alerted to send a float teacher.'}</div></div>` : ''}</div>`;
}
SCREENS.t_dash = () => {
  const u = S.ui; u.tfil = u.tfil || 'All';
  const pend = S.kids.filter((k) => k.status === 'pending');
  const fil = { All: () => true, Present: (k) => k.status === 'in', Absent: (k) => k.status === 'out', 'Checked out': (k) => k.status === 'gone' }[u.tfil];
  const due = S.meds.filter((m) => m.status === 'accepted');
  return {
    title: S.me.roomName, crumb: `${S.me.staffTitle} · ${TODAY}`,
    body: `${ratioCard()}
    ${pend.map((k) => `<div class="card" style="border:2px solid var(--accent)"><div class="row">${av(k)}<div style="flex:1"><b>${k.name} is arriving</b><div class="tiny">Checked in by parent at ${k.checkin}</div></div><span class="pill warn">New</span></div>
      <dl class="kv" style="margin-top:10px;font-size:13px"><dt>Morning log</dt><dd>${(S.morningByKid || {})[k.id] ? ((ml) => `Woke ${hhmmToLabel(ml.wake)} · ${esc(ml.food)}${ml.notes ? ' · ' + esc(ml.notes) : ''}`)(S.morningByKid[k.id]) : '<span class="pill warn">Not filled in</span>'}</dd>
      <dt>Allergies</dt><dd>${k.allergies.length ? k.allergies.map((a) => `<span class="pill err">${a}</span>`).join(' ') : 'None'}</dd>
      <dt>Meds due</dt><dd>${S.meds.filter((m) => m.kid === k.id).length ? S.meds.filter((m) => m.kid === k.id).map((m) => `${esc(m.name)} ${m.times.join(', ')} <span class="pill warn">Collect from parent</span>`).join('<br>') : 'None'}</dd></dl>
      <div class="btns"><button class="btn" data-a="receive" data-v="${k.id}">Confirm ${k.first} is in the room</button></div></div>`).join('')}
    ${due.length ? `<div class="banner warn tap" data-a="tab" data-v="t_meds"><span class="ic">💊</span><div><b>Doses scheduled today</b>${due.map((m) => `${esc(kid(m.kid).first)}: ${esc(m.name)} at ${m.times.join(', ')}`).join(' · ')}</div></div>` : ''}
    <div class="chips" style="margin-bottom:10px">${['All', 'Present', 'Absent', 'Checked out'].map((c) => `<button class="chip ${u.tfil === c ? 'on' : ''}" data-a="tfil" data-v="${c}">${c}</button>`).join('')}</div>
    <div class="kids">${S.kids.filter(fil).map((k) => `<button class="kid" data-a="go" data-v="t_child:${k.id}"><span class="st" style="background:${{ in: 'var(--ok)', pending: 'var(--accent)', out: '#C9CED4', gone: 'var(--info)' }[k.status]}"></span>${av(k)}${k.first}<small>${{ in: 'Present', pending: 'Arriving', out: 'Absent', gone: 'Gone home' }[k.status]}</small></button>`).join('')}</div>
    <p class="tiny" style="margin-top:10px">● Present ● Arriving ● Absent ● Gone home</p>`,
    help: 'New arrivals appear at the top with their morning log, allergies and meds. Confirm each child once they are in the room. Use + / − Staff when someone clocks in or out.',
    notes: { stories: ['T-E1.US1', 'T-E1.US1.AC1', 'T-E1.US1.AC2', 'T-E1.US3', 'T-E1.US3.AC1', 'T-E1.US3.AC2', 'P-E1.US1.AC2'], h: { H1: 'Live ratio bar and per-child status dots.', H6: 'Allergies and meds are shown on the arrival card, not hidden in a profile.', H8: 'One arrival card with only what is needed at the door.', H2: 'Real-world terms: "in the room", "gone home", "float teacher".' } },
  };
};

SCREENS.t_child = (id) => {
  const k = kid(id); const ev = S.timeline.filter((e) => e.kid === id);
  return {
    title: k.name, crumb: 'Class ›', back: true,
    body: `<div class="card"><div class="row">${av(k, 'lg')}<div><b>${k.name}</b><div class="tiny">${{ in: 'Checked in ' + k.checkin, pending: 'Arriving', out: 'Not checked in', gone: 'Checked out ' + k.checkout }[k.status]}</div><div style="margin-top:4px">${k.allergies.map((a) => `<span class="pill err">Allergy: ${a}</span>`).join(' ')} ${!k.consent ? '<span class="pill warn">No photo consent</span>' : ''}</div></div></div></div>
    ${k.status === 'in' ? `<div class="grid2">${[['😴', 'nap', 'Nap'], ['🧷', 'diaper', 'Diaper'], ['🍽️', 'meal', 'Meal'], ['🙂', 'mood', 'Mood']].map(([em, t, l]) => `<button class="tile" data-a="quickLog" data-v="${id}:${t}"><span class="em">${em}</span><b>${l}</b></button>`).join('')}</div>` : '<div class="banner info"><span class="ic">ℹ️</span><div>Care can only be logged for children who are checked in.</div></div>'}
    <div class="sec">Today</div><div class="card timeline">${ev.length ? ev.map((e) => `<div class="ev"><div class="when">${e.t}</div><div class="dotc">${e.icon}</div><div><div style="font-weight:600">${esc(e.title)}</div><div class="tiny">${esc(e.sub || '')}${e.by ? ' · ' + e.by : ''}</div></div></div>`).join('') : '<div class="empty">No entries yet.</div>'}</div>`,
    help: 'Tap a care type to log it for this child.',
    notes: { stories: ['T-E2.US1.AC1', 'T-E2.US1.AC5'], h: { H7: 'Quick-log tiles skip the child-picking step.', H4: 'Same timeline format the parent sees.' } },
  };
};

SCREENS.t_log = () => {
  const u = S.ui; u.lg = u.lg || { type: null, sel: [] }; const lg = u.lg; const f = S.f;
  const types = [['nap', '😴', 'Nap'], ['diaper', '🧷', 'Diaper'], ['meal', '🍽️', 'Meal'], ['mood', '🙂', 'Mood']];
  let detail = '';
  if (lg.type === 'nap') {
    const running = Object.entries(S.naps);
    detail = `<div class="card"><h3>Nap</h3><div class="muted">One tap to start, one tap to end. Duration is worked out for you.</div>
    ${running.length ? `<div class="sec">Sleeping now</div>${running.map(([id, st]) => `<div class="row between" style="padding:6px 0"><span>${esc(kid(id).first)} · since ${st.label}</span><button class="btn sm" data-a="endNap" data-v="${id}">End nap</button></div>`).join('')}` : ''}
    <div class="btns"><button class="btn" data-a="startNap" ${lg.sel.length ? '' : 'disabled'}>Start nap for ${lg.sel.length || '…'} child${lg.sel.length === 1 ? '' : 'ren'}</button></div></div>`;
  } else if (lg.type === 'diaper') {
    detail = `<div class="card"><h3>Diaper</h3><div class="seg">${['Wet', 'BM', 'Dry'].map((x) => `<button class="${f.dt === x ? 'on' : ''}" data-a="setf" data-k="dt" data-v="${x}">${x}</button>`).join('')}</div><button class="btn" data-a="saveLog" ${lg.sel.length && f.dt ? '' : 'disabled'}>Save diaper change</button></div>`;
  } else if (lg.type === 'meal') {
    detail = `<div class="card"><h3>Lunch</h3><div class="muted">From today's menu: <b>${esc(todayMenu())}</b></div><label class="f">How much was eaten?</label><div class="seg">${['All', 'Most', 'Some', 'None'].map((x) => `<button class="${f.amt === x ? 'on' : ''}" data-a="setf" data-k="amt" data-v="${x}">${x}</button>`).join('')}</div><button class="btn" data-a="saveLog" ${lg.sel.length && f.amt ? '' : 'disabled'}>Save meal</button></div>`;
  } else if (lg.type === 'mood') {
    detail = `<div class="card"><h3>Mood</h3><div class="chips">${['😄 Happy', '😌 Calm', '😴 Tired', '😢 Fussy'].map((x) => `<button class="chip ${f.mood === x ? 'on' : ''}" data-a="setf" data-k="mood" data-v="${x}">${x}</button>`).join('')}</div><div style="margin-top:10px"><button class="btn" data-a="saveLog" ${lg.sel.length && f.mood ? '' : 'disabled'}>Save mood</button></div></div>`;
  }
  return {
    title: 'Log care', crumb: S.me.roomName,
    body: `<div class="sec" style="margin-top:4px">1 · What are you logging?</div>
    <div class="grid2">${types.map(([t, em, l]) => `<button class="tile ${lg.type === t ? 'on' : ''}" data-a="lgType" data-v="${t}"><span class="em">${em}</span><b>${l}</b></button>`).join('')}</div>
    <div class="sec row between"><span>2 · Which children?</span><button class="btn ghost sm" data-a="lgAll">Select all present</button></div>
    <div class="kids">${S.kids.map((k) => `<button class="kid ${lg.sel.includes(k.id) ? 'sel' : ''}" data-a="lgSel" data-v="${k.id}" ${k.status !== 'in' ? 'disabled' : ''}>${av(k, 'sm')}${k.first}${k.status !== 'in' ? '<small>Not checked in</small>' : ''}</button>`).join('')}</div>
    ${lg.type ? `<div class="sec">3 · Details</div>${detail}` : ''}`,
    help: 'Pick a type, pick one or more children, add details and save. The time is added for you. You can undo right after saving.',
    notes: { stories: ['T-E2.US1', 'T-E2.US1.AC1', 'T-E2.US1.AC2', 'T-E2.US1.AC5', 'T-E2.US1.AC3', 'T-E2.US1.AC4'], h: { H7: 'Select several children and save once; nap start/end is one tap.', H5: 'Children not checked in are disabled; Save is off until details are chosen.', H3: 'Undo on the confirmation toast.', H6: 'Today\'s menu item is pre-filled.' } },
  };
};

SCREENS.t_meds = () => {
  const hand = S.meds.filter((m) => m.status === 'handover'); const acc = S.meds.filter((m) => m.status === 'accepted');
  const u = S.ui; u.mc = u.mc || {};
  return {
    title: 'Medication', crumb: S.me.roomName,
    body: `<div class="sec" style="margin-top:4px">Collect at drop-off</div>
    ${hand.length ? hand.map((m) => { const c = u.mc[m.id] || {}; const all = c.a && c.b && c.c; return `<div class="card"><div class="row">${av(kid(m.kid), 'sm')}<b style="flex:1">${esc(m.name)} for ${esc(kid(m.kid).first)}</b></div>
      <div class="cmp" style="margin-top:10px"><div><div class="tiny">Signed consent says</div><b>${esc(m.name)}</b><br>${esc(m.dose)} at ${m.times.join(', ')}<br><span class="tiny">${esc(m.reason)}</span></div><div><div class="tiny">Check the container label</div>Does it show the same name, dose and child?</div></div>
      ${[['a', 'Original labeled pharmacy container'], ['b', `Label shows ${esc(kid(m.kid).name)}`], ['c', `Medicine and dose match the consent (${esc(m.dose)})`]].map(([key, l]) => `<div class="check ${c[key] ? 'on' : ''}" data-a="medCheck" data-v="${m.id}:${key}"><span class="box">${c[key] ? '✓' : ''}</span><div>${l}</div></div>`).join('')}
      <div class="btns"><button class="btn danger" data-a="medReturn" data-v="${m.id}">Doesn't match: return</button><button class="btn" data-a="medAccept" data-v="${m.id}" ${all ? '' : 'disabled'}>Accept & schedule</button></div></div>`; }).join('') : '<div class="card empty"><span class="em">📦</span>No medicine waiting to be collected.</div>'}
    <div class="sec">Doses today</div>
    ${acc.length ? `<div class="card list">${flatMap(acc, (m) => m.times.map((t) => { const d = (m.doses || {})[t]; return `<div class="item"><div class="grow"><div class="t">${t} · ${esc(kid(m.kid).first)}: ${esc(m.name)}</div><div class="tiny">${d ? `Given ${d.at} · ${esc(d.amt)} · ${esc(d.ini)}` : esc(m.dose)}</div></div>${d ? `<span class="pill ok">Given</span><button class="btn sm sec2" data-a="doseOpen" data-v="${m.id}|${t}">Record</button>` : `<button class="btn sm" data-a="doseOpen" data-v="${m.id}|${t}">Record dose</button>`}</div>`; })).join('')}</div>` : '<div class="card empty"><span class="em">💊</span>No doses scheduled yet. Accepted medicine appears here.</div>'}`,
    help: 'Only accept medicine when all three boxes are true. If anything differs, return it to the parent. No dose is scheduled.',
    notes: { stories: ['T-E1.US2', 'T-E1.US2.AC1', 'T-E1.US2.AC2', 'T-E2.US2', 'T-E2.US2.AC1', 'T-E2.US2.AC2', 'P-E1.US2.AC7'], h: { H5: 'Accept stays disabled until every label check is ticked; duplicate doses trigger a warning.', H6: 'Consent details sit beside the label checklist, so nothing is remembered.', H1: 'Each dose shows Given with time and initials.' } },
  };
};

SCREENS.t_pickup = () => {
  const cr = (S.pickupQueue || [])[0]; const k = cr ? kid(cr.kid) : null;
  let body;
  if (!cr) {
    body = `<div class="card empty"><span class="em">🚪</span>No pick-ups waiting.<div class="tiny" style="margin-top:6px">Demo: switch to Parent and start a pick-up for Mia.</div></div>`;
  } else if (cr.stage === 'verify') {
    body = `<div class="banner warn"><span class="ic">🪪</span><div><b>First pick-up: check photo ID</b>${esc(cr.person.name)} has not been verified yet.</div></div>
    <div class="card"><div class="cmp"><div style="text-align:center"><div class="tiny">Profile photo (added by parent)</div><div class="av lg" style="background:${cr.person.color};margin:8px auto">${initials(cr.person.name)}</div><b>${esc(cr.person.name)}</b><div class="tiny">${esc(cr.person.rel)} · ${esc(cr.person.phone || '')}</div></div><div><div class="tiny">Ask for their photo ID and check:</div><ul style="padding-left:16px;margin:6px 0"><li>Face matches the profile photo</li><li>Name matches exactly</li><li>ID is not expired</li></ul></div></div>
    <div class="btns"><button class="btn danger" data-a="idNo">Doesn't match</button><button class="btn" data-a="idYes">ID matches: verify</button></div></div>`;
  } else {
    const take = cr.kid === MID() ? S.supplies.filter((s) => s.kind === 'take') : [];
    body = `<div class="card"><div class="row">${av(k)}<div style="flex:1"><b>${k.name}</b><div class="tiny">Picked up by ${esc(cr.person.name)} (${esc(cr.person.rel)})</div></div><span class="pill ok">✓ Verified</span></div>
    <div class="sec">Hand over</div>
    ${take.map((s) => `<div class="check ${s.handed ? 'on' : ''}" data-a="handItem" data-v="${s.id}"><span class="box">${s.handed ? '✓' : ''}</span><div>${esc(s.label)}</div></div>`).join('')}
    <div class="check on" style="cursor:default"><span class="box">✓</span><div>Incident reports signed</div></div>
    <button class="btn" data-a="handover" style="margin-top:8px">Hand over ${k.first} & check out</button></div>`;
  }
  return {
    title: 'Pick-up', crumb: S.me.roomName, body,
    help: 'Already-verified people go straight to hand-over. For first-timers, check photo ID against the profile. If it doesn\'t match, keep the child and the director is alerted.',
    notes: { stories: ['T-E6.US1', 'T-E6.US1.AC1', 'T-E6.US1.AC3', 'T-E6.US1.AC2', 'T-E6.US2', 'T-E6.US2.AC1', 'P-E3.US2.AC2', 'T-E4.US2.AC1'], h: { H6: 'Profile photo and ID checklist side by side.', H5: 'Release requires an explicit verify step and a confirm dialog.', H2: 'Mirrors the real door hand-over: ID, belongings, child.', H1: 'Verified badge and checklist ticks.' } },
  };
};

SCREENS.t_more = () => ({
  title: 'More', crumb: S.me.roomName,
  body: `<div class="grid2"><button class="tile" data-a="go" data-v="t_incident"><span class="em">🩹</span><b>Whoops Report</b><span class="tiny">After first aid</span></button><button class="tile" data-a="go" data-v="t_photo"><span class="em">📷</span><b>Share photo</b><span class="tiny">Tag children</span></button><button class="tile" data-a="go" data-v="t_supply"><span class="em">🧺</span><b>Flag supplies</b><span class="tiny">Bring / take home</span></button><button class="tile" data-a="signout"><span class="em">🔁</span><b>Switch account</b><span class="tiny">Demo log-ins</span></button></div>
  <div class="sec">Recent reports</div><div class="card list">${S.incidents.length ? '' : '<div class="empty">No reports yet.</div>'}${S.incidents.map((w) => `<div class="item"><div class="grow"><div class="t">${esc(kid(w.kid).first)}: ${esc(w.location)}</div><div class="tiny">${w.time}</div></div><span class="pill ${w.signedAt ? 'ok' : 'info'}">${w.signedAt ? 'Signed ' + w.signedAt : w.status + ' ' + w.sentAt}</span></div>`).join('')}</div>`,
  help: 'Less frequent tasks live here.',
  notes: { stories: ['T-E5.US2 (status)'], h: { H8: 'Rare tasks are kept off the main tabs.', H1: 'Sent / Signed status for each report.' } },
});

SCREENS.t_incident = () => {
  const f = S.f; const e = S.errs || {};
  if (!f.kid) Object.assign(f, { kid: '', time: nowHHMM(), location: '', desc: '', treat: '', wit: '', photo: false, serious: false });
  const errCount = Object.keys(e).length;
  return {
    title: 'Whoops Report', crumb: 'More ›', back: true,
    body: `${errCount ? `<div class="banner err"><span class="ic">⚠</span><div><b>${errCount} required field${errCount > 1 ? 's' : ''} missing</b>The report is not saved until they're filled in. They're highlighted below.</div></div>` : ''}
    <div class="card">
      <label class="f" style="margin-top:0">Child <span class="req">*</span></label>
      <div class="chips">${S.kids.filter((k) => k.status === 'in').map((k) => `<button class="chip ${f.kid === k.id ? 'on' : ''}" data-a="setf" data-k="kid" data-v="${k.id}">${k.first}</button>`).join('')}</div>${e.kid ? `<div class="err-t">⚠ ${esc(e.kid)}</div>` : ''}
      <label class="f">Time <span class="req">*</span></label><input type="time" class="in ${e.time ? 'bad' : ''}" data-f="time" value="${esc(f.time)}"/>
      <label class="f">Location <span class="req">*</span></label><div class="chips">${['Classroom', 'Playground', 'Nap room', 'Bathroom', 'Hallway'].map((x) => `<button class="chip ${f.location === x ? 'on' : ''}" data-a="setf" data-k="location" data-v="${x}">${x}</button>`).join('')}</div>${e.location ? `<div class="err-t">⚠ ${esc(e.location)}</div>` : ''}
      <label class="f">What happened <span class="req">*</span></label><textarea class="in ${e.desc ? 'bad' : ''}" data-f="desc" placeholder="Facts only, e.g., Fell off the bench and bumped forehead">${esc(f.desc)}</textarea>${e.desc ? `<div class="err-t">⚠ ${esc(e.desc)}</div>` : ''}
      <label class="f">Treatment given <span class="req">*</span></label><div class="chips" style="margin-bottom:6px">${['Cleaned', 'Bandaged', 'Ice pack', 'Comforted'].map((x) => `<button class="chip" data-a="addTreat" data-v="${x}">+ ${x}</button>`).join('')}</div><textarea class="in ${e.treat ? 'bad' : ''}" data-f="treat">${esc(f.treat)}</textarea>${e.treat ? `<div class="err-t">⚠ ${esc(e.treat)}</div>` : ''}
      <label class="f">Witnesses <span class="req">*</span></label><input class="in ${e.wit ? 'bad' : ''}" data-f="wit" value="${esc(f.wit)}" placeholder="e.g., Mr. Okafor"/>${e.wit ? `<div class="err-t">⚠ ${esc(e.wit)}</div>` : ''}
      <label class="f">Photo of treated injury</label><button class="btn sec2" data-a="setf" data-k="photo" data-v="${f.photo ? '' : '1'}">${f.photo ? '✓ Photo attached (tap to remove)' : '📷 Attach photo (optional)'}</button>
      <div class="item" style="display:flex;gap:10px;align-items:center;margin-top:14px"><div style="flex:1"><b>Needs medical care</b><div class="tiny">Marks the report serious and sends an urgent alert to the director.</div></div><button class="switch ${f.serious ? 'on' : ''}" data-a="setf" data-k="serious" data-v="${f.serious ? '' : '1'}"></button></div>
    </div>
    <button class="btn" data-a="submitIncident">Review & send to parents</button>`,
    help: 'Fill in every field marked *. Stick to facts. Parents get the report the moment you send it. Turn on "Needs medical care" for anything beyond first aid.',
    notes: { stories: ['T-E5.US1', 'T-E5.US1.AC1', 'T-E5.US1.AC2', 'T-E5.US1.AC3', 'T-E5.US1.AC4'], h: { H9: 'Error summary at the top plus a message on each missing field.', H5: 'Review-and-confirm step before sending.', H6: 'Location and treatment chips.', H2: 'Uses the center\'s own "Whoops Report" name.' } },
  };
};

SCREENS.t_photo = () => {
  const f = S.f; if (!f.tags) f.tags = [];
  const blocked = f.tags.filter((id) => !kid(id).consent);
  return {
    title: 'Share photo', crumb: 'More ›', back: true,
    body: `<div class="photo" style="height:200px">📷 Painting at the art table${f.cropped ? ' (cropped)' : ''}</div>
    <div class="sec">Tag children in this photo</div>
    <div class="kids">${S.kids.filter((k) => k.status === 'in').map((k) => `<button class="kid ${f.tags.includes(k.id) ? 'sel' : ''}" data-a="tag" data-v="${k.id}">${av(k, 'sm')}${k.first}${!k.consent ? '<small>No consent</small>' : ''}</button>`).join('')}</div>
    ${blocked.length ? `<div class="banner err" style="margin-top:12px"><span class="ic">🚫</span><div><b>Can't share: no photo consent</b>${blocked.map((id) => kid(id).first).join(', ')}'s family hasn't given photo consent. Retake the photo, or crop ${blocked.length > 1 ? 'them' : kid(blocked[0]).first} out and untag.<div class="btns"><button class="btn sm sec2" data-a="cropOut">Crop out & untag</button><button class="btn sm sec2" data-a="go" data-v="t_photo">Retake</button></div></div></div>` : ''}
    <button class="btn" style="margin-top:12px" data-a="sharePhoto" ${f.tags.length && !blocked.length ? '' : 'disabled'}>Share to ${f.tags.length || '…'} famil${f.tags.length === 1 ? 'y' : 'ies'}</button>
    <div class="lock">🔒 Photos stay inside LittleSteps. They are not saved to your phone's camera roll.</div>`,
    help: 'Tag every child you can see. If any tagged child has no consent, sharing is blocked until you crop or retake.',
    notes: { stories: ['T-E3.US1.AC3 (MH)', 'T-E3.US1.AC5 (MH)', 'P-E4.US3.AC2', 'T-E3.US1.AC1'], h: { H5: 'Share is disabled while a no-consent child is tagged.', H9: 'Names who lacks consent and offers crop or retake.', H1: '"No consent" labels on the child chips.' } },
  };
};

SCREENS.t_supply = () => {
  const f = S.f;
  return {
    title: 'Flag supplies', crumb: 'More ›', back: true,
    body: `<div class="card"><b>For ${esc(mia().first)}</b><div class="chips" style="margin-top:8px">${['Diapers', 'Wipes', 'Bibs', 'Spare clothes', 'Sunscreen'].map((x) => `<button class="chip" data-a="flag" data-v="bring:${x}">Low: ${x}</button>`).join('')}${['Wet clothes', 'Art project', 'Blanket'].map((x) => `<button class="chip" data-a="flag" data-v="take:${x}">Send home: ${x}</button>`).join('')}</div></div>
    <div class="card list">${S.supplies.map((s) => `<div class="item"><div class="grow"><div class="t">${esc(s.label)}</div><div class="tiny">${s.kind === 'bring' ? 'Bring tomorrow · reminder tonight' : 'On pick-up checklist'}</div></div></div>`).join('')}</div>`,
    help: 'Flags appear on the parent\'s pick-up checklist.',
    notes: { stories: ['T-E4.US1 (SH)', 'T-E4.US2 (SH)', 'feeds P-E3.US3.AC1'], h: { H7: 'One-tap flags.' } },
  };
};

/* ===================== DIRECTOR ===================== */
SCREENS.d_alerts = () => {
  const open = S.alerts.filter((a) => !a.resolved); const done = S.alerts.filter((a) => a.resolved);
  const card = (a) => {
    let act = '';
    if (a.kind === 'ratio') act = `<label class="f">Assign float teacher</label><div class="chips">${['Mr. Hale (Butterflies)', 'Ms. Diaz (Office)', 'Ms. Park (Float)'].filter((x) => !(a.room && x.indexOf('(' + a.room.split(' ')[0] + ')') >= 0)).map((x) => `<button class="chip" data-a="assignFloat" data-v="${a.id}|${x}">${x}</button>`).join('')}</div>`;
    if (a.kind === 'injury') act = `${a.report ? `<div class="tiny" style="margin:6px 0">Whoops Report: ${esc(a.report)}</div>` : ''}
      <div class="sec" style="margin-top:10px">Call parents</div>${a.call ? `<div class="pill ${a.call === 'Reached' ? 'ok' : 'warn'}">${a.call === 'Reached' ? '✓ Parents reached ' + a.callAt : 'No answer ' + a.callAt}</div>` : `<div class="btns"><button class="btn sm" data-a="injCall" data-v="${a.id}|Reached">📞 Reached parents</button><button class="btn sm sec2" data-a="injCall" data-v="${a.id}|No answer">No answer</button></div>`}
      ${a.call === 'No answer' ? `<div class="banner warn" style="margin-top:8px"><span class="ic">📇</span><div style="flex:1"><b>Call the family's other contacts</b>${(a.callList || []).length ? a.callList.map((c, i) => (i + 1) + '. ' + esc(c)).join('<br>') : 'No other guardians or contacts on file.'}${a.ec ? '<div class="pill ok" style="margin-top:6px">✓ Emergency contact reached</div>' : '<div style="margin-top:6px"><button class="btn sm" data-a="injEC" data-v="' + a.id + '">Log: contact reached</button></div>'}</div></div>` : ''}
      <label class="f">State report filed on</label><input type="date" class="in" data-alert="${a.id}" value="${esc(a.filed)}"/>
      <div class="btns"><button class="btn sm" data-a="resolve" data-v="${a.id}" ${(a.call === 'Reached' || a.ec) && a.filed ? '' : 'disabled'}>Close alert</button></div>
      ${!((a.call === 'Reached' || a.ec) && a.filed) ? '<div class="tiny">Log the call and the filing date to close.</div>' : ''}`;
    if (a.kind === 'pickup') act = `<div class="banner info" style="margin:8px 0 0"><span class="ic">🧒</span><div>The child is staying in care in the ${esc(a.room)}.</div></div><div class="btns"><button class="btn sm" data-a="pickCall" data-v="${a.id}">📞 Call ${a.parent ? esc(a.parent.name) + (a.parent.phone ? ' · ' + esc(a.parent.phone) : '') : 'the parents'}</button><button class="btn sm sec2" data-a="resolve" data-v="${a.id}" ${a.called ? '' : 'disabled'}>Close alert</button></div>`;
    return `<div class="card" style="border-left:5px solid ${a.level === 'urgent' ? 'var(--err)' : 'var(--accent)'}"><div class="row between"><span class="pill ${a.level === 'urgent' ? 'err' : 'warn'}">${{ ratio: 'Ratio', injury: 'Serious injury', pickup: 'Pick-up' }[a.kind]}</span><span class="tiny">${a.at}</span></div><h3 style="margin-top:8px">${esc(a.title)}</h3><div class="muted">${esc(a.body)}</div>${act}</div>`;
  };
  return {
    title: 'Alerts', crumb: `${S.me.name.replace('Dr. Grace Kim', 'Dr. Kim')} · Director · ${TODAY}`,
    body: `${open.length ? open.map(card).join('') : '<div class="card empty"><span class="em">✅</span>No open safety alerts.</div>'}
    ${done.length ? `<div class="sec">Resolved today</div><div class="card list">${done.map((a) => `<div class="item"><div class="grow"><div class="t">${esc(a.title)}</div><div class="tiny">${esc(a.note || 'Closed')}</div></div><span class="pill ok">Closed</span></div>`).join('')}</div>` : ''}`,
    help: 'Urgent alerts (red) need action now. Each alert shows the steps to log before it can be closed.',
    notes: { stories: ['A-E5.US1', 'A-E5.US1.AC1', 'A-E5.US2', 'A-E5.US2.AC1', 'A-E5.US2.AC2', 'A-E5.US3', 'A-E5.US3.AC1'], h: { H1: 'Open vs resolved, with times.', H5: 'An alert can\'t be closed until the call and filing date are logged.', H6: 'Emergency contacts appear right in the alert when parents can\'t be reached.', H4: 'Red left border = urgent, same as other red states in the app.' } },
  };
};

SCREENS.d_post = () => {
  const f = S.f; const e = S.errs || {};
  if (!f.type) Object.assign(f, { type: 'Announcement', aud: 'All families', title: '', body: '', date: ISO_TODAY });
  return {
    title: 'New post', crumb: 'Admin portal',
    body: `<div class="seg">${['Announcement', 'Closure'].map((x) => `<button class="${f.type === x ? 'on' : ''}" data-a="setf" data-k="type" data-v="${x}">${x}</button>`).join('')}</div>
    <div class="card">
      <label class="f" style="margin-top:0">Send to <span class="req">*</span></label><div class="chips">${['All families', 'Sunflowers Room', 'Butterflies Room', 'Ladybugs Room'].map((x) => `<button class="chip ${f.aud === x ? 'on' : ''}" data-a="setf" data-k="aud" data-v="${x}">${x}</button>`).join('')}</div>
      <div class="help-t">${(S.audienceCounts || {})[f.aud] || 0} families will get a notice right away.</div>
      ${f.type === 'Closure' ? `<label class="f">Closure date <span class="req">*</span></label><input type="date" class="in" data-f="date" value="${esc(f.date)}"/><div class="help-t">Check-in is turned off for everyone on this date.</div>` : ''}
      <label class="f">Title <span class="req">*</span></label><input class="in ${e.title ? 'bad' : ''}" data-f="title" value="${esc(f.title)}" placeholder="${f.type === 'Closure' ? 'e.g., Closed Monday for staff training' : 'e.g., Pajama day Friday'}"/>${e.title ? `<div class="err-t">⚠ ${esc(e.title)}</div>` : ''}
      <label class="f">Message</label><textarea class="in" data-f="body">${esc(f.body)}</textarea>
    </div>
    <div class="sec">Preview</div><div class="card"><span class="pill ${f.type === 'Closure' ? 'err' : 'info'}">${f.type}</span><h3 style="margin-top:8px">${esc(f.title || 'Title')}</h3><div class="muted">${esc(f.body || 'Message')}</div></div>
    <button class="btn" data-a="publish">Publish…</button>`,
    help: 'Choose who should get it before you write. Closures block check-in on that date. A preview shows what parents will see.',
    notes: { stories: ['A-E1.US1', 'A-E1.US1.AC1', 'A-E1.US3', 'A-E1.US3.AC1', 'P-E6.US1.AC1'], h: { H5: 'Audience chosen first, with family count and a confirm dialog.', H1: 'Live preview of the parent view.', H2: '"Closure" and "Announcement" match how the center talks.' } },
  };
};

SCREENS.d_billing = () => {
  const tot = S.families.reduce((s, x) => s + x.due, 0); const paid = S.families.reduce((s, x) => s + Math.min(x.paid, x.due), 0);
  return {
    title: 'Billing', crumb: (S.tuition && S.tuition.month) || '',
    body: `<div class="card"><div class="row between"><b>Invoices run automatically</b><span class="pill ok">✓ ${esc((S.tuition && S.tuition.notice) || '')}, 6:00 AM</span></div><div class="tiny" style="margin-top:6px">${S.families.length} invoices created · "Tuition due" notice sent to all families · late fee after ${esc((S.tuition && S.tuition.graceEnd) || '')}</div>
    <div class="ratio"><div style="width:${(paid / tot) * 100}%;background:var(--ok)"></div></div><div class="tiny">$${paid.toLocaleString()} of $${tot.toLocaleString()} collected</div></div>
    <div class="card list">${S.families.map((x) => { const bal = Math.max(0, x.due - x.paid); return `<div class="item"><div class="grow"><div class="t">${x.name}</div><div class="tiny">${x.child} · Balance ${money(bal)}${x.lateFee ? ' · incl. ' + money(x.lateFee) + ' late fee' : ''}</div></div>${bal > 0.001 ? `<button class="btn sm ${x.status === 'Overdue' ? 'danger' : ''}" data-a="payOpen" data-v="${x.id}">Record payment</button>` : '<span class="pill ok">Paid</span>'}</div>`; }).join('')}</div>`,
    help: 'Invoices and due notices go out on the 1st by themselves. Record cash or check payments here; card payments update on their own.',
    notes: { stories: ['A-E4.US1', 'A-E4.US1.AC1', 'A-E4.US1.AC2'], h: { H1: 'Shows when the automatic run happened and collection progress.', H8: 'Only balances and one action per row.' } },
  };
};

SCREENS.d_records = () => {
  const u = S.ui; u.rec = u.rec || 'Enrollment'; const f = S.f;
  let body = '';
  if (u.rec === 'Enrollment') {
    const en = S.enrollment; const mk = mia();
    body = `<div class="card"><div class="row">${av(mk, 'lg')}<div><b>${esc(mk.name)}</b><div class="tiny">Born ${esc(en.dob)} · ${esc(en.room)}</div></div></div>
    <dl class="kv" style="margin-top:12px"><dt>Allergies</dt><dd>${mk.allergies.map((a) => `<span class="pill err">${esc(a)}</span>`).join(' ') || 'None'}</dd><dt>Medical notes</dt><dd>${esc(en.medical || '—')}</dd><dt>Emergency</dt><dd>${en.emergency.map(esc).join('<br>')}</dd><dt>Photo consent</dt><dd>${S.mediaConsent ? '<span class="pill ok">Given</span>' : '<span class="pill warn">Withdrawn</span>'}</dd>
    <dt>Guardians</dt><dd>${en.guardians.map((g) => `${esc(g.name)} (${esc(g.rel.toLowerCase())})${g.restriction ? ' <span class="pill err">Court order: no pick-up</span>' : ''}`).join('<br>')}</dd><dt>Teachers</dt><dd>${en.teachers.map(esc).join(', ')}</dd></dl></div>
    <div class="sec">Children</div><div class="card list">${S.kids.filter((k) => k.id !== MID()).map((k) => `<div class="item">${av(k, 'sm')}<div class="grow"><div class="t">${k.name}</div><div class="tiny">${esc(k.room)} · ${{ in: 'Present', pending: 'Arriving', out: 'Not in today', gone: 'Gone home' }[k.status]}${k.allergies.length ? ' · Allergy: ' + k.allergies.join(', ') : ''}${!k.consent ? ' · No photo consent' : ''}</div></div>›</div>`).join('')}</div>`;
  } else if (u.rec === 'Access') {
    body = `<div class="banner info"><span class="ic">🔐</span><div>Parents see only their own children. Teachers see only their room. Directors see everything.</div></div>
    <div class="card list">${S.users.map((x) => `<div class="item"><div class="grow"><div class="t">${x.name} <span class="pill ${x.role === 'Director' ? 'info' : ''}">${x.role}</span></div><div class="tiny">${x.active ? 'Can see: ' + x.scope : 'Deactivated: no access'}</div></div><button class="switch ${x.active ? 'on' : ''}" data-a="userToggle" data-v="${x.id}" aria-label="Account active"></button></div>`).join('')}</div>`;
  } else if (u.rec === 'Demo') {
    const off = S.demo.offsetDays; const T = S.tuition || {};
    body = `<div class="banner info"><span class="ic">🧪</span><div><b>Demo tools</b>Everything in this app runs on the phone: an SQLite database seeded with Mia's day, and the business rules in the service layer. No server needed.</div></div>
    <div class="card"><h3>Demo clock</h3><div class="muted">Today is <b>${esc(TODAY)}</b>${off ? ` (moved ${off} day${off > 1 ? 's' : ''} ahead)` : ''}. Move the date to see time-based rules, such as the tuition late fee after ${esc(T.graceEnd || 'the 10th')}.</div>
      <div class="btns"><button class="btn sm sec2" data-a="clockJump" data-v="0" ${off ? '' : 'disabled'}>Back to today</button><button class="btn sm" data-a="clockJump" data-v="grace">Jump past grace period</button></div>
      <div class="tiny" style="margin-top:6px">Moving the date starts a new day: children start as not checked in.</div></div>
    <div class="card"><h3>Start over</h3><div class="muted">Reset the database to the start of Mia's demo day.</div><div class="btns"><button class="btn sm danger" data-a="resetDemo">Reset demo data</button><button class="btn sm sec2" data-a="signout">Switch account</button></div></div>`;
  } else {
    if (!f.rtype) Object.assign(f, { rtype: 'Attendance', room: 'All rooms', child: 'All children', from: ISO_TODAY.slice(0, 8) + '01', to: ISO_TODAY });
    let rows = [];
    try { rows = Api.call('admin.report', { type: f.rtype, from: f.from, to: f.to, room: f.room, child: f.child }); } catch (e) { rows = []; }
    body = `<div class="card"><label class="f" style="margin-top:0">Report</label><div class="chips">${['Attendance', 'Ratio', 'Medication', 'Incidents'].map((x) => `<button class="chip ${f.rtype === x ? 'on' : ''}" data-a="setf" data-k="rtype" data-v="${x}">${x}</button>`).join('')}</div>
    <div class="grid2" style="margin-top:6px"><div><label class="f">From</label><input type="date" class="in" data-f="from" value="${f.from}"/></div><div><label class="f">To</label><input type="date" class="in" data-f="to" value="${f.to}"/></div></div>
    <label class="f">Classroom</label><div class="chips">${['All rooms', ...(S.rooms || [])].map((x) => `<button class="chip ${f.room === x ? 'on' : ''}" data-a="setf" data-k="room" data-v="${x}">${x}</button>`).join('')}</div>
    <label class="f">Child</label><select class="in" data-f="child">${['All children', ...S.kids.map((k) => k.name)].map((x) => `<option ${f.child === x ? 'selected' : ''}>${x}</option>`).join('')}</select></div>
    <div class="card list">${rows.length ? rows.map((r) => `<div class="item" style="font-size:13px">${r.map((c, i) => `<div style="${i === 1 ? 'flex:1;font-weight:600' : 'width:70px'}">${esc(c)}</div>`).join('')}</div>`).join('') : '<div class="empty">No records for these filters.</div>'}</div>
    <button class="btn" data-a="exportPdf">Export PDF</button>
    <div class="lock">🔒 Records are kept for the state retention period and can't be deleted before it ends.</div>`;
  }
  return {
    title: 'Records', crumb: 'Admin portal',
    body: `<div class="seg">${['Enrollment', 'Access', 'Reports', 'Demo'].map((x) => `<button class="${u.rec === x ? 'on' : ''}" data-a="rec" data-v="${x}">${x}</button>`).join('')}</div>${body}`,
    help: 'Enrollment holds each child\'s safety info. Access controls who sees what. Reports are for licensing inspections and export to PDF.',
    notes: { stories: ['A-E6.US1', 'A-E6.US1.AC1', 'A-E6.US1.AC2', 'A-E6.US1.AC3', 'A-E6.US1.AC4', 'A-E6.US2', 'A-E6.US2.AC1', 'A-E6.US2.AC2'], h: { H1: 'Account state shown as "Can see…" or "Deactivated".', H5: 'Deactivating asks for confirmation; records can\'t be deleted.', H4: 'Same filter chips as the rest of the app.', H8: 'Three clear sections instead of one long admin page.' } },
  };
};

// ---------- tabs ----------
const TABS = {
  parent: [['p_home', 'Home', I.home], ['p_timeline', "Mia's day", I.clock], ['p_inbox', 'Inbox', I.bell, () => unsignedFor(MID()).length], ['p_profile', 'Profile', I.user]],
  teacher: [['t_dash', 'Class', I.users, () => S.kids.filter((k) => k.status === 'pending').length], ['t_log', 'Log', I.pen], ['t_meds', 'Meds', I.pill, () => S.meds.filter((m) => m.status === 'handover').length], ['t_pickup', 'Pick-up', I.door, () => (S.pickupQueue || []).length], ['t_more', 'More', I.more]],
  director: [['d_alerts', 'Alerts', I.alert, openAlerts], ['d_post', 'Post', I.mega], ['d_billing', 'Billing', I.card], ['d_records', 'Records', I.file]],
};
// ---------- sign-in ----------
const DEFAULT_ACCOUNT = { parent: 1, teacher: 3, director: 6 };
function pinTries() { try { return Api.call('checkin.pinTries'); } catch (e) { return 3; } }
function loginScreen() {
  const icon = { Parent: '👪', Teacher: '🍎', Director: '🏫' };
  return {
    title: 'Choose a demo account', crumb: 'LittleSteps Daycare Connect',
    body: `<div class="card"><div class="row"><div class="av lg" style="background:var(--brand)">LS</div><div><b>Welcome to LittleSteps</b><div class="tiny">A working demo: every tap runs real rules on an on-device database.</div></div></div></div>
    <div class="sec">Sign in as</div>
    <div class="card list">${(S.accounts || []).map((u) => `<div class="item tap" data-a="login" data-v="${u.id}"><div style="font-size:24px">${icon[u.role] || '👤'}</div><div class="grow"><div class="t">${esc(u.name)} <span class="pill ${u.role === 'Director' ? 'info' : ''}">${u.role}</span></div><div class="tiny">${u.active ? esc(u.scope) : 'Deactivated by the director: can\'t sign in'}</div></div>${u.active ? '›' : '<span class="pill err">Off</span>'}</div>`).join('')}</div>
    <div class="banner info"><span class="ic">💡</span><div><b>Suggested walkthrough</b>Maria checks Mia in → Ms. Rivera confirms, logs care, records a dose → Maria signs the Whoops Report and starts pick-up → Ms. Rivera hands Mia over → Dr. Kim handles alerts and billing. Use the bar at the top to switch roles quickly.</div></div>
    <button class="btn sec2" data-a="resetDemo">Reset demo data</button>`,
    help: 'Pick any account. Parents only see their own child, teachers only their room, and the director sees everything.',
    notes: { stories: ['A-E6.US2 (role-based access)'], h: { H6: 'Accounts are listed with their role and what they can see.', H1: 'Deactivated accounts are shown as Off.' } },
  };
}

// ---------- render ----------
let lastScreen = null;
function render() {
  document.querySelectorAll('#roles button[data-v]').forEach((b) => b.classList.toggle('on', !!S.me && b.dataset.v === S.role));
  let s; let name = 'login';
  if (!S.me) { s = loginScreen(); } else {
    const key = cur(); const parts = key.split(':'); name = parts[0];
    s = SCREENS[name](parts[1]);
    lastScreen = key;
  }
  $('hdr').innerHTML = `${s.back ? `<button class="iconbtn" data-a="back" aria-label="Back">${I.back}</button>` : ''}<h1><span class="crumb">${esc(s.crumb || '')}</span>${esc(s.title)}</h1><button class="iconbtn" data-a="help" aria-label="Help">${I.help}</button>`;
  $('body').innerHTML = s.body;
  if (S.me) {
    const root = S.stack[S.role][0];
    $('tabs').style.display = '';
    $('tabs').innerHTML = TABS[S.role].map(([id, l, ic, badge]) => { const n = badge ? badge() : 0; return `<button class="${root === id ? 'on' : ''}" data-a="tab" data-v="${id}">${ic}<span>${l}</span>${n ? `<span class="dot">${n}</span>` : ''}</button>`; }).join('');
  } else { $('tabs').innerHTML = ''; $('tabs').style.display = 'none'; }
  S.curHelp = s.help;
  const n = s.notes || { stories: [], h: {} };
  $('notes').innerHTML = `<h2>${esc(s.title)}</h2><div class="tiny">${S.me ? { parent: 'Parent / pick-up person', teacher: 'Teacher', director: 'Director / admin' }[S.role] + ' app · ' : ''}screen <code>${name}</code></div>
  <h4>Stories & ACs covered</h4>${n.stories.length ? n.stories.map((x) => `<span class="tag">${esc(x)}</span>`).join('') : '<span class="tiny">—</span>'}
  <h4>Nielsen heuristics shown</h4><ul>${Object.entries(n.h).map(([k, v]) => `<li><b>${k} ${H[k]}:</b> ${esc(v)}</li>`).join('')}<li><b>H10 ${H.H10}:</b> the ? button opens tips for this screen.</li></ul>
  <h4>Try it</h4><div class="tiny">Parent: morning log → medication → check in. Teacher: confirm arrival → accept medicine → log nap/meal → record dose. Parent: sign the Whoops Report, start pick-up. Teacher: verify & hand over. Director: alerts, posts, billing, records.</div>
  <h4>Layers</h4><div class="tiny">This screen (UI) → Api.call → ApiRouter → service rules → repositories → SQLite.</div>`;
  renderLayer();
  $('clock').textContent = nowT().replace(/ (AM|PM)/, '');
}
function renderLayer() {
  let h = '';
  if (S.modal) h += `<div class="overlay" data-a="${S.modal.sticky ? '' : 'closeModal'}"><div class="sheet" data-stop="1"><div class="grab"></div>${S.modal.html}</div></div>`;
  if (S.toast) h += `<div class="toast" role="status"><span class="grow">${esc(S.toast.msg)}</span>${S.toast.undo ? '<button data-a="undo">Undo</button>' : ''}</div>`;
  $('layer').innerHTML = h;
}

// ---------- actions (each one calls the service layer) ----------
const signModal = (title, text, action, v, cancel) => `<h2>${title}</h2><p class="muted">${text}</p><label class="f">Type your full name to sign</label><input class="in" id="signName" placeholder="${esc(S.me.name)}"/><div class="err-t" id="signErr" style="display:none">⚠ Type your first and last name.</div><div class="btns"><button class="btn sec2" data-a="closeModal">${cancel}</button><button class="btn" data-a="${action}" data-v="${v || ''}">Sign</button></div>`;
const A = {
  role: (v) => { if (!S.me || S.role !== v) A.login(DEFAULT_ACCOUNT[v]); },
  login: (v) => run('auth.login', { userId: Number(v) }, { then: () => { S.f = {}; S.errs = {}; S.ui = {}; S.modal = null; } }),
  signout: () => run('auth.logout', {}, { then: () => { S.modal = null; S.ui = {}; } }),
  resetDemo: () => modal({ html: `<h2>Reset demo data?</h2><p class="muted">The database goes back to the start of Mia's demo day. Everything entered so far is cleared.</p><div class="btns"><button class="btn sec2" data-a="closeModal">Keep my data</button><button class="btn danger" data-a="doReset">Reset</button></div>` }),
  doReset: () => run('demo.reset', {}, { ok: 'Demo data reset', then: () => { S.modal = null; S.ui = {}; S.f = {}; S.stack = { parent: ['p_home'], teacher: ['t_dash'], director: ['d_alerts'] }; } }),
  tab: (v) => go(v, true),
  go: (v) => go(v), back, closeModal,
  help: () => modal({ html: `<h2>How this screen works</h2><p class="muted">${esc(S.curHelp || '')}</p><p class="tiny">Need more help? Call the front desk at (310) 555-0100 or open the Help Center in Profile.</p><button class="btn" data-a="closeModal">Got it</button>` }),
  undo: () => { const u = S.toast && S.toast.undo; S.toast = null; if (u) u(); render(); },
  setf: (v, el) => { const k = el.dataset.k; S.f[k] = v === '' ? false : v; if (S.errs) delete S.errs[k]; render(); },
  callCenter: () => toast('Demo: this would call the front desk at (310) 555-0100.'),

  // parent
  saveMorning: () => {
    const f = S.f; const prev = S.morning;
    run('checkin.morningLog', { childId: MID(), wake: f.wake || '', food: f.food || '', notes: f.notes || '' }, {
      then: () => { S.stack.parent.pop(); },
      ok: 'Morning log saved',
      undo: () => (prev ? quiet('checkin.morningLog', Object.assign({ childId: MID() }, prev)) : quiet('checkin.clearMorningLog', { childId: MID() })),
    });
  },
  toggleTime: (v) => { const t = S.f.times; const i = t.indexOf(v); i >= 0 ? t.splice(i, 1) : t.push(v); delete (S.errs || {}).times; render(); },
  saveMed: () => {
    const f = S.f; const args = { childId: MID(), name: f.name || '', dose: f.dose || '', times: f.times || [], reason: f.reason || '' };
    run('meds.add', args, {
      ok: 'Medicine saved. Hand it to the teacher at drop-off.', then: () => { S.f = { times: [] }; },
      onErr: (e) => {
        if (e.code !== 'CONSENT_REQUIRED') return false;
        A._pendingMed = args;
        modal({ sticky: true, html: signModal('Medication consent', `I authorize LittleSteps staff to give <b>${esc(args.name)}</b>, <b>${esc(args.dose)}</b>, at <b>${args.times.join(', ')}</b> to ${esc(mia().name)} for ${esc(args.reason)}. The medicine will be in its original labeled container.`, 'signConsent', '', 'Cancel').replace('>Sign<', '>Sign & save<') });
        return true;
      },
    });
  },
  signConsent: () => {
    const n = $('signName').value.trim();
    run('meds.add', Object.assign({}, A._pendingMed, { signature: n }), {
      ok: 'Consent signed and medicine saved. Hand it to the teacher at drop-off.', then: () => { S.f = { times: [] }; S.modal = null; },
      onErr: (e) => { if (e.code === 'SIGNATURE') { $('signErr').style.display = 'flex'; return true; } S.modal = null; return false; },
    });
  },
  ciMode: (v) => { S.ui.ci.mode = v; S.ui.ci.err = ''; render(); },
  ciScan: (v) => A._checkin('QR', null, v !== 'away'),
  ciPin: () => { const pin = [...document.querySelectorAll('[data-pin]')].map((i) => i.value).join(''); A._checkin('PIN', pin, true); },
  _checkin: (method, pin, atCenter) => {
    const done = () => run('checkin.checkIn', { childId: MID(), method, pin, atCenter }, {
      ok: `Checked in. ${S.me.leadTeacher} has been notified.`, then: () => { S.ui.ci = null; S.modal = null; },
      onErr: (e) => { S.modal = null; if (!S.ui.ci) S.ui.ci = { mode: method.toLowerCase(), err: '', tries: 3 }; S.ui.ci.err = e.message; S.ui.ci.tries = pinTries(); refresh(); render(); return true; },
    });
    if (!S.morning && atCenter && !S.closureToday) { A._afterLog = done; return modal({ html: `<h2>No morning log yet</h2><p class="muted">${esc(S.me.leadTeacher)} uses it to plan ${esc(mia().first)}'s nap and snack. It takes about 20 seconds.</p><div class="btns"><button class="btn sec2" data-a="skipLog">Skip for today</button><button class="btn" data-a="fillLog">Fill it in</button></div>` }); }
    done();
  },
  skipLog: () => A._afterLog(),
  fillLog: () => { closeModal(); go('p_morning'); },
  cancelCheckin: () => modal({ html: `<h2>Cancel check-in?</h2><p class="muted">${esc(mia().first)} will be marked as not checked in.</p><div class="btns"><button class="btn sec2" data-a="closeModal">Keep</button><button class="btn danger" data-a="doCancelCheckin">Cancel check-in</button></div>` }),
  doCancelCheckin: () => run('checkin.cancel', { childId: MID() }, { then: () => { S.modal = null; S.stack.parent = ['p_home']; }, ok: 'Check-in cancelled' }),
  tf: (v) => { S.ui.tf = v; render(); },
  ib: (v) => { S.ui.ib = v; render(); },
  signIncident: (v) => modal({ html: signModal('Sign Whoops Report', `I have read this report about ${esc(mia().first)}. My signature is stored for the state licensing retention period.`, 'doSignIncident', v, 'Not now') }),
  doSignIncident: (v) => {
    const n = $('signName').value.trim();
    run('incident.sign', { incidentId: Number(v), signature: n }, {
      ok: 'Signed. Thank you.', then: () => { S.modal = null; if (S.stack.parent.includes('p_checkout') && S.stack.parent.length > 1) S.stack.parent.pop(); },
      onErr: (e) => { if (e.code === 'SIGNATURE') { $('signErr').style.display = 'flex'; return true; } S.modal = null; return false; },
    });
  },
  coPerson: (v) => { S.ui.co.person = v; render(); },
  coNext: () => run('pickup.select', { childId: MID(), key: S.ui.co.person }, { then: (allowed) => { if (allowed) S.ui.co.step = 2; else S.ui.co = null; } }),
  coMode: (v) => { S.ui.co.mode = v; render(); },
  coVerify: () => { S.ui.co.step = 3; render(); },
  coBack: () => { S.ui.co.step--; render(); },
  coGot: (v) => { S.ui.co.got[v] = !S.ui.co.got[v]; render(); },
  coRequest: () => run('pickup.request', { childId: MID(), key: S.ui.co.person, method: S.ui.co.mode === 'pin' ? 'PIN' : 'QR' }, {
    ok: `${S.me.leadTeacher} has been told you are here.`, then: () => { S.ui.co = null; },
    onErr: (e) => { if (e.code === 'BLOCKED') S.ui.co = null; return false; },
  }),
  cancelPickup: () => run('pickup.cancel', { childId: MID() }, { then: () => { S.ui.co = null; } }),
  addToggle: () => { S.ui.addOpen = !S.ui.addOpen; S.f = {}; S.errs = {}; render(); },
  savePickup: () => {
    const f = S.f; const name = (f.name || '').trim();
    run('pickup.add', { childId: MID(), name, rel: f.rel || '', phone: f.phone || '', photo: !!f.photo }, {
      ok: `${name} added. They'll show photo ID on first pick-up.`, then: () => { S.ui.addOpen = false; S.f = {}; },
      undo: (id) => quiet('pickup.setAllowed', { childId: MID(), key: 'c:' + id, allowed: false }),
    });
  },
  rmPickup: (v) => { const p = S.pickups.find((x) => x.id === v); run('pickup.setAllowed', { childId: MID(), key: v, allowed: false }, { ok: `${p.name} removed`, undo: () => quiet('pickup.setAllowed', { childId: MID(), key: v, allowed: true }) }); },
  saveSnack: () => run('snack.signUp', { childId: MID(), date: S.f.date || '', item: S.f.item || '' }, { ok: 'Signed up. Reminders set for 7 days and 1 day before.', then: () => { S.stack.parent.pop(); S.f = {}; } }),
  payTuition: () => modal({ html: `<h2>Pay ${money2(S.tuition.balance)}</h2><p class="muted">Visa ending 4242 (demo card)</p><div class="btns"><button class="btn sec2" data-a="closeModal">Cancel</button><button class="btn" data-a="doPay">Pay now</button></div>` }),
  doPay: () => run('billing.pay', {}, { ok: (r) => `Payment received. Receipt ${r} sent.`, then: () => { S.modal = null; }, onErr: () => { S.modal = null; return false; } }),
  toggleConsent: () => {
    if (S.mediaConsent) return modal({ html: `<h2>Withdraw photo consent?</h2><p class="muted">Teachers won't be able to share any photo or video that shows ${esc(mia().first)}, with you or other families. You can turn this back on any time.</p><div class="btns"><button class="btn sec2" data-a="closeModal">Keep allowed</button><button class="btn danger" data-a="doConsent">Withdraw</button></div>` });
    A.doConsent();
  },
  doConsent: () => { const on = !S.mediaConsent; run('media.setConsent', { childId: MID(), allowed: on }, { ok: on ? 'Photo consent given' : 'Photo consent withdrawn', then: () => { S.modal = null; } }); },
  notif: (v) => { if (v === 'incident' || v === 'pickup') return toast('Safety alerts can\'t be turned off.'); run('notif.set', { category: v, on: !S.notif[v] }); },

  // teacher
  staff: (v) => run(Number(v) < 0 ? 'ratio.clockOut' : 'ratio.clockIn', {}, { ok: Number(v) < 0 ? 'Staff clocked out. Ratio updated.' : 'Staff clocked in. Ratio updated.' }),
  tfil: (v) => { S.ui.tfil = v; render(); },
  receive: (v) => { const k = kid(v); run('checkin.confirm', { childId: Number(v) }, { ok: `${k.first} is checked in`, undo: () => quiet('checkin.undoConfirm', { childId: Number(v) }) }); },
  quickLog: (v) => { const [id, t] = v.split(':'); S.ui.lg = { type: t, sel: [id] }; go('t_log', true); },
  lgType: (v) => { S.ui.lg.type = v; S.f = {}; render(); },
  lgSel: (v) => { const s = S.ui.lg.sel; const i = s.indexOf(v); i >= 0 ? s.splice(i, 1) : s.push(v); render(); },
  lgAll: () => { S.ui.lg.sel = S.kids.filter((k) => k.status === 'in').map((k) => k.id); render(); },
  startNap: () => { const n = S.ui.lg.sel.length; run('care.startNap', { childIds: S.ui.lg.sel.map(Number) }, { ok: `Nap started for ${n} at ${nowT()}`, then: () => { S.ui.lg.sel = []; } }); },
  endNap: (v) => run('care.endNap', { childId: Number(v) }, { ok: () => `${kid(v).first}'s nap saved`, undo: (aid) => quiet('care.undo', { activityIds: [aid] }) }),
  saveLog: () => {
    const lg = S.ui.lg; const f = S.f; const n = lg.sel.length;
    const map = { diaper: ['Diaper', f.dt], meal: ['Meal', `${f.amt}|${todayMenu()}`], mood: ['Mood', f.mood] }[lg.type];
    run('care.log', { type: map[0], childIds: lg.sel.map(Number), details: map[1] }, {
      ok: `Saved for ${n} child${n > 1 ? 'ren' : ''} at ${nowT()}`, then: () => { lg.sel = []; S.f = {}; },
      undo: (ids) => quiet('care.undo', { activityIds: ids }),
    });
  },
  medCheck: (v) => { const [id, k] = v.split(':'); S.ui.mc[id] = S.ui.mc[id] || {}; S.ui.mc[id][k] = !S.ui.mc[id][k]; render(); },
  medAccept: (v) => { const m = S.meds.find((x) => x.id === v); const c = S.ui.mc[v] || {}; run('meds.accept', { medId: Number(v), container: !!c.a, label: !!c.b, dose: !!c.c }, { ok: `${m.name} stored. Doses scheduled at ${m.times.join(', ')}.` }); },
  medReturn: (v) => modal({ html: `<h2>Return medicine to parent?</h2><p class="muted">No dose will be scheduled. The parent is told the label didn't match the consent form.</p><div class="btns"><button class="btn sec2" data-a="closeModal">Go back</button><button class="btn danger" data-a="doReturn" data-v="${v}">Return medicine</button></div>` }),
  doReturn: (v) => run('meds.return', { medId: Number(v) }, { ok: 'Returned. Parent notified.', then: () => { S.modal = null; } }),
  doseOpen: (v) => {
    const [id, t] = v.split('|'); const m = S.meds.find((x) => x.id === id); const d = m.doses[t];
    if (d) return modal({ html: `<h2>⚠ Dose already given</h2><div class="banner err"><span class="ic">💊</span><div><b>${esc(m.name)} was given at ${d.at} by ${esc(d.ini)}</b>Recording it again could mean a double dose. Check with your co-teacher first.</div></div><div class="btns"><button class="btn" data-a="closeModal">Don't record</button></div><button class="btn ghost" data-a="forceDose" data-v="${v}">This is a correction: record anyway</button>` });
    modal({ html: `<h2>Record dose · ${t}</h2><p class="muted">${esc(kid(m.kid).name)}: ${esc(m.name)}, ${esc(m.dose)}</p><div class="grid2"><div><label class="f">Time given</label><input class="in" id="dTime" type="time" value="${nowHHMM()}"/></div><div><label class="f">Initials</label><input class="in" id="dIni" value="${esc(S.me.initials || '')}" maxlength="3"/></div></div><label class="f">Amount</label><input class="in" id="dAmt" value="${esc(m.dose)}"/><div class="btns"><button class="btn sec2" data-a="closeModal">Cancel</button><button class="btn" data-a="doDose" data-v="${v}">Save & notify parent</button></div>` });
  },
  forceDose: (v) => { const [id, t] = v.split('|'); const m = S.meds.find((x) => x.id === id); modal({ html: `<h2>Correct dose · ${t}</h2><label class="f">Time given</label><input class="in" id="dTime" type="time" value="${nowHHMM()}"/><label class="f">Initials</label><input class="in" id="dIni" value="${esc(S.me.initials || '')}"/><label class="f">Amount</label><input class="in" id="dAmt" value="${esc(m.dose)}"/><div class="help-t">The earlier entry is kept in the audit history.</div><div class="btns"><button class="btn sec2" data-a="closeModal">Cancel</button><button class="btn" data-a="doDose" data-v="${v}|c">Save correction</button></div>` }); },
  doDose: (v) => {
    const [id, t, c] = v.split('|');
    run('meds.dose', { medId: Number(id), slot: t, time: $('dTime').value, amount: $('dAmt').value, initials: $('dIni').value, correction: c === 'c' }, {
      ok: 'Dose recorded. Parent notified.', then: () => { S.modal = null; },
      onErr: (e) => { S.modal = null; refresh(); render(); toast(Object.values(e.fields || {})[0] || e.message); return true; },
    });
  },
  idYes: () => { const cr = S.pickupQueue[0]; run('pickup.verifyId', { requestId: Number(cr.id), matches: true }, { ok: `${cr.person.name} verified` }); },
  idNo: () => modal({ html: `<h2>Refuse release?</h2><p class="muted">The child stays in care. The director is alerted and will contact the parents.</p><div class="btns"><button class="btn sec2" data-a="closeModal">Go back</button><button class="btn danger" data-a="doIdNo">Refuse release</button></div>` }),
  doIdNo: () => { const cr = S.pickupQueue[0]; run('pickup.verifyId', { requestId: Number(cr.id), matches: false }, { ok: 'Release refused. Director alerted.', then: () => { S.modal = null; } }); },
  handItem: (v) => run('pickup.toggleHanded', { flagId: Number(v) }),
  handover: () => { const cr = S.pickupQueue[0]; const k = kid(cr.kid); modal({ html: `<h2>Hand over ${esc(k.first)}?</h2><p class="muted">to ${esc(cr.person.name)}. This records the check-out time and updates the ratio.</p><div class="btns"><button class="btn sec2" data-a="closeModal">Not yet</button><button class="btn" data-a="doHandover">Check out ${esc(k.first)}</button></div>` }); },
  doHandover: () => { const cr = S.pickupQueue[0]; const k = kid(cr.kid); run('pickup.handover', { requestId: Number(cr.id) }, { ok: () => `${k.first} checked out at ${nowT()}. Ratio updated.`, then: () => { S.modal = null; }, onErr: () => { S.modal = null; return false; } }); },
  addTreat: (v) => { S.f.treat = (S.f.treat ? S.f.treat + ', ' : '') + v; delete (S.errs || {}).treat; render(); },
  submitIncident: () => {
    const f = S.f; const e = {};
    if (!f.kid) e.kid = 'Choose the child.'; if (!f.time) e.time = 'Add the time.'; if (!f.location) e.location = 'Choose where it happened.';
    if (!f.desc) e.desc = 'Describe what happened.'; if (!f.treat) e.treat = 'Say what first aid was given.'; if (!f.wit) e.wit = 'Name who saw it, or write "None".';
    S.errs = e; if (Object.keys(e).length) { render(); $('body').scrollTop = 0; return; }
    modal({ html: `<h2>Send to ${esc(kid(f.kid).first)}'s parents now?</h2><dl class="kv"><dt>When / where</dt><dd>${hhmmToLabel(f.time)} · ${esc(f.location)}</dd><dt>What</dt><dd>${esc(f.desc)}</dd><dt>Treatment</dt><dd>${esc(f.treat)}</dd></dl>${f.serious ? '<div class="banner err" style="margin-top:10px"><span class="ic">🚨</span><div><b>Marked serious</b>The director gets an urgent alert to call the parents.</div></div>' : ''}<div class="btns"><button class="btn sec2" data-a="closeModal">Edit</button><button class="btn" data-a="doIncident">Send now</button></div>` });
  },
  doIncident: () => {
    const f = S.f;
    run('incident.file', { childId: Number(f.kid), time: f.time, location: f.location, desc: f.desc, treat: f.treat, wit: f.wit, photo: !!f.photo, serious: !!f.serious }, {
      ok: `Report sent at ${nowT()}. Parents notified.${f.serious ? ' Director alerted.' : ''}`, then: () => { S.modal = null; S.f = {}; S.stack.teacher = ['t_more']; },
      onErr: () => { S.modal = null; return false; }, top: true,
    });
  },
  tag: (v) => { const t = S.f.tags; const i = t.indexOf(v); i >= 0 ? t.splice(i, 1) : t.push(v); render(); },
  cropOut: () => { S.f.tags = S.f.tags.filter((id) => kid(id).consent); S.f.cropped = true; render(); },
  sharePhoto: () => { const n = S.f.tags.length; run('media.share', { childIds: S.f.tags.map(Number), caption: 'Painting at the art table' }, { ok: `Shared privately with ${n} famil${n === 1 ? 'y' : 'ies'}`, then: () => { S.f = {}; S.stack.teacher = ['t_more']; } }); },
  flag: (v) => { const [kind, x] = v.split(':'); run('supply.flag', { childId: Number(MID()), kind, item: x }, { ok: `Flagged: ${x}` }); },

  // director
  assignFloat: (v) => { const [id, who] = v.split('|'); run('alert.assignFloat', { alertId: Number(id), who }, { ok: `${who} assigned` }); },
  injCall: (v) => { const [id, r] = v.split('|'); run('alert.call', { alertId: Number(id), result: r }); },
  injEC: (v) => run('alert.emergencyContact', { alertId: Number(v) }),
  pickCall: (v) => run('alert.parentsCalled', { alertId: Number(v) }, { ok: 'Call logged at ' + nowT() }),
  resolve: (v) => run('alert.resolve', { alertId: Number(v) }, { ok: 'Alert closed' }),
  publish: () => {
    const f = S.f; if (!f.title) { S.errs = { title: 'Add a title so families know what this is about.' }; return render(); }
    modal({ html: `<h2>Publish to ${esc(f.aud)}?</h2><p class="muted">${(S.audienceCounts || {})[f.aud] || 0} families get a notice now.${f.type === 'Closure' ? ` Check-in will be blocked on ${esc(f.date)}.` : ''}</p><div class="btns"><button class="btn sec2" data-a="closeModal">Keep editing</button><button class="btn" data-a="doPublish">Publish</button></div>` });
  },
  doPublish: () => {
    const f = S.f;
    run('post.publish', { type: f.type, aud: f.aud, title: f.title, body: f.body || '', date: f.date }, {
      ok: `Published to ${f.aud}`, then: () => { S.modal = null; S.f = {}; },
      undo: (id) => quiet('post.unpublish', { id }), onErr: () => { S.modal = null; return false; },
    });
  },
  payOpen: (v) => { const x = S.families.find((y) => y.id === v); const bal = Math.max(0, x.due - x.paid); modal({ html: `<h2>Record payment</h2><p class="muted">${x.name} · balance ${money2(bal)}</p><label class="f">Amount</label><input class="in" id="pAmt" value="${bal}" inputmode="decimal"/><label class="f">Method</label><select class="in" id="pM"><option>Check</option><option>Cash</option><option>Card (in office)</option></select><div class="btns"><button class="btn sec2" data-a="closeModal">Cancel</button><button class="btn" data-a="doRecord" data-v="${v}">Record & send receipt</button></div>` }); },
  doRecord: (v) => run('billing.record', { familyId: Number(v), amount: Number($('pAmt').value) || 0, method: $('pM').value }, {
    ok: (r) => `Payment recorded, receipt ${r} sent. Balance updated.`, then: () => { S.modal = null; },
    onErr: (e) => { S.modal = null; refresh(); render(); toast(e.message); return true; },
  }),
  rec: (v) => { S.ui.rec = v; S.f = {}; render(); },
  userToggle: (v) => {
    const x = S.users.find((u) => String(u.id) === String(v));
    if (x.active) return modal({ html: `<h2>Deactivate ${esc(x.name)}?</h2><p class="muted">They lose access immediately on every device.</p><div class="btns"><button class="btn sec2" data-a="closeModal">Cancel</button><button class="btn danger" data-a="doUser" data-v="${v}">Deactivate</button></div>` });
    run('admin.setUserActive', { userId: Number(v), active: true }, { ok: `${x.name} reactivated` });
  },
  doUser: (v) => { const x = S.users.find((u) => String(u.id) === String(v)); run('admin.setUserActive', { userId: Number(v), active: false }, { ok: `${x.name} deactivated`, then: () => { S.modal = null; }, undo: () => quiet('admin.setUserActive', { userId: Number(v), active: true }), onErr: () => { S.modal = null; return false; } }); },
  exportPdf: () => toast(`${S.f.rtype} report ready (PDF export is simulated in this demo)`),
  clockJump: (v) => {
    let days = 0;
    if (v === 'grace') { const d = new Date(ISO_TODAY + 'T12:00:00'); const target = new Date(d.getFullYear(), d.getMonth(), 11, 12); days = Math.round((target - d) / 86400000) + S.demo.offsetDays; if (days <= S.demo.offsetDays) { const t2 = new Date(d.getFullYear(), d.getMonth() + 1, 11, 12); days = Math.round((t2 - d) / 86400000) + S.demo.offsetDays; } }
    run('demo.setClockOffset', { days }, { ok: days ? `Demo clock moved ${days} day${days > 1 ? 's' : ''} ahead` : 'Demo clock back to today' });
  },
};

// Android back button: close a sheet or go back a screen before leaving the app.
window.__lsBack = () => { if (S.modal) { closeModal(); return true; } if (S.me && S.stack[S.role].length > 1) { back(); return true; } return false; };

// ---------- events ----------
document.addEventListener('click', (ev) => {
  const el = ev.target.closest('[data-a]');
  if (!el) return;
  if (el.classList.contains('overlay') && ev.target.closest('[data-stop]')) return;
  if (el.disabled || el.getAttribute('aria-disabled') === 'true') { if (el.dataset.a === 'notif') A.notif(el.dataset.v); return; }
  const fn = A[el.dataset.a]; if (fn) fn(el.dataset.v, el);
});
document.addEventListener('input', (ev) => {
  const el = ev.target;
  if (el.dataset.f) { S.f[el.dataset.f] = el.value; }
  if (el.dataset.pin !== undefined && el.value) { const n = el.parentElement.querySelector(`[data-pin="${Number(el.dataset.pin) + 1}"]`); if (n) n.focus(); }
});
document.addEventListener('change', (ev) => {
  const el = ev.target;
  if (el.dataset.alert) { run('alert.filed', { alertId: Number(el.dataset.alert), date: el.value }); return; }
  if (el.dataset.f && (el.tagName === 'SELECT' || el.type === 'date')) { S.f[el.dataset.f] = el.value; render(); }
});
setInterval(() => { $('clock').textContent = nowT().replace(/ (AM|PM)/, ''); }, 30000);
// Pull in changes made by other roles (e.g. a notification tap) when the app comes back to the foreground.
document.addEventListener('visibilitychange', () => { if (!document.hidden && !S.modal) { try { refresh(); render(); } catch (e) { /* ignore */ } } });
try { refresh(); } catch (e) { document.body.innerHTML = `<pre style="padding:20px;white-space:pre-wrap">Could not start the LittleSteps service layer:\n${esc(e.message)}</pre>`; throw e; }
render();
