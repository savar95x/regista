// Team sheets (Lineups.kt): ESPN's match summary (…/{competition}/summary?event={id}), fetched when a match page opens
// and kept in memory. ESPN lists them once they're announced (about an hour before kick-off) and keeps them after the
// match. A football-data.org match ("fd:" id) is looked up on ESPN's day scoreboards first, for its ESPN id.

import { norm } from './names.js?v=6';
import { parseScoreboard } from './sources.js?v=6';
import { key } from './rules.js?v=6';

const ESPN = 'https://site.api.espn.com/apis/site/v2/sports/soccer';
const ESPN_PROXY = './x/espn/apis/site/v2/sports/soccer';

async function get(path) {
  // ESPN usually answers browsers directly; the same-origin proxy is the fallback.
  for (const base of [ESPN, ESPN_PROXY]) {
    try {
      const r = await fetch(`${base}${path}`, { signal: AbortSignal.timeout(15000) });
      if (r.ok) return r.json();
      if (r.status === 404) throw Object.assign(new Error('HTTP 404'), { final: true });
    } catch (e) { if (e.final) throw e; }
  }
  throw new Error("ESPN didn't answer");
}

/** By match id: { state: 'loading' | 'ready' | 'none' | 'failed', lineups?, events? }. */
export const sheets = new Map();
const listeners = new Set();
export const onChange = (f) => listeners.add(f);
const emit = () => listeners.forEach((f) => f());

export const available = (m) => !String(m.comp).startsWith('fd.');

export async function load(m, force = false) {
  if (!available(m)) return;
  const now = sheets.get(m.id);
  if (!force && now && (now.state === 'ready' || now.state === 'loading' || (now.state === 'none' && m.status === 'FINISHED'))) return;
  sheets.set(m.id, { ...now, state: now?.state === 'ready' ? 'ready' : 'loading' });
  emit();
  try {
    const fd = String(m.id).startsWith('fd:');
    let twin = null;
    if (fd) twin = await find(m);
    else if (m.status === 'FINISHED' && !(m.events ?? []).length) twin = await find(m).catch(() => null);
    const espnId = fd ? twin?.id : m.id;
    const lineups = espnId ? parse(await get(`/${m.comp}/summary?event=${espnId}`)) : null;
    sheets.set(m.id, { state: lineups ? 'ready' : 'none', lineups, events: twin?.events?.length && !(m.events ?? []).length ? twin.events : null });
  } catch {
    sheets.set(m.id, { state: 'failed' });
  }
  emit();
}

const ymd = (t) => new Date(t).toISOString().slice(0, 10).replace(/-/g, '');

/** ESPN's copy of [m]: its scoreboard from the day before kick-off to the day after, matched by id or teams. */
async function find(m) {
  const days = [-1, 0, 1].map((d) => ymd(m.kickoff + d * 86400000));
  const res = await Promise.allSettled(days.map((d) => get(`/${m.comp}/scoreboard?dates=${d}`).then((r) => parseScoreboard(m.comp, r))));
  if (res.every((r) => r.status === 'rejected')) throw new Error('scoreboard');
  return pick(m, res.flatMap((r) => (r.status === 'fulfilled' ? r.value : [])));
}

export function pick(m, list) {
  const same = list.find((x) => x.id === m.id);
  if (same) return same;
  const near = list.filter((x) => Math.abs(x.kickoff - m.kickoff) < 6 * 3600000);
  const both = near.find((x) => key(x.home) === key(m.home) && key(x.away) === key(m.away));
  if (both) return both;
  const one = near.filter((x) => key(x.home) === key(m.home) || key(x.away) === key(m.away));
  return one.length === 1 ? one[0] : null;
}

/** ESPN position codes ("G", "CD-L", "LB", "DM", "AM-R", "F", "CF-L", "LW") → GK / DF / MF / FW. */
export function line(code) {
  const c = String(code || '').toUpperCase().split('-')[0];
  if (!c || c === 'SUB') return ''; // ESPN lists the bench as "SUB": no line to show
  if (c === 'G' || c === 'GK') return 'GK';
  if (['F', 'CF', 'ST', 'S', 'SS', 'LF', 'RF', 'W', 'LW', 'RW', 'FW'].includes(c)) return 'FW';
  if (c.endsWith('B') || c.startsWith('CD') || c === 'D' || c === 'DF' || c === 'SW') return 'DF';
  if (c.includes('M')) return 'MF';
  return '';
}

