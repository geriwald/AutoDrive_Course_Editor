# Reverse parking (first manoeuvre tool) — design

Date: 2026-12-01
Branch: `docs/reverse-parking-spec` (from `local/all-height-fixes` at `fca320d`)
Status: validated by Géraud on 2026-12-01, with every open question decided as recommended (section 15)
Source: "QOL tool: Reverse parking" in `docs/notes/2026-12-01-backlog-after-tool-panel.md`.
Depends on: pending paths (`PendingPathSet`, `PendingPath`, `LinkEnd`), `TangentJunction`,
`HandleConstraint`, `AdaptiveSpacing` with Target speed, `LinkKinds` / `LinkType` (Reverse +
one-way), `PathWalk`, the Tool panel and the Help Controls table.

## 1. Problem

Géraud's request: a first tool of a **manoeuvre library**, standard manoeuvres built from a few
picked points. The first one makes a vehicle back into a garage.

Today a reverse parking is drawn by hand. The user draws two forward curves from the road to a
turnaround point, a reverse line from the turnaround back through the door into the garage, a
Reverse + one-way stretch inside the garage and two exit curves. That is about ten paths, four
link types to choose correctly, and directions that are easy to get wrong. A wrong direction is
only noticed in game, when AutoDrive refuses the destination or drives into the garage nose
first.

The user wants to pick two points (the garage node and the turnaround node), get the whole
manoeuvre as a pending preview, adjust it with constrained drags, and write it with one Apply.

## 2. Vocabulary and layout

The four points of Géraud's example keep his names, in English in the editor.

| Point | Example name | Picked or placed | What it is |
|---|---|---|---|
| **G**, Garage | "Garage Maison" | Picked by the user | Where the vehicle stops, inside the garage. It carries the destination. |
| **M**, Door | "Manoeuvre" | Placed by the tool | The manoeuvre start and end point in front of the door, on the axis. The vehicle is aligned on the axis before it when it backs in. |
| **R**, Road | "Route" | Placed by the tool | Where the axis crosses the chosen road. It is a marker on the preview, not a node: it only designates the road. |
| **A**, Align | — | Placed by the tool (added 2026-12-01, section 16) | On the axis between the crossing and T. The entry curves end there; the vehicle drives straight from A to T, so it is aligned when it starts reversing. |
| **T**, Turnaround | "Rebroussement" | Picked by the user | The cusp across the road, on the axis, where the vehicle stops and starts reversing. |

The **axis** is the line from G to T. The **crossing X** is where the axis crosses the road (R is
drawn at X). **L** and **Rt** are the two **road joints**, on the road at a distance `a` on each
side of X (section 4.4).

```
                              road (two-way)
                                   ║
                                   ● Rt
                                  ╱║╲
                exit M → Rt     ╱  ║  ╲    entry Rt → T
                              ╱    ║    ╲
  G ●═════════● M ─ ─ ─ ─ ─ ─ ─ ─ X(R) ─ ─ ─ ─ ─ ─ ─ ─ ● T
    Reverse +   ╲  reverse line T → M, ║    no node   ╱
    one-way G↔M   ╲  exit M → L        ║   entry L → T ╱
                    ╲                  ║            ╱
                                   ● L
                                   ║
```

The sketch is schematic: the curves leave the road at L and Rt and meet the axis at M (exits)
or T (entries). The reverse line runs from T to M over the road, without a node at X.

## 3. How AutoDrive drives it (sources)

The tool must produce a manoeuvre that AutoDrive's pathfinder chooses and its driver can follow.
These rules were read in FS25_AutoDrive 3.0.1.4 (`~/Downloads/FS25_AutoDrive.zip`), so they come
from reading the code, not from the model.

- **Reverse link.** A link A → B is driven backwards when B is in A's `out` and A is not in B's
  `incoming` (`ADGraphManager:isReverseRoad`), which is the editor's `LinkType.REVERSE`.
- **Turns the pathfinder allows** (`ADGraphManager:prepareWayPoints`). At a node, going from the
  incoming link to an outgoing link is allowed when the turn is 80° or less. A sharper turn
  (a cusp) is allowed only when the outgoing link is reverse ("reverse start") or when the
  incoming link was reverse and the outgoing one is forward ("reverse end"). So a vehicle can
  stop at T and reverse only because the link leaving T is reverse.
- **Switching direction while driving** (`ADDrivePathModule:checkForReverseSection`). The driver
  switches to reverse at a node when the next link is reverse; at a cusp (turn above 100°) it
  first reaches the node exactly (no waypoint skipping), then reverses. While reversing it may
  continue onto two-way links, never onto one-way links.
- **Reverse speed** (`ADSpecialDrivingModule:reverseToPoint`): 5 to 11 km/h depending on the
  steering and trailer angle, 3 km/h for trucks. Corner speed rules do not apply to reverse
  links (the Checks panel already leaves them out of turn checks).
- **Secondary nodes cost 20 times more** to route through (`isSubPrio`, factor 20 in
  `PathCalculation.lua`).
- **Start point of a route** (`findMatchingWayPoint`): only a node with at least one `incoming`
  entry can be a start. The nodes inside a reverse chain have none, so a vehicle standing on the
  road never starts on the reverse line.
