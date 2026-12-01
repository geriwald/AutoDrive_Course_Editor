# Backlog after the tool panel redesign

Date: 2026-12-01
Source: section 11 ("Out of scope") of `docs/specs/2026-12-01-tool-panel-redesign-design.md`.
Géraud wants these remarks kept for later; none of them is part of the tool panel work.

- Moving Edit location's X / Y / Z fields into the Tool panel.
- Smoothing sharp turns automatically, and a speed heat overlay.
- New checks (for example two reverse links facing each other).
- Moving Display Solid Arrows to the View menu (with Hidden connections transparency, the
  last two items of Settings › Connections, Q9).
- The arc spline tool beyond sharing the curve section.
- The action bar's own dropdowns (grid, snapping).
- Upstream pull requests: the redesign changes the editor's control model deeply and stays in
  the fork.
- Merge parallel one-way roads: detect two opposite one-way paths running along the same
  trajectory (within a few metres) and offer to replace them by one two-way path in one step.

## QOL tool: Reverse parking (Géraud, 2026-12-01)

A first tool of a future **manoeuvre library**: standard manoeuvres built from a few picked
points (the earlier "manoeuvre library" idea).

Géraud's example (a session screenshot, not kept in the repo because it shows the map image):
It shows a garage "Garage Maison" (parking destination), a manoeuvre point "Manoeuvre" in front
of its door, a road point "Route" on an existing road (blue two-way link), and a turnaround
point "Rebroussement" across the road, on the garage axis. Four Bézier manoeuvre curves join the
garage axis to the road on both sides of the crossing.

- The user picks the parking node and the turnaround (rebroussement) node. Two points are
  placed automatically: the manoeuvre start / end point at the garage door (the vehicle must be
  aligned on the axis before it), and a point on an existing road between the garage door and
  the turnaround (the "road" point), which tells the tool which road the 4 manoeuvre Béziers
  connect to.
- The manoeuvre stays editable until Apply, like pending Bézier links.
- The 4 points can be dragged with constraints; dropping a point onto an existing node proposes
  a merge.
  - Garage: no constraint, even if it was an existing node.
  - Turnaround: no constraint; it may be an existing node, but it may have no links other than
    the manoeuvre's.
  - Manoeuvre: constrained to the garage–turnaround segment.
  - Road: only designates the exit road; it cannot be dragged; picking another node changes the
    road; the selected road is highlighted.

## Automatic node spacing (Géraud, 2026-12-01) — done (branch `feat/adaptive-spacing`)

The Link tool places the intermediate nodes of a path with a variable spacing, chosen so that no
turn angle between two consecutive links exceeds AutoDrive's no-slowdown limit (under 5°). It
tightens the spacing only where the curvature requires it and keeps it long on straight parts.

- Reference: AutoDrive's corner speed rules in `DrivePathModule` (already used by the Checks
  panel): 5° to 30° → 60 km/h down to 12 km/h, 30° to 50° → 12 km/h, 50° and more → 3 km/h.
- The user no longer sets the spacing by hand; or the slider becomes a maximum spacing that the
  automatic placement never exceeds.
- Done: the slider became "Max node spacing" (1 to 12 m); `AdaptiveSpacing` refines the nodes of
  every pending path until each turn is under 5 degrees, down to 0.25 m links. See the spacing line
  of the tool panel spec (Link, Straight).
- Done (branch `feat/target-speed`): a Target speed setting (Settings › Connections, No limit /
  60 / 50 / 40 / 30 / 20 km/h, default 50 km/h) replaces the fixed 5 degrees with the turn
  AutoDrive drives at that speed, for pending paths and Resample.

## Speed view (Lead, 2026-12-01) — done (branch `feat/speed-view`)

A display mode that colours each node by the maximum speed AutoDrive allows there
(`getMaxSpeedForAngle` on the node's turn angle within the lookahead: none under 5 degrees,
60 down to 12 km/h for 5 to 30 degrees, 12 km/h for 30 to 50 degrees, 3 km/h at 50 degrees and
more, scaled by the cornerSpeed setting), with a legend; toggled from the View menu / Display
group.

- Done: spec `docs/specs/2026-12-01-speed-view-design.md`. A node takes the sharpest turn it can
  drive through (a junction its slowest way through), reverse links left out; computed on the
  checks' background pass; colour-blind-safe yellow to dark red ramp, steel blue for no limit;
  Legend section and hover row while on; View › Speed View, Display group switch, keybind with no
  default key. AutoDrive's Corner speed setting is not read (100 % assumed, as the checks).
