# Changelog

Everything added, changed or removed in NoteWright, newest first.
Versions follow major.minor.patch. 1.0.0 will be the first public release, as part of Plainwright 1.0.

## [0.5.0] - 2026-12-26

Read a whole note on your home screen, in a smaller app.

### Added
- **Note widgets scroll.** A long note or checklist on the home screen can be read to the end, up to 200 lines, without opening it.
  With the app lock on, or for a locked note, the widget still shows none of its words.
- **Check for a new version**, in About Plainwright: opens this app's page on plainwright.app in your browser, where the newest
  version and its download are. NoteWright itself still never goes online.
- **Downloads for the other apps**, in the same place: each Plainwright app you can already get has a Download button.

### Changed
- **A smaller download**: about 2.1 MB instead of 3.8 MB. The code in the APK is compressed now; nothing was taken out.

### Development
- The Note widget's lines come from `NoteWidgetService`, which only the phone's widget host may connect to.

### Permissions
- No change since 0.4.0. Still no internet access.

## [0.4.0] - 2026-12-23

Undo, text that looks the way you want, notes only you can open, and your notes from Evernote.

### Added
- **Undo and Redo**, in a bar above the keyboard, for notes and checklists: typing goes back a word at a time, and pasting,
  ticking, removing items and turning a note into a checklist go back too. Leaving the note ends it.
- **Bold, italic, headings and lists**, in the same bar. Pick some words, or tap first and then type. Enter goes on with a
  bulleted or numbered list and counts for you, and Enter in an empty line ends it.
- **Lock this note**, in an open note's ⋯: it asks for your phone's fingerprint, face or PIN each time you open it. In the
  list it shows only its title, and search, widgets and reminders don't show its words either. It works with the app lock
  or without it.
- **Import from Evernote**, in the ⋮ menu: pick an .enex file, which Evernote's own Export makes. Notes keep their words,
  bold, italic, headings, lists, dates, tags and reminders still to come; a page of checkboxes becomes a checklist. They go in a
  folder named after the notebook. Importing the same file again adds nothing twice. Pictures and other files are left out,
  and NoteWright says how many.
- Backups hold the formatting and which notes are locked. Backups from older versions still open, and 0.3.0 can read these.

### Good to know
- Like the app lock, locking a note guards the screen. It doesn't encrypt the note, so it can't cost you one either, and in a
  backup file its words can be read.

### Development
- The database moves to version 5: a note's formatting, and whether it is locked. Notes are kept as they are, and their words
  stay plain text.
- 30 new unit tests, one of which makes 18,000 random edits and checks that no word is ever lost.

### Permissions
- No change since 0.3.0. Still no internet access.

## [0.3.0] - 2026-12-23

Folders, and reminders that repeat.

### Added
- **Folders.** New folder in the ⋮ menu makes one. A row above your notes then shows All and each folder by name; tap one
  to see only its notes. A note started in an open folder goes in it. Move notes with Move to folder: in an open note's
  ⋯, or for several at once, in the ⋮ of the bar that shows how many are selected.
- ⋯ next to the number of notes in an open folder renames or deletes it. Deleting a folder never deletes a note: they are
  all still under All.
- Search looks in every folder, and a note's card says which folder it is in.
- **Repeating reminders.** Repeat in the Remind me sheet: every day, every weekday, every week, every month or every year.
  When one goes off, the note gets its next time by itself. Ones missed while the phone was off are skipped, except the
  last, which shows when the phone is back on. A reminder on the 31st comes on the last day of shorter months.
- Backups hold folders and repeats. Restoring puts notes back in their folders, and never makes two folders of the same
  name. Backups from older versions still open.

### Changed
- With notes selected, Select all moved into the bar's ⋮, to make room.

### Development
- The database moves to version 4: a table of folders, and a note's folder and repeat. Notes are kept as they are.
- 13 new unit tests.

### Permissions
- No change since 0.2.0. Still no internet access.

## [0.2.0] - 2026-12-22

The app lock: NoteWright can ask for your fingerprint, face or screen lock before it shows any note.

