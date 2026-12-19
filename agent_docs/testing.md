# Testing and review

## Environment

Match [Android CI](../.github/workflows/android-ci.yml). Use JDK 17, Android SDK 36, Build Tools 36.0.0, NDK 30.0.16248370 and ANDROID_HOME. Install Rust 1.95.0 with the aarch64-linux-android target and cargo-ndk 4.1.2. Select that toolchain with RUSTUP_TOOLCHAIN. See [Windows path guidance](../README.ru.md).

Run the [root commands](../AGENTS.md#before-opening-a-pr) from a clean checkout. First builds need access to dependencies. FFI session tests run without a MAX account. JVM tests cover application logic. CI verifies the SDK source, APK signature and presence of `lib/arm64-v8a/libmax_android_ffi.so`. Check the workflow for the exact commands.

## Required CI jobs

Fetch the current base with `git fetch origin main`. Use Python 3.11+, JDK 17 on PATH and the rustfmt and clippy components of the pinned Rust toolchain. Stage new files before running the repository check. Review the staged diff separately with `git diff --cached --check`.

| Job | Failure conditions |
| --- | --- |
| Docs, boundaries and secrets | Missing guides, broken local Markdown links, prohibited tracked files, forbidden Kotlin imports, failed policy tests, whitespace errors or Gitleaks findings |
| Detekt and Kotlin formatting | New Detekt or ktlint formatting findings in app sources and Gradle Kotlin scripts, failed tool verification or execution |
| Rustfmt and Clippy | Formatting drift or any Clippy warning across host targets and features |
| JVM tests and arm64 debug APK | SDK or NDK mismatch, FFI or JVM test failure, Android Lint errors, failed assembly, missing native library or invalid APK signature |

Run Gitleaks 8.30.1 in a clean checkout with `gitleaks dir . --redact` and `gitleaks git . --redact --log-opts="origin/main..HEAD"`. Scan both the final tree and intermediate commits. Never paste unredacted findings into a PR.

[The Kotlin check](../scripts/check_kotlin.py) verifies the downloaded Detekt CLI and formatting plugin by SHA-256. It analyzes the Git base and working tree with the same rules. Findings match by path, rule, diagnostic, source line text and occurrence count. Moving an unchanged line within its file is allowed. Editing a flagged line can require fixing it. Fix new findings without refreshing a blanket baseline.

[Repository checks](../scripts/check_repository.py) restrict direct bridge imports to core/rust and prohibit UI, feature and Compose imports in core. Three specific existing chat dependencies are listed by file and symbol. Remove their exceptions when migrating them. The check covers import declarations, not arbitrary fully qualified references.

After assembly run `python scripts/check_apk.py app/build/outputs/apk/debug/app-debug.apk` to validate ZIP integrity, required entries, private filenames, ABI and the ELF header of the native bridge. CI separately verifies the APK signature with apksigner.

## Device checks

On an authorized arm64 test device with a compatible debug signature, replace SERIAL with its adb identifier. This installs the APK over the existing app. Use a dedicated test profile without a live session.

```sh
python scripts/smoke_apk.py --serial SERIAL app/build/outputs/apk/debug/app-debug.apk
```

Read [the smoke script](../scripts/smoke_apk.py) before running it. Stop on a signature mismatch. Do not clear data to force installation. Record physical-device checks separately from JVM results.

## Review

1. Fetch the current base and PR head. Compare `git diff origin/main...HEAD` in the PR checkout. Verify `git rev-parse HEAD` against GitHub.
2. A separate reviewing agent checks the complete diff, regressions, missing tests and data exposure. Record the full head SHA, findings with locations, verification evidence and any remaining risk. State explicitly if there are no blocking findings.
3. Resolve findings, rerun CI and repeat review on every new head. The owner checks that the review SHA matches the current PR head when no trusted review status is configured. A green build alone cannot establish that review occurred.
4. Only the owner may manually merge once the branch is current, CI succeeds and discussions are resolved.