- **Parking.** A vehicle's park destination is a marker (`parkDestination` in `vehicles.xml`,
  `MapMarker.parkedVehiclesList` in the editor). AutoDrive drives to the marker's node by the
  normal route, so the manoeuvre needs no special parking data: a destination on G is enough.

Assumption, to check in game in step 6: when the last links of a route are reverse, AutoDrive
stops with the reversed vehicle at the destination node and does not turn the vehicle around.
The code path (`handleReverseDriving` keeps running after the last waypoint) supports it, but it
was not observed.

## 4. Decisions

### 4.1 Links of the manoeuvre (Q3, Q4)

Amended 2026-12-01 by section 16: the entry curves end at Align, and a one-way straight runs from
Align to T. The table and routes below otherwise stand.

| Part | From → to | Link type (`LinkType`) | Driven |
|---|---|---|---|
| Entry curves (2) | L → T, Rt → T | `ONE_WAY` | Forward, from the road to the turnaround. |
| Reverse line | T → M (straight, intermediate nodes) | `REVERSE` | Backwards, across the road, aligned on the axis. |
| Garage stretch | G → M forward, M → G reverse | `REVERSE_PLUS_ONE_WAY` (`LinkKinds.set(G, M, …)`) | Backwards into the garage, forward out of it. |
| Exit curves (2) | M → L, M → Rt | `ONE_WAY` | Forward, from the door to the road. |

Routes this gives, checked against the rules of section 3:

- **To the garage.** Road → L (or Rt) → entry curve → T. At T the next link is reverse: cusp
  allowed ("reverse start"), the vehicle stops at T and reverses along the reverse line to M, then
  through the reverse half M → G. G is reached only this way.
- **From the garage.** G → M forward (the forward half), then an exit curve to the road. Nothing
  else leaves G or M forward.
- **The reverse line crosses the road without a node.** A junction at X would let a vehicle on
  the road start reversing straight from the road ("reverse start" at X), skipping T and backing
  in at an angle. No node of the manoeuvre is linked to the road except L and Rt.
- **T has no other link** (validation, section 4.6). Another link at T would add cusps the
  pathfinder accepts.
- **The entry curves end at T itself.** An axis stretch before T (Reverse + one-way) would let
  the pathfinder reverse from the end of the curve before the vehicle is straight. With the curve
  ending at T, the curve's last tangent is the axis, so the tractor is aligned when it stops.

On a **one-way road** only the two curves that agree with its direction are built: the entry from
the upstream joint and the exit to the downstream joint (Q7). A road whose crossing link is
reverse is not a road for this tool (validation).

### 4.2 Invocation: a new Manoeuvre tool (Q1)

- A new toolbar tool, **Manoeuvre** (`ManoeuvreButton`), in the Paths group after Cut (amended
  2026-12-01: `feat/tool-panel-v3` renamed the Links group Paths and the Link tool Path):
  `Path  Flip  Cut  Manoeuvre  [Arc, experimental]`. No default key; it is bindable in the
  Keybinds tab (Q2).
- It is not a mode of the Path tool. The Path tool's settings are shared by every pending path
  (tool panel spec, section 3.5), while a manoeuvre fixes a different link type on each of its
  parts. Mixing both in one pending set would break that rule.
- It is not in the Markers group, because it mainly writes links; it only creates a destination
  as a side effect (4.7).
- Its Tool panel page has a **Manoeuvre** row with one card, "Reverse parking". The row costs
  little now and keeps the tool's ID, keybind and settings keys stable when the library grows.

### 4.3 Picking and the tool's states

| State | Gesture | Effect |
|---|---|---|
| Idle | Click on a node | That node is G. |
| Idle | Click off the nodes | A new node is G there (grid and node snapping, Alt places freely). |
| G picked | Moving the pointer | The axis follows the pointer, with the crossing and the curves previewed live once a road crosses it. |
| G picked | Click on a node with no links, or off the nodes | That point is T; the manoeuvre becomes **pending**. |
| G picked | Click on a node that has links | Refused: the state line says "The turnaround must be a free node". |
| Pending | Drags | Section 4.5. |
| Pending | Click on an existing node of another road | That road becomes the road (4.5). |
| Pending | Click anywhere else | Nothing; the state line says "Reverse parking pending: Apply (Enter) or Cancel (Esc)". |
| Pending | Apply (Enter) / Cancel (Esc) | Writes / drops the whole manoeuvre. |

- One manoeuvre is pending at a time.
- **Right click and Esc** follow the Link tool ladder (tool panel spec, 6.1): with G picked and no
  T, both drop G; with a manoeuvre pending, a right click changes nothing and the text-panel message
  alone says why (no flash of the Pending section, revised 2026-12-01), and Esc cancels; with nothing in progress, both return to Select.
- **Undo** does nothing while the manoeuvre is pending, as with pending paths.
- **Picking another tool or saving** applies a valid manoeuvre first, as one undo step (Q19 of
  the tool panel spec). An invalid one is dropped, and the text panel says why (Q10).

### 4.4 Geometry

- **Axis.** `u = (T − G) / |T − G|`.
- **Road.** The road is the `PathWalk` path through a link that crosses the axis. On first pick,
  the tool takes the forward or two-way link that crosses the segment G–T nearest to G (the first
  road out of the garage). X is that crossing, on the road's polyline.
