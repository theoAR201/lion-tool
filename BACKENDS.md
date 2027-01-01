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
No root. Lion Tool ships `libpenumbra_da.so` (arm64-v8a), a JNI build of [Penumbra](https://github.com/shomykohai/penumbra) v2.0.0 (`penumbra-da`), built by CI in [penumbra-android-build](https://github.com/theoAR201/penumbra-android-build) from `penumbra-ffi/` (the library's own source is there too). The Kotlin side (`PenumbraHost` / `PenumbraMtkHost`) supplies the Android USB Host transport: bulk and control transfers through `UsbDeviceConnection` on the CDC data interface (class 0x0A, vendor interface 0xFF as fallback) of MediaTek download-mode devices (vendor `0x0E8D`).

**Implemented:**
- `Connect` (Boot tab): opens the USB link, runs Penumbra's BROM/Preloader handshake and reports the mode, hardware code and sub-code. If a Download Agent file is chosen it is uploaded and DA mode entered right away; Preloader and Auth file are optional (`--pl`, `--auth`). Without a DA the connection stays in BROM/Preloader mode and `Enter DA mode` can be used later.
- One session stays open between actions on the same USB link (the DA is resident, like SP Flash Tool / mtkclient). `Close` or unplugging ends it.
- `List partitions`, `Read partition` (image saved to app storage `files/mtk/<name>.img`), `Write partition` (from a picked image file), `Erase partition`.
- `Flash firmware`: pick a folder containing the scatter file and images; the scatter is parsed by Penumbra and every listed image is streamed to the device through the DA. The folder is read via Android's document provider (tree URI), so no copying and it works from SD cards. DA readback data is saved under `files/mtk/readback`.
- `Restart` tab: `Reboot to system`, `fastboot`, `Meta mode`, `test mode`, `home screen`, and `Shutdown`. The session closes locally afterwards.

**Not supported:**
- Authentication exploits (Kamakiri, Carbonara, Heapbait) are disabled in the Penumbra build. On a device with Secure Boot / DAA enabled and no authorized DA, Connect still reports the hardware code, but there is no path to an unauthorized DA handoff.
- USB detection currently matches MediaTek vendor `0x0E8D` only; Sony/LG/OPPO preloader vendors are not classified in the device list even though the protocol library knows their PIDs.
- Reading a partition from the device works without root only while the DA is attached; files are written to app-specific storage, not Downloads.

**Proprietary files:** MediaTek's signed DA and any vendor loader are not bundled; the Boot tab's fields are runtime pickers for files the user already has.

The app builds and the unit tests pass in GitHub Actions. None of this has been run against real MediaTek hardware yet; treat flashing and erase as untested until verified on hardware.
