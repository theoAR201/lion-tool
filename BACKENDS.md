# Backends
ADB and Fastboot run the static ARM64 binaries from lzhiyong/android-sdk-tools 37.0.0 (Apache-2.0), downloaded at build time, checksum pinned in `app/build.gradle.kts`, verified again before each run.

## Limits
- **Root is required.** Unrooted apps cannot open `/dev/bus/usb`. Upstream's rootless mode expects `termux-usb` and an inherited descriptor, which needs native code; not implemented. No Android USB permission flow.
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
