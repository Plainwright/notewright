# Changelog

Everything added, changed or removed in NoteWright, newest first.
Versions follow major.minor.patch. 1.0.0 will be the first public release, as part of Plainwright 1.0.

## [0.0.3] - 2026-12-10

### Added
- Archive: put notes away without deleting them. Archive from the selection bar or from a note's ⋯ actions,
  and undo straight away. Archived notes leave the notes list and its search. The Archive (⋮ menu, next to
  Trash) opens them, takes them out of the Archive, or moves them to the Trash.
- Back up notes: the ⋮ menu writes every note, archived and trashed ones included, into one file you choose,
  named like `NoteWright backup 2026-12-10.json`. The file is plain JSON that any text editor can read.
- Restore from backup: adds the notes this phone doesn't have and, for notes on both, keeps the copy that
  changed last. Nothing on the phone is deleted. A summary says how many notes were restored, updated or
  already up to date. Files from other apps, from a newer NoteWright or damaged files are refused with a message.

### Changed
- The notes database moves to version 2 (a new "archived" column). Notes from 0.0.2 move over unchanged.
- Restoring a note from the Trash puts it back where it was: in your notes or in the Archive.

### Permissions
- None. Backups go through Android's own file picker, so NoteWright still needs no storage or internet access.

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
