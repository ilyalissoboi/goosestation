<!-- SPDX-FileCopyrightText: 2026 GooseStation contributors -->
<!-- SPDX-License-Identifier: GPL-3.0 -->

# The Android app

How the Android app behaves, feature by feature. Building and testing it is in [docs/android.md](android.md), and the
checklist run by hand on a real device in [docs/android-device-checks.md](android-device-checks.md).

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

Never commit BIOS images or games: keep your own in a folder outside the repository, and push them from there.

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

### Data from the first builds

The first Android builds kept everything in the app's external files folder,
`/sdcard/Android/data/io.github.ilyalissoboi.goosestation/files` (the data root in `data`, games in `games`). The app
neither reads nor deletes it. To keep that data, copy what's in `files/data` into the data folder before setup picks it
(but `bios`: its images go in the BIOS folder, as the games go in a games folder), with a file manager on the device or
from a computer over USB: `adb` can't read the core's mode 0600 files there. Its `settings.ini` (`SettingsVersion = 1`,
upgraded to 3, with no `[Android] InstallID`) is then adapted once, as a file from another install (see "Changing
settings").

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
  the same version (`Settings::SETTINGS_VERSION`), and Android upgrades the first Android builds' version 1 files.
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
| Slang presets (libretro's `crt-royale`, `crt-geom`, `crt-guest-advanced`, `ntsc-256px-svideo`) | all run | all run |

  So under OpenGL ES (the renderer, a game's own on its pages, or Vulkan having failed) no ReShade shader is offered, and a ReShade stage
  already in the chain (from desktop, say) says "Doesn't run with OpenGL ES: post-processing stays off while it's in
  the chain.": the core turns the whole chain off with "Failed to compile post-processing shader …". A stage whose
  shader this install hasn't got says "Not found in this install's shaders: …" in the same way. Both can still be
  moved and removed. On the emulator's GPU the slowest shader took 2.2 ms a frame (`edge-smoothing/super-xbr`); under
  SwiftShader, a CPU renderer, `crt-lottes` halved the frame rate. On the AYN Thor every shader keeps the full frame
  rate.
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

  **One set of states per game.** States made before discs were grouped (earlier builds kept them under each disc's
  serial) are moved under the game's key the first time the game is played on this device, before it asks to resume: the
  newest state keeps each place, the others take the lowest free slots, and nothing is overwritten. The move is recorded
  as `migrated.<key>` in the `game` preferences, so it runs once per device. What doesn't fit, and anything desktop
  saves per disc later, is listed in Load state after the slots, under **Other saves**; loading one says "Loaded disc
  2's slot 4".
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
- **Achievements** (see "RetroAchievements") and **Settings**, the game's own settings (see "Settings for each
  game"), follow Patches & cheats.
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
keeps the same queue, in its own data folder's `achievements/`, with the same words (the desktop
[design record](superpowers/specs/2026-11-18-desktop-offline-achievements-design.md)); a desktop data folder shared
with the app shows that folder among the others, and it's never copied.

**Hardcore mode** (Settings → Achievements, off by default) starts with the next game start. While it's active the
menu's Load state, Patches & cheats and Fast forward are greyed out ("Off in hardcore mode"), no patch code applies, and
fast forward and turbo are turned off every frame (which covers the hotkeys). Saving states still works. A game with a
resume state that would start in hardcore offers only **Start**, keeping the resume state: a boot from it would turn
hardcore off (the core's `ConfirmMessage` answers yes on Android). Hardcore drops by itself a few seconds after boot for
a game RetroAchievements doesn't know, and the rows come back. GooseStation isn't registered with RetroAchievements yet
(roadmap item 6), so hardcore unlocks may not count.

**In the menu**, the **Achievements** row after Patches & cheats shows the progress ("14 of 40") or why it's off. Its
panel has Achievements and Leaderboards tabs, which L1 and R1 switch. Achievements are in rcheevos's sections by
progress (unlocked ones newest first); a leaderboard opens to its top 10 and the entries around you, fetched each time.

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

Settings → Interface has **Check for updates at start** (desktop's `[AutoUpdater] CheckAtStartup`, so a shared
folder keeps one choice), **Check now**, which says what it found, and the version. Updates come from the build's
channel, Preview, built from `master`. In a build that can't update, only the version shows.

### Known limits

- A slang preset in the data folder's `shaders/` can't refer to a pack's files by a relative path (`../shaders_slang/…`):
  Android's packs are in the app's own storage, not beside it. Presets inside a pack refer to each other as usual.

- **Post-processing:** ReShade (`.fx`) shaders don't compile under OpenGL ES: reshadefx's GLSL generator relies on
  implicit int-to-float conversions (`float / const int`), which GLSL ES rejects. They aren't offered there.
  `crt/crt-hyllian-sinc.fx` doesn't load anywhere (desktop too): `data/resources` lacks the
  `../misc/include/mask.fxh` and `geom.fxh` it includes. Slang presets run under both renderers, on the emulators
  and on the AYN Thor's Adreno 740.

- **Memory card editor:** edits held in memory are lost if Android ends the process while the app is in the
  background, without a notice afterwards. Cards from outside the data folder come in only through Import card, and
  multitap cards aren't shown.

- **Removing the SD card stops a game played from it.** Android kills any process that still has a file open on a card
  it unmounts, about 5 s after the eject begins (`exited due to signal 2`), and a game holds its disc open. So when the
  card that holds the running game, or the data folder, is ejected (`ACTION_MEDIA_EJECT`, or its unmount or removal if
  no eject came first), the app saves the game's memory cards to the working copy straight away, rather than 5 emulated
  seconds after the game's last write, stops the game, and goes back to the library: "The SD card was removed, so the
  game was stopped. Its memory cards are saved on this device." A data folder on the card stops being mirrored at once:
  the run under way stops before its next file, and the library shows the unreachable banner ("The data folder isn't
  reachable (the SD card was removed)…"). Once the card is mounted again, the next run saves the changes to it. With no
  game running, only the mirror stops. Ejecting the data folder's card stops the game even when the game itself is on
  internal storage.
- **The Vulkan fallback lasts until the app restarts.** Once Vulkan has failed, every game in that process uses
  OpenGL ES, even after `Renderer` is changed back to `Vulkan`. Each new process tries Vulkan once more, as
  `settings.ini` keeps the user's choice.
- **A controller connected during a game** has its Select held back for its hotkeys from the next game on: they're
  read as a game starts.
- **The core's screenshot message lasts 2 s,** not the 5 s it means: its duration is passed to the text's formatting
  instead (`gpu.cpp`, desktop code, left as it is).
- **The global settings pages are reachable only from the library**, not from a game: leave the game to change them. A
  game's own settings open from its menu too (see "Settings for each game").
- **Leaving during a boot freezes the UI until the boot is done.** Destroying the surface waits for the CPU thread,
  which is still booting. On the emulator, leaving during an Ace Combat 3 boot froze the UI for up to about a second,
  well under the 5 s ANR limit, but a slow first boot on a device could take longer.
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
