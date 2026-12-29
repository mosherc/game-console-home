# Nintendo 64

[All themes](../../../../../../../../../README.md)

![Peach's Castle Main Hall](screenshots/castle.webp)

Super Mario 64's Peach's Castle as a 3D Android TV launcher. It starts with the spinning 3D Nintendo 64
logo and the 3D Super Mario 64 logo ("It's-a me, Mario!"), opens into the interactive stretchable 3D Mario
Head title screen (Giles Goddard's libgoddard model with spring physics and the Title Theme), and then puts
you inside Peach's Castle 1F where every installed app and HDMI input hangs on the castle walls as a
gold-framed painting. Walk Mario around like a 3D cursor and jump into any painting to ripple the canvas
and launch it, or press Start for an authentic Super Mario 64 translucent-black Pause Menu for fast
traditional navigation.

## Around the castle

| Where | What it does |
| --- | --- |
| Interactive Mario Head title screen | Move the gloved hand with the arrows; press OK on Mario's face to grab, move arrows to stretch his nose, cheeks, cap, ears or mustache, and press OK again to let go with a Boing! (hold OK + arrows also works on gamepads); move onto START + OK or press Back/Start to enter Peach's Castle |
| Main Hall & Grand Balcony paintings | Your top apps and inputs in gold frames, right ahead of the sunburst floor and up the grand central stairs |
| East & West Galleries and side rooms | Additional paintings up the side stairs and inside the Bob-omb, Snow and Fortress rooms |
| Toad (right of the sunburst) | Opens the All Apps Pause Box for quick navigation |
| Back / Menu / Start | Authentic Super Mario 64 Pause Menu: Continue, All Apps (compact Castle-style Pause Box with instant launch or Menu/X to warp to painting), Respawn at Start, Set Camera Angle (Lakitu / Mario), Watch Next, Switch Console, and Options (sound, sort, CRT 240p scanlines, Mario Face title screen, replay intro, TV settings) |

| Startup | Interactive Mario Head | Pause menu |
| --- | --- | --- |
| ![Nintendo 64 startup](screenshots/boot.webp) | ![Stretchable 3D Mario Head](screenshots/mario-head.webp) | ![SM64 Pause Menu](screenshots/pause.webp) |

## Controls

| Button | Does |
| --- | --- |
| Arrows, or W A S D | Walk and run around Peach's Castle (or move the gloved hand on the Mario Head screen) |
| OK, A, Enter or Space | Jump (including directional jumps after releasing a D-pad arrow on TV remotes, and ground-chained double/triple jumps), talk to Toad, or jump into the painting in front of you; on the Mario Head screen, toggles face grab |
| LB / RB, or Q / E | Snap Lakitu's camera left or right by 45 degrees (or switch Pause Box sections) |
| Y | Recenter Lakitu's camera behind Mario |
| Menu or X | Open App Options (Information, Delete, Hide) when facing a painting, warp Mario to a painting from All Apps, or open the Pause Menu |
| Back, Start or Guide | Open the Super Mario 64 Pause Menu (or enter Peach's Castle from the Mario Head screen) |

## For developers

`N64Theme` is the entry point, `N64WorldView` runs the 60 FPS GLES3 render thread and Mario physics,
`N64Renderer` renders the 3D N64/SM64 boot logos, the Mario Head title screen and Peach's Castle,
`N64LogoMesh` builds the 3D Nintendo 64 logo, `MarioHeadMesh` loads `mario_head.bin` and runs real-time
elastic spring-damper face stretching, `N64Gltf` and `N64Mesh` load and skin the SM64 GLB models,
`PaintingRenderer` renders the gold frames and watery ripple shader, `CastleCollision` solves 3D floors
and walls from `castle_col.bin`, `CastleLayout` places the 22 painting slots, and `N64OverlayView` draws
the gloved hand cursor, SM64 HUD, star iris transitions and Pause Menu.