- **Door M.** Default `G + 10 m · u`, clamped to stay at least 3 m from G and 3 m from X on the
  garage side (Q12).
- **Turning radius r.** Superseded by the Vehicle setting of section 16. Was: a Tool panel setting, 6 / 8 / 10 / 12 m, default 8 m (key
  `ManoeuvreTurnRadius`) (Q8). The editor knows no vehicle, so the user chooses it.
- **Road joints L and Rt.** At the same arc length `a` along the road on each side of X. `a` is
  the smallest value from `0.5 r` to `4 r` (0.25 m steps) for which every curve of the manoeuvre
  has a curvature radius of at least `r` everywhere. When none qualifies, `a` is the value with the
  largest minimum radius, and the Pending section shows the warning of 4.6. A joint stops 1 m
  before a junction or a road end when `a` would pass it.
- **Joint nodes.** A joint within the Checks overlap distance of an existing road node uses that
  node. Otherwise it is a new node inserted on the road link (`LinkEnd.onLink`,
  `ConnectionSplitter`), so the road keeps its type on both halves. Its flag is the road's (the
  flag of the node the link enters, Secondary if either end is Secondary for a two-way link,
  the rule `LongLinkSubdivider` uses), never the tool's node type.
- **Curves.** Each curve is a quadratic Bézier (one control point). Its control point is
  `TangentJunction.controlPoint(joint, road direction towards X, axis end, axis direction towards
  X)`, so the curve leaves the road along the road and meets the axis along the axis. On a
  straight road the control point is X itself. The curve's handles are derived, not shown and not
  draggable in this version (Q11).
- **Node spacing.** Curves use `AdaptiveSpacing` with Max node spacing and Target speed, as every
  pending path. The reverse line and the garage stretch are straight chords at Max node spacing.
  Target speed does not set the radius: AutoDrive's corner speed comes from node angles, and the
  manoeuvre is driven slowly anyway.
- **Heights.** New points take the heightmap height; intermediate nodes are interpolated between
  their path's ends, as `PendingPathSet.apply` does today.
- **No node on the road.** The reverse line has a node 3 m before and 3 m after the crossing, so
  one link spans the road and no node of the line lands on it (amended 2026-12-01 during step 2:
  with even spacing a node fell exactly on the road and looked like a junction).
- **Close nodes.** Apply's existing rule drops an intermediate node within the overlap distance of
  another node, so the reverse line passing over the road leaves no node on top of a road node.

### 4.5 Constrained drags

Every drag updates the crossing, the joints, the curves and the warnings live.

