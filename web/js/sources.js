// Fixtures and ratings (Sources.kt). ESPN's scoreboard answers browsers directly; everything without CORS goes
// through same-origin rewrites on apps.savar.is-a.dev (react-apps/vercel.json): ./x/espn, ./x/clubelo, ./x/elonat, ./x/fd.

import * as Comps from './comps.js?v=6';
import { canonical, same } from './names.js?v=6';

const ESPN = 'https://site.api.espn.com/apis/site/v2/sports/soccer';
const ESPN_PROXY = './x/espn/apis/site/v2/sports/soccer';

export class SourceError extends Error {}
export class HttpError extends Error {
  constructor(status) { super(`HTTP ${status}`); this.status = status; }
}

async function get(url, { headers = {}, timeout = 15000, text = false } = {}) {
  const r = await fetch(url, { headers, signal: AbortSignal.timeout(timeout) });
  if (!r.ok) throw new HttpError(r.status);
  return text ? r.text() : r.json();
}

/** Runs [tasks] (functions returning promises) at most [n] at a time. */
async function pool(tasks, n = 6) {
  const out = new Array(tasks.length);
  let i = 0;
  await Promise.all(Array.from({ length: Math.min(n, tasks.length) }, async () => {
    while (i < tasks.length) {
      const k = i++;
      try { out[k] = { ok: true, value: await tasks[k]() }; } catch (e) { out[k] = { ok: false, error: e }; }
    }
  }));
  return out;
}

function espnTeam(o, nation) {
  if (!o) return null;
  const id = String(o.id ?? '');
  const name = o.displayName || o.name || '';
  if (!id || !name) return null;
  return {
    id, name,
    short: o.shortDisplayName || name,
    abbr: o.abbreviation || '',
    logo: o.logo || o.logos?.[0]?.href || '',
    nation,
  };
}

export function parseScoreboard(slug, root) {
  const leagueName = root.leagues?.[0]?.name || '';
  const nation = Comps.isInternational(slug);
  const out = [];
  for (const e of root.events ?? []) {
    try {
      const comp = e.competitions?.[0];
      if (!comp) continue;
      const cs = comp.competitors ?? [];
      const homeO = cs.find((c) => c.homeAway === 'home') ?? cs[0];
      const awayO = cs.find((c) => c.homeAway === 'away') ?? cs[1];
      const home = espnTeam(homeO?.team, nation);
      const away = espnTeam(awayO?.team, nation);
      const kickoff = Date.parse(e.date || comp.date);
      if (!home || !away || !Number.isFinite(kickoff) || !e.id) continue;
      const type = (comp.status ?? e.status)?.type ?? {};
      const tn = String(type.name ?? '').toUpperCase();
      const status = tn.includes('POSTPONED') || tn.includes('DELAYED') ? 'POSTPONED'
        : tn.includes('CANCEL') || tn.includes('ABANDON') || tn.includes('FORFEIT') ? 'CANCELLED'
          : type.state === 'in' ? 'LIVE'
            : type.state === 'post' || type.completed ? 'FINISHED' : 'SCHEDULED';
      const notes = (comp.notes ?? []).map((n) => n.headline).filter(Boolean);
      const final = status === 'FINISHED';
      const num = (x) => { const n = parseInt(String(x ?? '').trim(), 10); return Number.isFinite(n) ? n : null; };
      const seasonSlug = e.season?.slug || '';
      const stageText = notes[0] || '';
      out.push({
        id: String(e.id),
        comp: slug,
        compName: Comps.name(slug, leagueName || slug),
        kickoff, home, away,
        stage: stageText || (seasonSlug ? seasonSlug.replace(/-/g, ' ').replace(/^./, (c) => c.toUpperCase()) : ''),
        stageRank: Math.max(Comps.stageRank(stageText), Comps.stageRank(seasonSlug)),
        venue: comp.venue?.fullName || '',
        status,
        timeTbd: comp.timeValid === false,
        homeScore: final ? num(homeO?.score) : null,
        awayScore: final ? num(awayO?.score) : null,
        homePens: final ? num(homeO?.shootoutScore) : null,
        awayPens: final ? num(awayO?.shootoutScore) : null,
        events: final ? events(comp, String(homeO?.team?.id ?? '')) : [],
      });
    } catch { /* skip odd events */ }
  }
  return out;
}

