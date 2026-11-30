# Offline AutoDrive network generation: feasibility study

Date: 2026-11-30. Status: study only, no product code.

## Verdict

**Technically feasible, but not with today's FarmMonitor export.** The offline generator needs, for every spline of `aiSystem.roadSplines` and in the same order, the exact positions the engine returns at the parameters AutoDrive itself samples (`t = 0, 1/length, 2/length, ...`), in full precision and with `y`. FarmMonitor's `aiRoads.json` resamples every 2 m, rounds to 0.1 m and drops `y`. A prototype run on it reproduces the topology roughly (92 % of nodes within 3 m of an in-game node) but not the network itself (only 29 % within 0.2 m), because AutoDrive's thinning compares angles of 0.5 to 2 degrees and distances that sit exactly on integer thresholds. A small addition to the Lua export (one file, about 2 to 3 hours) closes that gap.

**Legally clean, on one path.** AutoDrive is MIT-licensed today and was MIT when the generator was last changed, so a port with the MIT notice is allowed. The licence briefly flipped to a restrictive EULA in November 2026, so the port must pin the MIT commit. The data must stay local: GIANTS' terms forbid taking parts of the games into other programs, so generated networks and exported splines are never committed or redistributed.

**Map splines overlay in ADE: feasible now** with the current export, about 5 to 7 hours.

Effort for the full generator with validation: about 16 to 24 hours (details in section 5).

Sources are marked **[read]** (file, command output or web page read during this study) or **[inference]** (my reasoning, not verified).

---

## 1. What AutoDrive's generator needs

Source: `scripts/Utils/TrafficSplineUtils.lua` from `~/FS25/mods/FS25_AutoDrive.zip` (version 3.0.1.4), byte-identical to `main` of github.com/Stephan-S/FS25_AutoDrive on 2026-11-30 **[read]**.

### 1.1 Trigger

`AutoDrive:handleScanDialog` (`scripts/AutoDrive.lua`) opens the scan dialog only when the graph is empty, on a server that is not dedicated. On "Yes" it calls `adParseSplines()` then `createJunctionCommand()` **[read]**. `createJunctionCommand` has both `createJunctions` calls commented out, so no junction nodes (`FLAG_TRAFFIC_SYSTEM_CONNECTION = 4`) are made and no collision test (`overlapBox`) runs **[read]**. The console commands at the top of the file are commented out too **[read]**.

### 1.2 Inputs

| Input | Where it comes from | Needed offline |
|---|---|---|
| Spline list and order | `table.clone(g_currentMission.aiSystem.roadSplines)`, iterated with `pairs` | Same list, same order. `roadSplines` is an array, so `pairs` walks it 1..n in practice **[inference]** |
| `getSplineLength(spline)` | engine | Full precision. It sets the step `1/length` |
| `getSplinePosition(spline, t)` | engine, returns x, y, z | The exact values at every `t` the loop visits, plus `t = 0` and `t = 1` |
| `g_currentMission.terrainSize` | mission, default 2048 | `mapSize = terrainSize / 2` |
| Existing waypoints | `ADGraphManager:getWayPoints()` | Empty for a first scan. Start and end connections are searched among all waypoints, so a non-empty graph changes the result |

Only engine calls: `getSplineLength` and `getSplinePosition` **[read]**. `MathUtil.vector3Length` and `AutoDrive.angleBetween` (atan2 difference normalised to plus or minus pi, in degrees, `scripts/Utils/UtilFuncs.lua`) are plain math **[read]**.

### 1.3 Algorithm, step by step

For each spline with `length > 0` **[read]**:

1. **Reverse twin.** `checkForSplineInReverseDirection` returns the first other spline whose start equals this end and whose end equals this start, within 0.3 m on x and z (y ignored). If it exists, the spline is "dual". If the twin was already processed, the spline is skipped entirely, so a two-way road becomes one chain of nodes with dual connections.
2. **Sampling loop.** `for i = 0, 1, 1.0/length` (Lua float accumulation). For each sample, the threshold `maxDistance` starts at 3 m. Once two nodes exist, it depends on the angle between (sample minus last node) and (last node minus second-last node): below 0.5 degrees 12 m, below 1 degree 6 m, below 2 degrees 4 m, below 4 degrees 3 m, below 7 degrees 2 m, below 14 degrees 1 m, below 27 degrees 0.5 m, else 0.25 m. A node is recorded only when the 3D distance from the last node exceeds the threshold.
3. **Start connection.** At `i == 0` only, `getSplineStartConnection` looks for an existing waypoint within 0.3 m in x and z (y ignored, so bridges and underpasses can be mismatched). If found, the chain continues from that waypoint instead of creating one.
4. **Recording.** `ADGraphManager:recordWayPoint(x, y, z, connectLast, isDualRoad, false, connectId, FLAG_TRAFFIC_SYSTEM = 2)`. Ids are sequential (`#wayPoints + 1`). With `previousId = 0` the new node connects to the node with the highest id, not to "the last node of this spline".
5. **End.** `getSplineEndConnection` looks for a waypoint at the spline end (0.3 m, x and z). If found, `toggleConnectionBetween(lastNode, target)` links to it. If not, the point at `t = 1` is recorded and becomes an end node.

