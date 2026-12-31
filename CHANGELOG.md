# Changelog
## Unreleased
### Added
- Read details in Device manager, and a live Dashboard with model, mode, serial and app version.
- Device manager: live USB detection with mode, access request and a shortcut to the matching screen.
- ADB sideload, TCP mode, reboot to fastbootd and sideload.
- Fastboot command console, read all variables, set active slot, continue boot, logical partitions.
- ADB over USB and Wi-Fi, and Fastboot over USB, without root: device info, commands, confirmations, output.
- Serial re-check before USB commands, cancel for read operations, attach and detach handling.
- Fastboot lock state tab and reboot targets.
- Adaptive launcher icon with a themed (monochrome) layer.
- CI signing for debug builds and for release builds on `v*` tags.
- Unit tests, ARCHITECTURE.md, BACKENDS.md.
- Snackbar after each preview, destructive filter and clear-history confirmation, Device manager empty state.
- Clear button on file selectors, dashboard button to Device manager, "View all" on recent activity.

### Changed
- ADB and Fastboot: the device picker collapses to one card when connected; wireless options are hidden until needed.
- Merged the Fastboot slot and lock tabs; moved TCP mode to the connected card.
- Wireless ADB has separate pair and connect steps.
- ADB and Fastboot are no longer labelled as previews; other protocols still are.
- Redesigned dashboard, tool screens, drawer, theme and large-screen layout.
- Upgraded Kotlin to 2.4.10.

### Fixed
- Paired devices show `lion-tool` instead of the library's default `adb_kt` name.
- Stray brace that stopped `UsbBackend.kt` compiling.
- System bar icons follow the in-app theme.
- Destructive actions require their inputs; file selectors show file names; dialog, search and filter survive rotation.

### Removed
- Fastboot "Read partition" and the dashboard "Previewed actions" readout.
- Unreleased root mode, its bundled SDK binaries, and firmware package flashing.

## 0.1.0
- First UI preview: navigation, tool screens, previews, history, settings.
