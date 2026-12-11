# How NoteWright should feel

NoteWright replaces Evernote and ColorNote for people who only want notes and checklists. People who switch
should feel at home on day one: the buttons sit where their thumbs expect them and every action works the way
they already know.

This page is written **clean-room**. It describes what those apps do, from using them as a normal user on a
phone (December 2026). No code, artwork, icons or text was copied from them, and nothing here may be. NoteWright
writes its own code, uses its own icon and colours, and words things in its own voice.

## What people already know (keep it)

| Habit | Seen in | NoteWright |
|---|---|---|
| A round **+** button at the bottom right makes a new note | both | Same place. It asks **Note** or **Checklist**, like ColorNote. |
| The notes list opens first, newest change at the top | both | Opens straight to the list, sorted by last change. |
| A small count above the list ("2 NOTES") | Evernote | Shown above the list. |
| Each row shows the title, a line of the text and the date as "Today" or a short date | Evernote | Same. |
| One sheet with three tabs: **Colour**, **Sort**, **View** | ColorNote | Same sheet, opened from the top bar. |
| Sort by changed, created, A to Z or colour | ColorNote | All four. |
| List or grid view | both | List and grid. |
| Colour a note; filter the list by colour | ColorNote | Eight colours that read well in light and dark mode. |
| Search sits at the top of the notes list | both | Search icon in the top bar; searches titles and text as you type. |
| Long-press a note to select several, then act on all of them | Evernote ("Select notes"), ColorNote | Long-press starts selection: pin, colour, delete. |
| In a note: back arrow on the left, actions behind **⋯** on the right | Evernote | Same. The ⋯ sheet lists colour, pin, copy, share and, last and in red, delete. |
| Ticked checklist items get a line through them | Evernote (on by default) | Ticked items are struck through and move below the open ones. |
| Deleted notes go to a Trash first | both | Trash keeps them 30 days; restore or delete for good. |
| Archive notes to get them out of the way without deleting them | ColorNote | Archive from the selection bar or the ⋯ sheet; the Archive sits in the ⋮ menu next to Trash. |
| Back up all notes to one file and restore it later | ColorNote | ⋮ menu: Back up notes and Restore from backup, through Android's own file picker. Restoring merges and never deletes. |
| No Save button; leaving the note keeps it | both | Saves as you type. An empty note is thrown away. |

## What people put up with (leave it out)

These are the parts of those apps that NoteWright removes on purpose:

- Sign-up, sign-in and a questionnaire before the first note. NoteWright opens on the notes list.
- Paywalls, weekly plans, trial banners, coupons and "Upgrade" buttons. Everything is free.
- Banners for features you didn't ask for (AI, calendars, widgets, what's new). The home screen is your notes.
- Uploading notes to someone's server. Notes stay on the phone; NoteWright has no internet permission.
- Notification permission on first launch. NoteWright asks for nothing until a feature needs it.

## Versions

- **0.0.2:** notes and checklists saved on the phone, list and grid, colours, sort, search, pin, selection, Trash.
- **0.0.3:** Archive; back up all notes to one JSON file and restore it, merging by the newer copy.
- **0.0.4:** fixes from daily use: checklist cursor, list position after a note, backup edge cases, TalkBack labels.
- **Later:** reminders, home-screen widget, lock with fingerprint or PIN, folders, undo and redo,
  text formatting, import from ColorNote and Evernote backups.
