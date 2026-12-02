# Workbench

A personal Android app for tools and a dashboard, built as one APK that adapts to the Ayn Thor,
Motorola razr 2024, HiBy Digital M500 and Meta Quest 2. Kotlin and Jetpack Compose, min SDK 31.

The design lives in Notion under "Workbench Mobile app" (high-level design and LLDs 1 to 4).

## Build and check

Needs JDK 17 and 21, and the Android SDK.

```sh
./gradlew assembleDebug                                    # debug APK
./gradlew ktfmtCheck detekt lintDebug                      # style and lint
./gradlew testDebugUnitTest koverVerifyDebug               # tests, 90% line coverage
```

Install on a device with `adb install app/build/outputs/apk/debug/app-debug.apk`. Every CI run also
uploads the debug APK as an `app-debug-<commit>` artifact.

## Helios boards on the local network

Settings lists Helios boards on the same network and signs in to their consoles. To give a debug
build the boards' console passwords from their provisioning records instead of typing them:

```sh
scripts/seed-board-passwords.sh [-s SERIAL] pocket=path/to/provisioned/t-... [name=record...]
```

The name is the board's console name (`helios-<name>.local`); records don't keep it. Passwords go
over ADB's stdin into the app's private storage, and the app moves them into its encrypted store.
