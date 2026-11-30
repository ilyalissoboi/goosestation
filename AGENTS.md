<!-- SPDX-FileCopyrightText: 2026 GooseStation contributors -->
<!-- SPDX-License-Identifier: GPL-3.0 -->

# Guide for AI agents

GooseStation is a PlayStation 1 emulator, forked from DuckStation at `a5bf1ba5cee7` (2024-09-01). It has a C++20 core,
a Qt desktop app with a fullscreen UI ("Big Picture") inside it, and its own native Android app. Read
[CONTRIBUTING.md](CONTRIBUTING.md) first: its rules apply to you in full. This page adds what an agent needs to work
here without being told: where things are, the commands, how to check your work, and the traps.

## Rules that are never negotiable

- **Clean room.** Never read, copy, port or paraphrase DuckStation code, data or assets from after `a5bf1ba5cee7`, and
  never fetch them from the web. Its user documentation and commit titles are fine as a description of behaviour. See
  CONTRIBUTING.md.
- **No secrets, no copyrighted game data** in commits, logs, fixtures or pull requests: no BIOS, games, commercial
  saves, RetroAchievements tokens, S3 keys or signing keys.
- **SPDX headers** on new files; inherited files keep theirs (CONTRIBUTING.md).
- **Don't reformat what you didn't change.** Inherited files aren't clang-formatted as a whole, and docs aren't
  rewrapped beyond the paragraphs you edit. 120 columns everywhere.
- **Don't rewrite pushed history** (no force-push, no amend of a pushed commit): add a commit.

## Where things are

| Path | What |
|---|---|
| `src/core/` | The emulator: CPU, GPU, SPU, CD-ROM, system, settings, achievements, patches (`patches.cpp`), cheats, and Big Picture (`fullscreen_ui.cpp`). |
| `src/util/` | Shared support: GPU devices and post-processing (`postprocessing*.cpp`, slang through librashader), ImGui widgets (`imgui_fullscreen.cpp`), audio, CD images, and Android-only helpers (`android_*.cpp`). |
| `src/common/` | Low-level helpers (strings, files, logging, threads). |
| `src/duckstation-qt/` | The Qt desktop app (`.ui` forms with their widgets). |
| `src/common-tests/` | GoogleTest unit tests for all three of the above. |
| `src/duckstation-regtest/` | The headless frame-dump runner, `goosestation-regtest`. |
| `android/app/src/main/java/io/github/ilyalissoboi/goosestation/` | The Android app in Kotlin and Compose: `ui/` screens, `app/` models and on-screen words, `core/` the emulator's Kotlin side, `library/`, `settings/`, `input/`, `storage/`, `mirror/` (the data folder's copy), `update/`. |
| `android/app/src/cpp/` | The Android JNI glue and host (`jni_*.cpp`, `android_host_*.cpp`). |
| `android/app/src/test/`, `androidTest/` | JVM tests and instrumented tests. |
| `android/scripts/` | Android build, test-tier and release scripts. |
| `data/resources/` | Shipped data: game database (`gamedb.yaml`, `discdb.yaml`), cheat database (`chtdb.txt`) and patch marks (`chtdb_patches.txt`), shaders, fonts, images. |
| `dep/` | Vendored third-party code. Change it only when a dependency is updated on purpose. |
| `scripts/` | Dependency builds (`deps/`), packaging, release notes, generators, game database tools. |
| `docs/` | Guides ([docs/README.md](docs/README.md) is the index) and design records (`docs/superpowers/specs/`). |

Names still say "duckstation" in places (`duckstation.sln`, `src/duckstation-qt`, the `duckstation-regtest` target):
they're inherited, and renaming them isn't part of an unrelated change.

## Commands

