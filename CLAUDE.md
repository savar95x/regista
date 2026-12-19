# Regista: handoff for AI agents

Android football **match reminders** app ("narrow push": it pushes exactly what you subscribed to, no feed, no live
scores). Kotlin + Compose, package `dev.savar.regista`, minSdk 29 · targetSdk 36 · compileSdk 37. Owner: Savar
Verma (GitHub `savar95x`), daily driver **OnePlus 13s, OxygenOS 16**, time zone IST. Personal use only.
Sibling projects with the same conventions: `savar95x/hiatus`, `savar95x/minutia`, `savar95x/aria-player`.

## Shared kit (`dev.savar.kit`, Nov 2026)
Aria, Minutia, Hiatus and Regista share byte-identical files in `app/src/main/java/dev/savar/kit/` (updater +
update card/row, top bar colours, pure black, settings rows with tonal icons, stock Material 3 text styles, app font page +
typeface picker). Regista carries all of them except `Type.kt` and `FontPages.kt` (owner, Dec 2026: no font
choice in Regista, Barlow only), so the other repos' `kit-check.sh` lists those two as missing here. **Never edit them in one repo only**: change, copy to all four, ship all four. See
[`docs/KIT.md`](docs/KIT.md); `scripts/kit-check.sh` diffs against the other repos. Owner decisions (Nov 2026): icons on
every settings row; in pure black the top bar stays black when scrolled; updates only as a card, never a pop-up;
the same Font row/page in every app except Regista.

## Golden rules
1. **Never change the signing key (`app/release.jks`) or `applicationId`.** Installed copies couldn't update.
2. **Every shipped change = version bump (`version.properties`) + `CHANGELOG.md` entry in the same push.**
   CI publishes `Regista X.Y.Z` with `Regista-X.Y.Z.apk` when the tag doesn't exist yet; otherwise it only build-checks.
   **Bump conservatively** (owner, Dec 2026): bump the last digit (0.9.0 → 0.9.1 → 0.9.2) for ordinary releases; the
   middle digit only for something big. He doesn't want versions racing towards 0.100 like Rivedi.
3. **Commit as** `Savar Verma <102670483+savar95x@users.noreply.github.com>`.
4. **Reminders first, no live updates.** Owner said: only "when the game will happen" reminders, not live updates. Since 0.9.0 (Dec 2026, his ask) the Results tab shows **final** scores of the last 7 days' relevant matches; still no live scores or feeds.
5. **Material 3 (Expressive), minimal copy.** Stock components; small focused changes.
6. **Don't claim it works on a phone.** You can't run it. Ask for screenshots.

## Working loop (no Android SDK locally, gh may be unauthenticated)
GitHub Actions is the compiler. Work on a branch (e.g. `dev`): `screenshots.yml` runs all unit tests + renders
screens and force-pushes PNGs, `gradle.log` and test XML to the orphan branch `shots`; `scripts/shots.sh` waits
for it via git and prints compile errors / failing tests. Merge to `main` to release; if the release build fails,
`build.yml` pushes its log to branch `ci-log` (`git fetch origin ci-log && git show FETCH_HEAD:build.log`).
Toolchain copied from Hiatus: AGP 9.5.1 (built-in Kotlin), Compose compiler plugin 2.4.21, BOM 2026.09.00,
material3 pinned to 1.5.0-alpha27 for the Expressive APIs.