/** 0 GK, 1 defence, 2 holding midfield, 3 midfield, 4 attacking midfield, 5 attack. */
export function row(p) {
  const c = String(p.pos || '').toUpperCase().split('-')[0];
  const byLine = (l) => ({ GK: 0, DF: 1, FW: 5 }[l] ?? 3);
  if (!c) return byLine(p.line);
  if (c === 'G' || c === 'GK') return 0;
  if (['DM', 'CDM', 'LDM', 'RDM'].includes(c)) return 2;
  if (['AM', 'CAM', 'LAM', 'RAM'].includes(c)) return 4;
  return byLine(line(p.pos));
}

/** Left to right: 0 wide left ("LB", "LW"), 1 inside left ("CD-L"), 2 centre, 3 inside right, 4 wide right. */
export function side(code) {
  const c = String(code || '').toUpperCase();
  if (c.length >= 2 && c.length <= 3 && c.startsWith('L')) return 0;
  if (c.endsWith('-L')) return 1;
  if (c.endsWith('-R')) return 3;
  if (c.length >= 2 && c.length <= 3 && c.startsWith('R')) return 4;
  return 2;
}

/** The starting eleven as rows, goalkeeper first, each left to right; empty rows left out. */
export function rows(starters) {
  const by = new Map();
  for (const p of starters) { const r = row(p); if (!by.has(r)) by.set(r, []); by.get(r).push(p); }
  return [...by.keys()].sort((a, b) => a - b).map((k) => by.get(k).sort((a, b) => side(a.pos) - side(b.pos) || a.place - b.place));
}

/** The name under a player on the pitch: the surname, particles kept ("van Dijk"), or a one-word name. */
export function surname(p) {
  if (p.short) return p.short.includes('. ') ? p.short.slice(p.short.indexOf('. ') + 2) : p.short;
  const parts = String(p.name).trim().split(/\s+/).filter(Boolean);
  if (parts.length <= 1) return p.name;
  const particles = new Set(['van', 'von', 'de', 'der', 'den', 'da', 'di', 'dos', 'das', 'del', 'la', 'le', 'ten', 'ter', 'al', 'el', 'bin']);
  let i = parts.length - 1;
  while (i > 1 && particles.has(parts[i - 1].toLowerCase())) i--;
  return parts.slice(i).join(' ');
}

/** The scoreboard writes "K. Havertz", the team sheet "Kai Havertz": match on the surname. */
export function sameName(event, player) {
  const last = (s) => norm(String(s).trim().split(' ').pop().split('.').pop());
  return !!event && !!player && (norm(event) === norm(player) || last(event) === last(player));
}

const ASSISTED = /Assisted by (.+?)(?:\s+(?:with|following|after)\b|\.(?=\s|$)|$)/;

/** Who set up each goal, from the summary's keyEvents ("… Assisted by Bukayo Saka with a cross."). */
function assists(root) {
  const out = [];
  for (const e of root.keyEvents ?? []) {
    const kind = `${e.type?.text ?? ''} ${e.type?.type ?? ''}`.toLowerCase();
    const goal = e.scoringPlay || kind.includes('goal');
    if (!goal || kind.includes('own') || kind.includes('miss') || kind.includes('saved') || e.shootout) continue;
    const by = String(e.text ?? '').match(ASSISTED)?.[1]?.trim().replace(/\.$/, '');
    const scorer = (e.participants ?? []).map((p) => p.athlete?.displayName).find(Boolean);
    if (!by || !scorer || sameName(by, scorer)) continue;
    out.push({ minute: e.clock?.displayValue || '', scorer, by });
  }
  return out;
}

