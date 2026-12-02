# Resample path (recompute the nodes of a path) — design

Date: 2026-12-01
Branch: `docs/resample-path-spec` (from `local/all-height-fixes` at `7f2ffcd`)
Status: validated by Géraud on 2026-12-01, with every open question decided as recommended
(section 14). Revised on 2026-12-02: applied at once, Undo is the cancel (section 4.0)
Depends on: `PathWalk` (merged into `local/all-height-fixes` at `4daef91`).

## 1. Problem

Géraud's request: "Recompute the nodes of a path."

Many paths of an existing network were recorded in game or drawn by hand. Their nodes are
unevenly spaced, some links are longer than 30 m, and many turns reach 5° or more, so AutoDrive
slows down on them. The Link tool now places new nodes with `AdaptiveSpacing` (every turn under
5°, links no longer than Max node spacing, no shorter than 0.25 m), but nothing applies that rule
to paths that already exist. Today the only way is to delete the path and draw it again, which
loses its shape.

The user wants to select a path (a double-click in Select, or any manual selection) and have its
ordinary nodes replaced by new ones placed by `AdaptiveSpacing`. The old nodes define the shape,
so the new nodes must lie on a smooth curve that passes through every old node, not on the old
straight segments. Nodes with a role (path ends, junctions, destinations, and so on) must stay
exactly where and what they are.

## 2. Vocabulary

- **Chain**: the ordered nodes of one path, as `PathWalk.Path.chain` returns them, including the
  junctions or ends it stops at.
- **Anchor**: a node of the chain that is kept unchanged. The curve passes through every anchor.
- **Span**: the part of a chain between two consecutive anchors. Each span is resampled on its
  own. Its old **interior nodes** are removed and replaced by new nodes.
- **Corner anchor**: an anchor where the curve is allowed to have a corner (no tangent
  continuity). Every other anchor keeps the curve smooth across it.

## 3. Decisions

### 3.1 Anchors

A node of a chain is an anchor when any of the following is true. Rules 1 to 3 come from
`PathWalk`, and rule 4 mirrors `PathNodeRemover.check`, which already refuses to remove a node
with a marker.

| # | Rule | Reason |
|---|---|---|
| 1 | It is a chain end: a junction (three or more distinct neighbours) or a dead end / node with one neighbour. | Other roads meet there. |
| 2 | It is not a simple node in `PathWalk` terms (no way in or no way out). | The path stops there. |
| 3 | It is the boundary of the selection: a selected node whose chain neighbour is neither selected nor an anchor. | Nodes outside the selection never change. |
| 4 | It carries a map marker (destination), parking included (parking is stored on the marker, `MapMarker.parkedVehiclesList`). | AutoDrive's destinations and `vehicles.xml` parking refer to markers. |
| 5 | Its full `flag` value differs from the flag of the previous or the next chain node. | The new nodes of a span take one flag (3.4). This covers Main / Secondary and AutoDrive's other bits (2 traffic system, 4 traffic system connection, 8 field point). |
| 6 | The link type or the direction changes at it (`LinkKinds.kindOf` of the link before differs from the link after, or a one-way flips its direction). | A span has one link type and one direction (3.4). |
| 7 | Its turn between the old links before and after it is 45° or more (corner anchor, Q1). | A turn that sharp at one node is a deliberate manoeuvre, not a sampling artefact. |
| 8 | For a closed loop with no other anchor: the chain's first node. | A loop needs one fixed node to start from. |

Not anchors, by decision:

- **Nodes with a check finding** (sharp or medium turn, long link, overlap). Resampling is often
  the fix for those findings, so they must not block it.
- **Nodes linked to another selected path.** Such a node has three or more neighbours, so rule 1
  already keeps it.
- **Secondary / Main changes** need no extra rule, because rule 5 covers them.

### 3.2 Interpolation: centripetal Catmull–Rom

The curve is a **centripetal Catmull–Rom spline** (parameter α = 0.5) through all old nodes of
the chain, anchors included. It is built once per chain, then cut into spans at the anchors.

Why this spline:

