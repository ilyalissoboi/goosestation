<!-- SPDX-FileCopyrightText: 2026 GooseStation contributors -->
<!-- SPDX-License-Identifier: GPL-3.0 -->

# Building and testing on desktop

How to build GooseStation's desktop app (Qt, with Big Picture inside it) on Windows, Linux and macOS, and how to run
its tests. The commands follow what CI runs (`.github/workflows/rolling-release.yml`), so a build that works here works
there. The Android app has its own guide: [android.md](android.md).

Every platform builds its dependencies first with a script in `scripts/deps/`. That takes a while (tens of minutes),
but only needs doing again when the script changes. Keep the result outside the tree if you have several checkouts.

## Windows

Requirements: Visual Studio 2026 or 2022 with the "Desktop development with C++" workload (and its Clang tools for the
configurations CI uses), CMake, Ninja, 7-Zip, and Git for Windows (for `patch.exe`).

1. Build the dependencies: `scripts\deps\build-dependencies-windows-x64.bat` (or `-arm64.bat`, which needs the x64 ones
   too). They go into `dep\msvc\deps-x64` (or `deps-arm64`).
2. Build the solution, `duckstation.sln` (it keeps the upstream name), from Visual Studio or a developer prompt:

   ```bat
   msbuild duckstation.sln -t:Build -p:Platform=x64;Configuration=ReleaseLTCG-Clang
   ```

   CI builds `ReleaseLTCG-Clang`; `Release` and `Debug` work for local builds.
3. The binaries land in `bin\x64`; the program is `goosestation-qt-x64-<Configuration>.exe`.

## Linux

Ubuntu 22.04 or later (what CI uses), with Clang and lld. The packages CI installs, for Ubuntu and Debian:

```
build-essential clang cmake curl extra-cmake-modules git libasound2-dev libcurl4-openssl-dev libdbus-1-dev libdecor-0-dev libegl-dev libevdev-dev libfontconfig-dev libfreetype-dev libgtk-3-dev libgudev-1.0-dev libharfbuzz-dev libinput-dev libopengl-dev libpipewire-0.3-dev libpulse-dev libssl-dev libudev-dev libwayland-dev libx11-dev libx11-xcb-dev libxcb1-dev libxcb-composite0-dev libxcb-cursor-dev libxcb-damage0-dev libxcb-glx0-dev libxcb-icccm4-dev libxcb-image0-dev libxcb-keysyms1-dev libxcb-present-dev libxcb-randr0-dev libxcb-render0-dev libxcb-render-util0-dev libxcb-shape0-dev libxcb-shm0-dev libxcb-sync-dev libxcb-util-dev libxcb-xfixes0-dev libxcb-xinput-dev libxcb-xkb-dev libxext-dev libxkbcommon-x11-dev libxrandr-dev lld llvm nasm ninja-build pkg-config zlib1g-dev
```

For Fedora:

```
alsa-lib-devel brotli-devel clang cmake dbus-devel egl-wayland-devel extra-cmake-modules fontconfig-devel gcc-c++ gtk3-devel libavcodec-free-devel libavformat-free-devel libavutil-free-devel libcurl-devel libdecor-devel libevdev-devel libICE-devel libinput-devel libSM-devel libswresample-free-devel libswscale-free-devel libX11-devel libXau-devel libxcb-devel libXcomposite-devel libXcursor-devel libXext-devel libXfixes-devel libXft-devel libXi-devel libxkbcommon-devel libxkbcommon-x11-devel libXpresent-devel libXrandr-devel libXrender-devel lld llvm make mesa-libEGL-devel mesa-libGL-devel nasm ninja-build openssl-devel patch pcre2-devel perl-Digest-SHA pipewire-devel pulseaudio-libs-devel systemd-devel wayland-devel xcb-util-cursor-devel xcb-util-devel xcb-util-errors-devel xcb-util-image-devel xcb-util-keysyms-devel xcb-util-renderutil-devel xcb-util-wm-devel xcb-util-xrm-devel zlib-devel
```

Then:

```bash
scripts/deps/build-dependencies-linux.sh "$HOME/deps"
cmake -B build -G Ninja -DCMAKE_BUILD_TYPE=Release -DCMAKE_PREFIX_PATH="$HOME/deps" \
  -DCMAKE_C_COMPILER=clang -DCMAKE_CXX_COMPILER=clang++ -DCMAKE_EXE_LINKER_FLAGS_INIT="-fuse-ld=lld" \
  -DCMAKE_MODULE_LINKER_FLAGS_INIT="-fuse-ld=lld" -DCMAKE_SHARED_LINKER_FLAGS_INIT="-fuse-ld=lld"
cmake --build build --parallel
./build/bin/goosestation-qt
```

CI adds `-DCMAKE_INTERPROCEDURAL_OPTIMIZATION=ON` and uses clang-21. `scripts/appimage/make-appimage.sh` packs the
AppImage, and `scripts/flatpak/` holds the Flatpak manifest.

