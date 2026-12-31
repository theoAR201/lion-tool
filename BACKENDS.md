# Backends

## Root provider
ADB and Fastboot run the static ARM64 binaries from lzhiyong/android-sdk-tools 37.0.0 (Apache-2.0), downloaded at build time, checksum pinned in `app/build.gradle.kts`, verified again before each run.

## Root mode limits
- Uses `su`; for use without root, see the Standard provider below.
- Needs OTG and an ARM64 phone. Not tested with hardware.
- Shell runs one command at a time (no PTY). Logcat is a dump of the last 500 lines.
- Refresh is manual; no hotplug detection.
- Cancel and timeouts rely on `timeout` in the root shell; a cancelled command may run until its timeout.
- Partition read is not available through Fastboot.

## Later backends
Add a command builder in `backend/` and reuse `Executor` and `verifyBinary`.

## Standard (non-root) provider
USB Host and wireless ADB via vendored adb-kt and fastboot-kt (`third_party/`, commit in each `COMMIT` file). Default mode; never calls `su`. Root mode is unchanged. The mode is stored with a pending operation, and there is no fallback between providers.
Not supported in Standard mode: firmware package (`fastboot update`), mDNS discovery, interactive shell, live logcat. Not tested on hardware.

- Each operation opens a fresh connection. Unplugging aborts it, and the device list updates.
- Before a USB command runs, the device's serial is checked against the one shown. Devices that report no serial, and wireless targets, cannot be checked.
- Cancel is offered for read operations and closes the connection. Writes have no overall time limit; Fastboot waits up to 120 s per USB transfer.
