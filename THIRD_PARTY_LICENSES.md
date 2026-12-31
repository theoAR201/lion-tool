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
- **[Penumbra](https://github.com/shomykohai/penumbra)** by shomykohai — the feature and protocol reference for
  Lion Tool's MediaTek backend (`backend/MtkScatter.kt`, `backend/nonroot/MtkTransport.kt`,
  `backend/nonroot/MtkSession.kt`, and the MediaTek cases in `backend/Commands.kt`). **AGPL-3.0-or-later.**
  No Penumbra source is copied into this repository: Penumbra is a Rust crate (`libusb`/native, built for
  desktop), while Lion Tool is a pure-Kotlin Android app with its own non-root USB transport, the same way
  Lion Tool's ADB and Fastboot backends reimplement those protocols in Kotlin rather than wrapping Google's
  C/C++ tools. Lion Tool's MediaTek code was written from scratch against MediaTek's publicly documented
  BROM/Preloader/Download-Agent protocol (the same protocol Penumbra, mtkclient and SP Flash Tool all speak),
  and against Penumbra's own published documentation describing that protocol
  ([penumbra.itssho.my](https://penumbra.itssho.my)), not against Penumbra's source. It deliberately excludes
  Penumbra's "vulnerable devices" features (the Kamakiri, Carbonara and Heapbait exploits): these bypass BROM
  or Download Agent authentication through memory corruption and signature forgery, and Lion Tool does not
  include any authentication-bypass or exploit code.
  Because GPL-3.0-or-later code may be combined with AGPL-3.0 code (GPLv3 §13; the AGPL's own §13 permits the
  same), citing Penumbra here would still be compatible if any of its code were ever vendored directly; as of
  this release none is, so the AGPL's network-source-disclosure clause does not reach Lion Tool.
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