### Added
- **Settings**, in the ⋮ menu, with the app lock. Turn on Lock with fingerprint or PIN and NoteWright asks for the
  phone's own fingerprint, face, PIN, pattern or password when it starts, and again after it has been out of sight
  for the time you pick: as soon as you leave, or 1, 5 or 15 minutes after (1 minute at first). Turning it on asks
  once, so you know it works.
- While NoteWright is locked, nothing behind the lock is drawn: not the list, a note, Settings or the widget's note
  picker. Unlocking takes you back to where you were. A widget tap, a reminder, a shortcut or shared text opens what
  it was for once you unlock; shared text is saved straight away, before NoteWright asks.
- While the lock is on, Recents shows NoteWright blank and screenshots of it are blocked; note widgets keep their
  colour but show "Locked note" instead of the note's words; reminders say only "NoteWright reminder", also those
  already showing when you turn the lock on.
- If the fingerprint prompt can't work on a phone, NoteWright asks for the screen lock instead.

### Your notes stay safe
- NoteWright has no PIN of its own; it uses the phone's screen lock, so there is nothing new to forget. The lock
  never encrypts, changes or deletes notes, so a forgotten PIN can't cost you any.
- If the phone's screen lock is removed, NoteWright has nothing to ask for: the lock screen says so, with a button
  to open NoteWright and one to set a screen lock, and Settings shows the lock as paused until there is one again.
  Taking away fingerprints or faces alone changes nothing: NoteWright asks for the PIN, pattern or password.
- Backup files are not locked; Settings says to keep them somewhere private.

### Permissions
NoteWright still has no internet access. Two are new, both for the app lock, and both granted on install without
asking:
- **Use biometric hardware** (`USE_BIOMETRIC`) and, for Android 9, **Use fingerprint hardware** (`USE_FINGERPRINT`).
  They let NoteWright show Android's own fingerprint and face prompt. NoteWright never sees a fingerprint or a face,
  only whether you unlocked.

## [0.1.0] - 2026-12-16

The first test release, with the same features as 0.0.6. The APK on the Releases page is signed and has a SHA-256
checksum next to it.

### Added
- Release APKs are signed with Plainwright's own key, and each one comes with a SHA-256 checksum, so you can check
  that the file you downloaded is the one built from this source.
