# Game controls mode

With game controls on, the editor answers the mouse the way AutoDrive's in-game editor does (extended editor mode), inside the **Select** tool, which is the default tool of the mode.

The mode is on by default. Turn it off in the settings window (the gear button of the action bar): **Editor** tab, **Mouse Controls** box, **Game Controls** checkbox. The setting is stored in `EditorConfig.xml` as `<GameControls>`.

## The Select tool is the default tool

There is no "no tool" state in this mode:

- The Select tool is active when the mode is turned on, and so at startup and after a config is loaded.
- Turning a tool off (clicking its active button again, or its shortcut) returns to the Select tool. Clicking the active Select button keeps it.
- A right click without movement first does what the current tool already does with it (cancel a line, a curve, a chain, clear a selection). When there is nothing to cancel, it returns to the Select tool. In the Select tool a plain right click still clears the selection. Modified right clicks (left Ctrl / left Alt on a destination) and right drags keep their meaning.

The game gestures below work in the Select tool. Any other tool keeps its own behaviour, except for the control points (see below).

The **Move nodes** tool and its shortcut are gone from the toolbar while the mode is on, because a right drag on a node already moves it. Turning the checkbox off brings the tool back at once.

## Mouse buttons

| Button | Starts on | Select tool | Other tools |
|---|---|---|---|
| Left click | a node | Add it to or remove it from the selection (left Shift too) | The tool's click |
| Left drag | anywhere | Rectangle (or freeform) selection | As without game controls: area selection for the tools that select |
| Right drag | a node | Move the node, or the whole selection when the node is selected | Pan the map |
| Left or right drag | a Bézier or arc control point | Move the control point (before any area selection or pan) | Same |
| Right drag | elsewhere | Pan the map | Pan the map |
| Middle drag | a node | Move the node, like in the game | As without game controls |
| Right click (no movement) | anywhere | End a chain, clear the selection; left Ctrl / left Alt on a node: edit / delete its destination | Cancel what the tool has under way; with nothing to cancel, back to the Select tool |

A press counts as a click when the mouse moves less than 3 pixels before the release, so a right click keeps its meaning.

With **Pan the map with the middle button** checked (Settings, **Editor** tab), the middle button pans, a right drag off the nodes draws the area selection of the tools that select (Select included), and a right drag on a node or a control point still moves it.

Bézier and arc control points move with the left or the right button, in this mode as without it, with every tool. A left press on a control point wins over the area selection, and a right press on one wins over the pan. The move widget (arrows, rotation and radius handles) is not shown on control points, because the right drag replaces it.

The gestures come from FS25_AutoDrive 3.0.1.4: `scripts/Hud.lua` (`AutoDriveHud:mouseEvent()` and the `mouseEvent*` steps it calls), `scripts/Manager/GraphManager.lua` (connection and section rules) and `scripts/Hud/HudButton.lua`. The code is in `src/main/java/AutoDriveEditor/GameControls/`.

## Keys

The game tells left and right keys apart and uses only four of them: **left Shift**, **left Ctrl**, **left Alt** and **right Shift**. Right Ctrl, right Alt and AltGr do nothing, as in the game. A modifier counts only when it is the exact set listed in the table; for example, left Shift + left Ctrl is not a left Shift gesture.

"Node" below means a node under the mouse pointer. "Selected" is the game's selected node, shown in the editor with a white ring and a dashed line to the mouse pointer.

## Gesture table (Select tool)

"Pending node" is the node a chain starts from, shown with a white ring and a dashed line to the mouse pointer. Only left Ctrl + click makes a node pending: a plain click is the Select tool's selection click.

