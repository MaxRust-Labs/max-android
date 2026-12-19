# Release checklist

1. Compare [app versionName and versionCode](../app/build.gradle.kts) with the last shipped build. Increment the code for an upgrade. Verify the [SDK pin](protocol.md) independently of the app version.
2. Check [English](../ROADMAP.md) and [Russian](../ROADMAP.ru.md) roadmaps, both milestone pages under [docs/roadmap](../docs/roadmap/), both READMEs, banners and [changelog](../CHANGELOG.md). Preserve historical entries.
3. Run [CI and device checks](testing.md), then `./gradlew :app:assembleRelease` with the approved release environment. Verify the intended signing identity, ABI, artifact checksum, source commit and SDK revision. Keep keys outside the repository. A debug APK does not qualify as a release.
4. On a dedicated test device upgrade from the previous compatible build. Check login, session restore, chat list, history, offline recovery, background reconnect, drafts and logout after restart.
5. Record rollback steps before publication. If the upgrade fails, halt rollout, retain diagnostics without personal data and prepare a compatible fix with a higher version code. Check migration compatibility before restoring earlier code. Avoid destructive downgrades.

The owner merges through [the PR process](testing.md#review). Tagging and publication require separate authorization.
