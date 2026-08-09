# Android TV PDF Display Setup Guide

Turn an ordinary Android TV into an offline, portrait-first PDF slideshow. This included guide is selected on first launch so you can test playback before importing your own documents.

## Quick start

1. Install the APK on an Android TV running Android 6.0 or newer.
2. Open TV PDF Display and play this guide once to confirm the screen orientation.
3. Choose **Manage playlist**, then **Import PDFs**.
4. Select documents from USB or local storage.
5. Arrange the playlist, select the documents to show, and start the slideshow.

> Tip: Keep this guide selected until the TV, remote, and orientation have been checked. You can deselect it later.

## Install the app

The TV needs Android TV 6.0 (API 23) or newer and a standard remote with a D-pad, Center/Enter, and Back button. The app does not need an Internet connection, account, server, or external PDF viewer.

To build from source on a development computer:

1. Install JDK 17 and Android SDK platform/build tools 36.
2. From the project root, run `./gradlew :app:verifyBundledAssets :app:testDebugUnitTest :app:assembleDebug`.
3. Connect the TV with Android Debug Bridge enabled.
4. Run `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

The debug APK is suitable for testing. Create and protect your own signing key before distributing a production release.

## Import PDFs

1. Copy the PDFs you want to display onto a USB drive, or place them in TV-accessible local storage.
2. Connect the USB drive to the TV.
3. Open **Manage playlist** and choose **Import PDFs**.
4. Use the Android document picker to select one or more PDF files.
5. Review the accepted and rejected results.

Accepted files are copied into app-private storage, so the USB drive can be removed afterward. Password-protected, invalid, zero-page, duplicate, or insufficient-space imports are rejected without changing the existing playlist.

## Build your playlist

- Select the checkbox beside every document that should appear in the slideshow.
- Expand a document to move it up, down, or directly to the top.
- Choose **Manage pages** to hide pages that should not be shown.
- Use **Show all pages** to restore every page in that document.
- At least one page must remain visible in each selected PDF.
- Expand an imported document and choose **Remove imported PDF** to delete its app-private copy.

The player advances through every visible page, moves to the next selected document, and loops back to the beginning.

## Display settings

The app is designed for vertically mounted 9:16 screens while continuing to support landscape TVs.

- **Page duration** controls how long each page remains visible.
- **Page transition** controls the transition between pages in one PDF.
- **PDF transition** controls the transition between documents.
- **Orientation** can follow the TV, rotate clockwise, rotate counter-clockwise, or force landscape.
- **Slideshow background** fills unused space around a fitted PDF page without cropping it.

If a TV ignores Android orientation requests, the app applies an in-app rotation fallback. Hold Back for five seconds to restore Auto orientation in an emergency.

## Remote controls

- D-pad Left/Right during playback: previous or next visible page.
- Center/Enter: show controls or activate the focused action.
- Media Play/Pause: pause or resume the slideshow.
- Media Previous/Next: previous or next visible page.
- Back during playback: continue, pause and return home, or stop and reset.
- Hold Back for five seconds: reset orientation to Auto.

The display stays awake and system bars are hidden only while full-screen playback is active.

## Startup options

Both startup modes are optional. A normal installation remains an ordinary Android TV app.

**Allow launch after boot** asks Android to resume the slideshow after startup. Android 11 and newer may block background launches, so the app uses the Display over other apps permission as a best-effort fallback. Some TV vendors also require their own Auto-start or Background start setting.

**Use as TV Home launcher** makes the slideshow app available as a Home app after an administrator explicitly opts in. When the TV supports Home-app selection, this is usually the more reliable signage startup path.

To restore the original launcher, choose **Change TV Home app**, select the vendor launcher, return to TV PDF Display, and then choose **Remove Home launcher option**.

## Privacy and limitations

- The app requests no Internet permission and uploads no documents.
- There are no accounts, analytics, advertisements, or cloud services.
- Imported PDFs remain in app-private storage on the TV.
- Diagnostic events are local and exclude document names, document paths, and private content.
- Boot launch depends on Android and TV-vendor restrictions; it is not guaranteed on every device.
- The app is not device-owner, lock-task, or kiosk-management software.
- You are responsible for having permission to display every PDF you import.

The source code, documentation, generic artwork, and this guide are distributed under the Apache License 2.0.
