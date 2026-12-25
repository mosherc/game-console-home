# PlayStation 4

[All themes](../../../../../../../../../README.md)

![The home screen, with an app selected](screenshots/home.webp)

The PS4's home screen, from its startup to its Quick Menu, with your TV's apps where the games go. The startup
stops at the console's welcome screen until you press OK, which stands in for the PS button. The choice of user
that follows on the console is left out.

## What's where

- **The row**: What's New, then your games, apps, HDMI inputs and Live TV in the shared sort's order, then the
  Library.
- **What's New** (Down from its tile): what to carry on watching, and what was opened lately. A streaming app's
  own shows are under its tile.
- **Function area** (Up from the row): Notifications (your Watch Next shows), Friends, your profile, Trophies,
  Settings (Themes, App Sort, Hidden Apps, Music, Sound, Devices, TV Settings) and Power. The profile, friends
  and trophies are your Xbox ones
  [if you've added a key](../../../../../../../../../README.md#optional-extras).
- **Library**: everything on the TV by kind, and what was used recently.
- **Power**: Rest Mode starts the TV's screen saver. An app can't switch a TV off, so Turn Off PS4 only blacks
  out the picture, and Restart PS4 replays the startup.

| Welcome screen | Function area |
| --- | --- |
| ![The welcome screen, waiting for the PS button](screenshots/welcome.webp) | ![The function area open above the row](screenshots/function-area.webp) |

| Library | Quick Menu |
| --- | --- |
| ![The Library's grid](screenshots/library.webp) | ![The Quick Menu over the home screen](screenshots/quick-menu.webp) |

## Controls

| Button | Does |
| --- | --- |
| OK, Guide or Back on the welcome screen | Go to the home screen |
| L1 / R1 | Jump to the left or right end of the row |
| Menu, Start or X | Options for the selected app |
| Guide, or yellow on a remote | Quick Menu |

## For developers

`Ps4Theme` is the entry point and `Ps4View` draws the screen. Everything on it is drawn in code from
measurements of the console; the scripts that made its sounds are in
[`tools/ps4`](../../../../../../../../../tools/ps4).