- It passes through every old node, so the shape stays the one the user recorded.
- Old networks mix very short links (0.5 m in recorded turns) with very long ones (30 m and more).
  The uniform Catmull–Rom (α = 0) makes loops and cusps on such uneven spacing, and the chordal one
  (α = 1) bulges on long links. The centripetal one is proven free of cusps and self-intersections
  within a segment, and it overshoots least next to short links.
- It is local: moving one old node changes the curve over four links only, so a span's result
  does not depend on far-away nodes.
- A straight run of collinear nodes gives a straight curve, so straight roads stay straight.

Rejected alternatives: a natural cubic spline through the nodes (global, one bad node ripples
along the whole path); Bézier fitting or B-splines (they approximate and do not pass through the
old nodes, which is a different feature, see 11); the Bézier of the Link tool (it needs control
points, which an existing path has none of).

**Behaviour at anchors.** Because the spline is built over the whole chain, it is C1 (smooth
tangent) across every ordinary anchor. A destination in the middle of a smooth road therefore
causes no kink. At a corner anchor (rule 7) the chain is split into two separate splines, so each
side ends with its own tangent and the corner stays a corner.

**Behaviour at chain ends.** A Catmull–Rom segment needs one point beyond each end. At a chain
end the phantom point continues the outer road when one of the end node's other links extends the
path within 30° (the same idea as `TangentJunction.outerDirection`), so the new nodes leave the
junction along the road they join. Otherwise the phantom point is the reflection of the second
node through the end node (Q3).

