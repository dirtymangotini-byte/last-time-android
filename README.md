# LastTime

LastTime is a calm, private Android tracker for the last time you did something. Water the plants. Change the filter. Call a friend. Take a dose. Clean the gutters.

Open the app, see what is due, and tap once when you have done it. LastTime records the date and moves the item back to Fine. There are no streaks, no guilt and no fixed clock schedule. A repeat interval is only a gentle line.

LastTime 1.0.0 is a phone-first app for one person. It has no accounts, no server, no ads, no analytics and no AI. All data stays on the phone. The only network use is the update check and APK download from GitHub Releases.

## What it does

- **Due today** and **Fine** sections on one home screen.
  - Due today holds overdue items (most overdue first), then items due today, then never-done repeating items.
  - Fine holds items that are not due yet (soonest due first), then items without a repeat interval by name.
- Each row shows the item's icon or colour, name, "3 days ago" and its due state.
  - **Amber** means due today.
  - **Red** means overdue.
  - Fine items use the normal card colour.
- **One tap to reset.** Tap the round check button on a row to set "last done" to now. A snackbar offers **Undo**. Undo removes that one reset and rebuilds the last date from the remaining history.
- **Detail screen.** Tap the row to open it. See the last date, the full history newest first, edit, or delete with confirmation. Delete also removes its history.
- **Add and edit.** Name is required. Icon, colour, repeat interval in days and note are optional. A repeat interval must be from 1 to 3650 days.
- **New items** show "Not done yet". A new item with a repeat interval is due at once, but is not marked overdue.
- **Backup.** Export all items and history as a JSON file from Settings. Import replaces all data after you confirm. A damaged or invalid file changes nothing.
- **What's new.** The app bundles the repo's `CHANGELOG.md` and shows it offline.
- **Updates.** A quiet check at most once a day at launch, plus Check for updates in Settings. A newer version shows its release notes. Download and Install use Android's own installer.

No notifications, alarms, background jobs or home screen widgets are used in 1.0.0. It is a list you check.

## Privacy and permissions

LastTime asks for only two Android permissions:

- `INTERNET` — used only by the update check and APK download from GitHub Releases.
- `REQUEST_INSTALL_PACKAGES` — lets LastTime open Android's installer for an update you downloaded. Android asks you to allow installs from LastTime. Nothing is installed unless you tap Install update.

Backup export and import use Android's file picker, so LastTime needs no storage permission. Android backup is turned off for the app. There are no accounts, ads, analytics, trackers or AI services.

## Install

Requirements: Android 8.0 (API 26) or newer. Built for Android 16 (API 36) and tested on an Android 16 emulator. It also runs on newer Android versions, including Android 17.

