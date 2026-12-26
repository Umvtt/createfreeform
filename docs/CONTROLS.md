# Create: Freeform - controls (draft 1, Dec 26)

Follows DESIGN.md. Covers the blocks a player uses to plan and steer a move, and every setting on them.
Code: `dev/freeform/content/{module,controls}`, `dev/freeform/client/controls`, text: `src/main/lang/controls*.json`.

## How a player customises things
Same three ways as Create, nothing new to learn:
1. **Scroll box on the block:** look at it, hold right click, drag to a value, let go. Copying with a clipboard works by itself.
2. **A screen** where a box is not enough: naming a stop, and the sequencer's list of steps.
3. **Redstone:** every module except the signal one is switched off while it is powered. So one route can turn or not turn, stop or not stop, with a lever. A signal module and a call button have their own redstone behaviour.
Goggles show what a block does right now in plain words, and why it does nothing if it doesn't (no route, switched off).

## Modules (stick on any free side of the drive or a waypoint)
All: `facing` = away from the node, plus `powered` (added by controls; a blockstate file may leave it out). Fall off when the node is removed. Can't be put on the carriage's side or on a side with a shaft. Settings count from the next trip.

| id | scroll box | range | default |
|---|---|---|---|
| `turn_module` | four rows: on the way / on the spot, each clockwise / counter-clockwise as you look at the module; columns are degrees | 0-180, 1 degree steps, Shift snaps to 15 | on the way, clockwise, 90 |
| `wait_module` | rows: ticks, seconds, minutes | 1-60 each | 3 seconds |
| `speed_module` | percent of the drive's speed for the leg that leaves here | 10%-400%, 10% steps | 50% |
| `curve_module` | radius in blocks | 1-32 | 3 |
| `stop_module` | no box: right click opens the name screen. The name shows when you look at it | 24 letters | no name (gets a number) |
| `signal_module` | icons: signal while the build rests here / pulse when it arrives or passes / hold it until powered / hold it while powered | - | signal while it rests |

Turn: more than 180 degrees = a second module on the opposite side, set to the other direction (the direction is as you look at each module, so two clockwise ones facing each other cancel out).
Goggles warn when a module can't do anything where it is: a turn module on the first point, a speed module on the last, a curve module where there is no corner or where the build stops.
`stop_module` also has `active` (the build is here). `signal_module`'s `powered` means it gives a signal (first two modes) or gets one (the hold modes).

## Call button (`call_button`)
- Click a stop or any point of the route with the button in hand, then place it, like a Display Link. Or just place it: it links itself to the nearest stop (else the nearest point) within 16 blocks. Range 128.
- Click, or a redstone pulse, does what its box says. The box only shows while you hold a wrench, so a press never opens it by accident:
  call the build here (default) / send it to the next stop / pause and go on / forget all calls.
- Calls need the drive's mode "Only when called" (a sequencer sets that by itself); in the other modes the button and panel say so.
- `lit` while its call is waiting or on its way, or while paused in pause mode. `powered` = pressed in.

## Stop panel (`stop_panel`)
- Goes inside the cabin, works standing still and while moving. Scroll on it to pick a stop, click to go, sneak-click to pause or go on.
- Shows the picked stop's name, orange while it is only picked, white when the build is there or going there.
- Links itself: while moving it knows its route; standing still it uses the route it last rode on, or the nearest one within 16 blocks.
- Stop names are fetched only by players within 16 blocks who have it on screen, once a second.

## Route sequencer (`route_sequencer`)
- Against a horizontal side of the drive, `horizontal_facing` = away from the drive. Right click opens a screen in the style of the Sequenced Gearshift.
- Up to 12 steps, five on screen: **Go to** (stop, by name), **Next stop**, **Previous stop**, **Wait** (time), **Await redstone**, **Repeat** (from the top, N times or forever), **End**.
- Start: on a redstone pulse / runs while powered / always runs.
- Comparator gives the number of the current step. Goggles show the step and what it waits for.
- While it is there the drive only goes where it is told; call buttons and panels still work in between.

## Example: a lift that goes down diagonally, then sideways
Drive at the top, waypoint diagonally down, waypoint to the left. Stop module on the top one ("Top") and the last one ("Bottom"), curve module on the middle one. Two call buttons on the walls, a stop panel in the car. For a lift that goes by itself: a sequencer with Go to Bottom, Wait 10 s, Go to Top, Wait 10 s, start "always runs".

## For looks: shapes the code uses
Model must fit these, in pixels; "node" side is where it sticks on.
- All modules, drawn for `facing=up` (node is below): plate x2-14, z2-14, y0-5. Scroll box is centred on top (8,5,8), 8x8 pixels, so keep that area flat. Stop and signal modules use the same shape.
- `call_button`, drawn for `face=floor`: x4-12, z4-12, y0-3. Vanilla button states (`face`,`facing`), `powered` = pressed.
- `stop_panel`, drawn for `horizontal_facing=north` (front is at the north side, back against the wall at z16): x1-15, y1-15, z13-16. Text is drawn by code on the front, in x2-14, y8-14; button area below it.
- `route_sequencer`: full block; `horizontal_facing` is the side with the "screen", the opposite side touches the drive.
- Tags to write (`data/minecraft/tags/block/mineable/{pickaxe,axe}.json`): all nine blocks, or they drop nothing. Item tooltips are yours as well (`looks.json`).

## Open
- Smoothness as a setting: needs `NodeSettings.easing(float blocks)` from the movement part; the speed module would get a second row for it.
- A call button that rides on a build only works while it stands as blocks near a stop. Inside a cabin the stop panel is the right block.

## Worth a game test (on top of `FeatureTests`)
1. Every module drops when its node is broken, and can't be placed on the carriage side or the shaft side.
2. A powered turn, wait or stop module does nothing; unpowered it works on the next trip. A lever on the waypoint itself doesn't switch its modules off.
3. "Signal while resting" on the drive: on as soon as a carriage stands there, off when it leaves, on again when it comes back, off when someone breaks the carriage. It never powers the drive.
4. Pulse mode: one pulse per arrival, none when the build sets off for the first time.
5. Pressing a call button in "keep moving" mode adds no call.
6. Call button whose waypoint was broken links to another point nearby on the next press.
7. A lever on the sequencer does not power the drive.
