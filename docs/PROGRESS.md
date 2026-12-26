# Progress

Every push is compiled and tested on GitHub Actions. What the tests do is in `src/main/java/dev/freeform/gametest`.

- Works in the automatic tests (a server, and one player in the real game on a hidden screen): routes in any direction, turns and tilts, curves, loops, stops, call buttons, stop panel, sequencer, signals, saving and loading on the way, waiting when something is in the way, keeping the build when the drive breaks, taking a build apart from any state, Honey Glue (beside Aeronautics), carrying mobs.
- Not tried by a person yet: how smooth it looks, walking and jumping on a moving build, sounds, several players at once.
- Changed since 0.1.0, not released yet: Honey Glue holds, any build can be taken apart, a reason is shown when it can't become blocks, builds without a drive or route no longer float forever, and a new drive joins the old route.
- Later: two exits on one waypoint.