- The store listing (name, descriptions and what's new) in `fastlane/metadata/android/en-US/`, where F-Droid reads it.

### Changed
- Release APKs no longer carry the list of libraries the build tools add by default, which was encrypted so that
  only Google could read it.

### Permissions
- No change since 0.0.6: notifications, alarms & reminders and run at startup, all for reminders. Still no
  internet access.

## [0.0.6] - 2026-12-16

Reminders: a note or checklist can remind you at a date and time.

### Added
- Reminders. Tap the bell in a note's top bar and pick Later today (18:00, offered until 17:00), Tomorrow morning
  (09:00), Next week (09:00 a week from today), or a date and time of your own. A time that has already passed
  can't be picked. A note with nothing in it can't have a reminder.
- At that time a notification shows the note's title and its first lines, or a checklist's items still to do.
  Tap it to open the note. On a locked phone set to hide private content, it says only "NoteWright reminder".
- The reminder shows under the note's title and on the note in the list, the grid and the Archive, as
  "Tomorrow, 09:00" or "Wed 23 Dec, 18:00". Tap it to change it, or × to remove it, with Undo.
- Once a reminder has gone off it leaves the note, and opening the note clears its notification.
- Reminders survive a phone restart and NoteWright updates. A reminder whose time passed while the phone was off
  shows once the phone is on again and unlocked.
- Moving a note to the Trash removes its reminder, and its notification if one is showing. Undo straight away puts
  the reminder back if its time is still to come. Restoring a note from the Trash later doesn't.
- Backups now include reminders. Restoring a backup keeps only reminders still to come, so an old backup doesn't
  set off reminders that went off long ago, and it never takes away a reminder the phone is still waiting for.

### Changed
- The notes database moves to version 3 (a new "reminderAt" column). Notes from 0.0.5 move over unchanged.
- Backups from 0.0.5 and earlier restore as before; older NoteWright versions skip the new reminder field.

### Permissions
NoteWright still has no internet access. These three are new, all for reminders:
- **Show notifications** (`POST_NOTIFICATIONS`). Asked on Android 13 and newer, once: the first time you set a
  reminder, never at start. If you say no, NoteWright says plainly that the reminder is kept but can't show, with a
  button to Android's notification settings. It doesn't ask again. Older Android versions don't ask.
- **Run at startup** (`RECEIVE_BOOT_COMPLETED`). Never asked: Android grants it on install. Android forgets every
  alarm when the phone restarts; this lets NoteWright set its reminders again.
- **Alarms & reminders** (`SCHEDULE_EXACT_ALARM`). Never asked. It makes reminders come to the minute.
  Android 9 to 11 don't need it, and Android 12 and 13 allow it on install. Android 14 and newer leave it off; then
  reminders still come, but may be a few minutes late (NoteWright plans its alarms so that Android's delay stays
  under about 10 minutes). The reminder sheet then offers Allow on-time reminders, which opens Android's own page
  for it. NoteWright doesn't use the alarm-clock permission Android keeps for alarm and calendar apps.

## [0.0.5] - 2026-12-11

Widgets and sharing, so notes reach the home screen and other apps.

### Added
- Note widget: one note or checklist on the home screen, in the note's own colour, with its ticked items struck
  through. Tap it to open the note. Pick the note when you place the widget, or tap Add to home screen in a note's
  ⋯ actions. It changes as you write, follows dark mode, and can be pointed at another note from the launcher.
  If its note goes to the Trash or is deleted, tapping the widget lets you pick another.
- Quick add widget: a bar with Note and Checklist that starts a new one in one tap.
- Long-press the app icon for New note and New checklist.
- Share text or a link to NoteWright from any app: it becomes a new note, saved straight away, and Back takes you
  back to the app you came from. A page or email title becomes the note's title, and a checklist shared from
  NoteWright comes back as a checklist.
- Share in a note's top bar, next to pin.

### Changed
- Saving a note no longer depends on the screen staying open, so a note left at the moment the app closes is
  still kept.
- Note colours are kept in one place for the app and the widgets.

### Permissions
- None. Widgets and sharing need no permissions, and NoteWright still has no internet access.

## [0.0.4] - 2026-12-11

Fixes from using 0.0.3 every day. No new features.

### Fixed
- Checklists: ticking or removing an item no longer moves the cursor, and what you type next, into a different item.
- Typing fast or with autocorrect no longer risks dropping a letter or making the cursor jump.
- Leaving a note and opening it again straight away always shows your latest words, never the copy from a moment before.
- Coming back from a note returns to the same place in your notes, the Archive or the Trash, instead of the top of the list.
- Coming back to search results from a note no longer brings the keyboard up over them.
- Selecting more than 999 notes and then pinning, colouring, archiving or moving them to the Trash no longer
  closes the app on Android 9 to 11.
- A backup saved over an older, longer backup file could end in leftover text and then fail to restore.
  The file is now emptied before it is written.
- Backing up and restoring no longer freeze the screen while a big file is read or written, and a file too big
  for the phone's memory is turned down with a message instead of closing the app.
- The gap above the keyboard in a note is no longer as tall as the navigation bar.
- The selection bar shows just the number of notes selected, so it fits on narrow phones next to its five buttons.

### Changed
- Pasting several lines into a checklist item makes one item per line. Blank lines are skipped.
- Turned sideways, on a foldable or on a tablet, the grid shows more than two columns, and the list and the
  open note stay at an easy reading width in the middle of the screen.
- TalkBack: checklist tick boxes and remove buttons say which item they belong to, notes say what a tap and a
  long press do ("open", "select"), and section titles are read as headings.
- Restoring a backup larger than 32 MB is turned down. That is far more than any phone's notes.

### Permissions
- None. NoteWright still asks for no permissions, not even internet access.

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
