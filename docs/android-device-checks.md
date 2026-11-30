<!-- SPDX-FileCopyrightText: 2026 GooseStation contributors -->
<!-- SPDX-License-Identifier: GPL-3.0 -->

# Checks on the AYN Thor

The checklist run by hand on a real device, the AYN Thor, with a Bluetooth controller and headphones. It covers what the
instrumented tests on the emulators can't (see "Testing the app" in [docs/android.md](android.md)): the device's own
controls, its GPU, the SD card, headphones and real network services. How each feature should behave is in
[docs/android-app.md](android-app.md). Run the steps for what changed.

Find the Thor's serial with `adb devices`, and allow USB debugging on the Thor when it asks. Use the serial in place
of `emulator-5554`.

You need your own BIOS image and games, kept in a folder outside the repository (`$GAMES` below; for example
`~/work/goose-test/`, holding `ps-30j.bin` and the CHDs). This isn't the test tiers' `GOOSE_TEST_DATA` folder, whose
layout is fixed (see docs/android.md). Step 7 needs a CUE/BIN game and an M3U set as well.

The BIOS and the games go on the SD card, and the data folder on internal storage. Find the SD card's folder with
`adb shell ls /storage` (a name like `1234-ABCD`). If the shell can't write to the SD card, copy the files with a
computer or a file manager instead.

```bash
export ANDROID_SERIAL=<the Thor's serial>
GAMES=<your folder of BIOS images and games>
SD=/storage/<the SD card's folder>
adb shell mkdir -p $SD/GooseStation/bios $SD/GooseStation/games /sdcard/GooseStation/data
adb push "$GAMES/ps-30j.bin" $SD/GooseStation/bios/
adb push extras/padtest/padtest.psexe $SD/GooseStation/games/
adb push "$GAMES/Ace Combat 3 Electrosphere (Disc 1).chd" $SD/GooseStation/games/
adb uninstall io.github.ilyalissoboi.goosestation.debug   # setup runs on a fresh install only
adb install android/app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell am start -n io.github.ilyalissoboi.goosestation.debug/io.github.ilyalissoboi.goosestation.MainActivity
```

