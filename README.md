# Game Console Home

[![Twelve console home screens side by side, cut by slashes](docs/splash.webp)](#the-themes)

An Android TV home screen that becomes a different games console every time the TV turns on. Thirteen themes, from
the first PlayStation to the Switch 2, each with its console's own startup, menus and sounds, and each
filled with what's really on your TV: its apps, HDMI inputs, live TV, Watch Next and settings.

## The themes

By system, in the order they were released. Each theme has its own page with screenshots, what's
where, and its controls.

| Theme | Its home screen |
| --- | --- |
| [PlayStation](app/src/main/java/com/oso/gameconsolehome/themes/ps1/README.md) | Gran Turismo's menus, with app makers as car dealers |
| [PlayStation 2](app/src/main/java/com/oso/gameconsolehome/themes/ps2/README.md) | The system menu, with apps as saves on memory cards |
| [PlayStation 3](app/src/main/java/com/oso/gameconsolehome/themes/xmb/README.md) | The XMB: the cross of icons over the wave |
| [PlayStation 4](app/src/main/java/com/oso/gameconsolehome/themes/ps4/README.md) | One row of tiles over drifting blue, with the function area above |
| [PlayStation 5](app/src/main/java/com/oso/gameconsolehome/themes/ps5/README.md) | The Games and Media home, with a Control Center and Explore |
| [Xbox 360 (Blades)](app/src/main/java/com/oso/gameconsolehome/themes/blades/README.md) | The 2005 dashboard's five blades |
| [Xbox 360 (NXE)](app/src/main/java/com/oso/gameconsolehome/themes/nxe/README.md) | The 2008 New Xbox Experience: channels of receding panes |
| [Xbox 360 (Metro)](app/src/main/java/com/oso/gameconsolehome/themes/metro/README.md) | The 2011 dashboard's pages of tiles |
| [Nintendo 64](app/src/main/java/com/oso/gameconsolehome/themes/n64/README.md) | Super Mario 64's Peach's Castle in 3D, where each painting is an app you jump into |
| [Game Boy Color](app/src/main/java/com/oso/gameconsolehome/themes/gbc/README.md) | Pokemon Crystal's Goldenrod City, to walk around |
| [Game Boy Advance](app/src/main/java/com/oso/gameconsolehome/themes/gba/README.md) | Pokemon Emerald's Slateport City, to walk around |
| [Nintendo Wii](app/src/main/java/com/oso/gameconsolehome/themes/wii/README.md) | The Wii Menu's channels, with their banners, the Message Board and the HOME Menu |
| [Nintendo Switch 2](app/src/main/java/com/oso/gameconsolehome/themes/switch2/README.md) | The HOME Menu's row of software over its dock, in Basic Black or Basic White |

## How it works

- **A console a day.** Each time the TV turns on (a restart, or the screen off for a minute or more) it gets the
  next theme, in the order above. Every theme can switch to any other; a theme you pick lasts until the TV next
  turns off, and the rotation carries on from where it was.
- **The startup** plays once each time the TV turns on, if Home is on screen within 15 seconds. Any theme you
  switch to plays its own.
- **Shared between themes:** which apps are hidden, how apps are sorted (Last Opened, Most Opened or
  Alphabetical), and when each was last opened.
- **Watch Next:** the shows your streaming apps have you part way through appear in every theme, once you
  [allow it](#optional-extras).
- **Screen saver:** after ten minutes without a key the picture dims. The next key only wakes it.
- **Web games:** Need for Speed Underground 2 opens in [Cromite](https://github.com/uazo/cromite) if it's
  installed, or in the launcher's own player. If G1R Deluxe is installed, its Pokemon games are listed one by one.

## Build and install

Needs JDK 17, the Android SDK (platform 34), `adb`, and ADB debugging turned on on the TV. The TV needs
Android 9 or later. It's been used on a Sony BRAVIA VH1 (Android 12) and a BRAVIA 4K GB (Android TV 9).

```bash
TV_HOST=192.168.1.50 ./install.sh
```

This builds a debug APK, installs it beside your current launcher (it replaces nothing) and makes it the Home
app. To go back, make your previous launcher Home again:

```bash
adb shell cmd package set-home-activity <your.launcher.package>/.MainActivity
```

To update a TV that already has it, or to try it in an Android TV emulator, build and install without changing
the Home app:

```bash
./gradlew assembleDebug && TV=emulator-5554 tools/install-tv.sh
```

### Optional extras

**Watch Next.** Home asks once, the first time you come back to it from an app, if it may read the TV's
listings. If you said no, or the question never came up, allow it over ADB:

```bash
adb shell pm grant com.oso.gameconsolehome android.permission.READ_TV_LISTINGS
```

**Your Xbox profile.** The three Xbox themes show a made-up gamer unless you give them yours, through
[OpenXBL](https://xbl.io). Sign in there with your Microsoft account, create a personal API key on
[your dashboard](https://xbl.io/dashboard), and put it in `local.properties` before building:

```bash
sed -i '' '/^openxbl\.key=/d' local.properties && echo 'openxbl.key=PASTE_KEY_HERE' >> local.properties
```

Your gamertag, picture, gamerscore, friends, games and achievements are then fetched once each time the TV turns
on, and kept on the TV in between. Without a key nothing is fetched. Git ignores `local.properties`, but the key
is built into the APK, so don't share an APK you built with one.

**The remote's Settings button.** With the stock launcher disabled this button may do nothing. A small
accessibility service opens TV Settings for it, and makes a keyboard's Esc go back in every app. It reads no
screen content, and stays off unless you turn it on (this replaces any other accessibility service that's on):

```bash
adb shell settings put secure enabled_accessibility_services com.oso.gameconsolehome/com.oso.gameconsolehome.KeyHelperService
adb shell settings put secure accessibility_enabled 1
```

### Permissions

| Permission | For |
| --- | --- |
| Internet | The Internet Browser, web games, and the Xbox profile if you add a key |
| Network state | The PlayStation 2 theme's Network Settings line |
| Request delete packages | Delete in an app's options; Android asks you to confirm |
| TV listings, program guide | Watch Next |

## Controls

A TV remote, a game controller and a keyboard all work in every theme, at the same time. The arrows, OK and
Back do what you'd expect; Menu opens an app's options (information, delete, hide). Each theme's page lists what
else it uses.

On a keyboard, press **H** to see the controls:

| Key | Does |
| --- | --- |
| Arrow keys | Move |
| Enter / Space | Select (A) |
| Esc / Backspace | Back (B) |
| G | Guide |
| X, Y | X and Y buttons |
| M | Menu |
| Q / E | Previous / next (LB / RB) |
| Tab | Start |

## Changing it

- **A theme** is a folder in [`themes/`](app/src/main/java/com/oso/gameconsolehome/themes) with a class that
  implements [`Theme`](app/src/main/java/com/oso/gameconsolehome/core/Theme.java), listed in `REGISTRY` in
  [`MainActivity`](app/src/main/java/com/oso/gameconsolehome/MainActivity.java), whose order is the rotation's.
- **What the themes share** (apps, inputs, history, hidden apps, sounds, music, the CRT glass) is in
  [`core/`](app/src/main/java/com/oso/gameconsolehome/core).
- **Packages never to list** are in [`config.xml`](app/src/main/res/values/config.xml).
- **Live TV** opens the TV's tuner through the MediaTek TV app (`com.mediatek.wwtv.tvcenter`). A TV with a
  different one needs its package in
  [`Catalog`](app/src/main/java/com/oso/gameconsolehome/core/Catalog.java).
- **To see one theme** on a debug build, add `--ez intro true` to replay its startup or
  `--ez watch_next_demo true` for sample shows:

  ```bash
  adb shell am start -n com.oso.gameconsolehome/.MainActivity --es theme ps2
  ```

  The ids are `ps5`, `ps4`, `ps3`, `ps2`, `ps1`, `x360blades`, `x360nxe`, `x360metro`, `n64`, `gbc`, `gba`, `wii` and `switch2`.
- **The pictures in these pages** come from an emulator, through
  [`tools/screenshots`](tools/screenshots): `demo_apps.py` installs stand-in apps, `capture.py` takes the
  screenshots and `make_splash.py` cuts the splash.
- **Tests:** `./gradlew testDebugUnitTest`.

## Credits

This grew out of XMB Home by amachador. The other code and recreations it uses are in
[CREDITS.md](CREDITS.md). It's a private, non-commercial fan project, not affiliated with Sony,
Microsoft or Nintendo, whose trademarks and artwork remain theirs.

The code is [MIT licensed](LICENSE).