### 1.4 Ordering effects

- Which spline of a two-way pair is generated (and so the direction of the chain) depends on list order **[read]**.
- Start and end connections only find nodes made by splines processed earlier, so a spline processed before its neighbours starts its own node at the shared point, and the later spline links into it. Graph shape depends on order **[read]**.
- `toggleConnectionBetween` removes a connection that already exists instead of adding it twice **[read]**. Reproducing the toggle semantics matters for loops and coincident ends.
- Edge cases **[read]**: the sentinel `lastX ~= 0` treats a point at x = 0 as "no previous node". A spline that leaves the map and comes back connects its next node to the highest-id node, across the gap. At the end of a spline whose last points are outside the map, the "end node" pushed to `endNodes` is whatever node has the highest id.

### 1.5 Bounds bug: confirmed

Line 71 tests `if posX < mapSize and posZ < mapSize then` and line 111 does the same for the end point. Nothing tests `posX > -mapSize` or `posZ > -mapSize` **[read]**. Map coordinates run from `-terrainSize/2` to `+terrainSize/2`, so points beyond the west and north edges are kept.

Observed on the Alps save (`savegame2`, terrainSize 2048 from `mapMeta.json`) **[read]**: the in-game network spans x from about -1669 to +1024 and z from about -1478 to +1012. The exported splines reach x = +1321, so the positive side is clipped at 1024 and the negative side is not. In the prototype, fixing the negative side removes 366 nodes and 366 edges (14,504 to 14,138 nodes).

Side observation: every node of `savegame2/AutoDrive_config.xml` has flags 0 or 1 or 3, none has the bit 2 the scan sets **[read]**. AutoDrive saves flags unchanged (`scripts/XML.lua`) and its record event transmits them **[read]**. The likely cause is an earlier ADE save that dropped flags, which commit `c587183` ("keep AutoDrive's traffic-system and field-point flags on load") fixed today **[inference]**.

---

## 2. Is FarmMonitor's export enough?

### 2.1 What exists

Repo `/home/geraud/code/fs25-farmmonitor-integration`, `FS25_FarmMonitor/FarmMonitor.lua`, spec `docs/specs/2026-11-28-map-ai-roads-design.md` **[read]**.

- **`aiRoads.json`** (`collectAIRoads`), written once per session at the first update where `roadSplines` is not empty, reset on savegame change. One entry per spline of `aiSystem.roadSplines`, in `ipairs` order: `id` (1-based position, but a spline whose `pcall` fails is skipped and shifts the ids), `name`, `kind` (`traffic`, `map`, `placeable`), scene `path`, `length` rounded to 0.1 m, and `points` as `"x,z x,z ..."` sampled at `t = k / ceil(length / 2)`, rounded to 0.1 m. No `y`. Top level: `savegameId`, `mapId`.
- **`aiRoadsDebug.json`** (`collectAIRoadsDebug`), one shot: per spline the node handle, path, full-precision `length`, `numCV`, and full-precision `startPos` and `endPos` with `y` **[read]**.
- Go server: `Server/airoads.go` reads `aiRoads.json` from the data dir and serves the Map view's "AI worker roads" layer **[read]**.
- On this machine: `~/FS25/modSettings/FS25_FarmMonitor/aiRoads.json`, 603 splines (399 traffic, 192 map, 12 placeable), 74.4 km in total, `mapId` `FS25_Alpine.LS25_Alpine` **[read]**.

### 2.2 Fidelity check

