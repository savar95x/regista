# Changelog

## [0.9.24] - 2026-12-19
- Following: each team shows its next match; tap the team to open its match page.
- Unfollowing a team can be undone from the snackbar.
- Match page: Follow either team with one tap, and Add to calendar (opens your calendar app, pre-filled).
- Up next: tap the "Next reminder" line to open that match.
- "Big games only" teams now read "Big game for Como" instead of "Como · big game".
- If the first fetch fails, there's a Try again button instead of an endless spinner.

## [0.9.23] - 2026-12-19
- The league tables now load as soon as you open the app, without waiting for the next fixtures update, so six-pointers, the top 4 and in-form clubs (Juventus v Roma) show straight after updating.
- Bench players no longer show "DF" next to their name: ESPN lists the whole bench as substitutes, with no position.
- An assist only shows when it's by a player on either team sheet, so the goal list can't read "Assist: confirmed".

## [0.9.22] - 2026-12-19
- **Top of the table**: Regista now reads the Premier League, LaLiga, Serie A, Bundesliga and Ligue 1 tables. A club in the top 4 counts as big while it's there, so Juventus v Roma (4th) is a Big match. Two clubs in the race for the top 4 (in it, or within 3 points of 4th) who are within 3 points of each other get a "Six-pointer" reminder, like "Six-pointer · 4th v 5th". It goes by points, not places, so it adjusts as the table spreads out.
- **In-form clubs**: a club at least 5 places above where it finished last season, and in the top 8 now (Lazio 1st after 9th, a promoted club in 6th), gets a reminder when it plays a big club, another in-form club or a club in the top-4 race, in any competition ("Lazio in form · 1st").
- Both are new switches under Following → Big matches. "What counts as big" shows each league's top 4 and in-form clubs. "Big games only" follows include six-pointers and in-form matches too. Tables only count from each club's 6th match of the season.

## [0.9.21] - 2026-12-18
- **Assists**: a finished match's line-ups now mark who set up the goals, with an "A" on the player's disc on the pitch (or next to their name on the bench), and the scorers list shows the assist under each goal. They come from ESPN's match summary; a match ESPN has no assists for just shows the scorers as before.

## [0.9.20] - 2026-12-18
- **Regista's own colours**: a soft lime and olive scheme taken from the whistle icon, in light, dark and pure black. It's still Material You, but it no longer changes with your wallpaper.

## [0.9.19] - 2026-12-18
- **New app icon**: a dark whistle on lime. Notifications and the themed icon use the whistle too.

## [0.9.18] - 2026-12-18
- **Follow a cup**: Following → Follow a league now has a Cups section (Copa del Rey, FA Cup, Carabao Cup, Coppa Italia, DFB-Pokal, Coupe de France, Supercopa, UEFA Super Cup). Follow one for a reminder before every one of its matches. Followed cups show under Leagues on the Following tab.

## [0.9.17] - 2026-12-18
- **Domestic cups are back** (Copa del Rey, FA Cup, Carabao Cup, Coppa Italia, DFB-Pokal, Coupe de France, Supercopa): fixtures now always come from ESPN, which has every competition. The "Fixtures source" setting is gone: "football-data.org only" left the cups out, since football-data.org's free plan has none. football-data.org still stands in when ESPN doesn't answer, and the sync line then says so.
- If ESPN turns down a whole month of a competition, Regista now asks for it day by day, so one broken kind of request doesn't lose that competition.
- **New app icon**: a lowercase "r" passing a gold ball, chalk on night blue. Notifications use it too. If you had Regista on your home screen, you may need to add it again from the app drawer.
- The App icon and Font choices are gone from Settings: Regista keeps one icon and Barlow.

## [0.9.16] - 2026-12-16
- Tapping a player on the pitch now opens Google's line-ups for the match ("Real Madrid vs Osasuna lineups"), where one more tap on the player shows Google's card for them in that match.

## [0.9.15] - 2026-12-16
- Settings → About → What's new: every change, version by version, newest first, with the version you have marked "This version". It's built into the app, so it works offline.

