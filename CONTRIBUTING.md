<!-- SPDX-FileCopyrightText: 2026 GooseStation contributors -->
<!-- SPDX-License-Identifier: GPL-3.0 -->

# Contributing to GooseStation

Thanks for helping. This page covers the rules every change follows, how to build and test, and how commits and pull
requests are written. [docs/README.md](docs/README.md) lists the rest of the documentation. AI agents start at
[AGENTS.md](AGENTS.md), which points back here.

## The one rule that's different here: clean room

GooseStation is a fork of DuckStation at its last GPLv3 commit, `a5bf1ba5cee7` (2024-09-01). Everything DuckStation
published after that is under other licences. So:

- **Never copy, port or closely paraphrase DuckStation code, data or assets from after `a5bf1ba5cee7`**, and don't read
  that code to write ours. That covers its later game database, cheat and patch database, shaders, translations and
  closed Android app.
- Its **user documentation and commit titles** may be read, to learn what a feature does. Write our version from that
  description, from public specifications (libretro, redump.org), or from first principles.
- Other projects' code comes in only under a GPLv3-compatible licence, with its notice kept.

[docs/upstream-features.md](docs/upstream-features.md) has the full statement, and the list of upstream features we
rebuild independently.

## Licences and file headers

GooseStation is GPL-3.0. Every source file starts with an SPDX header:

- **New files:** `SPDX-FileCopyrightText: 2026 GooseStation contributors` and `SPDX-License-Identifier: GPL-3.0`, in the
  file's comment style (`<!-- … -->` in Markdown).
- **Inherited files** keep their original lines (Connor McLaughlin's copyright and its licence expression). When you
  change one, add the GooseStation copyright line under the existing one and leave the rest as it is.

Never commit a BIOS, a game, a save from a commercial game, or a credential (RetroAchievements tokens, S3 keys, signing
keys), not even in a test fixture or a log.

## Building and testing

- Desktop (Windows, Linux, macOS): [docs/building.md](docs/building.md), including the unit tests (`common-tests`) and
  the frame checks (`goosestation-regtest`).
- Android: [docs/android.md](docs/android.md), including the JVM tests, the instrumented test tiers and the native
  tests.

Run the tests for what you changed before you push. CI runs these on pull requests and on pushes to `master`:

| Workflow | When | Runs |
|---|---|---|
| Create rolling release (`rolling-release.yml`) | Any change but Markdown-only ones | Windows x64 and ARM64, Linux AppImage and Flatpak, macOS and the Android release APK builds; the Qt `.ui` grid check; the Flatpak metadata lint. |
| Android build (`android.yml`) | Changes to `android/`, `src/`, `dep/`, CMake files, `data/resources/` or the Android deps script | The debug app and its test APK, JVM tests, ktlint, Android Lint, the no-window-dialogs check, the build-logic tests and the Android script tests. |
| GameDB lint (`gamedb-lint.yml`) | Changes to the game database or `scripts/gamedb/` | YAML lint, the database's key and code checks, and its script tests. |

CI doesn't run `common-tests`, the frame checks or the instrumented Android tiers: those are yours to run locally when
your change touches what they cover.

## Style

- **Code:** C++20 following `.clang-format`; Kotlin following ktlint's official style (`android/.editorconfig`). Lines
  are at most 120 columns everywhere, docs included. Format only what you change: inherited files aren't reformatted.
- **Words on screen:** plain, specific and calm, saying what's true and what to do next. Android's
  [design system](docs/design-system.md) has the rules, and desktop follows them for new text.
- **Android:** controller (D-pad) first, touch second; no window-based dialogs (`checkNoWindowDialogs` fails the
  build); no file or network I/O on the main thread; core changes behind `__ANDROID__` or in Android-only files, so
  desktop keeps building; every new JNI lookup needs its keep rule (see [docs/android.md](docs/android.md)).
- **Docs** say what's true now. Measurements and dated findings belong in the design record or the pull request, not
  in the guides.

## Commits and pull requests

- **Subject:** `Area: what changed`, in the imperative or as a short description, under about 72 characters. Areas in
  use: `Android`, `Core`, `Big Picture`, `Qt`, `GPU`, `Audio`, `Docs`, `CI`, `GameDB`, `Patches`, `Slang`, `Release`,
  and others; look at `git log` for the nearest fit.
- **Body:** what changed and why, as short bullets for anything non-trivial; mention what you tested.
- One logical change per commit, and one feature stage per pull request. Pull requests go to `master` and are merged
  with a merge commit; don't force-push a branch someone is reviewing.
- A pull request says what changed and how it was tested (commands and their results, devices used), and what wasn't
  tested.
- Update the docs your change makes untrue, in the same pull request: the feature's guide, `docs/roadmap.md` when an
  item moves, and `docs/releases/<next>.md` if a release is being prepared.

## Larger changes

A new feature or a change in behaviour starts with a **design record** in `docs/superpowers/specs/`
(`YYYY-MM-DD-<topic>-design.md`): what it's for, goals, non-goals, anti-goals, constraints, and what's left to the
builder, agreed before building. It stays as the record of why the feature is the way it is; its index is
[docs/superpowers/specs/README.md](docs/superpowers/specs/README.md). Implementation plans are working files and
aren't kept once the work is built.

The [roadmap](docs/roadmap.md) says what's planned and in what order.

## Reporting bugs

Use the issue templates. Report GooseStation's issues here, never to DuckStation's developers. Include the version
(Help › About, or Settings › Interface on Android), the platform and renderer, the game and its serial, and the log
(`goosestation.log` in the user directory).

## Releases

Releases are made by the maintainer: [docs/releasing.md](docs/releasing.md).