1. Open the latest release: [github.com/dirtymangotini-byte/last-time-android/releases/latest](https://github.com/dirtymangotini-byte/last-time-android/releases/latest).
2. Download `lasttime-1.0.0.apk`.
3. Open the file on the phone and allow installs from your file manager or browser if Android asks.
4. The `android-latest` release holds the newest APK for older installs.

Every APK is signed with the fixed debug key committed at `app/lasttime-debug.keystore`. This is a sideload key, not a Play Store upload key. Keeping the same key lets a newer APK install over an older LastTime install without losing data.

## Updates

Each version has one GitHub release tagged `v<version>`, for example `v1.0.0`. That release carries its own APK, for example `lasttime-1.0.0.apk`. The release body starts with a marker line:

```
Version 1.0.0 · build 1
```

The build number is the APK's `versionCode`. Version 1.0.0 is build 1. Each later version bumps both the version name and the build number.

The `android-latest` release always holds the newest APK for old installs. The app's update check reads the release list, picks the newest versioned release, and ignores `android-latest` when a versioned release exists.

A release is offered when its version is newer than the installed version, or when the version is the same and its build number is higher. After download, LastTime checks that the file is a LastTime package with the same package name, no lower version code, and the same signing certificate as the installed app. A different key is refused with a clear message: back up, uninstall the old app once, then install the new APK.

The update check sends no personal data. It is a plain GET request to the public GitHub Releases API. UI text and release notes are in English in 1.0.0.

## Backup format

Backups are UTF-8 JSON with a format version:

```json
{
  "app": "LastTime",
  "format": 1,
  "exportedAt": "2026-12-27T15:30:00Z",
  "items": [
    {
      "id": 1,
      "name": "Water plants",
      "icon": "leaf",
      "colour": "green",
      "repeatDays": 7,
      "note": "Balcony",
      "lastDoneAt": "2026-12-27T10:00:00Z",
      "createdAt": "2026-12-01T09:00:00Z"
    }
  ],
  "history": [
    { "id": 1, "itemId": 1, "doneAt": "2026-12-27T10:00:00Z" }
  ]
}
```

- `icon`, `colour`, `repeatDays`, `note` and `lastDoneAt` can be `null`. `lastDoneAt` is `null` when the item has never been done.
- History is the source of truth for "last done". Import refuses a file where an item's `lastDoneAt` does not match its newest history entry.
- Import checks the whole file first: app name, format, item names, IDs, icons, colours, repeat intervals, dates and links between history and items.
- Maximum backup size is 5 MB. Empty backups are valid.
- Import replaces all items and history in one database transaction. Export first if you are unsure.

## Build and test

Tools: JDK 17, Gradle 8.11.1, Android SDK platform 36 and build-tools 36.0.0. The project uses Kotlin 2.0.21, Jetpack Compose (BOM 2024.12.01), Material 3, Room 2.6.1 and DataStore 1.1.1.

```bash
# Unit tests (JVM)
gradle testDebugUnitTest --no-daemon --console=plain

# Debug APK
gradle assembleDebug --no-daemon --console=plain

# Emulator UI journey (needs a running emulator or device)
gradle connectedDebugAndroidTest --no-daemon --console=plain
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### Unit tests

- `ScheduleTest` — due dates, local-day labels, amber/red states, section order and history as the source of truth.
- `BackupCodecTest` — JSON round trip, empty backups, bad files, orphan history and mismatched dates.
- `ChangelogTest` — newest-first version parsing.
- `UpdateCheckTest` — release selection, version and build comparison, APK asset selection, note cleaning and signer matching.

### Emulator UI journey

`AppJourneyTest` runs on an Android 16 emulator in CI. It covers:

- empty home;
- overdue, due-today and never-done sections and their order;
- adding an item with icon, colour, repeat days and note;
- one-tap reset, Undo, and reset again;
- detail, history, a second reset, edit, and saved changes;
- delete with Cancel and then Delete;
- Settings, version and build text, What's new;
- a real JSON export, deleting an item, importing that file, confirming Replace all, and checking that the deleted item returns.

The Android file picker is stubbed in the test to a private file in the app cache, reached through the app's own FileProvider. The app still writes and reads real JSON through Android's content resolver.

## Continuous integration and releases

`.github/workflows/android.yml` runs on pushes to `main`, pull requests and manual starts.

**Build job**

1. Runs unit tests.
2. Reads `versionName` and `versionCode` from `app/build.gradle.kts`.
3. Builds the debug APK named `lasttime-<version>.apk` and uploads it as a workflow artifact.

**Emulator job**

1. Enables KVM on Ubuntu 24.04.
2. Downloads the APK artifact and installs it on a Pixel 6 emulator with Android 16 (API 36).
3. Runs `AppJourneyTest` through `connectedDebugAndroidTest`.

**Release job**

Runs only after both jobs pass, on a non-PR run in `main`.

1. Creates release `v<version>` if that tag does not exist yet. The release carries `lasttime-<version>.apk` and a body starting with `Version <version> · build <versionCode>`, followed by that version's section from `CHANGELOG.md`.
2. Updates the `android-latest` release with the newest APK.
3. Skips the versioned release when its tag already exists, so each version has one release. The `android-latest` update still runs, so it can recover if the versioned release succeeded but the `android-latest` update failed.

To publish a new version, raise `versionName` and `versionCode` in `app/build.gradle.kts`, add a section at the top of `CHANGELOG.md`, and push to `main`.

## Project layout

```
app/src/main/java/com/mangotini/lasttime/
  MainActivity.kt            Navigation host and lifecycle refresh
  MainViewModel.kt           Home state, actions, backup IO, update state and messages
  LastTimeApp.kt             Application container
  data/                      Room database, repository, update preferences
  domain/                    Items, schedule rules, text labels, backup codec, changelog parser
  updates/                   Pure release parsing and network/installer manager
  ui/                        Theme, home, detail, edit, settings, What's new, update dialog
app/src/test/                JVM unit tests
app/src/androidTest/         Emulator UI journey
.github/workflows/           CI and release workflow
.github/scripts/             Emulator test runner
CHANGELOG.md                 Newest first; bundled into the app for What's new
```

## Licence

LastTime is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

LastTime is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.

See [LICENSE](LICENSE) for the full GPL-3.0 text.