**Sampling.** Each span becomes an `AdaptiveSpacing.Path` (t from 0 at its first anchor to 1 at
its last anchor, mapped onto the span's Catmull–Rom segments). `AdaptiveSpacing.intermediates` is
called with the Max node spacing setting and `minSegments = 1`. `AdaptiveSpacing` measures arc
length with 1024 samples, which is too coarse on a 500 m span, so it gains an overload that takes
the sample count; the resampler passes `max(1024, 64 × old links in the span)`.

### 3.3 What a span may contain

A span is resampled when all its interior old nodes are selected, and when each of its two links
at the ends has one end selected and the other end selected or an anchor of the same chain. A span
with no interior node (one long link between two anchors) is resampled too when it qualifies,
which subdivides long links on curves and on straight parts alike.

### 3.4 Attributes of the new nodes and links

- **Flag (node type and the other AutoDrive bits).** The new nodes take the flag of the span's
  interior old nodes, which is uniform by rule 5. A span with no interior node takes the flag of
  the node the link enters (for a two-way link, Secondary if either end is Secondary), the rule
  `LongLinkSubdivider` already uses.
- **Height.** Hybrid rule (Q2). Where the old path followed the ground (both old nodes of the old
  link lie within 0.3 m of the heightmap), the new node takes the heightmap height. Elsewhere
  (bridges, ramps, no heightmap, or a heightmap whose scale fails `NetworkChecks.isScalePlausible`)
  the height is interpolated linearly by arc length between the old nodes around it. A plain
  "heightmap when loaded" rule would drop bridges to the ground, which is why it is not proposed.
- **Links.** Every new link of a span has the span's type and direction (uniform by rule 6):
  One-way, Two-way, Reverse or Reverse + one-way, written with `LinkKinds.set`.
- **No marker, no parking**: new nodes never carry one, because markers only sit on anchors.

### 3.5 Selection that is not a single simple path

The resampler takes the selection as it is.

1. It builds one `PathWalk` for the whole network (linear in the number of links), then walks the
   path of every selected node once (a node already walked is skipped).
2. In each chain it finds the anchors (3.1) and the spans that qualify (3.3).
3. Every qualifying span of every chain is resampled. Several paths, branches and gaps are
   therefore handled without asking anything.
4. Selected nodes that belong to no qualifying span are left alone: selected junctions, isolated
   nodes, single nodes between two anchors. The result line says so, for example "3 paths
   resampled: 412 nodes replaced by 186; 2 selected nodes skipped (junction or isolated)".
5. When no span qualifies, the Resample button is disabled and its tooltip says why: "Select a
   path, or at least two linked nodes".

### 3.6 Effect on Checks, saving and AutoDrive

- Destinations and parking survive, because they live on anchors. Markers are numbered at save in
  network order; new nodes are appended at the end of the list and carry no marker, so the marker
  order and the `parkDestination` values of `vehicles.xml` are unchanged.
- **Numeric node ids shift**, exactly as after a Delete: `RoadMap.removeMapNode` moves every id
  above a removed node down by one, and `GameXML` writes ids by list position. Nothing in the
  editor or in AutoDrive keeps a node id across a save: AutoDrive rebuilds its graph from the
  file, and its destinations refer to markers. The acceptance criteria therefore check that
  anchors are the **same `MapNode` objects** with the same position, flag and marker, not the same
  number.
- Earlier undo steps keep references to the removed `MapNode` objects. Undo of the resample puts
  the same objects back (not copies), so the history before it stays valid.
- The change reports its nodes (`getChangedNodes`: anchors whose links changed and removed nodes;
  created nodes as well), so `StaleNodes` re-runs the checks on the path. The turn and long-link
  findings on the path are expected to disappear, except where a curve is too tight for 5° at
  0.25 m links (radius under about 2.9 m).

## 4. User interface

### 4.0 Revised 2026-12-02: applied at once, Undo is the cancel

Géraud asked on 2026-12-02 for no Apply button on Resample: Undo is enough to cancel it. This
section replaces 4.2 and the preview parts of 4.1 and 4.3.

- A click on the **Resample** card, or the `RESAMPLE_PATH` key, applies the resample to the
  current selection at once, as **one undo step**. There is no preview, no Pending section, no
  Cancel and Apply row, and no pending state: Enter and Esc have nothing to do with Resample, and
  the Select tool's controls list no Enter or Esc row for it.
- The card keeps its rules: it is disabled when the selection holds no path, with the reason in
  its tooltip, and its tooltip names the count ("Resample (3 paths)").
- After the action the selection is cleared, as after the other actions. Undo restores the
  network exactly and selects the old nodes with their anchors (4.3).
- The text panel says once what happened, for example "Resampled 2 paths: 22 → 33 nodes,
  slowest 57 km/h" (", no slow-down" when AutoDrive keeps its speed everywhere), followed by the
  skipped nodes if any.
- Tool switch, save, right click and undo need no special case any more, since nothing is ever
  pending.
- The P3 drawing of a resample plan stays: the Deform tool shows its live resample with it.

### 4.1 Where the action lives

- **Select tool page**: a "Path" section under the selection count, shown when the selection has
  at least one qualifying span. It holds a **Resample** button with the count, for example
  "Resample (3 paths)".
- **Keybind**: a new `RESAMPLE_PATH` action in the Keybinds tab, with no default key (Q5). Enter
  is not used, because Enter is Apply while the preview is shown.
- Not on the toolbar: Resample acts on a selection, as Merge does, and the toolbar is being
  reduced (tool panel spec, section 3).

### 4.2 Preview, Apply and Cancel

*Superseded on 2026-12-02 by 4.0: Resample applies at once.*

Resample opens a preview; nothing changes in the network before Apply. The preview reuses the
pending-path look of the Link tool (tool panel spec, section 3.5):

- New nodes and links are drawn translucent, with their arrows in the span's link type colours.
- Old interior nodes that will be removed show the minus badge of the Node tool's Ctrl removal
  preview (`7f2ffcd`).
- Turn badges (`PreviewTurnBadges`) mark new nodes where AutoDrive would still brake.
- The Select page's Path section becomes a Pending section: "3 paths: 412 → 186 nodes", the
  slowest-speed line over all spans (the same text as `LinkOptionsPage.showSlowest`), then
  **Cancel (Esc)** and **Apply (Enter)**, Apply being the primary button.
- Changing Max node spacing in Settings › Connections updates the preview live.
- A selection gesture during the preview rebuilds the preview for the new selection, so the user
  can add or remove a path without starting again.
- Right click with a preview shown does nothing and shows the hint "Resample preview: Apply
  (Enter) or Cancel (Esc)", as the Link tool ladder does with pending paths (section 6.1, Q20).
  Esc cancels the preview. A second Esc clears the selection as usual.
- Picking another tool or saving applies the preview first, as one undo step (Q7, same rule as
  Q19 of the tool panel spec).
- Undo during the preview does nothing, as with pending paths (Q17 of the tool panel spec).

### 4.3 Undo and selection

- One Apply is **one undo step** for every span of every path.
- After Apply the selection is **cleared** (Q4). New nodes are never selected (rule 6.3.2 of the
  tool panel spec). The selected interior nodes are gone, and leaving a few scattered anchors
  selected would look like a bug, so the step behaves like Merge.
- Undo restores the old nodes and selects them with the anchors (rule 6.3.3). Redo does not
  select anything.

## 5. Code structure

| Unit | Package | Role |
|---|---|---|
| `CatmullRom` | `Classes/Curves` | Pure geometry: centripetal segment evaluation, chain splines with phantom ends. |
| `AdaptiveSpacing.intermediates(path, max, minSegments, samples)` | `Classes/Curves` | New overload with the arc-length sample count. |
| `PathResampler` | `RoadNetwork` | Pure planner: selection → chains (`PathWalk`) → anchors → spans → new positions, flags, heights, link types. Returns a `ResamplePlan`; touches nothing. The terrain is passed in as a function, so tests need no heightmap. |
| `ResamplePlan` | `RoadNetwork` | Spans, new points, removed nodes, counts and refusals; drawn by the preview, applied by the edit. |
| `NetworkEdit` | `Classes/Links` | The undo step. It generalises `OverlapMerge`'s method: the whole network list and ids before and after, plus the link lists of the touched nodes. Removal is done in one pass over the network, not one `removeMapNode` call per node. |
| `ResamplePreview` | `GUI` | Draws the plan and owns Apply / Cancel; hooked into the Select tool. |
| `SelectOptionsPage` | `GUI/ToolPanel` | Path and Pending sections. |

## 6. Performance

- `PathWalk` indexes reverse links once per action: linear in the network's links, a few
  milliseconds on the 14 000-node network.
- The plan is linear in the selected chains: Catmull–Rom evaluation and `AdaptiveSpacing` cost
  about `samples` evaluations per span, under 10 ms for a 500-node path.
- The plan is rebuilt only when the selection or the spacing changes, never on repaint.
- Apply and undo are linear in the network size (one list rebuild), never quadratic. With one
  `removeMapNode` call per node, 500 removed nodes on 14 000 would cost 7 million list visits,
  which is why `NetworkEdit` does it in one pass.
- Target: plan plus Apply under 200 ms for a 500-node path in the 14 000-node network.

## 7. Acceptance criteria

- AC1 Every new node lies on the centripetal Catmull–Rom curve of its chain: its distance to a
  dense sampling of that curve (10 000 points per span) is under 0.01 m.
- AC2 The curve passes through every old node: evaluated at each old node's parameter, it is
  within 1e-6 m of that node.
- AC3 On a span whose curve radius is 2.9 m or more everywhere, every turn at a new node and at the
  span's anchors seen from inside the span is under 5° with Target speed No limit, and under the
  Target speed's turn otherwise (amended 2026-12-01: `TargetSpeed.maxTurnDegrees`, 10.2° at the
  default 50 km/h; see the tool panel spec, Link, Straight). Every new link is no longer than Max node
  spacing + 1e-6 m and no shorter than 0.25 m − 1e-6 m.
