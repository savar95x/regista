// League tables (Tables.kt): ESPN standings for the big five, this season's every few hours and last season's once a
// season, for the six-pointer, top-4 and in-form rules in rules.js.

import { C } from './comps.js?v=5';
import { canonical } from './names.js?v=5';

const BASES = ['https://site.api.espn.com/apis/v2/sports/soccer', './x/espn/apis/v2/sports/soccer'];

export const leagues = [C.EPL, C.LALIGA, C.SERIE_A, C.BUNDESLIGA, C.LIGUE_1];
/** Games a club must have played before the table counts (the first weeks are noise). */
export const MIN_PLAYED = 6;
/** "In the race": within this many points of 4th. */
export const RACE_GAP = 3;
/** A six-pointer: two clubs in the race within this many points of each other. */
export const CLOSE_GAP = 3;
/** In form: at least this many places above last season's finish, and no lower than FORM_MAX_RANK now. */
export const FORM_CLIMB = 5;
export const FORM_MAX_RANK = 8;

async function get(path) {
  for (const base of BASES) {
    try {
      const r = await fetch(`${base}${path}`, { signal: AbortSignal.timeout(15000) });
      if (r.ok) return r.json();
    } catch { /* next */ }
  }
  throw new Error("ESPN didn't answer");
}

/** One standings response: { season, rows best first } with rows { id, key, name, rank, points, played }. */
export function parse(root) {
  const standings = root.children?.[0]?.standings ?? root.standings;
  const season = Number(standings?.season) > 0 ? Number(standings.season) : Number(root.season?.year) || 0;
  const rows = [];
  for (const e of standings?.entries ?? []) {
    const name = e.team?.displayName || e.team?.name;
    if (!name) continue;
    const st = {};
    for (const x of e.stats ?? []) { const n = x.name || x.type; if (n && x.value != null) st[n] = Number(x.value); }
    if (!Number.isFinite(st.points)) continue;
    rows.push({ id: String(e.team.id ?? ''), key: canonical(name), name, rank: Math.trunc(st.rank || 0), points: Math.trunc(st.points), played: Math.trunc(st.gamesPlayed || 0) });
  }
  rows.sort((a, b) => (a.rank > 0 ? a.rank : 1e9) - (b.rank > 0 ? b.rank : 1e9) || b.points - a.points);
  return { season, rows: rows.map((r, i) => (r.rank > 0 ? r : { ...r, rank: i + 1 })) };
}

/** Fresh tables by slug. Last season's comes from [old] when it's for the right year. A league that fails keeps its old table. */
export async function fetchAll(old = {}) {
  const out = {};
  await Promise.all(leagues.map(async (slug) => {
    try {
      const { season, rows } = parse(await get(`/${slug}/standings`));
      if (rows.length < 10) throw new Error('short table');
      const prev = old[slug];
      const lastSeason = season - 1;
      let last = [];
      if (prev && prev.lastSeason === lastSeason && prev.last?.length) last = prev.last;
      else if (season > 0) {
        try { const p = parse(await get(`/${slug}/standings?season=${lastSeason}`)).rows; if (p.length >= 10) last = p; } catch { /* none */ }
      }
      out[slug] = { slug, season, rows, lastSeason: last.length ? lastSeason : 0, last };
    } catch {
      if (old[slug]) out[slug] = old[slug];
    }
  }));
  return out;
}

/** Where each club stands this season, by ESPN id and canonical name: { league, rank, points, played, fourth, lastRank, size }. */
export function index(tables) {
  const byId = new Map(), byKey = new Map();
  for (const t of Object.values(tables ?? {})) {
    if (!t.rows?.length || t.rows.length < 4) continue;
    const fourth = t.rows[3].points;
    const lastById = new Map((t.last ?? []).map((r) => [r.id, r.rank]));
    const lastByKey = new Map((t.last ?? []).map((r) => [r.key, r.rank]));
    for (const r of t.rows) {
      const lastRank = !t.last?.length ? null : lastById.get(r.id) ?? lastByKey.get(r.key) ?? t.last.length + 1;
      const spot = { league: t.slug, rank: r.rank, points: r.points, played: r.played, fourth, lastRank, size: t.rows.length };
      if (r.id) byId.set(r.id, spot);
      if (!byKey.has(r.key)) byKey.set(r.key, spot);
    }
  }
  return { of: (t) => (t.nation ? null : byId.get(t.id) ?? byKey.get(canonical(t.name)) ?? null), empty: !byId.size && !byKey.size };
}

export const settled = (s) => s.played >= MIN_PLAYED;
export const topFour = (s) => !!s && settled(s) && s.rank <= 4;
export const inRace = (s) => !!s && settled(s) && (s.rank <= 4 || s.points >= s.fourth - RACE_GAP);
export const inForm = (s) => !!s && settled(s) && s.lastRank != null && s.rank <= FORM_MAX_RANK && s.lastRank - s.rank >= FORM_CLIMB;

export function ordinal(n) {
  const suffix = n % 100 >= 11 && n % 100 <= 13 ? 'th' : { 1: 'st', 2: 'nd', 3: 'rd' }[n % 10] ?? 'th';
  return `${n}${suffix}`;
}
