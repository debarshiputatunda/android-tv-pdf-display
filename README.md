# Android TV PDF Display

Android TV PDF Display is an offline, portrait-first PDF slideshow for ordinary Android TVs. It imports PDFs from USB or local storage, presents selected pages in a looping playlist, and remains fully usable with a standard TV remote.

The repository contains generic source code and one freely distributable setup-guide PDF. It contains no organization-specific documents, branding, signing keys, analytics, accounts, advertisements, cloud services, or Internet permission.

## Features

- Android TV 6.0 (API 23) or newer.
- Portrait 9:16 displays as the primary layout, with landscape support.
- Import one or more PDFs through Android's document picker.
- Select, reorder, remove, and hide individual pages in a playlist.
- Configurable page duration, transitions, orientation, and background color.
- D-pad, Center/Enter, Back, and media-key controls.
- Optional resume-after-boot and opt-in TV Home launcher modes.
- App-private PDF storage and local-only diagnostic events.
- Bounded `PdfRenderer` bitmap use with reduced-resolution retry.

## Build

Install JDK 17 and Android SDK platform/build tools 36, then run:

```bash
./gradlew :app:verifyBundledAssets :app:testDebugUnitTest :app:assembleDebug
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Install or upgrade it on a connected Android TV:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

For an unsigned optimized build:

```bash
./gradlew :app:assembleRelease
```

Create and protect your own signing key before distributing a production APK. No private signing material is included in this repository.

## First launch and PDF import

The bundled **Android TV PDF Display Setup Guide** is selected on a clean installation so playback can be tested immediately. To add documents:

1. Copy the PDFs to a USB drive or TV-accessible local storage.
2. Open **Manage playlist** and choose **Import PDFs**.
3. Select one or more files in Android's document picker.
4. Review the accepted and rejected results.
5. Select and arrange the documents, then start the slideshow.

Accepted PDFs are copied into app-private storage, so the USB drive can be removed. Password-protected, invalid, zero-page, duplicate, and insufficient-space imports are rejected without changing the existing playlist.

## Remote controls

- D-pad Left/Right during playback: previous or next visible page.
- Center/Enter: show controls or activate the focused action.
- Media Play/Pause: pause or resume playback.
- Media Previous/Next: previous or next visible page.
- Back: continue, pause and return home, or stop and reset.
- Hold Back for five seconds: restore Auto orientation.

The display stays awake and system bars are hidden only during full-screen playback.

## Startup options

Both modes are optional; a normal install remains an ordinary Android TV app.

- **Allow launch after boot** requests a best-effort slideshow resume after startup. Android 11 and newer may require **Display over other apps**, and some vendors require an additional auto-start setting.
- **Use as TV Home launcher** exposes the app as a Home candidate only after an administrator opts in. This is not device-owner, lock-task, or kiosk-management software.

The app refuses to remove its Home component while it is still the selected Home app, preventing a TV from being left without a working Home target.

## Verification

Run the full local gate:

```bash
./gradlew clean :app:verifyBundledAssets :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease
```

With a TV or emulator connected, run:

```bash
./gradlew :app:connectedDebugAndroidTest
```

The device checklist is in [docs/hardware-acceptance.md](docs/hardware-acceptance.md). The bundled guide is generated reproducibly from [docs/setup-guide.md](docs/setup-guide.md):

```bash
python3 -m tools.setup_guide.generate
```

## Privacy and limitations

- No Internet permission, upload path, account, analytics, advertising, or cloud service.
- Imported documents stay in app-private storage on the TV.
- Local diagnostic events exclude document names, paths, and private content.
- Boot behavior varies by Android version and TV vendor and is not guaranteed.
- You are responsible for permission to display the PDFs you import.

## License

Licensed under the [Apache License 2.0](LICENSE).
