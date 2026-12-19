// Competitions Regista watches (Comps.kt). Keys are ESPN league slugs; football-data.org codes map onto them.

export const C = {
  EPL: 'eng.1', LALIGA: 'esp.1', SERIE_A: 'ita.1', BUNDESLIGA: 'ger.1', LIGUE_1: 'fra.1', PRIMEIRA: 'por.1',
  EREDIVISIE: 'ned.1', SCOTLAND: 'sco.1', UCL: 'uefa.champions', UEL: 'uefa.europa', UECL: 'uefa.europa.conf',
  SUPER_CUP: 'uefa.super_cup', FA_CUP: 'eng.fa', LEAGUE_CUP: 'eng.league_cup', COPA_DEL_REY: 'esp.copa_del_rey',
  COPPA_ITALIA: 'ita.coppa_italia', DFB_POKAL: 'ger.dfb_pokal', COUPE_DE_FRANCE: 'fra.coupe_de_france',
  SUPERCOPA: 'esp.super_cup', CLUB_WC: 'fifa.cwc', CLUB_FRIENDLY: 'club.friendly', FRIENDLY: 'fifa.friendly',
  NATIONS: 'uefa.nations', WORLD_CUP: 'fifa.world', WC_QUAL_UEFA: 'fifa.worldq.uefa',
  WC_QUAL_CONMEBOL: 'fifa.worldq.conmebol', EURO: 'uefa.euro', EURO_QUAL: 'uefa.euroq', COPA_AMERICA: 'conmebol.america',
};

const comp = (slug, name, short, international = false, core = false) => ({ slug, name, short, international, core });

export const ALL = [
  comp(C.EPL, 'Premier League', 'Premier League', false, true),
  comp(C.LALIGA, 'LaLiga', 'LaLiga', false, true),
  comp(C.SERIE_A, 'Serie A', 'Serie A', false, true),
  comp(C.BUNDESLIGA, 'Bundesliga', 'Bundesliga', false, true),
  comp(C.LIGUE_1, 'Ligue 1', 'Ligue 1', false, true),
  comp(C.UCL, 'Champions League', 'Champions League', false, true),
  comp(C.UEL, 'Europa League', 'Europa League'),
  comp(C.UECL, 'Conference League', 'Conference League'),
  comp(C.SUPER_CUP, 'UEFA Super Cup', 'Super Cup'),
  comp(C.PRIMEIRA, 'Primeira Liga', 'Primeira Liga'),
  comp(C.EREDIVISIE, 'Eredivisie', 'Eredivisie'),
  comp(C.SCOTLAND, 'Scottish Premiership', 'Premiership'),
  comp(C.FA_CUP, 'FA Cup', 'FA Cup'),
  comp(C.LEAGUE_CUP, 'Carabao Cup', 'Carabao Cup'),
  comp(C.COPA_DEL_REY, 'Copa del Rey', 'Copa del Rey'),
  comp(C.COPPA_ITALIA, 'Coppa Italia', 'Coppa Italia'),
  comp(C.DFB_POKAL, 'DFB-Pokal', 'DFB-Pokal'),
  comp(C.COUPE_DE_FRANCE, 'Coupe de France', 'Coupe de France'),
  comp(C.SUPERCOPA, 'Supercopa de España', 'Supercopa'),
  comp(C.CLUB_WC, 'Club World Cup', 'Club World Cup'),
  comp(C.CLUB_FRIENDLY, 'Club friendly', 'Friendly'),
  comp(C.FRIENDLY, 'International friendly', 'Friendly', true),
  comp(C.NATIONS, 'Nations League', 'Nations League', true),
  comp(C.WORLD_CUP, 'World Cup', 'World Cup', true),
  comp(C.WC_QUAL_UEFA, 'World Cup qualifier', 'WC qualifier', true),
  comp(C.WC_QUAL_CONMEBOL, 'World Cup qualifier', 'WC qualifier', true),
  comp(C.EURO, 'Euro', 'Euro', true),
  comp(C.EURO_QUAL, 'Euro qualifier', 'Euro qualifier', true),
  comp(C.COPA_AMERICA, 'Copa América', 'Copa América', true),
];

const bySlug = new Map(ALL.map((c) => [c.slug, c]));
export const name = (slug, fallback = slug) => bySlug.get(slug)?.name ?? fallback;
export const shortName = (slug, fallback = slug) => bySlug.get(slug)?.short ?? fallback;
export const isInternational = (slug) => bySlug.get(slug)?.international === true;
const index = new Map(ALL.map((c, i) => [c.slug, i]));
/** Position in ALL, for a stable order of matches that kick off together; unknown competitions go last. */
export const order = (slug) => index.get(slug) ?? ALL.length;

export const clubLeagues = [C.EPL, C.LALIGA, C.SERIE_A, C.BUNDESLIGA, C.LIGUE_1, C.PRIMEIRA, C.EREDIVISIE, C.SCOTLAND, C.UCL, C.UEL, C.UECL];
/** Domestic cups and super cups you can follow whole (no team list of their own). */
export const cups = [C.COPA_DEL_REY, C.FA_CUP, C.LEAGUE_CUP, C.COPPA_ITALIA, C.DFB_POKAL, C.COUPE_DE_FRANCE, C.SUPERCOPA, C.SUPER_CUP];

export const nationLists = [C.NATIONS, C.WORLD_CUP, C.FRIENDLY, C.COPA_AMERICA];

export const footballData = {
  PL: C.EPL, PD: C.LALIGA, SA: C.SERIE_A, BL1: C.BUNDESLIGA, FL1: C.LIGUE_1, CL: C.UCL,
  PPL: C.PRIMEIRA, DED: C.EREDIVISIE, WC: C.WORLD_CUP, EC: C.EURO, ELC: 'eng.2', BSA: 'bra.1',
};

/** Knockout depth from a stage description: 1 last 16, 2 quarter-final, 3 semi-final, 4 final, 0 otherwise. */
export function stageRank(text) {
  const t = String(text ?? '').toLowerCase().replace(/_/g, ' ').replace(/-/g, ' ');
  if (t.includes('semi')) return 3;
  if (t.includes('quarter')) return 2;
  if (t.includes('round of 16') || t.includes('last 16') || t.includes('eighth') || t.includes('1/8')) return 1;
  if (/\bfinals?\b/.test(t) && !t.includes('qualif') && !t.includes('play off') && !t.includes('playoff') &&
    !t.includes('group') && !t.includes('league')) return 4;
  return 0;
}
