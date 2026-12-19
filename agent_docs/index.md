# Find the right guide

Start with [AGENTS.md](../AGENTS.md). Read all applicable rows. Android paths below are relative to [the application package](../app/src/main/java/dev/maxgram/app/).

| Change | Guide |
| --- | --- |
| MainActivity, feature state, core/rust, core/service, module boundaries | [Architecture](architecture.md) |
| feature screens, ui/components, ui/navigation, ui/theme | [UI](ui.md) |
| rust/max-android-ffi, generated interfaces, SDK pin, core/rust | [Protocol and FFI](protocol.md) |
| core/prefs, core/stealth, sessions, account state, migrations | [Storage](storage.md) |
| Attachments, avatars, file viewing, EXIF, cache and permissions | [Media](media.md) |
| All PRs, tests, scripts, Gradle and CI | [Testing and review](testing.md) |
| Versions, changelog, distribution, rollback and roadmap milestones | [Release](release.md) |

For a new synchronized preference, trace the SDK read and write through the bridge, repository, persisted account state and UI. Read the protocol, storage, architecture, UI and testing guides together.
