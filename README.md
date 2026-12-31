# Lion Tool
An Android device servicing workstation with **ADB, Fastboot and a MediaTek BROM/Preloader backend, no root needed** (ARM64 build). ADB and Fastboot over USB OTG are tested on hardware; some newer actions are not yet individually confirmed; wireless ADB works. The MediaTek backend can detect a connected BROM or Preloader; its partition and firmware actions are not implemented yet (see below). Qualcomm EDL, Samsung and Unisoc screens are still UI previews.

## ADB and Fastboot
- No root: USB OTG through Android's USB permission, and wireless ADB by pairing code and IP:port.
- ADB: device info, shell command, install, list and uninstall apps, push and pull files, logcat dump, reboot.
- ADB, new: OTA sideload, TCP port 5555, reboot to fastbootd or sideload.
- Fastboot: device info, flash and erase partitions, boot an image once, reboot, lock and unlock the bootloader.
- Fastboot, new: command console (`getvar`, `oem`, `flashing`), read all variables, set active slot, continue boot, logical partitions.

### Using it
- **USB:** plug the target in over OTG, open ADB or Fastboot, tap Refresh. A single device is selected automatically; with several, tap one.
- **Wi-Fi (ADB):** tap Connect over Wi-Fi. For a new device, choose Pair new device and use the pairing address and code. Then connect with the port from the main Wireless debugging screen.
- Once connected, the picker collapses to one card. Tap Change to switch devices. For a USB ADB device, the card can also enable TCP port 5555.

See BACKENDS.md for limits.

## MediaTek
No root: the same Android USB Host API (`UsbDeviceConnection`, no libusb, no JNI) already used for ADB and Fastboot, claiming the CDC data interface of a BROM or Preloader device (vendor interface as fallback). Only MediaTek (0x0E8D) download-mode IDs are matched.

- **Connect** (Boot tab): performs the public BROM/Preloader handshake and reads the hardware code (e.g. `0x0717`). Read-only, non-destructive, and builds and passes unit tests; not yet confirmed on hardware.
- **Download Agent** (Boot tab): a file picker for a DA you already have. Lion Tool never bundles one; MediaTek's signed DA is the chipset vendor's copyrighted file. See BACKENDS.md and THIRD_PARTY_LICENSES.md.
- **Read/Write/Erase partition, Flash firmware:** accepted and validated (partition names, required files) but **not implemented yet**. These need the MediaTek Download Agent command protocol verified against real hardware before they're safe to ship; see BACKENDS.md.
- Not included, by design: any BROM or Download Agent authentication bypass (what Penumbra calls Kamakiri, Carbonara and Heapbait). Those are memory-corruption and signature-forgery exploits; this project does not implement or adapt exploit code. On a device with Secure Boot/DAA enabled, Connect still reads the hardware code, but there is no path past an unauthorized DA handoff.

See THIRD_PARTY_LICENSES.md for how this backend relates to [Penumbra](https://github.com/shomykohai/penumbra) (feature/protocol reference, AGPL-3.0, not vendored) and why [RaffXLink-android](https://github.com/muhammadrafiasyddiq/RaffXLink-android) was evaluated and not used as a source reference.

## Screens
Dashboard, Device manager, ADB, Fastboot, MediaTek, Qualcomm EDL, Samsung, Unisoc, Operations, Settings.

Device manager lists every USB device with its mode (ADB, Fastboot, MediaTek BROM or Preloader, Qualcomm EDL, Samsung or Unisoc download), asks for access and opens the matching screen. For ADB and Fastboot devices, Read details adds model and version information. Nothing is sent until you ask. The Dashboard shows the connected USB device's model, mode and serial. Preview actions on screens without a live backend are logged in Operations. Destructive previews ask for confirmation by default.

## Stack and build
Kotlin 2.4.10, Jetpack Compose, Material 3. With JDK 17, Android SDK 35 and Gradle 8.9: `gradle :app:testDebugUnitTest :app:assembleDebug`. GitHub Actions runs both and uploads the debug APK as the `apk` artifact.

### Signing
CI reads the keys from repository secrets; none are stored in the repository.

- Debug: `DEBUG_KEYSTORE_BASE64`, `DEBUG_KEYSTORE_PASSWORD`, `DEBUG_KEY_PASSWORD` (alias `liontool-debug`).
- Release: `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_PASSWORD` (alias `liontool`).

Pushing a `v*` tag also builds a signed release APK (`apk-release` artifact). Without the secrets, debug builds use Android's default debug key.

## Planned integrations (not yet integrated)
- Screen mirroring for ADB, scrcpy-style, as in [Dioxamine](https://github.com/rhythmcache/dioxamine) (after ADB and Fastboot are polished)
- MediaTek Download Agent command protocol (partition read/write/erase, scatter-driven firmware flashing) — see BACKENDS.md
- Qualcomm: https://github.com/qualcomm/qdl
- Samsung: https://github.com/Gabriel2392/brokkr-flash
- Unisoc: https://github.com/emtee40/spreadtrum_flash

## Credits
ADB and Fastboot exist thanks to [rhythmcache](https://github.com/rhythmcache), creator of [Dioxamine](https://github.com/rhythmcache/dioxamine), whose USB transports are used here, and of [adb-kt](https://github.com/rhythmcache/adb-kt), [fastboot-kt](https://github.com/rhythmcache/fastboot-kt) and spake2-kt. All Apache-2.0; licenses and Dioxamine's NOTICE are in `third_party/`.

The MediaTek backend's BROM/Preloader handshake and feature set are written against [Penumbra](https://github.com/shomykohai/penumbra) by shomykohai (AGPL-3.0-or-later) as the protocol and feature reference, and against MediaTek's own publicly documented BROM/DA protocol; no Penumbra source is vendored. See THIRD_PARTY_LICENSES.md for the full explanation, including why RaffXLink-android was evaluated and not used.

## Contributing and license
Open an issue before large changes. GPL-3.0-or-later, see LICENSE. AndroidX libraries keep their Apache-2.0 license. Third-party licenses and attribution: THIRD_PARTY_LICENSES.md.