| Game gesture | Game action | Editor action in game controls mode |
|---|---|---|
| Left click on a node, nothing selected | Select the node | **Removed:** a plain click selects the node in the Select tool; it no longer starts a connection |
| Left click on a second node | Toggle a one-way connection from the selected node | **Removed:** a plain click ends a chain under way and toggles the node in the selection |
| Left Ctrl + left click on a node, nothing pending | Mark the node as the start of a chain | Same: the node becomes pending |
| Left Ctrl + left Alt + left click on a second node | Toggle a two-way connection | Same, from the pending node |
| Right Shift + left click on a second node | Toggle a reverse connection | Same, from the pending node |
| Left Shift + left click on a node | Toggle the node between normal and secondary | **Replaced:** a selection click of the Select tool, like a plain click: it ends a chain under way. Use the **Swap priority** tool for secondary |
| Left Alt + left click on a node, nothing pending (Hud.lua 772) | Delete the node | Same: the node goes, with its destination (map marker) if it has one |
| Left Ctrl + left click | Create a node there and select it, so the next one chains from it | Same; the new node takes its height from the heightmap |
| (not in game) Left Ctrl + left click on a connection, within 6 pixels and not on a node | (editor addition) | Insert the node on the connection, at the click projected onto it. The connection is cut in two of the same type (one-way keeps its direction, two-way stays two-way, reverse stays reverse). The height is interpolated between the two end nodes. When chaining, the new node is also connected from the previous one, unless that one is an end of the cut connection. One undo step restores the original connection |
| Left Ctrl + left click, while chaining | Create a node connected from the previous one (one-way) | Same (node and connection are one undo step) |
| ... with left Shift added | ... the new node is secondary | Same |
| ... with left Alt added | ... the connection is two-way | Same |
| ... with right Shift added | ... the connection is reverse; secondary and two-way are ignored | **Dropped:** left Ctrl + right Shift cannot be pressed with one hand. Make a reverse link with right Shift + click on a node from the pending node, or the **Reverse** / **Cycle** tools |
| Left click with no modifier, after creating nodes | End the chain | Same |
| (not in game) Right click with no modifier and no movement, or **Esc** | (no editor action in the game) | End the chain |
| Selected junction node, then left Ctrl + left click on the next node of a section (Hud.lua 852-868) | Cycle the direction of the whole section, up to the next junction: one-way, backward, two-way | **Dropped:** use the **Flip** or **Cycle** tool |
| Selected junction node, then left Shift + left Ctrl + left Alt + left click on the next node (Hud.lua 885-893) | Delete the inner nodes of the section, and its last node if it is a dead end | **Dropped** |
| Right or middle button drag on a node | Move the node; the height follows the terrain | Same with the right button (the middle button pans when it is the pan button). Node snapping applies; left Alt places the node freely |
| ... with left Shift held while dragging | Move the node and keep its height | Same. Left Shift and left Alt may already be held when the button goes down |
| (not in game) Right button drag on a node of the editor selection | (the game has no multiple selection) | Move the whole selection with it, as one undo step |
| (not in game) Left or right button drag on a Bézier or arc control point | (the game has no curve tool) | Move the control point, with every tool. A click on the point without moving keeps its usual meaning. The mouse pointer turns into a move cursor over a control point |
| (not in game) Left button drag | (no editor action in the game) | Area selection (the Select tool) |
| (not in game) Left click on a destination pin or its name | (no editor action in the game) | Edit the destination |
| (not in game) Left Ctrl + right click on a node | (destinations are made with the HUD **Create Target** button, on the waypoint closest to the vehicle) | Create the node's destination (map marker), or edit it. The selection stays |
| (not in game) Left Alt + right click on a node | (HUD **Remove Waypoint** button, right click: remove the destination of the closest waypoint) | Delete the node's destination (map marker); the node stays. The selection stays |

The Select tool leaves left Ctrl, left Alt and right Shift clicks to these gestures: they do not toggle the node in the selection.

There is no one-way connection between two existing nodes from the Select tool any more (it was the plain click). Use the **Connection** tool, or left Ctrl + left Alt (two-way) / right Shift (reverse) from a pending node.

While a chain is under way, the info panel shows a hint and the Help panel switches to the **Chain** guide (adding nodes, the Secondary / two-way modifiers, connecting to a node, ending the chain with a click, a right click or Esc). The Select tool's own help covers selecting, moving and how to start a chain; the destination gestures are in the marker tools' help. Esc, a right click and a plain click end it without changing the network. Esc is ignored while a text field or another window has the focus. While a Bézier or arc curve is being edited, Esc ends a pending chain first; the next Esc cancels the curve (Enter applies it). A right click only ends it when the pointer did not move: a right drag moves a node or pans, and never ends it.

Every change is one step in the editor's undo history.

