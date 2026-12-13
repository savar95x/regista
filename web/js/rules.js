// The product logic (Rules.kt): why a match is worth a reminder. Teams are plain objects
// { id, name, short, abbr, logo, nation }; follows are { team, mode: 'ALL' | 'BIG' }.

import { canonical } from './names.js';
import { C, shortName } from './comps.js';

export const key = (t) => canonical(t?.name);

const SHORT = {
  'Atlético Madrid': 'Atlético', 'Manchester United': 'Man United', 'Manchester City': 'Man City',
  'Tottenham Hotspur': 'Spurs', 'Bayern Munich': 'Bayern', 'Borussia Dortmund': 'Dortmund',
  'Paris Saint-Germain': 'PSG', 'Internazionale': 'Inter', 'AC Milan': 'Milan', 'FC Porto': 'Porto',
};

export const defaultBigTeams = [
  ...['Real Madrid', 'Barcelona', 'Atlético Madrid', 'Manchester United', 'Manchester City', 'Liverpool',
    'Arsenal', 'Chelsea', 'Tottenham Hotspur', 'Bayern Munich', 'Borussia Dortmund', 'Paris Saint-Germain',
    'Juventus', 'Internazionale', 'AC Milan', 'Napoli', 'Benfica', 'FC Porto', 'Ajax']
    .map((n) => ({ id: '', name: n, short: SHORT[n] ?? n, abbr: '', logo: '', nation: false })),
  ...['Spain', 'France', 'England', 'Argentina', 'Brazil', 'Portugal', 'Germany', 'Netherlands', 'Italy',
    'Belgium', 'Croatia', 'Uruguay']
    .map((n) => ({ id: '', name: n, short: n, abbr: '', logo: '', nation: true })),
];

const DERBIES = [
  ['Real Madrid', 'Barcelona', 'El Clásico'],
  ['Real Madrid', 'Atlético Madrid', 'Madrid derby'],
  ['Manchester United', 'Manchester City', 'Manchester derby'],
  ['Manchester United', 'Liverpool', 'North West derby'],
  ['Liverpool', 'Everton', 'Merseyside derby'],
  ['Arsenal', 'Tottenham Hotspur', 'North London derby'],
  ['Internazionale', 'AC Milan', 'Derby della Madonnina'],
  ['Juventus', 'Internazionale', "Derby d'Italia"],
  ['Roma', 'Lazio', 'Derby della Capitale'],
  ['Borussia Dortmund', 'Bayern Munich', 'Der Klassiker'],
  ['Paris Saint-Germain', 'Marseille', 'Le Classique'],
  ['Benfica', 'FC Porto', 'O Clássico'],
  ['Benfica', 'Sporting CP', 'Lisbon derby'],
  ['Ajax', 'Feyenoord', 'De Klassieker'],
  ['Sevilla', 'Real Betis', 'Seville derby'],
  ['Celtic', 'Rangers', 'Old Firm'],
  ['Argentina', 'Brazil', 'Superclásico de las Américas'],
  ['Spain', 'Portugal', 'Iberian derby'],
  ['England', 'Germany', 'England v Germany'],
  ['Germany', 'Netherlands', 'Germany v Netherlands'],
].map(([a, b, n]) => [canonical(a), canonical(b), n]);

export function derbyName(m) {
  const h = key(m.home), a = key(m.away);
  return DERBIES.find(([x, y]) => (h === x && a === y) || (h === y && a === x))?.[2] ?? null;
}

const KNOCKOUT_MIN = {
  [C.UCL]: 2, [C.UEL]: 3, [C.UECL]: 4, [C.SUPER_CUP]: 0, [C.WORLD_CUP]: 1, [C.EURO]: 2, [C.COPA_AMERICA]: 3,
  [C.NATIONS]: 3, [C.CLUB_WC]: 2, [C.FA_CUP]: 4, [C.LEAGUE_CUP]: 4, [C.COPA_DEL_REY]: 4, [C.COPPA_ITALIA]: 4,
  [C.DFB_POKAL]: 4, [C.COUPE_DE_FRANCE]: 4,
};

export function knockoutLabel(m) {
  const min = KNOCKOUT_MIN[m.comp];
  if (min === undefined) return null;
  if (m.comp === C.SUPER_CUP) return m.compName;
  if ((m.stageRank || 0) < Math.max(min, 1)) return null;
  const stage = { 4: 'final', 3: 'semi-final', 2: 'quarter-final' }[m.stageRank] ?? 'last 16';
  return `${shortName(m.comp, m.compName)} ${stage}`;
}

export function rankOf(t, ranks) {
  if (!ranks) return null;
  return ranks[key(t)] ?? ranks[canonical(t.short)] ?? null;
}

/** Everything the rules need, with lookup tables built once. */
export function config(s) {
  const bigTeams = s.bigTeams ?? defaultBigTeams;
  const follows = s.follows ?? [];
  return {
    ...s,
    bigTeams,
    follows,
    bigKeys: new Set(bigTeams.map(key)),
    bigIds: new Set(bigTeams.map((t) => t.id).filter(Boolean)),
    followById: new Map(follows.filter((f) => f.team.id).map((f) => [f.team.id, f])),
    followByKey: new Map(follows.map((f) => [key(f.team), f])),
    muted: new Set(s.muted ?? []),
  };
}

export function isBig(t, cfg) {
  if ((t.id && cfg.bigIds.has(t.id)) || cfg.bigKeys.has(key(t))) return true;
  const [n, ranks] = t.nation ? [cfg.nationTopN, cfg.nationRanks] : [cfg.eloTopN, cfg.eloRanks];
  if (n > 0) {
    const r = rankOf(t, ranks);
    if (r != null && r <= n) return true;
  }
  return false;
}

/**
 * Reasons this match is up next, most specific first: { kind, label, team? }. Empty = not relevant.
 * Kinds: following, biggame, derby, knockout, bigmatch.
 */
export function reasons(m, cfg) {
  if (m.status === 'CANCELLED' || m.status === 'FINISHED') return [];
  const out = [];
  const derby = cfg.derbiesOn ? derbyName(m) : null;
  const knockout = cfg.knockoutsOn ? knockoutLabel(m) : null;
  const bothBig = isBig(m.home, cfg) && isBig(m.away, cfg);
  for (const side of [m.home, m.away]) {
    const f = (side.id && cfg.followById.get(side.id)) || cfg.followByKey.get(key(side));
    if (!f) continue;
    const opponent = side === m.home ? m.away : m.home;
    if (f.mode === 'BIG') {
      if (isBig(opponent, cfg) || derby || knockout) out.push({ kind: 'biggame', team: f.team, label: `${f.team.short || f.team.name} · big game` });
    } else {
      out.push({ kind: 'following', team: f.team, label: `Following ${f.team.short || f.team.name}` });
    }
  }
  if (cfg.bigMatchesOn || out.length) {
    if (derby) out.push({ kind: 'derby', label: derby });
    if (knockout) out.push({ kind: 'knockout', label: knockout });
    if (cfg.bigMatchesOn && bothBig && !derby && !knockout) out.push({ kind: 'bigmatch', label: 'Big match' });
  }
  if (!cfg.bigMatchesOn && !out.some((r) => r.kind === 'following' || r.kind === 'biggame')) return [];
  return out;
}

export function relevant(matches, cfg) {
  const out = [];
  for (const m of matches) {
    const r = reasons(m, cfg);
    if (r.length) out.push({ match: m, reasons: r });
  }
  return out.sort((a, b) => a.match.kickoff - b.match.kickoff);
}
