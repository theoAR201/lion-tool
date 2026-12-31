# Development log

## 2027-01-01: UI refinement
- Theme.kt: palette, typography, shapes, spacing.
- Components.kt: Panel, Readout, ReadoutGrid, StatusChip, Stages, FileSelector.
- LionApp.kt: dashboard, tool layouts, drawer, wide-screen layout, operation log, tab crossfade.
- LionViewModel.kt: history entries now hold name, time and destructive flag (in memory only).
- No backend, device, USB or flashing code added.
- Verification: debug APK build in GitHub Actions. Not run on a device or emulator, so screen sizes were reviewed in code only.

## 2027-01-01: Screen-specific layouts
- ADB Shell/Logs console, Samsung Flash slots, loader order, reboot rows.
- Light palette and large-font handling.
- UI only. Not run on a device or emulator.

## 2027-01-01: Feedback and input fixes
- Modified: LionApp.kt, Components.kt, LionViewModel.kt, Theme.kt, CHANGELOG.md, README.md. Created: ARCHITECTURE.md. Removed: none.
- Why: previews gave no visible response, destructive buttons enabled on partial input, and bar icons could be unreadable.
- UI only; no backend or device code.
- Not run on a device or emulator. Build status: see the GitHub Actions run for this commit.
- Outstanding: settings and history are not persisted; no tests or screenshots; drawer has no icons; protocol screens keep their existing layouts.

## 2027-01-01: ADB and Fastboot backend
- Created: backend/Core.kt, backend/Commands.kt, ui/DeviceViewModel.kt, BackendTest.kt, BACKENDS.md.
- Modified: build.gradle.kts, build.yml, Catalog.kt, Components.kt, LionApp.kt, docs.
- Decision: root mode, because rootless USB needs native descriptor passing.
- Tests: JVM unit tests in CI (result in the Actions run). Hardware testing: none.

## 2027-01-01: Non-root ADB and Fastboot (feat/nonroot-usb)
- Decision: Android USB Host with adb-kt and fastboot-kt, replacing the earlier view that rootless USB needs native descriptor passing.
- Sources vendored (commits in `third_party/*/COMMIT`); Dioxamine supplies the two USB transports, unmodified.
- Problems: spake2-kt needs Kotlin 2.4 (upgraded); wrong FileKeyProvider package (fixed); CI log host unreachable (workflow now annotates errors).
- Follow-up: serial in confirmation and re-check, cancel closes USB, attach/detach handling.
- Tests: JVM unit tests in CI. Hardware testing: none.
- Remaining: interactive shell, live logcat, mDNS discovery, firmware package in Standard mode, partition list on screen, wider test coverage.

## 2027-01-01: Signing, icon, root mode removal
- Added CI signing from repository secrets and an adaptive launcher icon.
- Fixed a stray brace in `UsbBackend.kt` that broke the build.
- Removed root mode: one non-root backend, smaller APK. Firmware package flashing went with it.
- Verification: unit tests and debug build in GitHub Actions. Signed release build not yet run. Hardware testing: none.
- Later: USB OTG ADB and Fastboot reported working on hardware; wireless pairing needs work. Split the pair and connect fields; not yet retested.
- Later: maintainer reported ADB and Fastboot fully tested. Added sideload, screenshot, TCP mode, slots, logical partitions and a Fastboot console; these are covered by CI build and partial unit tests only.
- Later: simplified the ADB and Fastboot screens and removed screenshot. UI not yet checked on a device. scrcpy-style mirroring is wanted later.
- Later: added Device manager detection. CI only; not yet checked with a connected device.
- Later: maintainer tested ADB, Fastboot and wireless ADB successfully. Renamed the ADB key label and completed Device manager and Dashboard details; those two are not yet tested on hardware.
