# Merge parallel one-way lanes into one two-way path — design

Date: 2026-12-01
Branch: `feat/merge-parallel-one-ways` (spec first written on `docs/merge-parallel-spec`)
Status: validated by Géraud on 2026-12-01, with every open question decided as recommended
(section 14). Revised on 2026-12-02: applied at once, Undo is the cancel (section 4.0)
Depends on: `PathWalk`, `CatmullRom`, `AdaptiveSpacing`, `PathResampler`, `NetworkEdit` and
`ResamplePreview` (resample spec `2026-12-01-resample-path-design.md`, all merged into
`local/all-height-fixes`).

## 1. Problem

Backlog item "Merge parallel one-way roads" (`docs/notes/2026-12-01-backlog-after-tool-panel.md`).

AutoDrive recordings often produce two one-way lanes a few metres apart along the same trajectory:
one recorded on the way out, one on the way back. Géraud meant one two-way road. Today he merges
all the points by hand and then resamples. That takes many gestures, and the manual merge leaves a
zigzag path that only a resample can clean.

The user wants one action: select the two lanes, see the result, apply it. The action builds one
two-way path along the lanes' midline, places its nodes with the resample rules (`AdaptiveSpacing`,
Max node spacing, Target speed), keeps every junction and destination, and is one undo step.

## 2. Vocabulary

- **Lane**: an ordered run of nodes linked by one-way links all driven in the same direction. It is
  built from the selection (3.1).
- **Lane end node**: the node a lane starts from or arrives at. It is the first node beyond the
  selection along the run (usually a junction), or the lane's last selected node when the run stops
  there (a dead end).
- **Matched part**: the part of the two lanes where each point of one lane has a point of the other
  within the maximum gap, driven in the opposite direction (3.2).
- **Midline**: the curve halfway between the two lanes over the matched part.
- **Merged path**: the new two-way path that replaces both lanes.
- **Inner anchor**: a lane node that must survive inside the merged path: a junction with a side
  road, or a node with a marker (3.5).

## 3. Decisions

### 3.1 Building the two lanes from the selection

The selection is made as for Resample: a double-click on each lane, Shift to add the second one, or
any manual selection. The planner reads it as follows.

1. It builds one `PathWalk` for the network and walks every selected node's chain once.
2. It follows one-way links between selected nodes. It also crosses an **unselected junction** when
   the run enters it from a selected node and leaves it to a selected node in the same direction.
   A double-click stops at junctions, so a lane with side roads is selected in several pieces; this
   rule joins them again, and the crossed junction becomes an inner anchor.
3. The result must be exactly **two lanes**, and every selected node must belong to one of them.

The planner refuses the selection in these cases. Each refusal has a locale key and a message shown
in the button's tooltip and in the text panel.

| Case | Message |
|---|---|
| Fewer or more than two lanes | "Select two one-way lanes: double-click one, Shift + double-click the other." |
| A lane has a two-way, reverse or reverse + one-way link | "Merge needs one-way lanes. This lane has a two-way or reverse link." |
| A selected node continues in two directions (a branch) | "The selection branches at a junction. Select only the two lanes." |
| The lanes run the same way | "The two lanes run the same way. Merge needs lanes in opposite directions." |
| The lanes are too far apart (3.2) | "The lanes are more than 8 m apart over 35 m." (measured values) |
| One lane runs much further than the other (3.2) | "Lane 1 runs 30 m beyond the other lane. Click its extra nodes to deselect them." |
| Both lanes are one path joined by a turn | "The lanes are joined by a turn. Click the turn's nodes to deselect them." |
| Two markers would end on one node (3.4, 3.5) | "Two destinations would merge into one node. Merge or move one of them first." |
| The lanes carry different AutoDrive flags other than Secondary (3.6) | "The lanes carry different AutoDrive flags (traffic system or field)." |

The turn case needs a word. When the recording turned around at a dead end, both lanes form
one path through the turn, so the selection holds one lane only. Deselecting the turn's nodes
splits it into two lanes, and the end rule (3.4) then joins the turn's two ends into one node. The
turn becomes a closed turnaround loop at the end of the two-way road, which is what such a recording
meant. Automatic detection of the turn is out of scope (section 10, Q4).

### 3.1.1 Revised 2026-12-02: lanes sharing their end nodes

