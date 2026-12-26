![NoteWright: a free, open-source Android app with no ads, no paywalls and no account. In development.](assets/banner.png)

# NoteWright

A free, open-source notes and checklists app for Android, part of [Plainwright](https://plainwright.app): everyday apps with no ads, no paywalls and no account.

> **Status: in development, version 0.5.0.** Test releases are signed APKs on the [Releases](https://github.com/Plainwright/notewright/releases) page. Notes with bold, italic, headings and lists, checklists, undo and redo, folders, colours, search, the Archive, the Trash, backup files, home-screen widgets that scroll, sharing, reminders that can repeat, locking the app or one note, and importing from Evernote work. The features below are the plan for Plainwright 1.0 and may change before release.
> To hear when it's out, join the list at [plainwright.app](https://plainwright.app/#join).

NoteWright is for quick notes and checklists: shopping lists, ideas, phone numbers, plans. It opens fast, needs no account and keeps every note on your phone.

It's an alternative to apps like Evernote, ColorNote.

## Planned features

- Text notes with bold, italic, headings and lists, and checklists with sub-items
- Undo and redo
- Import from Evernote
- Eight colours
- Folders, pin and archive
- Search across every note
- Trash that keeps deleted notes for 30 days
- Home-screen widgets: a note, and quick add
- Share a note as plain text, and save text shared from other apps
- Reminders: a note or checklist reminds you at the date and time you pick, once or repeating
- Lock the app, or a single note, with fingerprint or PIN, using the phone's own screen lock

## Requirements

Android 9 or newer. NoteWright has no internet access. Its permissions are for reminders and the app lock:

- **Show notifications**: asked on Android 13 and newer, once, the first time you set a reminder.
- **Run at startup**: never asked; it lets NoteWright set its reminders again after the phone restarts.
- **Alarms & reminders**: never asked; it makes reminders come to the minute. Android 14 and newer leave it off,
  and reminders may then come a few minutes late until you allow it from the reminder sheet.
- **Use biometric hardware** (and **use fingerprint hardware** on Android 9): never asked; it lets the app lock show
  Android's own fingerprint and face prompt. NoteWright never sees a fingerprint or a face.

## Build it yourself

You need JDK 17 and the Android SDK (Android Studio includes both).
The shared Plainwright code lives in the `common/` folder as a git submodule, so clone with `--recursive`:

```
git clone --recursive https://github.com/Plainwright/notewright.git
cd notewright
./gradlew assembleDebug
```

On Windows use `gradlew.bat assembleDebug`. The app is written to `app/build/outputs/apk/debug/`.
If you cloned without `--recursive`, run `git submodule update --init` first.

`./gradlew assembleRelease` builds the smaller release version. Without a signing key it makes an unsigned APK in
`app/build/outputs/apk/release/`, which is how F-Droid builds it too. Signed releases use the project's own key, which
is never in this repo: Gradle reads where it is and its passwords from four Gradle properties or environment
variables, `PW_KEYSTORE_PATH` (the full path to the keystore file), `PW_KEYSTORE_PASS`, `PW_KEY_ALIAS` and `PW_KEY_PASS`.

Every push and pull request is also built, tested and linted on GitHub Actions; the debug APK is attached to each run.
Pushing a version tag such as `v0.1.0` drafts a GitHub release with the signed APK and its SHA-256 checksum.

## How it should feel

NoteWright should feel familiar to anyone coming from Evernote or ColorNote: the buttons are where your thumb expects them.
[docs/FEEL.md](docs/FEEL.md) lists what we keep, what we leave out on purpose, and how that page was written without copying anyone.

## What changed

See [CHANGELOG.md](CHANGELOG.md). Each version lists what was added, changed and removed.

## Guide

How to use it, step by step: [plainwright.app/guide#notewright](https://plainwright.app/guide#notewright)

## Licence

NoteWright is free software under the [GNU General Public License v3.0](LICENSE).

## Contact

hello@plainwright.app
