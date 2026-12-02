# Deform tool (drag a path like proportional editing) — design

Date: 2026-12-01
Branch: `docs/path-deform-spec` (from `local/all-height-fixes` at `2970955`)
Status: validated by Géraud on 2026-12-01, with every open question decided as recommended
(section 14)
Revised 2026-12-02 (Géraud): the tool's key is **Shift + P**, "deform Path" (sections 4, 7, 8 and Q6).
Depends on: `PathWalk`, `PathResampler`, `ResamplePlan`, `NetworkEdit`, `AdaptiveSpacing`,
`TargetSpeed` (all merged into `local/all-height-fixes`).

## 1. Problem

Géraud's request: "A dedicated tool, right under the Path tool, to deform a path by dragging one
of its nodes, like Blender's proportional editing."

Today a right drag moves one node, or the selection it belongs to, rigidly. On a dense path
(recorded paths have a node every 1 to 3 m) moving one node makes a kink: the node goes aside,
its neighbours stay, and the two links around it form a sharp corner. AutoDrive brakes hard there.
To bend a road smoothly the user must move dozens of nodes one by one, or delete the path and
draw it again.

The new tool moves the grabbed node and lets the nodes of the same path follow with a smooth
falloff along the path. Fixed nodes (junctions, ends, destinations) never move. On release the
deformed span is resampled with the existing pipeline, so spacing and turns are right.

## 2. Vocabulary

- **Grabbed node (G)**: the node under the pointer when the left drag starts.
- **Drag vector (d)**: pointer position minus press position, in world metres (x, z).
- **Ray**: the nodes met when walking the path from G in one direction, in order
  (`PathWalk.fromLink(G, neighbour)`), up to and including the first anchor.
- **Anchor**: a node that never moves and stops the influence (3.2).
- **Arc distance s(N)**: the length of the path from G to a node N, measured along the links on
  the positions at the press, not as a straight line.
- **Radius (R)**: the influence radius, in metres of arc distance.
- **Influence span**: the nodes with a weight above zero, plus the first fixed node on each ray.

## 3. Decisions

### 3.1 Gesture

| Gesture | Effect |
|---|---|
| Left drag on a node | Deforms its path (3.3 to 3.5). One undo step on release. |
| Wheel during the left drag | Changes the radius: one notch multiplies or divides R by 1.15, within 2 to 200 m. The map does not zoom during the drag. The new R is kept as the setting. |
| Esc during the drag | Cancels: every node goes back to its press position, nothing enters the undo history. |
| Right press during the drag | Cancels, as Esc (Blender does the same). |
| Hover over a node (no button) | Highlights the influence span the drag would take (3.6). |
| Wheel without a drag | Zoom, as in every tool. |
| Right drag on a node | Unchanged app-wide rigid move of that node (`NodeDragMover`). This is how one node is moved alone. |
| Left click without a drag, left drag off the nodes | Nothing. |
| Right click, Esc without a drag | The app-wide cancel rule (tool panel spec, 6.1): back to Select. |

**Modifiers: none** (Q9). Grid snapping, node snapping, Alt, Shift and Ctrl do nothing in this
tool. Snapping the grabbed node onto another node would superpose two roads, which is a merge,
not a deformation. Keeping the height is automatic (3.7), so Shift is not needed. Keyboard
shortcuts other than Esc are ignored during the drag, so a tool switch or a save cannot happen
in the middle of it.

The grabbed node moves by d, not to the pointer, so it does not jump when the press is a few
pixels off its centre.

### 3.2 Anchors

A node that is not G is an anchor when any of these is true:

| # | Rule | Source |
|---|---|---|
| 1 | It has three or more distinct neighbours (junction). | `PathWalk` stops there. |
| 2 | It ends the path: one neighbour, or no way in or no way out. | `PathWalk.isSimple` is false. |
| 3 | It carries a map marker (destination), parking included (`MapMarker.parkedVehiclesList`). | Same rule as `PathNodeRemover.check` and resample rule 4. |
| 4 | It is not on G's rays (another path). | The influence follows the path only, never the straight distance. |