/**
 * Goals and red cards from a competition's "details" (Sources.kt events): { minute, home, kind, player }, kind GOAL,
 * PENALTY, OWN_GOAL or RED_CARD. Shoot-out kicks and yellow cards are left out.
 */
export function events(comp, homeId) {
  const out = [];
  for (const d of comp.details ?? []) {
    const text = String(d.type?.text ?? '').toLowerCase();
    if (d.shootout || text.includes('shootout') || text.includes('missed') || text.includes('saved')) continue;
    let kind;
    if (d.redCard || text.includes('red card')) kind = 'RED_CARD';
    else if (!d.scoringPlay && !text.includes('goal') && !text.includes('penalty - scored')) continue;
    else if (d.ownGoal || text.includes('own goal')) kind = 'OWN_GOAL';
    else if (d.penaltyKick || text.includes('penalty')) kind = 'PENALTY';
    else kind = 'GOAL';
    const a = d.athletesInvolved?.[0];
    out.push({ minute: d.clock?.displayValue || '', home: String(d.team?.id ?? '') === homeId, kind, player: a?.shortName || a?.displayName || '' });
  }
  return out;
}

const pad = (n) => String(n).padStart(2, '0');
const ymd = (d) => `${d.getUTCFullYear()}${pad(d.getUTCMonth() + 1)}${pad(d.getUTCDate())}`;

/** The days (YYYYMMDD) of month [m] (YYYYMM) inside [from, to]. */
function days(m, from, to) {
  const out = [];
  const d = new Date(Date.UTC(Number(m.slice(0, 4)), Number(m.slice(4)) - 1, 1));
  const lo = Date.UTC(from.getUTCFullYear(), from.getUTCMonth(), from.getUTCDate());
  while (`${d.getUTCFullYear()}${pad(d.getUTCMonth() + 1)}` === m) {
    if (d.getTime() >= lo && d <= to) out.push(ymd(d));
    d.setUTCDate(d.getUTCDate() + 1);
  }
  return out;
}

/** Months (YYYYMM) touching [from, to]. ESPN rejects date ranges since Dec 2026, but answers whole months. */
function months(from, to) {
  const out = [];
  const d = new Date(Date.UTC(from.getUTCFullYear(), from.getUTCMonth(), 1));
  while (d <= to) {
    out.push(`${d.getUTCFullYear()}${pad(d.getUTCMonth() + 1)}`);
    d.setUTCMonth(d.getUTCMonth() + 1);
  }
  return out;
}

/**
 * Every competition, one request per competition and month. A month that fails is asked again day by day (if a
 * test day answers), so one kind of request breaking doesn't cost a competition. Throws when no big league answers.
 */
export async function espnMatches(from, to, onProgress) {
  const ms = months(from, to);
  let coreOk = 0, done = 0, why = '';
  const fetchOne = (c, dates) => async () => {
    try {
      const list = parseScoreboard(c.slug, await get(`${ESPN}/${c.slug}/scoreboard?dates=${dates}&limit=500`));
      if (c.core) coreOk++;
      return list;
    } catch (e) {
      why ||= e.status ? `HTTP ${e.status}` : e.name === 'TimeoutError' ? 'timed out' : 'no connection';
      throw e;
    }
  };
  const asks = Comps.ALL.flatMap((c) => ms.map((m) => [c, m]));
  const total = asks.length;
  const res = await pool(asks.map(([c, m]) => async () => { try { return await fetchOne(c, m)(); } finally { onProgress?.(++done / total); } }), 8);
  const failed = asks.filter((_, i) => !res[i].ok);
  let byDay = [];
  if (failed.length) {
    const probe = Comps.ALL.find((c) => c.core);
    const ok = await fetchOne(probe, ymd(new Date()))().then(() => true, () => false);
    if (ok) byDay = await pool(failed.flatMap(([c, m]) => days(m, from, to).map((d) => fetchOne(c, d))), 8);
  }
  if (coreOk === 0) throw new SourceError(`ESPN didn't answer${why ? ` (${why})` : ''}`);
  const seen = new Set();
  const lo = from.getTime(), hi = to.getTime();
  return [...res, ...byDay].filter((r) => r.ok).flatMap((r) => r.value)
    .filter((m) => m.kickoff >= lo && m.kickoff <= hi && !seen.has(m.id) && seen.add(m.id));
}

/** One league's teams (club or national list). */
export async function leagueTeams(slug, nation = false) {
  const root = await get(`${ESPN_PROXY}/${slug}/teams?limit=500`);
  return (root.sports?.[0]?.leagues?.[0]?.teams ?? []).map((t) => espnTeam(t.team, nation)).filter(Boolean);
}