| Point | Drag | Rule |
|---|---|---|
| G | Free | Grid and node snapping; Alt places freely. When G was an existing node, the drag detaches the manoeuvre from it and the node never moves (as the Link tool's path ends). |
| T | Free | As G. A drop on a node that has links is refused: the point goes back to where the drag started and the state line says why. |
| M | On the axis | Projected on the segment G–T and clamped as in 4.4. |
| R | Not draggable | A click on an existing node of another road whose path crosses the axis between M and T makes that road the road. The current road is highlighted along its whole path. A click on a node of a road that does not cross the axis is refused, with the reason on the state line. |

- **Hit order** under the pointer: manoeuvre point, then the tool's click.
- **Merge on drop** (Q6). While G or T is dragged over an existing node, the node shows the
  merge ring and the label "Merge". On release the point becomes that node. The Pending section
  then shows "Garage: node 1234" with a **Detach** button, which puts a new node back where the
  point was dropped. Alt during the drag never merges. M cannot merge: it stays on the axis.
- Dropping G onto T, or T onto G, is refused.

### 4.6 Validation

Apply is enabled only when every rule holds. Each failure has one line in the Pending section and
draws the faulty part in the error colour.

| Rule | Message |
|---|---|
| A forward or two-way road crosses the segment between M and T. | "No road crosses the axis between the door and the turnaround" |
| T is a new node, or an existing node whose only links are the manoeuvre's. | "The turnaround must be a free node" |
| G and T are not nodes of the road. | "The garage and the turnaround must be off the road" |
| `|G − T|` is at least `2 r`. | "The turnaround is too close to the garage" |
| Both joints lie on the road (one at least on a one-way road). | "Not enough road on one side of the crossing" |

One warning does not block Apply: "Tightest turn: 6.4 m (radius 8 m)", shown in the warning colour
when a curve's minimum radius is under `r`.

Existing links between two nodes of the manoeuvre are replaced by the manoeuvre's type on Apply,
as the Link tool does. G's other links stay.

### 4.7 Destination and parking (Q9)

- When G has a destination, it is kept: name, group and parked vehicles. The Pending section
  shows "Destination: Garage Maison" and the number of vehicles parked there.
- When G has none, the Pending section shows a **Destination name** field, prefilled with
  "Garage", made unique with a number ("Garage 2") as the Add destination tool does, in the
  group "All". Apply creates the marker in the same undo step.
- The tool never edits `parkedVehiclesList`. The player sets the vehicle's park destination in
  game (AutoDrive HUD); the editor keeps it across saves because it lives on the marker.

### 4.8 Node type (Q5)

The manoeuvre's own nodes (G and T when new, M, curve and line intermediates) take the page's
**Node type**, default **Secondary**, stored in its own key `ManoeuvreNodeType`. Secondary makes
the pathfinder avoid the manoeuvre for through traffic: otherwise a vehicle could use it as a
U-turn (road → T → reverse → M → exit), because a forward link out of M after reversing is an
allowed "reverse end". Road joints keep the road's flag (4.4).

### 4.9 Data model and code

| Unit | Package | Role |
|---|---|---|
| `ReverseParkingPlanner` | `Classes/Manoeuvres` | Pure geometry and rules: axis, road choice and crossing, M clamp, joint search for `a`, curve control points, minimum radii, validation. Input: G, T, M, road choice, r, a network view; output: a `ReverseParkingPlan`. No Swing, no global state. |
| `ReverseParkingPlan` | `Classes/Manoeuvres` | The points, the joints (`LinkEnd`), the pending paths with their fixed types, the messages and the tightest radius. |
| `PendingPath` (extended) | `Classes/Links` | An optional fixed `LinkType`, used by Apply instead of the set's type; the Link tool never sets it. Fixed handles set by the planner (`BezierCurve.setHandlePositions`). |
| `LinkEnd` (extended) | `Classes/Links` | An optional node flag for a new end (the road joints). |
| `LinkEdit.Builder` (extended) | `Classes/Links` | `marker(node, name, group)`: a marker created with the edit and removed by its undo. |
| `ManoeuvreButton` | `GUI/Buttons/Toolbar/Links` (with the Link tool) | The tool: states, picks, drags, road re-pick, Apply / Cancel, ladder, apply on tool switch and save, `stateText()`, `controls()`. |
| `ManoeuvreOptionsPage` | `GUI/ToolPanel` | The page of 4.10. |
| `ManoeuvreOverlay` | `GUI/RenderThreads` | Draws the points, labels, the axis, the highlighted road and the error colour. |

Apply builds the paths of the plan into a `PendingPathSet` of its own and calls the existing
`apply`, so close-node dropping, shared new ends (L and Rt are used by two curves each, created
once) and the one-step undo come for free.

### 4.10 Tool panel page

Superseded by section 16.3.

In the page order of the tool panel spec (5.2): 1) **Node type** (Main / Secondary, default
Secondary), no Link type row (the types are fixed), 2) **Manoeuvre** (one card, "Reverse
parking"), 3) **Turning radius** (6 / 8 / 10 / 12 m cards). Then, when a manoeuvre is pending,
the **Pending** section: the destination line or the Destination name field, "Garage: node 1234 ·
Detach" when merged, the tightest turn line, the validation lines, **Cancel (Esc)** and **Apply
(Enter)**, Apply being the primary button and disabled while a rule fails.

### 4.11 Help and Controls rows

Help › Steps, one "what" sentence: "Builds a reverse parking from a garage node and a turnaround
point: two entry curves, a reverse line across the road and two exit curves." Then three short
steps (pick the garage, pick the turnaround, adjust and Apply).

| Meaning key (`help_ctl_manoeuvre_*`) | Glyph | States |
|---|---|---|
| `pick_garage` | Left click | idle |
| `pick_turnaround` | Left click | garage |
| `drag_point` | Left drag on Garage or Turnaround | pending |
| `drag_door` | Left drag on Door (slides on the axis) | pending |
| `pick_road` | Left click on a road node | pending |
| `merge` | Drop on a node | pending |
| `no_merge` | Alt while dragging | pending |
| `apply` | Enter | pending |
| `cancel` | Esc | garage, pending |
| `right_click` | Right click (ladder of 4.3) | idle, garage, pending |

New locale keys: `help_tool_ManoeuvreButton_*`, `help_ctl_manoeuvre_*`, the page labels and the
messages of 4.6. `HelpLocaleKeysTest` guards them.

### 4.12 Map rendering

- Pending paths keep the pending look (translucent, link type colours, turn badges).
- The four points are drawn with a label (Garage, Door, Road, Turnaround). R is a marker at X,
  not a node.
- The axis is a thin dashed line from G to T.
- The chosen road is highlighted along its `PathWalk` path.
- The exact look of these items is chosen from renders (section 12).

## 5. Selection and undo

- Apply is **one undo step**: new nodes, joint insertions on the road, all links, the marker.
- After Apply nothing is selected (tool panel spec, 6.3.2). Undo selects the nodes it restores
  or whose links it changes (6.3.3).

## 6. Acceptance criteria

- AC1 On a straight two-way road crossing the axis at 90°, Apply writes exactly: L → T and Rt → T
  one-way, T → M reverse, G → M Reverse + one-way (forward G → M), M → L and M → Rt one-way,
  every intermediate link of a part having its part's type and direction (checked with
  `LinkKinds.kindOf` on every pair).
- AC2 No node of the reverse line, of G–M or of T is linked to a road node; the only manoeuvre
  nodes linked to the road are L and Rt.
- AC3 Route emulation (a test helper that copies AutoDrive's `prepareWayPoints` turn rule and
  runs Dijkstra over `out` with the factor 20 for Secondary): from a road node 50 m upstream of
  L, the route to G is road → L → T → reverse line → M → G; from G, the route to a road node
  downstream is G → M → exit curve → road. Same on the other side with Rt.