Bug: when the two lanes share both end nodes (or one of them), which is the usual shape of a road
recorded in both directions, the merge was not offered if the shared nodes were in the selection
(a rectangle selection includes them, and a double-click on a path with no junction takes the whole
loop). The lanes then form one chain of one-way links, A then B, closed on itself or doubling back
at the shared node, and the reader refused it as a closed ring or a turn. With the shared nodes left
out of the selection (a double-click on each lane stops at the junctions) it already worked.

Rule: in the chain of one-way links among the selected nodes, a node whose way in and way out
double back (more than 90 degrees) is a **shared end** when it is a junction (three or more
neighbours in the network) or lies on a closed loop of selected links. The chain is split there, and
the node ends both lanes, exactly as when it is not selected. The ends rule (3.4.1) then keeps it,
with all its other roads, as the end of the merged path. A single doubling back on an open chain at
a simple node is still a recording's turn (refused, 3.1). Variant with one shared end and two
distinct other ends: the shared junction is split the same way, and 3.4.2 or 3.4.3 handles the other
end. Tests: `LaneSharedEndsTest`.

### 3.2 Pairing: opposite and parallel

Each lane becomes a centripetal Catmull–Rom curve through its nodes (`CatmullRom`, as in the
resample spec 3.2, with the same phantom points at the ends). Lane B is read backwards, so both
curves run in lane A's direction.

Both curves are sampled by arc length, with `max(1024, 64 × links)` samples each. For each sample
of A, the planner finds the closest point of B. The search is monotone (the matched parameter on B
never goes back), so a lane that comes near itself is never matched to the wrong stretch.

- **Opposite**: at a matched pair, the heading of A and the heading of B (B read backwards) differ by
  less than 30°. Read forwards, the lanes are then opposite within 30°. If most matched pairs
  instead have the same heading forwards, the lanes run the same way and the selection is refused.
- **Parallel**: every matched pair is within the **maximum gap** of 8 m (Q1).
- **Matched part**: the longest stretch of A whose pairs are both within the gap and opposite. A
  stretch outside it at either end of a lane is a **tail**. A tail of up to `2 × 8 m = 16 m` is
  accepted, because lanes often end at different nodes of a junction. A longer tail is refused
  (Q6). A gap inside the matched part is refused, with its length in the message.

The maximum gap is a constant in v1 (Q1). AutoDrive recordings of two lanes are usually 3 m to 6 m
apart, and 8 m leaves room for wide roads without pairing two different roads.

### 3.3 Midline

- Each matched pair gives a midpoint `(A(s) + B(π(s))) / 2`. Two smooth curves within their radius of
  curvature give a smooth sequence of midpoints.
- The midline is decimated to one midpoint every 2 m. Midpoints within `2 × gap` of a lane end node
  are dropped, so the curve eases into the end node instead of bending at it.
  Amended 2026-12-01 (bug on short lanes, Les Alpes): the easing takes at most a quarter of the
  midline's length, and the middle of the midline always stays on the curve. Otherwise lanes shorter
  than about 32 m lost every midpoint, and the path became the straight chord between the end nodes.
- The merged curve is one centripetal Catmull–Rom spline through the start end node, the inner
  anchors (3.5) at their new positions, the kept midpoints, and the final end node. The phantom
  points continue the outer road within 30° when one exists, as in the resample spec (Q3 there).
- **Corners.** When both lanes have a corner node (a turn of 45° or more, resample rule 7) facing
  each other within the gap, the midpoint of the two corner nodes becomes a corner anchor and the
  spline is split there, as in the resample spec. A real road corner stays a corner.
- **Sampling.** Each span between two consecutive anchors becomes an `AdaptiveSpacing.Path`, sampled
  with Max node spacing, the Target speed turn limit, `minSegments = 1`, and the sample-count
  overload. This is the resample pipeline unchanged.

Rejected alternatives:

- **Arc-length fractions** (match A at 30 % of its length with B at 30 % of its length). It is
  simple, but it slides when one lane is longer than the other, which is the usual case at the ends.
