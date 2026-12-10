# Changelog

Everything added, changed or removed in NoteWright, newest first.
Versions follow major.minor.patch. 1.0.0 will be the first public release, as part of Plainwright 1.0.

## [0.0.2] - 2026-12-10

### Added
- Notes and checklists, saved on the phone as you type. There is no Save button, and a note left empty is not kept.
- A round + button at the bottom right asks Note or Checklist.
- Checklists: Enter starts the next item, ticked items get a line through them and move below the open ones.
- List and grid views; sort by last changed, date created, title or colour; all remembered between visits.
- Eight note colours, and a filter to show one colour at a time.
- Search across titles and text, as you type.
- Pin notes to the top. Long-press a note to select several, then pin, colour or move them to the Trash.
- Note actions: colour, pin, turn into a checklist or back into a note, make a copy, share, move to Trash.
- Trash: notes stay 30 days, then are deleted for good. Restore one, delete one now, or empty the Trash.
  Moving notes to the Trash can be undone straight away.
- docs/FEEL.md: how NoteWright should feel to people coming from Evernote and ColorNote, written clean-room.

### Changed
- The empty first screen now explains how to write the first note.

### Permissions
- None. Sharing a note uses Android's own share menu.

## [0.0.1] - 2026-12-10

### Added
- App setup: Kotlin and Jetpack Compose, for Android 9 (API 28) and newer.
- Application ID `app.plainwright.note`.
- Notes screen with an empty state. Writing notes comes in the next versions.
- About Plainwright screen, from plainwright-common.
- NoteWright app icon, including the themed icon on Android 13 and newer.
- Backup rules: notes can move to a new phone directly but are never copied to a cloud account.
- Automatic build and tests on GitHub Actions for every push and pull request.

### Permissions
- None. NoteWright does not ask for internet access or anything else.