- AC4 The curves are tangent to the road at the joints and to the axis at T and M, within 1°.
- AC5 With axis legs of at least `2 r`, every curve's minimum curvature radius is at least `r`
  (−1 %), and `a` is the smallest such value on the 0.25 m grid.
- AC6 Dragging M keeps it on the segment G–T within the clamp of 4.4; R cannot be dragged; a
  click on a node of another crossing road changes the road, and a click on a road that does not
  cross the axis changes nothing.
- AC7 Every rule of 4.6 has a test that fails when the rule is removed; Apply stays disabled while
  one fails.
- AC8 A one-way road gives exactly two curves, the upstream entry and the downstream exit.
- AC9 Dropping G or T on a node merges it; Detach undoes the merge; Alt never merges; dropping T
  on a node with links is refused.
- AC10 G without a destination gets one named "Garage" or "Garage N" (unique); G with a
  destination keeps its name, group and parked vehicles.
- AC11 Road joints inserted on a link keep the road's type on both halves and take the road's flag.
- AC12 One Apply is one undo step; undo restores the network exactly (ids, positions, flags, link
  lists in order, markers); redo restores the state after Apply.
- AC13 Cancel, Esc and an invalid manoeuvre on tool switch leave the network unchanged.
- AC14 The Manoeuvre tool is in the Links group, has its page, its Help guide and Controls rows,
  and no default key.
- AC15 In game (Géraud, step 6): a tractor with a trailer sent to the garage destination drives to
  T, reverses across the road into the garage and stops at G; sent elsewhere, it leaves forward by
  an exit curve.
- AC16 `mvn test` passes.

## 7. Tests to write

| Test | Covers |
|---|---|
| `ReverseParkingPlannerTest` | AC4, AC5, AC6 (clamp), AC7, AC8; road choice nearest the garage; curved road; joint stopped before a junction; joint snapped to an existing node. |
| `ReverseParkingApplyTest` | AC1, AC2, AC10, AC11, AC12, AC13. |
| `AutoDriveRouteRules` (test helper) and `ReverseParkingRouteTest` | AC3. |
| `PendingPathFixedTypeTest` | A fixed type wins over the set's type; the Link tool's paths are unchanged. |
| `ManoeuvreToolTest` | States and ladder, drags and merge (AC9), road re-pick, apply on tool switch. |
| `HelpLocaleKeysTest`, `NoSelectionSideEffectsTest`, `ChangeablesReportNodesTest` (extended) | Help keys, selection after Apply and undo. |

## 8. Scope

- The Manoeuvre tool with the Reverse parking manoeuvre: picks, preview, constrained drags, road
  re-pick, merge on drop, validation, Apply / Cancel, undo, destination creation.
- Its Tool panel page, Help guide, Controls rows and locale keys.
- The renders of the visual options (section 12) before the UI code.

## 9. Out of scope

- Other manoeuvres (drive-through bay, three-point turn, bunker approach). The tool's Manoeuvre
  row is ready for them.
- Hand-shaping the curves with handles. After Apply the nodes are edited as usual.
- Several pending manoeuvres at once.
- A vehicle database (turning radius or length per vehicle).
- Editing vehicles' park destinations (`vehicles.xml`).
- The Checks item "two reverse links facing each other" (backlog).
- Upstream pull requests.

## 10. Implementation plan

Branch `feat/reverse-parking` onto `local/all-height-fixes`, tests first (TDC06). Estimates are
agent wall time (TDD, merge and jar included) and Géraud's hands-on time.

| Step | Content | Tests | Agent (min) | Géraud (min) |
|---|---|---|---|---|
| 1 | `ReverseParkingPlanner` and `ReverseParkingPlan`. | `ReverseParkingPlannerTest` | 25 | 0 |
| 2 | Fixed link type on `PendingPath`, flag on `LinkEnd`, marker in `LinkEdit`; route emulation helper. | `PendingPathFixedTypeTest`, `ReverseParkingApplyTest`, `ReverseParkingRouteTest` | 20 | 0 |
| 3 | Renders of the visual options (section 12). | none | 15 | 5 (pick options) |
| 4 | `ManoeuvreButton`, overlay, drags, merge, road re-pick, ladder, tool switch and save. | `ManoeuvreToolTest` | 35 | 15 (build one on the real map) |
| 5 | Tool panel page, Help guide, Controls rows, locale keys, toolbar icon. | `HelpLocaleKeysTest` | 15 | 5 |
| 6 | In-game check (AC15). | none | 5 | 20 |
| | **Total** | | **≈ 115 min** | **≈ 45 min** |

Steps 1 and 3 can run in parallel worktrees; 2 needs 1; 4 needs 2 and Géraud's choices from 3.

## 11. Risks

- **AutoDrive's arrival while reversing** is read from the code, not observed (section 3).
  Mitigation: the in-game check of step 6 before the branch is merged into the integration line.
- **U-turns through the manoeuvre.** A vehicle may use it to turn around. Mitigation: Secondary
  nodes (4.8). If it still happens in game, a later option can make the exit curves start at a
  node the reverse line does not reach.
- **Trailer alignment.** A short reverse line leaves the trailer at an angle when it passes M.
  Mitigation: the default door distance, the `2 r` minimum and the tightest-turn warning; Géraud
  checks it with his longest trailer in step 6.
