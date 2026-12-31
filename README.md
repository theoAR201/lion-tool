# Lion Tool
An Android device servicing workstation, with **ADB and Fastboot on rooted ARM64 phones** (untested on hardware). Other protocols are UI previews. See BACKENDS.md.

## Screens
Dashboard, Device manager, ADB, Fastboot, MediaTek, Qualcomm EDL, Samsung, Unisoc, Operations, Settings.

Previews are logged in Operations. Destructive ones ask for confirmation by default.

## Stack and build
Kotlin, Jetpack Compose, Material 3. With JDK 17, Android SDK 35 and Gradle 8.9: `gradle :app:assembleDebug`.
The debug APK builds in GitHub Actions. Not yet tested on a device, and there are no automated tests or screenshots yet.

## Planned integrations (none is integrated)
- ADB/Fastboot: https://github.com/lzhiyong/android-sdk-tools
- MediaTek: https://github.com/shomykohai/penumbra
- Qualcomm: https://github.com/qualcomm/qdl
- Samsung: https://github.com/Gabriel2392/brokkr-flash
- Unisoc: https://github.com/emtee40/spreadtrum_flash

## Structure
`model` describes screens as data, `ui` renders them and holds state in `LionViewModel`, `theme` has colors and spacing.

## Contributing and license
Open an issue before large changes. GPL-3.0-or-later, see LICENSE. AndroidX libraries keep their Apache-2.0 license.