- AC4 Anchors are untouched: the same `MapNode` objects stay in the network with the same x, y, z,
  flag and marker (name, group, parking list); every node outside the processed spans keeps its
  position, flag and links.
- AC5 Old interior nodes of processed spans are no longer in the network; new nodes are appended
  at the end of the network list, and no new node carries a marker.
- AC6 Every new link has its span's type and direction, for each of the four link types, and the
  anchors' links to nodes outside the path are unchanged.
- AC7 Every rule of the anchor table (3.1) has a test that fails when the rule is removed.
- AC8 Collinear old nodes give collinear new nodes (deviation under 1e-9 m) spread evenly at no
  more than Max node spacing.
- AC9 Heights: on a path lying on the heightmap, the new heights are the heightmap's; on a bridge
  (old nodes 5 m above the terrain) they are interpolated between the old heights.
- AC10 A selection made of two separate paths, a branch at a junction, an isolated node and a
  selected junction resamples both paths and reports the skipped nodes.
- AC11 Undo restores the network exactly: same node objects in the same list order, same ids,
  positions, flags, and incoming and outgoing lists in the same order. Redo gives back exactly the
  state after Apply.
- AC12 Cancel and Esc leave the network unchanged; the preview creates no node in the network.
- AC13 After Apply nothing is selected; after undo the restored nodes and the anchors are
  selected (`NoSelectionSideEffectsTest`, `ChangeablesReportNodesTest` extended).
