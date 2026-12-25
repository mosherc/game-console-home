# Nintendo Switch 2

[All themes](../../../../../../../../../README.md)

![The home screen, with an app selected](screenshots/home.webp)

The Switch 2's startup and HOME Menu, with your TV's apps where the software goes. The logo's animation follows the
console's frame by frame. Like the console, the HOME Menu has no music. The choice of user is left out.

## What's where

- **Your icon** (Up from the row): your page, with what you've opened lately and your friends.
- **The row**: the first twelve of your games, apps, HDMI inputs and Live TV in the shared sort's order. View More
  has them all, by kind.
- **The dock**, left to right:

| Button | Opens |
| --- | --- |
| Nintendo Switch Online | The launcher's other consoles, your games' achievements and your friends |
| GameChat | Your friends |
| News | Your Watch Next shows |
| Nintendo eShop | The TV's app store |
| Album | The TV's screen saver, where its photos are |
| GameShare | The HDMI inputs |
| Controllers | The TV's settings for remotes and controllers |
| Virtual Game Cards | Your games |
| System Settings | Basic White or Basic Black, the other consoles, sorting, hidden apps, sound and TV settings |
| Sleep Mode | Sleep Mode, Turn Off and Restart |

The profile, friends and achievements are your Xbox ones
[if you've added a key](../../../../../../../../../README.md#optional-extras). Sleep Mode starts the TV's screen saver.
An app can't switch a TV off, so Turn Off only blacks out the picture, and Restart replays the startup.

| Startup | News, in Basic White |
| --- | --- |
| ![The logo as the Joy-Cons lean out](screenshots/startup.webp) | ![The News page's cards](screenshots/news.webp) |

| System Settings | Sleep Mode |
| --- | --- |
| ![The Themes section of System Settings](screenshots/settings.webp) | ![The Sleep Mode panel over the home screen](screenshots/sleep-mode.webp) |

## Controls

| Button | Does |
| --- | --- |
| Any button during the startup | Skip to the home screen |
| Menu, Start or X | Options for the selected app |
| L1 / R1 | Change tab in View More |
| Guide, or yellow on a remote | HOME: back to the home screen from any page |

## For developers

`Switch2Theme` is the entry point and `Switch2View` draws the screen. Everything on it is drawn in code from
measurements of the console, but for the logo's lettering. The scripts that made its sounds, typeface and lettering are
in [`tools/switch2`](../../../../../../../../../tools/switch2).