Run setup with the built-in controller first (step 7's first check), picking `GooseStation/bios` and
`GooseStation/games` on the SD card and `GooseStation/data` on internal storage. Settings are changed in
`/sdcard/GooseStation/data/settings.ini`, as in "Changing settings" in docs/android-app.md: edit the app's file, since
one pushed without its `[Android] InstallID` loses its `Renderer`.

Keep a log of each session in a second terminal. `ANDROID_SERIAL` is per shell, so set it there too (or pass `-s`):

```bash
export ANDROID_SERIAL=<the Thor's serial>
adb logcat -v time > thor.log
```

The Thor's pad has no Mode button, and its D-pad sends a hat, not keys. The items that need either are done with a
Bluetooth pad that has them (a Guide or PS button, a D-pad that sends keys), or left open.

1. **padtest, with the Thor's own controls.** Start padtest from the library.
   - [ ] Each face button lights the right PS1 button: bottom = Cross, right = Circle, left = Square, top =
     Triangle. If Cross/Circle and Square/Triangle come out swapped, the pad reports Nintendo labels: note it, for
     the remap screen. Don't work around it in code.
   - [ ] L1, R1, L2, R2, L3, R3, Start, Select and the D-pad each light the right button.
   - [ ] Both sticks move their crosses and go back to 0 when let go.
   - [ ] Nothing sticks or repeats: hold each button, then let go.
   - [ ] L2 and R2 press once each, and let go cleanly, whether they're analog or digital.
   - [ ] No button leaves the game on its own; Home does, and Back, Mode or Select+Start open the in-game menu
     (step 9). Note any other button that sends Back.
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
   - [ ] Full speed: the OSD's speed stays at 100%, and `V:` is about 59.9.
   - [ ] No audio crackle.
   - [ ] Plug headphones in mid-game, then unplug them: the sound moves over each time, with no crash and no lasting
     silence. The log should have `AAudio stream disconnected, reopening it on the new output device.` each time, and
     no `Failed to reopen the AAudio stream`. When Android re-routes the stream itself, the log has neither line, and
     the reopen path isn't exercised (the Thor does this).
   - [ ] Home, then reopen the app: the game resumes where it was.
   - [ ] Screen off and back on: the game resumes, without a black screen.
   - [ ] Save to the memory card, press Home within 5 s, then swipe the app away in Recents. Start it and the game
     again: the save is there. The log has `Saving memory card to …` just after the Home.
4. **Ace Combat 3, with Vulkan.** Repeat step 3 with `Renderer = Vulkan` in the pushed `settings.ini`.
5. **The default renderer.** Push the file again with the `Renderer = …` line left out (or `Renderer = Automatic`),
   and start Ace Combat 3.
   - [ ] The log has `Allowing Vulkan as default renderer.` and `Trying to create a Vulkan GPU device...`. If it
     has `Not using Vulkan …` and `Trying to create a OpenGL GPU device...` instead, note the GPU name it logs.
6. **Afterwards.**
   - [ ] `adb logcat -b crash -d` is empty.
   - [ ] Note the renderer lines (`adb logcat -d | grep -E "GPUDevice|Trying to create"`).
   - [ ] Note the page size (`adb shell getconf PAGE_SIZE`). The core is built for 16 KB pages, so on 4096 or 16384
     fastmem stays on and the log has no `fastmem is disabled` line.
7. **Storage, setup and the library**, with the BIOS and games on the SD card and the data folder on internal
   storage. Put a CUE/BIN game (a real one, so it boots to a picture) and an M3U set in the games folder first.
   - [ ] The whole setup with the built-in controller, run before step 1: the D-pad moves between the buttons, A
     presses them, B goes back a step, and the focused button has a visible ring. Touch only in the system picker,
     if it needs it. The library then lists every game.
   - [ ] The CUE/BIN game, the M3U set and the CHD each boot from the library.
   - [ ] Save on a memory card in a game. `/sdcard/GooseStation/data/memcards/` has the change within 5 s. A
     `.goosetmp` may show up between the steps of a write, but none is left behind.
   - [ ] Home mid-game, replace the card in the folder with `adb push`, then reopen. The game keeps its card. After
     exiting the game, the working copy has the folder's version
     (`adb shell run-as io.github.ilyalissoboi.goosestation.debug md5sum "files/data/memcards/<the card>"`).
   - [ ] Delete a save state from the folder, then reopen: it's gone from the working copy
     (`adb shell run-as io.github.ilyalissoboi.goosestation.debug ls files/data/savestates`).
   - [ ] Move the data folder away (`adb shell mv /sdcard/GooseStation/data /sdcard/GooseStation/data-away`), then
     save on a memory card. The unreachable banner shows, and the save stays in the working copy. Move it back and
     reopen the app: the save reaches the folder, and the banner goes.
   - [ ] Remove the SD card mid-game, a moment after a memory card save. The game stops, and the library says "The
     SD card was removed, so the game was stopped. Its memory cards are saved on this device."; the app isn't killed
     (no `exited due to signal` in the log). Note what the library shows after it (a banner for the games folder, or
     none). Nothing is lost: the memory card in the data folder has the game's last save. Put the card back and
     reopen the app: the games are listed again.
   - [ ] Repeat with the data folder on the SD card. Make a `GooseStation/data` folder there, then **Settings** →
     **Folders** → **Data folder** → **Change**, pick it, and choose **Copy this device's data into it**; the app
     restarts on it. Then remove the card mid-game, a moment after a save: the game stops with the same message, the
     unreachable banner shows "(the SD card was removed)", the working copy keeps the save, and it reaches the folder
     once the card is back.
   - [ ] Kill the app during a large push. Make a 200 MB file (`adb shell "dd if=/dev/urandom
     of=/data/local/tmp/big.bin bs=1048576 count=200 && chmod 644 /data/local/tmp/big.bin"`), copy it in with
     `adb shell run-as io.github.ilyalissoboi.goosestation.debug cp /data/local/tmp/big.bin files/data/screenshots/big.bin`,
     press Home, then `adb shell am kill io.github.ilyalissoboi.goosestation.debug` once a `big.bin.goosetmp` shows in
     the folder. Start the app again: the folder has no `big.bin` that is short, no temporary document is left, and
     the next push completes.
   - [ ] Copy a desktop `settings.ini` (version 3, `Renderer = Software`, an `SDL-0` binding) into the data folder,
     then reopen. The renderer is back to Automatic, and the pad maps.
   - [ ] Boot time from the library: the time from `System: Boot Filename: …` to `AndroidHost: Game started: …` in
     the log, for Ace Combat 3 read in place from the SD card, three boots. For a baseline, also boot it from a games
     folder on internal storage (add one in **Settings** → **Folders**). This shows whether reading in place is
     slower.
   - [ ] `adb logcat -b crash -d` is empty.
8. **Settings and controls**, after step 7's setup.
   - [ ] Everything with the built-in controller alone, no touch: **Settings**, each page, every list (Renderer,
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
     loads, and "Connect a controller to set it up." on Controllers with no controller connected (the framework
     turns `BUTTON_B` into Back there). On the Thor the loading line lasts milliseconds and the built-in pad is always
     connected, so this needs another device.
   - [ ] Remap a button on the built-in pad (Controllers → Port 1 → Cross, then another button), then swipe the app
     away and start it again: the remap holds, in the page and in padtest. **Reset to defaults** restores the
     default.
   - [ ] A Bluetooth pad, connected for the first time, gets its own mapping (`'<name>' is a new controller,
     Android-<n>.` and `Added … bindings for Android-<n> to Port 1.`). Remapping it leaves the built-in pad's
     mapping alone, in the page and in padtest.
   - [ ] In Ace Combat 3, the pad's Back key, the Mode key, and holding Select+Start for a second each open the
     in-game menu, and the game doesn't react to the press: its own pause menu doesn't open after **Resume**.
     **Exit game** saves the memory card (`Saving memory card to …`), and the card reaches the data folder
     (`/sdcard/GooseStation/data/memcards/`).
   - [ ] Hold the D-pad as keys while opening the menu, let go, then **Resume**: nothing stays pressed in padtest.
     padtest can't tell keys from a hat, so check what the D-pad sends first, with `adb shell getevent -l` on the
     pad's `/dev/input/event…` (`BTN_DPAD_*` keys or `ABS_HAT0X`/`ABS_HAT0Y`), or use a Bluetooth pad whose D-pad
     sends keys. With a hat only, this item can't be done with that pad.
   - [ ] Graphics: OpenGL ES, then Vulkan, each with 4x and Show FPS, in Ace Combat 3: the OSD's `G:` and `V:` show,
     the log has the renderer's `Trying to create a … GPU device...`, and the speed stays at 100% (turn on
     `[Display] ShowSpeed` in `settings.ini` for the speed; Show FPS alone gives only `G:` and `V:`).
   - [ ] The Vulkan fallback. A real Vulkan failure can't be forced on the Thor, so this checks it with the test
     switch only: `adb shell setprop debug.goosestation.fail_vulkan 1`, then Ace Combat 3 with Vulkan. The OSD says
     "Vulkan didn't start on this device, so GooseStation is using OpenGL ES.", the game runs on OpenGL ES, and the
     Graphics page's Renderer row says so. Set it back with `adb shell setprop debug.goosestation.fail_vulkan 0`
     and restart the app.
   - [ ] BIOS: Fast boot off, start a game: the BIOS intro plays. On: it doesn't.
   - [ ] If the Thor shows the app in portrait (a large screen's orientation override), the settings pages look
     right, with nothing under the navigation bar.
   - [ ] `adb logcat -b crash -d` is empty.
9. **The in-game menu and hotkeys**, after step 7's setup. On the Thor, open the menu with Back or Select + Start,
   and move with the D-pad.
   - [ ] Every row works with the pad alone: Save state (an empty slot, then the same slot again: "Replace the save
     in slot 1?", Replace and Cancel), Load state, Fast forward (the marker), Analog mode, Screenshot, Reset console
     (Reset and Cancel), Exit game.
   - [ ] B steps out one layer at a time: the question, then the slot panel (back to its row), then the menu.
   - [ ] Nothing pressed in the menu reaches the game, and a direction or button held as it opens doesn't stick after
     Resume.
   - [ ] Exit game, then start the game again: "Resume where you left off?", with its picture and time; Resume, Start
     over and B each work.
   - [ ] Exit game again: "Replace your saved place from …?", Keep it focused. Keep it exits and the next start
     offers the old resume state's picture; Replace exits and replaces it; B stays in the game.
   - [ ] Set each hotkey on the Controllers page (Select + a face button). In padtest: Select + that button fires it,
     and padtest lights neither Select nor the button; a Select tap lights Select briefly; Select held lights it from
     about half a second; Select + Start held opens the menu without Select lighting.
   - [ ] In a game with a map or menu on Select, holding Select still shows it.
   - [ ] With the Analog mode hotkey set (Select + Square's button), a single press of that button in a game does
     nothing to the analog mode; Select + it toggles it once.
   - [ ] In a game where Square does something visible, Select + Square's button fires its hotkey and Square doesn't
     happen.
   - [ ] Scrolling: on a long settings page, the focused row stays in the middle; at the bottom the last row's ring
     shows whole, and going back up shows the page's title. The ring of a focused menu row isn't cut by the row
     below.
   - Exiting a game that's still starting (it saves no resume state) is too quick to try by hand on the Thor; it's
     covered by `InGameMenuTest.exitBeforeTheBootSavesNothing` and `GameMenuTest.gameRowsWaitForTheBoot`.
   - [ ] `adb logcat -b crash -d` is empty.
10. **Choice lists and PlayStation glyphs.**
    - [ ] On Graphics, A on each row opens its list, with the current value focused and marked. Up and down move and
      stop at the ends; A on another value picks it, and the row shows it; B closes a list with nothing changed. Left
      and right on a closed row still step.
    - [ ] On Controllers, every Port 1 row shows its PlayStation glyph (△ ○ × □ in their colours, the D-pad, sticks,
      L1–R3, Select, Start), readable with the system's largest font size; the hotkey rows keep their words.
11. **Discs, patches and cheats.** With an M3U set with its discs in the games folder, and a player's
    `cheats/<game title>.cht` in the data folder with a few codes in groups, one marked `[*]`.
    - [ ] The set is one tile (the M3U); a separate CUE copy of a disc is a tile of its own.
    - [ ] Change disc comes after Load state with "Disc 1 of 2"; its panel focuses the disc in the drive, marked
      Current; another disc goes in with "Disc 2 inserted"; B goes back to the row.
    - [ ] With disc 2 in, a slot saved on disc 1 reads "Saved · Disc 1" and loads on disc 1.
    - [ ] Patches & cheats comes after Screenshot; L1 and R1 switch its Patches and Cheats tabs; its groups, the `[*]`
      code on, long names wrapping at two lines, every row reached with the D-pad and seen whole; switching codes
      keeps the menu open; B goes back to the row, in view.
    - [ ] The switches hold across a disc change and an Exit and restart; the player's file is unchanged.
    - [ ] Nothing pressed in the panels reaches the game.
12. **RetroAchievements.** On Wi-Fi, with a RetroAchievements account and a game it knows that has leaderboards.
    - [ ] Settings → Achievements: the D-pad passes over the fields without opening the keyboard; A opens it. Sign in:
      "Signed in as …" with the points, **Sign out** focused.
    - [ ] A game start shows "You have unlocked N of M achievements…" with the game's icon, and the menu's
      **Achievements** row shows "N of M".
    - [ ] In its panel, the sections and badges scroll with the D-pad; L1 and R1 switch the tabs, and the menu stays
      still each time, its Achievements row in view, with no focus ring flashing on it.
    - [ ] A on a leaderboard: its entry count, the top 10 and your entry or "You have no entry yet"; B goes back to the
      board, and B again to the menu's row.
    - [ ] Hardcore mode on: a game with a resume state offers only **Start**; Load state, Fast forward and Patches &
      cheats are greyed with "Off in hardcore mode", and the D-pad skips them. Switch it off afterwards.
    - [ ] An unlock in play shows its card at the top centre, with its sound.
13. **The memory card editor.** With memory card sync on, press nothing that saves: leave with **Discard**.
    - [ ] Settings → Memory cards → **Manage cards**, the first row, with the number of cards; the editor shows two
      cards side by side, readable at 640 x 360.
    - [ ] L1 and R1 move between the cards, as do Left and Right at a card's edge; A on a card's name opens the list of
      cards, B closes it.
    - [ ] A on a save: its panel, Copy focused; B back to the save. Copy makes "1 change not saved".
    - [ ] Rename…: A on Title or File name opens the keyboard, docked under the app; a name that doesn't follow the
      usual pattern asks "Rename anyway?", and B goes back to the form with the name kept.
    - [ ] Export… opens the file picker and says "Exported …"; Delete keeps the save listed, greyed.
    - [ ] B with changes asks Save, Discard or Keep editing (focused); Discard leaves, and the cards are unchanged.
14. **Controller ports, rumble and macros.** With a Bluetooth controller with motors (a DualShock 4 or an Xbox pad)
    and the Thor's own controls. Note `settings.ini`'s `[Android]` and `[PadN]` before and after.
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
15. **Settings for each game.** With the Thor's own controls, and a game whose file desktop hasn't touched. Note
    `gamesettings/` in the data folder before and after.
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
16. **Save state management.** With the Thor's own controls, and two games with a key. Note the data folder's
    `savestates/` before and after.
    - [ ] In the first game, Save state, R1: the Shared tab; saving to slot 3 writes `savestate_3.sav`, and the slot
      names the game.
    - [ ] In the second game, Load state, R1, slot 3: the question names the first game, Cancel focused; Load saves the
      second game's place and starts the first from the state.
    - [ ] Load state, then **Undo load** after Load state puts the game back, "Undid the last load"; until a load it
      says "Nothing to undo".
    - [ ] In Load, X on a slot asks before deleting; Delete removes it, with its `.bak`.
    - [ ] In the library, X on a tile opens Saves; A on a slot starts the game from it, on its disc; a long press by
      touch offers Saves and Game settings.
    - [ ] With hardcore mode on (step 12): Load state and Undo load say "Off in hardcore mode", the Undo hotkey says
      "Loading a state is off in hardcore mode", and the Saves page deletes but won't start from a save.
17. **Cover downloads.** On Wi-Fi, with a library with some games that have no cover. Note `covers/` in the data
    folder before and after; the download is a real one, from the preset (GitHub).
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
18. **Release APKs and updates.** The maintainer's, with a signed release published by the release workflow
    (`docs/releasing.md`). Nothing here uses the real key off GitHub.
    - [ ] The release installs as an update over an install of the release's ID signed with the same key
      (`adb install -r goosestation-android-arm64.apk`), with nothing uninstalled: it opens on the library, scans the
      games folder, is still signed in to RetroAchievements and asks GitHub for its channel, with nothing in the crash
      log. `docs/releasing.md` says which installs have that key; any other must be uninstalled first, losing its
      app-only data.
    - [ ] GooseStation Debug (`.debug`) installs beside the release, with its own data folder.
    - [ ] After a newer signed release: at start the library shows "GooseStation 0.1-N is available". What's new lists
      the commits; B hides the banner until the next start.
    - [ ] Update: the progress and Cancel; Cancel offers it again. Update again: Android asks to allow GooseStation to
      install apps the first time (Open settings); allowed and back, the installer runs (by touch if it asks), the app
      closes, and opened again, Settings → Interface → Version shows the new number.
    - [ ] Settings → Interface → Check now on the same version: "GooseStation is up to date."; on Rolling before
      `dev` has a release: "This channel has no release yet."
