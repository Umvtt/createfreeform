# Create: Freeform

An addon for the Minecraft mod [Create](https://github.com/Creators-of-Create/Create). A build glued to a carriage follows a route you lay with waypoints: straight, diagonal, up, down, around corners and in loops, and it can turn, tilt and roll on the way.

Minecraft 1.21.1, NeoForge, Create 6.0.10. Early version: tested by automatic checks, not played by people yet. Try it in a copy of your world.

Download: the `.jar` on the [Releases page](https://github.com/Umvtt/createfreeform/releases). It goes in the `mods` folder next to Create, on the server and for every player.

## Your first route
1. Place a **Route Drive** and give it rotation from behind. Faster rotation means a faster build.
2. Hold **Waypoints**, right click the drive, then place waypoints one after another, up to 64 blocks apart in any direction. Click the drive again to close a loop.
3. Put a **Freeform Carriage** on the front of the drive and glue your build to it with Super Glue, or with the Honey Glue of Create Aeronautics. The build turns around the carriage.
4. Right click the drive with an empty hand. It goes.

The two boxes on the side of the drive choose when it runs (all the time, one stop per redstone pulse, only when called) and when the build turns back into blocks.

## Change what happens at a point
Stick modules on the free sides of a waypoint or the drive.

| block | does |
|---|---|
| Turn Module | turns the build around the side it sits on, on the way or on the spot |
| Wait Module | waits a set time |
| Speed Module | changes the speed until the next point, and how softly it starts and stops |
| Curve Module | rounds the corner |
| Stop Module | makes the point a stop with a name |
| Signal Module | gives redstone when the build is there, or holds it until it gets redstone |

A **Call Button** calls the build. A **Stop Panel** glued inside the build picks a stop while you ride. A **Route Sequencer** against the drive runs a list of steps: go to a stop, wait, repeat.

## Good to know
- A build only turns back into blocks where it fits exactly: at a multiple of 90 degrees, with free room. Otherwise it waits as a moving build and nothing is lost.
- It passes through walls on the way, as Create's own moving builds do.
- **Taking it apart:** click the drive with an empty hand and the build turns into blocks at the next point. Click twice to do it right away. Or sneak and right click the build itself with a wrench; that always works, also without a drive.
- If you break the drive while the build is away, the build waits 10 seconds for a new one in the same spot. After that it turns back into blocks. It does the same when all waypoints are gone.
- Limits for a world are in `serverconfig/freeform-server.toml`.
- Create 6.0.10 can crash when something sits exactly in the middle of a block of any moving build. Freeform catches that.

Code is MIT, see [LICENSE](LICENSE). Not affiliated with the Create team. More: [design](docs/DESIGN.md), [progress](docs/PROGRESS.md), [tests](docs/TESTING.md).
