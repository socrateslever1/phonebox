# Dekko functions in this PhoneBox

Adapted from [phonebox-dekko](https://github.com/Aryan-Techie/phonebox-dekko) by Aryan-Techie,
MIT License, itself an add-on for the original [PhoneBox](https://github.com/ersinkoc/phonebox)
by Ersin KOÇ, MIT License. Both credits stand; this edition keeps its own license file unchanged.

## What this adaptation adds

1. **Standby on lock** — while the computer is locked (Windows input desktop, macOS console
   session), the panel shows the calm standby page: clock, date, weather, next meeting, now
   playing, and day/month/year progress. Unlocking returns to the page that was open; no page
   layout is touched. Toggle: `display.standbyOnLock` (default on). A matching **Standby**
   template (clock, weather, agenda, media, progress) ships for manual use.
2. **Pill notices** — session-finished and needs-input notices are pills: tap expands and holds,
   tap again dismisses. A **meeting pill** appears ten minutes before a calendar event
   (`display.meetingPill`, default on).
3. **Tasks undo** — ticking a checklist item off gives six seconds to change your mind by
   tapping the pill, like Dekko's tasks page.

## Already present before this adaptation (kept, not duplicated)

- Smart shortcuts: tap runs, long-press runs the hold shortcut (`shortcut-hold` UI test),
  app dock with running apps, website shortcuts.
- Music: media widget with artwork, lyrics widget with synced lines (`LyricsService`, free
  source, no key), spectrum, playlists, seek/modes/sleep.
- PC controls: volume and audio routing, brightness, power controls, lock/sleep shortcuts,
  system stats, meeting controls, focus profile — the Windows equivalents of Dekko's Mac
  controls page, as widgets and decks.
- Settings with live preview: layout editor with drag ordering, custom shortcut icons and a
  live panel preview iframe; changes apply on save.

## Not adapted

- Todoist sync (Dekko's tasks source): this edition's checklist is local and daily; no external
  account is required. Revisit only if a Todoist token flow is wanted.
- Raycast page-switch scripts (macOS-only launcher): page switching already exists via rules,
  page buttons and webhooks.
- Linux lock detection: returns unknown, so standby never triggers there instead of guessing.