## Ending a line with a new node (not a game gesture)

With a link tool of the **Links** group (one-way, two-way, reverse) and a line in progress (start node picked, translucent preview to the pointer), **Ctrl + click** off the nodes ends the line there: a new end node is created at the pointer (on the grid when grid snapping is on), with the intermediate nodes of the preview, as one undo step. It works whatever the **create linear line end node** setting; a plain click keeps following that setting. With **Continuous connections** on, the new end node starts the next line. A click on a node still ends the line on that node.

The **Bézier curve** tool takes the same gesture: with its start node picked, **Ctrl + click** off the nodes creates the end node at the pointer (grid and node snapping as for a new node, height from the heightmap; when node snapping lands on an existing node, the curve ends on that node instead) and opens the curve preview as a click on an end node would. **Cancel** (or Esc) removes the new node again; **Apply** (or Enter) commits the curve and the new node as one undo step. Ctrl + wheel keeps changing the node spacing while the curve is edited. The arc curve tool is placed by one click on the map, without start and end nodes, so it has no such gesture.

## Node spacing wheel (not a game gesture)

**Ctrl + mouse wheel** while a line tool of the **Links** group (one-way, two-way, reverse, secondary) has its start node picked changes the spacing of the nodes inserted along the line, live. With a Bezier or arc curve being edited, it changes the same spacing, and the curve re-spreads its nodes at once: curves place their nodes at the line spacing, at equal distances along the curve. The plain wheel still zooms, and the game gestures above use Ctrl only on clicks, so the two do not clash. These are their own toolbar tools, so the game gestures of the Select tool do not apply while they are active.

## Cut links (not a game gesture)

The game removes a link by clicking its two nodes again. The editor adds the **Cut** tool to the **Links** group (scissors, shortcut **X**): click a link to remove it whatever its type (one-way, reverse, or both directions of a two-way link), or draw an area to cut every link it crosses. The links to be cut show dashed in red until you release; the nodes stay, and one undo step puts the links back. It is a toolbar tool, so the Select tool's game gestures do not apply while it is on.

## Fix height (not a game gesture)

The **Fix height** button of the **Alignment** group (shortcut **T**) puts the selected nodes on the terrain: each takes the heightmap height under it, bridges included, as one undo step. It is greyed without a selection or without a heightmap. With the simplified alignment tools on, it replaces **Align Z**, which gives the selected nodes the height of a node you click; Align Z is hidden with Align H and Align V.

## Gestures with no editor equivalent

| Game gesture | Why it is not mapped |
|---|---|
| Left Alt + mouse wheel with a node selected, then left Alt + left click | The game grows a selection circle around the selected node and deletes every waypoint in it. The editor uses the wheel to zoom, and its own area selection (the Select tool, left drag, then Delete) does the same job. |
| Curved connection preview between the selected and the hovered node (`createSplineInterpolationBetween`) | The game bends the new connection along a spline computed from the neighbouring waypoints. The editor connects with a straight line; its Bézier and arc tools make curves. |
| Record button: left click (one-way), right click (two-way), left Shift + click (secondary), left Ctrl + click (two lanes), left Ctrl + left Shift + click (secondary lanes) | Recording drops waypoints behind a driving vehicle. The editor has no vehicle. |
| Park button **P**: left Ctrl + right click sets the park destination, left Alt + right click deletes it | Park destinations belong to vehicles and tools. The editor shows them but does not edit them. |
| HUD **Create Target** left click / right click (create, edit destination) | Mapped onto left Ctrl / left Alt + right click on a node, see above. |
| HUD **Remove Waypoint** left click (delete the closest waypoint) | Same result as left Alt + left click on a node. |
| Keyboard shortcuts of the game editor (toggle connection to the selected neighbour, next/previous neighbour, create/edit/remove target) | They act on the waypoint closest to the vehicle and on a "selected neighbour" picked with the keyboard. The editor has no vehicle position; the mouse gestures cover the same actions. |
| Colour assignment mode (`colorAssignmentMode` setting) | Debug feature of the game, not part of the route network. |
| Grid snapping | The game has no grid. Game gestures place nodes exactly under the pointer even when grid snapping is on; the **New Node** tool still snaps. |
