# Checks panel — design

Date: 2026-11-30
Branch: `feat/checks-panel` (from `local/all-height-fixes`)

## Problem

The editor's network checks hide in the Scan menu and only run on a click: scan for
overlapping nodes, merge them, fix invalid node heights, centre out-of-bounds nodes. The
heightmap and its scale are only visible in the log or the Debug menu. Users find out
about a broken heightmap (issues #112, #114) or stray nodes only when the game misbehaves.
All these checks are fast enough to run on their own.

## What exists today (read from the code)

| Menu item | What it does |
|---|---|
| Scan For Overlapping Nodes | Asks a distance (default 0.1 m), builds a KD-tree and marks every node that has another node close by with the overlap warning icon. **Bug:** the search ignores the typed distance and always uses 0.1 m. |
| Merge Overlapping Nodes | Asks to confirm (not undoable), saves `<config>_mergeBackup.xml`, then folds every marked node's neighbours into it, keeping all connections. Only merges nodes marked by a previous scan. |
| Fix Invalid Nodes Height | Asks to confirm, then sets to the terrain height every node with Y non-finite, Y <= 0 (legacy Y = -1 included) or more than 2 m under the heightmap. One undo step; the fixed nodes are selected. Needs a heightmap. |
| Centre Out-Of-Bounds Nodes | A node is out of bounds when its X or Z lies outside the map, i.e. beyond ±(map image width / 2 × map scale) metres (±1024 m on a 2 km map). After a confirm showing the bounds, every such node is moved to X = 0, Z = 0 (the map centre), keeping its height, in one undo step, and the view jumps to the centre. The moved nodes then sit on top of each other, so they also show up as overlapping. |

There is **no overlap-distance setting in the Settings window** on this branch or upstream;
the only distance is the field in the scan dialog, and it is ignored.

## Decisions

1. **A "Checks" panel**, a `DockablePanel` like Help and Legend (`ViewItem.CHECKS_PANEL`,
   `PanelState("ChecksPanel", visible by default)`, a View menu checkbox, hidden on the
   start page).
2. **Three groups by need** (revised the same day at Géraud's request): « Node heights »
   gathers checks 1 to 3 below, with one status for the group (the worst of the three: error,
   then warning, then ok), one verdict line per check with its own small icon, and the Fix
   button; « Overlapping nodes » holds check 4; « Nodes outside the map » holds check 5.
   The five checks themselves, each with status icon (ok / warning / error / not applicable), a
   one-line verdict, a short plain explanation, an action button where one exists, and a
   clickable count that selects the offending nodes and centres the view on the first one.
   1. *Heightmap*: present or not, 8-bit RGB or 16-bit grey, pixel size. Error when missing.
   2. *Heightmap scale*: the divisor the editor estimated when the heightmap loaded. 1 is
      ok; 2–64 is a warning (legacy maps); non-finite or above 64 is an error (the #112
      symptom was `Integer.MAX_VALUE`). Not applicable without a heightmap.
   3. *Node heights*: counts nodes with Y = -1, other Y <= 0 or non-finite, and nodes more
      than 2 m under the terrain, with the exact rule of the old menu item. Button "Fix"
      runs the existing undoable fix. Not applicable without a heightmap, nor while the
      heightmap scale is broken (every node would be judged against wrong terrain heights).
   4. *Overlapping nodes*: number of nodes with another node within the overlap distance
      (3D). The distance field lives in the panel and is saved in `EditorConfig.xml` as a new
      key `OverlapScanDistance` (default 0.1 m); the live per-node overlap marking that tools
      already do follows the same value. Buttons "Scan" (mark the overlaps on the map) and
      "Merge" (scan, then the existing merge with its confirm and backup) side by side.
   5. *Out-of-bounds nodes*: count, the two-sentence explanation of the table above,
      button "Delete" (removes the nodes and
      their connections after a confirmation, one undo step).
3. **Automatic runs.** A 250 ms Swing timer watches a fingerprint of everything the checks
   read: the road map, the node list and its size, the ChangeManager version, the map image
   and heightmap objects, the heightmap scale, the map scale and the overlap distance. When
   it changes, the checks run once it has been stable for 500 ms (debounce). This covers
   config load, the async image and heightmap loads, every undoable edit and the
   non-undoable merge without hooks in those places.
4. **Off the EDT.** On the EDT the runner only copies node references and coordinates into
   arrays (a snapshot). The checks run on one daemon worker through the existing
   `AsyncLoader`, so an older run is dropped when a newer one starts. The automatic run never
   changes the network: no warning icons, no selection. Only the buttons change things.
5. **Overlap search** on the snapshot uses a uniform grid hash with cell = distance, so it
   is O(n) and thread safe; the "Scan" button keeps the existing KD-tree marking, now fed the
   panel's distance (bug fixed).
6. **Timings** are measured per check and shown in the panel footer ("checked N nodes in
   X ms"), and logged.
7. **Menus.** The panel replaces all four Scan menu items (same confirm dialogs, same undo),
   so the Scan menu is removed. The Debug menu entries stay.

## More checks (second revision)

Four groups: « Node heights », « Connectivity », « Geometry », « Nodes outside the map ».
Every line has its status, its verdict and a « Select » link; the group icon is the worst.
Links are read from `outgoing` (what AutoDrive drives); a reverse link is stored on its start
node only and is legitimate.

| Check | Rule | Status | Action |
|---|---|---|---|
| Isolated nodes | no outgoing, no incoming, no node links to it | warning | Delete isolated |
| Dead ends | reached but no way on, or a way on but never reached; destinations left out | warning | Select |
| Islands | weakly connected parts besides the largest, two nodes or more | warning | Select |
| Unreachable destinations | a destination not reachable from, or not able to reach, the largest strongly connected part | error | Select |
| Inconsistent links | self links, repeated entries, incoming entries without the matching outgoing link | warning | Fix links (one undo step) |
| Long links | longer than 30 m (3D), counted once per pair | info | Select |

Out of scope: destinations placed on unload triggers (needs game data).

### Links fixed on load (2026-12-01)

Inconsistent links are data corruption with one obvious repair, so the editor repairs them
without asking.

- When a savegame config or a Route Manager file is loaded, Fix links runs on the whole
  network right after the history is cleared. It is one undo step; undoing it gives back the
  lists exactly as read and the config unmodified.
- The config is marked modified only when something was fixed.
- The text panel says what was fixed, counted in links and per kind, the empty kinds left out:
  « Fixed 3 inconsistent links on load: 1 linked to itself, 2 stored twice. » Nothing is
  printed when the links were clean. No dialog.
- A link stored twice counts once, whether it is repeated on its start node, its end node or
  both; a self link counts once per node.
- Paste needs no repair: it copies links of the loaded network, already repaired, and there is
  no import of network data.
- The « Inconsistent links » line and its Fix links button stay, for links that appear later.
  No editor operation creates a self link: the Link tool ends a path on a second click of its
  start node, `createConnectionBetween` refuses start == target, and merges drop links between
  merged nodes.

## Speed group (third revision)

Read from FS25_AutoDrive 3.0.1.4 (`~/FS25/mods/FS25_AutoDrive.zip`):

| AutoDrive rule | Source | In the panel |
|---|---|---|
| Corner speed from the sharpest turn ahead (per node: for each arriving link the gentlest way on, the node taking the worst of these, so a wye fork is no turn): none under 5°, 60 → 12 km/h from 5° to 30°, 12 km/h to 50°, 3 km/h from 50°, times the « corner speed » setting (default 100%) | `Modules/DrivePathModule.lua:583-597`, `Settings.lua:896-905` | « Turns of 50° or more » (3 km/h, with the count over 100°) and « Turns of 30° to 50° » (12 km/h) |
| Look-ahead: 20 m × mass and speed factors, at most 20 points, at most 150 m | `DrivePathModule.lua:3-4, 453-461, 463-512` | explained, not modelled |
| Angle = `angleBetween` of the two link directions on X/Z | `Utils/UtilFuncs.lua:310-317` | same formula |
| Pathfinder (off-network) paths corner twice as fast, at least 12 km/h | `DrivePathModule.lua:296-300` | n/a (network only) |
| Last 8 m before the route end: speed clamped towards 8 km/h | `DrivePathModule.lua:302-310` | n/a (every route ends somewhere) |
| Steering at 95% of full lock: 10 km/h | `DrivePathModule.lua:312-317, 600-617` | n/a (vehicle dependent) |
| Bunker silo 12 km/h; load/unload target within the trigger distance (25 m default): 5 km/h | `DrivePathModule.lua:319-334`, `Settings.lua:779-787, 2010-2018` | n/a (needs triggers) |
| Field speed limit on fields | `DrivePathModule.lua:288-291` | n/a (needs field data) |
| Reverse links driven at 5–11 km/h, 3 km/h for trucks | `Modules/SpecialDrivingModule.lua:518-523`, `DrivePathModule.lua:834-866` | « Reverse links » |
| Turn > 100° marks the end of a forward/reverse section | `DrivePathModule.lua:854-858` | count of turns over 100° |
| Slope (height difference ahead) | `DrivePathModule.lua:564-581`, used by `Sensors/CollSensorSplit.lua:134` | none: it tilts the collision sensor, not the speed |
| Right-of-way centres, secondary (subprio) nodes | `Specialization.lua:1652-1700`, `PathCalculation.lua:105-108` | none: drawing and route cost (×20), not speed |

The former « sharp turns > 100° » line moves into this group as part of « Turns of 50° or more ».
Proposed, not built: a speed heat overlay on the map colouring each node by its corner speed.

## Badges on the map (fourth revision)

Every node a check flags shows the editor's warning badge, recoloured by severity (error red,
warning yellow as the overlap badge, info blue); one badge per node, the worst wins, together
with the overlap mark of a scan and the old Y = -1 badge. The hover box lists every finding of
the node, one line each; reverse links are counted in the panel but not badged, since every one of them is driven slowly (« Buried 3.2 m under the ground », « Dead end: no way on », « Turn
72°, AutoDrive slows to 3 km/h »…). The findings are built on the worker with each run;
check badges are drawn only once nodes are drawn. View › « Show Check Badges on the Map »
(key `ShowCheckBadges`, on by default) hides them; the overlap scan badge stays as before.
Per-group toggles: not built.

While the checks are out of date (the network fingerprint differs from the one of the shown
report), the badges of the nodes that may have changed turn grey at 40 % opacity: the nodes each
undo step reports (changed and neighbouring), and every node linked to them before the change
(from the last checks) or after it. A change no undo step describes (a config load) greys every
badge. The panel keeps its verdicts and says « Checking again after the change... »; everything
comes back once the report for the current state arrives, or at once when the change is undone.
Every checks run stays global (islands and reachability need the whole network).

## Acceptance criteria

- AC1 The View menu has a "Checks" checkbox; the panel is shown by default, docks and
  floats like Help and Legend, and its state is saved under `ChecksPanel*` keys.
- AC2 After a config load the three groups fill in without any click; after the heightmap
  finishes loading the heightmap rows update.
- AC3 Any undoable edit, undo or redo, and a merge, refresh the counts within about a
  second; nothing runs while the network is unchanged.
- AC4 The overlap scan of a 15 000-node network runs off the EDT (measured, reported).
- AC5 Node-height rules are identical to `FixNodesHeightMenu.isNodeHeightInvalid` (moved to
  `NodeHeightFix`); with a broken scale the row says "not checked" and Fix is disabled.
- AC6 Out-of-bounds rule is identical to the old menu item (strictly beyond ±half extent).
- AC7 Heightmap scale verdicts: 1 ok, 2..64 warning, >64 or non-finite error.
- AC8 The overlap distance edited in the panel persists as `OverlapScanDistance` and the
  "Scan" button really uses it.
- AC9 Clicking a non-zero count selects those nodes, centres the view on them and zooms so
  they all fit; for nodes beyond the map edge the view may leave the map image (neutral
  ground around it) until the next config load.
- AC13 Nodes outside the map offer Select and Delete only (confirmation, one undo step).
  The old « Centre » move is dropped: piling stray nodes at the map centre fixed nothing.
- AC14 The panel shows three groups; a group's icon is the worst status of its checks.
- AC10 The Scan menu is gone; Fix and Merge ask for confirmation and are undoable.
- AC12 Merge never throws on connected overlapping nodes (it used to stop half-way with a
  ConcurrentModificationException, a bug inherited from upstream): it is planned first,
  applied in one go and undone in one step.
- AC15 The checks above follow their rules (unit tests), run off the EDT in the same
  debounced run, and stay under 500 ms on 15 000 nodes.
- AC16 Every verdict key has an English text that formats with its arguments.
- AC11 Unit tests cover the pure check logic, the debounce and the new view item.

## Out of scope

- Other checks (dead ends, unreachable markers, one-way loops).
- Recomputing the heightmap scale after edits (it is computed when the heightmap loads,
  as before).
- Translations beyond en_US (the only locale file).
