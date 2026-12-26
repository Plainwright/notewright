# How NoteWright should feel

NoteWright replaces Evernote and ColorNote for people who only want notes and checklists. People who switch
should feel at home on day one: the buttons sit where their thumbs expect them and every action works the way
they already know.

This page is written **clean-room**. It describes how those apps behave and where their buttons sit, as anyone who
uses them sees it. No code, artwork, icons or text was copied from either app, and nothing here may be. NoteWright
writes its own code, uses its own icon and colours, and words things in its own voice.

## What people already know (keep it)

"0.0.2" means NoteWright 0.0.2 already worked this way; a later version number means that version added or changed it.

| Habit | Seen in | NoteWright |
|---|---|---|
| A round + button at the bottom right makes a new note: a green circle in Evernote's notes list, a rounded square in ColorNote | both | Round + button at the bottom right. It asks Note or Checklist, as ColorNote does from its menu. **0.0.2** |
| The app opens on the notes list, newest change first; ColorNote's settings call this the default screen | ColorNote (Evernote opens on a home dashboard) | Opens straight to the list, sorted by last change. **0.0.2** |
| A small count in capitals above the list, like "2 notes" | Evernote | Shown above the list. **0.0.2** |
| Each row shows the title, a line of text and the date as "Today" or a short date | Evernote | Same. **0.0.2** |
| One card with three tabs, Colour, Sort and View, opened from a colour-squares button in the top bar | ColorNote | Same sheet, opened from the top bar. **0.0.2** |
| Sort by last changed, created, A to Z or colour | ColorNote (also by reminder time) | All four, remembered. **0.0.2** |
| List or grid view | both (ColorNote also has details and large grid; Evernote has four list sizes) | List and grid; the grid adds columns on wide screens. **0.0.2**, wide screens **0.0.4** |
| Colour a note from a row of swatches; filter the list by colour | ColorNote (nine colours and none) | Eight colours and none, soft in light mode and deep in dark mode. **0.0.2** |
| Search sits at the top: a search icon in Evernote's top bar, a search tab with the field at the top in ColorNote | both | Search icon in the top bar; searches titles and text as you type. **0.0.2** |
| Select several notes, then act on all of them: from the list's ⋯ menu in Evernote, by long-press in ColorNote | both | Long-press starts selection: pin, colour, archive, Trash. The bar shows just the number. **0.0.2**, number **0.0.4** |
| In a note: a back arrow on the left; Share and a ⋯ button on the right of the top bar | Evernote | Back on the left; reminder bell, pin, **Share** and ⋯ on the right. **0.0.2**, Share in the top bar **0.0.5**, bell **0.0.6** |
| The ⋯ actions sheet in a note starts with Share, offers a copy, pinning and putting the note on the home screen, and ends with Move to Trash in red | Evernote | The ⋯ sheet lists colour, pin, turn into a checklist, copy, share, archive, **Add to home screen**, and last and in red Move to Trash. **0.0.2**, home screen **0.0.5** |
| Ticked checklist items are struck through, on by default | Evernote (a setting) | Ticked items are struck through and move below the open ones. **0.0.2** |
| Deleted notes go to a Trash first; it sits in a menu, not on the main screen | both (ColorNote's menu page, Evernote's account menu) | Trash in the ⋮ menu keeps notes 30 days. **0.0.2** |
| Archive notes to get them out of the way without deleting them | ColorNote (menu page, next to the Trash) | Archive from the selection bar or the ⋯ sheet; the Archive sits in the ⋮ menu next to Trash. **0.0.3** |
| Back up all notes to one file and restore it later, from the top bar's ⋮ menu and from settings | ColorNote | ⋮ menu: Back up notes and Restore from backup, through Android's own file picker. Restoring merges and never deletes. **0.0.3** |
| No Save button; leaving the note keeps it (general use) | both | Saves as you type. An empty note is thrown away. **0.0.2** |
| Two big buttons to start a new note or a new task right away, at the top of the home dashboard | Evernote | **Quick add** widget for the phone's home screen with Note and Checklist, and the same two choices on a long-press of the app icon. **0.0.5** |
| A note you can read without opening the app: a colourable scratch pad on Evernote's home dashboard, sticky-note widgets on the phone's home screen in ColorNote (general use) | both | **Note** widget: one note on the home screen in its own colour, with its checklist ticks; tap it to open the note. Pick the note when you place the widget, or use Add to home screen in the note. It updates as you write. **0.0.5** |
| A widget's own menu lets you open the notes list or start a new note | Evernote (in-app widgets) | The note widget opens its note; the Quick add widget starts a note or a checklist; tapping a widget whose note is gone lets you pick another. **0.0.5** |
| Both apps appear in Android's share menu, and text shared from another app becomes a note (general use) | both | Share text or a link to NoteWright from any app: it becomes a new note, saved straight away, and Back returns to the app you came from. **0.0.5** |
| Lock the app with a fingerprint or a passcode, and hide note text from widgets while it's locked: Evernote's passcode settings, ColorNote's master password (general use) | both | **Settings › App lock** uses the phone's own fingerprint, face or screen lock; no separate passcode to forget. Locks again as soon as you leave or after 1, 5 or 15 minutes. While it's on, Recents is blank, widgets show no note text and reminders say only "NoteWright reminder". **0.2.0** |
| A note can remind you at a date and time: a notification with the note's title, which opens the note, and a mark on the note in the list (general use) | both | **Bell** in the note's top bar: Later today, Tomorrow morning, Next week, or a date and time you pick. The reminder shows under the title and on the note in the list; tap it to change it, × to remove it. The notification opens the note. **0.0.6** |

