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

## 2027-01-01: MediaTek backend, first slice (Connect only)
- Created: backend/MtkScatter.kt, backend/nonroot/MtkTransport.kt, backend/nonroot/MtkSession.kt, MtkScatterTest.kt, THIRD_PARTY_LICENSES.md.
- Modified: backend/Commands.kt (`mtkArgs`), backend/nonroot/UsbBackend.kt (`mtk` tool: devices/info/run, `mtkOp`), ui/LionApp.kt and ui/DeviceViewModel.kt (wired "MediaTek" into the live backend dispatch), BackendTest.kt, ModesTest.kt, README.md, BACKENDS.md, CHANGELOG.md.
- Goal: bring the MediaTek screen's existing Catalog.kt layout (already present as a UI preview) onto a real backend, matching the ADB/Fastboot abstraction (`tool` string dispatched through `UsbBackend`), non-root first since Lion Tool has no root backend to fall back to (removed earlier; see the 2027-01-01 "Signing, icon, root mode removal" entry).
- Sources evaluated: Penumbra (https://github.com/shomykohai/penumbra, feature/protocol reference) and RaffXLink-android (https://github.com/muhammadrafiasyddiq/RaffXLink-android, requested as the non-root USB reference).
- Decision: Penumbra is a Rust/AGPL-3.0 crate built on libusb for desktop use; it cannot be vendored into this Kotlin sourceSet the way adb-kt/fastboot-kt are. MediaTek support here is original Kotlin against the public BROM/Preloader/DA protocol and Penumbra's published docs, not its source. RaffXLink-android turned out to have no source in its repository (a README-only release-notes page for a closed APK, no license file) and documents a "Xiaomi Authorization" third-party server, IMEI/"META mode" write, and a vendor anti-tamper bypass; it was not used as a reference. The non-root USB technique used instead is the one Lion Tool's own ADB/Fastboot backend already uses (UsbDeviceConnection, no libusb, no JNI).
- Decision: Penumbra's "vulnerable devices" features (Kamakiri, Carbonara, Heapbait) are authentication-bypass exploits (BROM arbitrary code execution, DA signature-check and heap-overflow bypasses). Out of scope entirely, not just unimplemented; see BACKENDS.md.
- Decision: shipped Connect (handshake + hardware code, read-only) as real, working code, and left Download Agent handoff plus partition read/write/erase/firmware flash explicitly unimplemented rather than guessing at exact DA command framing, because a wrong write there bricks real hardware and no DA protocol spec was verified against hardware in this change.
- Tests: JVM unit tests only (scatter parser, mtkArgs validation, mode classification). Not run against an Android build: this environment could not reach the Android/Google Maven repositories needed to assemble the app, and has no kotlinc for even a plain-Kotlin compile check, so none of this has been compiled, only reviewed by hand against the existing adb-kt/fastboot-kt call patterns.
- Remaining: compile and run `gradle :app:testDebugUnitTest :app:assembleDebug` (not possible in this environment); hardware test of the BROM handshake and hw-code read; verify the MediaTek DA command protocol (V5 XFlash first, V6 XML after) against hardware or an authoritative spec before implementing send-DA/read/write/erase/flash; decide whether to also surface the DA upload step on the Boot tab once that protocol work lands.

## 2027-01-01: MediaTek Connect fixes and first verified build
- Commit 4829451 failed in GitHub Actions. Reproduced locally: `MtkScatterTest.emptyTextIsRejected` was not a void method, so JUnit rejected the class. The full CI log was not reachable.
- Fixed: Connect button disabled without a Download Agent (and failing with one); interface match took any 0xFF interface, including ADB, and missed CDC; `GET_HW_CODE` read 2 of 4 bytes and could truncate packets; handshake had no retry; scatter parser rejected the `general` block and read the next line as a blank `file_name`.
- Added: backend/nonroot/BromProtocol.kt, BromProtocolTest.kt, scatter tests.
- Protocol behaviour checked against mtkclient f591dcf (read for reference, no code copied).
- Verification: GitHub Actions passed `gradle :app:testDebugUnitTest :app:assembleDebug` on fc88a82. 21 of the unit tests were also run locally with kotlinc 2.4.10 (not the FastbootOps tests). Hardware testing: none.
- Remaining: hardware test of Connect; DA protocol and partition operations, still not implemented.

## 2027-01-01: Merged fix/mtk-connect into main
- Fast-forwarded main from 4829451 with the MediaTek Connect fixes; updated README.md and THIRD_PARTY_LICENSES.md.
- Workflow from now on: commit and push directly to main.
- Build: see the GitHub Actions run for this commit. Hardware testing: none.

## 2027-01-01: MediaTek full backend via Penumbra JNI
- Added `libpenumbra_da.so` (arm64-v8a) built in penumbra-android-build from Penumbra v2.0.0 plus penumbra-ffi and a C JNI bridge (compiled into the same .so, exported through Rust shims because rustc hides non-Rust cdylib symbols).
- Added Kotlin bridge/transport: PenumbraNative, PenumbraHost, PenumbraPartition, PenumbraMtkHost (bulk/control transfers and file callbacks), MtkFileSource (tree URI or file path scatter/images).
- Rewrote UsbBackend MediaTek actions to keep one Penumbra session per connection: connect [--da --pl --auth], enter-da, partitions, read, write, erase, flash, reboot 0..4, shutdown, close; info shows mode, chipset, sub-code, DA, storage, partition count.
- UI: MediaTek tabs Boot, Partitions, Firmware (folder picker via OpenDocumentTree, tree URIs passed through uncopied), Restart; MediaTek "Read partition" now requires a partition name; Connect/Enter DA mode/List partitions/Shutdown enabled without fields.
- BackendTest updated for new mtkArgs; docs (README, BACKENDS, THIRD_PARTY_LICENSES, CHANGELOG) updated.
- Hardware testing: none.

## 2027-01-01: USB permission prompt on device select and attach
- Manifest: MainActivity now has a USB_DEVICE_ATTACHED intent filter with res/xml/device_filter.xml (MediaTek download-mode PIDs, Qualcomm EDL, Samsung Download, Unisoc), so Android offers Lion Tool and grants USB access when a supported device is plugged in.
- UsbBackend.info("mtk") requests USB permission when a MediaTek device is selected/refreshed, so the system prompt appears before Connect; DeviceViewModel refreshes the device list after identify so the state changes from "permission needed" to connected.
- Folder picker takes a persistable URI permission for the picked tree so firmware flashing keeps working across activity recreation.
- No storage permission is required: picked files are copied through the content resolver and partition images go to app-specific external storage.

## 2027-01-01: Remove USB_DEVICE_ATTACHED auto-launch filter (bisect)
- User reported the MediaTek target drops and re-attaches repeatedly before any action is pressed. Reverted the manifest USB attach intent filter and device_filter.xml that made Android auto-offer/launch Lion Tool on plug-in; kept the select-time USB permission prompt (info) and post-grant device refresh.

## 2027-01-01: MediaTek Connect waits for the device (CLI-style)
- MediaTek Connect can be tapped with no device plugged in: it shows "Waiting for a MediaTek device..." (cancellable) and handshakes as soon as a BROM/Preloader/DA device attaches, up to 10 minutes. USB permission is requested when the device appears.
- Connect is cancellable and gets a 180s run timeout; other device actions unchanged.

## 2027-01-01: Settings overhaul and persistent preferences
- New util/Settings.kt: SharedPreferences-backed, Compose-observable preferences (dark theme, confirm destructive actions, USB permission auto-request, logger recording, wait-for-device timeout) initialised in MainActivity.
- Settings screen rebuilt: USB auto permission toggle, wait timeout chips (1/2/5/10/30 min), logging toggle with View/Clear logs, persisted theme and confirmation toggles, About panel.
- Wiring: Logger.add records only when recording is enabled; UsbBackend.waitFor defaults to the configured timeout; USB attach requests permission for supported devices when auto-request is on and refreshes the list on the permission broadcast; DeviceViewModel wait message shows the timeout; Connect wait timeout is configurable.
- Fixed LogsDialog build break and added Logger calls to UsbBackend (attach/detach, identify, waitFor, link, run); Logger is thread-safe with a 500-line ring buffer and proper HH:mm:ss timestamps.
- Hardware testing: none.