## [0.9.14] - 2026-12-16
- **Line-ups in colour**: each team's players wear their kit colour from ESPN (if two kits look alike, the away side switches to its second colour), keepers stand out in their own colour, and the pitch has a touch of grass green.
- Only a player's disc is tappable now, not the space around it. Tapping searches Google for the player with both teams and the date, to bring up Google's card for them in that match.

## [0.9.13] - 2026-12-16
- Tap a player on the line-up pitch to search Google for them (their name and team).

## [0.9.12] - 2026-12-16
- **Both line-ups at once**: a finished match's page now shows both elevens on one full pitch, the away side in the top half and the home side in the bottom half, each in its own colour with its goalkeeper by its own goal. No more switching between teams. Both benches are listed underneath, each headed by its team.
- Match cards sit tighter: less space between the kick-off time and the crests.

## [0.9.11] - 2026-12-16
- **Line-ups on a pitch**: the starting eleven now stand on half a pitch in their formation (goalkeeper at the bottom, attack at the top, left to right as they played), each a numbered disc with the surname under it. Goals, red cards and who went off are marked on the disc. The players settle in row by row, and switching team fades across. Substitutes stay listed underneath.

## [0.9.10] - 2026-12-16
- Fixed a match page that could stay on a loading spinner forever: leaving it before the scorers and line-ups loaded left it stuck for the next visit. It now starts the fetch again.
- The match page looks a match up on ESPN faster on a slow connection (three requests side by side instead of one after another).

## [0.9.9] - 2026-12-16
- Regista now uses Barlow, built into the app, so it shows straight away with no download. Kick-off times and scores use the narrower Barlow Condensed, one weight lighter so it doesn't look heavier than the text around it.
- Try a font is gone now that Barlow is picked. A typeface chosen on the Font page still works.

## [0.9.8] - 2026-12-16
- Match cards are back to the earlier layout: time or score on the left, each team on its own line with its crest, the reason underneath and the bell on the right. Long names no longer shrink or cut short. Tapping a card still opens the match page.
- The match page slides in from the right, and slides back out on Back.
- Finished matches show who scored and the line-ups even when they came from football-data.org, or were synced before 0.9.6: the page looks the match up on ESPN when you open it.

## [0.9.7] - 2026-12-16
- Settings → Look → Try a font: Barlow Condensed is in the list too, right under Barlow, to compare the two.

## [0.9.6] - 2026-12-16
- **Simpler match cards**: one line per match, home team, kick-off time (or the final score) in the middle, away team, with the competition and why it's there underneath. The bell on every card is gone; a muted match fades and shows a muted bell.
- **Match page**: tapping a match now opens a full page instead of a bottom sheet. It shows who scored and when (penalties and own goals marked, red cards too), the venue, why the match is in Regista, Search on Google, the reminders and mute switch before kick-off, and both **line-ups**, starting eleven and bench, with goals and substitutions marked.
- Line-ups and scorers come from ESPN. Line-ups appear once they're announced (usually about an hour before kick-off); with football-data.org as the source there are none.
- Back from a match page returns to the same spot in the list. A reminder opens its match's page.

## [0.9.5] - 2026-12-16
- Settings → Look → Try a font: a short list to try out (Barlow, Geist, DM Sans, Archivo, Inter, Manrope, Space Grotesk, Outfit, or the system default), each shown in itself; tap one and the whole app switches to it. This is temporary, until one font is picked for good.

## [0.9.4] - 2026-12-16
- Settings → Reminders: one plain "Remind me" row that says when you'll be reminded (for example "1 day, 1 hour and 5 min before kick-off"); tap it to tick A day before, An hour before or 5 minutes before.

