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
