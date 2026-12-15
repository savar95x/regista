// All state, kept in this browser's localStorage under "regista.*" (apps.savar.is-a.dev is shared with other apps).
// What you choose (follows, big teams, mutes, reminder settings) is small and syncs through Google Drive (drive.js);
// fixtures, the team list and Elo ranks are caches, refetched as needed and never synced.

import * as Rules from './rules.js';
import * as Src from './sources.js';
import { key } from './rules.js';

const P = 'regista.';
const read = (k, d) => { try { const v = localStorage.getItem(P + k); return v == null ? d : JSON.parse(v); } catch { return d; } };
const write = (k, v) => { try { localStorage.setItem(P + k, JSON.stringify(v)); } catch (e) { console.warn('storage', e); } };

export const DEFAULT_SETTINGS = {
  leadDay: true, leadHour: true, leadFive: true,
  bigMatchesOn: true, derbiesOn: true, knockoutsOn: true,
  eloTopN: 20, nationTopN: 15, lookAheadDays: 14,
  source: 'AUTO', fdToken: '',
};
/** This browser only: never synced. */
export const DEFAULT_LOCAL = { theme: 'system', pureBlack: false, notify: false };

export const LOOK_AHEAD = [[7, '1 week'], [14, '2 weeks'], [28, '4 weeks'], [56, '8 weeks']];
export const SOURCES = { AUTO: 'Automatic', ESPN: 'ESPN only', FOOTBALL_DATA: 'football-data.org only' };

export const s = {
  settings: { ...DEFAULT_SETTINGS, ...read('settings', {}) },
  local: { ...DEFAULT_LOCAL, ...read('local', {}) },
  follows: read('follows', []), // [{ team, mode }]
  big: read('big', null), // null = the built-in list
  muted: read('muted', []),
  stamps: read('stamps', { follows: 0, big: 0, muted: 0, settings: 0 }),
  matches: read('matches', []),
  sync: read('sync', { at: 0, source: '', error: null, count: 0 }),
  catalog: read('catalog', []),
  catalogAt: read('catalogAt', 0),
  elo: read('elo', {}),
  eloAt: read('eloAt', 0),
  nations: read('nations', null),
  nationAt: read('nationAt', 0),
  syncing: false,
  progress: 0,
};

const listeners = new Set();
export const onChange = (f) => listeners.add(f);
export const emit = (what) => listeners.forEach((f) => f(what));

let editHook = () => {};
/** drive.js hooks in here to push choices a few seconds after an edit. */
export const onEdit = (f) => { editHook = f; };

function edited(section) {
  s.stamps[section] = Date.now();
  write('stamps', s.stamps);
  cfgCache = null;
  emit(section);
  editHook();
}

// ---------- the rules ----------

let cfgCache = null;
export function cfg() {
  if (cfgCache) return cfgCache;
  const st = s.settings;
  cfgCache = Rules.config({
    follows: s.follows, bigTeams: s.big ?? Rules.defaultBigTeams, muted: s.muted,
    bigMatchesOn: st.bigMatchesOn, derbiesOn: st.derbiesOn, knockoutsOn: st.knockoutsOn,
    eloTopN: st.eloTopN, eloRanks: s.elo, nationTopN: st.nationTopN, nationRanks: s.nations ?? Src.NATIONS_FALLBACK,
  });
  return cfgCache;
}

export const bigTeams = () => s.big ?? Rules.defaultBigTeams;

/** Upcoming relevant matches (from two hours ago), with reasons. */
export function upNext(now = Date.now()) {
  return Rules.relevant(s.matches.filter((m) => m.kickoff > now - 2 * 3600000), cfg());
}

// ---------- choices (synced) ----------

export function updateSettings(patch) {
  s.settings = { ...s.settings, ...patch };
  write('settings', s.settings);
  edited('settings');
}

export function updateLocal(patch) {
  s.local = { ...s.local, ...patch };
  write('local', s.local);
  emit('local');
}

export const sameTeam = (a, b) => (!!a.id && a.id === b.id) || key(a) === key(b);
export const isFollowing = (t) => s.follows.some((f) => sameTeam(f.team, t));
export const followOf = (t) => s.follows.find((f) => sameTeam(f.team, t));

export function follow(team, mode = 'ALL') {
  s.follows = [...s.follows.filter((f) => !sameTeam(f.team, team)), { team: clean(team), mode }];
  write('follows', s.follows);
  edited('follows');
}

export function setMode(team, mode) {
  s.follows = s.follows.map((f) => (sameTeam(f.team, team) ? { ...f, mode } : f));
  write('follows', s.follows);
  edited('follows');
}

export function unfollow(team) {
  s.follows = s.follows.filter((f) => !sameTeam(f.team, team));
  write('follows', s.follows);
  edited('follows');
}

