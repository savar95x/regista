// All state, kept in this browser's localStorage under "regista.*" (apps.savar.is-a.dev is shared with other apps).
// What you choose (follows, big teams, mutes, reminder settings) is small and syncs through Google Drive (drive.js);
// fixtures, the team list and Elo ranks are caches, refetched as needed and never synced.

import * as Rules from './rules.js?v=5';
import * as Src from './sources.js?v=5';
import * as Tables from './tables.js?v=5';
import { key } from './rules.js?v=5';

const P = 'regista.';
const read = (k, d) => { try { const v = localStorage.getItem(P + k); return v == null ? d : JSON.parse(v); } catch { return d; } };
const write = (k, v) => { try { localStorage.setItem(P + k, JSON.stringify(v)); } catch (e) { console.warn('storage', e); } };

export const DEFAULT_SETTINGS = {
  leadDay: true, leadHour: true, leadFive: true,
  bigMatchesOn: true, derbiesOn: true, knockoutsOn: true, tableOn: true, inFormOn: true,
  eloTopN: 20, nationTopN: 15, lookAheadDays: 14,
  fdToken: '',
};
/** This browser only: never synced. */
export const DEFAULT_LOCAL = { theme: 'system', pureBlack: false, notify: false };
/** Results keep the finished matches of this many days. */
export const RESULT_DAYS = 7;

export const LOOK_AHEAD = [[7, '1 week'], [14, '2 weeks'], [28, '4 weeks'], [56, '8 weeks']];

export const s = {
  settings: { ...DEFAULT_SETTINGS, ...read('settings', {}) },
  local: { ...DEFAULT_LOCAL, ...read('local', {}) },
  follows: read('follows', []), // [{ team, mode }]
  leagues: read('leagues', []), // competition slugs followed whole
  big: read('big', null), // null = the built-in list
  muted: read('muted', []),
  stamps: { follows: 0, leagues: 0, big: 0, muted: 0, settings: 0, ...read('stamps', {}) },
  matches: read('matches', []),
  sync: read('sync', { at: 0, source: '', error: null, count: 0 }),
  catalog: read('catalog', []),
  catalogAt: read('catalogAt', 0),
  leagueTeams: read('leagueTeams', {}), // slug → teams
  elo: read('elo', {}),
  eloAt: read('eloAt', 0),
  nations: read('nations', null),
  tables: read('tables', {}), // big-five league tables, this season and last
  tablesAt: read('tablesAt', 0),
  nationAt: read('nationAt', 0),
  syncing: false,
  progress: 0,
};

delete s.settings.source; // the fixtures-source choice is gone (app 0.9.17): ESPN always, football-data.org as the fallback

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
    follows: s.follows, leagues: s.leagues, bigTeams: s.big ?? Rules.defaultBigTeams, muted: s.muted,
    bigMatchesOn: st.bigMatchesOn, derbiesOn: st.derbiesOn, knockoutsOn: st.knockoutsOn,
    tableOn: st.tableOn, inFormOn: st.inFormOn, tables: s.tables,
    eloTopN: st.eloTopN, eloRanks: s.elo, nationTopN: st.nationTopN, nationRanks: s.nations ?? Src.NATIONS_FALLBACK,
  });
  return cfgCache;
}

export const bigTeams = () => s.big ?? Rules.defaultBigTeams;

/** Upcoming relevant matches (from two hours ago), with reasons. Finished ones move to Results. */
export function upNext(now = Date.now()) {
  return Rules.relevant(s.matches.filter((m) => m.kickoff > now - 2 * 3600000), cfg());
}

export const hasScore = (m) => m.status === 'FINISHED' && m.homeScore != null && m.awayScore != null;
const dayKey = (t) => { const d = new Date(t); return d.getFullYear() * 10000 + d.getMonth() * 100 + d.getDate(); };

/** Finished relevant matches of the last RESULT_DAYS days, with scores: days newest first, kick-off order within. */
export function results(now = Date.now()) {
  const since = now - RESULT_DAYS * 86400000;
  return Rules.relevant(s.matches.filter((m) => hasScore(m) && m.kickoff >= since && m.kickoff <= now), cfg(), true)
    .sort((a, b) => dayKey(b.match.kickoff) - dayKey(a.match.kickoff) || Rules.byOrder(a.match, b.match));
}

