<!-- SPDX-FileCopyrightText: 2026 GooseStation contributors -->
<!-- SPDX-License-Identifier: GPL-3.0 -->

# Building for Android

The Android app is arm64-v8a only, with a minimum of Android 10 (API 29). It is built on macOS (Apple Silicon)
with the Android command-line tools from Homebrew and JDK 17. No Android Studio is needed.

## Versions

Installed on 2026-10-25, the latest stable releases on that day. The NDK, CMake, build-tools and emusync versions (and
emusync's SHA-256) are set once, in `android/gradle/libs.versions.toml`: Gradle reads them there, and CI and the signing
scripts through `android/scripts/toolchain-versions.py`. Change them there, then here.

| Package | Version |
| --- | --- |
| Command-line tools (`android-commandlinetools` cask) | 15859902 (`sdkmanager` 22.0) |
| `platform-tools` | 37.0.1 |
| `platforms;android-37.0` (compile and target SDK) | 37.0, revision 2 |
| `build-tools;37.0.0` | 37.0.0 |
| `ndk;30.0.16248370` | r30 (30.0.16248370) |
| `cmake;4.1.2` | 4.1.2 |
| `emulator` | 37.2.12 |
| `system-images;android-37.0;google_apis;arm64-v8a` | Android 17, revision 8 |
| JDK | 17 (Temurin 17.0.8.1, `/usr/bin/java`) |

The Android project pins its own versions, the latest stable releases on 2026-10-26: in
`android/gradle/libs.versions.toml`, and Gradle in `android/gradle/wrapper/gradle-wrapper.properties`.

`android/gradle/wrapper/gradle-wrapper.jar` matches Gradle's published checksum for 9.8.2
(`https://services.gradle.org/distributions/gradle-9.8.2-wrapper.jar.sha256`): SHA-256
`3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98`, checked on 2026-10-26. The wrapper checks the
distribution itself against `distributionSha256Sum`, which matches the published `gradle-9.8.2-bin.zip.sha256`.

| Tool or library | Version |
| --- | --- |
| Gradle (wrapper) | 9.8.2 |
| Android Gradle Plugin | 9.4.1 (runs on JDK 17) |
| Kotlin | 2.4.21 (AGP compiles Kotlin itself; the Kotlin plugin is declared only to pin this version) |
| Compose BOM | 2026.09.00 |
| `androidx.activity:activity-compose` | 1.13.0 |
| `androidx.core:core-ktx` | 1.19.1 |
| `org.jetbrains.kotlinx:kotlinx-coroutines-android` and `-test` | 1.11.0 |
| `junit:junit` (JVM unit tests) | 4.13.2 |
| `org.json:json` (JVM unit tests only: the app uses Android's own `org.json`) | 20250517 |
| `androidx.test:runner` | 1.7.0 |
| `androidx.test.ext:junit` | 1.3.0 |
| `androidx.test:orchestrator` (brings `androidx.test.services:test-services` 1.6.0) | 1.6.1 |
| Compose `ui-test-junit4` and `ui-test-manifest` | from the Compose BOM |
| `androidx.test.espresso:espresso-core` (pinned for the Compose UI tests: the 3.5.0 they bring fails on API 37) | 3.7.0 |
| `org.jlleitschuh.gradle.ktlint` (`./gradlew ktlintCheck`, part of `check`; latest stable on 2026-10-30) / ktlint | 14.2.0 / 1.8.0 |
| `compileSdk` / `targetSdk` / `minSdk` | 37 / 37 / 29 |
| NDK / CMake (`ndkVersion`, `externalNativeBuild.cmake.version`) | 30.0.16248370 / 4.1.2 |
| emusync's Android library (memory card sync; `emusync-0.3.1.aar` from the `v0.3.1` release, SHA-256 `f953deeae62aa778604c7b7bf9635421d9f276982b46f44182e58bc08eaf90f4`, checked by `build.gradle.kts`, which downloads it once into `app/build/emusync/`, with a 30 s connect and a 60 s read timeout so a stalled download fails the build rather than hanging it, or takes a copy placed in `dep/emusync/` for builds without network; `-Pgoose.emusyncUrl=` downloads it from elsewhere, to check that by hand) | 0.3.1 |

## Installing the SDK

On a fresh Mac, install the host tools first: CMake and Ninja for the dependency script and the standalone native
build, and JDK 17 for Gradle.

```bash
brew install cmake ninja
brew install --cask temurin@17
java -version   # 17.x
```

Then the SDK:

```bash
brew install --cask android-commandlinetools
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
export ANDROID_NDK_HOME=$ANDROID_HOME/ndk/30.0.16248370
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"

yes | sdkmanager --licenses
sdkmanager --install "platform-tools" "platforms;android-37.0" "build-tools;37.0.0" "ndk;30.0.16248370" \
    "cmake;4.1.2" "emulator" "system-images;android-37.0;google_apis;arm64-v8a"
```

The cask puts the SDK in `/opt/homebrew/share/android-commandlinetools`, and links only the command-line tools
(`sdkmanager`, `avdmanager` and so on) into `/opt/homebrew/bin`. `adb` (in `platform-tools`) and `emulator` aren't
on `PATH` until you add them, as the third `export` does. It puts them first, ahead of any other `adb`, such as the
`android-platform-tools` cask's. Put the three `export` lines in your shell profile: the dependency script needs
`ANDROID_NDK_HOME`, Gradle finds the SDK through `ANDROID_HOME`, and every `adb` command below needs the `PATH`
entry.

## The emulator

Create the AVD once:

```bash
echo no | avdmanager create avd -n goose-arm64 -k "system-images;android-37.0;google_apis;arm64-v8a" -d pixel_7
```

Start it, then check that `adb` sees it:

```bash
emulator -avd goose-arm64 -no-snapshot-save &
adb wait-for-device
adb devices
```

When a phone or handheld is plugged in as well, `adb` needs to know which device you mean: pass `-s emulator-5554`
(the emulator's serial in `adb devices`), or `export ANDROID_SERIAL=emulator-5554`. The commands below leave `-s`
out.

The image uses 4 KB pages, like most devices. `libgoosestation.so` is also linked to load on 16 KB-page devices.

### The test emulators

The instrumented tests run on two emulators of their own, so `goose-arm64` stays as it is for checks by hand.
`android/scripts/create-test-avd.sh` makes them once, `goose-test-1` and `goose-test-2`, from the same system image:

| Setting (`config.ini`) | Value | Why |
| --- | --- | --- |
| `hw.gpu.enabled`, `hw.gpu.mode` | `yes`, `host` | Drawn on the Mac's GPU, where `goose-arm64` (`hw.gpu.enabled=no`) draws in software |
| `hw.lcd.width`, `hw.lcd.height`, `hw.lcd.density` | 1080, 2400, 420 | `goose-arm64`'s (a Pixel 7's): the tests that don't force a size of their own were written at it |
| `hw.cpu.ncore`, `hw.ramSize` | 4, 3072M | |
| `fastboot.forceColdBoot` | `yes` | Nothing is saved to a snapshot, so each boot is cold |

`android/scripts/start-test-emulators.sh` starts both without a window (`-no-window -no-boot-anim
-no-snapshot-save -no-audio -gpu host`), `goose-test-1` as `emulator-5580` and `goose-test-2` as `emulator-5582`,
waits for them to boot and turns their animations off. If an emulator doesn't boot on the host's GPU without a window,
it starts it again with `-gpu swiftshader_indirect`, and says so. On an M2 Pro, both boot on the GPU in about 30 s
(`GLES: ... Android Emulator OpenGL ES Translator (Apple M2 Pro), OpenGL ES 3.0 (4.1 Metal - 90.5)` in `adb shell
dumpsys SurfaceFlinger`). Stop them with `adb -s emulator-5580 emu kill` and `adb -s emulator-5582 emu kill`.

On the host's GPU, the core's Vulkan renderer runs (`Using Vulkan GPU 'Goldfish GFXStream (Apple M2 Pro)'`), and
`Automatic` picks it, so the tests that boot padtest run under Vulkan there, where `goose-arm64` runs them under OpenGL
ES. The core's OpenGL ES renderer can't start on the host's GPU: the guest gets OpenGL ES 3.0 (the emulator's Metal
translator), and the core needs 3.1 ("OpenGL renderer unavailable"); with `-feature GuestAngle`, ANGLE has no EGL
config for it (`eglChooseConfig() failed`). OpenGL ES runs with `-gpu swiftshader_indirect`, as `goose-arm64` draws
(ANGLE over SwiftShader, OpenGL ES 3.1): `run-instrumented-tests.sh full` boots the games there under OpenGL ES (see
"Testing the app"), and `GOOSE_TEST_GPU=swiftshader_indirect android/scripts/start-test-emulators.sh` starts both
emulators so. With AVD names as arguments, the script starts only those. It takes an emulator already on 5580 or 5582
as one of its own only if it runs that AVD, and `create-test-avd.sh` won't make an AVD again while it's running.

## Dependencies

`scripts/deps/build-dependencies-android.sh` builds the core's dependencies for arm64-v8a, API 29, with the NDK. It
uses the same versions and sources as `build-dependencies-linux.sh`, and leaves out what Android doesn't use (SDL3,
Qt, CURL, discord-rpc and libbacktrace):

```bash
scripts/deps/build-dependencies-android.sh [-skip-download] [-skip-cleanup] [<output directory>]
```

It needs `ANDROID_NDK_HOME`, and runs the `cmake` and `ninja` on your `PATH` (Homebrew's, CMake 4.4.0 on
2026-10-25). The SDK's `cmake;4.1.2` is the one Gradle uses. librashader (slang presets) is built with Rust: the
script needs `rustup` ([rustup.rs](https://rustup.rs)) and installs the toolchain it pins (1.88, with the
`aarch64-linux-android` target) itself.

The output directory defaults to `~/work/goosestation-deps-android`. The script works in `deps-build/` under the
current directory and removes it at the end, unless `-skip-cleanup` is given. It takes about 5 minutes on an Apple
Silicon Mac.

zstd, libpng, libjpeg-turbo, libwebp, FreeType (with HarfBuzz), lunasvg and cpuinfo are built as static libraries,
linked into `libgoosestation.so`. zlib comes from the NDK. Four libraries are shared, and packaged in the APK:

- `lib/libshaderc_shared.so` and `lib/libspirv-cross-c-shared.so`, which the core loads at run time;
- `lib/libsoundtouch.so`, SoundTouch's C wrapper, which the core links. Its build has no static option;
- `lib/librashader.so`, librashader 0.12.1 (MPL-2.0) with its Vulkan and OpenGL runtimes, which the core loads at
  run time for slang presets. It links libc++ statically, so the APK carries no `libc++_shared.so`.

The NDK's CMake platform leaves out SOVERSION, so the first three are unversioned, as APKs require; librashader's
SONAME is set to `librashader.so` by the script. They keep their debug
information; the Android Gradle Plugin strips them when it packages the APK.

The Gradle build and the scripts below look for the prefix in `~/work/goosestation-deps-android`. If you built it
somewhere else, set `GOOSESTATION_ANDROID_DEPS` to that directory.

## Building the native code without Gradle

`android/scripts/` builds and checks the native code on its own, faster than going through Gradle. All three
scripts need `ANDROID_NDK_HOME` and the dependency prefix, and work in `build-android/` at the top of the
repository (git-ignored).

- `configure-native.sh [BUILD_TESTS=ON]` configures `build-android/` for arm64-v8a, API 29, with the same CMake
  arguments as the Gradle build. `BUILD_TESTS=ON` adds `common-tests`. Build with
  `cmake --build build-android --target goosestation`.
- `run-native-tests.sh [gtest arguments]` configures with `BUILD_TESTS=ON`, builds `common-tests`, pushes it to
  `/data/local/tmp` on the emulator and runs it there. Its exit code is the tests'. The tests link the core, on a
  no-op host (`src/common-tests/core_host_stubs.cpp`), so `libsoundtouch.so` and `librashader.so` from the dependency
  prefix go along (`GOOSESTATION_LIBRASHADER_PATH` names the latter). It needs `ANDROID_HOME` for
  `adb`, and uses `ANDROID_SERIAL` (default `emulator-5554`) to pick the device. For example:
  `android/scripts/run-native-tests.sh --gtest_filter='FileSystem.*'`.
- `check-undefined.sh` builds `goosestation` in `build-android/` (configure it first), then links all of core,
  util and common into a throwaway library with `--no-undefined`. It lists any symbol the app would miss once it
  uses the whole core: the real link only pulls in what the JNI code references. It exits 0 when nothing is
  undefined, and 1 when something is. It exits 2 when it can't check: `build-android/` isn't configured, the
  `goosestation` link command doesn't link the core, or the link fails for another reason than undefined symbols.

```bash
android/scripts/configure-native.sh
cmake --build build-android --target goosestation
android/scripts/check-undefined.sh
android/scripts/run-native-tests.sh
```

## Building the app

```bash
cd android
echo "sdk.dir=$ANDROID_HOME" > local.properties   # git-ignored; or rely on ANDROID_HOME
./gradlew assembleDebug
```

The APK is `android/app/build/outputs/apk/debug/app-debug.apk`. Gradle builds the `goosestation` target from the
repository's top-level `CMakeLists.txt` with the same CMake arguments as `android/scripts/configure-native.sh`,
staging it in `android/app/.cxx`. The native code is built as RelWithDebInfo for both the debug and release APKs: a
Debug core is far too slow to play. The first build compiles the whole core and takes a few minutes.

The APK also carries the dependency prefix's four shared libraries, shaderc's, SPIRV-Cross's, SoundTouch's and
librashader's (`GOOSESTATION_ANDROID_DEPS` overrides the
prefix, as for the configure script) and `data/resources` as assets under `resources/`. The app copies the resources
to its internal files on first run and whenever the app is reinstalled or updated: it compares the version code and
the install's `lastUpdateTime` (`<versionCode>-<lastUpdateTime>`) with the last copy's.

### Debug and release builds

| | Debug (`assembleDebug`) | Release (`assembleRelease`) |
|---|---|---|
| ID | `io.github.ilyalissoboi.goosestation.debug` | `io.github.ilyalissoboi.goosestation` |
| Name in the launcher | GooseStation Debug | GooseStation |
| `versionName` | `git describe --dirty` (`0.1-575-g9c532cd4f`) | the same |
| `versionCode` | 1, so an older checkout's build installs over a newer one's | grows with each commit (`docs/releasing.md`) |
| Kotlin | as written | R8 (minified, with `app/proguard-rules.pro`) |
| Signed | with the SDK's debug key | not by Gradle: `android/scripts/sign-apk.sh` |
| Checks for updates | never | only when built by the rolling release with a channel |

Both install side by side, each with its own app storage. The package of the Kotlin code (the `namespace`) is the
same for both, so `am start` names the activity in full:
`adb shell am start -n io.github.ilyalissoboi.goosestation.debug/io.github.ilyalissoboi.goosestation.MainActivity`.

A release build to try on a device or an emulator, signed with a test key made in `app/build/test-signing/` (never
the release key, which only the release workflow has):

```bash
cd android && ./gradlew assembleRelease && cd ..
android/scripts/sign-apk.sh --test-key android/app/build/outputs/apk/release/app-release-unsigned.apk /tmp/goosestation-test.apk
python3 android/scripts/check-jni-keeps.py android/app/build/outputs/mapping/release/seeds.txt android/app/src/cpp
```

The last line checks that R8 kept every class and member the native code finds by name (`JNI_OnLoad` fails at
launch on one it didn't); the release workflow runs it too. A new JNI lookup needs its keep rule in
`proguard-rules.pro`. The release workflow also runs `android/scripts/tests/test-sign-apk.sh` on that unsigned APK,
which checks `sign-apk.sh` with the test key alone. `-Pgoose.updateChannel=preview` (or `latest`) makes a release build that checks for updates,
and `-Pgoose.updateApi=<url>` points its check at another server, as the test tiers' release part does.

## The app's look

The app's colours, fonts, icons and components follow the design system: see
[docs/design-system.md](design-system.md) before adding a screen or a control. The theme is in `ui/theme/`
(`Theme.kt`, `GsIcons.kt`, `GooseMark.kt`), the shared components in `ui/components/`, and the bundled fonts in
`app/src/main/res/font/`, with their licences in `app/src/main/assets/licenses/`. `GsIcons.kt` is generated from
`docs/design-system/icons/` by `scripts/branding/generate-gsicons.py`. The launcher icon is an adaptive icon of
vector layers (background, the goose mark, and a monochrome layer for themed icons) in `res/mipmap-anydpi/`,
generated from the design system's goose mark by `scripts/branding/generate-android-icon.py`.

## Testing the app

```bash
cd android
./gradlew testDebugUnitTest                                    # JVM unit tests, in app/src/test
ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest   # instrumented tests, in app/src/androidTest
```

`android/scripts/run-instrumented-tests.sh` runs the instrumented tests on the two test emulators (see "The test
emulators" above) at once, half the suite on each:

```bash
android/scripts/start-test-emulators.sh
GOOSE_TEST_DATA=~/work/goose-test-data android/scripts/run-instrumented-tests.sh quick   # on every change
GOOSE_TEST_DATA=~/work/goose-test-data android/scripts/run-instrumented-tests.sh full    # before a pull request
```

- **quick** leaves out what's tagged `@LargeTest` (`androidx.test.filters.LargeTest`): the classes
  `OrientationLayoutTest`, `AchievementsOfflineTest`, `MemcardEditorSyncTest` and the `MemcardSync*` ones, and three of
  `GameCallsTest`'s tests (a disc change in an M3U, and the two shared slots of another game). No other class takes
  over a minute: tag one that comes to, or a test of its own. It's the runner's `notAnnotation=androidx.test.filters.LargeTest`. **full** runs every test, then the classes
  that boot a game (tagged `@BootsGames`: `GameCallsTest`, `AchievementsSignInTest`, `AchievementsOfflineTest`,
  `SettingsSetupTest`, `TextureCacheTest` and `GPUThreadTest`) once more with the GPU thread off, on the first emulator
  (the runner argument `gooseGPUThread=false`: each test writes `[GPU] UseGPUThread = false` before it boots), and
  once more under OpenGL ES, which the host's GPU can't run (see "The test emulators"): it
  restarts `goose-test-2` with `-gpu swiftshader_indirect`, runs them there unsharded under the Orchestrator with the
  runner argument `gooseRenderer=OpenGL` (each test writes `[GPU] Renderer = OpenGL` before it boots padtest:
  `core/TestRenderer.kt`), checks the log has `Created an OpenGL ES context` and no Vulkan device, and puts
  `goose-test-2` back on the host's GPU. full won't run without `GOOSE_TEST_DATA`'s BIOS, so most core tests can't
  skip in it.
- **Both tiers end with a release build** on the first emulator: `assembleRelease` (R8 on, as published) with the
  `preview` channel, signed with the test key (`sign-apk.sh --test-key`), installed under the release's ID (an old
  install there under that ID goes first). The update check at start asks a fake GitHub on the emulator's own
  `127.0.0.1:8765` (a one-shot `nc` from the shell, answering with a release older than any build); an app on these
  emulators can't reach the host's servers, at `10.0.2.2` or through `adb reverse`. It passes once the app has
  logged `Loaded libgoosestation.so.` (so `JNI_OnLoad` found every class it looks up), the request has come, the app
  is still running and the crash log is empty, and prints `release: launched, loaded the core and asked for the
  update in N s`; the release is uninstalled after. Its logs are `$TMPDIR/goose-tests-release-*`.
  `GOOSE_TEST_PARTS=release` runs only that part (`tests` only the tests; both by default). A build left at the
  release's ID on an emulator, signed with another key, is replaced.
- Each emulator runs one shard (`-Pandroid.testInstrumentationRunnerArguments.numShards=2` and `shardIndex`), with its
  own `ANDROID_SERIAL`, in two parts: the `ui` package's tests, which don't start the core, in one process without the
  Orchestrator (`-Pgoose.orchestrator=false`), then the rest under it. Each part's results are under
  `app/build/outputs/androidTest-results/shard<N>-<part>` (`-Pgoose.testResults`), its log in `$TMPDIR`; the script
  prints the counts and every failure, and exits non-zero on one.
- It only runs on emulators (`GOOSE_TEST_SERIALS`, by default `emulator-5580 emulator-5582`), never a phone or
  handheld that's plugged in.
- **One run at a time on this machine**, from any worktree: a run takes a lock, the directory
  `/tmp/goose-test-emulators.lock` (`GOOSE_TEST_LOCK` moves it), before it asks the emulators anything, and frees it
  when it ends, also when it's stopped. A second run waits for it, printing who holds it (the worktree, its process
  ID, the tier and since when) at once and every 5 minutes, then starts. A lock whose holder no longer runs (a run
  killed with `kill -9`) is cleared once the shards and steps it started have stopped too, as is one with no owner
  file over a minute after it was made. Not under `$TMPDIR`,
  which sessions can each have their own of, though they share the emulators.
