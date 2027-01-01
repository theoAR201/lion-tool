# Lion Tool
An Android device servicing workstation with **ADB, Fastboot and a MediaTek BROM/Preloader backend, no root needed** (ARM64 build). ADB and Fastboot over USB OTG are tested on hardware; some newer actions are not yet individually confirmed; wireless ADB works. The MediaTek backend talks BROM/Preloader/Download Agent through a JNI build of Penumbra and covers connect, partitions, scatter flashing and reboot/shutdown, but has not been run on hardware yet (see below). Qualcomm EDL, Samsung and Unisoc screens are still UI previews.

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
No root. Ships `libpenumbra_da.so`, a JNI build of [Penumbra](https://github.com/shomykohai/penumbra) v2.0.0 driven through Android USB Host (`UsbDeviceConnection`) on the CDC data / bulk interface of MediaTek download-mode devices (vendor `0x0E8D`). Only arm64-v8a is built.

- **USB access:** selecting a MediaTek device on its screen asks Android for USB permission. No storage permission is needed (pickers use SAF, images save under the app folder).
- **Connect** (Boot tab): can be started with nothing plugged in — tap it first, then plug the device in over OTG; it waits (up to 10 min, cancellable) and handshakes as soon as a MediaTek download-mode device appears, like the CLI tools. Reports mode, hardware code and sub-code. Give it a Download Agent file to upload the DA and enter DA mode immediately; Preloader and Auth file are optional.
- **Download Agent** (Boot tab): a file picker for a DA you already have. Lion Tool never bundles one; MediaTek's signed DA is the chipset vendor's copyrighted file. See BACKENDS.md and THIRD_PARTY_LICENSES.md.
- **Partitions tab:** List partitions, Read partition (saved to app storage `files/mtk/`), Write partition from an image file, Erase partition.
- **Firmware tab:** pick a folder with the scatter file and images (tree URI, no copying); Penumbra parses the scatter and the DA streams each image. Readback data goes to `files/mtk/readback`.
- **Restart tab:** reboot to system, fastboot, Meta mode, test mode, home screen, or shut down.
- Not included, by design: BROM or Download Agent authentication bypasses (what Penumbra calls Kamakiri, Carbonara and Heapbait) are disabled in the library build. On a device with Secure Boot/DAA enabled, Connect still reads the hardware code, but there is no path past an unauthorized DA handoff.
- Not yet verified on real MediaTek hardware; see BACKENDS.md for limits.

Penumbra is AGPL-3.0-or-later; its JNI library and build are in [penumbra-android-build](https://github.com/theoAR201/penumbra-android-build). See THIRD_PARTY_LICENSES.md for the full attribution, including why [RaffXLink-android](https://github.com/muhammadrafiasyddiq/RaffXLink-android) was evaluated and not used.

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
- MediaTek hardware testing of DA-connected actions (partition read/write/erase, scatter flashing, reboot/shutdown) — see BACKENDS.md
- Qualcomm: https://github.com/qualcomm/qdl
- Samsung: https://github.com/Gabriel2392/brokkr-flash
- Unisoc: https://github.com/emtee40/spreadtrum_flash

## Credits
ADB and Fastboot exist thanks to [rhythmcache](https://github.com/rhythmcache), creator of [Dioxamine](https://github.com/rhythmcache/dioxamine), whose USB transports are used here, and of [adb-kt](https://github.com/rhythmcache/adb-kt), [fastboot-kt](https://github.com/rhythmcache/fastboot-kt) and spake2-kt. All Apache-2.0; licenses and Dioxamine's NOTICE are in `third_party/`.

The MediaTek backend uses [Penumbra](https://github.com/shomykohai/penumbra) by shomykohai (AGPL-3.0-or-later) as its protocol library, shipped as a prebuilt JNI library built in [penumbra-android-build](https://github.com/theoAR201/penumbra-android-build). See THIRD_PARTY_LICENSES.md for the full explanation, including why RaffXLink-android was evaluated and not used.

## Contributing and license
Open an issue before large changes. GPL-3.0-or-later, see LICENSE. AndroidX libraries keep their Apache-2.0 license. Third-party licenses and attribution: THIRD_PARTY_LICENSES.md.
