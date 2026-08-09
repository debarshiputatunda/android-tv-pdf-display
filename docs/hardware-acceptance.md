# Android TV Hardware Acceptance

Record the TV brand/model, Android version, panel mounting direction, APK commit, and test date before starting.

## Installation and bundled guide

- [ ] Clean-install a correctly signed APK on an ordinary Android TV.
- [ ] Confirm **Android TV PDF Display** appears in the launcher with its generic banner.
- [ ] Confirm the app is not offered as a Home app before administrator opt-in.
- [ ] Confirm the setup guide is the only bundled PDF and is selected on first launch.
- [ ] Play all guide pages and confirm they advance in order before looping.

## Orientation and layout

- [ ] Test vertically mounted screens rotated clockwise and counter-clockwise.
- [ ] Verify Auto, Portrait clockwise, Portrait counter-clockwise, and Landscape.
- [ ] Verify portrait and landscape PDF pages preserve aspect ratio without cropping.
- [ ] Verify no home, playlist, settings, dialog, or player control is clipped.
- [ ] Hold Back for five seconds and confirm orientation recovers to Auto.
- [ ] On a 4K TV, confirm pages remain sharp and the app remains responsive within the render cap.

## Remote and focus

- [ ] Confirm the teal focus indication is always visible on interactive screens.
- [ ] Confirm D-pad navigation reaches every action, setting, row action, and dialog choice.
- [ ] Confirm Left/Right and media Previous/Next change visible pages.
- [ ] Confirm Center shows controls and Play/Pause toggles playback.
- [ ] Confirm Back offers Continue, Pause and return home, and Stop and reset.

## Import and persistence

- [ ] Import multiple valid PDFs from USB in one picker operation.
- [ ] Import invalid, encrypted, zero-page, and duplicate files and confirm safe result messages.
- [ ] Remove the USB drive and confirm imported PDFs continue to display.
- [ ] Select, deselect, reorder, and remove imported documents; restart and confirm state persists.
- [ ] Change timing, transition, orientation, and background settings; restart and confirm they persist.
- [ ] Hide pages in bundled and imported PDFs and confirm autoplay and Previous/Next skip them both ways.
- [ ] Attempt to hide the final visible page and confirm the app refuses; use **Show all pages** and confirm every page returns.

## Startup, Home, and recovery

- [ ] With boot resume disabled, cold-boot and confirm the TV starts normally.
- [ ] Deny **Display over other apps** and confirm boot launch remains disabled with **Permission required**.
- [ ] Grant the permission and confirm boot launch status changes to **Enabled**.
- [ ] Cold-boot with a populated playlist and record success or the vendor background-start restriction.
- [ ] Opt into **Use as TV Home launcher** and confirm the app appears in Android's Home app settings only then.
- [ ] Select the app as Home, cold-boot, and press Home from another app; confirm the slideshow resumes.
- [ ] Confirm administrators can still open Android TV settings.
- [ ] Confirm **Remove Home launcher option** is unavailable while this app remains the selected Home app.
- [ ] Restore the vendor launcher, remove the Home option, and confirm the app is no longer a Home candidate.
- [ ] Interrupt power during playback, relaunch, and confirm the saved PDF/page resumes safely.
- [ ] Confirm an unreadable PDF is retried at reduced resolution, then skipped without stopping the playlist.
- [ ] Confirm an all-invalid selected playlist shows a recoverable error instead of crashing.

## Upgrade

- [ ] Install a prior build signed with the same private key and change playlist, settings, hidden pages, and playback position.
- [ ] Import at least one PDF and confirm it plays before upgrade.
- [ ] Install the new APK with `adb install -r` without uninstalling.
- [ ] Confirm playlist order, selections, settings, hidden pages, imported PDFs, and playback snapshot remain present.
- [ ] Confirm the package certificate SHA-256 remains unchanged.

## Endurance

- [ ] Run continuous playback for at least two hours with portrait and landscape pages.
- [ ] Confirm system bars stay hidden and the panel stays awake throughout playback.
- [ ] Confirm transitions remain smooth and memory use does not grow continuously.
- [ ] Pause, resume, import, reorder, and return to playback after the endurance run.
- [ ] Confirm the TV remains responsive to Home and Back at the end of the run.