A ray stops at its first anchor. The anchor does not move, and nothing beyond it moves. Flag
changes, link type changes and sharp corners are **not** anchors for the deformation: they are the
same road. They stay anchors of the resample (`PathResampler` rules 5 to 7) when it runs on
release.

**G itself may be anything** (Q1, Q7). The anchor rules apply to the other nodes only:

- G is an ordinary node: two rays, one on each side.
- G is a path end: one ray.
- G carries a destination: it moves with its marker (the marker is stored on the node), and its
  path follows as for an ordinary node.
- G is a junction: one ray per branch (`PathWalk.fromLink(G, n)` for each neighbour n), each
  stopping at its own first anchor. Moving an intersection then bends every road into it.
- G is isolated: it moves alone.

### 3.3 Weight and falloff

For a node N on a ray, t = s(N) / r, where r is the ray's **effective radius**:
r = min(R, s(first anchor of the ray)) (Q2). The weight is w(t) for t < 1, and 0 from t = 1 on.
The falloff ends exactly at an anchor that is closer than R, so the anchor never sees a kink.

| Card | w(t) | Shape |
|---|---|---|
| **Smooth** (default) | 1 − (3t² − 2t³) | Bell with a flat top and flat feet (smoothstep). |
| **Linear** | 1 − t | Straight slopes; a point at G. |
| **Sharp** | (1 − t)² | Steep near G, long soft tail; a point at G. |

On a closed loop with no anchor, both rays meet; each node takes its smaller arc distance, and R
is limited to half the loop's length.

### 3.4 Movement

At every drag event, every node N with a weight takes position(N at press) + w(N) × d. The
positions are recomputed from the press positions, never accumulated, so turning the wheel back
gives back the same shape. Arc distances are measured once, at the press, on the press positions,
up to 200 m (the largest radius) or the anchor on each ray.

### 3.5 Release: resample or keep the nodes

A setting **Resample on release** (key `DeformResample`, default on, Q3) chooses:

- **On**: the moved positions are written, then `PathResampler.plan` runs with the selection
  "moved nodes plus the first fixed node of each ray". By resample rule 3 those fixed nodes become
  the span's anchors, so only the influence span is resampled. The centripetal Catmull–Rom curve
  passes through every moved node (G included), and `AdaptiveSpacing` places new nodes at no more
  than Max node spacing with turns under the Target speed's turn (`ToolSettings.getMaxTurnDegrees`).
  The spline is built over the whole chain, so the curve stays tangent-continuous at the span's
  ends. The old nodes of the span, G included, are replaced. Resample rules 5 to 7 (flag change,
  link type change, corner of 45° or more) keep their nodes, at their moved positions.
- **Off**: the moved nodes stay where the drag left them. Links stretched beyond Max node spacing
  stay long; the Long links check reports them.

Recommendation: on. A deformation stretches links on its slopes and squeezes them near G; without
resampling a 30 m bend on a 2 m path leaves links of 4 m next to links of 0.5 m and turns that
AutoDrive brakes on. The off position exists for the user who wants exactly the nodes he moved.

### 3.6 Preview during the drag

- **Influence span**: on hover and during the drag, the nodes of the span are drawn with a ring
  whose opacity is their weight, and the links of the span in the accent colour. A thin dashed
  circle of radius R around G's press position gives the scale (Q4). A small label beside the
  pointer shows "R 30 m".
- **Moved nodes**: during the drag the real nodes move (as the right drag does today), so links,
  arrows and markers follow live. Esc puts the press positions back exactly.
- **Resampled result** (Resample on release on): the planned new nodes and links are drawn
  translucent in the span's link colours, and the moved old nodes are hidden, with the
  `ResamplePreview` drawing and hiding code (`hidesNode`, `hidesLink`). So the preview shows what
  the release will commit (Q10).