export function addBig(team) {
  s.big = [...bigTeams().filter((t) => key(t) !== key(team)), clean(team)];
  write('big', s.big);
  edited('big');
}

export function removeBig(team) {
  s.big = bigTeams().filter((t) => key(t) !== key(team));
  write('big', s.big);
  edited('big');
}

export function setBig(list) {
  s.big = list ? list.map(clean) : null;
  write('big', s.big);
  edited('big');
}

export function resetBig() {
  s.big = null;
  write('big', null);
  edited('big');
}

export const isBigTeam = (t) => bigTeams().some((b) => key(b) === key(t));

export function setMuted(id, mute) {
  const set = new Set(s.muted);
  if (mute) set.add(id); else set.delete(id);
  s.muted = [...set];
  write('muted', s.muted);
  edited('muted');
}

const clean = (t) => ({ id: t.id || '', name: t.name, short: t.short || t.name, abbr: t.abbr || '', logo: t.logo || '', nation: !!t.nation });

// ---------- sync file (shared with the Android app) ----------

/** The choices as the sync file: one section per kind of choice, each with the time it last changed. */
export function snapshot() {
  return {
    app: 'regista', v: 1, updatedAt: Math.max(...Object.values(s.stamps)),
    follows: { at: s.stamps.follows, items: s.follows.map((f) => ({ ...clean(f.team), mode: f.mode })) },
    big: { at: s.stamps.big, items: s.big },
    muted: { at: s.stamps.muted, items: s.muted },
    settings: { at: s.stamps.settings, value: { ...s.settings } },
  };
}

/** Takes each section from [remote] that changed more recently than ours. Returns true if anything here changed. */
export function merge(remote) {
  if (!remote || remote.app !== 'regista') return false;
  let changed = false;
  const take = (name, apply) => {
    const r = remote[name];
    if (r && Number(r.at) > s.stamps[name]) {
      apply(r);
      s.stamps[name] = Number(r.at);
      changed = true;
    }
  };
  take('follows', (r) => { s.follows = (r.items ?? []).filter((f) => f?.name).map((f) => ({ team: clean(f), mode: f.mode === 'BIG' ? 'BIG' : 'ALL' })); write('follows', s.follows); });
  take('big', (r) => { s.big = Array.isArray(r.items) ? r.items.filter((t) => t?.name).map(clean) : null; write('big', s.big); });
  take('muted', (r) => { s.muted = (r.items ?? []).map(String); write('muted', s.muted); });
  take('settings', (r) => {
    const v = r.value ?? {};
    const next = { ...s.settings };
    for (const k of Object.keys(DEFAULT_SETTINGS)) if (k in v && typeof v[k] === typeof DEFAULT_SETTINGS[k]) next[k] = v[k];
    next.lookAheadDays = Math.min(56, Math.max(7, next.lookAheadDays));
    s.settings = next;
    write('settings', s.settings);
  });
  if (changed) {
    write('stamps', s.stamps);
    cfgCache = null;
    emit('merged');
  }
  return changed;
}

/** Back to a fresh start (signing out of a different account, or Settings → Clear). */
export function resetChoices() {
  s.settings = { ...DEFAULT_SETTINGS };
  s.follows = []; s.big = null; s.muted = [];
  s.stamps = { follows: 0, big: 0, muted: 0, settings: 0 };
  ['settings', 'follows', 'big', 'muted', 'stamps'].forEach((k) => localStorage.removeItem(P + k));
  cfgCache = null;
  emit('reset');
}

export function clearAll() {
  Object.keys(localStorage).filter((k) => k.startsWith(P)).forEach((k) => localStorage.removeItem(k));
  location.reload();
}

/** Bytes this site keeps here, by part (UTF-16 in localStorage, so about twice the JSON's length). */
export function usage() {
  const size = (k) => { const v = localStorage.getItem(P + k); return v ? (v.length + P.length + k.length) * 2 : 0; };
  const choices = ['settings', 'follows', 'big', 'muted', 'stamps', 'local'].reduce((a, k) => a + size(k), 0);
  const fixtures = size('matches') + size('sync');
  const teams = size('catalog') + size('catalogAt');
  const ratings = size('elo') + size('eloAt') + size('nations') + size('nationAt');
  const other = Object.keys(localStorage).filter((k) => k.startsWith(P + 'drive') || k.startsWith(P + 'account')).reduce((a, k) => a + (localStorage.getItem(k).length + k.length) * 2, 0);
  const syncFile = new TextEncoder().encode(JSON.stringify(snapshot())).length;
  return { choices, fixtures, teams, ratings, other, total: choices + fixtures + teams + ratings + other, syncFile };
}

// ---------- fetching ----------