- **Merging the nodes, then resampling** (Géraud's manual method). Pairs of nodes from two
  recordings never face each other, so the merged nodes zigzag, and the resample keeps the zigzag
  because its curve passes through every node.
- **Fitting one curve to the union of both lanes' nodes.** It approximates instead of averaging, and
  its error grows on curves where the inner lane is shorter.

### 3.4 Ends

Each end of the merged path has two lane end nodes: the node lane A starts from (`Ea`) and the node
lane B arrives at (`Eb`), or the reverse at the other end. The merged path must stay drivable in
both directions from and to everything both lanes reached.

1. **Same node** (`Ea == Eb`, a road splitting into two lanes at one junction): the merged path ends
   at it. Nothing else changes.
2. **Different nodes already joined by the network**: lane A's traffic came from `Ea`, so the
   network must lead from `Ea` to the kept end; lane B's traffic went to `Eb`, so it must lead from
   the kept end to `Eb`. The planner tries each node as the kept end and checks both routes with a
   bounded search (at most 3 links and `2 × gap` of driving, outside the lanes). If one choice works,
   the merged path ends at that node and the other node keeps its other links. Nothing outside the
   lanes moves. The typical case is a lane leaving a main road at node P and the other joining it at
   node Q a few metres along: the merged path ends at P or Q, and the main road joins them.
3. **Otherwise**: the two end nodes are **merged into one**, with the Merge rule (`OverlapMerge`):
   the kept node stays where it is, every link of the other node moves to it, a link between the two
   disappears. The kept node is the one with a marker, else the one with more distinct neighbours,
   else lane A's. Two markers are refused (3.1). The other node's roads move their last link by at
   most the gap.

Rejected alternative: **a short link between the two end nodes, or a new node between them.** Both
add a lateral link at about 90° to the road. AutoDrive drives a turn of 50° or more at 3 km/h, so the
junction would become a crawl. Merging gives the same connections without that turn (Q2).

A dead end (a lane that stops at a field, say) is handled the same way. Both dead ends are lane
nodes, so the one that is not kept is removed with the lanes, unless it carries a marker.
Amended 2026-12-01: when both end nodes of an end are dead ends (no road outside the lanes) and the
kept one carries no marker, the kept node moves halfway between the two, where the midline starts.
No road holds it in place, and keeping it on one lane pulled the whole path towards that lane.

### 3.5 Inner anchors: side roads, destinations, parking

A lane node is an inner anchor when it is a junction with a side road (crossed by rule 3.1.2) or
carries a marker, parking included (parking lives on the marker, `MapMarker.parkedVehiclesList`).

- **Inner anchors move onto the merged path.** Each one moves to its projection on the midline. It
  stays the same `MapNode` object, so its marker, parking and side links stay attached. Its side
  road's last link changes by at most half the gap.
- **Facing anchors merge.** When two inner anchors (one per lane, or two on one lane) project within
  1 m of each other along the midline, they become one node with the Merge rule of 3.4.3. The
  typical case is a road crossing both lanes, which becomes one crossroads.
- **Rejected: attaching the side road to the nearest new node.** The nearest node depends on the
  spacing, so the side road's link would change length and angle each time the settings change. It
  also loses the anchor's identity, which the markers and the undo rely on.
- Flags and the other node attributes do not create anchors (unlike resample rule 5), because the
  merged path takes one flag (3.6).

Every former connection stays drivable: the merged path is two-way, so a side road joined to either
lane reaches every place both lanes reached, in both directions. The merge adds connections (a side
road of lane A can now go the other way); that is the point of a two-way road.

### 3.6 Attributes of the merged path

- **Links**: every link of the merged path is Two-way, written with `LinkKinds.set`.
- **Flag**: Secondary when any lane node is Secondary, else Main (Q5). The other AutoDrive bits (2
  traffic system, 4 traffic system connection, 8 field point) must be the same on every lane node;
  otherwise the selection is refused (3.1). End nodes and side-road nodes keep their own flag.
- **Height**: the resample hybrid rule, applied to the two lanes. Where both lanes lie on the ground
  (within 0.3 m of a plausible heightmap) at the matched points, the new node takes the terrain
  height. Elsewhere it takes the mean of the two lanes' heights, each interpolated by arc length
  along its old link. Moved inner anchors take the same rule at their new position.
- **No new marker**: new nodes never carry one. Markers stay on their anchors.

### 3.7 Effect on Checks, saving and AutoDrive

As for Resample (resample spec 3.6): marker order and `vehicles.xml` parking are unchanged, numeric
ids shift as after a Delete, and the edit reports its nodes so `StaleNodes` re-runs the checks.
`checkAreaForNodeOverlap` runs on the new and moved nodes after Apply. The overlap findings that the
two lanes produced against each other disappear.

## 4. User interface

### 4.0 Revised 2026-12-02: applied at once, Undo is the cancel

Géraud asked on 2026-12-02 for no Apply button on Merge into two-way: Undo is enough to cancel it.
This section replaces 4.2.

- A click on the **Merge to two-way** card, or the `MERGE_LANES` key, merges the two selected lanes
  at once, as **one undo step**. There is no preview, no Pending section, no Cancel and Apply row,
  and no pending state: Enter and Esc have nothing to do with the merge, and the Select tool's
  controls list no Enter or Esc row for it.
- The card keeps its rules: it is disabled unless the selection forms two lanes that pass 3.1 and
  3.2, and its tooltip then gives the refusal message with its measured values. The key on a
  refused selection changes nothing and shows the refusal message in the text panel.
- After the action the selection is cleared (Q7). Undo restores the network exactly and selects
  both lanes (4.3).
- The text panel says once what happened, for example "Merged 2 lanes: 22 → 14 nodes, 3 junctions
  or destinations kept, slowest 57 km/h" (", no slow-down" when AutoDrive keeps its speed
  everywhere).
