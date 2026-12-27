# Nintendo Wii

[All themes](../../../../../../../../../README.md)

![The Wii Menu, with a channel selected](screenshots/home.webp)

The Wii Menu, with a channel for each of your TV's apps, HDMI inputs and Live TV. The zoom into a channel, the turn of
a page and the Message Board opening follow the console's frame by frame, to its music and sounds. The health notice
waits for A, which here is OK.

## What's where

- **The channels**: twelve to a page, in the shared sort's order. HDMI inputs are Disc Channels. OK opens a channel's
  banner, where Start opens the app, and Left and Right go on to the channels either side.
- **The Wii button**: Data Management has your channels, their order and the hidden ones. Wii Settings has the other
  consoles, screen, sound, remotes, Standby, Restart and Turn Off.
- **The SD card**: the apps you've hidden. Moving a channel to the SD card hides it in every theme, and moving it back
  shows it again.
- **The envelope**: the Wii Message Board. Today's has your Watch Next shows, and each day's has a Play History of the
  apps last opened then. Left and Right go through the days.

Standby starts the TV's screen saver. An app can't switch a TV off, so Turn Off only blacks out the picture, and
Restart goes back to the health notice.

| A channel's banner | Wii Message Board |
| --- | --- |
| ![An app's banner over Wii Menu and Start](screenshots/channel.webp) | ![Shows pinned to the Message Board](screenshots/message-board.webp) |

| Wii System Settings | HOME Menu |
| --- | --- |
| ![The first page of settings](screenshots/settings.webp) | ![The HOME Menu over the channels](screenshots/home-menu.webp) |

## Controls

| Button | Does |
| --- | --- |
| OK on the health notice | Go on to the Wii Menu |
| Menu, Start or X | Options for the selected app |
| L1 / R1, or Channel down / up | Turn the page, or go to the next channel's banner |
| Guide, or yellow on a remote | The HOME Menu |

## For developers

`WiiTheme` is the entry point and `WiiView` draws the screen. Everything on it is drawn in code from measurements of
the console, and `Frames` holds the movements as the recording has them. The scripts that made its sounds and
typefaces are in [`tools/wii`](../../../../../../../../../tools/wii).
