# Architecture
UI preview only; there is no device or backend layer.

- `model/Catalog.kt`: sections, tabs and items as data.
- `ui/LionApp.kt`: navigation (drawer; permanent at 840dp and wider) and screens. One generic renderer draws protocol tabs, with branches for Reboot, Shell, Logs and Samsung Flash.
- `ui/Components.kt`: reusable composables.
- `ui/LionViewModel.kt`: in-memory state (section, tabs, field values, history, preferences). Lost when the process ends.
- `theme/Theme.kt`: colors, type, shapes, spacing.

Back closes the drawer first, then returns to the Dashboard. Future execution logic should live outside `ui`, behind the ViewModel.

## Backend (ADB, Fastboot)
`DeviceViewModel` holds live device state and calls `backend/`: `Commands.kt` (validation, arguments, parsing) and `Core.kt` (root process execution, verification). The statement above about no backend applies to the other protocols only. See BACKENDS.md.
