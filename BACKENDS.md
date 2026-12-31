# Backend
ADB and Fastboot use USB Host and wireless ADB via vendored adb-kt and fastboot-kt (`third_party/`, commit in each `COMMIT` file), with USB transports from Dioxamine. No root is needed and `su` is never called.

Not supported: firmware package (`fastboot update`), mDNS discovery, interactive shell, live logcat. ADB and Fastboot over USB OTG are tested on hardware. Sideload, TCP mode and the Fastboot slot, logical partition and console features were added afterward and are not yet tested. Wireless ADB has been tested and works.

The console sends one command with no data transfer, so it cannot flash. Standard Fastboot has no `shell` command. ADB shell runs one command at a time. ADB forward/reverse, bugreport and vbmeta flags are not exposed.

- Only one session runs at a time across screens; a second one is refused until the first finishes.
- The app identifies itself to targets as `lion-tool`.
- Each operation opens a fresh connection. Unplugging aborts it, and the device list updates.
- Before a USB command runs, the device's serial is checked against the one shown. Devices that report no serial, and wireless targets, cannot be checked.
- Cancel is offered for read operations and closes the connection. Writes have no overall time limit; Fastboot waits up to 120 s per USB transfer.