- **Turn badges** (`PreviewTurnBadges`) mark the previewed nodes where AutoDrive still brakes, and
  the page's Speed row shows "Slowest 34 km/h (turn 16°)" over the span.
- The plan is rebuilt at most once per repaint (events are coalesced). The `PathWalk` is built
  once at the press and passed to a new `PathResampler.plan` overload.
- Checks (`StaleNodes`) do not re-run during the drag, only after the release.

### 3.7 Heights

Hybrid rule, as in Resample (resample Q2):

- A moved node that lay on the ground at its press position (within 0.3 m of the heightmap,
  `PathResampler.GROUND_TOLERANCE`) takes the heightmap height at its new position.
- Any other moved node (bridge, ramp) keeps its height.
- Without a heightmap, or with one whose scale fails `NetworkChecks.isScalePlausible`, every node
  keeps its height.

The heights are set before the resample runs, so the resample's own hybrid rule sees ground nodes
on the ground at their new positions. The right drag sets every node to the heightmap, which
drops bridges; this tool does not.

### 3.8 Undo and selection

- One release is **one undo step** (`DeformEdit`): the press and release positions (x, y, z) of
  every moved node, then, with Resample on, the `NetworkEdit` of the resample. Undo reverses the
  `NetworkEdit` (the same old node objects come back) and then puts the press positions back.
  Redo replays both.
- A drag with d = 0 at release (or only wheel turns) records nothing.
- After the release **nothing is selected** (tool panel spec 6.3.2, Q8). A selection made before
  the drag is cleared, as Merge and Resample do: the tool works on paths, not on the selection, and
  some selected nodes may be gone.
- Undo selects the restored nodes and the first fixed node of each ray (6.3.3); redo selects
  nothing. `getChangedNodes` reports the moved, removed and created nodes, so the checks re-run on
  them.

## 4. User interface

### 4.1 Toolbar

- Button `DeformPathButton`, name **Deform** (`toolbar_label_DeformPathButton`, Q5), in the
  **Paths** group right after Path: Path, Deform, Flip, Cut. With labels shown it sits right under
  Path; in the 4-column grid the group stays one row (Arc, experimental, moves to a second row).
- Icon `editor/toolbar/buttons/deform_path_icon.svg` (new): a path of small node dots pulled into
  a bell, the top node filled in the accent colour with a short arrow away from the base, and the
  straight original path dashed and faint under it. Same stroke widths and contour rule as the
  link type icons (tool panel spec 5.2), so it reads at 24 px and on dark and light themes.
- Keybind `DEFORM_PATH_SHORTCUT` ("Deform tool") in the Keybinds tab, default **Shift + P** (Q6,
  revised 2026-12-02). It is saved under the XML id `DEFORM`; a profile whose old `DEFORM_PATH`
  entry is still unbound gets Shift + P, a key the user chose is kept. The key shows where every
  tool key shows: the Tool panel title ("Shortcut: [Shift][P]"), the toolbar tooltip and label
  column, the Help keys table and the Keybinds tab.

### 4.2 Tool panel page

Rows in the panel's card convention (tool panel spec 5.2, option cards variant A):

| Row | Content |
|---|---|
| Falloff | Three cards Smooth / Linear / Sharp, each with its curve as the icon (key `DeformFalloff`, default Smooth). |
| Radius | A slider from 2 to 200 m on a logarithmic scale, with the value as text ("30 m"); key `DeformRadius`, default 25 m. The wheel during a drag moves it. |
| Resample | One toggle card "Resample on release" (key `DeformResample`, default on). |
| Speed | During the drag: the slowest-speed line of the preview and the Speed view toggle card, as on the Path page. |

State line (state only, short): empty when idle; "Deforming 42 nodes" during the drag; "Deform
cancelled" after Esc; "Path deformed: 42 nodes → 37" after a release with resample.

Settings live in `ToolSettings` with the other tool settings, read and written in the editor XML.

### 4.3 Help