- **No step can hang a run**, so no run holds the emulators forever: each Gradle build is stopped after 60 minutes,
  each Gradle test part (a shard's `ui` or `core`, the OpenGL ES run) after 45, each `adb` call after 2 (the pushes of
  `GOOSE_TEST_DATA` after 5), and the wait for `goose-test-2` to stop after 1. A step stopped so is reported as timed
  out, with `timed out after N s: <command>`, and fails the run. The helpers are in
  `android/scripts/emulator-run-lib.sh`, tested against a fake `adb` by `android/scripts/tests/test-emulator-run-lib.sh`
  (in CI too).
- **`goose-test-2` is always put back** after full's OpenGL ES part, whatever failed in it, before the release part and
  the summary. The run fails, saying so, if it can't be, or if it came back on SwiftShader rather than the host's GPU
  (`start-test-emulators.sh` falls back to SwiftShader when the host's GPU doesn't boot), which would leave the next
  run's Vulkan shard on it.
- `GOOSE_TEST_DATA` is a folder laid out as `/sdcard/GooseTest`, pushed to each emulator: `bios/ps-30j.bin`,
  `games/padtest.psexe` and padtest's disc image, `games/Pad Test #1 (100%).cue` and `.bin`. Here it's
  `~/work/goose-test-data`: the BIOS is a dump of a Japanese v3.0 one, `padtest.psexe` is
  `extras/padtest/padtest.psexe`, and the disc image is made from it: a 1 MB MODE2/2352 image of an ISO 9660 file
  system (`hdiutil makehybrid -iso`) holding `SYSTEM.CNF` and padtest as `PADTEST.EXE`, with the NTSC-J licence text in
  sector 4, and a CUE whose `FILE "PAD TEST #1 (100%).BIN"` differs in case from the `.bin`, so the case-insensitive
  match is tested too. `full` won't start unless all four are there, since a test missing one is skipped rather than
  failed. Without the folder (quick only) just `extras/padtest/padtest.psexe` is pushed, and the tests that need the
  BIOS are skipped.
