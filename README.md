# Lion Tool
An Android device servicing workstation with **ADB and Fastboot, no root needed** (ARM64 build, not yet tested on hardware). MediaTek, Qualcomm EDL, Samsung and Unisoc screens are still UI previews.

## ADB and Fastboot
- USB OTG through Android's USB permission, and wireless ADB by pairing code and IP:port.

To use: connect the target, open ADB or Fastboot, tap Refresh, select the device. For wireless ADB, pair with the pairing port and code, then connect with the connection port. See BACKENDS.md for limits.

## Screens
Dashboard, Device manager, ADB, Fastboot, MediaTek, Qualcomm EDL, Samsung, Unisoc, Operations, Settings.

Preview actions on the other protocol screens are logged in Operations. Destructive previews ask for confirmation by default.

## Stack and build
Kotlin 2.4.10, Jetpack Compose, Material 3. With JDK 17, Android SDK 35 and Gradle 8.9: `gradle :app:testDebugUnitTest :app:assembleDebug`. GitHub Actions runs both.

## Planned integrations (not yet integrated)
- MediaTek: https://github.com/shomykohai/penumbra
- Qualcomm: https://github.com/qualcomm/qdl
- Samsung: https://github.com/Gabriel2392/brokkr-flash
- Unisoc: https://github.com/emtee40/spreadtrum_flash

## Credits
ADB and Fastboot exist thanks to [rhythmcache](https://github.com/rhythmcache), creator of [Dioxamine](https://github.com/rhythmcache/dioxamine), whose USB transports are used here, and of [adb-kt](https://github.com/rhythmcache/adb-kt), [fastboot-kt](https://github.com/rhythmcache/fastboot-kt) and spake2-kt. All Apache-2.0; licenses and Dioxamine's NOTICE are in `third_party/`.

## Contributing and license
Open an issue before large changes. GPL-3.0-or-later, see LICENSE. AndroidX libraries keep their Apache-2.0 license.