/** A match and why it's here (either list), or null. */
export function matchById(id) {
  const m = s.matches.find((x) => x.id === id);
  if (!m) return null;
  return { match: m, reasons: Rules.reasons(m, cfg(), true) };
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

export const isFollowingLeague = (slug) => s.leagues.includes(slug);

export function followLeague(slug) {
  s.leagues = [...new Set([...s.leagues, slug])];
  write('leagues', s.leagues);
  edited('leagues');
}

export function unfollowLeague(slug) {
  s.leagues = s.leagues.filter((x) => x !== slug);
  write('leagues', s.leagues);
  edited('leagues');
}

/** A league's teams: its team list, or failing that the teams in its fixtures. */
export function teamsIn(slug) {
  const list = s.leagueTeams[slug] ?? s.matches.filter((m) => m.comp === slug).flatMap((m) => [m.home, m.away]);
  const seen = new Set();
  return list.filter((t) => { const k = t.id || key(t); return !seen.has(k) && seen.add(k); }).sort((a, b) => a.name.localeCompare(b.name));
}

export function saveLeagueTeams(slug, teams) {
  s.leagueTeams = { ...s.leagueTeams, [slug]: teams };
  write('leagueTeams', s.leagueTeams);
  emit('teams');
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
    leagues: { at: s.stamps.leagues, items: [...s.leagues].sort() },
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
  take('leagues', (r) => { s.leagues = (r.items ?? []).map(String).filter(Boolean); write('leagues', s.leagues); });
  take('big', (r) => { s.big = Array.isArray(r.items) ? r.items.filter((t) => t?.name).map(clean) : null; write('big', s.big); });
  take('muted', (r) => { s.muted = (r.items ?? []).map(String); write('muted', s.muted); });
  take('settings', (r) => {
    const v = r.value ?? {};
    // Settings the phone has and this site doesn't know yet ride along untouched, so an upload from here keeps them.
    const next = { ...s.settings, ...Object.fromEntries(Object.entries(v).filter(([k]) => !(k in DEFAULT_SETTINGS) && k !== 'source')) };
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
  s.follows = []; s.leagues = []; s.big = null; s.muted = [];
  s.stamps = { follows: 0, leagues: 0, big: 0, muted: 0, settings: 0 };
  ['settings', 'follows', 'leagues', 'big', 'muted', 'stamps'].forEach((k) => localStorage.removeItem(P + k));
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
  const choices = ['settings', 'follows', 'leagues', 'big', 'muted', 'stamps', 'local'].reduce((a, k) => a + size(k), 0);
  const fixtures = size('matches') + size('sync');
  const teams = size('catalog') + size('catalogAt') + size('leagueTeams');
  const ratings = size('elo') + size('eloAt') + size('nations') + size('nationAt') + size('tables') + size('tablesAt');
  const other = Object.keys(localStorage).filter((k) => k.startsWith(P + 'drive') || k.startsWith(P + 'account')).reduce((a, k) => a + (localStorage.getItem(k).length + k.length) * 2, 0);
  const syncFile = new TextEncoder().encode(JSON.stringify(snapshot())).length;
  return { choices, fixtures, teams, ratings, other, total: choices + fixtures + teams + ratings + other, syncFile };
}

// ---------- fetching ----------

const H = 3600000, D = 24 * H;
/** Bumped when the stored fixtures gain something (2: scores, scorers and a week of results), to fetch again once. */
const DATA_V = 2;
let running = null;

/** Team lists (weekly), Elo (daily), national ranks (weekly) and league tables (every 3 h): whichever are due. */
let extrasRunning = null;
function extras() {
  if (extrasRunning) return [extrasRunning];
  const st = s.settings;
  const jobs = [];
  if (!s.catalog.length || Date.now() - s.catalogAt > 7 * D || !Object.keys(s.leagueTeams).length) {
    jobs.push(Src.espnTeams().then((bySlug) => {
      const seen = new Set();
      const teams = Object.values(bySlug).flat().filter((t) => !seen.has(t.id) && seen.add(t.id));
      if (teams.length > 50) {
        s.catalog = teams; s.catalogAt = Date.now(); write('catalog', teams); write('catalogAt', s.catalogAt);
        s.leagueTeams = { ...s.leagueTeams, ...bySlug }; write('leagueTeams', s.leagueTeams);
      }
    }).catch(() => {}));
  }
  if (st.eloTopN > 0 && (!Object.keys(s.elo).length || Date.now() - s.eloAt > D)) {
    jobs.push(Src.clubElo().then((r) => { s.elo = r; s.eloAt = Date.now(); write('elo', r); write('eloAt', s.eloAt); cfgCache = null; }).catch(() => {}));
  }
  // League tables: every few hours (they move after each matchday). Last season's comes once a season.
  if ((st.tableOn || st.inFormOn) && (!Object.keys(s.tables).length || Date.now() - s.tablesAt > 3 * H)) {
    jobs.push(Tables.fetchAll(s.tables).then((t) => { if (Object.keys(t).length) { s.tables = t; s.tablesAt = Date.now(); write('tables', t); write('tablesAt', s.tablesAt); cfgCache = null; } }).catch(() => {}));
  }
  if (st.nationTopN > 0 && Date.now() - s.nationAt > 7 * D) {
    jobs.push(Src.nationElo().then((r) => { s.nations = r; s.nationAt = Date.now(); write('nations', r); write('nationAt', s.nationAt); cfgCache = null; }).catch(() => {}));
  }
  if (!jobs.length) return [];
  extrasRunning = Promise.all(jobs).finally(() => { extrasRunning = null; cfgCache = null; emit('extras'); });
  return [extrasRunning];
}

/** True when a match you'd be reminded about should have finished since the last sync (kick-off + 2 h). */
function scoreDue(now) {
  const last = s.sync.at;
  if (now - last < 5 * 60000) return false;
  const due = s.matches.filter((m) => { const done = m.kickoff + 2 * H; return done > last && done <= now && !['FINISHED', 'CANCELLED', 'POSTPONED'].includes(m.status); });
  return due.length > 0 && Rules.relevant(due, cfg()).length > 0;
}

export function syncIfStale() {
  const now = Date.now();
  if (now - s.sync.at > H || !s.matches.length || s.sync.v !== DATA_V || scoreDue(now)) return refresh();
  extras();
  return Promise.resolve(null);
}

/**
 * Fetches fixtures (ESPN, with football-data.org standing in when ESPN doesn't answer), the weekly team lists and
 * Elo. From RESULT_DAYS back, so Results has its scores. Returns an error or null.
 */
export function refresh() {
  if (running) return running;
  running = (async () => {
    s.syncing = true; s.progress = 0; emit('syncing');
    const st = s.settings;
    const now = new Date();
    const from = new Date(now.getTime() - RESULT_DAYS * D);
    const to = new Date(now.getTime() + st.lookAheadDays * D);
    let error = null, result = null;
    try {
      const jobs = extras();
      try { result = [await Src.espnMatches(from, to, (p) => { s.progress = p; emit('progress'); }), 'ESPN']; } catch (e) { error = e.message || 'ESPN failed'; }
      if (!result && st.fdToken.trim()) {
        try { result = [await Src.fdMatches(st.fdToken, from, to), 'football-data.org']; } catch (e) {
          error = [400, 401, 403].includes(e.status) ? 'football-data.org rejected the token' : e.status === 429 ? 'football-data.org rate limit, try again in a minute' : `${error}; football-data.org failed too`;
        }
      }
      if (result) {
        const [list, source] = result;
        s.matches = list.sort(Rules.byOrder);
        write('matches', s.matches);
        s.sync = { at: Date.now(), source, error: null, count: list.length, fallback: source !== 'ESPN' ? error : null, v: DATA_V };
      } else {
        s.sync = { ...s.sync, error: error || "Couldn't update fixtures" };
      }
      write('sync', s.sync);
      // Fixtures first; the team lists and ratings land when they land (ClubElo can be slow).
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
  Object.values(s.leagueTeams).flat().forEach(add);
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