- The merge preview drawing (lanes dimmed, merged path, move and merge lines) is removed.

### 4.1 Where the action lives

- **Select tool page, Path section**: a **Merge into two-way** button next to Resample. It is enabled
  when the selection forms two lanes that pass 3.1 and 3.2. Otherwise it stays visible but disabled,
  and its tooltip gives the refusal message, so the user learns why.
- **Keybind**: a new `MERGE_LANES` action in the Keybinds tab, with no default key (Q8).
- **Help**: one entry in the Select tool's help (what it does, the two-lane selection, the end rule
  in one sentence) and its locale keys.
- Not on the toolbar, for the same reason as Resample.

### 4.2 Preview, Apply and Cancel

*Superseded on 2026-12-02 by 4.0: the merge applies at once.*

The preview reuses the Resample preview, generalised (section 5).

- The merged path is drawn translucent, with two-way arrows. Both lanes' removed nodes show the
  minus badge.
- Moved inner anchors show a thin line from their old to their new position. Merged nodes (ends or
  facing anchors) show the merge badge of the Merge tool.
- Turn badges mark new nodes where AutoDrive would still brake.
- The Pending section reads, for example: "2 lanes: 312 → 74 nodes, 3 junctions kept, 1 end merged",
  then the slowest-speed line, then **Cancel (Esc)** and **Apply (Enter)**.
- Max node spacing and Target speed update the preview live. A selection change rebuilds it. When the
  new selection is refused, the preview shows nothing and the Pending section shows the message.
- Right click, tool switch, save and undo behave exactly as during a Resample preview (apply on tool
  switch and save, nothing on undo). A Resample preview and a Merge preview never coexist: starting
  one applies the other first.

### 4.3 Undo and selection

One Apply is one undo step. After Apply the selection is cleared (Q7). Undo restores both lanes and
selects their nodes. Redo selects nothing.

## 5. Code structure

| Unit | Package | Role |
|---|---|---|
| `LaneSelection` | `RoadNetwork` | Selection → two lanes with their end nodes and inner anchors, or a refusal key. Pure. |
| `LaneMatcher` | `RoadNetwork` | Monotone closest-point matching of two curves; opposite and parallel tests; matched part, tails, gaps. Pure geometry. |
| `LaneMerger` | `RoadNetwork` | Planner: ends (3.4), anchors (3.5), midline curve, spans, flags, heights. Returns a `LaneMergePlan`; touches nothing. Terrain passed in as a function, as in `PathResampler`. |
| `LaneMergePlan` | `RoadNetwork` | Removed nodes, spans of new nodes, moved anchors (old and new positions), node merges, counts. |
| `NetworkEdit` | `Classes/Links` | Gains two operations: move a node (position before and after) and merge nodes (the `OverlapMerge` link transfer), inside the same single undo step. `NetworkEdit.resample` is unchanged. |
| `PathPreview` | `GUI` | `ResamplePreview` generalised over a plan interface (spans to draw, removed, moved and merged nodes, summary); one active preview at a time. |
| `SelectOptionsPage` | `GUI/ToolPanel` | The Merge into two-way button and its Pending texts. |

`LaneMerger` reuses `PathResampler`'s span sampling and height code. Those parts move to a small
shared class (`SpanSampler`) rather than being copied, because both features must place nodes
identically.

## 6. Performance

- `PathWalk` and lane building: linear in the network's links, a few milliseconds on 14 000 nodes.
- Matching: monotone, so linear in the samples (about 64 000 for two 500-node lanes).
- The end search is bounded to 3 links per end.
- Apply and undo: one pass over the network, as `NetworkEdit` already does.
- Target: plan plus Apply under 300 ms for two 500-node lanes in the 14 000-node network.

## 7. Acceptance criteria

