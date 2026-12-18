[English](guide.md) · [Русский](guide.ru.md) · [MaxGram](../../ROADMAP.md)

# Releases, compatibility and upgrades

## Numbers and branches

Before 1.0.0 each 0.x.y is a testable step toward the next minor. For example, 0.9.1–0.9.5 lead to 0.10.0. After 1.0.0 patches address defects, compatibility and performance. Ship features in minors. Use a GitHub milestone per minor and an issue per increment. Record user outcome, SDK/FFI/Android owner, blockers, MAX version, reproduction, tests and APK link.

- feature/* and fix/* → main → release/0.x → 0.x.0-rc.N → v0.x.0. After freeze accept only P0/P1, compatibility, migrations, build and necessary documentation. Port fixes to main.
- Planned channels are local dev, nightly from main, preview increments, rc candidates and stable minors and fixes. Current CI produces a debug artifact. Additional channels need setup.
- Allocate 65% to features, 20% to regression and performance and 15% to compatibility. Use 35%, 40% and 25% for beta and 1.0.0. Spend spare capacity on tests, upgrades and fixes.

## MAX Watch and urgent changes

[MAX Watch](https://github.com/MaxRust-Labs/.github/issues/3) is planned. Run checks manually until automated. Initial local MAX references are 26.44.0, 26.44.1 and 26.45.0. Servers can change without an APK.

1. Check public Mobile and Web versions and run offline SDK and FFI tests daily. Manually check core behavior with an account weekly, before releases and after incidents.
2. Record APK origin, version and checksum. Compare with the previous build using max-apk-diff and max-feature-discovery. Verify call sites and models, filtering obfuscation churn.
3. Add a minimal anonymized fixture and failing test in the affected layer. Check old and new formats. Group by auth, sync, messages, attachments, chats, contacts, calls and unknown. Keep CI synthetic or anonymized.
4. P0 stops affected releases for login, delivery or integrity failures. P1 fixes required formats and existing flows this cycle, urgently for widespread incidents. P2 preserves ID, author, time, text, reactions and known attachments, shows a fallback card and continues receiving. Schedule full support for the next relevant minor. P3 moves major services to 1.x.

### Hotfix

1. Identify affected versions, add a regression test and reserve the next free PATCH independently per project. Branch hotfix/0.x.y from the last stable tag of the affected line.
2. Ship a minimal SDK patch first if needed, then update Android. Test upgrades, migrations and the original failure. Exclude unfinished main features.
3. For an Android fix increase versionCode, test an in-place upgrade and port to the release branch and main. Shift steps only in the affected project. Record the actual APK and SDK pair.
4. If 0.5.3 is free after 0.5.2, reserve it for the fix. Move video, files and gallery to 0.5.4–0.5.6. If taken, use the next free number. Never replace published tags or APKs.

## SDK and Android matrix

MaxGram releases independently. Keep the SDK tag and Cargo.lock unchanged for UI, navigation and local state changes. If Rust already supports the operation, extend the bridge in max-android and rebuild Kotlin bindings and .so from one revision. A new MaxRust tag is needed only for a confirmed SDK gap or defect with no suitable existing tag.

**Example release.** Android 0.3.1 can ship a new theme on SDK v0.3.0 if all required scenarios pass. Increment versionCode, build with --locked and test the screen, login, history and an in-place upgrade preserving the session. If a different tag is needed, check existing releases for a compatible one first.

Versions are independent. Record Android version, versionCode, SDK tag and SHA, ABI, schema version, tested MAX and limitations for every release. Future rows define requirements.

| Android | MaxRust and release conditions |
|---|---|
| 0.1.0–0.1.7 | Current v0.1.2, followed by integration tests |
| 0.2.0 | MaxRust v0.2.0 · versionCode 3 |
| 0.2.1 | MaxRust v0.2.1 · versionCode 4 · done |
| 0.3.0 | MaxRust v0.3.0 · versionCode 9 · done (block on loss, incomplete paging or storage failures) |
| 0.4.0–0.5.0 | Chats, formatting, reactions and lookup by ID via FFI |
| 0.6.0–0.7.0 | Bounded memory for files, audio and video |
| 0.8.0–0.9.0 | Search, profiles, groups and rights |
| 0.10.0–0.11.0 | Require background connection, sessions and history. Push proceeds independently |
| 0.12.0 | Media transport blocks live calls only |
| 0.13.0–1.0.0 | Freeze compatible line and accept verified fixes |

Opt into local dev overrides explicitly. Allow exact SHA in `integration/max-rust-<version>` and preview. RC and stable require a published tag, one revision for all crates, Cargo.lock and --locked. Exclude local paths and floating main. When changing SDK versions, update its lock entry, rebuild .so and bindings and verify Rust, JVM, migrations, session and device behavior before merge. For minors also review API, models, events and schemas.

## Upgrades and experiments

Keep dev.maxgram.app, compatible signing and increasing versionCode from the first distributed build. dev.maxgram.app.debug installs separately. Verify early prototype migration separately.

- Version SDK SQLite, apply sequential transactional migrations and test interrupted recovery. Preserve session, history, edits, retained deletes, queue and cid. Offer recovery on failure without automatic reset. Test downgrade compatibility separately.
- Migrate DataStore keys, account-scoped chat drafts and compatible scroll position. Rebuild media cache separately. Test offline, expired session, large DB, experiments and pending send.
- From 0.3.0 test the previous minor, from 0.4.0 the previous two, first supported build and schema boundaries. For beta and 1.0.0 cover all supported public 0.x lines and latest applicable RC. In 1.x test stable builds and supported schemas.
- From 0.3.1 require SDK support, account availability and settings. Use local and build flags. Default experimental calls, video, push, new types, advanced ghost mode, upload, multi-account and developer tools off. Adapt animation and effects to device capability. After isolated tests and opt-in preview verify compatibility and speed, enable by default and retire temporary flags. Preserve core delivery and fallback.

## Acceptance

Each step delivers Android 10+ arm64-v8a APK, SDK revision, Rust/UniFFI and JVM tests, fixtures, in-channel upgrade, device scenario, notes and limits. Local builds are acceptable for 0.1.1–0.1.3. Each minor adds R8 release, physical device, current MAX and Macrobenchmark with Baseline Profiles.

Baseline in 0.2.x on a fixed mid-range device with a populated DB. Measure release builds. Values below are targets.

| Metric | 0.3.0 | 0.5.0 | 1.0.0 |
|---|---|---|---|
| Cold launch to list p95, ms | 3000 | 2500 | 2000 |
| Cached chat open p95, ms | 600 | 400 | 300 |
| FFI event to screen p95, ms | 300 | 200 | 150 |
| Missed frame deadlines | <10% | <7% | <5% |

For 1.0.0 close P0/P1 and require zero ANRs, loss and duplicates in required tests. Replay 10,000 events, overflow, timestamp ties, early acknowledgement, edit and delete during loading, reaction after 500 rows, unknown attachment, disconnect, restart, logout and account switch. Verify media, search, groups, background, settings, migrations, signing, SHA-256 and limits.

## After 1.0.0 — provisional

| Version | Capability | Preparation in 0.x |
|---|---|---|
| 1.0.1+ | Compatibility and fixes | SDK maintenance branches |
| 1.1.0 | New MAX formats and media | 0.2–0.4 · extensible content models |
| 1.2.0 | Multiple accounts | 0.2 and 0.9 · scoped stores, sessions and notifications |
| 1.3.0 | Stories | 0.5 · media components and events |
| 1.4.0 | Group administration | 0.8 · rights and actions |
| 1.5.0 | Bots and mini apps | 0.6 · isolated actions and callbacks |
| 1.6.0 | Group calls | 0.11 · participants and media sessions |
| 1.7.0 | Tablets | 0.3–0.4 · independent list and chat |

If personal calls are deferred, prioritize them in the first suitable 1.x minor after SDK readiness.
