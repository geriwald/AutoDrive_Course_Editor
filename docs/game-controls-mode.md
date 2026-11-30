# Game controls mode

With game controls on, the editor answers the mouse the way AutoDrive's in-game editor does (extended editor mode). You click on the map with modifier keys and do not have to pick a toolbar tool first.

The mode is on by default. Turn it off in the settings window (the gear button of the action bar): **Editor** tab, **Mouse Controls** box, **Game Controls** checkbox. The setting is stored in `EditorConfig.xml` as `<GameControls>`.

A toolbar tool always wins. While a tool is selected, the map behaves as before. Deselect the tool (click it again) to get the game gestures back.

The **Move nodes** tool and its shortcut are gone from the toolbar while the mode is on, because dragging a node already moves it. Turning the checkbox off brings the tool back at once.

Map panning does not change. It stays on the right button, or on the middle button when **Pan the map with the middle button** is checked, and the game gestures never take a pan drag over. The one exception is a curve control point: a right drag that starts on a control point moves the point instead of panning (see the table below).

The gestures come from FS25_AutoDrive 3.0.1.4: `scripts/Hud.lua` (`AutoDriveHud:mouseEvent()` and the `mouseEvent*` steps it calls), `scripts/Manager/GraphManager.lua` (connection and section rules) and `scripts/Hud/HudButton.lua`. The code is in `src/main/java/AutoDriveEditor/GameControls/`.

## Keys

The game tells left and right keys apart and uses only four of them: **left Shift**, **left Ctrl**, **left Alt** and **right Shift**. Right Ctrl, right Alt and AltGr do nothing, as in the game. A modifier counts only when it is the exact set listed in the table; for example, left Shift + left Ctrl is not a left Shift gesture.

"Node" below means a node under the mouse pointer. "Selected" is the game's selected node, shown in the editor with a white ring and a dashed line to the mouse pointer.

## Gesture table

| Game gesture | Game action | Editor action in game controls mode |
|---|---|---|
| Left click on a node, nothing selected | Select the node | Same |
| Left click on a second node | Toggle a one-way connection from the selected node, then unselect | Same (one undo step) |
| Left click on the selected node | Unselect | Same |
| Left Ctrl + left Alt + left click on a second node | Toggle a dual (two-way) connection | Same |
| Right Shift + left click on a second node | Toggle a reverse connection | Same |
| Left Shift + left click on a node, nothing selected | Toggle the node between normal and subprio | Same |
| Left Alt + left click on a node, nothing selected | Delete the node | Same |
| Left Ctrl + left click on empty ground | Create a node there and select it, so the next one chains from it | Same; the new node takes its height from the heightmap |
| (not in game) Left Ctrl + left click on a connection, within 6 pixels and not on a node | (editor addition) | Insert the node on the connection, at the click projected onto it. The connection is cut in two of the same type (one-way keeps its direction, dual stays dual, reverse stays reverse). The height is interpolated between the two end nodes. When chaining, the new node is also connected from the previous one, unless that one is an end of the cut connection. One undo step restores the original connection |
| Left Ctrl + left click on a node, nothing selected | Mark the node as the start of a chain | Same |
| Left Ctrl + left click on empty ground, after a chain start or a node created that way | Create a node connected from the previous one (one-way) | Same (node and connection are one undo step) |
| ... with left Shift added | ... the new node is subprio | Same |
| ... with left Alt added | ... the connection is dual | Same |
| ... with right Shift added | ... the connection is reverse; subprio and dual are ignored | Same |
| Left click with no modifier, after creating nodes | End the chain (unselect) | Same |
| (not in game) Left click with no modifier on empty ground, with a node selected | (the game keeps the selection) | Unselect the node |
| (not in game) Right click with no modifier and no movement, on a node or not, with a node selected | (no editor action in the game) | Unselect the node |
| (not in game) **Esc**, with a node selected | (no editor action in the game) | Unselect the node |
| Select a junction node, then left Ctrl + left click on the next node of a section | Cycle the direction of the whole section, up to the next junction: one-way, backward, dual | Same |
| Select a junction node, then left Shift + left click on the next node of a section | Toggle subprio on the inner nodes of the section | Same |
| Select a junction node, then left Shift + left Ctrl + left Alt + left click on the next node | Delete the inner nodes of the section, and its last node if it is a dead end | Same |
| Right or middle button drag on a node | Move the node; the height follows the terrain | Same, except that the pan button (right by default, or middle) pans instead |
| ... with left Shift held while dragging | Move the node and keep its height | Same |
| (not in game) Left button drag on a node | (no editor action in the game) | Move the node, like a right drag. No Move tool and no move widget are needed |
| (not in game) Right button drag on a Bézier or arc control point | (the game has no curve tool) | Move the control point instead of panning the map, even while a curve tool is selected. A right drag anywhere else still pans, and a right click on the point keeps its usual meaning |
| (not in game) Left button drag on a Bézier or arc control point | (the game has no curve tool) | Move the control point. This works in every mode, with game controls on or off, and needs no prior selection. The mouse pointer turns into a move cursor over a control point |
| (not in game) Left button drag on empty ground | (no editor action in the game) | Nothing (a selected tool draws its area selection there) |
| (not in game) Left Ctrl + right click on a node | (destinations are made with the HUD **Create Target** button, on the waypoint closest to the vehicle) | Create a destination on the node, or edit it if it has one. Opens the editor's destination dialog |
| (not in game) Left Alt + right click on a node | (HUD **Remove Waypoint** button, right click: remove the destination of the closest waypoint) | Delete the destination of the node |

