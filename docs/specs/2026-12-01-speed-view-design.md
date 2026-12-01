# Speed view

Date: 2026-12-01
Status: implemented on `feat/speed-view` (Lead request, backlog item "Speed view").

## Problem

The Checks panel lists the nodes where AutoDrive slows down (medium and slow turns), but the map
does not show how fast AutoDrive drives anywhere else. To smooth a road, the user needs to see the
corner speed of every node at a glance.

## Decisions

- **One rule, one source.** The speed comes from `NetworkChecks.cornerSpeedKmh`, AutoDrive's
  `DrivePathModule.getMaxSpeedForAngle` at the default Corner speed of 100 %: under 5° no limit,
  5° to 30° from 60 down to 12 km/h, 30° to 50° 12 km/h, 50° and more 3 km/h. The turn is measured
  like the checks (`NetworkChecks.turns`, AutoDrive's `angleBetween` on X and Z). The Corner speed
  setting of AutoDrive is not read: the editor has no access to it, like the checks.
- **A node takes its sharpest drivable turn.** For every arrival into the node and every way on
  out of it, the turn between them; the node keeps the largest (`sharpestTurnAngles`). A junction
  is as slow as its slowest way through: a T junction shows 3 km/h even though going straight on
  is free. This differs on purpose from the Medium and Slow turns checks, which take the gentlest
  way on per arrival so that ordinary junctions are not reported.
- **Only the ways on AutoDrive routes through.** AutoDrive's route calculation goes through a node
  from an arrival to a way on only when the turn is at most 80° (`GraphManager.prepareWayPoints`,
  reverse links apart). A sharper way on is not a turn AutoDrive drives: a one-way branch joining
  a two-way road at an acute angle no longer shows a 178° turn back along the road (bug of
  2026-12-01). An arrival with no way on within 80° keeps its gentlest way on, a corner AutoDrive
  cannot route through, shown with its turn at the slowest speed. The checks' gentlest-way rule is
  unchanged by this: its choice is the routed one whenever one is routed.
- **Previews too.** With the view on, the Link tool's pending paths and the Resample preview draw
  every node of the path to be, its ends included, in its speed colour, measured as the built path
  will be (`PreviewSpeeds`, `CurveTurns.sharpestTurns`, the same rule): the existing links at an
  end node, the two halves of a link an end splits, and for a resample without the old nodes that
  go. The Resample preview shows these dots instead of its ticks while the view is on.
- **Directions.** Only links AutoDrive drives forwards count: an arrival is an incoming link, a way
  on an outgoing link, and going straight back to the node it came from is no turn.
- **Reverse links are left out.** AutoDrive drives them backwards at 5 to 11 km/h (3 km/h for
  trucks, `SpecialDrivingModule.reverseToPoint`); the checks only describe that rule in text, they
  do not model a speed per node, so the speed view does not either. A node reached or left only
  by reverse links shows "no limit".
- **Computed once per network change.** `NodeSpeeds.of` runs on the checks' background pass
  (`ChecksRunner.compute`, after the debounce), on the same snapshot; the renderer and the hover
  box only read the latest map. A new node shows its usual colour until the next pass (under a
  second).
- **Colours.** A sequential, colour-blind-safe ramp (ColorBrewer YlOrRd): 60 km/h light yellow
  `#FED976`, 48 `#FEB24C`, 36 `#FD8D3C`, 24 `#FC4E2A`, 12 km/h red `#E31A1C`, 3 km/h dark red
  `#800026`, blended linearly between ticks on the whole km/h. Lightness falls with the speed, so
  the order reads in every colour vision and in greyscale. No limit is a cool steel blue
  `#9FB7CC`, apart from the warm ramp in hue for every dichromacy. The speed colour replaces the
  node type colour (main, secondary, junction) while the view is on; selection and hover rings stay.
  Each node gets a thin dark edge, a light one for the dark 3 km/h red, so it reads on light and
  dark ground; no edge under 5 px.
- **Toggles.** View › Speed View (after Show Check Badges), a Speed View switch in the toolbar's
  Display group (an on/off switch, not a tool), and a Speed View keybind with no default key. All
  three drive one setting, `SpeedView` in EditorConfig.xml, off by default.
- **Legend.** While the view is on, the Legend panel ends with a "Speed view" section: the map
  nodes in the speed colours on a map tile, the gradient from 60 to 12 km/h behind them, the km/h
  under each (free, 60, 48, 36, 24, 12, 3) and the rule in one sentence.
- **Hover box.** While the view is on, the hovered node's box starts with "Speed: 24 km/h, turn
  24°" (or "Speed: no limit, turn 2°"), led by a dot of the node's colour, in the existing row style.

## Acceptance criteria

- AC1 A straight node has no limit; a 10° node 50 km/h; a 40° node 12 km/h; a 90° node 3 km/h.
- AC2 A two-way T junction node shows 3 km/h; a fork straight on or 20° shows the 20° speed.
- AC3 Only drivable pairs count: one-way directions are respected, going straight back is no turn,
  reverse links (in or out) are left out.
- AC4 The colours follow the ticks, slower is always darker, no limit is the steel blue.
- AC5 The View menu item, the Display button and the keybind toggle the same setting, which is
  saved in EditorConfig.xml and off for a profile without it; the button follows the menu.
- AC6 The Legend shows the speed section only while the view is on.
- AC7 The hover box shows the speed row only while the view is on.
- AC8 The speeds are computed on the checks' background pass, not per frame.
- AC9 A one-way branch joining a two-way road at 2° from one side shows a 2° turn, not 178°; a way
  on beyond 80° is not counted when a routed one exists; a lone 90° corner still shows 90°, 3 km/h.
- AC10 With the view on, pending path and Resample preview nodes, ends included, take the colour
  of the speed the built path will have; with it off they keep the node type colour and the ticks.

## Out of scope

- AutoDrive's Corner speed setting and its lookahead over several nodes.
- Colouring the links, or a speed heat overlay between nodes.
- A speed for reverse manoeuvres.
