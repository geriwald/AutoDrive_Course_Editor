# Mouse controls

The editor has one control model. The former Game Controls setting, its in-game gestures (chains,
left Ctrl / left Alt / right Shift clicks, destinations on modified right clicks) and its start page
card are gone.

## The Select tool is the default tool

There is no "no tool" state: the Select tool is active at startup and after a config is loaded,
and turning a tool off (clicking its active button again, or its shortcut) returns to Select.
V selects it from the keyboard once the keybinds are reworked (spec step 13).

## Right click and Esc

A right click without movement, or Esc, first cancels what the current tool has in progress:

- a link being drawn (its new start or end node is dropped);
- an area being drawn;
- the selection, when the tool works on a selection (Rotate, Delete, Align, Spread...).

With nothing in progress, it returns to the Select tool. In the Select tool it clears the
selection. A right drag is never a cancel.

The Link tool has a ladder for its pending links:

| Situation | Right click | Esc |
|---|---|---|
| A link is being drawn | Drops that link only | Same |
| Nothing drawn, links pending | Nothing changes; a hint says Apply (Enter) or Cancel (Esc) | Cancels every pending link |
| Nothing drawn, nothing pending | Back to the Select tool | Same |

Esc typed in a text field or another window stays there.

## Mouse summary

| Gesture | Every tool |
|---|---|
| Left click / left drag | The tool's click / the tool's area (Select: toggle a node, area selection; Shift + click and Ctrl + click also toggle) |
| Right drag on a node | Moves the node, or the selection it belongs to; Shift keeps the height, Alt places freely, Ctrl locks the move to the axis of the larger movement; node snapping applies, then the grid when Snap to grid is on; no node leaves the map |
| Right drag of one node dropped on another | Merges them: "Merge" shows beside the target while the pointer is on it; releasing merges, moving away cancels; Alt keeps the node free; two destinations are refused and the node goes back (one undo step) |
| Right drag elsewhere | Pans (with "Pan the map with the middle button": area selection) |
| Left or right drag on a curve handle | Moves it, pending Link tool curves included |
| Left drag on an end of a pending link (Link tool) | Moves that end: a new node moves with every link on it; an end on an existing node detaches and the node stays; dropped on a node it attaches there |
| Middle drag | Pans when "Pan the map with the middle button" is on |
| Wheel / Ctrl + wheel | Zoom / node spacing of the pending links (Link tool) |

The Move tool and its move widget are gone: the right drag is the only way to move nodes.

Destinations are edited only with the marker tools, and nodes are deleted only with the Delete
tool or the Delete key.
