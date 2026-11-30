<!-- SPDX-FileCopyrightText: 2026 GooseStation contributors -->
<!-- SPDX-License-Identifier: GPL-3.0 -->

# Design records

A design record is written before a feature is built, once a brainstorm with the maintainer has settled what it's for:
the intent, what exists, the goals, what success looks like, what's out of scope, and the constraints. It is the "why"
behind the feature. Calls the writer made without confirmation are marked *(writer's call)*, calls left to the builder
*(builder's call)*. Once the feature is built the record stays as it was written, as a record of the decisions; some
gained a "Built" or "revised" section. The code and the feature docs say how it works today, and where they differ
from a record, they win.

Implementation plans (the step-by-step task lists made from a record) are working files and aren't kept. The
[roadmap](../../roadmap.md) lists what's open; the item numbers below are its.

**Status:** Built, Partly built (with what's left), or Not built.

## Android app

| File | Topic | Status |
|---|---|---|
| [2026-10-25-android-frontend-design.md](2026-10-25-android-frontend-design.md) | The Android app (item 16): Stage 1 (the emulator, storage, library, settings) and the outline of the later stages | Built |
| [2026-10-30-android-plan3-leftovers-design.md](2026-10-30-android-plan3-leftovers-design.md) | Stage 1's deferred review findings: the remap trap, pads with the same name, focus when pads change | Built |
| [2026-10-31-android-choice-lists-and-pad-glyphs-design.md](2026-10-31-android-choice-lists-and-pad-glyphs-design.md) | Choice lists for settings with a few values, and PlayStation button glyphs | Built |
| [2026-10-31-android-in-game-menu-design.md](2026-10-31-android-in-game-menu-design.md) | In-game menu, part 1: save states with screenshots, a resume state, fast forward, reset, hotkeys, messages | Built |
| [2026-11-01-android-in-game-menu-part2-design.md](2026-11-01-android-in-game-menu-part2-design.md) | In-game menu, part 2: multi-disc games as one tile, Change disc, patch codes | Built |
| [2026-11-01-android-in-game-menu-part3-design.md](2026-11-01-android-in-game-menu-part3-design.md) | In-game menu, part 3: RetroAchievements sign-in, hardcore mode, achievements and leaderboards | Built |
| [2026-11-02-android-offline-achievements-design.md](2026-11-02-android-offline-achievements-design.md) | RetroAchievements without a connection: unlocks kept and sent later, games started offline | Built |
| [2026-11-04-android-memcard-sync-design.md](2026-11-04-android-memcard-sync-design.md) | Memory card sync through emusync's Android library | Built |
| [2026-11-05-android-memcard-editor-design.md](2026-11-05-android-memcard-editor-design.md) | The memory card editor, two cards side by side | Built |
| [2026-11-05-android-settings-design.md](2026-11-05-android-settings-design.md) | All of desktop's settings that work on Android, by desktop's keys, in four stages | Built |
| [2026-11-08-android-library-sort-search-design.md](2026-11-08-android-library-sort-search-design.md) | The library's sort and search, in a top bar of icon buttons. Mockups: [2026-11-08-android-library-sort-search-mockup.html](2026-11-08-android-library-sort-search-mockup.html) (v3 was agreed) | Built |
| [2026-11-08-android-save-state-management-design.md](2026-11-08-android-save-state-management-design.md) | Save state management: shared slots, delete, Undo load in the menu, a game's Saves from its tile | Built |
| [2026-11-08-android-touch-controls-design.md](2026-11-08-android-touch-controls-design.md) | On-screen touch controls for devices without a controller. Mockups, the reference for the look: [2026-11-08-android-touch-controls-mockup.html](2026-11-08-android-touch-controls-mockup.html) | Built |
| [2026-11-09-android-cover-downloads-design.md](2026-11-09-android-cover-downloads-design.md) | Cover downloads from the player's own URL templates | Built |
| [2026-11-09-android-release-apk-design.md](2026-11-09-android-release-apk-design.md) | Signed release APKs in each release, and updates from the app | Built |
| [2026-11-15-android-library-xy-keys-design.md](2026-11-15-android-library-xy-keys-design.md) | X and Y on the library no longer fall through to Android's fallback keys | Built |
| [2026-11-15-android-xy-keys-everywhere-design.md](2026-11-15-android-xy-keys-everywhere-design.md) | The same for X and Y on every other screen | Built |

## Android refactors from the 2026-11-10 code review

The review (`docs/reviews/2026-11-10-android-code-review.md`) is in git history, removed in `704edf84a`. Each record
is one batch of its clean-ups.

| File | Topic | Status |
|---|---|---|
| [2026-11-11-android-datasync-design.md](2026-11-11-android-datasync-design.md) | Batch C1: the data folder mirror's runs out of `AppController`, as `DataSync` | Built |
| [2026-11-11-android-save-lists-design.md](2026-11-11-android-save-lists-design.md) | Batch C2: one save list (`SaveListModel`) for the Saves page and the slot panel | Built |
| [2026-11-12-android-settings-pages-design.md](2026-11-12-android-settings-pages-design.md) | Batch C3: one page model (`PageValues`) for the global and a game's settings pages | Built |
| [2026-11-12-android-native-split-design.md](2026-11-12-android-native-split-design.md) | Batch C4: `android_host.cpp` and `jni_bridge.cpp` split by domain | Built |
| [2026-11-12-android-menu-panel-models-design.md](2026-11-12-android-menu-panel-models-design.md) | Batch C5: the in-game menu's codes and achievements panels as models of their own | Built |
| [2026-11-12-android-jni-array-helpers-design.md](2026-11-12-android-jni-array-helpers-design.md) | Batch D1: JNI array helpers in place of hand-written loops | Built |
| [2026-11-12-android-jni-onload-tables-design.md](2026-11-12-android-jni-onload-tables-design.md) | Batch D2: `JNI_OnLoad`'s lookups as checked tables | Built |
| [2026-11-12-android-game-rows-and-pads-design.md](2026-11-12-android-game-rows-and-pads-design.md) | Batch E1: game-aware settings rows and pads | Built |
| [2026-11-13-android-latest-reads-design.md](2026-11-13-android-latest-reads-design.md) | Batch E2: one `Latest` helper for "is this the newest read", and a refusal helper | Built |
| [2026-11-13-android-design-system-motion-design.md](2026-11-13-android-design-system-motion-design.md) | Batch F: touch targets, motion and shadows | Built (a light theme was out of its scope; Android has the dark theme only) |
| [2026-11-13-android-boot-settings-and-overlay-accessibility-design.md](2026-11-13-android-boot-settings-and-overlay-accessibility-design.md) | Batch G: settings read before a boot, sign-in off the core queue, overlays for TalkBack | Built |
| [2026-11-13-android-test-runs-and-ci-checks-design.md](2026-11-13-android-test-runs-and-ci-checks-design.md) | Batch H: the test tiers' runs, `GameCallsTest`, and CI checks (Lint, warnings, toolchain versions) | Built |
| [2026-11-14-android-test-helpers-design.md](2026-11-14-android-test-helpers-design.md) | Batch I: one copy of the helpers the tests share | Built |
| [2026-11-14-android-small-architecture-design.md](2026-11-14-android-small-architecture-design.md) | Batch J: the status line's owners (`StatusLine`), the activity's pause calls, the library's focus | Built |
| [2026-11-15-android-game-session-design.md](2026-11-15-android-game-session-design.md) | Batch K: a game's start, pause, menu and stop out of `AppController`, as `GameSession` | Built |
| [2026-11-15-android-folder-settings-design.md](2026-11-15-android-folder-settings-design.md) | Batch L: the saved folders and their grants out of `AppController`, as `FolderSettings` | Built |
| [2026-11-15-android-navigator-design.md](2026-11-15-android-navigator-design.md) | Batch M: the screens and moves between them out of `AppController`, as `Navigator` | Built |
| [2026-11-15-android-core-events-design.md](2026-11-15-android-core-events-design.md) | Batch N: the core's callbacks out of `AppController`, as `CoreEvents` | Built |
| [2026-11-16-android-menu-panel-design.md](2026-11-16-android-menu-panel-design.md) | Batch O: the in-game menu's side panel as one field (`ShownPanel`) | Built |
| [2026-11-16-android-controllers-screens-design.md](2026-11-16-android-controllers-screens-design.md) | Batch P: the controllers screens take the page's state and actions, not its fields | Built |
| [2026-11-16-android-ui-patterns-design.md](2026-11-16-android-ui-patterns-design.md) | The last of finding 4.2: focus set-up, one-message notices, the page header, the screens' padding | Built |

## Desktop and core

| File | Topic | Status |
|---|---|---|
| [2026-11-07-slang-shaders-design.md](2026-11-07-slang-shaders-design.md) | Slang shader presets through librashader, the shader browser, pack downloads, saved chains (item 17) | Built |
| [2026-11-10-gamedb-redump-import-design.md](2026-11-10-gamedb-redump-import-design.md) | The game database's weekly redump import and its checks (item 18) | Built; the upkeep is ongoing (each import pull request reviewed, per-game fixes from testing) |
| [2026-11-16-texture-cache-design.md](2026-11-16-texture-cache-design.md) | The hardware texture cache and per-texture replacement, in three stages (item 20) | Built |
| [2026-11-18-texture-cache-stage-3-design.md](2026-11-18-texture-cache-stage-3-design.md) | The texture cache's stage 3: settings on every UI, the pack notice, the user guide | Built |
| [2026-11-18-desktop-offline-achievements-design.md](2026-11-18-desktop-offline-achievements-design.md) | RetroAchievements without a connection on desktop, as on Android | Built |
| [2026-11-20-gpu-thread-and-pacing-design.md](2026-11-20-gpu-thread-and-pacing-design.md) | The GPU thread (item 21) and frame presentation and pacing (item 22) | Partly built: present waits on D3D12 and D3D11, and Automatic vsync turned on per API once measured, are left |
| [2026-11-24-audio-stream-design.md](2026-11-24-audio-stream-design.md) | The audio stream for uneven devices: fades, stretching on its own thread, a growing buffer (item 24) | Built |
| [2026-11-25-faster-loading-design.md](2026-11-25-faster-loading-design.md) | Faster loading: Maximum CD reads, instant seeks, short drive waits, fast-forward while loading (item 25) | Built |
| [2026-11-26-parallel-pipeline-compilation-design.md](2026-11-26-parallel-pipeline-compilation-design.md) | Shader and pipeline compilation on several threads (item 23) | Built; the Adreno OpenGL ES link failure with the PGXP depth buffer, found while building it, was fixed in #148 |
| [2026-11-27-pgxp-improvements-design.md](2026-11-27-pgxp-improvements-design.md) | PGXP: unaligned loads and stores, lines, exact runahead and rewind re-runs (item 26) | Partly built: the depth buffer's rework is deferred to the roadmap's Later list |
| [2026-11-28-patches-that-just-work-design.md](2026-11-28-patches-that-just-work-design.md) | Widescreen, frame-rate and display-mode patches as their own list, and the newer community format (item 28) | Built |
| [2026-11-28-full-screen-bezels-design.md](2026-11-28-full-screen-bezels-design.md) | Slang bezel presets drawn over the whole screen (item 30) | Built |
