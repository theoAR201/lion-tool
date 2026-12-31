# Backend
ADB and Fastboot use USB Host and wireless ADB via vendored adb-kt and fastboot-kt (`third_party/`, commit in each `COMMIT` file), with USB transports from Dioxamine. No root is needed and `su` is never called.

Not supported: firmware package (`fastboot update`), mDNS discovery, interactive shell, live logcat. ADB and Fastboot over USB OTG are tested on hardware. Sideload, TCP mode and the Fastboot slot, logical partition and console features were added afterward and are not yet tested. Wireless ADB has been tested and works.

The console sends one command with no data transfer, so it cannot flash. Standard Fastboot has no `shell` command. ADB shell runs one command at a time. ADB forward/reverse, bugreport and vbmeta flags are not exposed.

- Only one session runs at a time across screens; a second one is refused until the first finishes.
- The app identifies itself to targets as `lion-tool`.
- Each operation opens a fresh connection. Unplugging aborts it, and the device list updates.
- Before a USB command runs, the device's serial is checked against the one shown. Devices that report no serial, and wireless targets, cannot be checked.
- Cancel is offered for read operations and closes the connection. Writes have no overall time limit; Fastboot waits up to 120 s per USB transfer.

## MediaTek
No root: the same non-root Android USB Host technique as ADB and Fastboot (`UsbDeviceConnection.bulkTransfer` on an interface claimed with `claimInterface`), against the bulk endpoint pair of BROM/Preloader: the CDC data interface (class 0x0A), with a vendor interface (0xFF) as fallback. Only MediaTek (0x0E8D) download-mode product IDs are matched. No libusb, no JNI, no native code. Original Kotlin, written against MediaTek's publicly documented BROM/Preloader/DA protocol and Penumbra's published protocol documentation, not against Penumbra's (Rust, AGPL-3.0) source — see THIRD_PARTY_LICENSES.md.

**Implemented:**
- `Connect` (Boot tab): the public four-byte BROM/Preloader sync handshake, then `GET_HW_CODE` (0xFD). Read-only; reports the mode and hardware code, or a clear failure if nothing answers. This also runs if a Download Agent file is supplied, but see below.

**Not implemented, on purpose, for now:**
- Sending a Download Agent to the device and the DA command session after it (`MtkOp` in `UsbBackend.kt` returns a clear "not implemented yet" for this). A wrong `SEND_DA`/`JUMP_DA` address, or a wrong DA command frame, can hang or brick a device, so this is not being shipped as a guess; it needs the exact command framing verified against a real device or an authoritative written spec, not inferred.
- `Read partition`, `Write partition`, `Erase partition`, `Flash firmware`: accepted by `mtkArgs()` and fully input-validated (bad partition names and missing files are still rejected before anything is attempted), but the backend returns "not implemented yet" for all four. They depend on the DA session above.
- Distinguishing BROM from Preloader mode: both answer the sync handshake and `GET_HW_CODE` identically from this transport's point of view; `Connect` reports "BROM or Preloader" rather than guessing which.
- Any BROM or Download Agent authentication bypass: what Penumbra documents as the Kamakiri, Carbonara and Heapbait exploits (arbitrary code execution via a BROM USB-stack bug, memory corruption to skip a DA2 signature check, and a DA2 heap overflow, respectively). These are vulnerability exploits, not protocol implementation, and this project does not implement, adapt or explain them. In practice this means: on a device with Secure Boot/DAA enabled and no prior authorization, Connect still works (it only reads the hardware code), but there is no supported path to an unauthorized Download Agent handoff.

**Proprietary files:** MediaTek's signed DA and any vendor firehose-style loader are not bundled and never will be; the Boot tab's "Download Agent" field is a runtime file picker for one the user already has, the same pattern as the Firmware tab's scatter file and images.

**Scatter files:** `backend/MtkScatter.kt` parses the classic MediaTek text scatter format (partition name, file, start addresses, size, `is_download`) as plain data; nothing in a scatter file is ever executed. Unit tested; not yet exercised against a flash because `Flash firmware` itself is not implemented yet (above).

The app builds and the unit tests pass in GitHub Actions. None of this has been run against real MediaTek hardware yet; `Connect` in particular needs that confirmation before it should be trusted the way the tested ADB/Fastboot paths are.
