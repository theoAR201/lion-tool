# Changelog
## Unreleased
### Added
- Settings overhaul: persistent preferences (theme, destructive-action confirmation, auto USB permission request, log recording, wait-for-device timeout), a Logs view/clear under Settings and Device manager, and live USB logging across attach/detach, identify, wait and commands.
- MediaTek Connect wait-for-device mode: tap Connect before plugging in; the app waits for a BROM/Preloader/DA device and handshakes immediately on attach (cancellable, 10 min). Connect is cancellable with a 180s run timeout.
- USB permission fix: permission is requested when selecting a MediaTek device, device state refreshes after granting, persistable URI grant for picked firmware folders. (USB_DEVICE_ATTACHED auto-launch filter reverted: it made some devices drop off USB before any action.)
- MediaTek full backend via a JNI build of Penumbra v2.0.0 (`libpenumbra_da.so`, arm64-v8a, built in penumbra-android-build): Connect with optional DA/Preloader/Auth upload, Enter DA mode, List/Read/Write/Erase partitions, Flash firmware from a picked folder (tree URI), reboot modes and Shutdown; HW sub-code and storage shown in device info. Exploits are disabled in the library build. See BACKENDS.md.
- MediaTek fixes: Connect no longer requires a Download Agent file; detection matches MediaTek download-mode devices on CDC interfaces; `GET_HW_CODE` reads code and status; scatter files with a `general` block or blank `file_name` parse correctly.
- MediaTek backend: non-root BROM/Preloader handshake and hardware-code read (`Connect`), a scatter file parser, and input validation for the partition and firmware actions. Partition read/write/erase and firmware flashing are validated but not yet executed; see BACKENDS.md. No root fallback: Lion Tool has no root backend to fall back to (root mode was removed earlier; see below).
- THIRD_PARTY_LICENSES.md: attribution for vendored and referenced third-party projects, including why Penumbra is referenced (not vendored) and why RaffXLink-android was evaluated and not used.
- Read details in Device manager, and a live Dashboard with model, mode, serial and app version.
- Device manager: live USB detection with mode, access request and a shortcut to the matching screen.
- ADB sideload, TCP mode, reboot to fastbootd and sideload.
- Fastboot command console, read all variables, set active slot, continue boot, logical partitions.
- ADB over USB and Wi-Fi, and Fastboot over USB, without root: device info, commands, confirmations, output.
- Serial re-check before USB commands, cancel for read operations, attach and detach handling.
- Fastboot lock controls and reboot targets.
- Adaptive launcher icon with a themed (monochrome) layer.
- CI signing for debug builds and for release builds on `v*` tags.
- Unit tests, ARCHITECTURE.md, BACKENDS.md.
- Snackbar after each preview, destructive filter and clear-history confirmation, Device manager empty state.
- Clear button on file selectors, dashboard button to Device manager, "View all" on recent activity.

### Changed
- MediaTek is no longer a pure UI preview: `Connect` is live (non-root USB, same technique as ADB/Fastboot). Its other actions remain previews in effect, since the backend declines to execute them until the DA protocol is verified.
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