| Task | Command |
|---|---|
| Desktop build | [docs/building.md](docs/building.md): `cmake -B build -G Ninja … && cmake --build build --parallel` |
| Unit tests | `cmake -B build -DBUILD_TESTS=ON && cmake --build build --target common-tests && ./build/bin/common-tests` |
| Qt `.ui` grid check | `python3 scripts/qt/check_ui_layouts.py src` |
| Android, what CI runs | `cd android && ./gradlew assembleDebug assembleDebugAndroidTest testDebugUnitTest ktlintCheck checkNoWindowDialogs` |
| Android instrumented tiers | `android/scripts/start-test-emulators.sh`, then `android/scripts/run-instrumented-tests.sh quick` (or `full`) |
| Android native tests | `ANDROID_SERIAL=<emulator> android/scripts/run-native-tests.sh` |
| Game database checks | `python3 scripts/gamedb/gamedb_check.py` |

## Checking your work

Run what covers your change before you say it's done, and report the real result (pass counts, failures), not an
expectation:

- **Core or util:** build, then `common-tests`. Add or update a test for any behaviour you change. Rendering changes:
  a frame check with `goosestation-regtest` against a baseline from before the change (docs/building.md).
- **Qt:** build, run `check_ui_layouts.py`, and open the page you changed.
- **Big Picture:** build and drive it (keyboard or controller); it can't be unit-tested. Check the menus still fit
  without a scroll bar and that every dialog you open can be answered and closed.
- **Android:** the Gradle tasks above; the quick tier for UI or core changes; the full tier before a pull request that
  changes game booting, rendering or the release build.
- **Docs:** links resolve, 120 columns, and every path, setting and command you name exists.

## Traps

- **Gradle can report BUILD SUCCESSFUL with no tests run** (a device still booting, a package service down). Read the
  XML results (`android/app/build/outputs/androidTest-results/…`, `build/test-results/…`) for counts.
- **The instrumented tiers rebuild from the working tree** for each shard: don't edit sources while one runs.
- **`run-native-tests.sh` defaults to `emulator-5554`**: if that device doesn't exist, adb waits forever with no error.
  Set `ANDROID_SERIAL`.
- **Apps on the Android emulators can't reach the host's servers** (`10.0.2.2`, `adb reverse`); tests that need a
  server run it on the emulator.
- **`goosestation-regtest`** needs its dump folder to exist, writes to the normal user directory (use a throwaway
  `HOME`), logs to the dump folder rather than the console, never runs post-processing, and never replays runahead
  without input.
- **Big Picture menus:** `BeginMenuButtons(n, …)` lays out for `n` items; drawing more adds a scroll bar (a warning is
  logged once). Count every row you add, including conditional ones.
- **Big Picture dialogs:** a paused game only draws Big Picture while it reports a window or dialog open
  (`FullscreenUI::HasActiveWindow`). A new kind of dialog must count there, or the UI freezes behind it.
- **New Big Picture text** goes through `FSUI_STR` and friends; run
  `scripts/generate_fullscreen_ui_translation_strings.py` to refresh the translation list at the end of
  `fullscreen_ui.cpp`. A Font Awesome icon not used anywhere yet needs `scripts/generate_update_fa_glyph_ranges.py`,
  or it draws as a box.
- **Patch marks:** after changing `scripts/generate_patch_marks.py` or `chtdb.txt`, regenerate
  `data/resources/chtdb_patches.txt` with the command in the script's header.
- **Qt `.ui` grids:** two widgets on one row and column compile fine and overlap at run time; the grid check catches it.
- **Android release builds** shrink with R8: a JNI lookup without a keep rule fails at launch
  (`android/scripts/check-jni-keeps.py` catches it).
- **Versions** come from annotated tags through `git describe` (`0.3`, `0.3.1-5-g…`); a checkout without tags builds
  with no version (`unknown` on desktop, `0.0-unknown` on Android). See [docs/releasing.md](docs/releasing.md)
  before touching anything version-related.

## Larger work

Features and behaviour changes start with a design record agreed with the maintainer (CONTRIBUTING.md, "Larger
changes"); check `docs/superpowers/specs/README.md` and `docs/roadmap.md` for what's already decided. Keep pull
requests to one stage of one feature, and update the docs your change makes untrue in the same pull request.