## What people put up with (leave it out)

These are the parts of those apps that NoteWright removes on purpose:

- A sign-in wall before the first note (Evernote asks for a Google or Apple account or a new account). NoteWright
  opens on the notes list.
- A questionnaire before the first note: seven screens in Evernote about how you heard of it, your goals, your
  challenges and how confident you are with apps, then a fake "personalising" progress circle.
- Paywalls on first launch and later: weekly and yearly plans, free trials, a "personalised offer" coupon, a welcome
  gift, a yellow trial banner over the home screen and inside notes, and a premium crown tab with yearly and monthly
  plans in ColorNote. Everything in NoteWright is free.
- Asking for notification permission on first launch, before any reminder exists (ColorNote). NoteWright asks only
  when you set your first reminder, and if you say no, it says plainly what that means and doesn't ask again.
- A guided tutorial laid over the empty list (ColorNote). The empty list says in one line how to start.
- Signing in to back up online, sync on launch, connected calendar accounts and an email address for sending notes
  in. Notes stay on the phone; NoteWright has no internet permission and no account.
- An AI assistant button on every screen, AI settings pages, a "what's new" feed with a badge count, and a "like us"
  link to a social network.
- Features you pay for to organise notes: folders, text formatting, icons and AI writing behind ColorNote's premium.

## Versions

- **0.0.2:** notes and checklists saved on the phone, list and grid, colours, sort, search, pin, selection, Trash.
- **0.0.3:** Archive; back up all notes to one JSON file and restore it, merging by the newer copy.
- **0.0.4:** fixes from daily use: checklist cursor, list position after a note, backup edge cases, TalkBack labels.
- **0.0.5:** widgets and sharing: a note widget for the home screen and Add to home screen in a
  note, a Quick add widget and app-icon shortcuts for a new note or checklist, a Share button in the note's top bar,
  and text shared from other apps saved as a new note.
- **0.0.6:** reminders: a note or checklist reminds you at a date and time with a notification that opens it; the
  reminder shows on the note, can be changed or removed, survives a restart, goes with the note to the Trash, and is
  kept in backups.
- **0.1.0:** the first test release, with the same features as 0.0.6: the release APK is signed with Plainwright's
  own key and comes with a SHA-256 checksum, and the store listing is in `fastlane/`. No change to permissions.
- **0.2.0:** the app lock: Settings in the ⋮ menu, with Lock with fingerprint or PIN, using the phone's own screen
  lock. It locks again after a time you pick, hides NoteWright from Recents, and keeps note text off widgets and
  reminders while it's on. It never encrypts notes, so it can't lose them; without a screen lock it says so and opens.
- **0.3.0:** folders, in a row above the notes, and reminders that repeat every day, weekday, week, month or year. No
  change to permissions.
- **0.4.0:** undo and redo, bold, italic, headings and lists in a bar above the keyboard, locking a single note, and import from
  Evernote. No change to permissions.
- **0.5.0:** the Note widget scrolls, so a long note can be read on the home screen. No change to permissions.
- **Not yet, still to come:** a calendar and sorting by reminder time (ColorNote), a widget listing recent notes (Evernote's home
  dashboard has one), widget transparency (ColorNote's settings), a default colour for new notes and a font size setting (ColorNote's settings), more list
  views, and import from ColorNote backups.
