# Third-party licenses and attribution

Lion Tool is GPL-3.0-or-later (see LICENSE). The vendored and referenced projects below keep their own licenses;
full license texts and, where the upstream project provides one, a NOTICE file are in `third_party/<project>/`.

## Vendored (source included in this repository, under `third_party/`)
- **[adb-kt](https://github.com/rhythmcache/adb-kt)** by rhythmcache — ADB protocol client. Apache-2.0.
  Commit vendored: see `third_party/adb-kt/COMMIT`.
- **[fastboot-kt](https://github.com/rhythmcache/fastboot-kt)** by rhythmcache — Fastboot protocol client. Apache-2.0.
  Commit vendored: see `third_party/fastboot-kt/COMMIT`.
- **[Dioxamine](https://github.com/rhythmcache/dioxamine)** by rhythmcache and contributors — USB transports for
  ADB and Fastboot (`UsbPacketTransport.kt`, `UsbFastbootTransport.kt`), used unmodified. Apache-2.0.
  See `third_party/dioxamine/NOTICE` for the third-party code Dioxamine itself incorporates.
- **[spake2-kt](https://github.com/rhythmcache/spake2-kt)** by rhythmcache — pulled as a Gradle dependency
  (`com.github.rhythmcache:spake2-kt`), not vendored as source. Apache-2.0.

## Referenced, not vendored
- **[Penumbra](https://github.com/shomykohai/penumbra)** by shomykohai — the MediaTek BROM / Preloader /
  Download Agent protocol library used by Lion Tool's MediaTek backend. **AGPL-3.0-or-later.** Lion Tool
  ships a compiled JNI library (`app/src/main/jniLibs/arm64-v8a/libpenumbra_da.so`) built from Penumbra v2.0.0
  (`penumbra-da` + `penumbra-ffi`) by the CI of
  [penumbra-android-build](https://github.com/theoAR201/penumbra-android-build), which also holds the FFI
  wrapper source (`penumbra-ffi/`) and build scripts. The Kotlin host side (`PenumbraNative`,
  `PenumbraHost`, `PenumbraMtkHost`, `MtkFileSource`) adapts Android USB Host (UsbDeviceConnection) to the
  library's port callbacks. Penumbra's "vulnerable devices" features (the Kamakiri, Carbonara and Heapbait
  exploits) are compiled out and not enabled by Lion Tool. Under AGPL-3.0 §13 the corresponding source for
  the shipped library is the penumbra-android-build repository linked above; Lion Tool itself is
  GPL-3.0-or-later, which is compatible with the AGPL (GPLv3 §13).
- **[RaffXLink-android](https://github.com/muhammadrafiasyddiq/RaffXLink-android)** — evaluated as a possible
  reference for non-root MediaTek USB access and found to have no public source: the repository is release
  notes for a closed, sideloaded APK, with no LICENSE file. Its documented feature set (a third-party
  "Xiaomi Authorization" server, IMEI/"META mode" writing, and a vendor anti-tamper "anticrack" bypass) is
  outside what this project reproduces. Lion Tool's non-root MediaTek transport instead reuses the same
  Android USB Host technique (`UsbDeviceConnection` opened without root, claimed per interface) already used
  by this app's own ADB and Fastboot backends; see `backend/nonroot/MtkTransport.kt`.

- **[mtkclient](https://github.com/bkerler/mtkclient)** (commit f591dcf) was read to check BROM/Preloader USB
  behavior (interface choice, line setup, handshake, `GET_HW_CODE` reply). No code was copied or vendored.

## Proprietary files this app never bundles
MediaTek's signed Download Agent (DA) and firehose-style loader files are MediaTek's and the device vendor's
copyrighted, often cryptographically signed binaries. Lion Tool does not bundle, fetch, or generate one: the
MediaTek screen's Boot tab takes a DA file the user supplies at runtime (for example one they extracted from
their own device's official flash-tool package), the same way the Firmware tab takes a user-supplied scatter
file and images. See BACKENDS.md for what the app does and does not do with a supplied DA today.

## Icon and other assets
See CHANGELOG.md and DEVELOPMENT_LOG.md for when assets were added; no third-party icon packs are used.