While a node is selected, the info panel shows a hint ("Click another node to connect ... Esc or right click to cancel"). Esc, a right click and a click on empty ground all cancel the selection and any chain without changing the network. Esc is ignored while a text field or another window has the focus. A right click only cancels when the pointer did not move: a right drag still pans the map (when the right button is the pan button) or moves a node, and never cancels.

Every change is one step in the editor's undo history.

## Node spacing wheel (not a game gesture)

**Ctrl + mouse wheel** while a line tool (regular, dual, reverse, subprio) has its start node picked changes the spacing of the nodes inserted along the line, live. With a Bezier or arc curve being edited, it changes the curve's node count instead. The plain wheel still zooms, and the game gestures above use Ctrl only on clicks, so the two do not clash. These tools are toolbar tools, so they take priority over the game gestures anyway.

## Gestures with no editor equivalent

| Game gesture | Why it is not mapped |
|---|---|
| Left Alt + mouse wheel with a node selected, then left Alt + left click | The game grows a selection circle around the selected node and deletes every waypoint in it. The editor uses the wheel to zoom, and its own area selection (a toolbar tool, left drag from empty space, then Delete) does the same job. |
| Curved connection preview between the selected and the hovered node (`createSplineInterpolationBetween`) | The game bends the new connection along a spline computed from the neighbouring waypoints. The editor connects with a straight line; its Bézier and arc tools make curves. |
| Record button: left click (one-way), right click (dual), left Shift + click (subprio), left Ctrl + click (two lanes), left Ctrl + left Shift + click (subprio lanes) | Recording drops waypoints behind a driving vehicle. The editor has no vehicle. |
| Park button **P**: left Ctrl + right click sets the park destination, left Alt + right click deletes it | Park destinations belong to vehicles and tools. The editor shows them but does not edit them. |
| HUD **Create Target** left click / right click (create, edit destination) | Mapped onto left Ctrl / left Alt + right click on a node, see above. |
| HUD **Remove Waypoint** left click (delete the closest waypoint) | Same result as left Alt + left click on a node. |
| Keyboard shortcuts of the game editor (toggle connection to the selected neighbour, next/previous neighbour, create/edit/remove target) | They act on the waypoint closest to the vehicle and on a "selected neighbour" picked with the keyboard. The editor has no vehicle position; the mouse gestures cover the same actions. |
| Colour assignment mode (`colorAssignmentMode` setting) | Debug feature of the game, not part of the route network. |
| Grid snapping | The game has no grid. Game gestures place nodes exactly under the pointer even when grid snapping is on; the **New Node** tool still snaps. |