- `TextureCacheTest` also wants, from the user's own copy of the game, `games/Vagrant Story (USA).chd` and
  `savestates/SLUS-01040_2.sav` (a state at the command menu), and `packs/vs-font/textures/SLUS-01040/` (the Vagrant
  Story HD dialogue font pack's folder, as published); without them it is skipped. The state was made on another
  machine, so the test points its copy at the device's disc before loading it.
- The tests run with animations off (`testOptions.animationsDisabled`).

```bash
./gradlew ktlintCheck    # the Kotlin layout rules, in android/.editorconfig; ktlintFormat fixes what it can
./gradlew check          # ktlintCheck, Android Lint, checkNoWindowDialogs and the JVM tests
./gradlew :build-logic:test   # the build logic's tests (android/build-logic: checkNoWindowDialogs' matcher)
```

`checkNoWindowDialogs`, which every build runs first (`preBuild`), fails on a call or import, in the app's Kotlin, of
anything that opens a window of its own (`AlertDialog`, `ModalBottomSheet`, `DropdownMenu`, Compose's `Dialog` and
`Popup`, …): such a window takes the keys, and a controller's can be lost to it. It's a plugin in `android/build-logic`,
an included build, whose tests cover what comments and strings hide and what they don't.

On GitHub, `.github/workflows/android.yml` ("Android build") runs on pull requests and pushes to `master` that touch
the app, the core or `scripts/deps/build-dependencies-android.sh`, and twice a week to keep its cache warm. On
`ubuntu-24.04` it installs the SDK's NDK, CMake (with its Ninja) and platform at the versions above, builds the
dependency prefix into `~/deps-android` (cached by the script's hash and the NDK version), then runs `assembleDebug`,
`assembleDebugAndroidTest` (the instrumented tests are built, not run: CI has no emulator), `testDebugUnitTest`,
`ktlintCheck`, `checkNoWindowDialogs`, `lintDebug` and `:build-logic:test`, and uploads the debug APK as `android-debug-apk` and Lint's
report as `android-lint-report`. Lint fails the build only on an error, as is its default; its warnings are in the
report. `AndroidGradlePluginVersion`, `NewerVersionAvailable` and `GradleDependency` are off (`lint { }` in
`app/build.gradle.kts`): they depend on what's been released that day, not on the change, and a version is updated as a
step of its own. Every Kotlin compile treats a warning as an error. It has no secrets, and isn't part of a release.

The instrumented tests run under the AndroidX Test Orchestrator, so each test gets a process of its own (the core
can only be initialized once per process); with `-Pgoose.orchestrator=false` they share one, which only the `ui`
package's tests can, and each must leave nothing behind for the next. Tests that need a document tree build one in `TestDocumentsProvider`, a
`DocumentsProvider` in the debug build only (`app/src/debug`), over `files/test-documents`. It's disabled until a
test enables it, and shares the app's UID, so the app reads it without a grant.

## Running it

The app asks for no storage permission. It works with three kinds of folder, picked in Android's folder picker
(the Storage Access Framework), and keeps a grant for each:

- **The BIOS folder**, read only. The app copies the PS1 BIOS images it finds there into its own `files/bios`, and
  the core uses the copies. A BIOS folder whose grant is gone doesn't stop anything: the copies still work.
- **One or more games folders**, read only. Games are played from where they are, through `content://` paths.
- **The data folder**, read and write: settings, memory cards, save states, covers, play time and the rest of the
  core's data root. The core never writes to it: it works on a copy in the app's internal storage, which the app
  mirrors to the folder (see "The data folder and its mirror").

Put the files in folders on the device first. The shell can make folders under `/sdcard`, and the picker can open
them:

```bash
adb shell mkdir -p /sdcard/GooseStation/bios /sdcard/GooseStation/games /sdcard/GooseStation/data
adb push <your BIOS image> /sdcard/GooseStation/bios/
adb push extras/padtest/padtest.psexe /sdcard/GooseStation/games/
adb push "<a disc image>.chd" /sdcard/GooseStation/games/
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n io.github.ilyalissoboi.goosestation.debug/io.github.ilyalissoboi.goosestation.MainActivity
```

The first launch opens **setup**: a welcome screen, then the BIOS folder, the games folders and the data folder, one
step each. Every step works with a D-pad: A or Enter presses the focused button, B or Back goes back a step. The
system folder picker is the exception, and may need touch (each step says so). In the picker, open the folder, press
**Use this folder**, then **Allow**.

- The BIOS step lists the images it copied (`SCPH-5500 (v3.0 09-09-96 J)`, say), and won't go on without one.
- The games step takes any number of folders, and needs at least one.
- The data folder can be empty, or hold data GooseStation saved before, here or on another device (but see "Known
  limits": it isn't shared live). Setup says which:
  "This folder is empty. GooseStation will start fresh here.", or "This folder already has GooseStation data
  (settings and 2 memory cards). GooseStation will use it." A folder that holds other things but no GooseStation
  data gets "No GooseStation data here yet. GooseStation will start fresh in this folder." When the folder holds
  anything at its top that isn't GooseStation's (see "The data folder and its mirror"), a line follows: "This folder
  also holds other things (games, notes.txt and 2 more). GooseStation leaves them alone." It doesn't stop Finish,
  and the data folder change shows it as well.
- Setup refuses a data folder, in the screen, with Finish kept off until another is picked, when:
  - it's one of the games folders, holds one or sits in one: "The data folder can't be a games folder, nor hold
    one or sit in one. Pick another." (the first pull would copy the games into the app). This goes by the folders'
    document IDs, such as `primary:PS1/games`; a cloud provider's opaque IDs are only caught when they're the same
    folder. A BIOS folder inside the data folder is fine. Going back and adding a games folder that overlaps the
    data folder is refused the same way ("A games folder can't be the data folder, nor hold it or sit in it. Pick
    another.").
  - its storage can't rename files: "This folder's storage can't replace files safely. Pick another." The check
    creates `.goosestation-probe.goosetmp` at the top of the folder, reads whether it can be renamed, and deletes it
    (a leftover is cleaned up as any `.goosetmp` is). A folder where no file can be created gets "GooseStation can't
    create files in this folder. Pick another."

Finish starts the core and shows the **library**: a grid of covers by default, or a list. Its top bar has the goose
and "Library", a **search field**, the sync badge while sync is on, then icon buttons: **Sort**, **Order**, the
**view** (a bulleted list in grid mode, which switches to the list, and the grid in list mode; the choice is saved as
`[UI] GameListGridView` in `settings.ini`), **Refresh** (scans the games folders again) and **Settings** (see
"Changing settings"). The focused button shows its name and value under it ("Sort: Title", "Order: A to Z"), as a long
press does by touch; screen readers hear the same. When the bar has no room for the field beside the buttons (a
640 dp-wide handheld at text 1.3×, a phone in portrait), the field goes on its own row under them. The library also
refreshes when the app comes back to the foreground. A, Enter or a tap starts the selected game; Back leaves it. The
tile for the last game played is focused when the library comes back. A tile shows the game's cover from `covers/` in
the data folder (Settings → **Covers** downloads them), or its title when there's none; on a short screen (a handheld in landscape) the cover shrinks so a
whole tile, title and details too, fits above the button hints. A list row shows the title, region, serial and play
time. The line
under the bar says how many games there are and the sort ("48 games · Title, A–Z"), and while searching how many
match ("2 of 48 games · Title, A–Z"). The button hints at the foot follow the focus, onto a banner's buttons too.

**Sort** opens its list under the button, in the screen itself: Title, Last played, Time played, Serial, File title
and File size, the current one marked. A picks, and B, Back or a tap outside close it; either way the focus goes back to
Sort, and the game last focused stays in view. **Order** reverses the sort. The library keeps both in Big Picture's own
keys, `[Main] FullscreenUIGameSort` and `FullscreenUIGameSortReverse`, and orders exactly as Big Picture does, so a
data folder shared with desktop sorts alike in both: Title, Serial and File title A to Z, Time played and File size
least first, Last played most recent first, each the other way reversed; ties go by title, reversed with the rest;
titles fold ASCII case only, as `strcasecmp` does, and File title compares only up to the shorter name. The keys are
written only once the sort changes, so until then Android sorts by Title, where Big Picture's own default is Type. A
sort picked while the core is still starting is kept, and written once it runs. A sort set on desktop that Android
doesn't offer (Type, Uncompressed size) is applied as there and shown by its name.
File title is the file's name without its extension, from a `content://` path's document; a multi-disc game's sizes
are its files' summed (a playlist's are its own entry's, its sub-images summed by the core).

**Search** narrows the grid or list as you type, to games whose title, file name (or a disc's) or serial (or a disc's)
holds the text anywhere, ignoring case, the match marked in the title and the list's serial. Select jumps to the field
and opens the keyboard from anywhere in the library; A on the field opens it too, Down goes to the first match, and
Right past the end of the text leaves the field. B closes the keyboard first, then clears the search, as the ✕ in the
field does by touch (a screen reader has it as the button "Clear search"); with no search, B and Back do what they
did. With nothing matching, the library says so ("No games match “zelda”.") with **Clear search**, which
takes the focus once the keyboard closes (or on Down from the field), never while you're typing. The search clears
when a game starts, so the library comes back whole; the sort is kept.

The library lists what the core's game list finds in the games folders, as on desktop: disc images (CUE/BIN, CHD,
ISO and the rest), M3U playlists, and PS-X EXE files. Disc images in the same folder as a CUE resolve by name, with
a case-insensitive match when the case differs (`FILE "TRACK 01.BIN"` next to `Track 01.bin`), and names holding
`#`, `%` or `?` work as they are.

**A multi-disc game is one tile** (and one list row). Its discs are found, in this order (`AndroidDiscGroups`):

1. **An M3U playlist** takes the discs it lists: the playlist is the game, and its discs have no tile of their own,
   even when they're also one of the database's disc sets (Ace Combat 3's two CHDs and their M3U are one tile, the
   M3U).
2. **The database's disc sets**, as the core makes them: disc 1 and at least one other disc. A second file for a disc
   already in the set (a CUE beside a CHD) keeps a tile of its own.
3. **File names**, for discs the database doesn't know: files in one folder whose names are the same, ignoring case,
   once a disc marker is taken out. Markers are `(Disc N)`, `[Disc N]`, `Disc N`, the same with `of M`, and the same
   with `CD`, in any case; "Discworld" and "Disc Jockey" aren't. Two files with the same name and disc number aren't
   grouped at all: they're different dumps.

The tile shows the game's title without its disc marker (the set's name, for a database set), disc 1's cover, and
the play time of all its discs. It starts on the disc last played in it on this device (`lastDisc.<key>` in the
app's `game` preferences), or disc 1. The game's **key** is the serial its save states and patch codes are kept under:
the set's first serial, the playlist's first disc's, the lowest disc's for a name group (its content hash, `HASH-…`,
without a serial), or a single disc's own; the list row shows it as the serial.

In a game, Back opens its menu (see "The in-game menu"). Home pauses the game, and
reopening the app resumes it. Pausing also writes any memory card changes to their files
straight away (a paused game never reaches the card's usual save, 5 emulated seconds after the last write), so a save
made just before Home survives the app being killed in the background. Going to the background, or losing focus to
the notification shade or a dialog, also lets go of every button and stick, so press or move them again after
coming back.

In a game, the app keeps only the controllers' gamepad buttons and D-pad keys. Volume, media and other keys go to
the system, so the volume keys work during a game.

Never commit BIOS images or games. The checks below use `~/work/goose-test/ps-30j.bin` and the CHDs from the same
folder.

### The folder settings

**Settings** → **Folders** in the library opens them, with the same D-pad rules as setup:

- **BIOS folder**: **Change** picks another folder, which replaces the old one only if it holds a BIOS image.
  **Rescan** copies the images in the same folder again, after you add one to it.
- **Games folders**: **Add folder**, and **Remove** next to each one. The library is scanned again after either.
- **Data folder**: **Change** picks another folder, then asks what to do with it. A folder setup would refuse (see
  above) gets no choice: the screen says why, with **Pick another** and **Cancel**. **Add folder** under the games
  folders refuses one that overlaps the data folder, in the same way.
  - **Copy this device's data into it**: the settings, memory cards and save states here go into the new folder,
    over its files of the same name.
  - **Use the data already there**: the data here is replaced with the new folder's. The old data folder keeps its
    copy. If the old folder can't be reached already (or its grant is gone), the choice says up front that changes
    not in it are lost, and one press goes ahead. If it can be reached but the push of the latest changes to it
    fails at the moment of the change, nothing changes yet: the choice is shown again with that warning, and only a
    second press goes ahead.

  Either way, the app first saves its latest changes to the old folder, if it can be reached, and then restarts:
  the core's data root can't change while it runs. If the change fails, nothing is saved, and the old folder stays
  the data folder.

Folders the app no longer uses have their grants released, unless another saved folder still needs the same one.

### Covers

**Settings** → **Covers**, after Folders, downloads covers for the library from sources you choose, as desktop's
Download Covers does. GooseStation hosts no covers and sends nothing anywhere until you press **Download covers**.

- **Sources**: URL templates, one per row, tried in order for each game. `${serial}`, `${title}` and `${filetitle}`
  stand for the game's serial, title and file name, URL-encoded; a source needs at least one, and an `https://`
  address, as Android won't fetch plain HTTP (one that breaks either rule says so on its row, and Download covers waits
  until it's fixed or removed). **Remove** is beside each, and **Add a source**
  after them. Until you change the list it holds one preset, xlenore's PSX cover collection
  (`https://raw.githubusercontent.com/xlenore/psx-covers/main/covers/default/${serial}.jpg`); a list you empty stays
  empty, and **Restore the preset source** puts the preset back, asking first when it would replace your sources.
- **Save covers by serial**: on by default, as the preset names covers by serial; off saves them by title, as desktop
  does by default. A game without a serial (a PS-EXE, a disc the database doesn't know) is saved by its title, or
  its file's title when the title can't be a file name.
- **Download covers** fetches a cover for each library tile that shows none, for the disc the tile reads its cover
  from (disc 1, or the playlist), and never replaces a cover already there. The page shows each game as it goes
  ("Downloading the cover for Crash Bandicoot… 12 of 48") with **Cancel**, which stops the request under way, and
  then a summary ("Found 31 covers. 17 games had none at these sources."), or that the sources couldn't be reached.
  It goes on when you leave the page (reopen it to see how far it is), and stops, keeping the covers found, when a
  game starts or the app goes to the background. Each cover shows on its tile as it lands, and reaches the data
  folder through the mirror, where desktop finds it too.
- What counts as a cover is a JPEG, PNG or WebP by its own bytes, saved under that extension, whatever the server
  calls it; anything else (a web page, a GIF) is none. A source isn't asked for a game it can't name (`${serial}` for
  a game with no serial, or only the core's `HASH-` ID), and a source that leaves three games in a row unanswered (no
  connection, a timeout) is asked no more in that run. An answer over 32 MiB is refused.

The sources and the switch are kept in `settings.ini` under `[Covers]` (`SourceCount`, `Source1` …, `UseSerial`),
which desktop doesn't read: its dialog keeps nothing. Android runs the download itself, natively, over the core's
cover path helpers and HTTP downloader (`src/util/android_cover_downloads.cpp`,
`android/app/src/cpp/cover_downloads_android.cpp`); desktop's `GameList::DownloadCovers` is unchanged.

### The data folder and its mirror

The core reads and writes `files/data` in the app's internal storage (the working copy). The app keeps it in step
with the data folder, and remembers what it last saw of both in `files/mirror-manifest.txt`. The BIOS copies are in
`files/bios`. The working copy is private, but a debug build can be inspected with `run-as`:

```bash
adb shell run-as io.github.ilyalissoboi.goosestation.debug ls -R files/data
adb shell run-as io.github.ilyalissoboi.goosestation.debug cat files/mirror-manifest.txt
```

GooseStation Debug and the release each keep their own working copy, folder grants and install ID. **Give GooseStation
Debug a data folder of its own** (setup asks for one). Sharing one works, but each app reads a `settings.ini` the
other wrote as another install's: switching between them resets the device-specific settings each time (renderer,
Port 1 bindings, hotkeys, controllers, game folders; see "Changing settings"), and memory card sync runs as two
devices over the same cards. Nothing stops it.

The rules:

- **Only GooseStation's own data is mirrored.** That is `settings.ini`, `playtime.dat` and
  `custom_properties.ini` at the top of the folder (desktop's `secrets.ini` counts as GooseStation's, so it raises no
  banner, but it's never copied either way: Android keeps its RetroAchievements token in the Keystore), and everything in the desktop data folder's folders: `bios`,
  `cheats`, `covers`, `dump`, `gameicons`, `gamesettings`, `inputprofiles`, `memcards`, `postprocessing` (the
  post-processing favourites), `savestates`, `screenshots`, `shaders`, `textures`, `resources` and `videos`. Memory card sync's own data, `emusync/`, stays on
  the device, like the cache: it holds this device's sync identity and the storage's key, so it's never copied either
  way, and a copy an earlier build left in the data folder is left alone. A copy an earlier build pulled into the
  working copy is another install's identity, so it's deleted once, before the core first starts
  (`EmusyncCarryOver`); and it's left out of backups and device-to-device transfer (`data_extraction_rules.xml`).
  emusync's scratch files beside a card it's writing (`*.emusync-tmp`, `-old`, `-swap`) stay out too.
  Once the core has started, the folders its `settings.ini` names inside the data folder (a `[Folders]` entry, or
  `[MemoryCards] Directory`, such as `mycheats`) and the shared memory cards are mirrored too; the app asks the core
  for them, and pulls again while that adds any (a game settings folder, then the cards its files name), at most 4
  times. These catch-up pulls run before a game can start: at a cold start the library says "Copying your data from
  the data folder…" until they're done, and when a pull on coming back adds paths, a game started before its
  catch-up is done is refused with the same message. `cache/` (and the core's cache folder, wherever it is) and
  `goosestation.log` stay on the device. **Anything else in the data folder is left alone**: a `games/` folder, say,
  is never copied in, never written to and never deleted, and the mirror doesn't even list what's inside it. Folder
  names are matched as the desktop writes them, in lower case: a `Memcards/` folder counts as something else. Files
  outside the layout in the working copy (an earlier build copied in everything) are deleted from the working copy,
  never from the folder, once the core has said where its folders are and a complete pull (every file it planned)
  has found nothing more for the layout, and their manifest entries go too; only those
  in step with the folder, though. One changed since the last run, or never mirrored (a card in a folder
  `settings.ini` no longer names, say), stays in the working copy, as it may hold a change the folder lacks. A
  leftover `.goosetmp` or `.goosebak` in a folder that is no longer part of the layout isn't cleaned up: it stays in
  the data folder under that name.
- **The folder is the source of truth.** The app pulls (folder to working copy) at start, before the core reads
  `settings.ini`, and whenever it comes back to the foreground. A file that is new or changed in the folder is copied
  in, even over a change of the working copy's, and a file deleted from the folder is deleted from the working copy.
  There is no conflict detection: when both sides changed, the folder wins. A file copied in keeps the folder's time
  for it, as the in-game menu shows a save state's time from its file; one the folder's provider gives no time gets
  the time of the copy.
- **Memory cards are never replaced under a running game.** The memory cards are the files in the core's memory
  card folder (`[MemoryCards] Directory`, `memcards/` by default) and the shared cards `[MemoryCards] Card1Path` and
  `Card2Path` name, wherever they are in the data folder: the app asks the core once it has started, and again after
  `settings.ini` is reloaded, and uses `memcards/` until then. The game's own card writes go out during the game,
  as any other file's (on the emulator, a game's save reached the folder in 3.9 s). Only a card the folder changed
  as well waits: while the game runs, nothing replaces or deletes it in the working copy, and nothing is sent over
  the folder's version. When the game stops, the folder's version comes in and wins, so the game's writes to that
  card since the folder's change are lost.
- **Pushes** (working copy to folder) run every 2 s while the app is in the foreground, when it goes to the
  background, and when a game stops. A file is sent once it has been unchanged for 2 s, so it isn't sent mid-write.
  The push on going to the background and at a game's stop doesn't wait. Where the folder's side changed as well,
  the folder wins, as in a pull, and its file is copied in instead.
- **No half-written files.** A file is replaced by writing `<name>.goosetmp`, renaming the old file to
  `<name>.goosebak`, renaming the temporary file into place, then deleting the `.goosebak`. A leftover `.goosetmp` or
  `.goosebak` (the app was killed between the steps) is cleaned up on the next run; a file whose only copy is its
  `.goosebak` gets it back. Neither kind is ever mirrored, nor is `cache/`, which the core rebuilds. A provider that
  can't rename documents gets no write at all: written in place, a write cut short would leave a short file that the
  next pull took as the folder's change. Setup and the data folder change refuse such a folder; if one gets through
  anyway, pushes stop as for an unreachable folder ("The data folder isn't reachable (its storage can't replace
  files safely)…"), and every change stays on the device.
- **Neither side is acted on unless it's listed in full.** A data folder still loading, a working copy that's
  missing, or a folder in it that can't be read, stops the run before it does anything: listed as empty, its files
  would read as deleted, and be deleted on the other side. A fresh install's working copy is created before the
  first pull; one that has gone missing is created again, and its manifest deleted, so the folder's files all come
  in.
- **Changes are kept when the folder is gone.** If the folder can't be reached (the SD card is out, or the folder was
  moved), the run stops without touching the folder, and every change stays in the working copy until a later run
  reaches it.

The library shows a banner when something is wrong, and the folder settings show the data folder's state:

- **A grant is gone** (the folder was deleted through the system's Files app, say; see "Known limits"): "Can't
  read your BIOS folder. The copies already made still work.", "Can't read <folder>. Its games are hidden until you
  pick it again." (with **Remove folder** as well), or "GooseStation can't reach your data folder. Changes are kept
  on this device until you pick it again." Each has **Pick again**. Picking the same folder restores it; another one
  replaces it (for the data folder, through the folder settings' choice above). The app never drops a folder on its
  own, nor falls back to another place.
- **The data folder can't be reached**: "The data folder isn't reachable (…). Your changes are kept on this device and
  saved to the folder when it's back." It goes once a run reaches the folder again.
- **Changes aren't reaching the folder**: when two pushes in a row reached the folder but couldn't save every change
  to it (a file failed, or a side couldn't be listed in full), "Some changes couldn't be saved to the folder.", in
  the library and as the folder settings' data folder status. The changes stay on the device, and every push tries
  again; it goes once one saves everything. After one such push, the status says "Saving…".

### Moving Plan 1's data

Plan 1's builds kept everything in the app's external files folder,
`/sdcard/Android/data/io.github.ilyalissoboi.goosestation/files`: games in `games`, and the data root in `data`. The
app doesn't use either any more, and doesn't delete them. To keep Plan 1's data, copy the contents of `files/data`
into the new data folder **before** setup picks it, except `bios`: its images go in the BIOS folder, and the games in
a games folder. Setup then says the folder holds GooseStation data, and the first start pulls it in.

`adb` can't make this copy. The core writes its files as temporary files renamed into place, so they're mode 0600:
on the Thor, `adb shell cp` and `adb pull` of `settings.ini` and the memory cards both failed with "Permission
denied", and `run-as` can't reach external storage. Copy the files on the device with a file manager that can open
`Android/data`, or from a computer over USB. Neither way was checked for this plan.

Plan 1's `settings.ini` has no `[Android] InstallID` (and `SettingsVersion = 1`, which is upgraded to 3), so the first
start with it adapts it as a file from another install (see "Changing settings"): the renderer goes back to
`Automatic`, the Port 1 bindings are reset (each connected pad adds its own again), and the game folders are replaced
by the ones setup picked. That happens once; other settings are kept.

### Changing settings

**Settings**, in the library's top bar, opens the settings in two panels: their categories down the left, each with
its icon, and the page of the one in focus beside them. The categories are in desktop's order: **Interface**,
**Console**, **Emulation**, **BIOS**, **Graphics**, **Post-processing** (below), **Audio**, **Controllers**, **Memory
cards** (see "Memory card sync"), **Achievements** (see "RetroAchievements"), **Advanced**, **Folders** (the folder
settings above) and **Covers** (below). They open on Interface. Up and Down move through the categories, the page
beside them changing as they go; A, Enter, Right or a tap on a category go into its page, on its first row. Every
page works with a D-pad alone, as setup does: A or Enter activates, and B or Back goes back, a step at a time, then
to the page's category (as Left does, from a row that doesn't step a value), and from there to **Settings** in the
library. A long page is split into desktop's sections, each under its name in small capitals (a heading, never a stop
for the focus). The memory card editor and the sync conflicts take the whole window, and come back to the Memory
cards page.

In a window under 600 dp wide (times the font scale: the app is landscape only, so this is a split screen, or large
text on a small handheld), the categories are a list on their own, each with its summary, and a page opens over
them: Back from a page focuses its entry in the list, called the hub below. `ui/SettingsScreen.kt`'s `SettingsHub`
picks the layout, and `ui/SettingsPanels.kt` is the two panels.

- **A setting with a few values** shows its current one between two arrows: left and right step through the values,
  stopping at the first and the last, and each step is the change; a tap on an arrow steps its way. A, Enter or a tap
  on the row open its choices as a list under it, in the page: each value with its note, the current one marked and
  focused. Up and down move through the list (the focus stays in it), A picks a value and closes the list, and B,
  Back or a tap on the row close it with nothing changed; a tap elsewhere closes it and does what it would have. One
  list is open at a time. A value's own note, such as "made for NTSC-J", shows under the row while it's the current
  one.
- **A number, or a long ladder of values** (speeds, volumes, sizes, counts) looks the same: left and right step by
  the row's step and stop at its ends, a held key repeats, and A opens a list of the common values with the current
  one among them. A value off the row's steps (`EmulationSpeed = 1.33` from desktop) shows as itself ("133%"), and
  a step goes to the nearest one on the steps that way.
- **An on/off setting** is a square toggle, which A, Enter or a tap flip. Touch works too.
- **A row that does nothing as things are set is left out**, as Big Picture leaves it out: the hardware renderers'
  rows under Software, PGXP's options with PGXP off, the frame time buffer without reduced input latency, a slot's
  shared card unless its type is Shared, and so on. Turning the setting they depend on on shows them under it.
- **Hardcore mode** (`[Cheevos] ChallengeMode` while signed in) is what the core makes of it
  (`Settings::FixIncompatibleSettings`): Rewind shows disabled, "Off in hardcore mode", and skipped by the focus; a
  speed below 100% says "Runs at 100% in hardcore mode."; an overclock below 100% says "Off in hardcore mode below
  100%.". Run-ahead isn't refused.

- **The settings open whenever the folder settings could**: even when the core failed to start, or during setup's first
  pull, so the folders can still be picked again. The other pages need the core: until it has started (and its first
  catch-up pulls are done, see "The data folder and its mirror"), they're shown disabled, with "Available once
  GooseStation has started." (in the two panels, one line at the rail's foot: "The other settings are available once
  GooseStation has started."), and the settings open on Folders. While a data folder change is under way, no other
  category can be picked.
- **Settings change only from the library**, never while a game runs, so every change takes effect at the next game
  start. A game's own settings (below) are the exception: the running game's change from its menu.
- **Each change is saved at once**, to the working copy's `settings.ini`, which the core then applies
  (`System::ApplySettings`); the next push, within 2 s, takes it to the data folder. The pages use desktop's keys and
  values, so the file stays one desktop can read. Only the setting changed is written: opening a page writes nothing.
- **The choices are the core's own**: each list of names (renderers, filters, aspect ratios, card types and the rest)
  comes from the core's `Settings::Get…Name` and `Get…DisplayName` (`NativeLibrary.getSettingNames`), as desktop
  shows them. A value in `settings.ini` the core doesn't name is shown marked "(from settings.ini)", and kept until
  another is picked.
- **The defaults are the core's Android ones**, which a new `settings.ini` holds (`SettingsAccessTest` checks each
  page's against it). Big Picture's own rows differ in a few places, and the pages don't copy them: the turbo speed
  defaults to 0 (unlimited), the fast-forward volume to 100% with a maximum of 100%, the vertex cache to off, and the
  depth clear threshold is `[GPU] PGXPDepthClearThreshold` (Big Picture's row writes `PGXPDepthBuffer`).

| Page | Section | Rows (`[Section] Key`) |
| --- | --- | --- |
| Interface | | Pause on start (`[Main] StartPaused`: the game boots paused, with its menu open), pause when a controller disconnects (`PauseOnControllerDisconnection`: the running game opens its menu, as Back does, and says "<name> disconnected"), save state on exit (`SaveStateOnExit`), create save state backups (`CreateSaveStateBackups`, off on Android: saving over a slot keeps the old state as `<key>_<slot>.bak`; the resume state never has one) |
| Console | Console | Region (`[Console] Region`), 8 MB RAM (`Enable8MBRAM`), disable all enhancements (`[Main] DisableAllEnhancements`) |
| Console | CPU | Execution mode (`[CPU] ExecutionMode`), overclocking (`OverclockEnable`) and its percentage, 10–1000% by 10 (written as desktop's fraction, `OverclockNumerator`/`OverclockDenominator`, 150% as 3/2), recompiler ICache (`RecompilerICache`) |
| Console | CD-ROM | Read speed-up (`[CDROM] ReadSpeedup`: 1 "None (double speed)" to 10 "10x (20x speed)"), seek speed-up (`SeekSpeedup`: 0 "Instant", 1 "None (normal speed)", to 10x), readahead (`ReadaheadSectors`, 0 "Off" to 32 sectors), preload disc to RAM (`LoadImageToRAM`), apply image patches (`LoadImagePatches`) |
| Emulation | Speed | Emulation, fast-forward and turbo speed (`[Main] EmulationSpeed`, `FastForwardSpeed`, `TurboSpeed`: desktop's ladder, "Unlimited" (0), 10% to 1000%, written as factors such as `1.25`) |
| Emulation | Frame pacing | VSync (`[Display] VSyncMode`: Automatic, the default, On or Off; Automatic is off here, as the screen lock paces; an old `[Display] VSync` moves to it on start; off while fast-forwarding), sync to host refresh rate (`[Main] SyncToHostRefreshRate`, on by default here, turned on once in files from before (`[Android] PacingDefaultsVersion`): frames locked to the screen's refreshes, each started so it lands just before the compositor takes it, from Choreographer's refresh timeline and each present's feedback (`VK_GOOGLE_display_timing`, `EGL_ANDROID_get_frame_timestamps`); the console's frame rate is asked of the surface (`ANativeWindow_setFrameRate`); the app gives the core the screen's refresh rate with the surface), optimal frame pacing (`[Display] OptimalFramePacing`), reduce input latency (`PreFrameSleep`) and its frame time buffer (`PreFrameSleepBuffer`, 0–20 ms by 1), skip duplicate frames (`SkipPresentingDuplicateFrames`, left out with VSync On and sync to host both on) |
| Emulation | Rewind | Rewind (`[Main] RewindEnable`; "Off while run-ahead is on." with run-ahead), save frequency (`RewindFrequency`: "Every frame", 0.05 s to 60 s), save slots (`RewindSaveSlots`, 1 to 10000, with the core's estimate under it: "Goes back up to 100.0 s, using up to … MB of memory and … MB of video memory.") |
| Emulation | Run-ahead | Run-ahead (`[Main] RunaheadFrameCount`, "Off" to 10 frames) |
| Graphics | Rendering | Renderer (`[GPU] Renderer`: Automatic, Vulkan, OpenGL, Software; noted "Vulkan where it works well, else OpenGL ES" and "OpenGL ES"), internal resolution (`ResolutionScale`, "Match the screen" (0), "1x (native)", to 16x), downsampling (`DownsampleMode`) and, for Box, its scale (`DownsampleScale`), multisampling (`Multisamples` with `PerSampleShading`: Off, 2x/4x/8x MSAA, 2x/4x/8x SSAA; the device's maximum applies), use a GPU thread (`UseGPUThread`, on by default: the device and its work on a thread of their own, at most a frame behind), threaded presentation (`ThreadedPresentation`, Vulkan and Automatic, hidden while the GPU thread is on), threaded rendering (`UseThread`, Software) |
| Graphics | Enhancements | Texture and sprite texture filtering (`TextureFilter`, `SpriteTextureFilter`: unset, the texture filter's), true colour (`TrueColor`) with debanding (`Debanding`) or else scaled dithering and accurate blending (`ScaledDithering`, `AccurateBlending`), widescreen rendering (`WidescreenHack`), round upscaled texture coordinates (`ForceRoundTextureCoordinates`, above 1x), line detection (`LineDetectMode`), force NTSC timings (`ForceNTSCTimings`), disable interlacing (`DisableInterlacing`), FMV chroma smoothing (`ChromaSmoothing24Bit`), software renderer for readbacks (`UseSoftwareRendererForReadbacks`), use old MDEC routines (`[Hacks] UseOldMDECRoutines`) |
| Graphics | PGXP | Geometry correction (`[GPU] PGXPEnable`), then perspective-correct textures and colours (`PGXPTextureCorrection`, `PGXPColorCorrection`), culling correction (`PGXPCulling`), preserve projection precision (`PGXPPreserveProjFP`), depth buffer (`PGXPDepthBuffer`) and its clear threshold (`PGXPDepthClearThreshold`, 0–4096 by 10), CPU mode (`PGXPCPU`), vertex cache (`PGXPVertexCache`), disable on 2D polygons (`PGXPDisableOn2DPolygons`), geometry tolerance (`PGXPTolerance`: "Off" (-1), 0 to 100 px by 0.25) |
| Graphics | Display | Aspect ratio (`[Display] AspectRatio`, every name the core has, Custom with its width and height, `CustomAspectRatioNumerator`/`Denominator`), deinterlacing (`DeinterlacingMode`), crop (`CropMode`), scaling (`Scaling`), screen position (`Alignment`), rotation (`Rotation`), stretch vertically (`StretchVertically`), force 4:3 for FMVs (`Force4_3For24Bit`) |
| Graphics | On-screen display | Show messages (`[Display] ShowOSDMessages`: the core's messages, which reach the app's message layer only while it's on; the app's own still show), show FPS, speed, resolution, CPU usage, GPU usage, GPU statistics, latency, frame times and controller input (`ShowFPS`, `ShowSpeed`, `ShowResolution`, `ShowCPU`, `ShowGPU`, `ShowGPUStatistics`, `ShowLatencyStatistics`, `ShowFrameTimes`, `ShowInputs`), statistics size (`OSDScale`, 25–500%: the core's statistics, not the app's messages) |
| Graphics | Screenshots | Size (`[Display] ScreenshotMode`), format (`ScreenshotFormat`), quality (`ScreenshotQuality`, 1–100%) |
| Graphics | Texture replacement | With a hardware renderer, the texture cache (`[GPU] EnableTextureCache`) and, with it on, texture replacements (`[TextureReplacements] EnableTextureReplacements`, from the data folder's `textures/<serial>/`, read in place); VRAM write replacements (`EnableVRAMWriteReplacements`, from the same folder); preloading (`PreloadTextures`, with either replacement switch on, held within the replacement memory); with the cache on, dumping textures (`DumpTextures`, to the app's storage, sent to the data folder's `textures/<serial>/dumps/`) |
| Graphics | Texture cache limits | With the cache on: replacement memory (`[TextureReplacements] MaxReplacementCacheVRAMUsage`, 64–4096 MB by 64, 256 on Android), hash cache memory (`MaxHashCacheVRAMUsageMB`, 64–4096 MB, 512 on Android), hash cache entries (`MaxHashCacheEntries`, 100–10000 by 100, 1200) |
| Audio | Volume | Output volume (`[Audio] OutputVolume`, 0–200%), fast-forward volume (`FastForwardVolume`, 0–100%), mute (`OutputMuted`), mute CD audio (`[CDROM] MuteCDAudio`) |
| Audio | Output | Stretch mode (`[Audio] StretchMode`), buffer size (`BufferMS`, 10–500 ms, 100 on Android), minimal output latency (`OutputLatencyMinimal`) or else output latency (`OutputLatencyMS`, 1–500 ms) |
| Memory cards | Cards | After Manage cards and sync: card 1 and card 2 type (`[MemoryCards] Card1Type`, `Card2Type`), each Shared slot's card (`Card1Path`, `Card2Path`: "shared_card_<n>.mcd (the default)" (empty, as no key is), then the memory card folder's `.mcd` files), one card for all discs of a game (`UsePlaylistTitle`) |
| Achievements | | After live indicators: encore mode (`[Cheevos] EncoreMode`), spectator mode (`SpectatorMode`), test unofficial achievements (`UnofficialTestMode`), and while messages show, unlock and leaderboard message time (`NotificationsDuration`, `LeaderboardsDuration`, 3–30 s; the unlock card lasts that long) |
| Advanced | Logging | Log level (`[Logging] LogLevel`, the core's levels, Information by default; logcat gets the core's messages at that level), log to file (`LogToFile`: `goosestation.log` in the data folder, and the last run's as `goosestation-previous.log`, below) |
| Advanced | Save states | Save state compression (`[Main] SaveStateCompression`, Zstandard (Default) by default), load devices from save states (`LoadDevicesFromSaveStates`) |
| Advanced | CD-ROM | CD-ROM region check (`[CDROM] RegionCheck`), allow booting without an SBI file (`AllowBootingWithoutSBIFile`: the core's question about it is answered yes on Android) |
| Advanced | CPU | Recompiler memory exceptions (`[CPU] RecompilerMemoryExceptions`), block linking (`RecompilerBlockLinking`), fast memory access (`FastmemMode`, MMap by default; disabled, "This device's memory pages are too large for it.", where the host turns it off) |
| BIOS | | NTSC-U (Americas), NTSC-J (Japan), PAL (Europe) (`[BIOS] PathNTSCU`, `PathNTSCJ`, `PathPAL`): "Automatic: <the image the core picks>" (no key, the default), or "Automatic: none found"; then each image copied from the BIOS folder, by its description, noted "made for <region>" when it's for another region. Fast boot (skip the BIOS intro) (`[BIOS] PatchFastBoot`, on on Android) |

The internal resolution's note, for any value but 1x, says "Higher is sharper and slower. Match the screen picks the
highest that fits." The BIOS page ends with "The images come from your BIOS folder. Change it, or rescan it, in
Folders." A region whose image the BIOS folder no longer has, after a **Change**, a **Rescan**, a re-pick or setup's
import, goes back to Automatic: its key is deleted, with no prompt (`Back to Automatic, as the BIOS folder no longer
has their image: [NtscU, Pal]`, say, in the log). After setup that waits until the core has started, since only
the core reads and writes `settings.ini`. Controllers is under "Controllers" below.

A new `settings.ini` from the core holds a custom aspect ratio of 4:3 (`CustomAspectRatioNumerator = 4`,
`CustomAspectRatioDenominator = 3`). A file from desktop can still hold a term of 0: the page shows the 1 the core takes
it as.

**Log to file** writes the core's log to `goosestation.log` in the working copy, as desktop writes it in its data
folder. While it's on, the core names the log, and the log the last run left, as files of the data folder's layout,
so the mirror copies both to the data folder with its pushes (after a game, and on leaving the app). They're only
ever sent: a pull never takes the folder's over them, since desktop sharing the folder (and `settings.ini`'s Log to
file) writes a `goosestation.log` of its own there, and the core holds this one open. At each start,
before the core opens the log, the host renames the last run's `goosestation.log` to `goosestation-previous.log`, so
the log of a run that crashed still reaches the data folder. Off, both stay on the device, as before. Leaving the
Advanced page has the mirror take the change.

**Every other setting** is changed by editing `settings.ini` in the data folder, on the device or from a computer:
developer tools (wireframe, the GPU's debug and disable switches, VRAM write dumps, `[Hacks]` but old MDEC routines,
TTY logging, `[PCDrv]`, the display offsets, the log filter, desktop's other Advanced tweaks), input profiles, cheats (patch codes cover them), and the
hotkeys the Controllers page leaves out (see "Controllers").
Then switch to the app, or reopen it: the pull on coming back copies the file in, and the core reloads it, then scans
the library again. While the app stays in front, the next push (within 2 s) also notices the change and copies it in.
Edit the file the app wrote, so it keeps its `[Android] InstallID` (see below). For example, to turn on the GPU's
wireframe view:

```bash
adb pull /sdcard/GooseStation/data/settings.ini /tmp/settings.ini
# In /tmp/settings.ini: under [GPU], WireframeMode = OverlayWireframe.
adb push /tmp/settings.ini /sdcard/GooseStation/data/settings.ini
adb shell input keyevent KEYCODE_HOME
adb shell am start -n io.github.ilyalissoboi.goosestation.debug/io.github.ilyalissoboi.goosestation.MainActivity
```

- `[Main] SettingsVersion = 3` must be there, or the core resets the file to its defaults. Desktop and Android use
  the same version (`Settings::SETTINGS_VERSION`), and Android upgrades Plan 1's version 1 files.
- Keep `[Android] InstallID`. A file without this install's ID is taken as one from another install, and its
  device-specific keys are rewritten, `Renderer` among them.
- Every setting the file leaves out takes its default.
- **A `settings.ini` from another install** (desktop, another device, or a reinstall, which gets a new ID) is
  adapted the first time this install reads it. The file records the install it was last adapted for in
  `[Android] InstallID`; when that isn't this install's, the device-specific keys are rewritten: the renderer goes back
  to `Automatic`; `[GameList]` paths are replaced by the games folders; the BIOS image choices are dropped, and the
  BIOS search folder is the app's copy folder; the input sources, Port 1 bindings and hotkeys are reset to their
  defaults, and `[Android] ControllerDescriptors` is deleted, so every controller is new here and adds its own
  bindings; and any folder outside the data folder (an absolute path elsewhere, or a Windows path such as
  `C:\Users\…\memcards`) is set back to its default under the data folder. Everything else, such as the OSD or
  enhancement settings, is kept. The adapted file is saved with this install's ID, and goes back to the data folder
  with the next push.
- `[GPU] Renderer` is `Automatic` (the default), `Vulkan`, `OpenGL` or `Software`. On Android, `Automatic` prefers
  Vulkan, as on Linux: `VulkanDevice::IsSuitableDefaultRenderer()` takes the first Vulkan GPU unless it's a software
  one (its name starts with `llvmpipe` or `SwiftShader`) or an Intel one, and OpenGL ES otherwise. `Vulkan` and
  `OpenGL` (OpenGL ES on Android) force one. If the device is created but the hardware renderer fails, the core
  falls back to its software renderer.
- **If the Vulkan device can't be created**, with `Vulkan`, or `Automatic` where it means Vulkan, the game boots on
  OpenGL ES instead, straight away. The log has `Vulkan didn't start (…), using OpenGL ES until the app restarts.`,
  the OSD says "Vulkan didn't start on this device, so GooseStation is using OpenGL ES.", and the Graphics page's
  Renderer row says "Vulkan didn't start on this device, so games use OpenGL ES until the app restarts." That lasts
  for the rest of the process: later hardware-renderer games go straight to OpenGL ES, and a settings reload doesn't
  switch back. `settings.ini` keeps the choice the user made, so the next start of the app tries Vulkan again, once.
  The device's API changes, not the renderer: `Software` stays the software renderer, on an OpenGL ES device for that
  game (a later `Software` game tries Vulkan for its device again).
- **To test the fallback**, `adb shell setprop debug.goosestation.fail_vulkan 1` makes the next Vulkan device fail
  (`Failing the Vulkan device for testing (debug.goosestation.fail_vulkan).`), as long as Vulkan hasn't failed yet in
  this process. Set it before starting a game, since any Vulkan device created while it's set fails, and set it back
  with `adb shell setprop debug.goosestation.fail_vulkan 0`. Only `adb shell` can set `debug.` properties.
- `ShowFPS`, `ShowSpeed` and `ShowCPU` turn on the OSD's frame rates (`G:` game, `V:` video), speed and frame times.
  With the default CPU settings, `ShowCPU` adds a `CPU[I]` line when the CPU falls back to the interpreter, and none
  on the recompiler.
- The Port 1 bindings live in this file too, with `[Android] ControllerDescriptors` (see "Controllers"). Leaving
  them out is fine: each controller adds its default bindings the first time it's seen.

### Post-processing

**Post-processing**, after Graphics in the settings' categories, edits the core's two shader chains, as Qt's two tabs do, one at a
time: its **Chain** switch, first, picks **Display** (`[PostProcessing]`, over the picture at the screen's resolution)
or **Internal** (`[InternalPostProcessing]`, at the internal resolution, before the picture is scaled), with a line
saying which is which, and opens on Display each time. Under it, the chosen chain's **On** switch (`Enabled`), its
stages in order ("1. crt-lottes", with the shader's kind and how many options it has), and **Add a shader**; both
chains stay in the files as desktop has them. Every edit is the core's own `PostProcessing::Config` call on `settings.ini`, so the keys are
desktop's: `StageCount`, and `[PostProcessing/Stage1] ShaderName` with the stage's options beside it.

- **Add a shader** opens the **shader browser**: a search field, then the shaders that work here by folder, each with
  its kind: the APK's (the repository's `data/resources/shaders`), the data folder's `shaders/` and the app's own
  packs (below), as desktop finds them (`.glsl` files, a `dolphinfx/` one being kind dolphinfx; ReShade's `.fx` under
  `shaders/reshade/Shaders`, shown under `reshade/`). Folders come first, then shaders; A opens a folder or adds a
  shader as the chain's last stage, and the focus goes to it. B clears a search, then goes up a folder (an "Up to …"
  row does too), then closes. The search, typed with Android's keyboard (A on the field opens it), lists every shader
  whose path holds the text, ignoring case, with its folder beside it. The browser opens on the folder of the last
  shader added (this device's own preference), or the nearest folder still there; its rows are a lazy list, so a
  pack's thousands of presets cost nothing until they show. A shader whose metadata doesn't load isn't offered.
  **Slang presets** (RetroArch's `.slangp`, run by librashader, which the APK carries) are listed by their path with
  the extension (`shaders_slang/crt/crt-royale.slangp`, kind Slang), never loaded to list them; one that doesn't load
  says why when it's added. Each slang preset's row also says how heavy it's likely to be ("Slang · light", heavy or
  very heavy), estimated from its passes and the pixels they draw, never by running it. A slang stage's options are
  the preset's parameters, and it shades the game's picture at the console's resolution (320×240, say), drawing the
  result where the picture sits, or, for a **bezel**, over the whole screen (below). A stage's name is looked up in the
  data folder's `shaders/` first, then in the app's packs.
- **Bezels**: a slang preset in a `bezel` folder (as libretro's pack keeps them) draws over the whole screen, placing
  the game with its own parameters and filling the side bars with its frame or room, while the game's picture is 4:3
  (within 5%); otherwise it draws into the picture as other stages do. A slang stage's page starts with **Draw over
  the whole screen** (the stage's `WholeScreen` key), on by itself for a bezel, to turn it off or to let another
  preset do the same. Stages after a bezel work on the whole screen it drew. While the chain in effect has such a
  stage, Graphics' Scaling, Screen position and Stretch vertically rows say they apply only to games of other shapes.
- **Download shader packs**, after the chain, opens a panel over the page: the four packs of the core's table (libretro's
  slang shaders, Retro Crisis GDV-NTSC, satpixie CRT and lola-retro), each with its state ("Not installed",
  "Installed …", "Update available: … → …", "Incomplete: install it again"), what it is, its licence and its size,
  under "Third-party content under its own licences.". Their versions are checked against GitHub when it opens
  (until a check works: offline, an installed pack says "couldn't check for updates" and can still be removed). A on a
  pack shows Install, Update or Remove under it (Remove asks first, in the panel; removing libretro's warns when Retro
  Crisis stays). While a job runs its step and a progress bar show ("Downloading libretro slang shaders… 45%"; a
  download whose size GitHub doesn't give moves along the bar as it comes), with Cancel, and the packs say they're
  busy. B closes the panel; the job is the app's, so it goes on, its step shown on the Download shader packs row, and
  the pages read their shaders again when it ends. The
  core does the work, as desktop's does: dependencies first (Retro Crisis brings libretro's), the archive **streamed
  to a file** through HttpBridge (never held in memory), checked, the previous version's files removed, extracted with
  the path hardening and size caps, and a marker (`.shaderpacks/<id>.json`) listing exactly the files written.
  **Packs live in the app's own storage** (`files/shaderpacks`), never in the data folder: they're not mirrored, and
  "use the folder's data" doesn't touch them. Each device has its own.
- **The mirror leaves a desktop's packs out**: at each run it reads the data folder's `shaders/.shaderpacks/*.json`
  (through the core's marker parser), and neither those markers nor any file they list is copied either way; copies
  an earlier build pulled in are dropped from the working copy. The player's own shaders beside a pack's are mirrored
  as before.
- **Favourites**, under the Display chain (the Internal chain has none), are saved display chains, shared with
  desktop through the data folder: each is a file of its own, `postprocessing/<name>.ini`, holding the chain as
  `settings.ini` does (`[PostProcessing]` with `Enabled` on, and its `[PostProcessing/StageN]` sections), and their
  order is `settings.ini`'s `[PostProcessingFavourites] Order` (a file copied in by hand goes after the ordered ones).
  Each shows numbered in order ("1. CRT royale + border") with its shaders, or "Not installed: …" naming those this
  install hasn't got (it applies anyway, and the stage then says it isn't found, as any such stage does). **Save as
  favourite**, after them ("No favourites yet: save the current chain as one." while there are none), asks a name in
  a panel: a name already taken, ignoring case, asks "A favourite named … already exists. Replace it?" (it keeps its
  place), and a name the core refuses (empty, a leading dot, or `/ \ : * ? " < > |`) says why in the form. A on a
  favourite opens its panel: **Apply** (first, focused; over a chain with shaders it asks "Apply …? It replaces the
  2 shaders in the chain."), **Rename…**, **Move up**, **Move down** and **Delete** (asking first). Questions take the
  panel's place with Cancel focused; B drops a question, then closes the panel, back to its row. On a game's page,
  saving takes the chain the game runs (its own, or the global one), and applying gives the game its own display
  chain. The core's `PostProcessing::Favourites` does the work, as on desktop.
- **The favourite hotkeys**, **Next Post-Processing Favourite** and **Previous Post-Processing Favourite**, are core
  hotkeys, so the hotkeys page offers them as Select chords (see "Controllers"). In a game they replace the display
  chain with the next or previous favourite, wrapping, saying "Post-processing: <name>." ("No post-processing
  favourites are saved." without any). They write where the running chain is: the game's file when it has a display
  chain of its own, else `settings.ini`, so the pages show what's on screen. The one after is the next after the last
  one a hotkey applied while the chain still equals it, else after the first the chain equals, else the first.
- **A stage's page** has **Move up**, **Move down** and **Remove** (no question, as desktop), then the shader's
  options, as desktop builds them from its metadata: an on/off option is a switch, an option with named values a
  choice, and a number a row per component ("Tint (Red)", "Tint (Green)"…), stepping by the shader's step (a
  hundredth of its range without one) and listing its minimum, default, maximum and the quarters between. An option
  with no name is hidden, as desktop hides it, and the shader's categories are the page's sections. A value off the
  steps shows as itself. The core writes each value, in its own format.
- **Reload shaders** shows in a running game's own settings (the global pages are locked while a game runs): the core
  reads the chains' shader files again, saying "Post-processing shaders reloaded.". Each game's boot loads them anyway.
- **What runs**, checked on the emulators (padtest at 1280×960, each shader alone):

| Shaders | Vulkan | OpenGL ES |
| --- | --- | --- |
| GLSL (`shaders/*.glsl`) | all run | all run |
| "dolphinfx" (`shaders/dolphinfx/**/*.glsl`, loaded as GLSL: this core has no loader of their own) | all run | all run |
| ReShade (`shaders/reshade/Shaders/**/*.fx`) | all run but `crt/crt-hyllian-sinc` | none compile |
| Slang presets (libretro's `crt-royale`, `crt-geom`, `crt-guest-advanced`, `ntsc-256px-svideo`; 2026-11-07) | all run | all run |

  So under OpenGL ES (the renderer, a game's own on its pages, or Vulkan having failed) no ReShade shader is offered, and a ReShade stage
  already in the chain (from desktop, say) says "Doesn't run with OpenGL ES: post-processing stays off while it's in
  the chain.": the core turns the whole chain off with "Failed to compile post-processing shader …". A stage whose
  shader this install hasn't got says "Not found in this install's shaders: …" in the same way. Both can still be
  moved and removed. On the emulator's GPU the slowest shader took 2.2 ms a frame (`edge-smoothing/super-xbr`); under
  SwiftShader, a CPU renderer, `crt-lottes` halved the frame rate. On the AYN Thor every shader keeps the full frame rate
  (see "Post-processing on the Thor" under its results).
- **For a game**, each chain is the game's own or the global one, as the core takes it: the game's file's chain
  applies, whole, only while the file sets that chain's `Enabled`. Its On row is "Use global (On)", On and Off.
  Picking On or Off gives the game its own chain: a copy of the global one, unless the file already has stages of its
  own (as Qt can leave a file). "Use global" deletes the game's chain (`Enabled`, `StageCount`, the stages), asking
  first when it has shaders ("Use the global Display chain? This game's 3 shaders are removed."). While a chain is the
  global one, its stages show dimmed, saying "The global chain: pick On or Off to give this game its own." The hub
  counts each chain the game sets as one. Desktop's Copy global settings doesn't copy the chains, and neither does
  this app's.

### A game's saves

**X** on a focused game in the library opens its **Saves** page; a long press, by touch, offers **Saves** and **Game
settings** (a game without a key opens Saves straight away). The library's foot says "A Play · X Saves · Y Game
settings". The page, in the app's window, has the game's title over "Saves", then the in-game Load panel's two tabs
(L1 and R1) and rows: **This game**, the resume state, slots 1 to 10 and Other saves, and **Shared**, desktop's
shared slots, each naming the game it holds. The page scrolls as one, with `KeyHints` "A Start · X Delete · L1 R1
Switch · B Back" at its foot. The first save is focused; with none, it says "No saves yet for this game.", and a
game without a key opens on Shared, its This game tab saying "This game can't keep save states of its own."

- **A** starts the game from that save, on the disc it was made on, as Resume does from the resume state. A shared
  slot starts the game it holds, which may be another; one the library doesn't have says which game it needs ("Shared
  slot 3 needs Crash Bandicoot (SCUS-94900), which isn't in your library."). When hardcore mode would start, no save
  can start the game: "Loading a state is off in hardcore mode".
- **X** (a long press, by touch) asks before deleting the save, in a panel over the page: Delete and Cancel, Cancel
  focused. It works in hardcore mode too, where the in-game Load panel stays closed. The focus goes to the next save.
- **B** goes back to the library, focusing the game's tile.

### Settings for each game

A game can have settings of its own, over the global ones, as on desktop. They open from its tile: **Y** on a focused
game in the library (or Game settings in its long press's choice, by touch), which the library's foot says ("A Play ·
X Saves · Y Game settings"); and, for the
running game, from **Settings** in its in-game menu (after Achievements). The library's opens only as the global
pages do, with no game under way; a file with no key (a PSF) has none, and its menu's Settings says so.

- **The hub** says "Game settings" under the game's title, its serial and region, and what its file sets ("3 settings
  of its own, and 4 this app doesn't show", or "No settings of its own"): the keys no page shows are desktop's own,
  or its bindings. Then its pages, in desktop's order, each saying how many it sets: **Console**, **Emulation**,
  **Graphics** (the on-screen display too, as on Qt), **Post-processing** (each chain as a whole, below), **Audio**,
  **Controllers**, **Memory cards** (the card types and shared cards; one card for all discs stays global),
  **Achievements** (the switches and the messages' times), **Advanced** (all but logging, which desktop's Copy keeps
  global). Interface, BIOS, Folders and the memory card editor are global only, and the in-game Settings never
  reaches them, nor any global page.
- **Copy global settings** and **Clear settings** each ask first, in a panel over the hub, Cancel focused. Copy is
  desktop's: the global settings as `Settings::Save(si, true)` writes them, over the game's own (so it leaves out what
  desktop keeps global: the on-screen display, the Interface rows, logging). Clear is Big Picture's: the game's file
  goes, with the keys this app doesn't show. In a running game in hardcore mode both wait until it stops (they
  rewrite `[Cheevos]`, whose Encore, Spectator and Unofficial modes would end it), saying so.
- **Every row can use the global setting**: a choice's first value is "Use global (<the global value>)", an on/off
  row is a choice of "Use global (On)", On and Off, and a number steps from the global value (Right from "Use global"
  makes the global value the game's own; Left from the lowest value goes back). Choosing "Use global" deletes the key;
  a file left empty is deleted, and the next push deletes it in the data folder too. A row the game sets says **Set
  for this game**, even when its value is the global one: it no longer follows it. A row of several keys (overclocking,
  multisampling, the unlock and leaderboard messages) uses the global setting as a whole.
- **In the running game** each change is saved and applied straight away (`System::ReloadGameSettings`). Region,
  8 MB RAM, Preload disc to RAM and Apply image patches say "Applies when the game next starts."; hardcore mode says
  "Turning it on applies when the game next starts." (turning it off is at once); and while hardcore mode is on,
  Encore, Spectator and Test unofficial achievements are disabled ("Change it before the game starts: now it would
  end hardcore mode."), since the core restarts the client for them. B from the hub goes back to the menu, on its
  Settings row; Mode resumes the game from anywhere in them.
- **The file** is `gamesettings/<key>.ini`, as desktop finds it for the game's key (`System::GetGameSettingsPath`):
  for a disc set the database knows, its first serial, shared with desktop. For an M3U or a name group the database
  doesn't know as a set, Android loads the key's file for every disc of the tile (`System::SetGameSettingsSerial`,
  Android only), as the tile keeps its saves under one key; desktop reading the same data folder applies it to that
  disc only, as it would anyway. A file desktop made under another disc's serial of such a group is left alone, and
  isn't read here.
- **Controllers for a game**: multitap, each port its multitap offers, with its type and the type's settings. The
  bindings stay global ("Bindings are the global ones: Settings → Controllers."). Android writes `[ControllerPorts]
  UseGameSettingsForController = true` while the game sets any of these, with only these keys, and deletes it once it
  sets none; the core reads a game's controller keys only with it, so the page does too.
- **What Android ignores in a desktop game file**, in memory only (the file is never rewritten by this, so desktop
  keeps them; the adapted copy is never saved): its `[PadN]` bindings and macros (a desktop file with per-game controllers holds desktop's whole
  bindings, `SDL-0/…`), `[InputSources]`, `[Hotkeys]`, a renderer Android doesn't have, BIOS names its BIOS folder
  hasn't, the BIOS search folder and an absolute memory card folder. The type and the type's settings still apply.
  A file naming desktop's input profile (`InputProfileName`) uses the global controllers here: its Controllers page
  says so and can't be changed, since writing `UseGameSettingsForController` would take desktop off the profile.

### Controllers

Each controller is on a port: Port 1 unless it's been put on another. The core knows each one as `Android-<n>`, and
its port's `[PadN]` bindings name it that way (`Cross = Android-0/Button96`, one entry per controller, as each binding
is a list). `[Android]` in `settings.ini` keeps three lists, one line per controller in the same order, whose position
is `<n>`: `ControllerDescriptors` (Android's input device descriptors), `ControllerPorts` (each one's `[PadN]` number,
1 to 8) and `ControllerRumble` (its rumble strength, 0 to 100). A missing entry is Port 1 and 100%. So a controller
keeps its number, port, strength and bindings across restarts, whatever order the controllers connect in. Desktop
ignores `[Android]`, as before.

- **The first time a controller is seen**, its descriptor is added to the list, and its default bindings to its
  port's: the log has `'<name>' is a new controller, Android-<n>.` and `Added 24 bindings for Android-<n> to Port 1.`
  A controller seen before gets nothing added, so a binding removed from it stays removed. The exception is one with
  no binding at all on its port (a `settings.ini` restored from an older copy, say): it gets its defaults again when
  it connects, and after a settings reload.
- **Two identical controllers that Android gives the same descriptor** are one controller to the app: they share a
  mapping and a port, and the Controllers page lists them once.
- **Controllers that share a name but not a descriptor** (two DualShock 4s, say) are numbered on the Controllers page
  by their place in the list, plus one: "Wireless Controller (1)", "Wireless Controller (2)". The numbers stay the
  same from one run to the next. A controller whose name no other connected one has is shown by its name alone.

**Settings** → **Controllers** opens on the hub:

- First, a card: "Back, the Mode (Home or Guide) button, or holding Select + Start for a second pauses the game and
  opens the menu. These buttons always do this, whatever is mapped to them."
- **Controllers**: each connected controller's port, a row named after it ("Connect a controller to set it up." with
  none). The ports offered, in desktop's order (a port's slots together), are Port 1 and Port 2, and, for a port that has multitap in `settings.ini` or in any game's
  file (`gamesettings/*.ini`, `[ControllerPorts] MultitapMode`), its four slots instead: Port 1A to 1D, Port 2A to 2D.
  A controller on a port nothing offers any more (multitap turned off everywhere) shows it as itself, "No game uses
  this port". Moving a controller moves its own `Android-<n>` entries from the old `[PadN]`'s keys to the new one's
  (macro triggers too); other sources' entries in those keys, a desktop's `SDL-0/…` say, stay where they are, in
  order. The new port's type then gets its defaults for each input the controller has none for. The port is global,
  never a game's. Under it, **Rumble strength** (0 to 100% by 10%), or "<name> has no motors Android can drive, so it
  doesn't rumble."
- **Ports**: **Multitap** (`[ControllerPorts] MultitapMode`, the core's modes), then a row per port offered, with its
  type and the controllers on it ("Analog Controller (DualShock) · Wireless Controller"), which opens its page.
- **Touch controls**: when the on-screen touch controls show, their **Size** and **Opacity**, and **Vibration** (see
  "Touch controls" below).
- **Hotkeys**, which opens the hotkeys page.
- Back from a port's page, or the hotkeys, focuses its row on the hub, and Back from the hub leaves the page.

**A port's page** (titled with its port, "Port 1" or "Port 1A"):

- **Controller type** (`[PadN] Type`): the core's types but those that need a pointer Android hasn't got (the GunCon,
  the Justifier and the mouse). A type a file names that the page doesn't offer (a desktop's GunCon) shows as itself,
  "(from settings.ini)", until another is picked. Picking a type gives each controller on the port that type's
  default bindings for each input it has none for: the bindings are kept for each type, as its inputs' keys, so a
  remapped Cross stays remapped from Analog to Digital and back, and a NeGcon's steering gets a default the first
  time. Not Connected (`None`) shows its type row and nothing else.
- **Settings**: the type's own (`Controller::ControllerInfo::settings`), as the core describes them: a switch for an
  on/off one, a list for one of a few options, and a number for the rest, stepped by the core's step and shown through
  its format ("25%" for a deadzone of `0.25`). The core's description is each row's note. A value desktop wrote off
  the steps shows as itself.
- **Bindings**: those of a controller on the port, as the rest of this section describes, with a **Controller** row
  when there's more than one on it. With none: "No controller is on Port 2. Pick Port 2 for one on the Controllers
  page." Then "Each controller on Port 1 keeps its own bindings." On a digital pad or DualShock each input shows as its
  PlayStation button: the face buttons as their symbols in their colours, the D-pad, the sticks with their direction,
  the shoulder buttons, Select and Start; screen readers say its name. Other types keep the names. Each row has the
  binding's name: `A`, `B`, `X`, `Y`, `L1`, `Start`, `D-pad up`, `Left stick left`, `Brake (left trigger)`, `Button
  1`, `Key <n>` for any other key, or `Not set`. Picking another controller shows "Reading <name>'s bindings…" in their
  place until its own are read.
- **Macros**: Macro 1 to 4, each with the inputs it presses ("Cross & Circle", or "Not set"), which opens its page.
- **Reset to defaults**, at the end, drops all of the controller's bindings on the port and its hotkeys, and adds its
  defaults again.

**A macro's page** ("Macro 1 · Port 1"): its **Trigger**, the controller's own binding for `[PadN] MacroK`, captured,
cleared and undone as a binding is; **Presses**, a switch for each of the type's inputs (`MacroKBinds`, written as
desktop writes it, "Cross & Circle" in the type's order, the key deleted when there are none; a name the type hasn't
got, from another type, is kept); and **Repeat**: **Repeats** (`MacroKFrequency`, "Doesn't repeat" or every 1 to 60
frames, how often a held macro lets go of its inputs and presses them again) and **Press to toggle**
(`MacroKToggle`). With no controller on the port, the presses and repeat can still be set.

On a binding, a macro trigger or a hotkey:

- A on a row asks for the input: "Press the new button for <input>… Back cancels (5)", counting down. The controller's
  next press, or a stick or trigger pushed past halfway, becomes that row's binding for this controller only; the other
  controllers' entries in the key stay. A button already held when it starts isn't taken, nor is an axis until it has
  been near rest (within a quarter): during the capture, or as the pad last reported it before the capture began. The
  app remembers each pad's latest axis values from every motion it sends, passed to the core or not, and sends them as
  the capture starts, so a quick flick of a centred stick is taken on its first push. A pad that hasn't sent any motion
  since it connected has no known values: its axes must come back to rest first, and so must a trigger resting at −1 or
  a stick still held. Left alone, the capture ends after 5 s with the binding unchanged. Back (the system's Back key or
  gesture) cancels it; B is captured like any other button.
- **Clear**, at the end of each row (Right reaches it), removes this controller's binding for it. Once a capture
  lands, **Undo** takes Clear's place on that row and puts back the binding the capture replaced, until the focus
  leaves the row. Once pressed it reads **Undone**, and does nothing until the focus has left the row, so a second
  press doesn't clear what it put back. **Reset to defaults**, at the end, drops all of this controller's bindings and adds its defaults
  again.
- **The menu's triggers can't be remapped.** Back and Mode can't be bound: Back never reaches the core, and the core
  refuses Mode, so a capture never sees either. Select and Start can be bound to anything, but the controller's own
  Select and Start keys, held together, open the menu whatever they're mapped to (see "The in-game menu").
- **The menu's triggers can't be remapped.** Back and Mode can't be bound: Back never reaches the core, and the core
  refuses Mode, so a capture never sees either. Select and Start can be bound to anything, but the controller's own
  Select and Start keys, held together, open the menu whatever they're mapped to (see "The in-game menu").

**The hotkeys page** has the **Controller** row (any connected controller), "Hold Select and press the button you set.
They work while a game runs.", then the core's hotkeys under its categories and names, in its order (General, System,
Graphics, Audio, Save States, Controller): fast forward and turbo, rewind, the speeds, the renderer, PGXP, the
resolution, widescreen, the on-screen display, rotation, mute and volume, the save states, and so on. Left out: Change
disc and Reset (the in-game menu has them, with their questions), Toggle pause (not on Android: it would pause with no
menu), and the per-slot and global save state hotkeys (the app's slots are each game's; the selected slot's do the
same). Each is Select held with a button: A on a row asks "Hold Select and press a button for <hotkey>… Back cancels
(5)" and takes the next button but Select and Start; its value then reads "Select + X". Each controller has its own, in
`[Hotkeys]`, as the core's chord bindings (`Android-0/Button109 & Android-0/Button99`). They work while a game runs and
the menu is closed. A chord's keys don't reach the game: when one completes, the core lets go of the pad buttons on
its keys in the same pass (`InputManager::ProcessEvent`, on Android only), so the game sees neither Select nor the
button. **Toggle Analog Mode** (the app's own, pressing the DualShock's Analog button) is offered for a controller on a
port whose type has the button, and presses the Analog button of the port whose controller fired it. An "Analog
Toggle" binding from before (`[Pad1] Analog`) becomes it, with Select, the first time the settings are read.

- **The save state hotkeys go through the app**: on Android the core's own are compiled out, and the app's save
  them, load them and pick the slot the in-game menu's way, under the game's key, so the states keep their pictures
  and the resume rules. **Save To Selected Slot** and **Load From Selected Slot** use the slot last saved to or loaded
  from (slot 1 before any), and say "Saved to slot 4" or "Loaded slot 4"; **Select Previous/Next Save Slot** step
  through 1 to 10, wrapping, "Slot 5 selected"; **Save State and Select Next Slot** saves, then selects the next;
  **Undo Load State** says "Undid the last load" or "No load to undo". Load and Undo Load State in hardcore mode say
  "Loading a state is off in hardcore mode", and a game without a key "This game can't keep save states". None opens
  the menu. The core's own per-slot and global-slot hotkeys (Load Game State 1…, Save Global State 1…) aren't built
  on Android, so a binding to them from a desktop `settings.ini` does nothing: they'd save under the disc's serial.
- **Select on a controller with a hotkey** is held back from the game until it's known not to start a chord: it goes
  to the game when it's let go (held down 100 ms, as a tap), together with the next button pressed (in one batch, so
  the core's chord fires and the game sees neither), or once held for 500 ms, for a game that wants Select held (a map,
  say). A chord pressed after that still fires, but the game has seen Select by then. Select and Start held for the
  menu never reach the game. A controller with no hotkey sends Select as it comes.


**A controller on a port the game doesn't use** drives nothing: a port whose type is Not Connected, or a multitap slot
while the game has no multitap on that port (multitap on in another game's file, say). As the game starts, each such
controller is told: "Wireless Controller is on Port 1C, which this game doesn't use." What counts is the core's own
setup for the game (`g_settings.controller_types` and `multitap_mode`).

**Rumble** goes to a controller's own motors only, those Android gives its input device (its `VibratorManager` on
Android 12 and later, the first motor large and the second small; its vibrator before), never the phone's or
handheld's own: a device Android says is built in (`InputDevice.isExternal()` false), such as a handheld's own
controls, doesn't rumble. The app has the `VIBRATE` permission for it, granted at install. On Android the core doesn't
read the `[PadN]` motor keys (`LargeMotor`, `SmallMotor`, `Motor`): each vibrating port's motors are bound to the
Android source by port (`InputManager::AddPadBindings`, `#ifdef __ANDROID__`), so a `settings.ini` shared with desktop
keeps desktop's own motor bindings. With several controllers on one port, the one last used (the last whose input
changed what it reports) rumbles, at its own strength; if it goes, the next level goes to another on the port. The
core repeats a level every half second while it lasts, and the app plays each for a second, so it doesn't gap; a level
of 0, the menu opening and the game ending stop it. Each controller's strength scales both motors.

**A type a game sets** for a port (its own Controllers page, below, or a desktop file's) has its inputs listed on the
Port page after the port's own type's, under the type's name ("NeGcon (a game's)"), to remap them. Each controller on
that port gets the type's default bindings where it has none, when the game's page sets the type and again as the game
starts, so a game's type is never left unbound. Reset to defaults gives them back too.

### Touch controls

Phones and tablets with no controller play with an on-screen PS1 pad over the game. **Settings** → **Controllers** →
**Touch controls** picks when it shows: **Automatic** (the default) shows it in a game while no controller is
connected, built-in pads included, so the Thor and anyone with a gamepad never see it; it hides as one connects and
comes back when the last one goes. **Always** shows it with controllers too (for a device that reports a pad nobody
holds), and **Off** never. **Size** (80 to 130%), **Opacity** (25 to 100%) and **Vibration** (a short tick on each
press, on by default) are kept for this device only, in the app's own preferences (`touch`), never `settings.ini`.

- **What's on it:** the D-pad, the four face buttons, L1, L2, R1, R2, Select, Start and a menu button (it opens the
  game's menu as Back does). The two sticks, with L3 and R3 above them, show only while Port 1 is a DualShock in
  analog mode, or an analog joystick, and appear and go as the mode changes (the Analog mode hotkey or menu entry,
  or the game). Port 1 as any other type (a NeGcon, GunCon, Justifier, the mouse, or nothing) gets no touch controls,
  and the game's start says once "Touch controls work with a digital pad or an analog controller on Port 1."
- **Where:** in landscape, in the bars beside the 4:3 picture, the shoulders in the top corners, Select and Start at
  the bottom middle, the menu at the top middle; with sticks, the D-pad and face buttons move up and shrink, and the
  sticks reach over the picture's lower corners. Where the bars are narrower than the controls, they're drawn over
  the picture. In portrait (where Android lets the app turn: screens 600 dp wide and up, split-screen, freeform), the
  picture moves to the top while they're on, and the pad sits under it; it goes back where `[Display] Alignment`
  puts it when they're off. The controls grow with the screen and the Size setting, up to 1.4 times the phone
  layout, and shrink as far as they must for every touch area to stay at least 48 dp and clear of the others.
- **How they work:** everything stays where it's drawn. A thumb slides from one face button to the next, or rests
  between two and presses both; the D-pad takes diagonals and keeps steering as the thumb slides. The shoulders,
  Select, Start, L3 and R3 hold until the finger lifts. A stick follows the thumb within its ring, full at the edge,
  and springs back on release. Each finger is tracked on its own. Lifting every finger, a touch the system cancels
  (the notification shade, a gesture), going to the background, the window losing focus, the menu opening and a
  controller connecting in Automatic let go of everything. The D-pad and the face buttons are kept from Android's edge
  gestures, so on gesture navigation a thumb sliding in from the screen's edge over them plays instead of going Back
  (Android allows this for up to 200 dp of each edge's height).
- **What it drives:** Port 1, straight to its controller's inputs (`NativeLibrary.setTouchPad`), with fixed
  buttons that the Controllers page doesn't list or remap, and nothing written to `settings.ini`. Stick values go
  through Port 1's Analog Sensitivity and dead zone, as any controller's do. On Always beside a controller on Port 1, both hold their
  inputs: letting go of a touch button or stick leaves what the controller still holds held (the core hears the
  controllers' held inputs again in the same pass). A game's rumble never plays on the
  device's own vibrator: only the press tick uses it.

### The in-game menu

In a game, three things pause it and open its menu:

- **Back**: the Back gesture, the system's Back key, or a controller's own Back key (the Thor's pad has one);
- **Mode**: a controller's Home or Guide button (`KEYCODE_BUTTON_MODE`), on its key-down;
- **Select and Start held together for a second**, on one controller.

The game never sees the press that opens it. The menu is a panel at the left, over the dimmed game: "Paused" over the
game's title, its region, serial and play time, then its rows, **Resume** focused:

- **Save state** and **Load state** open the slot panel beside the menu (below it on a phone held upright, with the
  menu keeping the top 40% of the screen). Save lists Slot 1 to Slot 10; Load lists only the slots that hold a
  save, with **Resume**, the resume state, first. Each shows the screenshot saved in it, "Saved" or "Empty" and when,
  in the form "Today · 14:05". The slot last saved to or loaded from in this game is focused, or else Slot 1 (Save)
  or the newest save (Load). With no saves at all, Load says "No saves yet for this game." Saving to an empty slot saves at
  once; a filled one asks "Replace the save in slot 3?" in the panel, Cancel focused. A save or load that works goes
  back to the game, saying "Saved to slot 3", "Loaded slot 3" or "Loaded your resume state"; one that fails stays in
  the panel with the reason ("Couldn't save to slot 3: …"). States are the core's own, at
  `savestates/<key>_<n>.sav` (the game's key, whichever disc is in), mirrored to the data folder like the rest. A PS-EXE, or a disc the core's database
  doesn't know and with no serial of its own, has the core's content-hash ID (`HASH-…`) in the serial's place, so it
  has slots and a resume state like any game. The last slot used is kept per game on
  this device (`SharedPreferences("game")`).

  For a multi-disc game, each row says the disc its state was made on ("Saved · Disc 2"). A state loads on that
  disc, found by its identity (its sub-image for a playlist, else its serial, else its file name), not by the path it
  recorded, which may be another folder's, another device's or desktop's: a state saved on disc 2 puts disc 2 in. A
  state whose disc isn't in the library fails to load with "Couldn't load slot 3: The disc this state was saved on
  isn't in your library: <file>.", and the game keeps its disc and place.

  **This game and Shared.** The panel has two tabs, L1 and R1 switching them (`KeyHints` "L1 R1 Switch"): **This
  game**, the slots above, focused as it opens, and **Shared**, desktop's ten global slots
  (`savestates/savestate_<n>.sav`, the same files, so a data folder shared with desktop shows the same ones). Each
  shared row names the game it holds under its slot (the library's title, or its serial for a game the library
  doesn't know), and its disc for a multi-disc game. Saving to a shared slot writes the running game ("Saved to shared
  slot 3"), asking "Replace the save in shared slot 3?" first when it holds one. A shared slot made in the running
  game loads like any slot ("Loaded shared slot 3"). One made in another game asks first, in the panel: "Load Crash
  Bandicoot from shared slot 3? This game stops.", Load and Cancel, Cancel focused. Load leaves the running game as
  Exit game does (its resume state saved when that's on, with Exit's question to replace one, and its warning while a
  memory card is being written; Cancel on either stays in the game), and once it has stopped, and its memory cards
  have been synced, starts the other game from the state, on the disc it was made on. If that game isn't in the
  library, the load is refused with the game it needs ("Shared slot 3 needs Crash Bandicoot (SCUS-94900), which isn't
  in your library."), and when hardcore mode would start, with "Loading a state is off in hardcore mode", both before
  the running game is left. The host itself refuses to load another game's state into the running one ("That save
  is from another game."), and one whose state can't be read says "Couldn't read that save." A game
  without a key (a PSF, say) opens the panel on Shared, its This game tab saying "This game can't keep save
  states of its own." A PSF's state records no serial and no disc, only the title the core gives it from its file's name, so
  its shared slots are told from another PSF's by that title. In a list under 150 dp tall (a handheld's at large text), the rows are compact: the small
  picture, the game on one line, and the time on Saved's line.

  **Delete.** In Load, X on a row (or a long press, by touch) asks in the panel: "Delete the save in slot 3?" (or
  "Delete the save in shared slot 3?", "Delete your resume state?", "Delete disc 2's save in slot 3?"), Delete and
  Cancel, Cancel focused (`KeyHints` "X Delete"). Delete removes that save, the one the question named whatever the
  list has done since, with the `.bak` a save kept of it (Settings → Emulation's save state backups); the panel says
  "Deleting…" meanwhile, and stays open on the row after it. The deletion reaches the data folder through the mirror, as any change does. Save
  has no Delete: it replaces. Saves have no names, as on desktop, which names them only by slot.

  **One set of states per game.** States made before discs were grouped (part 1 kept them under each disc's serial)
  are moved under the game's key the first time the game is played on this device, before it asks to resume: the
  newest state keeps each place, the others take the lowest free slots, and nothing is overwritten. The move is
  recorded as `migrated.<key>` in the `game` preferences, so it runs once per device. What doesn't fit, and anything
  desktop saves per disc later, is listed in Load state after the slots, under **Other saves**; loading one says
  "Loaded disc 2's slot 4".
- **Undo load**, after Load state: puts the game back as it was before the last load in this game (the core keeps one
  undo state), says "Undid the last load" and goes back to the game. It's off, with "Nothing to undo", until a load,
  and off in hardcore mode, as Load state is; the hotkey and the host refuse it there too, and turning hardcore on
  drops the undo state, so it can't come back once hardcore is off again.
- **Change disc**, for a multi-disc game, with the disc in the drive ("Disc 1 of 2"): opens a panel beside the menu
  with a row per disc, "Disc 1" to "Disc N", each with its own title (or its serial, when its title is the game's),
  the disc in the drive marked Current. **A** Insert puts the disc in (a playlist's sub-image, or the disc's file),
  closes the menu and resumes, saying "Disc 2 inserted"; the disc in the drive just closes the panel. A disc whose
  file has gone keeps the panel open with "Disc 2 isn't in your library any more.". The disc in the drive when the
  game boots, after a change and after a state load becomes the game's disc for its next start.
- **Fast forward**, with "On" or "Off": switches it and goes back to the game, at `[Main] FastForwardSpeed`. While
  it's on, its marker shows at the top right. It's off again whenever a game starts.
- **Analog mode**, with "On" or "Off", only for the DualShock (`AnalogController`): presses the controller's Analog
  button, as the real one does, and says "Analog mode on" or "Analog mode off" (or that the game keeps the controller
  in its mode).
- **Screenshot**: saves the game's picture, without the menu, to the data folder's `screenshots`, and says
  "Screenshot saved".
- **Patches & cheats**: opens a panel beside the menu with two tabs, **Patches** first, then **Cheats** (L1 and R1
  switch them; off in hardcore mode, as the row is). Patches are the game's widescreen, frame-rate and display-mode
  codes ([patches](patches.md)); everything else is a cheat. Each tab lists its codes in their groups (codes without
  one last, under "Other", or with no heading when none has a group).
  - A plain **patch** is a switch; a patch with choices (a `Select Widescreen Type` group, a game's frame-rate codes)
    cycles Off and its choices, never two on at once. Its note says what it runs with ("Runs with a 160% CPU
    overclock.", or that it may need one) and what waits for the next start ("Off at the next start"). A patch on
    sets the game's aspect ratio, widescreen rendering off and its overclock for this game only, never in the settings.
    Switching one off whose code can't put back what it wrote asks first: **Reset now**, **At next start** or Cancel
    (focused). A disc change is a next start.
  - A **cheat** is a switch, with its note under it (the database writes notes into names after a colon: "Infinite HP
    Slot 1:Turn Off When Out of Battle"); a code applied by hand (a `#activation=Manual` code in a player's file) is an
    **Apply** row instead, which applies it once and says "Applied: <name>".
  - A code read from the newer community format that has values (a patch's or a cheat's) has a **Value** row under it.

  Switching a code changes it at once, and the menu stays open. A name and its note show two lines at most, then an
  ellipsis. With no patches the tab says "No patches for this game."; with no cheats, "No cheats for this game." and
  the file to add.

  The codes are one list per game (`GameCodes`), built as it boots and given to the core again after every disc
  change or cross-disc load: the player's `cheats/<game title>.cht` (the tile's title, as written or with `< > : " / \
  | ? *` as `_`), each disc's own `cheats/<disc title>.cht`, as desktop makes them, and `cheats/<serial>.cht` for each
  disc (the newer format's naming), then the database's codes (`chtdb.txt`) for every disc of the game, each code once
  by group and name, a player's file winning. The list is then split: a code is a patch when the bundled marks
  (`chtdb_patches.txt`) name it for the serial of the disc it came from, or its own file marks it. The player's files
  are only read, never written. Which codes are on is kept in the app's own file, `cheats/<key>.patchcodes`
  (mirrored; one `on` or `off`, a tab, the group, a tab and the name per line, then a tab and the value for a code
  with one, for the codes switched from their default), patches and cheats alike. A code a player's file marks
  `[*Name]` starts on; the database's start off. There's no separate on/off switch: only the codes switched on apply,
  and `[Console] EnableCheats` is off in memory on Android (the host owns the list) and never written, so desktop's
  own setting stays as it is. While cheats are on, the game's start says "1 patch code is on".
- **Reset console** asks "Reset the console? Progress since your last save is lost." in the menu, Cancel focused,
  then restarts the game: "Console reset".
- **Exit game** saves the game's resume state (`savestates/<key>_resume.sav`, when `[Main] SaveStateOnExit` is on,
  as it is by default, and the game has an ID, its serial or that content hash), with "Saving your place…" in the menu
  meanwhile, then stops it. If that save fails, the game still stops, and the library says "Couldn't save your place:
  <reason>". A game still starting saves none, so a resume state from before isn't replaced. When the game already has a resume state, Exit
  game asks first: "Replace your saved place from Today · 14:05?", with Replace and **Keep it** (focused). Both exit;
  Keep it saves nothing, so the old one stays. B stays in the game.
- **While the game is writing its memory card** (the menu was opened during a save in the game), Reset console warns
  that the save may be damaged, Exit game asks first ("Exit the game? It's still saving to its memory card, and that
  save may be damaged."), and Save state says "The game is still saving to its memory card. Resume it for a moment,
  then save again." A load that fails part-way puts the game back where it was (the core's undo state).

Until a game has booted, only Resume and Exit game work, and the details line says "Starting…". The foot of each panel
names the buttons: **A** Select (or Save, Load or Insert), **B** Back. While the menu shows, the controllers move its focus,
as on any other screen. B and Back step out one layer at a time, each acting on a press that began on it: a question,
then the side panel (slots, discs or codes: back to its row), then the menu, which resumes. Mode resumes from anywhere. Everything held is let
go as it opens and again on resuming, so nothing stays pressed in the game. The pause writes the memory cards, as
Home's does. With the menu open, Home and back keeps the game paused, with the menu showing.

**Resume where you left off?** When a game with a resume state is started from the library, it asks first, over the
library, with the state's screenshot and time: **Resume** (focused) boots it from there; **Start over** boots it afresh
and keeps the resume state until the next Exit game replaces it; B cancels. A resume state that can't be loaded (damaged,
or from an incompatible build through a shared data folder) takes the app back to the library with the reason, and
the file is kept, so the next start asks again. A fatal error, the SD card removed, or the app killed saves none.

**On-screen messages** over the game are drawn by the app, at the top left, in the design system's `osd` style (see
`OsdLayer` in `docs/design-system.md`): its own for 3 s, and the core's (a memory card saved, a controller connected,
an error) for the core's time, without their emoji. The core's own messages and status icons don't show on Android.

A stick the game had (or a capture, on the Controllers page) stays the core's after the menu opens or the capture
ends, until it's pushed less than 0.45 from rest, so it doesn't move the menus' focus while it's still held. That's
just under the 0.5 at which Android turns a stick into D-pad presses; a controller that declares a larger dead zone
for its stick or hat raises it to that, but never to 0.5. As the stick comes under it, the core is told it's at rest,
so a game resumed with the stick let go doesn't see it pushed, and the menus take it from then on.

Select and Start keep working in games. Pressed alone, each goes to the game as it comes (but Select on a controller
with a hotkey, see "Controllers"). When one is held and the
other goes down, that second press is held back: if both are still held 1 s later, the menu opens and the held-back
press is never sent. If either is let go first, the held-back press is sent then, late. A Start tapped while Select is
held therefore reaches the game when it's let go, and lasts 100 ms (6 frames at 60 Hz), however short the tap, so the
game's once-a-frame read of the pad sees it.

### RetroAchievements

**Signing in.** Settings → Achievements has the username and password fields, typed with Android's keyboard (focus
doesn't open it, so a D-pad passes over the fields; A or a tap does), and **Sign in**. A wrong password shows the
server's reason; no connection shows "Couldn't reach RetroAchievements". Signed in, the page says who and how many
points, with **Sign out**. Signing in turns achievements on (`[Cheevos] Enabled`); signing out turns them off. The
page can't be opened during a game, so its changes take effect from the next game start.

**The token.** The password is never stored. The server's login token is sealed with an AES-GCM key the Android
Keystore holds (alias `retroachievements-token`) and kept in the app's private `achievements` preferences; the host
hands it to the core in memory at startup, and the core's secrets layer on Android is in memory only, so no
`secrets.ini` is read or written. Keystore keys aren't backed up: after a restore or on a new phone the token won't
open, so the app starts signed out. A `settings.ini` from another install comes in signed out too (`Enabled` off, its
username and any old token removed). The token is never logged: `HttpBridge` logs only each request's method, host,
path and status.

**Offline.** A sign-in that fails for want of a connection keeps the token: the page says "Not connected.
RetroAchievements is checked again when a game starts.", and the next game start tries again, as does a network
coming back (the app listens for a validated network while it's in front). Only a rejected or expired token signs the
player out, with "RetroAchievements sign-in expired: sign in again in Settings" at the next game start (". 2 unlocks
are kept and sent once you sign in again" when some are waiting).

- **Nothing earned is lost for want of a connection.** Every unlock and leaderboard entry rcheevos sends is written
  to the app's own storage (`files/achievements/queue.json`, never in the data folder, so never mirrored, and not
  backed up) before it goes, and taken out once the server has it, already had it, or refused it. One the app
  closed on is sent at the next sign-in, a network coming back, or a game start, dated with its age: the server
  backdates by up to two weeks (rcheevos v12.5.0's `o`), and an older one counts from when it arrives. No file holds
  the token: a record names its user, and is signed again when it's sent.
- **Per account.** Records are sent only while their own user is signed in. A sign-out, an expired token or another
  account's sign-in keeps them, and Settings → Achievements says so ("2 unlocks for goose are kept until goose signs
  in again").
- **A game started offline** runs from the set saved at its last online start (the set, each disc hash seen online,
  the session and the account, in `files/achievements/`), in casual even with Hardcore on, through a Reset too, and
  says "Offline: achievements are saved and sent later (casual mode)" once. Its sign-in is built from the saved
  account and the token in memory, and goes when the game stops. A disc never started online, or a game never
  started online, has no achievements offline, and says "Couldn't reach RetroAchievements; achievements are off for
  this game" once. A saved set is used however old it is: an achievement removed since is refused when it's sent.
- **What the player sees.** An unlock made without a connection shows "Sent when you're online" under its card (from
  the first one rcheevos couldn't send, or for every unlock in a game started offline); the menu's row reads
  "14 of 40 · 2 to send"; Settings → Achievements, "2 unlocks waiting to be sent". Once they've gone: "3 unlocks sent
  to RetroAchievements"; one refused is dropped with "Couldn't send 'Ace Pilot': RetroAchievements refused it". The
  Leaderboards tab says "Not available offline" in a game started offline. The core's own "Achievements
  Disconnected" and "Reconnected" toasts aren't shown.

RetroAchievements' FAQ says sessions should start online ("We don't currently support a fully offline mode"), which is
why a game started offline is casual only; its hardcore compliance requirements ask for exactly this queue ("Unlocks
created while offline must be securely cached and sync to RetroAchievements when connectivity returns"). Desktop
keeps the same queue, in its own data folder's `achievements/`, with the same words (README, "RetroAchievements
without a connection"); a desktop data folder shared with the app shows that folder among the others, and it's never
copied.

**Hardcore mode** (Settings → Achievements, off by default) starts with the next game start. While it's active the
menu's Load state, Patch codes and Fast forward are greyed out ("Off in hardcore mode"), no patch code applies, and
fast forward and turbo are turned off every frame (which covers the hotkeys). Saving states still works. A game with a
resume state that would start in hardcore offers only **Start**, keeping the resume state: a boot from it would turn
hardcore off (the core's `ConfirmMessage` answers yes on Android). Hardcore drops by itself a few seconds after boot for
a game RetroAchievements doesn't know, and the rows come back. GooseStation isn't registered with RetroAchievements
yet (roadmap item 6), so hardcore unlocks may not count.

**In the menu**, the **Achievements** row after Patch codes shows the progress ("14 of 40") or why it's off. Its panel
has Achievements and Leaderboards tabs, which L1 and R1 switch. Achievements are in rcheevos's sections by progress
(unlocked ones newest first); a leaderboard opens to its top 10 and the entries around you, fetched each time.

**Over the game**, an unlock shows a card at the top centre for 5 s (a mastered set 10 s), one at a time, waiting while
the menu is open; the game-start summary and leaderboard messages join the message stack; leaderboard timers,
challenges and progress show at the bottom right. The page's switches turn the messages, sounds and live indicators
off. The core's own sounds (`data/resources/sounds/achievements/`) play through a `SoundPool`.

**Testing.** No test uses real credentials. `AchievementsSignInTest` and `AchievementsOfflineTest` point rcheevos at
`FakeRetroAchievements`, a local server (`NativeLibrary.setAchievementsServerForTest`) answering `login2`, a game with
one achievement and one leaderboard for any hash (`achievementsets`, `gameid`, `startsession`), and its unlocks and
entries, with switches for an unreachable server, an outage page, a refused unlock and one already had; debug builds
allow cleartext to `127.0.0.1` for it (`src/debug/res/xml/network_security_config.xml`), release builds don't. A
PS-EXE can't be hashed, so `NativeLibrary.setAchievementsGameHashForTest` gives padtest the fake's hash; the hardcore tests boot
padtest's disc image (`/sdcard/GooseTest/games/Pad Test #1 (100%).cue` and `.bin`), as a PS-EXE boot turns hardcore
off. rcheevos waits up to two minutes between retries of a send; `NativeLibrary.skipAchievementsRetryWaitForTest`
moves its clock on, so the test of a retry doesn't wait for it (debug builds only). The store's own tests are in `common-tests`
(`AchievementsOfflineStore.*`).

### Memory card sync

**The page.** Settings → Memory cards has what desktop and Big Picture have, with the same `settings.ini` keys
(`[MemoryCardSync] Enabled`, `RemoteURI`, `AccessKeyID`, `DeviceName`): **Sync memory cards**, **Storage**, **Access
key ID**, **Secret access key**, **Encryption passphrase** (and **Remove passphrase** once there is one), **Device
name**, the **Status** line (Big Picture's words), **Sync now**, and **N conflicts** when there are any. Each text
setting is a row showing its value; A or a tap opens its field in its place, with Android's keyboard: Done saves, B
cancels. One field is open at a time. A change is saved, then applied off the main thread
(`MemcardSync::ApplySettingsAsync`). The page can't be opened during a game.

**The secrets.** The secret access key and the passphrase are sealed with an AES-GCM key of their own in the Android
Keystore (alias `memcard-sync-secrets`) and kept in the app's private `memcard_sync` preferences (`SyncSecrets`), never
in `settings.ini`, the working copy or the data folder; the page never shows one back, only "Saved" or "Not set". The
core asks the app for them (emusync's `es_secret_*` aren't available on Android), and asks the Keystore, not the
ini's `SecretStored`/`PassphraseStored`, whether there is one: a data folder copied from desktop says its own
keychain has them, so here they're "Not set" and the badge says "Needs setup" until they're entered.

**This device's name.** An empty **Device name** is this device's (emusync's `SyncSettings.defaultDeviceName()`, the
maker and model), not Android's "localhost", and a `settings.ini` adapted from another install gets it.

**When it syncs.** Only while the app is open, on the working copy's cards, as desktop does on its own: when the core
starts, when a game opens and closes its cards, every 5 minutes, and on **Sync now**. In the background, after the
pause's card writes, it pushes what it has (`es_app_suspend`, 3 s at most) and rests; back in front, once the mirror's
pull is done, it syncs at once (`es_app_resume`). No background job, no notification. The mirror carries what sync
brings to the data folder like any other change; while it copies a card in from the folder, or deletes one, sync
holds that card (a session on it, as a game's), so neither ever writes the file under the other. A pull that brings a
`settings.ini` whose `[MemoryCardSync]` changed applies it.

**Status.** The library's top bar shows a badge while sync is on: **Synced**, **Syncing…**, **Offline**, **N
conflicts**, **Needs setup** (a secret or passphrase missing here, or the access key refused) or **Sync failed**, each
with its icon. It opens the conflicts, or the page. In a game, a card that got saves from other devices says
"Updated 2 saves from other devices"; a conflict found while playing says "A save needs your choice. Settle it in
Memory cards after this game."

**Conflicts.** Settle them after the game, from the page's conflicts row or the badge: one row per save, with the
game's title when the database knows it, and each device's version (device, time, blocks, or deleted). A on a row
offers this device's version, another device's, or deciding later, the newest focused; **Keep all from this device**
asks first. A choice for a card in use is written once the card closes.

**Testing.** `FakeS3` (`androidTest/…/core/`) is as much of S3 as emusync uses (create-only PutObject, GetObject,
HeadObject, ListObjectsV2, path-style), on `127.0.0.1`, with made-up credentials only (`GOOSEFAKEACCESSKEY` /
`not-a-real-secret`). Two spellings of its address (`path_style=1` and `path_style=true`) have separate emusync data,
so one test can play two devices. `MemcardSyncStateTest`, `MemcardSyncCardsTest`, `MemcardSyncLifecycleTest` and
`MemcardSyncSecretsTest` drive the real core through it, with test hooks for a card's open, write and close.
Real storage is checked by hand, with your own credentials.

### The memory card editor

**Where.** Settings → Memory cards → **Manage cards** (the page's first row, "N cards"). Like the page, it can't be
opened during a game, so it never edits a card a game has open.

**Which cards.** One card per library game, at the path the game boots with: `System::GetGameMemoryCardPath` for its
first disc's serial and path, except a playlist whose file title differs from the database's title, which boots with
a card named after the playlist (unless the database-title card exists, or `[MemoryCards] UsePlaylistTitle` is off in
the game's own settings or settings.ini), as the boot code chooses. A game's card that
doesn't exist yet says "No card yet"; Save creates it (formatted). Slot 2 is listed only for a per-game card type
there. Then the shared cards (when they exist, settings.ini makes the type Shared, or a game's ini does), and the
other card files: those `Card1Path`/`Card2Path` name, and every `.mcd` in the memory card folder, by name.

**Editing.** Two cards side by side (one at a time under 720 dp wide). A on a save: Copy to the other card (asking
before replacing a save of the same name, refused without the free blocks), Rename (the core's rules and the desktop
editor's warnings), Export (Android's file picker, an `.mcs`), Delete (undeletable while its blocks aren't reused),
and, on a deleted save, Undelete and Delete permanently. A card's own actions: Import save (any format the core
imports), Import card (replacing everything, asking first), Format (asking first). Files come and go only through the
picker's `content://` documents, at most 256 KiB read. A card that can't be read offers Import card and Format only.

**Saving.** Edits stay in memory, per card, until **Save** (or **Discard**); leaving with changes asks Save, Discard
or Keep editing. Save writes each changed card atomically, refusing one whose file changed since it was read unless
the player says to write over it, then pushes the data folder's mirror. A card memory card sync knows (a game used it
here, or it came from another device: emusync's `es_card_get_mode` finds it) is written under sync's hold, so it
syncs as one change; any other card stays on this device until a game uses it. With sync on, Delete, Delete
permanently, Format and Import card on a card sync knows say other devices will see the saves removed. A card changed
under the editor (a pull, or sync) with no edits is read again.

**Testing.** `MemcardEditorListTest`, `MemcardEditorCoreTest` and `MemcardEditorSyncTest` (`@LargeTest`, two devices
through `FakeS3`) drive the real core; `MemcardEditorTest` and `MemcardEditorSaveTest` the controller on fake cards
(`FakeMemcardEditorApi`); `MemcardEditorScreenTest`, `MemcardPanelsTest` and `OverlayPanelTest` the screens by keys,
with `FocusAuditTest` and `OrientationLayoutTest`. The core's card image code is in `common-tests`
(`memory_card_image_tests.cpp`, with the undelete fix), and the playlist rule in `android_memcards_tests.cpp`.

### Updates

Release builds from the rolling release check their channel's GitHub release when the app starts, as desktop does
(`docs/releasing.md` has how). The check is quiet: with no network, no update or a release with no APK, nothing is
said. A newer version shows a banner in the library, "GooseStation 0.1-512 is available", with **Update**, **What's
new** (the commits since this build) and **Skip this version** (kept in the app's own preferences, so desktop and the
other app keep their own). B, Back or its ✕ hide it until the next start. The check never runs in a game; one found
then waits in the library.

**Update** downloads `goosestation-android-arm64.apk` with its progress and Cancel. It checks that the APK is this
app's package, signed with the installed app's certificate and at the version the release names, and only then
hands it to Android's installer. The first time, the banner asks the player to allow GooseStation to install apps
(Open settings, then Back). Android may install an update from the app itself without asking; when it asks, its
question may need touch. Installed, the app closes, and starts again from the launcher.

Settings → Interface has **Check for updates at start** and **Update channel** (Preview, from `master`; Rolling,
from `dev`: desktop's `[AutoUpdater] CheckAtStartup` and `UpdateTag`, so a shared folder keeps one choice), **Check
now**, which says what it found, and the version. In a build that can't update, only the version shows.

### Known limits

- A slang preset in the data folder's `shaders/` can't refer to a pack's files by a relative path (`../shaders_slang/…`):
  Android's packs are in the app's own storage, not beside it. Presets inside a pack refer to each other as usual.

- **Post-processing:** ReShade (`.fx`) shaders don't compile under OpenGL ES: reshadefx's GLSL generator relies on
  implicit int-to-float conversions (`float / const int`), which GLSL ES rejects. They aren't offered there.
  `crt/crt-hyllian-sinc.fx` doesn't load anywhere (desktop too): `data/resources` lacks the
  `../misc/include/mask.fxh` and `geom.fxh` it includes. Slang presets run under both renderers, on the emulators
  and on the AYN Thor's Adreno 740 (see "Slang presets on the Thor"). Packs aren't downloaded in the app yet (stage 2
  of the slang design).

- **Memory card editor:** edits held in memory are lost if Android ends the process while the app is in the
  background, without a notice afterwards. Cards from outside the data folder come in only through Import card, and
  multitap cards aren't shown.

- **Removing the SD card stops a game played from it.** Android kills any process that still has a file open on a
  card it unmounts, about 5 s after the eject begins (`exited due to signal 2`), and a game holds its disc open. So
  when the card that holds the running game, or the data folder, is ejected (`ACTION_MEDIA_EJECT`, or its unmount or
  removal if no eject came first), the app saves the game's memory cards to the working copy straight away, rather
  than 5 emulated seconds after the game's last write, stops the game, and goes back to the library: "The SD card was
  removed, so the game was stopped. Its memory cards are saved on this device." A data folder on the card stops being
  mirrored at once: the run under way stops before its next file, and the library shows the unreachable banner ("The
  data folder isn't reachable (the SD card was removed)…"). Once the card is mounted again, the next run saves the
  changes to it. With no game running, only the mirror stops. The Thor's first result below is from the build before
  this; its recheck with this build passed. Ejecting the data folder's card stops the game even when the game itself
  is on internal storage: rechecked with the user on 2026-10-27, and kept.
- **The Vulkan fallback lasts until the app restarts.** Once Vulkan has failed, every game in that process uses
  OpenGL ES, even after `Renderer` is changed back to `Vulkan`. Each new process tries Vulkan once more, as
  `settings.ini` keeps the user's choice.
- **A controller connected during a game** has its Select held back for its hotkeys from the next game on: they're
  read as a game starts.
- **The core's screenshot message lasts 2 s,** not the 5 s it means: its duration is passed to the text's formatting
  instead (`gpu.cpp`, desktop code, left as it is).
- **The settings pages are reachable only from the library**, not from a game or its prompt. Leave the game to change
  them.
- **Leaving during a boot freezes the UI until the boot is done.** Destroying the surface waits for the CPU thread,
  which is still booting. On the emulator, leaving during an Ace Combat 3 boot (with Back, in Plan 1's build) froze
  the UI for 0.7 to 1.2 s (43 and 67 skipped frames), and the boot took 1.2 to 1.4 s. That's well under the 5 s ANR
  limit, but a slow first boot on a device could take longer.
- **Reopening the audio stream mid-game is untested.** The AAudio stream is reopened when its device goes away, as
  when headphones are unplugged. The emulator can't check this. On the Thor the sound moved over with headphones, but
  Android re-routed the stream itself, so the reopen never ran.
- **A missing grant can't be made with `adb`.** Deleting a folder through the Storage Access Framework (the
  system's Files app, say) should take its grant with it (not checked here). Deleting or moving it from the shell
  (`rm`, `mv`) or by its file path leaves the grant, and looks like an unreachable folder instead. `GrantCheckTest` and
  `LibraryBannersTest` cover the grant check and its banners.
- **The data folder isn't shared live with desktop or another install.** Each install mirrors its own working copy,
  and the folder wins when both changed, with no merging, so two installs using one folder at once can lose each
  other's changes. Each install also adapts a `settings.ini` another one wrote (see "Changing settings"). Memory
  cards sync between devices through emusync instead (see "Memory card sync").
- **A memory card deleted in the data folder comes back.** The mirror deletes it in the working copy, but emusync
  reads a missing card as one not created yet, not as saves deleted: the next sync writes the card's saves back, and
  the mirror pushes it again. Sync never deletes saves on other devices because a file went away.
- **Desktop lists a multi-disc game's states under disc 1.** It keys states by the disc running, and Android keeps
  them all under the game's key, which is disc 1's serial for a set; desktop's own states for disc 2 show under
  "Other saves" on Android. Desktop opens a state by the path it recorded, which is Android's and won't open there,
  so it keeps the disc in its drive: **on desktop, put in the disc a state was made on before loading it** (Android's
  slot rows say which: "Saved · Disc 2"), or desktop runs it on the wrong disc.
- **A name-grouped game keeps a memory card per disc**, with the core's per-title cards (the default): the title of a
  disc the database doesn't know is its file name, so "Foo (Disc 2)" has its own card. A database set's discs share
  the set's card. A playlist's card is named after the playlist, so Ace Combat 3's M3U and its CHDs played on their
  own use different cards. Both are the core's rules, as on desktop.
- **The migration runs once per device**, recorded in the app's preferences: a second device using the same data
  folder runs it once too, which moves only what's still under a disc's serial (desktop's later saves, say).
- **No hotkey changes discs**; the menu's Change disc does.
- **Play time is updated on the next refresh.** Coming back from a game doesn't rescan the library, so the list shows
  the time played before it until the next refresh or resume.
- **A provider that keeps a folder "loading" stops the mirror quietly.** A listing that isn't complete is never acted
  on (it would read as deletions), so the run does nothing and tries again next time, with only a log line
  (`Mirror: Can't list the data folder; the next run tries again.`) and no banner.
- **Settings changes during a game.** A `settings.ini` pulled in during a game (from the folder, by the 2 s push) is
  reloaded straight away, under the running game, so it can change the renderer or the bindings mid-game; a file
  from another install resets the bindings while the game is played. The library is also rescanned while the game
  reads its disc. Change settings with no game running.

## Checks on the AYN Thor

The full checklist, on the Thor itself, with a controller and headphones. Find the Thor's serial with
`adb devices`, and allow USB debugging on the Thor when it asks. Use the serial in place of `emulator-5554`.

The BIOS and the games go on the SD card, and the data folder on internal storage. Find the SD card's folder with
`adb shell ls /storage` (a name like `1234-ABCD`). If the shell can't write to the SD card, copy the files with a
computer or a file manager instead. Plan 1's checks (steps 1 to 6) need nothing more than this; step 7 needs a
CUE/BIN game and an M3U set as well.

```bash
export ANDROID_SERIAL=<the Thor's serial>
SD=/storage/<the SD card's folder>
adb shell mkdir -p $SD/GooseStation/bios $SD/GooseStation/games /sdcard/GooseStation/data
adb push ~/work/goose-test/ps-30j.bin $SD/GooseStation/bios/
adb push extras/padtest/padtest.psexe $SD/GooseStation/games/
adb push "$HOME/work/goose-test/Ace Combat 3 Electrosphere (Disc 1).chd" $SD/GooseStation/games/
adb uninstall io.github.ilyalissoboi.goosestation.debug   # setup runs on a fresh install only
adb install android/app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell am start -n io.github.ilyalissoboi.goosestation.debug/io.github.ilyalissoboi.goosestation.MainActivity
```

Run setup with the built-in controller first (step 7's first check), picking `GooseStation/bios` and
`GooseStation/games` on the SD card and `GooseStation/data` on internal storage. Settings are changed in
`/sdcard/GooseStation/data/settings.ini`, as in "Changing settings": edit the app's file, since one pushed without
its `[Android] InstallID` loses its `Renderer`.

Keep a log of each session in a second terminal. `ANDROID_SERIAL` is per shell, so set it there too (or pass `-s`):

```bash
export ANDROID_SERIAL=<the Thor's serial>
adb logcat -v time > thor.log
```

1. **padtest, with the Thor's own controls.** Start padtest from the library.
   - [x] Each face button lights the right PS1 button: bottom = Cross, right = Circle, left = Square, top =
     Triangle. If Cross/Circle and Square/Triangle come out swapped, the pad reports Nintendo labels: note it, for
     the remap screen. Don't work around it in code.
   - [x] L1, R1, L2, R2, L3, R3, Start, Select and the D-pad each light the right button.
   - [x] Both sticks move their crosses and go back to 0 when let go.
   - [x] Nothing sticks or repeats: hold each button, then let go.
   - [x] L2 and R2 press once each, and let go cleanly, whether they're analog or digital.
   - [ ] No button leaves the game on its own; Home does, and Back, Mode or Select+Start open the prompt (step 8).
     Note any other button that sends Back.
2. **padtest, with a Bluetooth pad**, paired in Android's settings. Start padtest with the pad off.
   - [ ] Switch the pad on mid-game: padtest keeps rendering, with no relaunch and no black screen (a new input
     device is a configuration change, which the manifest handles).
   - [ ] Both the Bluetooth pad and the Thor's own controls drive Port 1, and the checks in step 1 pass with the
     Bluetooth pad. The log has `Added … bindings for Android-1 to Port 1.` (the index may differ).
   - [ ] Switch the pad off while holding a button and a stick: nothing stays pressed in padtest, and it keeps
     rendering, with no relaunch and no black screen.
   - [ ] Switch it back on: it drives Port 1 again, and the log has no second `Added … bindings` line for it (its
     bindings are already there).
   - [ ] Hold a D-pad direction and a stick, press Home, let go, then reopen the app: nothing is held in padtest.
   - [ ] The volume keys change the volume during the game.
3. **Ace Combat 3, with OpenGL ES.** Turn the OSD on as in "Changing settings", with `Renderer = OpenGL` in the
   pushed `settings.ini`. Play for a few minutes.
   - [x] Full speed: the OSD's speed stays at 100%, and `V:` is about 59.9.
   - [x] No audio crackle.
   - [x] Plug headphones in mid-game, then unplug them: the sound moves over each time, with no crash and no lasting
     silence. The log should have `AAudio stream disconnected, reopening it on the new output device.` each time, and
     no `Failed to reopen the AAudio stream`. On the Thor: the sound moved over, but Android re-routed the stream,
     so it was never disconnected and the reopen path wasn't exercised.
   - [x] Home, then reopen the app: the game resumes where it was.
   - [x] Screen off and back on: the game resumes, without a black screen.
   - [ ] Save to the memory card, press Home within 5 s, then swipe the app away in Recents. Start it and the game
     again: the save is there. The log has `Saving memory card to …` just after the Home.
4. **Ace Combat 3, with Vulkan.** Repeat step 3 with `Renderer = Vulkan` in the pushed `settings.ini`.
5. **The default renderer.** Push the file again with the `Renderer = …` line left out (or `Renderer = Automatic`),
   and start Ace Combat 3.
   - [x] The log has `Allowing Vulkan as default renderer.` and `Trying to create a Vulkan GPU device...`. If it
     has `Not using Vulkan …` and `Trying to create a OpenGL GPU device...` instead, note the GPU name it logs.
6. **Afterwards.**
   - [x] `adb logcat -b crash -d` is empty.
   - [x] Note the renderer lines (`adb logcat -d | grep -E "GPUDevice|Trying to create"`).
   - [x] Note the page size (`adb shell getconf PAGE_SIZE`). The core is built for 16 KB pages, so on 4096 or 16384
     fastmem stays on and the log has no `fastmem is disabled` line.
7. **Storage, setup and the library.** The emulator's checks above, with the BIOS and games on the SD card and the
   data folder on internal storage. Put a CUE/BIN game (a real one, so it boots to a picture) and an M3U set in the
   games folder first.
   - [x] The whole setup with the built-in controller, run before step 1: the D-pad moves between the buttons, A
     presses them, B goes back a step, and the focused button has a visible ring. Touch only in the system picker,
     if it needs it. The
     library then lists every game.
   - [x] The CUE/BIN game, the M3U set and the CHD each boot from the library.
   - [x] Save on a memory card in a game. `/sdcard/GooseStation/data/memcards/` has the change within 5 s. A
     `.goosetmp` may show up between the steps of a write, but none is left behind.
   - [x] Home mid-game, replace the card in the folder with `adb push`, then reopen. The game keeps its card. After
     quitting, the working copy has the folder's version
     (`adb shell run-as io.github.ilyalissoboi.goosestation.debug md5sum "files/data/memcards/<the card>"`).
   - [ ] Delete a save state from the folder, then reopen: it's gone from the working copy
     (`adb shell run-as io.github.ilyalissoboi.goosestation.debug ls files/data/savestates`).
   - [ ] Move the data folder away (`adb shell mv /sdcard/GooseStation/data /sdcard/GooseStation/data-away`), then
     save on a memory card. The unreachable banner shows, and the save stays in the working copy. Move it back and
     reopen the app: the save reaches the folder, and the banner goes.
   - [x] Remove the SD card mid-game, a moment after a memory card save. The game stops, and the library says "The
     SD card was removed, so the game was stopped. Its memory cards are saved on this device."; the app isn't killed
     (no `exited due to signal` in the log). Note what the library shows after it (a banner for the games folder, or
     none). Nothing is lost: the memory card in the data folder has the game's last save. Put the card back and
     reopen the app: the games are listed again. On the Thor: what the library showed afterwards wasn't noted.
   - [ ] Repeat with the data folder on the SD card. Make a `GooseStation/data` folder there, then **Settings** →
     **Folders** → **Data folder** → **Change**, pick it, and choose **Copy this device's data into it**; the app
     restarts on it. Then remove the card mid-game, a moment after a save: the game stops with the same message, the
     unreachable banner shows "(the SD card was removed)", the working copy keeps the save, and it reaches the folder
     once the card is back.
   - [x] Kill the app during a large push. Make a 200 MB file (`adb shell "dd if=/dev/urandom
     of=/data/local/tmp/big.bin bs=1048576 count=200 && chmod 644 /data/local/tmp/big.bin"`), copy it in with
     `adb shell run-as io.github.ilyalissoboi.goosestation.debug cp /data/local/tmp/big.bin files/data/screenshots/big.bin`,
     press Home,
     then `adb shell am kill io.github.ilyalissoboi.goosestation.debug` once a `big.bin.goosetmp` shows in the folder.
     Start the app again: the folder has no `big.bin` that is short, no temporary document is left, and the next
     push completes.
   - [x] Copy a desktop `settings.ini` (version 3, `Renderer = Software`, an `SDL-0` binding) into the data folder,
     then reopen. The renderer is back to Automatic, and the pad maps.
   - [ ] Boot time from the library: the time from `System: Boot Filename: …` to `AndroidHost: Game started: …` in
     the log, for Ace Combat 3 read in place from the SD card, three boots. For a baseline, also boot it from a games
     folder on internal storage (add one in **Settings** → **Folders**), or with Plan 1's build (#23, from
     `7e1d16150`, installed over this one with `adb install -r -d`) and the CHD pushed into
     `/sdcard/Android/data/io.github.ilyalissoboi.goosestation/files/games`; its log has the same two lines. Plan 1
     didn't record a boot time on the Thor; on the emulator it was 0.7 to 1.4 s. This shows whether reading in place
     is slower.
   - [x] `adb logcat -b crash -d` is empty.
8. **Settings and controls.** With the build that has the settings pages, after step 7's setup.
   - [x] Everything with the built-in controller alone, no touch: **Settings**, each page, every list (Renderer,
     Internal resolution, Aspect ratio, each BIOS region, the Controller row with a second pad connected), the
     Controllers page and a capture on it, then back to the library. The focused element always has a ring, B goes
     back a step, and each page's entry in the hub (or **Settings** in the library) has the focus again after it.
   - [ ] The settings in two panels, with the built-in controller alone: they open on Interface, its category
     focused and its page beside it. Down and Up change the page as they go, through every category. A, then Right,
     go into the page on its first row; B, then Left from a toggle's row, come back to the category; Left on a
     cycler's row steps it. In Controllers, open Port 1, come back to the rail with Left, and swipe Back: the
     settings close (and B on the rail does the same). Touch a row of a page, then swipe Back from Port 1: one step
     back in the page. Memory cards → Manage cards and back: the focus is in the Memory cards page.
   - [ ] A question over a page (Post-processing, a favourite, Delete): the rail dims with the page; Cancel, and the
     focus is back in the page, with B still working.
   - [ ] B also goes back from a page whose only focusable line does nothing: "Reading the settings…" while a page
     loads, and "Connect a controller to remap it." with no controller connected (the framework turns `BUTTON_B`
     into Back there).
   - [ ] Remap a button on the built-in pad (Controllers → Cross, then another button), then swipe the app away and
     start it again: the remap holds, in the page and in padtest. **Reset to defaults** restores the default.
   - [ ] A Bluetooth pad, connected for the first time, gets its own mapping (`'<name>' is a new controller,
     Android-<n>.` and `Added … bindings for Android-<n> to Port 1.`). Remapping it leaves the built-in pad's
     mapping alone, in the page and in padtest.
   - [ ] In Ace Combat 3, the pad's Back key, the Mode key, and holding Select+Start for a second each open the
     prompt, and the game doesn't react to the press: no in-game pause menu after **Resume**. **Quit to library**
     saves the memory card (`Saving memory card to …`), and the card reaches the data folder
     (`/sdcard/GooseStation/data/memcards/`).
   - [ ] Hold the D-pad as keys while opening the prompt, let go, then **Resume**: nothing stays pressed in padtest.
     padtest can't tell keys from a hat, so check what the D-pad sends first, with `adb shell getevent -l` on the
     pad's `/dev/input/event…` (`BTN_DPAD_*` keys or `ABS_HAT0X`/`ABS_HAT0Y`), or use a Bluetooth pad whose D-pad
     sends keys. With a hat only, this item can't be done with that pad.
   - [x] Graphics: OpenGL ES, then Vulkan, each with 4x and Show FPS, in Ace Combat 3: the OSD's `G:` and `V:` show,
     the log has the renderer's `Trying to create a … GPU device...`, and the speed stays at 100% (turn on
     `[Display] ShowSpeed` in `settings.ini` for the speed; Show FPS alone gives only `G:` and `V:`).
   - [x] The Vulkan fallback. A real Vulkan failure can't be forced on the Thor, so this checks it with the test
     switch only: `adb shell setprop debug.goosestation.fail_vulkan 1`, then Ace Combat 3 with Vulkan. The OSD says
     "Vulkan didn't start on this device, so GooseStation is using OpenGL ES.", the game runs on OpenGL ES, and the
     Graphics page's Renderer row says so. Set it back with `adb shell setprop debug.goosestation.fail_vulkan 0`
     and restart the app.
   - [x] BIOS: Fast boot off, start a game: the BIOS intro plays. On: it doesn't.
   - [ ] If the Thor shows the app in portrait (a large screen's orientation override), the settings pages look
     right, with nothing under the navigation bar.
   - [x] `adb logcat -b crash -d` is empty.

   Checked on 2026-10-29 and 2026-10-30. Still open: B on the lines with no action
   (not reachable on the Thor: the loading line lasts milliseconds, and the built-in pad is always connected), the
   remap seen in padtest after a restart (the capture, padtest with a remap, and the reset were seen, but not the
   restart in between), a Bluetooth pad (none available), the Mode key in a game (the Thor has no Mode button; it
   was checked on the emulator with `uinput`, and is open on real hardware with a Guide or PS button), and the D-pad
   as keys (the built-in one sends a hat). The Vulkan crash from 2026-10-29 (an OpenGL ES loading-screen texture
   left cached by Android's `FullscreenUI::Shutdown()` stub, then used as a `VulkanTexture` on the next Vulkan
   device) is fixed in `652a4f808`: 0 crashes in 3 on the Thor afterwards, where it was 3 in 3 before.

9. **The in-game menu and hotkeys.** With the build that has the in-game menu, after step 7's setup. The Thor's pad
   has no Mode button and its D-pad is a hat: open the menu with Back or Select + Start, and move with the D-pad.
   - [ ] Every row works with the pad alone: Save state (an empty slot, then the same slot again: "Replace the save
     in slot 1?", Replace and Cancel), Load state, Fast forward (the marker), Analog mode, Screenshot, Reset console
     (Reset and Cancel), Exit game.
   - [ ] B steps out one layer at a time: the question, then the slot panel (back to its row), then the menu.
   - [x] Nothing pressed in the menu reaches the game, and a direction or button held as it opens doesn't stick after
     Resume.
   - [ ] Exit game, then start the game again: "Resume where you left off?", with its picture and time; Resume, Start
     over and B each work.
   - [ ] Exit game again: "Replace your saved place from …?", Keep it focused. Keep it exits and the next start
     offers the old resume state's picture; Replace exits and replaces it; B stays in the game.
   - [x] Set each hotkey on the Controllers page (Select + a face button). In padtest: Select + that button fires it,
     and padtest lights neither Select nor the button; a Select tap lights Select briefly; Select held lights it from
     about half a second; Select + Start held opens the menu without Select lighting.
   - [ ] In a game with a map or menu on Select, holding Select still shows it.
   - [x] With the Analog mode hotkey set (Select + Square's button), a single press of that button in a game does
     nothing to the analog mode; Select + it toggles it once.
   - [x] In a game where Square does something visible, Select + Square's button fires its hotkey and Square doesn't
     happen.
   - [x] Scrolling: on a long settings page, the focused row stays in the middle; at the bottom the last row's ring
     shows whole, and going back up shows the page's title. The ring of a focused menu row isn't cut by the row
     below.
   - Exiting a game that's still starting (it saves no resume state) is too quick to try by hand on the Thor; it's
     covered by `InGameMenuTest.exitBeforeTheBootSavesNothing` and `GameMenuTest.gameRowsWaitForTheBoot`.
   - [x] `adb logcat -b crash -d` is empty.

10. **Choice lists and PlayStation glyphs.** With the build that has them.
   - [x] On Graphics, A on each row opens its list, with the current value focused and marked. Up and down move and
     stop at the ends; A on another value picks it, and the row shows it; B closes a list with nothing changed. Left
     and right on a closed row still step.
   - [x] On Controllers, every Port 1 row shows its PlayStation glyph (△ ○ × □ in their colours, the D-pad, sticks,
     L1–R3, Select, Start), readable with the system's largest font size; the hotkey rows keep their words.
11. **Discs and patch codes.** With the build that has them, an M3U set with its discs in the games folder, and a
    player's `cheats/<game title>.cht` in the data folder with a few codes in groups, one marked `[*]`.
   - [x] The set is one tile (the M3U); a separate CUE copy of a disc is a tile of its own.
   - [ ] Change disc comes after Load state with "Disc 1 of 2"; its panel focuses the disc in the drive, marked
     Current; another disc goes in with "Disc 2 inserted"; B goes back to the row. (Passed on the Thor: discs went in
     with "Disc 2 inserted" and B went back; the row's place, its value and the panel's focus weren't recorded.)
   - [ ] With disc 2 in, a slot saved on disc 1 reads "Saved · Disc 1" and loads on disc 1.
   - [x] Patch codes comes after Screenshot; its groups, the `[*]` code on, long names wrapping at two lines, every
     row reached with the D-pad and seen whole; switching codes keeps the menu open; B goes back to the row, in view.
     On the Thor: B out of the panel failed at first, and passed with the fix in `1ffdb2763`.
   - [x] The switches hold across a disc change and an Exit and restart; the player's file is unchanged.
   - [x] Nothing pressed in the panels reaches the game.

12. **RetroAchievements.** With the build that has them, on Wi-Fi, with a RetroAchievements account and a game it
    knows that has leaderboards.
   - [ ] Settings → Achievements: the D-pad passes over the fields without opening the keyboard; A opens it. Sign in:
     "Signed in as …" with the points, **Sign out** focused. (Passed on the Thor: the keyboard opened on A, not on
     focus, and "Signed in as …" showed the points; Sign out's focus wasn't recorded.)
   - [x] A game start shows "You have unlocked N of M achievements…" with the game's icon, and the menu's
     **Achievements** row shows "N of M".
   - [x] In its panel, the sections and badges scroll with the D-pad; L1 and R1 switch the tabs, and the menu stays
     still each time, its Achievements row in view, with no focus ring flashing on it. On the Thor: the menu scrolled
     and the ring flashed at first, and both passed with the fixes in `1dcf03dd1`.
   - [x] A on a leaderboard: its entry count, the top 10 and your entry or "You have no entry yet"; B goes back to the
     board, and B again to the menu's row.
   - [x] Hardcore mode on: a game with a resume state offers only **Start**; Load state, Fast forward and Patch codes
     are greyed with "Off in hardcore mode", and the D-pad skips them. Switch it off afterwards.
   - [ ] An unlock in play shows its card at the top centre, with its sound.

13. **The memory card editor.** With the build that has it. With memory card sync on, press nothing that saves:
    leave with **Discard**.
   - [x] Settings → Memory cards → **Manage cards**, the first row, with the number of cards; the editor shows two
     cards side by side, readable at 640 x 360.
   - [x] L1 and R1 move between the cards, as do Left and Right at a card's edge; A on a card's name opens the list of
     cards, B closes it.
   - [x] A on a save: its panel, Copy focused; B back to the save. Copy makes "1 change not saved".
   - [x] Rename…: A on Title or File name opens the keyboard, docked under the app (fixed in `e37377b84`); a name that
     doesn't follow the usual pattern asks "Rename anyway?", and B goes back to the form with the name kept.
   - [x] Export… opens the file picker and says "Exported …"; Delete keeps the save listed, greyed.
   - [x] B with changes asks Save, Discard or Keep editing (focused); Discard leaves, and the cards are unchanged.

14. **Controllers, stage 2.** With the build that has it, a Bluetooth controller with motors (a DualShock 4 or an Xbox
    pad) and the Thor's own controls. Note `settings.ini`'s `[Android]` and `[PadN]` before and after.
   - [ ] The hub lists both controllers; the Thor's own says it has no motors Android can drive, and the Bluetooth
     pad has **Rumble strength** at 100%.
   - [ ] The Bluetooth pad on **Port 2**, Port 2's type **Analog Controller (DualShock)**: in a two-player game, each
     controller drives its own player; `[Android] ControllerPorts` has `2` for it, and its bindings are in `[Pad2]`.
   - [ ] Rumble in a game that rumbles: the Bluetooth pad rumbles, never the Thor itself; at 30% it's weaker, at 0%
     it doesn't. With both on Port 1, the one pressed last rumbles. The menu opening and the game's end stop it.
   - [ ] A save state hotkey (Select + a button for **Save To Selected Slot**) saves "Saved to slot N", which the
     in-game menu's Load lists with its picture; **Load From Selected Slot** loads it.
   - [ ] Multitap **Enable on Port 1 Only**: the ports become 1A to 1D; a controller on 1C starts a game without
     multitap with "<name> is on Port 1C, which this game doesn't use."
   - [ ] A macro (Cross & Circle, Repeats every 5 frames) fires while its trigger is held.
15. **Settings for each game.** With the build that has them, the Thor's own controls, and a game whose file desktop
    hasn't touched. Note `gamesettings/` in the data folder before and after.
   - [ ] **Y** on the game's tile opens "Game settings" with its title and "No settings of its own"; the foot of the
     library says "Y Game settings".
   - [ ] Graphics, Internal resolution: Right from "Use global (…)" sets it, the row says "Set for this game", the hub
     says "1 set for this game", and `gamesettings/<serial>.ini` has `ResolutionScale`. The game starts at it, and
     another game doesn't.
   - [ ] In the game, the menu's **Settings**: Internal resolution changed there shows at once over the paused game
     once resumed; Region says "Applies when the game next starts.". B goes back to the menu on Settings.
   - [ ] "Use global" on the last row: the hub says "No settings of its own", and the file is gone from the data
     folder after the next push.
   - [ ] Controllers for the game: Port 1's type **NeGcon** for this game only: the game sees a NeGcon (its steering
     works with the Thor's stick), another game a DualShock; the global Port 1 page lists the NeGcon's inputs under
     "NeGcon (a game's)".
16. **Save state management.** With the build that has it, the Thor's own controls, and two games with a key. Note the
    data folder's `savestates/` before and after.
   - [x] In the first game, Save state, R1: the Shared tab; saving to slot 3 writes `savestate_3.sav`, and the slot
     names the game.
   - [x] In the second game, Load state, R1, slot 3: the question names the first game, Cancel focused; Load saves the
     second game's place and starts the first from the state.
   - [x] Load state, then **Undo load** after Load state puts the game back, "Undid the last load"; until a load it
     says "Nothing to undo".
   - [x] In Load, X on a slot asks before deleting; Delete removes it, with its `.bak`.
   - [x] In the library, X on a tile opens Saves; A on a slot starts the game from it, on its disc; a long press by
     touch offers Saves and Game settings.
   - [x] With hardcore mode on (step 12): Load state and Undo load say "Off in hardcore mode", the Undo hotkey says
     "Loading a state is off in hardcore mode", and the Saves page deletes but won't start from a save.
17. **Cover downloads.** With the build that has them, on Wi-Fi, and a library with some games that have no cover.
    Note `covers/` in the data folder before and after; the download is a real one, from the preset (GitHub).
   - [ ] Settings → **Covers**: Source 1 is the preset, Save covers by serial on; Right from the field reaches
     Remove, Down reaches Add a source.
   - [ ] **Download covers**: "Downloading the cover for … n of N" with Cancel focused; covers appear on their tiles
     as they land (Back to the library while it runs); the summary says how many were found.
   - [ ] A cover already in `covers/` is still the same file afterwards.
   - [ ] **Cancel** mid-run stops within a second or two, "Cancelled. Found n covers."; starting a game mid-run, or
     pressing Home, stops it too.
   - [ ] With Wi-Fi off: "The sources couldn't be reached. Check your network connection."
   - [ ] Remove the preset: the list stays empty after Back and reopening; **Restore the preset source** puts it back
     without asking. With a source of your own, it asks first, focused on Keep mine.
   - [ ] `settings.ini` has `[Covers] SourceCount`, `Source1` and `UseSerial`.
18. **Release APKs and updates.** The maintainer's, once the release key is in the `release` environment and a
    signed release is published (`docs/releasing.md`). Nothing here uses the real key off GitHub.
   - [x] **The first release, over the old debug install** (2026-11-10, Preview `0.1-592-ga6f1b03f7`). The debug
     install made before the debug ID existed has the release's ID (`io.github.ilyalissoboi.goosestation`), and was
     signed with the maintainer's Mac's debug keystore, which is the release key (`docs/releasing.md`). So the release
     installs over it as an update, `adb install -r goosestation-android-arm64.apk` (code 1 to 100592), with nothing
     uninstalled: the working copy, the folder grants, the install ID and the Keystore's secrets carry over. On the
     Thor it opened on the library, scanned the games folder, signed in to RetroAchievements and asked GitHub for
     `preview` (200), with nothing in the crash log. A debug install built on another machine has another key: it
     must be uninstalled first, and its app-only data goes with it (the working copy comes back from the data folder;
     setup runs again; the install ID changes, so the folder's `settings.ini` is read as another install's and its
     renderer, bindings, hotkeys and controllers reset; the RetroAchievements token and memory card sync's keys are
     entered again).
   - [ ] GooseStation Debug (`.debug`) installs beside the release, with its own data folder.
   - [ ] After a newer signed release: at start the library shows "GooseStation 0.1-N is available". What's new lists
     the commits; B hides the banner until the next start.
   - [ ] Update: the progress and Cancel; Cancel offers it again. Update again: Android asks to allow GooseStation to
     install apps the first time (Open settings); allowed and back, the installer runs (by touch if it asks), the app
     closes, and opened again, Settings → Interface → Version shows the new number.
   - [ ] Settings → Interface → Check now on the same version: "GooseStation is up to date."; on Rolling before
     `dev` has a release: "This channel has no release yet."