## macOS

Requirements: Xcode 16 or later (Qt 6.12 needs the macOS 15 SDK), CMake and Ninja (`brew install cmake ninja`).

```bash
scripts/deps/build-dependencies-mac.sh "$HOME/deps"
cmake -B build -G Ninja -DCMAKE_BUILD_TYPE=Release -DCMAKE_PREFIX_PATH="$HOME/deps"
cmake --build build --parallel
open build/bin/GooseStation.app
```

CI builds a Universal app with `-DCMAKE_OSX_ARCHITECTURES="x86_64;arm64" -DENABLE_OPENGL=OFF
-DCMAKE_INTERPROCEDURAL_OPTIMIZATION=ON`. A local build keeps OpenGL, which the Mac offers besides Metal and
MoltenVK. A local build isn't signed, so a codesign error at the end of the build is harmless.

## CMake options

All in `CMakeModules/GooseStationBuildOptions.cmake`, plus `USE_EMUSYNC` in `CMakeModules/EmuSync.cmake`:

| Option | Default | What it does |
|---|---|---|
| `BUILD_QT_FRONTEND` | ON | The Qt app (with Big Picture). |
| `BUILD_TESTS` | OFF | Adds the `common-tests` target (built only when asked for). |
| `BUILD_REGTEST` | OFF | Builds `goosestation-regtest`, the headless runner for frame checks. |
| `ENABLE_OPENGL`, `ENABLE_VULKAN` | ON | The OpenGL and Vulkan renderers. D3D11 and D3D12 (Windows) and Metal (macOS) have no switch. |
| `ENABLE_X11`, `ENABLE_WAYLAND` | ON | Linux window systems. |
| `USE_EMUSYNC` | ON | Memory card sync, through the emusync library. |
| `BUILD_NOGUI_FRONTEND` | OFF | Left over from upstream: its folder isn't in this tree, so don't turn it on. |

## Tests

### Unit tests (`common-tests`)

GoogleTest, covering `src/common`, `src/util` and `src/core` (the patches, game database, post-processing, audio,
texture cache and much more):

```bash
cmake -B build -DBUILD_TESTS=ON   # with the options above
cmake --build build --target common-tests
./build/bin/common-tests          # --gtest_filter='Patch*' for a subset
```

Some tests need data that isn't in the repository (a BIOS, a game) and are skipped without it; they say so. On Windows
the target is built by the solution as well. CI doesn't run `common-tests` yet, so run them before you push a core
change.

### Frame checks (`goosestation-regtest`)

`goosestation-regtest` runs a game without a window and dumps frames, for comparing a change against a baseline. Build
it with `-DBUILD_REGTEST=ON`, then:

```bash
python3 scripts/run_regression_tests.py -runner build/bin/goosestation-regtest -gamedir <games> -destdir <out> \
  -frames 3600 -dumpinterval 600 -renderer Vulkan
python3 scripts/check_regression_tests.py -baselinedir <baseline out> -testdir <new out> report.html
```

The script runs each game in `-gamedir` (in parallel with `-parallel N`) with the Software renderer unless told
otherwise. The runner needs a BIOS: in the user directory's `bios` folder, or with `-setting
BIOS/SearchDirectory=<folder>` when you run `goosestation-regtest` itself (`-help` lists its options). Things that bite:

- **The `-dumpdir` folder must exist** when you run the runner yourself (the script makes it); without it the runner
  stops without a word.
- **It reads and writes the normal user directory**, so run it with a throwaway `HOME` (Linux, macOS) or a portable
  folder, never your own settings. Each game's log is `goosestation.log` in its dump folder: read that, not the
  console, which loses errors.
- **It has no window**, so post-processing (which needs one) never runs in it.
- **With no input, runahead never replays**: a check of runahead or rewind needs input during the run.
- On macOS, `build/bin/resources` must reach `data/resources` (the app bundle has its own copy; the runner doesn't).

### Script tests and checks

| Command | What it checks | CI |
|---|---|---|
| `python3 -m unittest discover -s scripts/qt/tests -t scripts/qt` and `python3 scripts/qt/check_ui_layouts.py src` | No two widgets of a Qt `.ui` grid share a cell. | linux-build |
| `python3 -m unittest discover -s scripts/release/tests -t scripts/release` | The release notes script. | versioned release runs |
| `python3 -m unittest discover -s scripts/gamedb/tests -t scripts/gamedb` and `python3 scripts/gamedb/gamedb_check.py`, plus `yamllint` on the two database files | The game database ([gamedb.md](gamedb.md)). | gamedb-lint |

### Formatting

C++ follows `.clang-format` (120 columns). CI doesn't enforce it, so format the lines you change (`git clang-format`
does just those) rather than whole inherited files. Kotlin follows ktlint ([android.md](android.md)).
