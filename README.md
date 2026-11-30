<p align="center">
  <img src="data/resources/images/goosestation.png" width="200" alt="GooseStation logo: a white low-poly goose with orange beak and feet" />
</p>

# GooseStation

[Features](#features) | [Downloading and running](#downloading-and-running) | [Contributing](#contributing) | [Licence and credits](#licence-and-credits)

GooseStation is an emulator of the Sony PlayStation(TM) console for Windows, Linux, macOS and Android, made to play as
well on handhelds and TVs as on a desk: accurate by default, fast on modest hardware, and playable with a controller
alone, through Big Picture on desktop and the Android app.

GooseStation is a fork of [DuckStation](https://codeberg.org/vimuser/duckstation), taken from its last commit published under the GPLv3 (`a5bf1ba5cee7`, 2024-09-01). It adds **memory card sync**: memory cards are synchronised save by save between your devices through S3-compatible storage, using [emusync](https://github.com/ilyalissoboi/emusync). GooseStation is not affiliated with DuckStation or its developers; please do not report GooseStation issues to them.

A PS1 or PS2 "BIOS" ROM image is required to start the emulator and to play games. You can use an image from any hardware version or region, although mismatching game regions and BIOS regions may have compatibility issues. A ROM image is not provided with the emulator for legal reasons, you should dump this from your own console using Caetla or other means.

## Features

GooseStation has a full desktop frontend built with Qt, a fullscreen/TV UI ("Big Picture") based on Dear ImGui, and
its own Android app, written for controllers first with touch controls for phones and tablets.

 - Memory card sync between devices with emusync (Settings -> Memory Cards).
 - CPU Recompiler/JIT (x86-64, armv7/AArch32, AArch64, RISC-V/RV64).
 - Hardware (D3D11, D3D12, OpenGL, Vulkan, Metal) and software rendering.
 - Upscaling, texture filtering, and true colour (24-bit) in hardware renderers.
 - Accurate blending via Rasterizer Order Views/Fragment Shader Interlock.
 - PGXP for geometry precision, texture correction, and depth buffer emulation.
 - Motion adaptive deinterlacing.
 - Adaptive downsampling filter.
 - Screen rotation for vertical or "TATE" shmup games.
 - Patches: widescreen, frame-rate and display-mode codes for hundreds of games, on their own list apart from cheats, each setting the aspect ratio or overclock it needs for that game only; imports the newer community cheat format with its options ([guide](docs/patches.md)).
 - Texture packs: per-texture dumping and replacement through a hardware texture cache, playing packs published for DuckStation on desktop and Android ([guide](docs/texture-replacement.md)).
 - Post processing shader chains (GLSL, Reshade FX and RetroArch slang presets through librashader), with a shader browser and in-app downloads of the libretro, Retro Crisis, satpixie and lola-retro slang packs.
 - "Fast boot" for skipping BIOS splash/intro.
 - Save state support, with runahead and rewind.
 - Windows, Linux, macOS and Android (arm64, Android 10 or later).
 - Supports reading directly from CD, bin/cue images, raw bin/img files, MAME CHD, single-track ECM, MDS/MDF, and unencrypted PBP formats.
 - Preloading of disc images to RAM to avoid disk sleeping hitches.
 - Automatic loading/applying of PPF patches.
 - Direct booting of homebrew executables.
 - Direct loading of Portable Sound Format (psf) files.
 - Time stretched audio when running outside of 100% speed, and surround sound expansion.
 - Digital and analog controllers for input (rumble is forwarded to host).
 - GunCon and Justifier lightgun support (simulated with mouse).
 - NeGcon support.
 - Automatic content scanning - game titles/hashes are provided by redump.org.
 - Optional automatic switching of memory cards for each game.
 - Supports loading cheats from existing lists.
 - Memory card editor and save importer.
 - Emulated CPU overclocking.
 - Integrated and remote debugging.
 - Multitap controllers (up to 8 devices).
 - RetroAchievements, without a connection too ([below](#retroachievements-without-a-connection)).
 - Video capture with Media Foundation (Windows) and [FFmpeg](https://www.ffmpeg.org/) (All Platforms) backends.

## System Requirements
 - Windows 10 (1809) or later, macOS 14.4 or later, or a Linux distribution as recent as Ubuntu 22.04 (the oldest each supports with Qt 6.12).
 - A CPU faster than a potato. But it needs to be x86_64 (SSE4.1), AArch32/armv7, AArch64/ARMv8, or RISC-V/RV64.
 - For the hardware renderers, a GPU capable of OpenGL 3.1/OpenGL ES 3.1/Direct3D 11 Feature Level 10.0 (or Vulkan 1.0) and above. So, basically anything made in the last 10 years or so.
 - An SDL, XInput or DInput compatible game controller (e.g. Xbox or PlayStation pads). DualShock 3 pads need a driver on Windows.
 - Android: a 64-bit ARM device with Android 10 or later.

## Downloading and running
GooseStation is in early development. Its versions are published as [releases](https://github.com/ilyalissoboi/goosestation/releases/latest), such as GooseStation 0.3.1. Between them, newer builds go to the [preview release](https://github.com/ilyalissoboi/goosestation/releases/tag/preview), which is replaced by hand from time to time; its title gives the version, such as `0.3.1-12`. Or [build it yourself](docs/building.md).

| Platform | Download |
|---|---|
| Windows x64 | `goosestation-windows-x64-release.zip`: extract it to a folder and run `goosestation-qt-x64-ReleaseLTCG.exe`. |
| Windows ARM64 | `goosestation-windows-arm64-release.zip`, the same way. |
| Linux x86_64 | `GooseStation-x64.AppImage`: make it executable (`chmod +x`) and run it. `goosestation-x64.flatpak` installs with `flatpak install --user goosestation-x64.flatpak`. |
| macOS (Universal) | `goosestation-mac-release.zip`: extract it and move `GooseStation.app` to Applications. The app is not notarized yet, so the first time, right-click it and choose Open. |
| Android (arm64) | `goosestation-android-arm64.apk`: open it on the device and allow installing apps from your browser or file manager when Android asks. Needs Android 10 or later on a 64-bit ARM device. |

The Windows, macOS and AppImage builds, and the Android app, can update themselves from the preview release (Help > Check for Updates; on Android, a banner in the library).

GooseStation keeps its own settings, memory cards and save states, separate from DuckStation's (see [User directories](#user-directories)).

### LibCrypt protection and SBI files

A number of PAL region games use LibCrypt protection, requiring additional CD subchannel information to run properly. libcrypt not functioning usually manifests as hanging or crashing, but can sometimes affect gameplay too, depending on how the game implemented it.

For these games, make sure that the CD image and its corresponding SBI (.sbi) file have the same name and are placed in the same directory. GooseStation will automatically load the SBI file when it is found next to the CD image.

For example, if your disc image was named `Spyro3.cue`, you would place the SBI file in the same directory, and name it `Spyro3.sbi`.

CHD images with built-in subchannel information are also supported.

## RetroAchievements without a connection

Nothing earned is lost for want of a connection, on desktop (Qt and Big Picture) and Android alike. Every unlock and
leaderboard entry is written to `achievements/queue.json` in the user directory before it's sent, and sent later if it
can't go now (the queue never holds the login token). Without a connection you stay signed in and GooseStation tries again
every two minutes and at each game start. A game started online once can start offline too, in casual mode, from the
achievement set saved then. The settings, Big Picture's pause menu and the achievements screen say what's waiting to
be sent.

## Contributing

Contributions are welcome. Start with [CONTRIBUTING.md](CONTRIBUTING.md): the clean-room rule (nothing from
DuckStation after the fork), licence headers, tests and how pull requests are written. Then:

- [docs/building.md](docs/building.md): building and testing on Windows, Linux and macOS.
- [docs/android.md](docs/android.md): building and testing the Android app.
- [docs/README.md](docs/README.md): every other guide, from the design system to the release process.
- [AGENTS.md](AGENTS.md): the guide for AI coding agents.

## User Directories
The "User Directory" is where you should place your BIOS images, where settings are saved to, and memory cards/save states are saved by default.
An optional [SDL game controller database file](#sdl-game-controller-database) can be also placed here.

This is located in the following places depending on the platform you're using:

- Windows: My Documents\GooseStation
- Linux: `$XDG_DATA_HOME/goosestation`, or `~/.local/share/goosestation`.
- macOS: `~/Library/Application Support/GooseStation`.

So, if you were using Linux, you would place your BIOS images in `~/.local/share/goosestation/bios`. This directory will be created upon running GooseStation
for the first time.

If you wish to use a "portable" build, where the user directory is the same as where the executable is located, create an empty file named `portable.txt`
in the same directory as the GooseStation executable.

## Bindings for Qt frontend
Your keyboard or game controller can be used to simulate a variety of PlayStation controllers. Controller input is supported through DInput, XInput, and SDL backends, chosen in `Settings -> Controllers -> Global Settings`.

To bind your input device, go to `Settings -> Controllers`. Each of the buttons/axes for the simulated controller will be listed, alongside the corresponding key/button on your device that it is currently bound to. To rebind, click the box next to the button/axis name, and press the key or button on your input device that you wish to bind to. When binding rumble, simply press any button on the controller you wish to send rumble to.

## SDL Game Controller Database
GooseStation ships with a database of game controller mappings for the SDL controller backend, courtesy of https://github.com/mdqinc/SDL_GameControllerDB. The included `gamecontrollerdb.txt` file can be found in the `resources` subdirectory of the GooseStation program directory.

If you are experiencing issues binding your controller with the SDL controller backend, you may need to add a custom mapping to the database file. Make a copy of `gamecontrollerdb.txt` and place it in your [user directory](#user-directories) (or directly in the program directory, if running in portable mode) and then follow the instructions in the [SDL_GameControllerDB repository](https://github.com/mdqinc/SDL_GameControllerDB) for creating a new mapping. Add this mapping to the new copy of `gamecontrollerdb.txt` and your controller should then be recognized properly.

SDL hints can also be set in the `[SDLHints]` section of `settings.ini`, one `NAME = value` per line. GooseStation uses SDL3, so the names are SDL3's: some SDL2 hints were renamed or removed, and those do nothing.

## Default bindings
Controller 1:
 - **Left Stick:** W/A/S/D
 - **Right Stick:** T/F/G/H
 - **D-Pad:** Up/Left/Down/Right
 - **Triangle/Square/Circle/Cross:** I/J/L/K
 - **L1/R1:** Q/E
 - **L2/R2:** 1/3
 - **L3/R3:** 2/4
 - **Start:** Enter
 - **Select:** Backspace

Hotkeys:
 - **Escape:** Open Pause Menu
 - **F11:** Toggle Fullscreen
 - **Tab:** Fast Forward (while held)
 - **Space:** Pause/Resume Emulation

## Licence and credits

GooseStation is licensed under the [GNU General Public License v3.0](LICENSE). It is based on DuckStation by Connor McLaughlin (Stenzek) and its [contributors](CONTRIBUTORS.md); their copyright notices are kept in the source files. Code DuckStation published after the fork is under other licences and is not used here.

"PlayStation" and "PSX" are registered trademarks of Sony Interactive Entertainment Europe Limited. This project is not affiliated in any way with Sony Interactive Entertainment.