- AC1 **Midline**: on the matched part, at least `2 × gap` away from the end nodes, every new node `q`
  satisfies `|q − (a + b) / 2| ≤ 0.10 m`, where `a` and `b` are the closest points of the two lanes'
  curves to `q`. Test cases: two straight parallel lanes 5 m apart, two concentric arcs (radius 40 m
  and 45 m), lanes with node counts in a 1:5 ratio, lanes of unequal length (tails of 10 m).
- AC2 **Spacing**: every new link is no longer than Max node spacing + 1e-6 m and no shorter than
  0.25 m − 1e-6 m. On a midline whose radius is 2.9 m or more everywhere, every turn at a new node is
  under the Target speed's turn (resample AC3).
- AC3 **Two-way**: every link of the merged path is Two-way. No lane link remains.
- AC4 **Connections**: let X be the outside nodes linked to the lanes (end nodes and side-road
  neighbours). For every ordered pair (x, y) of X, if y was reachable from x before the merge, it is
  reachable after. Each lane's end node is reachable from the merged path and the merged path from it.
- AC5 **Ends**: one test per case of 3.4 (same node, joined by the network, merged), and the turn case
  (3.1) gives a closed turnaround loop.
- AC6 **Anchors**: every inner anchor is the same `MapNode` object with the same marker, parking list
  and side links, at its projection on the midline (within 0.01 m). Facing anchors within 1 m become
  one node.
- AC7 **Refusals**: each row of the table in 3.1 has a test that gives its locale key and changes
  nothing in the network.
- AC8 **Untouched outside**: every node that is neither a lane node nor a merged end node keeps its
  position, flag and links, except for links to removed or merged nodes.
- AC9 **Flags and heights**: Secondary wins; a lane on a bridge (5 m above terrain) gives
  interpolated heights, a lane on the ground gives terrain heights.
- AC10 **Undo**: undo restores the network exactly (same node objects, list order, ids, positions,
  flags, incoming and outgoing lists in order); redo gives back exactly the state after Apply.
- AC11 Cancel and Esc leave the network unchanged; the preview creates no node.
- AC12 After Apply nothing is selected; after undo the lane nodes are selected
  (`NoSelectionSideEffectsTest`, `ChangeablesReportNodesTest` extended).
- AC13 Plan plus Apply of two 500-node lanes in a 14 000-node synthetic network takes under 300 ms.
- AC14 `mvn test` passes.

## 8. Tests to write

| Test | Covers |
|---|---|
| `LaneSelectionTest` | Two lanes from double-clicks; a lane joined across an unselected junction; each structural refusal of 3.1. |
| `LaneMatcherTest` | Opposite and same direction; gap over 8 m; tails up to and over 16 m; a gap inside; a lane that comes near itself (monotone match). |
| `LaneMergerTest` | AC1 to AC3, AC5, AC6, AC9; corners facing each other. |
| `LaneMergeConnectivityTest` | AC4 and AC8 on hand-built junctions: same node, P/Q on a main road, two unrelated roads, a crossroads over both lanes, a turnaround. |
| `NetworkEditTest` (extended) | AC10 with moves and node merges. |
| `PathPreviewTest` | AC11, AC12, refusal shown in the Pending section, one preview at a time, Resample behaviour unchanged. |
| `LaneMergePerformanceTest` | AC13. |

## 9. Scope

- The planner, the preview, Apply / Cancel, one undo step, the Select page button, the keybind, Help
  and locale keys.
- Exactly two lanes per action, with junctions, destinations and parking on either lane.

## 10. Out of scope

- Detecting the turn of a turnaround recording automatically (Q4).
- Keeping a long tail as a one-way stub automatically (Q6). The user deselects it.
- Merging more than two lanes, or several pairs in one action.
- Scanning the whole map for parallel one-ways (a Checks finding with a "Merge" line action). It is a
  natural follow-up once the planner exists.
- A setting for the maximum gap (Q1).
- Double-click selection through junctions along a one-way run.
- Upstream pull requests.

## 11. Related work

- Resample (`2026-12-01-resample-path-design.md`): the sampling, height rule, preview and undo step
  come from it. Its section 11 sketched this feature with arc-length fractions; this spec uses
  closest-point matching instead (3.3).
- Merge nodes (`2026-11-30-merge-nodes-button-design.md`, `OverlapMerge`, `SelectionMerge`): the rule
  for merging two end nodes or two facing anchors, including the two-destinations refusal.

## 12. Implementation plan

