# Screens

Drawn by `art/gui.py` (run it alone or with `python3 art/make.py gui`). Named in code by `dev.freeform.client.render.FreeformGuiTextures`; icons by `FreeformGuiTextures.Icon`.
Sheets are 256x256, 1 pixel = 1 GUI pixel. "At" is relative to `guiLeft, guiTop`; every text position is the `drawString` x, y. Buttons and scroll inputs are Create's (`IconButton` 18x18, `ScrollInput`, `SelectionScrollInput`); the inputs draw nothing themselves, so draw the text yourself. Widths include the 8 pixel tip at the bottom right; the block picture goes at (width + 6, height - 56), scale 5, as in Create.

## Text colours
| where | colour | shadow |
|---|---|---|
| title on brass header | `0x592424` | no |
| title on andesite header | `0x2F3738` | no |
| fields and stop rows | `0xFFFFEE` | yes |
| step number: normal / running / selected | `0xFFE98B` / `0x5A2F22` / `0xFFFFFF` | no |
| "Add step" | `0xE3B562` | yes |
| stop panel display | `0xFFD75A` | no |

## Route sequencer: `route_sequencer.png`
| piece | u, v, w, h | at |
|---|---|---|
| `ROUTE_SEQUENCER` background, five empty rows included | 0, 0, 228, 161 | 0, 0 |
| `.._STEP` type and value field | 0, 162, 206, 22 | 0, R |
| `.._STEP_NO_VALUE` type field only | 0, 184, 206, 22 | 0, R |
| `.._ADD` add a step | 0, 206, 206, 22 | 0, R |
| `.._RUNNING` lit frame and number pad, over a step row | 0, 228, 206, 22 | 0, R |
| `.._SELECTED` white number pad (step the footer buttons act on), over a step row | 228, 162, 17, 16 | 7, R+3 |
| `.._THUMB` | 228, 184, 5, 17 | 208, 21 to 108 |

R = 18 + 22 * row, row 0 to 4. An empty row needs no piece. Draw order: step, running or selected, text.

| in a row | at | size | text at |
|---|---|---|---|
| step number (2 digits at most) | 7, R+3 | 17x16 | centred on x 16, y R+7 |
| type input | 33, R+2 | 72x18 | 39, R+7, 62 wide at most |
| value input | 108, R+2 | 94x18 | 114, R+7, 84 wide at most (trim longer stop names) |
| "Add step", clickable | 33, R+2 | 72x18 | 39, R+7 |

| rest | at |
|---|---|
| title | centred on x 110, y 4 |
| scroll track (drawn in) | 207, 20, 7x106 |
| four icon buttons: add, remove, up, down | x 10, 30, 50, 70; y 137 |
| free footer space | x 92 to 187 |
| confirm button | 195, 137 (width - 33, height - 24) |

## Stop panel: `stop_panel.png`
| piece | u, v, w, h | at |
|---|---|---|
| `STOP_PANEL` background, six empty rows included | 0, 0, 184, 171 | 0, 0 |
| `.._ROW` | 0, 172, 148, 18 | 8, R |
| `.._ROW_HOVER` | 0, 191, 148, 18 | 8, R |
| `.._LAMP_DARK` | 152, 172, 10, 10 | 13, R+4 |
| `.._LAMP_CALLED` red | 164, 172, 10, 10 | 13, R+4 |
| `.._LAMP_HERE` amber | 176, 172, 10, 10 | 13, R+4 |
| `.._THUMB` | 192, 172, 5, 17 | 162, 20 to 119 |

R = 19 + 20 * row, row 0 to 5.

| rest | at |
|---|---|
| title | centred on x 88, y 4 |
| stop name | 34, R+5, 118 wide at most |
| scroll track (drawn in) | 161, 19, 7x118 |
| two icon buttons: clear calls, halt | x 10, 30; y 147 |
| display (drawn in), for the next stop | box 53, 147, 88x18; text 59, 152, 76 wide at most |
| confirm button | 151, 147 |

## Name a stop: `stop_name.png`
| piece | u, v, w, h | at |
|---|---|---|
| `STOP_NAME` background | 0, 0, 198, 73 | 0, 0 |

| rest | at |
|---|---|
| title | centred on x 95, y 4 |
| icon or block item, 16x16 | 10, 21 |
| text field (drawn in) | box 33, 20, 146x18; `EditBox` without border at 39, 25, 134x10 |
| confirm button | 165, 49 |

## Icons: `icons.png`
16x16 each, u = column * 16, v = row * 16. One flat colour (`e2e2e2`), no shadow, as on Create's sheet, so scroll boxes can tint them. The icon class is a subclass of Create's `AllIcons`: use it for `IconButton` and as `INamedIconOptions.getIcon()`. For "confirm" use Create's `AllIcons.I_CONFIRM`.

| row | column 0 | 1 | 2 | 3 | 4 |
|---|---|---|---|---|---|
| 0 run mode | `RUN_BACK_AND_FORTH` | `RUN_STEP` | `RUN_ON_CALL` | | |
| 1 arrival | `PLACE_EVERY_STOP` | `PLACE_AT_START` | `PLACE_NEVER` | | |
| 2 modules | `TURN_ON_THE_WAY` | `TURN_ON_THE_SPOT` | `REDSTONE_OUT` | `REDSTONE_HOLD` | |
| 3 steps | `GO_TO_STOP` | `WAIT` | `REPEAT` | `TURN_SPEED` | `HALT` |
| 4 editing | `CLEAR_CALLS` | `ADD_STEP` | `REMOVE_STEP` | `MOVE_UP` | `MOVE_DOWN` |
