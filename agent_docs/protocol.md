# MaxRust and UniFFI

Inspect [Cargo.toml](../rust/max-android-ffi/Cargo.toml) and [Cargo.lock](../rust/max-android-ffi/Cargo.lock) together. Use the pinned SDK as the API reference. A neighboring checkout may track another revision.

1. Establish whether MAX supports reading, mutating and observing the state. Record evidence and any unverified capability separately. If the SDK lacks a supported operation, track the SDK work and its Android dependency. Never report a local write as server synchronization.
2. Map the operation in [bridge.rs](../rust/max-android-ffi/src/bridge.rs) and [dto.rs](../rust/max-android-ffi/src/dto.rs). Preserve optional fields, ID widths, timestamps, failure states and cancellation across the boundary.
3. Let [Gradle](../app/build.gradle.kts) regenerate Kotlin bindings and package the native library. Never hand-edit generated files. Update repository callers and tests in the same PR.
4. For SDK upgrades pin the same published tag or full upstream commit across all SDK dependencies and update the exact CI version and revision check, refresh the lockfile and inspect its diff. Verify the five MaxRust packages share one Git source and revision using the [CI metadata check](../.github/workflows/android-ci.yml). Run [both test suites](testing.md).

Use synthetic fixtures and the [offline session tests](../rust/max-android-ffi/tests/offline_session.rs). Cover unsupported values and failures without recording live traffic or credentials.