## Architecture (`app/src/main/java/dev/savar/regista`)
| File | What it does |
|---|---|
| `Model.kt` | `Team`, `Match` (stageRank 1 = last 16 … 4 = final; final score + shoot-out once FINISHED; `events` = goals and red cards from ESPN's scoreboard `details`, since 0.9.6), `Follow` (`ALL` / `BIG`), JSON. `Match.ORDER` (kick-off, competition, home team, id) is the one sort for fixtures, so same-time matches never reshuffle. |
| `Names.kt` | Name canonicalisation shared by every source + ClubElo ("Manchester United FC" → "man united"). Follows and big teams match by id **or** canonical name, so the football-data.org fallback (different ids) still works. |
| `Comps.kt` | Watched competitions (ESPN slugs), display names, football-data.org code map, `stageRank()` parser. `clubLeagues` (followable, with team pages) and `cups` (followable whole from the Leagues page's Cups section since 0.9.18, no team page). |
| `Rules.kt` | The product logic: `reasons(match)` → Following / BigGame / Derby / Knockout / BigMatch. Default big teams, derby list, per-competition knockout depth. Unit-tested in `RulesTest`. |
| `Tables.kt` | Since 0.9.22: ESPN standings (`site.api.espn.com/apis/v2/sports/soccer/{slug}/standings`, `?season=YYYY` for last season) for `Tables.leagues` (big five), fetched in `Sync` every 3 h when either rule is on; last season's once a season. `Spot` per club: `topFour`, `inRace` (≤ 4th or within 3 pts of 4th), `inForm` (≥ 5 places above last season, promoted = last size + 1, top 8 now); none before 6 games played. Rules (`Rules.sixPointer`, `Rules.inForm`, top 4 in `isBig`) behind Settings `tableOn` / `inFormOn` (Following → Big matches). **Not ported to the web yet** (`web/js/rules.js`; web settings drop the two keys, so they default on). |
| `Sources.kt` | `Espn` (scoreboard per competition with a date range, team lists, best-effort player search), `FootballData` (v4, token, 10-day windows), `Elo` (api.clubelo.com CSV → rank by canonical name). |
| `Store.kt` | All state as Compose state; prefs + JSON files (`matches.json`, `teams.json`, `elo.json`). Every mutation reschedules reminders. |
| `Drive.kt` | Google sign-in (AuthorizationClient, scopes drive.appdata + email) and sync of **choices only** (follows, big teams, mutes, settings) through one file, `regista.json`, in Drive's hidden app folder. Format = `Store.snapshot()`/`Store.merge()`: a section per kind of choice, each `{at, items|value}`; newest `at` wins per section. Same file and format as the website (`web/js/store.js`, `web/js/drive.js`): change both together. Store stamps `at_<section>` on every edit and calls `Drive.soon`; also synced on app open (via `Sync.syncIfStale`) and in `SyncJob`. |
| `Sync.kt` | Fetch next 14 days (ESPN, fall back to football-data.org), weekly team list, daily Elo, then reschedule. `SyncJob` = JobScheduler every 6 h; also on app open if > 1 h old (or a relevant match should have finished since the last sync) and from Reload in the ⋮ menu. |
| `Reminders.kt` | One alarm per (match, lead) (1 d / 1 h / 5 min), exact if allowed; one notification per match (each lead replaces it, kept until dismissed or 24 h after kick-off) so the launcher badge counts matches. `ReminderReceiver` re-checks the match before notifying; "Mute this match" action; `BootReceiver` rebuilds after reboot/update/time-zone change. One channel per lead. |
| `UpNextScreen.kt` | Home: next-reminder line, health cards (notifications / exact alarms / battery), day groups. `MatchRow` = the match card used by Up next and Results: time or FT on the left, home and away on their own lines (`TeamLine`, crest + name + score), a reason line, bell on the right until played. Savar tried a one-line face-off card in 0.9.6 and preferred this one (name lengths vary too much); tapping opens `MatchPage`. No pull-to-refresh: Reload is in the ⋮ menu (`MoreMenu` in `Components.kt`, which also opens Settings). |
| `MatchPage.kt` | Since 0.9.6 a tap opens a full page (was a bottom sheet; the owner left the choice to us, and with scorers and line-ups it's several screens long). Opened by `matchOpen` in `RegistaRoot` over the current tab; reminders open it too. Face-off, scorers/red cards (`Match.events`), reasons, Search on Google, reminders + mute (until played), line-ups. Pages sit in a `SaveableStateHolder`, so lists keep their scroll. |
| `Lineups.kt` | `TeamSheets`: ESPN match summary (`/{slug}/summary?event={id}`, `rosters`) fetched when a match page opens, memory only. A football-data.org (`fd:`) match, or a finished ESPN match with no stored `events`, is first found on ESPN's day scoreboards (kick-off day ±1, `pick` by id or team keys within 6 h) for its ESPN id and scorers (`TeamSheets.events`). `TeamSheets.rows` puts the eleven in pitch rows from ESPN's position codes (`Player.pos`: GK / defence / DM / midfield / AM / attack, left to right); `MatchPage.Pitch` draws both elevens on one full pitch (away top half attacking down, home bottom half attacking up). Assists (0.9.21): `Player.assists` from the roster's `goalAssists` stat, and `Lineups.assists` (who set up which goal) from the summary's `keyEvents` text "Assisted by …" only; the scoreboard's `details` have no assister. |
| `ResultsScreen.kt` | Results tab: `Store.results()` = finished relevant matches of the last `Store.RESULT_DAYS` (7) days with scores, newest day first. Sync fetches from 7 days back for this. |
| `FollowingScreen.kt` | Follows (mode menu), Big matches switch, "What counts as big" page, team/player search sheet. |
| `SettingsScreen.kt` | Opened from the ⋮ menu over any tab (not a tab since 0.9.0). Reminder leads, reliability status, theme/pure black, sync, look-ahead, football-data.org token, update now. No font or icon choice since 0.9.17 (owner); no fixtures-source choice either: ESPN always, football-data.org only as the fallback (its free plan has no domestic cups, and "football-data.org only" had silently dropped them). |
| `docs/icon/make.py` | The one launcher icon (since 0.9.19, owner's pick): a tilted ink whistle on a lime gradient, the ring cut out. `--write` generates `ic_launcher_bg` (gradient), `ic_launcher_fg`, `ic_launcher_mono`, `ic_stat_regista` (notifications) and the adaptive `mipmap-anydpi-v26/ic_launcher`; never hand-edit them. MainActivity is the launcher entry (the old per-icon `<activity-alias>`es are gone). |
| `Theme.kt`, `Components.kt`, `Crest.kt`, `Fmt.kt` | Theme (fixed colours since 0.9.20, owner's ask: `LightColors`/`DarkColors`, Material's tonal-spot scheme from the icon's lime #CDF13A, generated with material-color-utilities; no wallpaper colours; pure black, Barlow on the stock type scale), rows delegating to the kit, crest loader, IST-aware formatting. `Page`'s top bar draws behind the status bar (the root scaffold has no top inset), so both share a colour when scrolled. |

ESPN is unofficial: parse defensively, keep football-data.org working. **Dec 2026: scoreboard date ranges
(`dates=YYYYMMDD-YYYYMMDD`) return 400**; single days and whole months (`dates=YYYYMM`) work, so `Espn.matches` asks
per month and filters to the window; a month that fails is asked again day by day (if a test day answers). Player search (`site.web.api.espn.com`
search + athlete endpoints) is the least certain piece; it fails soft.

## Regista on the web (`web/`, Dec 2026)
Static site, no build step (ES modules), live at **https://apps.savar.is-a.dev/regista-web/**. apps.savar.is-a.dev is
Vercel serving the **main** branch of `savar95x/react-apps`; `deploy-web.yml` copies `web/` into its `regista-web/`
folder on every push to main that touches `web/` (secret `API_TOKEN_GITHUB`), or run `scripts/deploy-web.sh`.
`react-apps/vercel.json` proxies APIs without CORS under `/regista-web/x/*` (espn teams, clubelo, elonat, fd).
`web/js/names.js`, `comps.js`, `rules.js`, `sources.js`, `lineups.js`, `tables.js` are ports of `Names.kt`, `Comps.kt`, `Rules.kt`,
`Sources.kt`, `Lineups.kt`, `Tables.kt`: keep them in step. A setting the web doesn't know rides along in its sync
file untouched, but add new settings to `DEFAULT_SETTINGS` in `web/js/store.js` too. Since Dec 19 the site has the app's pages (Up next, Results, Following
with leagues and cups, Settings, the match page with scorers, assists and line-ups) laid out as a website: a sidebar at
900 px and up, a top bar and tabs below; fixture rows on one line from 720 px; the pitch lies on its side from 800 px.
Barlow / Barlow Condensed and the app's fixed colours (Theme.kt) in `app.css`; static, no animations; sizes in rem
(`html` 112.5%). Bump `?v=` on every import and in `index.html` together when you change a file. The Google token is
kept in localStorage and renewed quietly (prompt=none) on the next click near its hour, like Rivedi's web. Choices live in localStorage (`regista.*`; the origin is shared with other apps).
Reminders on the web = calendar files (.ics with alarms per lead), Google Calendar links, and notifications while a
tab is open.

## Google sign-in setup (owner's Google Cloud project, one time)
Regista shares **Rivedi's** Cloud project (so the website reuses Rivedi's Web client and its authorised origin
https://apps.savar.is-a.dev; `web/js/config.js`). Drive's app folder belongs to the project, so Rivedi and Regista see
each other's files there; each only reads its own names (Regista: `regista.json`). For the phone: Google Auth
Platform → Clients → Create client → **Android**, package `dev.savar.regista`, SHA-1 of `app/release.jks`
`41:E6:7F:02:D0:B8:8D:7F:83:71:52:59:AA:F7:C7:1E:06:F7:C7:60`. Until then the app shows "isn't registered"
(ApiException 10). While the project is in Testing, approvals end after 7 days (Reconnect in Settings / on the web).
