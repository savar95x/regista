// Sync with your own Google Drive: one small file, regista.json, in the app's hidden folder (scope drive.appdata:
// only this Cloud project's apps can see it, and it counts against your own Drive storage). The Android app reads and
// writes the same file. Each section (follows, leagues, big teams, mutes, settings) carries the time it last changed; a sync
// pulls the file, keeps the newer side of each section and uploads the result if this browser had anything newer.

import { CLIENT_ID, SYNC_FILE } from './config.js?v=7';
import * as Store from './store.js?v=7';

const API = 'https://www.googleapis.com/drive/v3';
const UPLOAD = 'https://www.googleapis.com/upload/drive/v3';
const SCOPE_APPDATA = 'https://www.googleapis.com/auth/drive.appdata';
const SCOPE_EMAIL = 'https://www.googleapis.com/auth/userinfo.email';
const K = { token: 'regista.drive.token', account: 'regista.account', last: 'regista.drive.lastSync', id: 'regista.drive.fileId', size: 'regista.drive.size' };

export const state = {
  email: localStorage.getItem(K.account) || '',
  busy: false,
  error: '',
  lastSync: Number(localStorage.getItem(K.last) || 0),
  size: Number(localStorage.getItem(K.size) || 0),
  needsToken: false,
};
const listeners = new Set();
export const onState = (f) => listeners.add(f);
const emit = () => listeners.forEach((f) => f(state));

// Google gives a browser app an access token for one hour, published app or not; there's no refresh token without a
// server. So the token is kept in this browser (it outlives a reload, a closed tab and a restart until it ends), and
// near its end Regista asks Google again with prompt=none on your next click or key press: a popup opens and closes by
// itself, with nothing to choose. Only if that fails (signed out of Google, access taken away) does Reconnect appear.
let token = null; // { access, exp }
try {
  sessionStorage.removeItem(K.token); // where the first web version kept it
  const t = JSON.parse(localStorage.getItem(K.token) || 'null');
  if (t && t.exp > Date.now() + 60000) token = t;
} catch { /* none */ }

let quietFailed = false;
let quietAt = 0;
const RENEW_BEFORE = 10 * 60000;

export const connected = () => !!state.email;
export const hasToken = () => !!token && token.exp > Date.now() + 30000;
/** True when the token has ended or ends within ten minutes, and a quiet renewal could fix that. */
export const wantsRenewal = () => !!state.email && !quietFailed && (!token || token.exp < Date.now() + RENEW_BEFORE);

function gis() {
  return new Promise((resolve, reject) => {
    if (window.google?.accounts?.oauth2) return resolve(window.google.accounts.oauth2);
    let waited = 0;
    const tick = setInterval(() => {
      if (window.google?.accounts?.oauth2) { clearInterval(tick); resolve(window.google.accounts.oauth2); }
      else if ((waited += 100) > 15000) { clearInterval(tick); reject(new Error("Couldn't load Google sign-in")); }
    }, 100);
  });
}

let client = null;
let pending = null;

function makeClient(oauth2) {
  return oauth2.initTokenClient({
    client_id: CLIENT_ID,
    scope: `${SCOPE_APPDATA} ${SCOPE_EMAIL}`,
    callback: onToken,
    error_callback: (e) => {
      const p = pending; pending = null;
      p?.reject(new Error(e?.type === 'popup_closed' ? 'Sign-in was closed' : e?.type === 'popup_failed_to_open' ? 'The sign-in popup was blocked' : 'Sign-in failed'));
    },
  });
}

/** Loads Google's sign-in early, so a renewal can start inside the very click that needs it. */
export function prepare() {
  gis().then((o) => { client ||= makeClient(o); }).catch(() => {});
}

/** Google's sign-in popup (call from a click). Resolves once Drive access is granted, then syncs. */
export async function connect() {
  const oauth2 = await gis();
  await new Promise((resolve, reject) => {
    pending?.reject(new Error('Sign-in was replaced'));
    pending = { resolve, reject };
    client ||= makeClient(oauth2);
    client.requestAccessToken({ prompt: '', login_hint: state.email || undefined });
  });
  return sync();
}

/**
 * Asks Google for a fresh token without asking anything (prompt=none). Call it from a click or key press: the answer
 * comes in a popup that browsers only allow then. At most once every two minutes. Syncs when it lands.
 */
export function renewQuietly() {
  if (!client || pending || !wantsRenewal() || Date.now() - quietAt < 2 * 60000) return;
  quietAt = Date.now();
  pending = {
    resolve: () => { sync().catch(() => {}); },
    reject: () => { quietFailed = true; if (!hasToken()) { state.needsToken = true; emit(); } },
  };
  try { client.requestAccessToken({ prompt: 'none', login_hint: state.email }); } catch { pending = null; }
}