const H = 3600000, D = 24 * H;
let running = null;

export function syncIfStale() {
  if (Date.now() - s.sync.at > H || !s.matches.length) return refresh();
  return Promise.resolve(null);
}

/** Fetches fixtures (ESPN, falling back to football-data.org), the weekly team list and Elo. Returns an error or null. */
export function refresh() {
  if (running) return running;
  running = (async () => {
    s.syncing = true; s.progress = 0; emit('syncing');
    const st = s.settings;
    const now = new Date();
    const from = new Date(now.getTime() - D);
    const to = new Date(now.getTime() + st.lookAheadDays * D);
    let error = null, result = null;
    try {
      const jobs = [];
      if (!s.catalog.length || Date.now() - s.catalogAt > 7 * D) {
        jobs.push(Src.espnTeams().then((teams) => { if (teams.length > 50) { s.catalog = teams; s.catalogAt = Date.now(); write('catalog', teams); write('catalogAt', s.catalogAt); } }).catch(() => {}));
      }
      if (st.eloTopN > 0 && (!Object.keys(s.elo).length || Date.now() - s.eloAt > D)) {
        jobs.push(Src.clubElo().then((r) => { s.elo = r; s.eloAt = Date.now(); write('elo', r); write('eloAt', s.eloAt); cfgCache = null; }).catch(() => {}));
      }
      if (st.nationTopN > 0 && Date.now() - s.nationAt > 7 * D) {
        jobs.push(Src.nationElo().then((r) => { s.nations = r; s.nationAt = Date.now(); write('nations', r); write('nationAt', s.nationAt); cfgCache = null; }).catch(() => {}));
      }
      if (st.source !== 'FOOTBALL_DATA') {
        try { result = [await Src.espnMatches(from, to, (p) => { s.progress = p; emit('progress'); }), 'ESPN']; } catch (e) { error = e.message || 'ESPN failed'; }
      }
      if (!result && st.source !== 'ESPN' && st.fdToken.trim()) {
        try { result = [await Src.fdMatches(st.fdToken, from, to), 'football-data.org']; } catch (e) {
          error = [400, 401, 403].includes(e.status) ? 'football-data.org rejected the token' : e.status === 429 ? 'football-data.org rate limit, try again in a minute' : e.message || 'football-data.org failed';
        }
      } else if (!result && st.source === 'FOOTBALL_DATA') {
        error = 'Add a football-data.org token in Settings';
      }
      if (result) {
        const [list, source] = result;
        s.matches = list.sort((a, b) => a.kickoff - b.kickoff);
        write('matches', s.matches);
        s.sync = { at: Date.now(), source, error: null, count: list.length };
      } else {
        s.sync = { ...s.sync, error: error || "Couldn't update fixtures" };
      }
      write('sync', s.sync);
      // Fixtures first; the team list and ratings land when they land (ClubElo can be slow).
      s.syncing = false; cfgCache = null; emit('synced');
      await Promise.all(jobs);
      return result ? null : s.sync.error;
    } finally {
      s.syncing = false; running = null; cfgCache = null; emit('synced');
    }
  })();
  return running;
}

// ---------- crests ----------

let logoIdx = null;
function logoIndex() {
  if (logoIdx && logoIdx.catalog === s.catalog && logoIdx.matches === s.matches) return logoIdx;
  const byId = new Map(), byKey = new Map(), espnIdByKey = new Map();
  const usable = (u) => u && !/\.svg($|\?)/i.test(u);
  for (const t of s.catalog) if (/^\d+$/.test(t.id) && !espnIdByKey.has(`${t.nation}|${key(t)}`)) espnIdByKey.set(`${t.nation}|${key(t)}`, t.id);
  const add = (t) => {
    if (!usable(t.logo)) return;
    if (t.id && !byId.has(t.id)) byId.set(t.id, t.logo);
    const k = `${!!t.nation}|${key(t)}`;
    if (!byKey.has(k)) byKey.set(k, t.logo);
  };
  s.catalog.forEach(add);
  s.matches.forEach((m) => { add(m.home); add(m.away); });
  logoIdx = { catalog: s.catalog, matches: s.matches, byId, byKey, espnIdByKey };
  return logoIdx;
}

/** Best crest URL for a team, or '' (the UI draws a monogram). SVG crests from football-data.org are fine in a browser. */
export function logoFor(t) {
  const ix = logoIndex();
  const k = `${!!t.nation}|${key(t)}`;
  const espnId = /^\d+$/.test(t.id) ? t.id : ix.espnIdByKey.get(k);
  return t.logo || ix.byId.get(t.id) || ix.byKey.get(k) || (!t.nation && espnId ? `https://a.espncdn.com/i/teamlogos/soccer/500/${espnId}.png` : '');
}