- **Curved or busy roads.** A joint may fall close to a junction. Mitigation: the joint stops 1 m
  before it and the warning shows the real radius.
- **A vehicle on the road starting on an entry curve.** A curve node near a joint can be chosen as
  a route start when its direction matches the vehicle's. Mitigation: Secondary nodes; observed in
  step 6.

## 12. Render plan for the visual options (TDC06)

Decided 2026-12-01 (Géraud): P1a, P2a, P3b, P4a, and P5a modified (section 16.3).

The renders are made before step 4, from a synthetic network (no map image), by a Java2D harness
in `spikes/ui-1201/parking/harness/` (git-excluded, like `ToolPanelWireframe`). Each image
carries, inside the image, a cartouche with the option name and a few words. Géraud answers by
option names.

| Board | Options |
|---|---|
| P1 Point markers | P1a coloured rings with text labels; P1b letter badges G, D, R, T; P1c small icons (house, door, road sign, U-turn arrow) with labels on hover. |
| P2 Road highlight | P2a translucent accent underlay along the road; P2b dashed outline on both sides; P2c road links redrawn in the accent colour. |
| P3 Axis and Door drag | P3a dashed axis always shown; P3b axis shown only while dragging, with M's sliding range in bold. |
| P4 Merge on drop | P4a merge ring and "Merge" label on the hovered node; P4b merge ring only, the label in the Pending section after the drop. |
| P5 Tool panel page | P5a the page of 4.10 with the destination field; P5b the same with the Manoeuvre row folded into the header. |

## 13. Related backlog items

- "Two reverse links facing each other" (new check): the manoeuvre never writes that combination.
- The speed view does not apply to reverse links; the manoeuvre's curves show in it like any path.

## 14. Glossary of settings keys

`ManoeuvreTurnRadius` (6, 8, 10, 12; default 8), `ManoeuvreNodeType` (`MAIN`, `SECONDARY`; default
`SECONDARY`), keybind action `MANOEUVRE` (no default key).

## 15. Open questions for Géraud (all decided)

1. **How is the tool invoked?** Recommendation: a new Manoeuvre tool in the Links group, with a
   Manoeuvre row holding one "Reverse parking" card. A Link tool mode would break the shared
   settings of pending paths, and the Markers group is about destinations.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

2. **Default key?** Recommendation: none, bindable in the Keybinds tab, as for Resample. P is
   free if Géraud wants one.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

3. **Where do the entry curves end?** Recommendation: at T itself, so the cusp is at T and the
   tractor is aligned when it stops. An axis stretch before T would let AutoDrive reverse early.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

4. **Does the reverse line cross the road with a node?** Recommendation: no node. A junction at
   the crossing would let vehicles reverse straight from the road.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

5. **Node type of the manoeuvre's nodes?** Recommendation: its own setting, default Secondary, so
   through traffic does not use the manoeuvre as a U-turn. Road joints keep the road's flag.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

6. **How is a merge "proposed" on drop?** Recommendation: the merge ring and a "Merge" label
   while hovering, the merge on release, a Detach button in the Pending section, and Alt to never
   merge. A confirmation after every drop would slow every adjustment.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

7. **One-way road?** Recommendation: build only the upstream entry and the downstream exit, and
   say so in the Pending section.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

8. **Turning radius?** Recommendation: a setting with 6 / 8 / 10 / 12 m cards, default 8 m.
   Target speed keeps its role (node spacing) and does not set the radius.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

9. **Destination on G?** Recommendation: keep an existing one; otherwise create "Garage" (made
   unique) with an editable name field, in the same undo step.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

10. **Tool switch or save with an invalid manoeuvre?** Recommendation: a valid one is applied (as
    pending paths); an invalid one is dropped with a message, since it cannot be written.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

11. **Can the user move the curve handles?** Recommendation: not in this version. The curves stay
    derived from the points and the radius, which keeps all four consistent.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

12. **Default door distance?** Recommendation: 10 m from G, clamped to 3 m from G and from the
    crossing. M is draggable anyway.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

## 16. Decisions after the renders (Géraud, decided 2026-12-01)

### 16.1 Visual choices

- **P1a**: the points are rings with text labels (Garage, Door, Road, Align, Turnaround).
- **P2a**: the chosen road has a translucent accent underlay along its whole path.
- **P3b**: the axis is not drawn at rest. While a slidable point (Door or Align) is dragged, the
  axis shows as a thin dashed line and the point's sliding range is drawn bold on it.
- **P4a**: while G or T is dragged over a node, that node shows the merge ring and a "Merge"
  label.

### 16.2 Vehicle presets replace the Turning radius cards

The page offers **Vehicle** cards. Each preset is a turning radius and a rig length; the values
are estimates, to tune in game.

| Card | Turning radius | Rig length |
|---|---|---|
| Car | 6 m | 5 m |
| Tractor (default) | 8 m | 8 m |
| Tractor + trailer | 10 m | 18 m |
| Truck + trailer | 12 m | 20 m |

A small dim line under the cards says what the selected card assumes, for example "radius 8 m,
length 8 m". The setting key is `ManoeuvreVehicle` (`CAR`, `TRACTOR`, `TRACTOR_TRAILER`,
`TRUCK_TRAILER`; default `TRACTOR`). It replaces `ManoeuvreTurnRadius`. The radius drives the
joint search of 4.4 exactly as before.

