# Testing

Every push is compiled and tested on GitHub (`.github/workflows/build.yml`). The result page lists the tests by name; the mod file is under "Artifacts".

| What | Where | Runs |
|---|---|---|
| Unit tests: route maths, no game | `src/test/java` | `./gradlew build` |
| Game tests: a real server without a screen | `src/main/java/dev/freeform/gametest` | `./gradlew runGameTestServer` |
| A real restart: the server stops while a build moves, starts again and has to finish the trip | `RestartTests` | in every push |
| The same game tests with Sable, Aeronautics, Physics Gantry, CC: Tweaked and CC: Sable | `.github/workflows/compat.yml` | by hand, and on Mondays |

## Writing a game test
- A static method with `@GameTest(template = "floor_16x16x16")` and one `FreeformTestHelper` parameter. Any class will do.
- The template's lowest layer is y = 1, so on `floor_16x16x16` build from y = 2.
- Tests stand up to 15 million blocks from the origin. Keep positions as doubles or relative.
- Wait for a condition, not for a number of ticks: chunks load in real time.
- New empty templates: `python3 tools/make_empty_structure.py --help`.

## Honey Glue
The tests with Create Simulated's Honey Glue (`TakeApartTests.honeyGlue...`) only do something in the run beside other mods. In a normal run they pass without looking.

## What these tests can't see
Create moves a player who STANDS on a build in that player's own game, not on the test server. "A real player" below covers one player; two or more players, walking, jumping, sounds and smoothness have to be tried by people.

## A real player
`.github/workflows/client.yml` starts the real game on a hidden screen. A player stands on builds that go sideways, up, down, slanted, turn and tilt (`ClientTests`). A second part (`ScreenTests`) walks along a whole route, looks at the blocks through goggles and opens every screen with a click. The run fails if the log misses one of our pictures or models. The pictures are under "Artifacts" of the run, `all.jpg` shows them together.