async function onToken(r) {
  const p = pending; pending = null;
  if (!r || r.error || !r.access_token) return p?.reject(new Error(r?.error_description || r?.error || "Google didn't grant access"));
  if (!window.google.accounts.oauth2.hasGrantedAllScopes(r, SCOPE_APPDATA)) {
    return p?.reject(new Error('Regista needs the Drive permission: tick it on Google’s screen'));
  }
  token = { access: r.access_token, exp: Date.now() + (Number(r.expires_in) || 3600) * 1000 };
  localStorage.setItem(K.token, JSON.stringify(token));
  quietFailed = false;
  try {
    const info = await (await fetch('https://www.googleapis.com/oauth2/v3/userinfo', { headers: auth() })).json();
    const mail = info.email || '';
    if (state.email && mail && mail !== state.email) {
      // Another account: its choices aren't this one's. Start clean and take what's in its Drive.
      Store.resetChoices();
      localStorage.removeItem(K.id);
    }
    state.email = mail;
    localStorage.setItem(K.account, mail);
  } catch { /* the email is only for show */ }
  state.needsToken = false;
  state.error = '';
  emit();
  p?.resolve();
}

/** Stops syncing in this browser. Your choices stay here, and in Drive for your other devices. */
export function signOut() {
  if (token && window.google?.accounts?.oauth2) { try { window.google.accounts.oauth2.revoke(token.access, () => {}); } catch { /* fine */ } }
  token = null;
  Object.values(K).forEach((k) => { localStorage.removeItem(k); sessionStorage.removeItem(k); });
  Object.assign(state, { email: '', lastSync: 0, error: '', needsToken: false, size: 0 });
  emit();
}

const auth = () => ({ Authorization: `Bearer ${token.access}` });

async function call(url, opts = {}) {
  const r = await fetch(url, { ...opts, headers: { ...auth(), ...(opts.headers || {}) } });
  if (r.status === 401) {
    token = null; localStorage.removeItem(K.token); state.needsToken = quietFailed; emit();
    throw new Error('Google sign-in expired');
  }
  if (!r.ok) {
    const body = await r.text().catch(() => '');
    throw new Error(r.status === 403 && body.includes('accessNotConfigured') ? "The Drive API isn't on in the Cloud project" : `Drive answered ${r.status}`);
  }
  return r;
}

async function findFile() {
  const cached = localStorage.getItem(K.id);
  const q = new URLSearchParams({ spaces: 'appDataFolder', q: `name = '${SYNC_FILE}' and trashed = false`, fields: 'files(id,modifiedTime)', orderBy: 'modifiedTime desc', pageSize: '10' });
  const { files = [] } = await (await call(`${API}/files?${q}`)).json();
  // Two devices may each have created one before they first saw the other's: read the newest, keep its id.
  const id = files[0]?.id || '';
  if (id !== cached) id ? localStorage.setItem(K.id, id) : localStorage.removeItem(K.id);
  return { id, others: files.slice(1).map((f) => f.id) };
}

async function upload(id, body) {
  if (id) {
    await call(`${UPLOAD}/files/${id}?uploadType=media`, { method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body });
    return id;
  }
  const boundary = `regista${Math.random().toString(36).slice(2)}`;
  const meta = JSON.stringify({ name: SYNC_FILE, parents: ['appDataFolder'], mimeType: 'application/json' });
  const data = `--${boundary}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n${meta}\r\n--${boundary}\r\nContent-Type: application/json\r\n\r\n${body}\r\n--${boundary}--`;
  const r = await (await call(`${UPLOAD}/files?uploadType=multipart&fields=id`, { method: 'POST', headers: { 'Content-Type': `multipart/related; boundary=${boundary}` }, body: data })).json();
  localStorage.setItem(K.id, r.id);
  return r.id;
}

const newer = (local, remote) => !remote || ['follows', 'leagues', 'big', 'muted', 'settings'].some((k) => local[k].at > Number(remote[k]?.at || 0));

let running = null;
/** Pull, merge, push. Safe to call often: one at a time. */
export function sync() {
  // No token: wait for the next click to renew it quietly (main.js), or show Reconnect when that can't work.
  if (!connected() || !hasToken()) { if (connected() && quietFailed) { state.needsToken = true; emit(); } return Promise.resolve(); }
  if (running) return running;
  running = (async () => {
    state.busy = true; state.error = ''; emit();
    try {
      const { id, others } = await findFile();
      let remote = null;
      if (id) {
        try { remote = await (await call(`${API}/files/${id}?alt=media`)).json(); } catch (e) { if (/expired/.test(e.message)) throw e; remote = null; }
        Store.merge(remote);
      }
      const local = Store.snapshot();
      const body = JSON.stringify(local);
      if (newer(local, remote)) await upload(id, body);
      // Tidy duplicates once the newest has everything.
      for (const o of others) { try { await call(`${API}/files/${o}`, { method: 'DELETE' }); } catch { /* next time */ } }
      state.size = new TextEncoder().encode(body).length;
      state.lastSync = Date.now();
      localStorage.setItem(K.last, String(state.lastSync));
      localStorage.setItem(K.size, String(state.size));
    } catch (e) {
      state.error = e.message || 'Sync failed';
    } finally {
      state.busy = false; running = null; emit();
    }
  })();
  return running;
}

let soonTimer = 0;
Store.onEdit(() => {
  if (!connected()) return;
  clearTimeout(soonTimer);
  soonTimer = setTimeout(sync, 3000);
});

// While the tab is open: on focus if stale, and every ten minutes.
window.addEventListener('focus', () => { if (Date.now() - state.lastSync > 2 * 60000) sync(); });
setInterval(() => { if (document.visibilityState === 'visible') sync(); }, 10 * 60000);
