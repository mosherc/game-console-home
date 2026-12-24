# PlayStation 3

[All themes](../../../../../../../../../README.md)

![The XMB with the Game column open over the wave](screenshots/home.webp)

The XMB as it was in the PS3's late firmware: a row of categories, a column of items in each, and the wave moving
behind them. The cold boot is drawn live and lasts about 12 seconds.

## What's where

| Column | Holds |
| --- | --- |
| Settings | The TV's settings screens, plus Theme Settings (Theme, Color), App Sort and Show Hidden Apps |
| Music | Your music apps |
| Watch Next | Shows to carry on with, when there are any |
| Video | Live TV and your streaming apps |
| TV/Video Services | HDMI inputs that aren't consoles, and every other app |
| Game | Games, and HDMI inputs with a console on them |
| Network | The Internet Browser and Internet Search, driven with an on-screen pointer |
| Users, Photo, PlayStation Network, Friends | There for the look: they hold the console's own entries, which have nothing to open on a TV |

It opens on Game the first time, then on the column you last used.

| Video | Options |
| --- | --- |
| ![The Video column](screenshots/video.webp) | ![The options panel for an app](screenshots/options.webp) |

## The background

The PS3 changed colour every month and got lighter and darker through the day, and so does this: the colours are
measurements of the console's for each month, at every half hour. Settings > Theme Settings > Color can fix one
month instead, or the original look. The wave and its sparkles are drawn with OpenGL ES 3 at 30 frames a second.

## Controls

| Button | Does |
| --- | --- |
| Back or Left | Leave a submenu |
| Menu, Y, or hold OK | Options: resume a show, information, delete, hide |

Resting on a PS4 or PS5 input plays that console's home music.

## For developers

`XmbTheme` builds the columns, `XmbView` draws them, and `WaveRenderer` and `SplinePipeline` are the wave. It's
based on MaXMB and linkev's PlayStation-3-XMB; see [CREDITS.md](../../../../../../../../../CREDITS.md).
