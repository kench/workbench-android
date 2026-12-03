# AGENTS.md

Workbench: a Kotlin and Compose Android app (`tv.kenley.workbench`, min SDK 31). Design: the
"Workbench" pages in Notion (HLD and LLDs 1 to 4). Read the relevant LLD before changing code.

## Layout

- `:app` is the shell: Hilt entry point, Navigation 3 back stacks, bar or rail by window size.
- `:core:*` holds shared code. `:feature:*` modules depend only on `:core:*`, never on each other.
- `:contract:helios-control` is generated from helios-contract's OpenAPI document (version in
  its `openapi/VERSION`; update with `scripts/update-helios-contract.sh`). Don't edit or lint it;
  `:core:network` wraps it. `AdaptSmithySpecTask` (build-logic) rewrites Smithy unions and empty
  structures in the document before generation, so the client can decode them.
- A tool is a `:feature:tool-*` module that binds a `Tool` (`:core:tool`) with `@IntoSet`.
- A dashboard card is a `CardType` (`:core:card`) bound with `@IntoSet` as `CardType<*>`. The
  dashboard layout is saved by `DashboardLayout`; cards draw only their data, in `CardFrame`.
- `build-logic/` has the convention plugins (`workbench.feature`, `workbench.hilt`, ...). Shared
  build settings go there, not in module build files.

## Check your work

```sh
./gradlew ktfmtFormat                                      # format first
./gradlew ktfmtCheck detekt lintDebug testDebugUnitTest koverVerifyDebug assembleDebug
```

## Rules

- Google Kotlin style through ktfmt (`googleStyle()`). detekt and Lint warnings fail the build.
- At least 90% line coverage in every module (Kover). Exclusions are listed in
  `build-logic/.../QualityConventionPlugin.kt` with a reason.
- Conventional Commits for commits and PR titles, squash merges.
- No secrets: the repository will be public. Signing keys only come from CI secrets.
- Google Play Services is optional: call it only behind an availability check. Never add the
  Meta SDK.
