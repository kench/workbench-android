# AGENTS.md

Workbench: a Kotlin and Compose Android app (`tv.kenley.workbench`, min SDK 31). Design: the
"Workbench" pages in Notion (HLD and LLDs 1 to 4). Read the relevant LLD before changing code.

## Check your work

```sh
./gradlew ktfmtFormat                                      # format first
./gradlew ktfmtCheck detekt lintDebug testDebugUnitTest koverVerifyDebug assembleDebug
```

## Rules

- Google Kotlin style through ktfmt (`googleStyle()`). detekt and Lint warnings fail the build.
- At least 90% line coverage (Kover). Exclusions are listed in `app/build.gradle.kts` with a reason.
- Conventional Commits for commits and PR titles, squash merges.
- No secrets: the repository will be public. Signing keys only come from CI secrets.
- Google Play Services is optional: call it only behind an availability check. Never add the
  Meta SDK.