- `help_tool_DeformPathButton_what`: "Drag a node to bend its path smoothly; the nodes around it
  follow, junctions, ends and destinations stay."
- Controls rows (`BaseButton.controls()`), with two states, **idle** and **dragging**:

| Glyph | Meaning | States |
|---|---|---|
| Left drag on a node | Deform its path | idle |
| Wheel | Zoom | idle |
| Wheel | Change the radius | dragging |
| Esc, right click | Cancel the deformation | dragging |
| Right drag on a node | Move only that node | idle |
| Right click, Esc | Back to Select | idle |

- Locale keys for the name, tooltip, page rows, state lines and Help, guarded by
  `HelpLocaleKeysTest`.

## 5. Code structure

| Unit | Package | Role |
|---|---|---|
| `PathDeform` | `RoadNetwork` | Pure planner: from the network walk, G and R, the rays, anchors, arc distances, effective radii and weights; `positions(d, falloff)` gives the new (x, z) of every moved node. Touches nothing. |
| `Falloff` | `RoadNetwork` | Enum Smooth / Linear / Sharp with `weight(t)`. |
| `PathResampler.plan(walk, …)` | `RoadNetwork` | New overload taking a prebuilt `PathWalk`. |
| `DeformEdit` | `Classes/Links` | The undo step: position snapshot plus an optional `NetworkEdit`. |
| `DeformPathButton` | `GUI/Buttons/Toolbar/Nodes` | The tool: press, drag, wheel, Esc, release; live positions and heights; preview drawing. |
| `DeformOptionsPage` | `GUI/ToolPanel` | The page of 4.2. |

## 6. Performance

- At the press: one `PathWalk` (linear in the network's links, a few milliseconds on the
  14 000-node network) and the rays up to 200 m or their anchors (a few hundred nodes at most).
- Per drag event: one position update per moved node, plus, with Resample on, one plan of the
  span (about 64 curve evaluations per old link). Target: under 16 ms for a 300-node span in the
  14 000-node network, so the drag follows the pointer at 60 frames per second.
- Release: the resample `NetworkEdit` is linear in the network size (one list rebuild). Target:
  under 100 ms for a 300-node span.
- Hover highlighting reuses the press computation without the drag; it is recomputed only when
  the hovered node changes, not on every mouse move.

## 7. Acceptance criteria

- AC1 With d applied, G moves by exactly d, and every node with weight 0 keeps its press position
  (difference under 1e-9 m).
- AC2 Each falloff gives w(0) = 1, w(1) = 0 and is non-increasing on [0, 1]; Smooth has zero slope
  at both ends.
- AC3 Influence follows the path: a node of another path closer than R in a straight line does
  not move; a node on G's path farther than R along the path does not move even when it is close
  in a straight line (a hairpin).
- AC4 Every anchor rule of 3.2 has a test that fails when the rule is removed; an anchor closer
  than R ends its ray with weight 0 (effective radius).
- AC5 G as a path end moves one ray; G as a junction moves every branch to its own anchor; G with
  a destination moves with its marker unchanged otherwise.
- AC6 A closed loop with no anchor deforms symmetrically and R is capped at half its length.
- AC7 Wheel during the drag changes R by a factor of 1.15 per notch within 2 to 200 m, the shape
  is recomputed from the press positions (wheel up then down gives the same positions within
  1e-9 m), the map scale does not change, and the new R is saved.
- AC8 Esc or a right press during the drag restores every position and height exactly and leaves
  the undo history unchanged.
