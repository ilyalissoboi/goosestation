<!-- SPDX-FileCopyrightText: 2026 GooseStation contributors -->
<!-- SPDX-License-Identifier: GPL-3.0 -->

# Building for Android

The Android app is arm64-v8a only, with a minimum of Android 10 (API 29). It is built on macOS (Apple Silicon)
with the Android command-line tools from Homebrew and JDK 17. No Android Studio is needed.

The Android docs are in three files:

- this one, on building and testing the app: the toolchain, the emulators, the native code and the test tiers;
- [docs/android-app.md](android-app.md), on how the app behaves, feature by feature: setup, the library, the data
  folder's mirror, the settings, controllers, the in-game menu, achievements, memory card sync and updates;
- [docs/android-device-checks.md](android-device-checks.md), the checklist run by hand on a real device (the AYN Thor).

## Versions

The NDK, CMake, build-tools and emusync versions (and emusync's SHA-256) are set once, in
`android/gradle/libs.versions.toml`: Gradle reads them there, and CI and the signing scripts through
`android/scripts/toolchain-versions.py`. Change them there, then here.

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

The Android project pins its own versions: in `android/gradle/libs.versions.toml`, and Gradle in
`android/gradle/wrapper/gradle-wrapper.properties`.

`android/gradle/wrapper/gradle-wrapper.jar` matches Gradle's published checksum for 9.8.2
(`https://services.gradle.org/distributions/gradle-9.8.2-wrapper.jar.sha256`): SHA-256
`3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98`. The wrapper checks the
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
| `org.jlleitschuh.gradle.ktlint` (`./gradlew ktlintCheck`, part of `check`) / ktlint | 14.2.0 / 1.8.0 |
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
it starts it again with `-gpu swiftshader_indirect`, and says so. On the host's GPU, `adb shell dumpsys SurfaceFlinger`
has `GLES: ... Android Emulator OpenGL ES Translator (<the Mac's GPU>), OpenGL ES 3.0 (4.1 Metal ...)`. Stop them with
`adb -s emulator-5580 emu kill` and `adb -s emulator-5582 emu kill`.

On the host's GPU, the core's Vulkan renderer runs (`Using Vulkan GPU 'Goldfish GFXStream (<the Mac's GPU>)'`), and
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

It needs `ANDROID_NDK_HOME`, and runs the `cmake` and `ninja` on your `PATH` (Homebrew's). The SDK's `cmake;4.1.2` is
the one Gradle uses. librashader (slang presets) is built with Rust: the script needs `rustup`
([rustup.rs](https://rustup.rs)) and installs the toolchain it pins (1.88, with the `aarch64-linux-android` target)
itself.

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
  `/data/local/tmp` on the emulator and runs it there. Its exit code is the tests'. The tests link the core, on a no-op
  host (`src/common-tests/core_host_stubs.cpp`), so `libsoundtouch.so` and `librashader.so` from the dependency prefix
  go along (`GOOSESTATION_LIBRASHADER_PATH` names the latter). It needs `ANDROID_HOME` for `adb`, and uses
  `ANDROID_SERIAL` (default `emulator-5554`) to pick the device. **Set it to a device that's running**: with that serial
  absent, `adb wait-for-device` waits forever, with no error. On the test emulators, for example:
  `ANDROID_SERIAL=emulator-5580 android/scripts/run-native-tests.sh --gtest_filter='FileSystem.*'`.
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
launch on one it didn't); the release workflow runs it too, after the scripts' Python tests (`python3 -m unittest
discover -s android/scripts/tests -p 'test_*.py'`). A new JNI lookup needs its keep rule in `proguard-rules.pro` (see
"The JNI glue" below). The release workflow also runs `android/scripts/tests/test-sign-apk.sh` on that unsigned APK,
which checks `sign-apk.sh` with the test key alone. `-Pgoose.updateChannel=preview` (or `latest`) makes a release
build that checks for updates, and `-Pgoose.updateApi=<url>` points its check at another server, as the test tiers'
release part does.

## The JNI glue

`android/app/src/cpp/` is `libgoosestation.so`'s Android layer, between the Kotlin app and the core. Its files, by
group:

- **`jni_*.cpp`**: the Kotlin `core.NativeLibrary`'s native methods (`Java_..._NativeLibrary_*`, declared with
  `NATIVE_LIBRARY_FUNCTION`), one file per area: `jni_boot`, `jni_library`, `jni_settings` (startup and the global
  settings), `jni_game_files` (a game's settings and post-processing), `jni_states` (save states, discs, patches and
  cheats), `jni_input` (keys, axes, the surface and the touch pad), `jni_controllers`, `jni_bios`, `jni_folders`,
  `jni_covers`, `jni_shader_packs`, `jni_achievements`, `jni_memcard_sync` and `jni_memcard_editor`. They convert
  arguments and results, and call the host or a bridge.
- **`jni_classes.cpp`** (and `.h`): `JNI_OnLoad`, which looks up every class, constructor, method, field and enum the
  native code uses by name and caches them as globals, and the calls back into the app's `NativeCallbacks`. A launch
  fails in `JNI_OnLoad` when one is missing.
- **`jni_util.cpp`** (and `.h`): what all of them share: the VM, clearing a pending Java exception, and string and
  array conversion.
- **`android_host*.cpp`**: the Android host, `AndroidHost` and the core's `Host::` functions. The JNI files call it from
  the app's threads; the core itself runs only on its CPU thread (`emu_thread.cpp`), which they hand work to.
  `android_host.cpp` starts the core and sets up its settings and folders; the others are by area: `_boot` (starting and
  stopping games), `_host` (the `Host::` callbacks, loading settings), `_settings`, `_input` (the window and the input
  queue), `_controllers`, `_folders` (the data folder's layout, for the mirror), `_game_files` (game settings files and
  post-processing chains) and `_states` (save states, discs, codes and the in-game menu's other actions).
  `android_host.h` is what the JNI files call; `android_host_state.h` and `.cpp` hold the state the host files share.
- **The bridges**, each a piece the host or the JNI files use: `content_bridge` (the core's `content://` paths,
  through the app's `ContentBridge`), `http_downloader_android` (the core's HTTP downloads, through `HttpBridge`),
  `achievements_bridge`, `memcard_sync_bridge`, `memcard_editor_bridge`, `cover_downloads_android`,
  `shader_packs_android`, `bios_import`, `game_codes` (a game's patch and cheat list), `foreign_settings` (adapting a
  `settings.ini` from another install), `touch_pad`, `android_vsync` (Choreographer's refresh timeline) and
  `fullscreen_ui_stubs.cpp` (Big Picture is compiled out).

Each class, method or field the native code finds by name needs its keep rule in `android/app/proguard-rules.pro`, or
R8 strips or renames it in the release build. `android/scripts/check-jni-keeps.py` checks the literal names against
R8's `seeds.txt`, as above; names held in variables are left to the test tiers' release part, which launches the
release build. `android/scripts/check-native-split.py` was a one-off check that splitting `android_host.cpp` and
`jni_bridge.cpp` into these files moved code without changing it. Nothing runs it now, but its tests run with the
other scripts' tests in the release workflow.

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

`GOOSE_TEST_DATA` names a folder of test files outside the repository, laid out as below; `~/work/goose-test-data` is
only an example. It isn't the folder the device checks push from (see docs/android-device-checks.md), which holds
real games.

- **quick** leaves out what's tagged `@LargeTest` (`androidx.test.filters.LargeTest`): the classes
  `OrientationLayoutTest`, `AchievementsOfflineTest`, `FramePacingTest`, `GPUThreadTest`, `MemcardEditorSyncTest` and
  the `MemcardSync*` ones, and three of `GameCallsTest`'s tests (a disc change in an M3U, and the two shared slots of
  another game). No other class takes over a minute: tag one that comes to, or a test of its own. It's the runner's
  `notAnnotation=androidx.test.filters.LargeTest`. **full** runs every test, then the classes that boot a game (tagged
  `@BootsGames`: `GameCallsTest`, `AchievementsSignInTest`, `AchievementsOfflineTest`, `SettingsSetupTest`,
  `TextureCacheTest`, `FramePacingTest` and `GPUThreadTest`) once more with the GPU thread off, on the first emulator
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
  `127.0.0.1:8765` (`GOOSE_TEST_RELEASE_PORT` changes the port; a one-shot `nc` from the shell, answering with a release
  older than any build); an app on these emulators can't reach the host's servers, at `10.0.2.2` or through `adb
  reverse`. It passes once the app has logged `Loaded libgoosestation.so.` (so `JNI_OnLoad` found every class it looks
  up), the request has come, the app is still running and the crash log is empty, and prints `release: launched, loaded
  the core and asked for the update in N s`; the release is uninstalled after. Its logs are
  `$TMPDIR/goose-tests-release-*`. `GOOSE_TEST_PARTS=release` runs only that part (`tests` only the tests; both by
  default). A build left at the release's ID on an emulator, signed with another key, is replaced.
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
  `games/padtest.psexe` and padtest's disc image, `games/Pad Test #1 (100%).cue` and `.bin`. The BIOS is your own dump
  of a Japanese v3.0 one (SCPH-5500, which `BiosImporterTest` expects; the script also pushes it to
  `/data/local/tmp/goose-test/`, where that test reads it), `padtest.psexe` is `extras/padtest/padtest.psexe`, and the
  disc image is made from it: a 1 MB MODE2/2352 image of an ISO 9660 file system (`hdiutil makehybrid -iso`) holding
  `SYSTEM.CNF` and padtest as `PADTEST.EXE`, with the NTSC-J licence text in sector 4, and a CUE whose `FILE "PAD TEST
  #1 (100%).BIN"` differs in case from the `.bin`, so the case-insensitive match is tested too. `full` won't start
  unless all four are there, since a test missing one is skipped rather than failed. Without the folder (quick only)
  just `extras/padtest/padtest.psexe` is pushed, and the tests that need the BIOS are skipped.
- `TextureCacheTest`, `FramePacingTest` and `GPUThreadTest` also want, from the user's own copy of the game,
  `games/Vagrant Story (USA).chd` and `savestates/SLUS-01040_2.sav` (a state at the command menu), and
  `TextureCacheTest` `packs/vs-font/textures/SLUS-01040/` too (the Vagrant Story HD dialogue font pack's folder, as
  published); without them they're skipped. The state was made on another machine, so each test puts the disc in a games
  folder of its own, where the state's load finds it by its identity in the library.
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

On GitHub, `.github/workflows/android.yml` ("Android build") runs on pull requests, and pushes to `master`, that touch
`android/`, `src/`, `dep/`, `CMakeModules/`, `CMakeLists.txt`, `data/resources/`,
`scripts/deps/build-dependencies-android.sh` or the workflow itself; every Monday and Thursday at 04:00 UTC, so its
dependency cache isn't evicted; and when started by hand (`workflow_dispatch`). On `ubuntu-24.04` it reads the toolchain
versions (`android/scripts/toolchain-versions.py`), tests the scripts (`android/scripts/tests/test-emulator-run-lib.sh`,
against a fake `adb`, and `python3 -m unittest android/scripts/tests/test_toolchain_versions.py`), installs the SDK's
NDK, CMake (with its Ninja), platform and build-tools at the catalog's versions, and builds the dependency prefix into
`~/deps-android` (cached by the script's hash and the NDK version). It fetches emusync's AAR into `dep/emusync/` with
`gh release download` and the job's token, as github.com's release links sometimes fail logged-out requests; the build
still checks its SHA-256. Then it runs `assembleDebug`, `assembleDebugAndroidTest` (the instrumented tests are built,
not run: CI has no emulator), `testDebugUnitTest`, `ktlintCheck`, `checkNoWindowDialogs`, `lintDebug` and
`:build-logic:test`, and uploads the debug APK as `android-debug-apk` and Lint's report as `android-lint-report`. Lint
fails the build only on an error, as is its default; its warnings are in the report. `AndroidGradlePluginVersion`,
`NewerVersionAvailable` and `GradleDependency` are off (`lint { }` in `app/build.gradle.kts`): they depend on what's
been released that day, not on the change, and a version is updated as a step of its own. Every Kotlin compile treats a
warning as an error. It has no secrets, and isn't part of a release.

The instrumented tests run under the AndroidX Test Orchestrator, so each test gets a process of its own (the core
can only be initialized once per process); with `-Pgoose.orchestrator=false` they share one, which only the `ui`
package's tests can, and each must leave nothing behind for the next. Tests that need a document tree build one in `TestDocumentsProvider`, a
`DocumentsProvider` in the debug build only (`app/src/debug`), over `files/test-documents`. It's disabled until a
test enables it, and shares the app's UID, so the app reads it without a grant.
