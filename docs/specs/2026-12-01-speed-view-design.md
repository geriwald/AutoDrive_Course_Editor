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

## Revised 2026-12-02: radius-safe spacing

Lead decision, from the research note `docs/notes/2026-12-02-autodrive-speed-and-steering-research.md`
(section 1.2 and 7.1).

### Problem

AutoDrive sets its corner speed from the largest per-node turn ahead, never from the radius. Until
now `AdaptiveSpacing` aimed every curve at the Target speed turn (90 % of 10.2° at 50 km/h), so a
10 m bend got 1.6 m links and AutoDrive drove it at about 50 km/h, 2.6 g of lateral acceleration.
Vehicles cannot follow such curves in game.

### Decisions

- **A safe speed per radius.** On a curve of local radius R the node turn comes from
  `v_safe = min(Target speed, sqrt(a_lat × R))`, read backwards through AutoDrive's rule:
  `a = 5 + 25 × (1 − (v − 12) / 48)` degrees, 30° at 12 km/h and below, no radius turn from
  60 km/h up (`TurnLimit.radiusDegrees`, `TargetSpeed.turnDegreesFor`). No limit is no exception:
  a curve too tight for 60 km/h still gets its radius turn.
- **Margins.** Where the radius turn is the wider one, the nodes aim 10 % over it, because fitting
  a whole number of links only shortens them, and AutoDrive must drive the safe speed or slower,
  never faster; links are respaced only above that aim / 0.9. Elsewhere the Target speed rule is
  unchanged: aim at 90 % of its turn, respace at 100 % (`TurnLimit.aimDegrees`, `ceilingDegrees`). The link is `s = a × R` along the arc (chord
  `2R·sin(a/2)`), between 0.25 m and Max node spacing (12 m).
- **Max lateral acceleration.** `a_lat` is a new setting in Settings › Connections, under Target
  speed: "Max lateral acceleration", m/s², 1.0 to 5.0 by 0.1, default 2.5, key
  `MaxLateralAcceleration` in EditorConfig.xml (default for a profile without it, clamped on read).
  2.5 is a starting value, to calibrate in game (said in the tooltip).
- **Gentle entry.** In the path direction, where a curve starts the link turn (curvature × spacing)
  starts at a third of the aim and grows by two thirds of the curvature per metre
  (`AdaptiveSpacing.ArcLength.rampEntries`): on a straight-to-arc step the links are s/3, 2s/3, s
  and the node turns rise over two nodes (about a/2, then 5a/6) before the full turn. The exit is
  not ramped, so a short tight arc still reaches its full turn. Approach straights keep their
  graded spacing up to Max node spacing.
- **Everywhere.** One `TurnLimit` (`ToolSettings.getTurnLimit`) feeds every `AdaptiveSpacing` use:
  Link tool curves (`BezierCurve`), Resample, Merge into two-way, Deform with resample. Fixed limits
  (`TurnLimit.fixed`) keep the old placement for straight chords and tests. The Speed view, the
  previews and the Tool panel "Speed" / "Slowest" summaries already measure the placed nodes with
  AutoDrive's rule, so they show the new speeds without change.
- The Ctrl guide cone keeps the Target speed turn (`ToolSettings.getMaxTurnDegrees`).

### Final numbers (Target speed 50 km/h, a_lat 2.5 m/s², straight 60 m → 90° arc → straight 60 m)

| R | v_safe | Radius turn | Aim (+10 %) | Placed: links in the arc, peak turn | AutoDrive speed | Lateral accel | Before (old rule) |
|---|---|---|---|---|---|---|---|
| 10 m | 18.0 km/h | 26.9° | 29.6° | 3.1, 3.2, 4.6, 4.9 m; 27.2° | 17.3 km/h | 2.3 m/s² | 51.7 km/h, 1.6 m links, 20.6 m/s² |
| 20 m | 25.5 km/h | 23.0° | 25.3° | 4.2, 5.0, 7.7, 8.4 m; 24.7° | 22.1 km/h | 1.9 m/s² | 51.9 km/h, 3.1 m links, 10.4 m/s² |
| 50 m | 40.2 km/h | 15.3° | 16.8° | 6.7, 7.1, 10.7, 11.7 m (12 m cap); 13.4° | 43.9 km/h | 3.0 m/s² | 51.6 km/h, 7.9 m links, 4.1 m/s² |

Entry turns (gentle entry), in order: R 10 m 12.9°, 22.4°, 27.2°; R 20 m 3.7°, 13.0°, 18.3°, 23.2°,
24.7°; R 50 m 1.3°, 7.2°, 10.2°, 12.9°, 13.4°. Depending on where the whole number of links falls,
the slowest speed varies by a few km/h with the approach length (R 10 m: 13 to 18 km/h for
approaches of 25 to 90 m, R 20 m: 22 to 22.5 km/h). At R 50 m the 12 m cap keeps the turn under
the radius turn: AutoDrive drives about 44 km/h, 3.0 m/s². Render: `spikes/ui-1202/safe-spacing/`.

### Acceptance criteria

- AC11 With Target speed 50 and 2.5 m/s², the slowest AutoDrive speed on a 90° arc after a 60 m
  straight is 12.5 to 18.5 km/h at R 10 m, 20 to 26 km/h at R 20 m, 38 to 45 km/h at R 50 m; mid-arc links are
  `2R·sin(a/2)` within 0.3 m (R 10), 0.5 m (R 20), and 12 m within 0.6 m (R 50).
- AC12 The old rule (fixed Target speed turn) drives the 10 and 20 m arcs above 50 km/h (the bug).
- AC13 Approach links more than 30 m before the arc stay longer than 11 m.
- AC14 Before the first node with 90 % of the peak turn, two nodes turn partly and rising
  (15 to 60 %, then 45 to 90 % of the peak), after a node that turns less.
- AC15 `TurnLimit`: safe speed `min(target, 3.6·sqrt(a·R))`; radius turn 26.875° at 10 m; wide
  curves keep 0.9 × the Target speed turn; aim continuous and falling with the radius; a fixed
  limit ignores the radius and has no gentle entry; No limit still slows a tight curve.
- AC16 Max lateral acceleration: Settings › Connections spinner named `LateralAcceleration`, 1.0 to
  5.0, label "Max lateral acceleration" and "m/s²", tooltip says to calibrate in game; changes apply
  live (pending paths respace, map repaints); saved and read back, clamped, 2.5 without the key.
- AC17 A pending Link tool curve of about 8 m is slower than 30 km/h even with No limit, and is
  faster at 5 m/s² than at 1 m/s².

### Out of scope (this revision)

- Trailer off-tracking (note 7.1.3), braking-window warnings (note 7.1.2), the Corner speed
  setting per vehicle, and the forward/reverse rules of the Manoeuvre tool (another workstream).