| Need | aiRoads.json | Enough? |
|---|---|---|
| Spline identity and order | `id` = position in `roadSplines` | Yes, if no `pcall` failed |
| Direction | points run from `t = 0` to `t = 1` | Yes |
| Ends for twins and connections (0.3 m tolerance) | first and last point, 0.1 m rounding | Mostly. A rounding of 0.05 m can flip a test that sits near 0.3 m |
| Samples at `t = i / length` | samples at `t = k / ceil(length / 2)` | No. Interpolation is possible because the parameter is nearly arc-length uniform (consecutive 2 m samples stay within 0.90 to 1.06 of the mean spacing, which is rounding noise) **[read]**, but not exact |
| Precision for the angle thresholds | 0.1 m | No. On a 1 m vector, 0.05 m of noise is about 3 degrees, larger than the 0.5, 1 and 2 degree thresholds |
| `y` | absent | No. Distances are 3D and nodes carry `y` |
| Length | rounded to 0.1 m | No for exact `t` values |

### 2.3 Prototype result (scratch only, not committed)

A Python transcription of section 1.3 ran on `aiRoads.json` with linear interpolation in `t` and `y = 0`, then was compared with `savegame2/AutoDrive_config.xml` **[read, output]**:

- In-game network: 13,604 nodes, 15,127 edges. Prototype: 14,504 nodes, 16,090 edges.
- The very first spline diverges at node 3. In game, its nodes are 3, 10, 6, 5, 5, 7 m apart: the samples fall on whole metres and the decisions sit on the integer thresholds, so the in-game sample at 3 m measured just above 3. The rounded export measured just below.
- Prototype nodes within 0.2 m of an in-game node: 29 %. Within 1 m: 58 %. Within 3 m: 92 %.
- Loosening the distance test by 0.03 to 0.1 m makes it worse, so the gap is precision, not a systematic offset.
- Caveat: the in-game network was scanned when the save was created and may have been edited since. The placeable splines may also differ between then and now **[inference]**.

Conclusion: the export is good for display, not for a faithful replay.

### 2.4 Minimal Lua addition (describe, do not implement)

Add an `adSplines` export (new file `adSplines.json`, once per session, next to `aiRoads.json`) that reproduces AutoDrive's own sampling, in AutoDrive's own order:

- For every spline of `aiSystem.roadSplines` in `ipairs` order: `index` (position in the list, also for splines that fail, with an `error` field), `name`, `path`, `kind`, `length` as `%.17g`.
- `samples`: `"x,y,z x,y,z ..."` for `for i = 0, 1, 1.0/length do getSplinePosition(spline, i) end`, the same loop and float accumulation as AutoDrive, each value as `%.17g`. Then the point at `t = 1`.
- `start` and `end` as full-precision triples (already in `aiRoadsDebug.json`).
- Top level: `terrainSize`, `mapId`, `savegameId`, `autoDriveVersion` if the mod is loaded.

Size: about 75,000 samples on the Alps map, three doubles each, roughly 4 MB. Compression or a binary sidecar is possible but not needed for a once-per-session file **[inference]**.

With these samples, the offline code calls no engine function. Every decision becomes plain IEEE double math on the same inputs. The only remaining difference is `atan2` in the last bit (Lua uses the C library, Java has `Math`/`StrictMath`, Go has `math.Atan2`). A tie at exactly 0.5 or 1 degree is very unlikely, so a 100 % match is expected but must be measured **[inference]**.

---

## 3. Port plan

### 3.1 Where

| Option | For | Against |
|---|---|---|
| Java inside the ADE fork | ADE already reads and writes `AutoDrive_config.xml`, keeps flags (`NodeFlagsCodec`), knows the savegame's `mapId` (`MapImageAliases`). The result opens straight in the editor, can merge into an existing network, and sits next to the overlay of section 6 | ADE has no licence (section 4.2) |
| Go in the FarmMonitor server | MIT repo, the export lives next to it | FarmMonitor does not edit AutoDrive networks. Writing AutoDrive's XML there adds a second writer of that format. The repo may go upstream to Fabian, who never asked for it |

Recommendation: **Java in the ADE fork**, as a "Generate from map splines" command that writes a new network (or adds to the open one), with the MIT notice of AutoDrive in the class header and in a `THIRD_PARTY_NOTICES` file.

### 3.2 Components

1. `AdSplinesReader`: parses `adSplines.json` (ADE has no JSON library in `pom.xml` **[read]**: add a small one such as `org.json`, or a hand parser for this flat format).
2. `TrafficSplineGenerator`: a line-by-line port of section 1.3 over an in-memory graph with AutoDrive's semantics (sequential ids, `recordWayPoint` with `previousId = 0` meaning highest id, `toggleConnectionBetween` that removes an existing link). Option `clipNegativeSide` (default off for fidelity, on for a clean network). Option to seed with an existing network, so start and end connections behave as in a non-empty game.
3. Output through ADE's existing `MapNode` list and XML writer, flags `2`. The waypoint block is `id`, `x`, `y`, `z`, `out`, `incoming`, `flags`, with `out` and `incoming` lists separated by `;` per node and `,` inside **[read]**. `MapName` must be the map title with spaces and dots replaced by `_` (`AutoDrive.lua` lines 189 to 191) **[read]**.

