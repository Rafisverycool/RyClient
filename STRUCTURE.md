# RyClient layout

Every module is a folder. Inside it, one class runs the module (state, start/stop, tick) and the
jobs it does live in their own small files. Shared things (turning the camera, walking, menus,
data tables) live in shared folders and every module uses them.

| Folder | What's in it |
|---|---|
| `RyClient`, `RyCommands`, `RyTicks`, `RyEvents` | Startup, the `/ryclient` (`/ry`, `/h`) commands, per-tick work, screen/HUD/chat hooks |
| `rotation/` | **All camera turning.** `Rotator` is what macros call. `HumanRotation` (curves, timing, tremor, overshoot), `BlatantRotation` (instant), `PlainRotation` (foraging follow) and `RotationLearner` (learns your own flicks) are separate |
| `pathfinding/` | `Walker` + `PathSearch` (A*) + `PathSmoother`, `AotvTravel`, etherwarp (`EtherPlan`, `EtherAim`, `EtherRay`, `WarpTo`), routes (`Routes`, `RouteLoader`, `RouteCommands`, `RouteRender`), `GoTo`, `LookAt` |
| `foraging/` | `Forager` (runs it), `TreeWhitelist`, `TreeScanner`, `TreePicker`, `Chopper`, `AxeThrow`, `ForagerWalk`, `ForagerJumps`, `ForagerRoute`, `ForagerRender` |
| `mining/` | `Miner`, `MinerTargets`, `TickGlide` (break timing + insta-mine), `MiningSpeedBoost`, `MinerLearning`, `Commissions`, `MiningQol` |
| `hunting/` | `Hunter`, `MudwormHunt`, `LushlilacHunt`, `HuntWarps`, `HuntEther`, `HuntRender`, `Catcher`, `LushEsp` |
| `combat/` | `Fighter` |
| `altar/` | `macro/` the altar macro, `calc/` the profit-per-piece calculator |
| `bazaar/` | `data/` prices + recipes, `craft/` craft macro (`CraftMacro`, `CraftPlanner`, `CraftOrders`, `CraftStash`, `CraftSteps`, `AutoFlip`), `finder/` profit item finder, `flipper/` bazaar flipper |
| `bazaarunlocker/` | Bazaar Unlocker (features coming) |
| `npc/` | NPC finder, auto quest, auto dialogue, NPC wiki |
| `visuals/` | Pack Disabler, Fullbright |
| `recorder/` | `Recorder`, `Playback`, `RecordingFiles`, `RecorderRender` |
| `core/` | config, logging, failsafe guard, `inventory/` (menu step runner: `SequenceRunner`, `StepLookup`, `InventoryMoves`, `BazaarSteps`), `data/Sheet` (CSV tables) |
| `gui/` | browser-style GUI. One subfolder per module; big screens are split into one `*Page` per tab plus a `*ScreenBase` with the shared widgets |
| `mixin/` | Minecraft hooks |

## Spreadsheets (data tables)

Tables live in `src/main/resources/assets/ryclient/data/*.csv` and load through `core/data/Sheet`:
`themes.csv` (GUI themes), `mining_presets.csv`, `modules.csv` (module descriptions),
`ui_text.csv` (setting titles + descriptions), `item_aliases.csv`, `lobby_warps.csv`, `npc_warps.csv`.

To change one without rebuilding, copy it to `.minecraft/ryclient/data/` and edit it in Excel / Sheets.