### 16.3 Tool panel page (P5a modified)

The page follows the Tool panel conventions (labels on the left, cards on the right):

1. **Manoeuvre**: the single "Reverse parking" card, first on the page, with the dim text "More
   manoeuvres coming soon" beside it.
2. **Node type**: Main / Secondary (default Secondary).
3. **Vehicle**: the four cards of 16.2 and the dim line under them.
4. When a manoeuvre is pending: the destination line or the Destination name field, "Garage: node
   1234 · Detach" when merged, the tightest-turn line, the validation lines, then the row with
   Cancel and Apply with their key caps (Esc, Enter) and the pending count on that row.

### 16.4 Align point

- **Place.** Align (A) lies on the axis between the crossing and T. The tool places it at the
  rig length from T towards the road: `A = T − length · u`. It is clamped to stay at least
  `ALIGN_CLEARANCE` = 3 m past the crossing and at least 1 m before T.
- **Links.** The entry curves end at A, tangent to the axis (control point from
  `TangentJunction.controlPoint(joint, road direction, A, −u)`). A one-way straight runs from A to
  T. The reverse line from T to the door does **not** go through A: it has a node 1.5 m on each
  side of A, and one link spans A. If the reverse line went through A, A would have a reverse
  outgoing link, and AutoDrive's pathfinder would allow a cusp at A ("reverse start") and reverse
  from there without driving to T.
- **Drag.** A slides along the axis, like the Door, within its clamp. The planner keeps a
  user-placed A where it was dropped (clamped) when other points move.
- **Measure.** A distance line runs parallel to the axis between A and T, offset to one side,
  with end ticks and its length in metres. It is green when the length is at least the vehicle's
  rig length, amber when it is at least 75 % of it, red below. A red measure is a warning, not a
  blocker. There is no measure on the garage side.
- **Door.** The Door keeps its default of 10 m from G and stays slidable: one may park a trailer
  and leave with the tractor alone.

### 16.5 Validation

