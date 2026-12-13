// Team-name matching across sources (ESPN, football-data.org, ClubElo) and the built-in lists: Names.kt, line for line.
// canonical() lowercases, strips accents and punctuation, drops filler tokens (FC, AC, CF…) and maps the common long
// forms to ClubElo's short names, so "Manchester United", "Man United" and "Manchester United FC" all become "man united".

const FILLER = new Set([
  'fc', 'cf', 'afc', 'ac', 'as', 'sc', 'ssc', 'ss', 'cp', 'sv', 'vfb', 'vfl', 'tsg', 'bsc', 'rcd', 'ud', 'cd', 'sd',
  'club', 'de', 'del', 'la', 'le', 'calcio', '1', '04', '05', '1899', '1846', '1907', '1909', '1910', '1913',
  'football', 'futbol', 'fk', 'sk', 'nk', 'osc', 'ogc', 'losc', 'us', 'ca', 'rc', 'sl',
]);

const ALIASES = {
  'manchester united': 'man united', 'manchester utd': 'man united', 'man utd': 'man united',
  'manchester city': 'man city', 'atletico madrid': 'atletico', 'atletico': 'atletico',
  'bayern munich': 'bayern', 'bayern munchen': 'bayern', 'fc bayern': 'bayern',
  'paris saint germain': 'paris sg', 'paris st germain': 'paris sg', 'psg': 'paris sg',
  'internazionale': 'inter', 'internazionale milano': 'inter', 'sport lisboa e benfica': 'benfica',
  'futebol clube porto': 'porto', 'inter milan': 'inter', 'milan': 'milan', 'borussia dortmund': 'dortmund',
  'bayer leverkusen': 'leverkusen', 'tottenham hotspur': 'tottenham', 'spurs': 'tottenham',
  'newcastle united': 'newcastle', 'west ham united': 'west ham', 'leeds united': 'leeds',
  'leicester city': 'leicester', 'ipswich town': 'ipswich', 'nottingham forest': 'forest', 'nottm forest': 'forest',
  'wolverhampton wanderers': 'wolves', 'wolverhampton': 'wolves', 'brighton hove albion': 'brighton',
  'brighton and hove albion': 'brighton', 'psv eindhoven': 'psv', 'real sociedad': 'sociedad', 'athletic': 'bilbao',
  'athletic bilbao': 'bilbao', 'eintracht frankfurt': 'frankfurt', 'real betis': 'betis', 'celta vigo': 'celta',
  'borussia monchengladbach': 'gladbach', 'monchengladbach': 'gladbach', 'ajax amsterdam': 'ajax',
  'feyenoord rotterdam': 'feyenoord', 'olympique lyonnais': 'lyon', 'olympique lyon': 'lyon',
  'olympique marseille': 'marseille', 'stade rennais': 'rennes', 'stade brestois 29': 'brest', 'stade brestois': 'brest',
  'hellas verona': 'verona', 'deportivo alaves': 'alaves', 'sporting lisbon': 'sporting',
  'sporting clube portugal': 'sporting', 'sl benfica': 'benfica', 'fc porto': 'porto', 'rb salzburg': 'salzburg',
  'red bull salzburg': 'salzburg', 'club brugge kv': 'brugge', 'glasgow rangers': 'rangers', 'celtic glasgow': 'celtic',
  'united states': 'usa', 'korea republic': 'south korea', 'turkiye': 'turkey', 'cote d ivoire': 'ivory coast',
  'czech republic': 'czechia', 'republic ireland': 'ireland', 'rep ireland': 'ireland',
  'republic of ireland': 'ireland', 'korea south': 'south korea', 'bosnia herzegovina': 'bosnia and herzegovina',
};

const normCache = new Map();
const canonCache = new Map();

export function norm(s) {
  s = String(s ?? '');
  let v = normCache.get(s);
  if (v !== undefined) return v;
  const noAccents = s.normalize('NFD').replace(/\p{Mn}+/gu, '');
  v = noAccents.toLowerCase().replace(/&/g, ' ').replace(/[^a-z0-9]+/g, ' ').trim()
    .split(' ').filter((t) => t && !FILLER.has(t)).join(' ') || noAccents.toLowerCase().trim();
  normCache.set(s, v);
  return v;
}

export function canonical(s) {
  s = String(s ?? '');
  let v = canonCache.get(s);
  if (v !== undefined) return v;
  const n = norm(s);
  v = ALIASES[n] ?? n;
  canonCache.set(s, v);
  return v;
}

export const same = (a, b) => canonical(a) === canonical(b);