- AC14 Stability: resampling a path a second time changes its node count by at most one per span
  and places every new node within 0.1 m of the curve of the first result.
- AC15 Plan plus Apply of a 500-node path in a 14 000-node synthetic network takes under 200 ms
  on the build machine.
- AC16 `mvn test` passes.

## 8. Tests to write

| Test | Covers |
|---|---|
| `CatmullRomTest` | Passes through the control points; no cusp on uneven spacing (0.5 m next to 20 m links: the curve stays within 0.5 m of the old polyline); collinear input gives a straight curve; phantom ends (outer road, reflection). |
| `AdaptiveSpacingTest` (extended) | The sample-count overload gives the same nodes as today for 1024 samples. |
| `PathResamplerAnchorsTest` | One case per anchor rule of 3.1, and the "not anchors" cases. |
| `PathResamplerTest` | AC1 to AC3, AC5, AC6, AC8 to AC10, AC14; loops; corner anchors; spans with no interior node. |
| `NetworkEditTest` | AC11 with a deep compare of the network (ids, positions, flags, link lists in order). |
| `ResamplePreviewTest` | AC12, preview rebuilt on selection change, Enter / Esc / right click ladder, apply on tool switch. |
| `ResamplePerformanceTest` | AC15 on a generated grid network. |

## 9. Scope

- The planner, the preview, Apply / Cancel, undo, the Select page section and the keybind.
- Every chain the selection touches, with the anchor rules of 3.1.
- Help text for the Select tool (what Resample does, its gestures) and the locale keys.

## 10. Out of scope

- **Smoothing** (an approximating curve that does not pass through the old nodes). A recorded path
  with jitter keeps its jitter after resampling, because the curve goes through every old node.
- Moving anchors, or making anchors smoother (for example rounding a corner anchor).
- A "Resample" line action in Checks › Speed and Checks › Long links. It is an easy follow-up
  once the planner exists.
- Resampling while drawing with the Link tool (already done by `AdaptiveSpacing`).
- Upstream pull requests.

## 11. Related backlog items

`docs/notes/2026-12-01-backlog-after-tool-panel.md` lists the speed view, "smoothing sharp
turns automatically" and "merge parallel one-way roads".

- **Merge parallel one-ways** (two one-way lanes into one two-way path). The hard part is a good
  centreline. The resample pipeline provides it: one Catmull–Rom spline per lane, both sampled at
  the same arc-length fractions, averaged, then spaced by `AdaptiveSpacing`, and written and undone
  by `NetworkEdit`. The anchor rules also tell which lane nodes must be kept (junctions,
  destinations).
