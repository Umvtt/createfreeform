# Create: Freeform - controls (draft 1, Dec 26)

Follows DESIGN.md. Covers the blocks a player uses to plan and steer a move, and every setting on them.
Code: `dev/freeform/content/{module,controls}`, `dev/freeform/client/controls`, text: `src/main/lang/controls*.json`.

## How a player customises things
Same three ways as Create, nothing new to learn:
1. **Scroll box on the block:** look at it, hold right click, drag to a value, let go. Copying with a clipboard works by itself.
2. **A screen** where a box is not enough: naming a stop, and the sequencer's list of steps.
3. **Redstone:** every module except the signal one is switched off while it is powered. So one route can turn or not turn, stop or not stop, with a lever. A signal module and a call button have their own redstone behaviour.
Goggles show what a block does right now in plain words, and why it does nothing if it doesn't (no route, switched off).

## Starting a build and taking it apart
- **Glue:** Create's Super Glue, or Create Simulated's Honey Glue (it comes with Aeronautics). Both kinds are there again after the build has become blocks.
- **Click the drive with an empty hand:** starts the build. While it moves, one click turns it into blocks at the next point where it fits, and a second click does it right away. If it isn't moving, one click is enough.
- **Sneak and right click the build with a wrench:** takes it apart right away. This needs no drive and no route.
- "Right away" means straightened up, in the nearest place where nothing is in the way: at most 8 blocks off, or at a point of its route. Nothing in the world is replaced except what you could build over yourself, like grass or water. A message tells where it went, or what is in the way if there is no room at all; then it stays a moving build.
- **The drive is broken:** the build waits 10 seconds for a new one in the same spot, which joins the old route. Then it becomes blocks by itself, at most 3 blocks off. **All waypoints are broken:** the same, but it goes on to the point ahead first.
- A build that rests but can't become blocks says why on the drive's goggles: it is tilted, it stands between two blocks, or which block is in the way.
- A build that came apart between two points has to be put back on a point of the route before it can go again.

## Modules (stick on any free side of the drive or a waypoint)
All: `facing` = away from the node, plus `powered` (added by controls; a blockstate file may leave it out). Fall off when the node is removed. Can't be put on the carriage's side or on a side with a shaft. Settings count from the next trip.

| id | scroll box | range | default |
|---|---|---|---|
| `turn_module` | four rows: on the way / on the spot, each clockwise / counter-clockwise as you look at the module; columns are degrees | 0-180, 1 degree steps, Shift snaps to 15 | on the way, clockwise, 90 |
| `wait_module` | rows: ticks, seconds, minutes | 1-60 each | 3 seconds |
| `speed_module` | speed of the leg that leaves here as a percentage of the drive's, and smoothness (time to full speed and back) | 10%-400%, 10% steps; 0-10 s, 0.25 s steps | 50%, 0.75 s |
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
- Goes inside the cabin, works standing still and while moving. Scroll on it to pick a stop, click to go. Sneak-click opens a list of all stops with lamps (red: called, yellow: the build is here), and buttons to pause and to forget all calls.
- Shows the picked stop's name, orange while it is only picked, white when the build is there or going there.
- Links itself: while moving it knows its route; standing still it uses the route it last rode on, or the nearest one within 16 blocks.
- Stop names are fetched only by players within 16 blocks who have it on screen, once a second.

## Route sequencer (`route_sequencer`)
- Against a horizontal side of the drive, `horizontal_facing` = away from the drive. Right click opens a screen with one row per step, and buttons to add, remove and move steps.
- Up to 12 steps, five on screen (scroll for more): **Go to** (stop, by name), **Next stop**, **Previous stop**, **Wait** (time), **Await redstone**, **Repeat** (from the top, N times or forever).
- Start: on a redstone pulse / runs while powered / always runs.
- Comparator gives the number of the current step. Goggles show the step and what it waits for.
- While it is there the drive only goes where it is told; call buttons and panels still work in between.

## Example: a lift that goes down diagonally, then sideways
Drive at the top, waypoint diagonally down, waypoint to the left. Stop module on the top one ("Top") and the last one ("Bottom"), curve module on the middle one. Two call buttons on the walls, a stop panel in the car. For a lift that goes by itself: a sequencer with Go to Bottom, Wait 10 s, Go to Top, Wait 10 s, start "always runs".

Sizes, scroll box places and screens follow docs/LOOKS.md and docs/SCREENS.md.

## Open
- A call button that rides on a build only works while it stands as blocks near a stop. Inside a cabin the stop panel is the right block.

## Tests
`FeatureTests` has the normal use of every block, `ControlsTests` every mistake that was fixed and the smoothness, `SequenceRunnerTest` the sequencer's steps. Still untested:
1. Every module drops when its node is broken, and can't be placed on the carriage side or the shaft side.
2. "Signal while resting" on the drive: on as soon as a carriage stands there, off when it leaves, on again when it comes back.
3. Pulse mode: one pulse per arrival, none when the build sets off for the first time.
4. A lever on the sequencer does not power the drive.