Each step is one set of commits on `feat/merge-parallel-lanes`, onto `local/all-height-fixes`, tests
first. Estimates are agent wall time (TDD, merge and jar included) and Géraud's hands-on check.

| Step | Content | Tests | Agent (min) | Géraud (min) |
|---|---|---|---|---|
| 1 | `LaneSelection`: lanes from the selection, junction crossing, structural refusals. | `LaneSelectionTest` | 20 | 0 |
| 2 | `LaneMatcher`: matching, opposite and parallel tests, tails, gaps. | `LaneMatcherTest` | 20 | 0 |
| 3 | `SpanSampler` extracted from `PathResampler` (no behaviour change), then `LaneMerger` and `LaneMergePlan`: midline, corners, spans, flags, heights. | `PathResamplerTest` unchanged, `LaneMergerTest` | 30 | 0 |
| 4 | Ends (3.4) and inner anchors (3.5) in the planner. | `LaneMergeConnectivityTest` | 25 | 0 |
| 5 | `NetworkEdit`: moves and node merges, exact undo / redo. | `NetworkEditTest`, `ChangeablesReportNodesTest` | 15 | 0 |
| 6 | `PathPreview`, the Select page button, Pending texts, keybind. | `PathPreviewTest`, `NoSelectionSideEffectsTest` | 25 | 15 (merge real recorded lanes on the 14 000-node map) |
| 7 | Help, locale keys, performance test. | `HelpLocaleKeysTest`, `LaneMergePerformanceTest` | 8 | 5 |
| | **Total** | | **≈ 145 min** | **≈ 20 min** |

Steps 1, 2 and 5 can run in parallel worktrees. Step 3 needs 2, step 4 needs 1 and 3, step 6 needs 4
and 5.

## 13. Risks

- **Junction geometry.** Case 3.4.3 moves the last link of the dropped end node's roads by up to 8 m.
  Mitigation: case 3.4.2 avoids it whenever the network already joins the two nodes, and the preview
  shows the merge badge before Apply.
- **Wrong pairing.** Two different roads that run close together could pass as lanes. Mitigation: the
  user selects the two lanes explicitly, the gap is 8 m, and directions must be opposite.
- **Jitter.** Each lane's jitter is halved in the midline, not removed. Mitigation: the preview shows
  it; smoothing is a later option of the resample planner.
- **Tight curves.** On a curve whose radius is close to the gap, closest-point matching gets
  unstable. Mitigation: corner anchors (3.3); the monotone search; a test with concentric arcs.
- **Refactor of the preview.** Generalising `ResamplePreview` can break Resample. Mitigation: the
  existing `ResamplePreviewTest` and `ResamplePreviewDrawingTest` must pass unchanged in step 6.

## 14. Open questions for Géraud (all decided)

1. **Maximum gap between the lanes: a fixed 8 m, or a setting?** Recommendation: a fixed 8 m in v1.
   The refusal message gives the measured gap, so a wider road shows up at once, and a setting can be
   added if real maps need it.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

2. **Lanes that end at two different nodes: what joins them?** Recommendation: end at one of them
   when the network already joins both (nothing moves), otherwise merge the two end nodes with the
   Merge rule. A short link between them would make AutoDrive crawl through a 90° turn.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

3. **Junctions and destinations inside the lanes: move them onto the merged path, or insert a new
   node there and transfer the side links?** Recommendation: move them (same node object). Markers,
   parking and undo keep working, and side roads change by at most half the gap.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

4. **A recording that turns around (both lanes are one path): detect the turn, or ask the user to
   deselect it?** Recommendation: ask, with the refusal message, in v1. The end rule then makes the
   turn a closed turnaround loop. Automatic detection is a later step once real cases are seen.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

5. **Node type when one lane is Main and the other Secondary?** Recommendation: Secondary wins, as for
   long-link subdivision. Different traffic-system or field bits are refused, because guessing them
   would change AutoDrive's behaviour silently.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

6. **A lane that runs much further than the other (tail over 16 m)?** Recommendation: refuse in v1 and
   ask the user to deselect the extra nodes; the tail then stays a one-way road. Keeping it
   automatically is a later option.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

7. **Selection after Apply?** Recommendation: clear it, as Resample and Merge do.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

8. **Default key?** Recommendation: none, bindable in the Keybinds tab, as Resample.
   **Decided:** the recommendation. (Géraud, 2026-12-01)

9. **Button label?** Recommendation: "Merge into two-way". "Merge" alone would be confused with the
   Merge nodes action.
   **Decided:** the recommendation. (Géraud, 2026-12-01)