- AC9 Resample on: only the influence span is resampled; the first fixed node of each ray is the
  same `MapNode` object with the same position, flag and marker; every new link is no longer than
  Max node spacing + 1e-6 m and no shorter than 0.25 m − 1e-6 m; the curve passes through every
  moved position (the resample's AC2).
- AC10 Resample off: the network after release has the same nodes and links as before, only the
  moved positions differ.
- AC11 Heights: a moved node on the ground takes the heightmap height at its new position; a node
  5 m above the terrain keeps its height; without a heightmap every height is kept.
- AC12 One release is one undo step; undo restores the network exactly (same objects, order, ids,
  positions, flags, link lists); redo gives back exactly the state after release.
- AC13 After release nothing is selected; after undo the restored nodes and the ray ends are
  selected (`NoSelectionSideEffectsTest`, `ChangeablesReportNodesTest` extended).
- AC14 A drag of a 300-node span in a 14 000-node synthetic network costs under 16 ms per event
  and under 100 ms on release, on the build machine.
- AC15 The toolbar shows Deform right after Path in the Paths group; the Keybinds tab lists
  "Deform tool" with Shift + P (revised 2026-12-02, was no key), and Shift + P selects the tool;
  the page shows the four rows of 4.2; Help shows the rows of 4.3.
- AC16 `mvn test` passes.

## 8. Tests to write

| Test | Covers |
|---|---|
| `FalloffTest` | AC2. |
| `PathDeformTest` | AC1, AC3 to AC7 on small hand-built networks (straight path, hairpin, junction, destination, loop, two parallel paths). |
| `PathResamplerTest` (extended) | The `PathWalk` overload gives the same plan as today. |
| `DeformEditTest` | AC9 to AC12 with a deep compare of the network. |
| `DeformPathButtonTest` | AC7, AC8, AC13, the ignored shortcuts during the drag, no undo step for d = 0. |
| `DeformPerformanceTest` | AC14 on a generated grid network. |
| `HelpLocaleKeysTest`, toolbar and keybind tests (extended) | AC15. |
| `DeformShortcutTest` (revised 2026-12-02) | AC15: Shift + P selects Deform, belongs to no other action, shows on the tool and in the keybinds; the old unbound `DEFORM_PATH` entry gets Shift + P once. |

## 9. Scope

- The tool, its gestures, the planner, the live preview, the release with or without resample,
  undo, the page, Help, the icon and the keybind.
- Every path type and link type (`PathWalk` sees reverse links from both ends).

## 10. Out of scope

- Deforming the selection (Blender's proportional editing of selected vertices). The tool works
  on one grabbed node and its path.
- Influence by straight distance across paths (Blender's "connected only" off).
- Moving height with the drag (a vertical deformation).
- Rotation or scaling with falloff.
- Snapping the grabbed node to the grid or to another node.
- Upstream pull requests.

## 11. Related items

- The right drag rigid move stays as it is; a later change could give it the hybrid height rule
  of 3.7, so it stops dropping bridges. That is a separate fix.
- "Smoothing sharp turns" (backlog): a Deform drag with Resample on is a manual way to do it.

## 12. Implementation plan

Each step is one set of commits on `feat/path-deform`, onto `local/all-height-fixes`, tests
first. Estimates are agent wall time (TDD, merge and jar included) and Géraud's hands-on check.

| Step | Content | Tests | Agent (min) | Géraud (min) |
|---|---|---|---|---|
| 1 | `Falloff`, `PathDeform` (rays, anchors, arc distances, effective radii, junction and loop cases). | `FalloffTest`, `PathDeformTest` | 20 | 0 |
| 2 | `PathResampler.plan` overload with a `PathWalk`; `DeformEdit` with positions, heights and the optional `NetworkEdit`. | `PathResamplerTest`, `DeformEditTest`, `ChangeablesReportNodesTest` | 20 | 0 |
| 3 | `DeformPathButton`: press, drag, wheel radius, Esc and right press cancel, ignored shortcuts, release, selection rules; toolbar placement and keybind. | `DeformPathButtonTest`, `NoSelectionSideEffectsTest` | 25 | 0 |
| 4 | Preview: span highlight, dashed circle, radius label, resample ghost, turn badges, Speed row; `DeformOptionsPage`; settings in `ToolSettings`. | page and settings tests | 25 | 15 (bend real paths of the 14 000-node map) |
| 5 | Icon SVG, Help, locale keys, performance test. | `HelpLocaleKeysTest`, `DeformPerformanceTest` | 10 | 5 (icon and Help) |
| | **Total** | | **≈ 100 min** | **≈ 20 min** |

Step 1 and the overload of step 2 can run in parallel worktrees; step 3 needs 1 and 2; step 4
needs 3.

## 13. Risks

- **Wheel conflicts with zoom.** The map zooms on the wheel in every tool. Mitigation: the tool
  consumes the wheel only while its drag is under way (`ButtonInterface.mouseWheelMoved` and the
  map's wheel listener must agree); AC7 checks that the scale does not change.
- **The grabbed node disappears with Resample on.** The curve passes through where it was dragged,
  but the node itself is replaced. Mitigation: the ghost preview shows the result before release;
  the off setting keeps the nodes.
- **Squeezed falloff near a close anchor.** With an anchor 3 m from G, the slope on that side is
  steep and the resample may keep a sharp turn there. Mitigation: turn badges during the drag;
  the user can grab a node farther from the anchor.
- **Live resample cost on long spans.** A 200 m radius on a 0.5 m recorded path is 800 nodes.
  Mitigation: events coalesced to one plan per repaint; AC14 measures it; if it is too slow the
  ghost is drawn on release of the wheel or after 50 ms without movement.
- **Overlaps.** Bending a road onto a parallel lane is possible. Mitigation: the overlap check runs
  on the changed nodes after release.

## 14. Open questions for Géraud (all decided)

1. **Grabbed junction: refuse, move only that node, or bend every branch?** Recommendation: bend
   every branch, each to its own first anchor. Moving only the node is already the right drag,
   and a refusal would be a dead end in a tool meant to bend roads.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

2. **Anchor closer than the radius: squeeze the falloff to end at the anchor, or keep R and let the
   anchor take the kink?** Recommendation: squeeze (effective radius per ray). Keeping R would
   recreate, at the anchor, the very kink the tool removes.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

3. **Resample on release: on or off by default?** Recommendation: on, with the toggle on the page.
   Without it the deformed span keeps stretched and squeezed links and turns that slow AutoDrive.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

4. **How to show the radius: a circle, the highlighted span, or both?** Recommendation: both. The
   span highlight (ring opacity = weight) is exact, because the influence runs along the path; the
   dashed circle only gives the scale and is the familiar Blender cue.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

5. **Tool name: Deform, Bend or Sculpt?** Recommendation: **Deform**, Géraud's word, short enough
   for the labelled toolbar.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

6. **Default key?** Recommendation: none, bindable in the Keybinds tab, as for Resample (resample
   Q5).
   **Decided:** the recommendation. (Géraud, 2026-12-01)
   **Revised 2026-12-02 (Géraud):** Shift + P, "deform Path", next to the Path tool's P. Plain D
   (Snap to subdivisions) and Shift + D (Delete destination) were taken.

7. **Grabbed path end or destination node: move it, or refuse?** Recommendation: move it with its
   path. The anchor rules protect nodes the user did not grab; a node he grabs is meant to move,
   and its marker goes with it.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

8. **Selection after release: clear it, or keep the nodes still there?** Recommendation: clear it,
   as Merge and Resample do; undo selects what came back.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

9. **Modifiers (grid snapping, node snapping, Alt, Shift, Ctrl)?** Recommendation: none. Esc and
   the wheel are the only extras. Snapping onto a node would merge roads by accident, and the
   height rule of 3.7 makes Shift unnecessary.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

10. **Preview the resampled result live during the drag, or only on release?** Recommendation:
    live, coalesced to one plan per repaint. The user then sees the nodes and the speed he will
    get before he lets go, which is the point of a preview.
    **Decided:** the recommendation. (Géraud, 2026-12-01)

11. **Default and range of the radius?** Recommendation: 25 m by default, 2 to 200 m, wheel step
    ×1.15. 25 m bends a field road over about a dozen recorded nodes; 200 m covers a long curve on
    a main road.
    **Decided:** the recommendation. (Géraud, 2026-12-01)
