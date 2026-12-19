# MaxGram Android contributor guide

1. Check `git status -sb`, the target branch and recent commits. Keep existing edits intact. Use a separate worktree from the target branch for unrelated work.
2. Read [the guide index](agent_docs/index.md) and each guide matching the affected paths. Check the [roadmap](ROADMAP.md) and the actual implementation before assuming a feature is missing.
3. Keep changes scoped to one reviewable task. Add regression tests for changed behavior. Keep the EN and RU roadmaps aligned when changing milestones.
4. Run [verification](agent_docs/testing.md) and report the commands, results, skipped checks and remaining risks. Never include account data, session material, credentials or signing keys in fixtures, screenshots, logs or PRs.

## Integration rules

- Use a topic branch and a pull request targeting `main`. Never push directly to `main`, force-update it, delete it or bypass protection.
- Require green CI on the up-to-date branch, resolved conversations and an independent agent review of the latest head. Repeat CI and review after any new commit. See [review procedure](agent_docs/testing.md#review).
- Only the owner manually merges. Agents must never merge or enable auto-merge. Publishing a tag, APK or release is a separate decision.

## Before opening a PR

Run these commands from the repository root with the [CI prerequisites](agent_docs/testing.md#environment). On Windows substitute `./gradlew.bat` for `./gradlew`.

```sh
git diff --check origin/main...HEAD
python -B -m unittest discover -s scripts
python scripts/check_repository.py
python scripts/check_kotlin.py origin/main
cargo fmt --manifest-path rust/max-android-ffi/Cargo.toml --check
cargo clippy --locked --manifest-path rust/max-android-ffi/Cargo.toml --all-targets --all-features -- -D warnings
cargo test --locked --manifest-path rust/max-android-ffi/Cargo.toml
./gradlew --no-daemon :app:lintDebug :app:testDebugUnitTest :app:assembleDebug
```

For documentation-only changes, check relative links, paths, command names and whitespace locally. The required CI build still runs on the PR.
