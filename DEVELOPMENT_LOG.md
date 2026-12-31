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
