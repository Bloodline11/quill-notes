# Quill Notes QA report (release v1.0.6)

## Verified in CI (all green before release)
- **52 JVM/Robolectric unit tests**: Room DAO and repository (save, update, labels, pin, archive, colour, trash, purge after retention, empty-note discard, duplicate, cascade delete), search ranking (title > label > body > item, every word must match, tie-break by recency), sort orders, checklist ops (tick sinks, reorder, delete, insert), undo/redo history, reminder maths (presets, snooze, chip text, post-reboot plan), trash rules, backup JSON round trip and merge (existing notes are never changed, repeat import adds nothing, labels merged, garbage file rejected).
- **16 Roborazzi screenshots** in `qa/screenshots`: home (grid, list, search, label filter), empty, no matches, editor (checklist, text, new), quick capture (filled and empty), settings, and home, editor, capture and settings at 200% font scale. Compared by eye with the mockups; fixes made below.
- **25 instrumented UI tests on API 34 and API 36 emulators** (animations off): quick capture opens focused, capture with label and reminder (alarm armed), create note in editor, create checklist and tick (sinks), reorder and delete items, undo/redo, pin, colour, label filter, instant search (title, body, item, label, no matches), archive and restore, swipe-to-archive with Undo, trash and restore, trash Undo, reminder chip on card, real alarm fires a notification with Done and Snooze (Snooze re-arms, Done clears), missed reminder after reboot is shown and future ones re-armed, backup export/import round trip plus merge, settings persist and drive new notes, labels create/rename/delete, empty notes discarded, rotation keeps text, Share-to-Quill creates a note, widget layout inflates and its New checklist intent opens a checklist, 500-item checklist scroll and tick, 400-line note stored and opened.
- **Kill and relaunch** on both APIs: type a note, background, `kill -9`, new process shows the text on home and in the editor.
- Lint (errors fail) and signed release build.

## Screenshot mismatches found and fixed
- Chips at 200% font were ellipsised ("Mon 07..."): card chips now wrap.
- Search placeholder was clipped at 200%: now wraps and the bar grows.
- Capture chips touched the text at 200%: spacing added.
- Test frame showed a wrong-colour status-bar strip above editor/capture: harness only, fixed so the screenshots match what a phone shows.
- Real bug found by the emulator suite: the widget layout used a `View` spacer that RemoteViews cannot inflate (the widget would have failed to load). Replaced with a margin.

## Not verified / known gaps
- Android system pickers for export/import (Storage Access Framework) were not driven through the UI; the backup code is tested through a real ContentResolver on the emulator and the Settings rows exist. The picker itself is stock Android.
- Reboot re-arming is tested by calling the boot receiver's code, not by rebooting the emulator.
- The widget was inflated and its intent tested, but not placed on a launcher.
- Reminder notification test is timing-based: it failed once on API 34 (attempt 1) and passed on the automatic retry; 36 passed first time.
- Voice notes and photo attachments from the mockup's capture sheet are not built (no mic or camera permission, not in the feature list), so those two icons are left out.
- FAB-to-sheet shared-element morph and drag-handle reordering were skipped; the sheet uses a spring slide and items reorder with up/down buttons. Animations (card stagger on first load, check stroke draw, pin spring, tint cross-fade, sheet spring) all switch off when the system animator scale is 0.
- Not tested on a physical Pixel 10 Pro XL; TalkBack not exercised (content descriptions are set).