/** Both team sheets, or null when either side has no starting eleven. */
export function parse(root) {
  const rosters = root.rosters ?? [];
  const box = root.boxscore?.teams ?? [];
  const order = ['GK', 'DF', 'MF', 'FW', ''];
  const sideOf = (home) => {
    const ha = home ? 'home' : 'away';
    const r = rosters.find((x) => x.homeAway === ha) ?? rosters[home ? 0 : 1];
    if (!r) return null;
    const players = (r.roster ?? []).map((p) => {
      const a = p.athlete;
      const name = a?.displayName || a?.fullName;
      if (!name) return null;
      const pos = p.position?.abbreviation || a.position?.abbreviation || '';
      const assistsStat = (p.stats ?? []).find((st) => st.name === 'goalAssists')?.value;
      return {
        name, number: String(p.jersey || a.jersey || ''), line: line(pos), starter: !!p.starter,
        cameOn: !!p.subbedIn, wentOff: !!p.subbedOut, place: Number(p.formationPlace) > 0 ? Number(p.formationPlace) : 99,
        pos, short: a.shortName || '', assists: Number.isFinite(Number(assistsStat)) ? Math.trunc(Number(assistsStat)) : 0,
      };
    }).filter(Boolean);
    const starters = players.filter((p) => p.starter);
    if (starters.length < 7) return null;
    const t = (r.team?.color ? r.team : null) ?? (box.find((x) => x.homeAway === ha) ?? box[home ? 0 : 1])?.team;
    return {
      starters: starters.sort((a, b) => order.indexOf(a.line) - order.indexOf(b.line) || a.place - b.place),
      bench: players.filter((p) => !p.starter).sort((a, b) => (b.cameOn - a.cameOn) || order.indexOf(a.line) - order.indexOf(b.line)),
      color: t?.color || '', alt: t?.alternateColor || '',
    };
  };
  const home = sideOf(true), away = sideOf(false);
  if (!home || !away) return null;
  // Only assists by someone on either team sheet: a commentary line can end in other words ("… confirmed").
  const all = [...home.starters, ...home.bench, ...away.starters, ...away.bench];
  return { home, away, assists: assists(root).filter((a) => all.some((p) => sameName(a.by, p.name))) };
}

/** The assist for goal [e]: same scorer at the same minute, or the scorer's only assisted goal if it's their only goal. */
export function assistFor(e, evs, list) {
  if (e.kind !== 'GOAL' && e.kind !== 'PENALTY') return null;
  const digits = (s) => String(s).replace(/\D/g, '');
  const mine = list.filter((a) => sameName(e.player, a.scorer));
  const at = mine.find((a) => digits(a.minute) === digits(e.minute));
  if (at) return at;
  const goals = evs.filter((x) => (x.kind === 'GOAL' || x.kind === 'PENALTY') && sameName(x.player, e.player)).length;
  return mine.length === 1 && goals === 1 && !mine.some((a) => evs.some((x) => digits(x.minute) === digits(a.minute))) ? mine[0] : null;
}

/** How many goals a player set up: the roster's own count, or the goals ESPN credits to them, whichever is more. */
export function assistCounter(team, list) {
  const all = [...team.starters, ...team.bench];
  const ours = list.filter((a) => all.some((p) => sameName(a.scorer, p.name)));
  return (p) => Math.max(p.assists || 0, ours.filter((a) => sameName(a.by, p.name)).length);
}

/** Both kit colours ('#rrggbb' or null). When the two look alike, the away side takes its second colour, or none. */
export function kits(l) {
  const hex = (s) => (/^#?[0-9a-f]{6}$/i.test(s || '') ? `#${s.replace('#', '')}` : null);
  const rgb = (h) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16) / 255);
  const far = (a, b) => Math.hypot(...rgb(a).map((v, i) => v - rgb(b)[i])) > 0.3;
  const home = hex(l.home.color);
  let away = hex(l.away.color);
  if (home && away && !far(home, away)) { const alt = hex(l.away.alt); away = alt && far(home, alt) ? alt : null; }
  return [home, away];
}

/** Dark text on a light kit, white on a dark one. */
export function inkOn(hex) {
  const [r, g, b] = [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16) / 255).map((c) => (c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4));
  return 0.2126 * r + 0.7152 * g + 0.0722 * b > 0.45 ? '#1A1A1A' : '#FFFFFF';
}
