# Architecture
ADB and Fastboot have real backends; other protocols are UI previews.

- `model/Catalog.kt`: sections, tabs and items as data.
- `ui/LionApp.kt`: navigation (drawer; permanent at 840dp and wider) and screens. One generic renderer draws protocol tabs, with branches for Reboot, Shell, Logs and Samsung Flash. On ADB and Fastboot, `DevicePanel` shows the picker until a device is ready, then `ConnectedCard`; `Wireless` holds the connect and pair steps.
- `ui/DeviceManager.kt`: live USB list and Dashboard device card. `backend/Modes.kt` decides each device's mode. Details read there are held in `LionViewModel`; reads go through `UsbBackend`, whose shared lock allows one session at a time.
- `ui/Components.kt`: reusable composables.
- `ui/LionViewModel.kt`: in-memory state (section, tabs, field values, history, preferences). Lost when the process ends.
- `theme/Theme.kt`: colors, type, shapes, spacing.

Back closes the drawer first, then returns to the Dashboard. Future execution logic should live outside `ui`, behind the ViewModel.

## Backend (ADB, Fastboot)
`DeviceViewModel` holds live device state and calls `backend/`: `Commands.kt` (validation, arguments) and `Core.kt` (shared types). `backend/nonroot/` has `UsbBackend.kt` (permission, discovery, attach/detach, sessions) and `FastbootOps.kt` (command mapping, cancel). Protocol code is vendored in `third_party/`. See BACKENDS.md.