/** Each list's teams by slug: club leagues then national-team lists. Lists that fail are left out. */
export async function espnTeams() {
  const lists = [...Comps.clubLeagues.map((s) => [s, false]), ...Comps.nationLists.map((s) => [s, true])];
  const res = await pool(lists.map(([slug, nation]) => () => leagueTeams(slug, nation)), 5);
  const out = {};
  lists.forEach(([slug], i) => { if (res[i].ok && res[i].value.length) out[slug] = res[i].value; });
  return out;
}

/** Player search, best-effort: [{ id, name, subtitle, club, nation }]. */
export async function searchPlayers(query, catalog) {
  let hits = [];
  try {
    const root = await get(`https://site.web.api.espn.com/apis/search/v2?query=${encodeURIComponent(query.trim())}&limit=10&type=player`, { timeout: 8000 });
    hits = (root.results ?? []).filter((r) => String(r.type).toLowerCase() === 'player').flatMap((r) => r.contents ?? [])
      .filter((c) => `${c.sport} ${c.defaultLeagueSlug} ${c.uid} ${c.link?.web ?? ''}`.toLowerCase().match(/soccer|s:600/))
      .slice(0, 6);
  } catch { return []; }
  const out = await Promise.all(hits.map(async (c) => {
    const id = c.uid?.match(/a:(\d+)/)?.[1] || c.link?.web?.match(/\/id\/(\d+)/)?.[1] || c.id || '';
    const name = c.displayName || c.name || '';
    const subtitle = c.subtitle || '';
    let club = catalog.find((t) => !t.nation && subtitle && same(t.name, subtitle)) ?? null;
    let nation = null;
    if (id) {
      try {
        const a = (await get(`https://site.web.api.espn.com/apis/common/v3/sports/soccer/athletes/${id}`, { timeout: 8000 })).athlete;
        if (a?.team) {
          const found = espnTeam(a.team, false);
          club = catalog.find((t) => t.id === String(a.team.id) && !t.nation)
            ?? (found && (catalog.find((t) => !t.nation && same(t.name, found.name)) ?? found)) ?? club;
        }
        const country = a?.citizenship || a?.flag?.alt || a?.citizenshipCountry?.name || '';
        if (country) nation = catalog.find((t) => t.nation && same(t.name, country)) ?? null;
      } catch { /* fine */ }
    }
    return name ? { id, name, subtitle, club, nation } : null;
  }));
  return out.filter(Boolean);
}

// ---------- football-data.org (fallback, needs a free token) ----------

export async function fdMatches(token, from, to) {
  if (!token.trim()) throw new SourceError('No football-data.org token');
  const out = [];
  const day = (d) => d.toISOString().slice(0, 10);
  let start = new Date(from);
  while (start <= to) {
    const end = new Date(Math.min(start.getTime() + 9 * 86400000, to.getTime()));
    const root = await get(`./x/fd/v4/matches?dateFrom=${day(start)}&dateTo=${day(end)}`, { headers: { 'X-Auth-Token': token.trim() } });
    for (const m of root.matches ?? []) {
      const code = m.competition?.code || '';
      const slug = Comps.footballData[code] ?? `fd.${code}`;
      const nation = Comps.isInternational(slug);
      const t = (o) => (o && o.id != null && o.name ? { id: `fd:${o.id}`, name: o.name, short: o.shortName || o.name, abbr: o.tla || '', logo: o.crest || '', nation } : null);
      const home = t(m.homeTeam), away = t(m.awayTeam), kickoff = Date.parse(m.utcDate);
      if (!home || !away || !Number.isFinite(kickoff)) continue;
      const st = m.status;
      const final = st === 'FINISHED' || st === 'AWARDED';
      const sc = m.score ?? {};
      const n = (x) => (Number.isFinite(x) ? x : null);
      // With a shoot-out, fullTime counts the penalties too: the match score is regular + extra time.
      const shootout = sc.duration === 'PENALTY_SHOOTOUT' && n(sc.penalties?.home) != null;
      const goals = (side) => (!shootout ? n(sc.fullTime?.[side]) : n(sc.regularTime?.[side]) != null
        ? sc.regularTime[side] + (n(sc.extraTime?.[side]) ?? 0) : n(sc.fullTime?.[side]) != null ? sc.fullTime[side] - (sc.penalties[side] ?? 0) : null);
      out.push({
        id: `fd:${m.id}`, comp: slug, compName: Comps.name(slug, m.competition?.name || ''), kickoff, home, away,
        stage: String(m.stage || '').toLowerCase().replace(/_/g, ' ').replace(/^./, (c) => c.toUpperCase()),
        stageRank: Comps.stageRank(m.stage || ''), venue: m.venue || '',
        status: ['IN_PLAY', 'PAUSED', 'LIVE'].includes(st) ? 'LIVE' : ['FINISHED', 'AWARDED'].includes(st) ? 'FINISHED'
          : ['POSTPONED', 'SUSPENDED'].includes(st) ? 'POSTPONED' : st === 'CANCELLED' ? 'CANCELLED' : 'SCHEDULED',
        timeTbd: false,
        homeScore: final ? goals('home') : null,
        awayScore: final ? goals('away') : null,
        homePens: final && shootout ? n(sc.penalties.home) : null,
        awayPens: final && shootout ? n(sc.penalties.away) : null,
        events: [],
      });
    }
    start = new Date(end.getTime() + 86400000);
  }
  const seen = new Set();
  return out.filter((m) => !seen.has(m.id) && seen.add(m.id));
}