### 3.3 Validation against the game

1. **Reference capture (Géraud, in game, about 30 minutes).** On a new savegame of the same map with no `AutoDrive_config.xml`, the scan dialog appears. He answers "Yes", saves, and quits. FarmMonitor writes `adSplines.json` in the same session. The reference `AutoDrive_config.xml` is then copied to a gitignored local fixture folder.
2. **Exact diff.** Same node count, and for each id: `|dx|, |dy|, |dz| < 1e-3` and identical `out` and `incoming` sets. The first diverging id and its spline name are printed, because one early divergence shifts every later id.
3. **Geometric diff** (ids ignored), for the negative-side option and for edited networks: share of nodes within 0.2 m of a reference node in both directions, and edges matched by their two end positions.
4. **Unit tests on synthetic splines** (committed): a straight line, a circle, a two-way pair, a chain of two splines sharing an end, a loop, a spline crossing the negative edge. Expected node lists are computed by hand from section 1.3. No map data in the repo.

---

## 4. Legal assessment

### 4.1 AutoDrive licence

- **[read]** `LICENSE` on `main` of github.com/Stephan-S/FS25_AutoDrive is MIT, "Copyright (c) 2024 Stephan Schlosser" (commit `202ba8e1`, 2026-11-14). The GitHub API reports MIT.
- **[read]** History of `LICENSE`: MIT at the initial commit `a14cc7d0` (2024-11-12). On 2026-11-09 (`e93e8c79`) it became a non-commercial EULA. On 2026-11-10 (`0bc38ff0`) it became an "all rights reserved" EULA that forbids copying the code, making derivative works and reverse engineering. On 2026-11-14 (`202ba8e1`) it went back to MIT. All three changes were made by the account `Iwan1803`.
- **[read]** `TrafficSplineUtils.lua` was last changed on 2025-08-02, while the licence was MIT.
- **[read]** The mod zip has no licence file. Its `modDesc.xml` has no licence text.
- **[inference]** A port of the MIT version is allowed for any use, on one condition: the copyright notice and the MIT text ship with the copy. MIT has no copyleft. An MIT grant has no revocation clause, so a later licence change does not take back the rights on a copy made from an MIT commit. The port should cite commit `202ba8e1` (or `a14cc7d0`) as its source. This is not legal advice.
- **[inference]** A true clean-room reimplementation (one person writes the specification, another who never saw the code implements it) is not possible here, because this study already read the code. It is also unnecessary while the code is MIT. The cleanest path is therefore **an attributed port from the pinned MIT commit**, written from the algorithm description in section 1.3 rather than by copying Lua lines, with the MIT notice included anyway.

### 4.2 AutoDrive Course Editor licence

- **[read]** `readme.md` of the fork says: "The Editor does not currently have a license attached to it." The GitHub API finds no licence for KillBait/AutoDrive_Course_Editor.
- **[inference]** Without a licence, KillBait keeps all rights. GitHub's terms let users view and fork a public repository, which covers the public fork `geriwald/AutoDrive_Course_Editor`. They do not grant the right to redistribute modified builds outside GitHub. Code we write is ours, and an MIT-attributed generator inside it creates no new problem: the uncertainty is ADE's own and already exists for the fork. Shipping ADE builds to other people would need KillBait's permission, generator or not.

### 4.3 FarmMonitor licence

- **[read]** `LICENSE` is MIT, "Copyright (c) 2026 Fabian Bott". `THIRD_PARTY_NOTICES` already lists MIT dependencies with their notices.
- **[inference]** A Go port there would be equally clean (add AutoDrive to `THIRD_PARTY_NOTICES`). The repo's policy is to hold feature PRs to Fabian (memory note `upstream-pr-policy`), which is one more reason to keep the generator in ADE.

### 4.4 GIANTS terms

