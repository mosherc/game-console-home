# PlayStation

[All themes](../../../../../../../../../README.md)

![Gran Turismo's title screen](screenshots/title.webp)

The original PlayStation's startup, then Gran Turismo. Its menus become the launcher: the companies that make your
apps are the car dealers, and your apps are their cars.

## What's where

- **Quick Arcade**: a short way to everything, by Games, Video, Music, Apps, Consoles and Live TV, with the apps
  turning on the game's turntable.
- **Gran Turismo**: the city map.

  | Place | What it is |
  | --- | --- |
  | Dealers | Up to ten app makers, each with its apps. Tune Up has information, delete and hide |
  | Home | Garage, Load & Save (switches theme) and Trade (hidden apps) |
  | Go Race | GT League: games. Event: HDMI inputs. Time Trial: Live TV. Spot Race: the last eight opened |
  | Machine Test | The TV's own figures: model, Android version and free storage |
  | License | The TV's settings |
  | Car Wash | The screen saver |
  | Video Shop | Watch Next, when there is any |

- **Replay Theater**: Live TV.
- **Option**: Theme, App Sort, Music and Scanlines.

| Quick Arcade | The city |
| --- | --- |
| ![Quick Arcade](screenshots/quick-arcade.webp) | ![Gran Turismo's city map](screenshots/map.webp) |

| A dealer | Startup |
| --- | --- |
| ![An app maker as a dealer](screenshots/dealer.webp) | ![The PlayStation startup](screenshots/boot.webp) |

The picture has a CRT's scanlines, left out here; Option turns them off.

The title is silent, as in the game. Everywhere else plays the music the game plays there.

## Controls

| Button | On a remote or keyboard | Does |
| --- | --- | --- |
| Cross | OK, Enter | Select |
| Circle | Back, Esc | Back |

## For developers

`Ps1Theme` is the entry point, `Boot` draws the startup, and each screen is a page. `Makers` groups apps by the
company that makes them, and has unit tests. The scripts that measured and built its artwork are in
[`tools/ps1`](../../../../../../../../../tools/ps1); the design, plan and notes are in
[`docs/superpowers`](../../../../../../../../../docs/superpowers).