- New blocking rule: Align lies between the crossing plus 3 m and T minus 1 m. Because of the
  clamp, it fails only when T is less than 4 m past the crossing ("The turnaround is too close to
  the road").
- The red measure (A–T shorter than 75 % of the rig length) is a warning line in the Pending
  section, like the tightest turn.

### 16.6 Acceptance criteria added

- AC17 The entry curves end at A, tangent to the axis within 1°, and the link A → T is one-way.
- AC18 No link of the reverse line touches A, and no reverse-line node lies within 1.4 m of A.
- AC19 Route emulation: from the road, the route to G passes A, then T, then reverses; it never
  reverses from A.
- AC20 A defaults to the rig length from T, slides on the axis within its clamp, and the measure
  colour follows the 100 % / 75 % thresholds.
- AC21 The Vehicle cards set the radius and the rig length; the dim line shows both.


### 16.7 Four road joints (Géraud, decided 2026-12-01, after trying it live)

This supersedes the two shared joints of 4.4 (L and Rt).

- **One joint per curve.** On a two-way road, each side of the crossing has an entry joint (In,
  where an entry curve leaves the road) and an exit joint (Out, where an exit curve joins it). On a
  one-way road there is one entry joint upstream and one exit joint downstream. An exit curve never
  ends on the node an entry curve starts from.
- **Placement.** The planner places each joint at its own smallest distance from the crossing
  (0.25 m grid) that keeps its curve's radius at least the vehicle's. On one side the entry and the
  exit joint stay `JOINT_GAP` = 2 m apart along the road, so they never merge: the joint the user
  did not place moves (the exit first, further from the crossing when there is road for it).
- **Drag.** A joint slides along the road polyline, between 1 m from the crossing and 1 m before
  the junction or road end of its side; its range is drawn bold while it is dragged (P3b). Over a
  road node of its side it takes that node (merge ring and "Merge", P4a). Alt keeps it free. Picking
  another road forgets the slid joints.
- **Map.** Each joint has a small ring and an "In" or "Out" tag across the road from its curve.
- **Writing.** Several joints on one road link are all inserted, in their order along it
  (`PendingPathSet` now splits what is left of a link between the nodes inserted before).
- **Acceptance.** AC22: four distinct joint nodes on a two-way road, each with exactly one link
  to the manoeuvre (entry joints start a curve, exit joints end one). AC23: a slid joint stays
  where it was put; the other joint of its side keeps the gap. AC24: the route emulation still
  enters by T, leaves by an exit curve, and through traffic stays on the road.

### 16.8 Main road first, Shift for secondary roads (decided 2026-12-02, after trying it live)

Problem seen live: with Garage 1's manoeuvre written, a reverse parking placed for Garage 2 next
to it took Garage 1's secondary manoeuvre lanes as its Road and put its In and Out joints on
them, instead of the main road a few metres further.

- **Main roads only, by default.** A road link is a main link: both its nodes are main (regular)
  nodes. Secondary links, other manoeuvres' lanes among them, are not candidates for the crossing,
  and a link with one secondary end is not a main link.
- **Secondary branches do not stop a main road.** The road's chain is walked over main links
  only, so a junction made by secondary links (another manoeuvre's joints) is a simple node of the
  road: the joints may slide past it, up to 1 m before a real main junction or road end.
- **Shift opens secondary roads.** Shift held while placing the turnaround, while dragging the
  garage, the turnaround, Door or Align, or while clicking a road node lets secondary links be
  roads too (the previous behaviour, for farms that only have secondary tracks). The choice made
  at the last placement or drag stays; a secondary road picked with a Shift click stays allowed.
  The live preview before the turnaround is picked follows Shift.
- **A secondary road node needs Shift.** A click on a node of a secondary road without Shift is
  refused with the hint below. A road joint dropped on a secondary node takes it when Shift is
  held (or the manoeuvre already uses secondary roads); without it the joint only slides.
- **Hint.** When no main road crosses the axis but a secondary one does, the text panel says once,
  at the placement or drop: "No main road here: hold Shift to use a secondary road".
- **Help.** A Controls row "Shift + left click: Also use secondary roads (place, drag or click a
  road node)", in the Garage and Pending states; one sentence in the tool's help steps.
- **Acceptance.** AC25: Garage 1's manoeuvre written (secondary nodes), a garage 6 m beside it
  with the same axis direction gets the main road as Road, every joint on it, a valid plan, and the
  route emulation backs into the second garage from its own turnaround. AC26: a secondary road
  nearer the garage than a main road is skipped; with Shift it is the Road. AC27: an area with only
  a secondary road gives "No road" and the hint; Shift gives a valid plan on that road. AC28: a
  click on a secondary road node changes the road only with Shift. AC29: the main road runs on
  through junctions of secondary branches; with Shift those junctions stop it, as before.

### 16.9 AutoDrive reverse geometry (decided 2026-12-02, after trying it live)

Problem seen live: vehicles do not follow the drawn manoeuvre and reverse parking fails. The
research note `docs/notes/2026-12-02-autodrive-speed-and-steering-research.md` (sections 1.5, 2
and 7.2) explains why. Reversing with a trailer, AutoDrive targets the current waypoint, counts it
as reached 9 m away (3 m on the last node or at a cusp) and steers with a slow correction loop on
the trailer axis (hitch angle clamped to ±40°, 5 to 11 km/h). It treats a node as a cusp only
when the turn there is over 100°. Going forward, a trailer runs 1.6 to 1.9 m inside the tractor's
line on a 10 m curve.

- **Straight reverse leg.** The reverse leg (Turnaround, Align, Door, Garage) is a straight line
  on the axis with no curve detail. Its length from the turnaround to the garage should be at
  least 9 m plus the rig length (`AD_REVERSE_REACH` = 9 m). When the user's placement makes it
  shorter, the Pending section shows the warning line "Reverse leg too short for AutoDrive: 16 m,
  needs 17 m" in the warning colour, like the tightest turn. Apply stays allowed.
- **Forward leg ends on the axis.** The forward leg ends with a straight of at least the rig
  length from Align to the turnaround, on the axis (Align's default of 16.4, unchanged; the
  existing measure warns when the user makes it shorter).
- **Cusp over 100°.** The turn at the turnaround, between the forward link arriving there and the
  first reverse link, measured in XZ as AutoDrive does, must be over 100° (`AD_CUSP_MIN_TURN`).
  The writer asserts it (with assertions on). Should the geometry ever fail it, the Pending
  section shows "Turnaround turn N°: AutoDrive needs over 100° to reverse there" in the warning
  colour; Apply stays allowed.
- **Trailer offset.** Each vehicle preset has a trailer offset: 1.8 m for Tractor + trailer and
  Truck + trailer, 0 for the others (an estimate from the research note, to calibrate in game).
  The forward curves (entries from the road, exits to the road) are drawn at the turning radius
  plus the trailer offset, so the tractor goes wider and the trailer stays on the drawn trace. The
  joint search, the "too close" rule and the tightest-turn warning use that radius. The dim line
  under the Vehicle cards says it: "radius 10 m + 1.8 m for the trailer, length 18 m".
- **Node spacing.** Curves keep the spacing the planner uses (`AdaptiveSpacing`, unchanged here).
  The straight legs get no node but their required stops: the garage, the door, the stops 3 m
  around the crossing and 1.5 m around Align, Align and the turnaround. A straight link longer
  than the Checks' long-link limit (30 m) is cut in equal links, so no check flags it.

Acceptance:

- AC30 The reverse leg is written straight on the axis; on a 50 m axis with the road at 30 m its
  only nodes are G, M, the two crossing stops, the two Align stops, A and T.
- AC31 A placement whose reverse leg is shorter than 9 m + rig length shows the reverse-leg
  warning in the warning colour, and Apply stays enabled.
- AC32 The forward straight from Align to the turnaround is on the axis and at least the rig
  length by default; the entry curves meet it tangent to the axis.
- AC33 The written turn at the turnaround is over 100°; the writer refuses a turn of 100° or less
  when assertions are on.
- AC34 Tractor + trailer and Truck + trailer carry a 1.8 m trailer offset; their forward curves
  have a minimum radius of at least the turning radius plus 1.8 m, with their joints further from
  the crossing than without the offset.
- AC35 No straight link of the manoeuvre is longer than 30 m; a long leg is cut in equal links.
