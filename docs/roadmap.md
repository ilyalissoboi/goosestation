<!-- SPDX-FileCopyrightText: 2026 GooseStation contributors -->
<!-- SPDX-License-Identifier: GPL-3.0 -->

# GooseStation roadmap

What's left to build, what's partly built, and what was decided against, with what's done kept to one line each.

Released so far: 0.2 (2026-11-20: everything since the fork, the Android app and the done items up to 20), 0.3
(2026-11-29: items 21 to 30) and 0.3.1 (2026-11-30: fixes). Their notes are in [releases/](releases/); how to publish
one is in [releasing.md](releasing.md).

Items from DuckStation's post-fork feature list ([upstream-features.md](upstream-features.md)) are built clean-room:
from behaviour and our own design, never from DuckStation's code after `a5bf1ba5cee7`. The full rule is in
[upstream-features.md](upstream-features.md). Each built feature's design record (what it is for and the decisions
behind it) is listed in [superpowers/specs/](superpowers/specs/README.md).

**Size** is a rough effort guess: **S** a day or two, **M** a week or two, **L** longer. **After** names the items
that must be finished first. Item numbers are stable: other docs and the design records refer to them.

## Open and partly built

| # | Item | Size | After | What's left, and why |
|---|---|---|---|---|
| 8 | macOS signing and notarization | M | 4 | So that Gatekeeper doesn't block downloaded builds. Optional; needs an Apple developer account. |
| 18 | Game database, rebuilt from our own testing and public sources such as redump.org, never from DuckStation's later non-free data (upstream P1, ongoing; [gamedb.md](gamedb.md), [design](superpowers/specs/2026-11-10-gamedb-redump-import-design.md)) | M | none | Built: the weekly redump import (`gamedb-import.yml`, one pull request for review, adding only discs we don't know), the duplicate and clash check on every change, and the core test that loads the shipped files. The first import (134 discs) merged as #78 (`73a9b38db`). Left: reviewing and merging each new import pull request; keying the 267 listed discs without a serial; metadata for the new games; per-game fixes as testing finds them. |
| 19 | Accuracy fixes, with regression tests, as games show problems (upstream P1) | ongoing | none | Found game by game; GooseStation has no wide testing or bug reports yet. |
| 22 | Frame presentation and pacing ([design](superpowers/specs/2026-11-20-gpu-thread-and-pacing-design.md), "Stage 2, revised" and "Stage 2b, decided") | M | 21 helps | Built: Android's frames locked to the screen's refreshes (#140, #141); desktop's three-way vsync (`[Display] VSyncMode`) with present waits on Vulkan and Metal (#142). Left: present waits on D3D12 and D3D11, where DXGI's frame-latency waitable and frame statistics didn't reliably say when a present was shown; then turning **Automatic** on per API once each is measured (today it leaves vsync off on every desktop renderer, since display sync cost about a refresh of lag on the Mac). |

### Still unchecked

Built and shipped, but not yet checked:

- Memory card sync (item 2): whether a card already open when sync starts syncs from its next opening.
- More sync platforms (item 10): a sync on a Windows ARM64 device. GooseStation publishes no Linux aarch64 build.
- Text entry in Big Picture (item 14), on a Steam Deck: whether Steam shows its keyboard for a non-Steam shortcut, and
  whether the Flatpak opens `steam://` links without asking which app to use.
- SDL3 (item 15), for lack of a controller: hot-plugging, rumble and LEDs, DualShock 4 and DualSense over Bluetooth
  with enhanced mode off and on, and Switch controllers' analog sticks and face-button bindings.

## Done

| # | Item | Record | First in |
|---|---|---|---|
| 1–3 | The logo, sync and the rebrand merged to `master` (#5), saves synced between Windows and macOS for real, merged branches deleted | — | 0.2 |
| 4 | Release process: versions from an annotated tag through `git describe`, releases published by hand, the updater on GooseStation's own releases (#9, #10) | [releasing.md](releasing.md) | 0.2 |
| 5 | CJK fonts, downloaded from the `runtime-resources` release (#11) | [releasing.md](releasing.md#runtime-resources) | 0.2 |
| 7 | The RetroAchievements login token kept in `secrets.ini`, out of `settings.ini` (#12) | — | 0.2 |
| 9 | Memory card sync's conflict screen (#13) | — | 0.2 |
| 10 | Sync on Windows ARM64 and Linux aarch64, through emusync 0.3.1 (#132) | — | 0.2 |
| 11 | Memory card editor: renaming saves; the saved game's icon and title in the save message (#20) | — | 0.2 |
| 12 | Sync settings and the conflict screen in Big Picture (#18) | — | 0.2 |
| 13 | Updated dependencies: Qt 6.12, VS 2026, clang 21, Xcode 16.4, the Flatpak on KDE 6.11 (#16) | — | 0.2 |
| 14 | Text entry in Big Picture through the platforms' own keyboards, and pasting (#17) | — | 0.2 |
| 15 | SDL3 in place of SDL2, as a drop-in (#19) | — | 0.2 |
| 16 | The Android app, our own: library, in-game menu, achievements, sync, memory card editor, all of desktop's settings, touch controls, save states, covers, signed APKs and updates (from #23) | [android-app.md](android-app.md), its design records in [specs](superpowers/specs/README.md#android-app) | 0.2 |
| — | RetroAchievements without a connection on desktop (#133), as on Android | [design](superpowers/specs/2026-11-18-desktop-offline-achievements-design.md), [README](../README.md#retroachievements-without-a-connection) | 0.2 |
| 17 | Slang shader presets through librashader, the shader browser and pack downloads, saved chains (#56, #58, #59) | [design](superpowers/specs/2026-11-07-slang-shaders-design.md) | 0.2 |
| 20 | Hardware texture cache and per-texture replacement, playing DuckStation's packs, desktop and Android (#124 to #131) | [design](superpowers/specs/2026-11-16-texture-cache-design.md), [stage 3](superpowers/specs/2026-11-18-texture-cache-stage-3-design.md), [texture-replacement.md](texture-replacement.md) | 0.2 |
| 21 | GPU work on its own thread, every renderer, desktop and Android (`[GPU] UseGPUThread`, #139) | [design](superpowers/specs/2026-11-20-gpu-thread-and-pacing-design.md) | 0.3 |
| 23 | Shader and pipeline compilation on several threads (`[GPU] ShaderCompileThreads`, #147); the Adreno OpenGL ES link failure with the PGXP depth buffer, found while building it, fixed in #148 | [design](superpowers/specs/2026-11-26-parallel-pipeline-compilation-design.md) | 0.3 |
| 24 | The audio stream for uneven devices: fades around every gap, stretching on its own thread, a buffer that grows while dropouts repeat (#143, #144) | [design](superpowers/specs/2026-11-24-audio-stream-design.md) | 0.3 |
| 25 | Faster loading: Maximum CD reads, instant seeks and short drive waits by default, none while audio or a movie streams, fast-forward while loading (#145) | [design](superpowers/specs/2026-11-25-faster-loading-design.md) | 0.3 |
| 26 | PGXP improvements: unaligned loads and stores, lines, exact runahead and rewind re-runs (#149); the depth buffer's rework is in [Later](#later) | [design](superpowers/specs/2026-11-27-pgxp-improvements-design.md) | 0.3 |
| 28 | Patches that just work: widescreen, frame-rate and display-mode patches as their own list, setting what they need, and the newer community format imported (#150) | [design](superpowers/specs/2026-11-28-patches-that-just-work-design.md), [patches.md](patches.md) | 0.3 |
| 30 | Full-screen bezels: a slang bezel preset draws over the whole screen (#151) | [design](superpowers/specs/2026-11-28-full-screen-bezels-design.md) | 0.3 |

## Won't implement

- **More picture options** (item 29, decided 2026-11-28), for low value against the rest: the texture filters
  Scale2x, Scale3x, MMPX and hybrid bilinear, Lanczos display scaling, separate scaling for FMVs, finer crop controls.
  No player-facing gap was found: the texture filters there are (Nearest, Bilinear, JINC2, xBR, with separate sprite
  filtering), display scaling (nearest and bilinear, integer and sharp) and the crop modes cover common use, and the
  downloadable slang packs already carry Lanczos, ScaleFX and xBR as display effects.

## Later

- Register GooseStation with RetroAchievements (item 6, low priority for now); until then its user agent may be
  treated as an unknown emulator and hardcore mode refused.
- Upscaling defaults (item 27, deferred on 2026-11-26): a rewritten automatic internal resolution, nearest sprite
  filtering by default, and an option not to upscale direct-colour textures. They came from upstream's changes, not
  from problems seen here: GooseStation's defaults (1x, Nearest) don't upscale, captures of five 2D-heavy games at 4x
  with Nearest showed no seams, and a player can already set the sprite filter apart from the texture filter. Worth it
  if upscaling becomes the default, or if a game turns up with seams in its 16-bit images (a game-database switch
  would suit).
- The PGXP depth buffer's rework (item 26, deferred on 2026-11-27): it is linear in Z, cleared on a jump in the
  average depth, and never written by 2D polygons, lines and sprites, so it stays off by default; Vagrant Story looked
  no different with it on. Worth it if z-fighting turns up in a library game with PGXP on.
- Importing settings, memory cards and save states from an existing DuckStation install.
- Multitap memory cards in the UI (upstream P1, left out of item 11).
- A Discord application for GooseStation, so rich presence can be turned back on.
- An on-screen keyboard of our own in Big Picture (upstream P1). Every platform already has a way to type (item 14),
  so it would only help a desktop driven by a controller alone, outside Steam, such as a TV PC.
- Flathub publishing: needs screenshots, media mirroring and the `flatpak-builder-lint repo` check restored.
- The P2 items in [upstream-features.md](upstream-features.md): save state and game list improvements, more
  controllers, the achievement UI and the rest.