- **[read]** Terms of Use (farming-simulator.com/termsAndConditions.php, "Issued: October 2016"), section 3.4: "editing, decompiling, disassembling, and reverse engineering are prohibited." Section 6.8: "Customers may not use Mods within the scope of programs other than the games" and "the Customer shall be obliged not to take parts from the games."
- **[read]** Special Terms for Mods (farming-simulator.com/termsModHub.php, "Issued: October 2016"), section 2.8, same two sentences. Section 2.3: mods are shared "free-of-charge and not for gain".
- **[read]** Neither page has a clause about map data or data read through the scripting API.
- **[inference]** Reading spline positions through the game's own Lua API, while the game runs, is what every mod does (AutoDrive's own scan included), so the export itself is ordinary modding. Using the result in an external program, then redistributing it, is the grey zone that sections 2.8 and 6.8 point at. The map (here `FS25_Alpine`) also belongs to its own author. Kept local and personal, the generated network is the same kind of file AutoDrive writes into the savegame anyway. Published, it would distribute a derivative of the map's geometry.
- **Rule for this project:** never decrypt GIANTS assets. Never commit `aiRoads.json`, `adSplines.json` or generated networks of a real map. Fixtures of real maps live in a gitignored local folder with tests that skip when they are absent. Committed tests use synthetic splines. This matches the existing FarmMonitor rule (memory note `no-giants-decryption`).

---

## 5. Effort and risks

### 5.1 Generator

| Step | Hours |
|---|---|
| Lua `adSplines.json` export with a test on a mock spline | 2 to 3 |
| Java reader and generator, TDD on synthetic splines | 6 to 9 |
| Output through ADE's writer, menu command, negative-side option | 2 to 3 |
| Seeding with an existing network (optional) | 2 to 3 |
| Validation harness (exact and geometric diff) | 3 to 4 |
| Reference capture in game (Géraud) and fix-up round | 1 to 2 |
| **Total** | **16 to 24** |

### 5.2 Risks

- **Order of `roadSplines` differs between sessions.** Placeables add splines, and the order of `PlaceableAI` registration may change. A network generated from today's export may differ from a scan made at save creation. Mitigation: compare against a fresh scan made in the same session as the export.
- **Float details.** Lua's float accumulation in the `for` loop, `atan2`, and the `lastX ~= 0` sentinel must be copied exactly. Doubles behave the same in Java, so this is a matter of care, not of luck **[inference]**.
- **AutoDrive changes.** A future version may change the generator (for example by enabling `createJunctions`, which needs collision tests against the scene and cannot run offline). The port must record the AutoDrive version it follows.
- **Licence volatility.** It already changed three times this month. Mitigation: pin the MIT commit in the source header.
- **Value.** The in-game scan already exists and takes one click. The offline port pays off for the negative-side fix, for regenerating a network without a new save, and for diffing an edited network against its origin. If none of these is needed, the cheaper option is the in-game scan plus an ADE "delete nodes outside the map" command (which the current branch already specifies).

---

## 6. Map splines overlay in ADE

### 6.1 Data

- **[read]** File: `<FS25 Documents>/modSettings/FS25_FarmMonitor/aiRoads.json`. On this machine `<FS25 Documents>` is `~/FS25`. It is the sibling of the savegame folders, so ADE can find it as `../modSettings/FS25_FarmMonitor/aiRoads.json` from an opened `savegameN/AutoDrive_config.xml`, with a manual path setting as fallback.
- **[read]** Format: section 2.1. Points every 2 m, 0.1 m rounding, x and z only. That is enough for drawing.
- **[read]** Cadence: written once per session, after the map is loaded, and again after a savegame change. It does not change while playing, so ADE reads it once when a config opens, plus a "Reload" action.
- **[read]** Matching: `aiRoads.json` has `mapId` (for example `FS25_Alpine.LS25_Alpine`). ADE already reads `<mapId>` from `careerSavegame.xml` in `MapImageAliases`. The overlay shows only when they are equal. When the config is not in a savegame folder, it falls back to comparing `mapMeta.json`'s `mapName` with the config's `MapName` after replacing spaces and dots with `_`, which is how AutoDrive builds `MapName`.

### 6.2 Implementation sketch

- A `Display` menu checkbox "Show map splines", same pattern as `ShowJunctionNodes` (a `JCheckBoxMenuItemBase` plus a flag persisted in `EditorXML`).
- Drawing in `MapPanel.paintComponent`, after `drawGrid` and before the node and connection threads, so the lines sit under the network. Thin lines (1 px, semi-transparent), one colour per `kind`, with `traffic` dimmer. Polylines are pre-projected once per zoom level and culled by the visible rectangle, like the nodes.
- JSON parsing: add a small library or a parser for this format (see section 3.2).

### 6.3 Effort and legal

About 5 to 7 hours, tests included (parser, `mapId` matching, culling). Legally it is the same case as section 4.4: local display of data the game exported through its own API, on the player's own machine. No spline file is committed or shipped, and screenshots for review stay local.
