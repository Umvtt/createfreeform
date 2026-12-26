# Create: Freeform - design (draft 1, Dec 26)

Goal: contraptions that move on any axis and turn, well past a cargo lift; customised through blocks; blocks that look at home beside Create's own.
Everything marked OPEN may change. The interfaces in `src/main/java/dev/freeform/api/` are the contract; ask the lead before changing them.

## Fixed facts
- Minecraft 1.21.1, NeoForge 21.1.x, Java 21, Create 6.0.10 (pack version; compile against 6.0.10-281, accept [6.0.10,6.1.0)).
- Mod id `freeform`, display name `Create: Freeform`, package `dev.freeform`. Id and name are set once, in `gradle.properties` and `Freeform.java`.
- The GitHub repo is the source of truth. Each part works on its own branch; the lead joins them into main.
- GitHub Actions compiles and tests. Before pushing, check every Create call against the real source:
  `git clone --depth 1 -b mc1.21.1/dev https://github.com/Creators-of-Create/create` (GIT_LFS_SKIP_SMUDGE=1).
- Licences: Create's and Simulated's CODE is MIT, their ART is all rights reserved. Sable is PolyForm Shield. Never copy an art file. Our models MAY point at Create's textures by name (`create:block/andesite_casing`), since Create is always installed.

## Base: Create's own contraption entity, not Sable physics
Our own `AbstractContraptionEntity` subclass, placed exactly on a computed path. Why: steady (no physics wobble), light on the server (a few numbers every few ticks, clients work out the rest), people and cargo ride with Create's own collision, storage/seats/drills/doors keep working, and it only needs Create. It must still load beside Sable/Aeronautics (smoke test in CI).
Closest existing things: gantry (one straight shaft), elevator (vertical), Physics Gantry (straight, physics), Movable Tracks (trains rails), Lift n' Load (a physics lift). None follows a free 3D route with turns.

## How it plays
1. Place a **Route Drive** and give it rotation. RPM = travel speed (RPM/512 blocks per tick), and turning speed (RPM*0.3 degrees per tick), as in Create.
2. Holding **Waypoints**, click the drive, then place waypoints anywhere up to 64 blocks away, in any direction. Each one links to the last. Clicking the drive again closes a loop. A rail is drawn between them.
3. Put a **Carriage** on the drive's face and glue the build to it. The carriage is the pivot: the build moves with it and turns around it.
4. Customise by sticking **modules** on the free sides of a waypoint (or the drive). A module on top turns about the vertical axis, one on a side tilts or rolls: the side it sits on IS the axis. Each module has one of Create's scroll boxes.
5. Redstone, call buttons, a stop panel inside the cabin, or a sequencer tell it where to go.

## Blocks
| id | what | blockstate properties | owner |
|---|---|---|---|
| `route_drive` | start of route, takes rotation at its back | `facing` (6) = side the carriage sits on | lead |
| `waypoint` | a point on the route | `facing` (6) = side the carriage passes on; `linked` (bool) | lead |
| `carriage` | pivot, holds the build | `facing` (6) = away from the node | lead |
| `turn_module` | turn N degrees about the axis of its side; on the way or on the spot | `facing` (6) = away from node | controls |
| `wait_module` | wait N seconds | same | controls |
| `speed_module` | speed multiplier for the leg that leaves here | same | controls |
| `curve_module` | round the corner, radius N | same | controls |
| `stop_module` | makes the point a named stop | same, `active` (carriage is here) | controls |
| `signal_module` | redstone out while the carriage is here, or hold it until powered (option) | same, `powered` | controls |
| `call_button` | on a wall near a stop, linked to it, calls the carriage | `face`/`facing` as vanilla buttons, `powered`, `lit` (called) | controls |
| `stop_panel` | glued inside the cabin, pick a stop while riding | `horizontal_facing`, | controls |
| `route_sequencer` | sits against the drive; list of steps (go to stop, wait, repeat), screen like the Sequenced Gearshift | `horizontal_facing`, `powered` | controls |
Smooth starts and stops are built in (lead); strength OPEN.

The drive has two scroll boxes (lead): run mode (`RunMode`) and what happens on arrival (turn into real blocks at every stop / only at the start / never).

## Interface core <-> controls
Read the files in `dev/freeform/api/`:
- `NodeModule`: a module's block entity implements it. The node looks at its 6 neighbours, and calls `contribute(NodeSettings)` when a route is read, `onArrive/onDepart/holdsDeparture` as the carriage comes and goes.
- `RouteHandle`: everything a button, panel, or sequencer may ask or tell a route. Get one with `RouteHandle.ofNode(level, nodePos)` or, from inside a moving build, `RouteHandle.ofEntity(entity)`.
- `RouteController`: marker for a block entity that takes over the run mode (the sequencer).
A route node is re-read whenever the carriage starts from a stop, so a changed scroll box counts from the next trip.

## Interface core <-> looks
- Drawing the rail: `RouteNode.railPoints()` gives points along the leg from this node to the next, relative to the node's block corner, client side, cached. The looks thread owns `dev/freeform/client/render/RouteRailRenderer` (a static `render(RouteNode, float pt, PoseStack, MultiBufferSource, int light)`), and the lead calls it.
- Moving parts: the drive has a shaft half at its back (Create's `AllPartialModels.SHAFT_HALF`); the lead wires renderers, looks makes extra partial models if wanted (declare them in `dev/freeform/client/FreeformPartials`).

## Who owns which folder (nobody edits another's)
- **Lead:** `build.gradle, settings.gradle, gradle.properties, gradlew*, gradle/`, `src/main/templates/`, `src/main/java/dev/freeform/{Freeform,FreeformClient}.java`, `dev/freeform/{api,core,registry,content/drive,content/waypoint,content/carriage,content/contraption,network}`, `src/main/lang/core.json`, `src/test/java/dev/freeform/core`.
- **Controls:** `dev/freeform/content/{module,controls}`, `dev/freeform/client/controls` (screens), `src/main/lang/controls.json`. One entry class `dev/freeform/content/controls/FreeformControls` with `static void register()` (blocks, items, block entities, packets) and `static void registerClient()`; the lead calls both.
- **Looks:** `src/main/resources/assets/freeform/{blockstates,models,textures,ponder}`, `src/main/resources/data/freeform/{recipe,loot_table}`, `src/main/resources/data/minecraft/tags`, `src/main/resources/data/create/tags`, `dev/freeform/client/{render,FreeformPartials}`, `src/main/lang/looks.json` (creative tab name, tooltips).
- **Testing:** `.github/workflows/`, `src/main/java/dev/freeform/gametest`, `src/main/resources/data/freeform/structure`, `src/test/java/dev/freeform/checks`, `tools/`, `docs/TESTING.md`.
Text: each writes its own `src/main/lang/<part>.json`; the build merges them into `assets/freeform/lang/en_us.json`. No datagen: write JSON files by hand (Registrate is used for registering only).
Registering: use the shared `Freeform.REGISTRATE` (a `CreateRegistrate`).

## OPEN
- Whether the build stops when it hits blocks (first version: passes through, like trains and bearings do).
- Junctions (a waypoint with two exits).
- Placing back into real blocks only works where the total turn is a multiple of 90 degrees; elsewhere the build waits as a moving contraption.