## [0.9.3] - 2026-12-16
- Settings → Reminders: the three switches are now one row, "Remind me before kick-off", with 1 day, 1 hour and 5 min side by side; turn on any mix.
- Settings → Theme: the first option is now called Auto (it follows your phone's light or dark mode).

## [0.9.2] - 2026-12-16
- Settings looks calmer: Reminders come first, then Reliability, Look, Sync, Data and About.
- Reliability is one "Reminders arrive on time" row when everything's fine; when something isn't, only that shows, ready to fix.
- Shorter one-line descriptions, no two rows share an icon, and Sign in with Google no longer looks like an error.
- Rows that leave Regista (the website, source code, sound and vibration) show an open-in-new mark instead of an arrow; Update now shows a spinner while it runs.

## [0.9.1] - 2026-12-16
- Up next: after a quick flick back to the top, match cards no longer go missing and then fly back in late while
  the day headings stay put.

## [0.9.0] - 2026-12-16
- **Results**: a new tab with the scores of last week's finished matches, the same ones Regista reminds you about
  (penalty shoot-outs show the shoot-out score too). Once a match is over it moves from Up next to Results.
- **Search on Google** in every match's sheet, to look a match up (teams and date).
- **⋮ menu** at the top right: Reload and Settings. Settings left the bottom bar, and pull-to-refresh is gone.
- Matches that kick off at the same time keep their order from one reload to the next.
- The status bar now matches the top bar when you scroll (in dark mode without pure black, and in light mode).
- Following a team or a whole league shows its matches on Up next straight away, from the fixtures already on
  your phone (nothing downloads again).

## [0.8.0] - 2026-12-16
- **Follow whole leagues**: Following → Follow a league lists the big five, Primeira Liga, Eredivisie, the Scottish
  Premiership and the three European cups. The + on a league gives you reminders for every one of its matches.
- **Pick teams from a league**: open a league to see all its teams and follow any of them with a tap, or turn on
  "Every match" for the whole league.
- Matches you get through a league say "Following LaLiga" in Up next and on the reminder.

## [0.7.0] - 2026-12-13
- **Sign in with Google** (Settings → Sync): your follows, big teams, mutes and settings sync with
  **Regista on the web** (apps.savar.is-a.dev/regista-web), through one small file (a few KB) in a hidden app
  folder of your own Google Drive. Fixtures are never uploaded.
- Fixtures load again: ESPN stopped answering date-range requests, so Regista now asks for whole months.

## [0.6.1] - 2026-11-26
- Text is back to Material 3's standard styles (sizes, weights and spacing as Google ships them), in all four of your apps.

## [0.6.0] - 2026-11-24
- Updates work the same way in all four of your apps now: checked whenever you open Regista, shown as a card on Up next and in Settings → About (never a pop-up). Update downloads once (resuming if cut off) and installs in one tap.
- Pure black: the top bar stays black when you scroll, like your other apps.
- Settings: every row has an icon, the same round tonal icons as Aria, Minutia, Hiatus and Regista.
- Text uses Aria's styles: bolder titles, no stretched letter spacing.
- Settings → Font is now a page like Aria's: any Google Font, with size, weight and letter spacing.

## [0.5.1] - 2026-11-22

- **Badge-friendly reminders**: one notification per match. The day-before, hour-before and 5-minute reminders
  update it instead of stacking, so the app icon's badge counts matches.
- Reminders now stay until you tap or swipe them (cleared automatically a day after kick-off), so you can still
  see one after the match has started. No more countdown that would run negative after kick-off.

## [0.5.0] - 2026-11-22

- **Choose your app icon**: Settings → Look → App icon has six, all in the same family style: Whistle (the new
  default), Hooked seams, Seams + dot, Seams, Pinwheel and the Corner flag. Reminder notifications use the
  matching small icon.
- After this update, or when you switch icons, the launcher may drop Regista from the home screen; add it
  again from the app drawer.

## [0.4.6] - 2026-11-22

- App icon: the corner flag is a touch bigger, so it matches Aria, Minutia and Hiatus on the home screen.

## [0.4.5] - 2026-11-22

- App icon: more space around the corner flag, so it sits comfortably in OxygenOS's icon circle.

## [0.4.4] - 2026-11-22

- New icon: a corner flag (cream pole and ground line, coral flag). The notification icon matches.

## [0.4.3] - 2026-11-21

- Lighter icon: an open whistle (a single line for the mouthpiece instead of a solid block). The notification
  icon matches.

## [0.4.2] - 2026-11-20

- Updates are back to the card on Up next (and the row in Settings); no more pop-up.

## [0.4.1] - 2026-11-20

- Page titles are Material 3's large collapsing title bar: big at the top, shrinking into the bar as you
  scroll (same as Hiatus, Minutia and Aria). "What counts as big" gets a back arrow in the bar.
- Removing a team from Big teams asks first and says what changes.

## [0.4.0] - 2026-11-20

- **New icon**: a referee's whistle, drawn in the same colours and line weight as Aria and Minutia. The
  notification icon matches.
- **Updates pop up**: when a new version is out, opening the app shows it with what's new and an Update button
  (once per version; the card on Up next and the row in Settings stay). The check no longer depends on GitHub's
  rate-limited API, which could silently fail on mobile data; if both ways fail, Settings says why.
- **Look ahead** (Settings → Data): fixtures and reminders for the next 1, 2, 4 or 8 weeks. Default 2 weeks.
- Resetting the big teams list now asks first, says what will change, and only appears once you've edited it.

## [0.3.0] - 2026-11-20

- **National teams by Elo.** "What counts as big" now has two sliders under *Strongest right now*: clubs
  (Europe's top N, Club Elo, daily) and national teams (world top N, World Football Elo, weekly; a built-in
  ranking is used until the first download, and kept if the site ever stops answering). "See who's in" lists
  the teams that currently qualify.
- **Follow a team** is now the first row of Following instead of a floating button.
- **Crests**: each team tries several sources in turn (its own crest, ESPN's by id, any crest seen for that
  name, ESPN's standard path) before falling back to initials. Failed downloads retry after 30 minutes and
  broken cached files are re-downloaded, so a flaky connection no longer leaves a team without a badge.

## [0.2.1] - 2026-11-20

- Crests no longer stick to the wrong team after removing one from Big teams (Real Madrid showing PSG's badge).
- Crests and national flags now load whichever fixtures source is selected: the team list always comes from
  ESPN (football-data.org's crests are SVGs Android can't draw, and it has no national teams).
- football-data.org's full club names (FC Internazionale Milano, Sport Lisboa e Benfica…) match their teams.

## [0.2.0] - 2026-11-20

- **In-app updates.** Opening the app checks GitHub for a new release (a tiny request when nothing changed).
  An update card on Up next shows the version, size and what's new; Update downloads and installs it.
  Each version is downloaded once: an interrupted download resumes, a downloaded one is reused if you
  cancel the install, and old APKs are deleted after updating.
- The first in-app update asks you to allow "Install unknown apps" and to confirm; from then on Android 12+
  can update Regista without the extra prompt.
- Settings → About shows the update status; tap to check now.

## [0.1.1] - 2026-11-20

- **Snappier**: switches, tabs and follows respond instantly. Reminder alarms are now rebuilt in the background
  and only the ones that changed are touched; team-name matching and crest lookups are cached.
- **Font** is one row in Settings now: System default, a short list shown in each font's own face, and
  "More fonts" for all of Google Fonts. Picking one downloads it with a spinner on that row.
- Elo choices read Off / 10 / 20 / 30 / 50 so they fit on any font size.

## [0.1.0] - 2026-11-20

First release.

- **Up next**: the matches you'll be reminded about, by day, each with the reason it's there. Tap one for the
  details, when each reminder fires, and a switch to mute that match.
- **Reminders** a day, an hour and 5 minutes before kick-off (each can be turned off and has its own
  notification channel). Exact alarms when allowed; kick-off time changes move the reminders with them.
  "Mute this match" right from the notification.
- **Following**: clubs and national teams, each on "Every match" or "Big games only". Find teams by name or
  by player.
- **Big matches**: both teams big (built-in editable list plus Europe's top clubs by Elo), derbies and
  rivalries, late knockout rounds.
- Fixtures from ESPN for the big five leagues, Champions/Europa/Conference League, domestic cups and
  internationals (friendlies included), with football-data.org as an optional fallback.
- Material 3 Expressive, dynamic colour, pure black option, system font or any Google Font.