// ---------- Elo ----------

/** ClubElo: canonical club name → rank (1 = strongest). */
export async function clubElo() {
  const csv = await get(`./x/clubelo/${new Date().toISOString().slice(0, 10)}`, { text: true, timeout: 20000 });
  const lines = csv.split(/\r?\n/).filter((l) => l.trim());
  const header = lines[0].split(',').map((h) => h.trim().toLowerCase());
  const iClub = header.indexOf('club'), iElo = header.indexOf('elo');
  if (iClub < 0 || iElo < 0) throw new SourceError('ClubElo format changed');
  const rows = lines.slice(1).map((l) => l.split(',')).map((p) => [p[iClub]?.trim(), parseFloat(p[iElo])])
    .filter(([c, e]) => c && Number.isFinite(e)).sort((a, b) => b[1] - a[1]);
  const out = {};
  rows.forEach(([club], i) => { const k = canonical(club); if (!(k in out)) out[k] = i + 1; });
  if (Object.keys(out).length < 50) throw new SourceError('ClubElo returned too little');
  return out;
}

/** Built-in national-team order (World Football Elo, approx. late 2026), used until eloratings.net answers. */
export const NATIONS_FALLBACK = Object.fromEntries([
  'Spain', 'Argentina', 'France', 'England', 'Brazil', 'Portugal', 'Netherlands', 'Colombia', 'Germany',
  'Croatia', 'Italy', 'Belgium', 'Uruguay', 'Norway', 'Japan', 'Switzerland', 'Ecuador', 'Denmark', 'Mexico',
  'Morocco', 'Turkey', 'Austria', 'United States', 'Senegal', 'Iran', 'Paraguay', 'South Korea', 'Serbia',
  'Ukraine', 'Poland', 'Australia', 'Canada', 'Sweden', 'Hungary', 'Scotland', 'Czechia', 'Greece',
  'Wales', 'Nigeria', 'Egypt', 'Algeria', 'Ivory Coast', 'Peru', 'Chile', 'Venezuela', 'Ireland',
].map((n, i) => [canonical(n), i + 1]));

/** eloratings.net: en.teams.tsv maps codes to names; World.tsv lists teams best first. Columns found by shape. */
export async function nationElo() {
  const names = new Map();
  for (const line of (await get('./x/elonat/en.teams.tsv', { text: true })).split('\n')) {
    const p = line.split('\t');
    if (p.length >= 2 && p[0].trim() && p[1].trim()) names.set(p[0].trim(), p[1].trim());
  }
  const rows = [];
  for (const line of (await get('./x/elonat/World.tsv', { text: true })).split('\n')) {
    const p = line.split('\t').map((s) => s.trim());
    const ci = p.findIndex((s) => names.has(s));
    if (ci < 0) continue;
    const rating = p.slice(ci + 1).map(Number).find((r) => Number.isInteger(r) && r >= 500 && r <= 3000);
    if (rating) rows.push([names.get(p[ci]), rating]);
  }
  if (rows.length < 100) throw new SourceError('eloratings.net format changed');
  const out = {};
  rows.sort((a, b) => b[1] - a[1]).forEach(([n], i) => { const k = canonical(n); if (!(k in out)) out[k] = i + 1; });
  return out;
}
