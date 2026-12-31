# Changelog
## Unreleased
### Removed
- Root mode, the bundled SDK `adb`/`fastboot` binaries, and firmware package flashing.
### Added
- Adaptive launcher icon with a themed (monochrome) layer.
### Changed
- ADB and Fastboot are no longer labelled as previews; other protocols still are.
### Backend
- Real ADB and Fastboot through bundled SDK tools (root required); device list, info, commands, confirmations, output.
- Added Fastboot lock state tab and reboot targets; removed Fastboot "Read partition".
- Added unit tests.
### Added
- Snackbar after each preview, with a shortcut to the history.
- Destructive filter and clear-history confirmation in Operations.
- Device manager empty state; clear button on file selectors.
- Dashboard button to Device manager, and "View all" on recent activity.
- ARCHITECTURE.md.
### Fixed
- System bar icons now follow the in-app theme.
- Write partition needs both name and image; erase and uninstall need the name.
- File selectors show the file's display name instead of a document ID.
- Confirm dialog, search and filter survive rotation.
### Removed
- "Previewed actions" readout on the dashboard (replaced by app status).
### Changed
- Refined dark palette, type scale and shapes.
- New dashboard with device readout and adaptive service-mode tiles.
- Tool screens grouped into information, parameters, actions and destructive actions, with a protocol stage strip.
- Grouped navigation drawer; permanent drawer at 840dp and wider.
- Console view for ADB shell and logs, Samsung firmware slots, numbered loader order, reboot destination rows.
- Neutral light theme surfaces; single-column readouts and tiles at large font sizes.
- File slots, timestamped operation log, tab crossfade.

## 0.1.0
- First UI preview: navigation, tool screens, previews, history, settings.

## Unreleased
- Added non-root USB ADB/Fastboot and wireless ADB (pair and connect).
- Added `backend/nonroot/`, `FastbootOpsTest.kt`, `third_party/`; edited `DeviceViewModel.kt`, `LionApp.kt`, Gradle files, manifest, BACKENDS.md. No files removed.
- Dependencies: coroutines, okio, BouncyCastle, spake2-kt, androidx.core.
- Licensing: adb-kt, fastboot-kt and Dioxamine USB transports are Apache-2.0 (license and notice kept in `third_party/`).
- Upgraded Kotlin 2.0.21 to 2.4.10 (required by spake2-kt).
- Confirmation shows the device name and serial, re-checked before running.
- Cancel closes the USB connection; unplugging aborts the operation and updates the list.
- README, ARCHITECTURE, BACKENDS and DEVELOPMENT_LOG updated; credited rhythmcache.
