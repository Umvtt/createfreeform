# How Freeform's blocks look

## Rights
- Create's code is MIT. Everything under its `src/main/resources/assets/` (textures and model files) is **all rights reserved** (Create's `LICENSE.md`, branch mc1.21.1/dev, read Dec 26). So no Create texture or model file is copied, traced or edited into this repo.
- Our models may name a Create texture, such as `create:block/andesite_casing`. The game then loads it from the player's own copy of Create; we ship nothing of theirs. Other addons work this way too (Crafts & Additions, Steam 'n' Rails). It also means a resource pack that repaints Create repaints us.
- Create's colours are matched with ramps of our own in `art/pix.py`. Shapes and drawings are ours.
- `art/mcrender.py` can draw Create's blocks next to ours for comparing. Keep those pictures out of the repo.

## Style, in short
- 16 pixels to a block, always. No smooth gradients, no half pixels in a drawing, no pure white.
- A part is a slab, post or plate, with a 2 pixel frame: dark rim, bright line inside, light from the top left.
- Materials say what a block is for: andesite and spruce-brown wood = moves things; brass and dark wood = thinks; dark metal = touches or bears; dark red = redstone or drive; green slime = glue face; warm yellow = on.
- Most of a face is quiet. One feature per side.
- Freeform's own signs: the **socket** (square hole, four brass studs; modules clip on here) and the **dark pad with a brass rim** (a scroll box shows here).

## Making them
`python3 art/make.py` writes the textures, models and blockstates. Change the description in `art/blocks_*.py`, not the JSON. Needs Python with numpy and Pillow.

## What code can rely on
All positions are in pixels, for the block facing up (six-way blocks) or north (four-way blocks), before `facing` turns it.

| block | scroll box or screen | moving part (`freeform:block/...`) |
|---|---|---|
| `route_drive` | two on each side: run mode (4, 13, 15.5), arrival (12, 13, 15.5) | `route_drive/wheel`, turns about the facing axis with the shaft; `create:block/shaft_half` at the back |
| `waypoint` | none | none; `linked` lights the four lamps |
| `carriage` | none; glue face on the facing side | none |
| six modules | one on each side, centre (8, 6, 14.5) | see below |
| `route_sequencer` | small strip on the front, 6 x 3, centre (8, 3.5, -0.5) | `route_sequencer/drum`, turns about the left-right line through y 11, z 5. The block model leaves it out, so always draw it |
| `stop_panel` | screen 10 x 5: centre (8, 11.31, 8.96), normal (0, 0.383, -0.924). Draw text 0.05 in front | none |
| `call_button` | none | none; `powered` and `lit` have their own models |

Hands and slider, drawn with `PartialRender` (modelled facing up, 0 degrees points at the north edge, more degrees run counter-clockwise seen from the front):

| part | shows |
|---|---|
| `turn_module/hand` | the turn, any angle |
| `wait_module/hand` | any angle; one round per wait looks right |
| `speed_module/hand` | 0 is normal speed, +120 slowest (green end), -120 fastest (red end) |
| `curve_module/slider` | slides -2 (large radius) to +2 (small) pixels |

On walls a six-way block stands with its model's north edge up: blockstate turns are up none, down x180, south x270, west x270 y90, north x270 y180, east x270 y270.

The rail is drawn by `RouteRailRenderer`: 4 x 4 beam, 6 x 6 collars. It runs along the plane between a node and the carriage. The carriage's underside is open 7 pixels wide both ways so it passes over; the knuckle on the drive and on every waypoint (7 x 7, up to 3.5 pixels above the block) hides the rail's ends. A rail that leaves straight out of the carriage side goes through the carriage, so a drive for a lift belongs on its side.
