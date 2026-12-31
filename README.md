# Lion Tool
An Android device servicing workstation with **ADB and Fastboot, no root needed** (ARM64 build). ADB and Fastboot over USB OTG are tested on hardware; some newer actions are not yet individually confirmed; wireless ADB works. MediaTek, Qualcomm EDL, Samsung and Unisoc screens are still UI previews.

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

## Screens
Dashboard, Device manager, ADB, Fastboot, MediaTek, Qualcomm EDL, Samsung, Unisoc, Operations, Settings.

Device manager lists every USB device with its mode (ADB, Fastboot, MediaTek BROM or Preloader, Qualcomm EDL, Samsung or Unisoc download), asks for access and opens the matching screen. For ADB and Fastboot devices, Read details adds model and version information. Nothing is sent until you ask. The Dashboard shows the connected USB device's model, mode and serial. Preview actions on the other protocol screens are logged in Operations. Destructive previews ask for confirmation by default.

## Stack and build
Kotlin 2.4.10, Jetpack Compose, Material 3. With JDK 17, Android SDK 35 and Gradle 8.9: `gradle :app:testDebugUnitTest :app:assembleDebug`. GitHub Actions runs both and uploads the debug APK as the `apk` artifact.

### Signing
CI reads the keys from repository secrets; none are stored in the repository.

- Debug: `DEBUG_KEYSTORE_BASE64`, `DEBUG_KEYSTORE_PASSWORD`, `DEBUG_KEY_PASSWORD` (alias `liontool-debug`).
- Release: `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_PASSWORD` (alias `liontool`).

Pushing a `v*` tag also builds a signed release APK (`apk-release` artifact). Without the secrets, debug builds use Android's default debug key.

## Planned integrations (not yet integrated)
- Screen mirroring for ADB, scrcpy-style, as in [Dioxamine](https://github.com/rhythmcache/dioxamine) (after ADB and Fastboot are polished)
- MediaTek: https://github.com/shomykohai/penumbra
- Qualcomm: https://github.com/qualcomm/qdl
- Samsung: https://github.com/Gabriel2392/brokkr-flash
- Unisoc: https://github.com/emtee40/spreadtrum_flash

## Credits
ADB and Fastboot exist thanks to [rhythmcache](https://github.com/rhythmcache), creator of [Dioxamine](https://github.com/rhythmcache/dioxamine), whose USB transports are used here, and of [adb-kt](https://github.com/rhythmcache/adb-kt), [fastboot-kt](https://github.com/rhythmcache/fastboot-kt) and spake2-kt. All Apache-2.0; licenses and Dioxamine's NOTICE are in `third_party/`.

## Contributing and license
Open an issue before large changes. GPL-3.0-or-later, see LICENSE. AndroidX libraries keep their Apache-2.0 license.
