<!-- SPDX-FileCopyrightText: 2026 GooseStation contributors -->
<!-- SPDX-License-Identifier: GPL-3.0 -->

# GooseStation's documentation

Start with the [README](../README.md) to play, and [CONTRIBUTING.md](../CONTRIBUTING.md) to change something. AI
agents also read [AGENTS.md](../AGENTS.md).

## For players

| Guide | What it covers |
|---|---|
| [patches.md](patches.md) | Widescreen, frame-rate and display-mode patches, and importing patch files. |
| [texture-replacement.md](texture-replacement.md) | Dumping a game's textures and playing texture packs, on desktop and Android. The second half is the reference for how the texture cache works. |
| [releases/](releases/) | What changed in each version. |

## For contributors

| Guide | What it covers |
|---|---|
| [building.md](building.md) | Building and testing on Windows, Linux and macOS: dependencies, CMake options, unit tests, frame checks, script checks. |
| [android.md](android.md) | Building and testing the Android app: the SDK, the emulators, native builds, the JNI layout, the test tiers, CI. |
| [android-app.md](android-app.md) | How the Android app behaves, feature by feature: folders, the library, settings, controllers, the in-game menu, achievements, memory card sync, known limits. |
| [android-device-checks.md](android-device-checks.md) | The checklist for trying the Android app on a real device. |
| [design-system.md](design-system.md) | GooseStation's look (colours, type, icons, components, motion, words), with its tokens and SVGs in [design-system/](design-system/). Written for Android, and the direction for new desktop UI. |
| [gamedb.md](gamedb.md) | The game database: its fields, fixing an entry, and the weekly redump.org import. |

## For maintainers

| Guide | What it covers |
|---|---|
| [roadmap.md](roadmap.md) | What's planned, in progress, deferred and dropped. |
| [upstream-features.md](upstream-features.md) | Features DuckStation added after the fork, which ones we rebuild, and the clean-room rule. |
| [releasing.md](releasing.md) | Versions, publishing a Preview or a versioned release, the Android release key and updates. |
| [superpowers/specs/](superpowers/specs/README.md) | Design records: the agreed intent behind each larger feature, kept after it's built. |