- **Speed view** (nodes coloured by AutoDrive's corner speed). It shows where resampling helps,
  and the resample preview could use the same colouring for its new nodes. Both use
  `AdaptiveSpacing.turnDegrees` and `NetworkChecks.cornerSpeedKmh`, so they stay consistent.
- **Smoothing sharp turns.** Resampling is the interpolating half of it. An approximating option
  could later be added to the same planner as a "Smooth" setting.

## 12. Implementation plan

Each step is one set of commits on `feat/resample-path`, onto `local/all-height-fixes`, tests first. Estimates are agent wall time
(TDD, merge and jar included) and Géraud's hands-on check, as in the tool panel spec.

| Step | Content | Tests | Agent (min) | Géraud (min) |
|---|---|---|---|---|
| 1 | `CatmullRom` and the `AdaptiveSpacing` sample-count overload. | `CatmullRomTest`, `AdaptiveSpacingTest` | 10 | 0 |
| 2 | `PathResampler` and `ResamplePlan`: chains, anchors, spans, flags, heights, link types. | `PathResamplerAnchorsTest`, `PathResamplerTest` | 25 | 0 |
| 3 | `NetworkEdit`: one-pass apply, exact undo / redo, reported nodes. | `NetworkEditTest`, `ChangeablesReportNodesTest` | 15 | 0 |
| 4 | Preview, Select page sections, Apply / Cancel, ladder, apply on tool switch and save, keybind. | `ResamplePreviewTest`, `NoSelectionSideEffectsTest` | 25 | 15 (resample real paths of the 14 000-node map) |
| 5 | Help and locale keys; performance test. | `HelpLocaleKeysTest`, `ResamplePerformanceTest` | 8 | 5 |
| | **Total** | | **≈ 85 min** | **≈ 20 min** |

Steps 1 and 3 can run in parallel worktrees; 2 needs 1; 4 needs 2 and 3.

## 13. Risks

- **Jitter is kept.** Interpolation reproduces every wobble of a recorded path. Mitigation: the
  preview shows it before Apply; smoothing is a later option (10, 11).
- **Bridges.** A heightmap rule would drop bridges to the ground. Mitigation: the hybrid height
  rule (3.4, Q2) and AC9.
- **Overshoot next to corner anchors.** Even the centripetal spline bulges a little near a tight
  turn. Mitigation: corner anchors from 45° (Q1) and the turn badges in the preview.
- **Id shifts.** Every id above a removed node moves, as after Delete. Mitigation: nothing keeps
  node ids across a save (3.6); AC4 checks object identity instead.
- **Parallel lanes close together.** Two one-way lanes a few metres apart can come closer after
  resampling. Mitigation: the overlap check runs on the changed nodes after Apply.

## 14. Open questions for Géraud (all decided)

1. **Corner anchors: keep a corner at an old node whose turn is 45° or more, or smooth through
   every node?** Recommendation: keep the corner from 45°. At that angle AutoDrive already drives
   at 12 km/h or less, so the corner is deliberate (field entries, turnarounds), and smoothing
   through it makes the curve bulge outside the old road.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

2. **Heights: heightmap when loaded, or the hybrid rule?** Recommendation: the hybrid rule
   (heightmap where the old path lay on the ground within 0.3 m, interpolation elsewhere). The
   brief's "heightmap if loaded" would flatten every bridge and ramp on the path.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

3. **Tangent at a chain end (junction or dead end): continue the outer road, or use only the
   path's own nodes?** Recommendation: continue the outer road when it extends the path within
   30°, otherwise use the reflection. The new nodes then join the road smoothly, which matters
   for AutoDrive's speed at the junction.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

4. **Selection after Apply: clear it, or keep the anchors that were selected?** Recommendation:
   clear it, as Merge does. The selected nodes are mostly gone, and a few anchors left selected
   look accidental.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

5. **Default key for Resample?** Recommendation: none, bindable in the Keybinds tab. Free letters
   are scarce, and the tool panel spec decided that free keys are better than surprising ones.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

6. **Where else should Resample appear?** Recommendation: only on the Select page for now. A
   "Resample" line action in Checks › Speed and Long links is a cheap follow-up once Géraud has
   used it on real paths.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

7. **Tool switch or save during the preview: apply or cancel?** Recommendation: apply, as one
   undo step, the same rule as pending paths (Q19 of the tool panel spec).
   **Decided:** the recommendation. (Géraud, 2026-12-01)

8. **Flags beyond Secondary (AutoDrive bits 2, 4 and 8): treat a change as an anchor?**
   Recommendation: yes. These bits come from the map's traffic system and fields, and the new
   nodes must not change them.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

9. **Spans that already meet the rules (all turns under 5°, links within the maximum): resample
   them anyway?** Recommendation: yes. The user asked for the selection to be recomputed, and
   skipping some spans silently would make the result hard to predict. The preview shows the
   change before Apply.
   **Decided:** the recommendation. (Géraud, 2026-12-01)
