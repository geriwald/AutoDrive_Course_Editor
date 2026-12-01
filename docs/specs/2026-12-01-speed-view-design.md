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

## 2026-12-02 Map colours menu

Status: implemented on `feat/colour-mode-menu` (Géraud: « on ajoute un bouton dans la action bar
pour le toggle de couleur : speed ou type. Dans ce même sous-menu on gère aussi la couleur des
links : direction, priority, speed. »). This section supersedes "Colouring the links" in Out of
scope above.

### Decisions

- **One button in the action bar.** The top bar of the main window (`ActionBar`, the bar with
  Undo, Copy, Map info, the snapping toggles and Settings) gets a Map colours button in its
  config group, before the Aa labels toggle. Icon: a small palette; tooltip "Map colours" and the
  description, from the locale keys `toolpanel_name_MapColoursButton` and
  `help_action_MapColoursButton_what` like every bar button. A click opens a popup menu.
- **Two radio groups in the menu.**
  - *Nodes*: **Type** (default: main, secondary, junction colours) or **Speed** (the speed view).
  - *Links*: **Direction** (default: the game colours, one-way green, two-way blue, reverse, the
    Reverse + one-way pair line, and their secondary variants), **Priority** or **Speed**.
- **Nodes › Speed is the speed view.** It is the same setting, `SpeedView`, as View › Speed View,
  the Display group's Speed View switch, the Speed row's toggle in the Tool panel and the Speed
  View keybind. Changing one moves all the others.
- **Links › Priority.** A link is main or secondary by the rule the direction colours already use
  (a link is secondary when it leads into a secondary node; a two-way link, and the shared line
  of a Reverse + one-way pair, when either node is). Main links are blue `#0571B0`, secondary
  links dark orange `#E66101` (a colour-blind-safe pair; orange already means secondary in the
  default colours). Arrows and direction glyphs are drawn as usual, in the link's colour.
- **Links › Speed.** A link takes the slower of the AutoDrive max speeds at its two end nodes
  (the same `NodeSpeeds` values, the same ramp and no-limit steel blue as the nodes). The line,
  its arrows and a Reverse + one-way pair's shared line all take that colour. A link with an end
  not measured yet keeps its direction colour until the next checks pass (under a second).
- **Badge.** While either group is not on its default (Nodes Type, Links Direction), the button
  icon carries a small accent dot, so a non-default view is always visible.
- **Legend.** The speed section is shown whenever Nodes or Links is on Speed; with Links on Speed
  it adds that a link takes the slower of its two ends. With Links on Priority the Legend shows a
  short "Link priority" section with the two colours. The Connections section (the direction
  colours and the secondary rule) is shown only with Links on Direction: in another mode its
  colours are not the map's.
- **Previews follow.** The Link tool's pending paths draw their links in the chosen link colours
  (Priority by the node type being drawn, Speed by the slower of the two preview speeds at the
  link's ends) and their nodes in the chosen node colours. The Resample and Merge lanes previews
  draw their new path in the accent colour in every mode, as before; their node dots follow Nodes.
- **Saved.** Nodes stays `SpeedView`; Links is a new `LinkColours` element (`DIRECTION`,
  `PRIORITY`, `SPEED`) in EditorConfig.xml, written by the editor's own config writer. A profile
  without it, or with an unknown value, gets Direction.

### Acceptance criteria

- MC1 The action bar has a Map colours button; its tooltip names it "Map colours" and comes from
  the locale keys; a click opens a menu with the Nodes (Type, Speed) and Links (Direction,
  Priority, Speed) radio groups, the current choices checked.
- MC2 Choosing Nodes › Speed turns the speed view on (View menu, Display switch and Speed row
  follow); turning the speed view on anywhere else checks Nodes › Speed in the menu.
- MC3 Links › Direction gives the colours of today, unchanged.
- MC4 Links › Priority gives blue for a link into a main node, orange for a link into a secondary
  node, orange for a two-way link with a secondary end.
- MC5 Links › Speed gives the ramp colour of the slower end: a link from a no-limit node to a
  3 km/h node is dark red; a link with an unmeasured end keeps its direction colour.
- MC6 `LinkColours` is written and read back by the config round trip; a profile without it
  reads Direction.
- MC7 The button shows its badge exactly when Nodes is not Type or Links is not Direction.
- MC8 The Legend shows the speed section when Nodes or Links is Speed, and only then; it shows
  the Connections section only when Links is Direction.
- MC9 A pending Link tool path draws its links in the chosen link colours.
